'use strict';
// Hook configuration and execution, following the public hooks documentation:
//  - hooks come from `<config dir>/settings.json` and, in a trusted folder only (trust.js), `<cwd>/.claude/settings.json` (+
//    `settings.local.json`), read when the session starts, so a hook installed afterwards applies to sessions started later;
//  - a command hook is shell form (`command`) or exec form (`command` + `args`); stdin is the payload JSON;
//  - exit 0 with JSON stdout may carry `hookSpecificOutput` (a decision); exit 2 blocks a PreToolUse and is not a decision on
//    PermissionRequest; any other exit is a non-blocking error; a hook past its timeout is killed with its whole process group
//    and its output is discarded; `async: true` hooks do not block and never decide.
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const { spawn } = require('child_process');
const { MS_PER_S } = require('../../lib/wait');

const DEFAULT_TIMEOUT_S = 600;
const MAX_HOOK_TIMEOUT_S = 24 * 60 * 60;
const MAX_OUTPUT_BYTES = 1024 * 1024;
const MAX_SETTINGS_BYTES = 1024 * 1024;
const KILL_GRACE_MS = 200;
const EXACT_LIST = /^[A-Za-z0-9_ ,|-]+$/;
const BLOCKING_EXIT = 2;

/** The hook entries `{event, matcher, hook}` of one settings file; a missing, damaged or oversized file has none. */
function hooksOfFile(file) {
  let settings;
  try {
    if (fs.statSync(file).size > MAX_SETTINGS_BYTES) return [];
    settings = JSON.parse(fs.readFileSync(file, 'utf8'));
  } catch {
    return [];
  }
  const entries = [];
  for (const [event, groups] of Object.entries((settings && settings.hooks) || {})) {
    for (const group of Array.isArray(groups) ? groups : []) {
      for (const hook of Array.isArray(group.hooks) ? group.hooks : []) {
        if (hook && hook.type === 'command' && typeof hook.command === 'string') entries.push({ event, matcher: group.matcher, hook });
      }
    }
  }
  return entries;
}

/**
 * The hooks of a session: always those of `<configDir>/settings.json`; those of `<cwd>/.claude/settings.json` and
 * `settings.local.json` only when `projectTrusted` (a project's hooks run shell commands, so an untrusted folder gets none).
 * Returns `{entries, skipped}`; `skipped` counts the project hooks that were left out.
 */
function loadHookConfig(configDir, cwd, { projectTrusted = false } = {}) {
  const user = hooksOfFile(path.join(configDir, 'settings.json'));
  const project = [path.join(cwd, '.claude', 'settings.json'), path.join(cwd, '.claude', 'settings.local.json')].flatMap(hooksOfFile);
  return projectTrusted ? { entries: [...user, ...project], skipped: 0 } : { entries: user, skipped: project.length };
}

/** A hook's `timeout` in seconds when it is a finite number above 0 and at most one day; anything else is undefined (the default applies). */
function validTimeout(raw) {
  return typeof raw === 'number' && Number.isFinite(raw) && raw > 0 && raw <= MAX_HOOK_TIMEOUT_S ? raw : undefined;
}

/** Whether `matcher` selects `toolName`: empty or `*` all; letters, digits and `| ,` an exact list; anything else a regular expression. */
function matches(matcher, toolName) {
  if (matcher === undefined || matcher === '' || matcher === '*') return true;
  if (typeof toolName !== 'string') return false;
  if (EXACT_LIST.test(matcher)) return matcher.split(/[|,]/).map((n) => n.trim()).includes(toolName);
  try {
    return new RegExp(matcher).test(toolName);
  } catch {
    return false;
  }
}

/** Runs one command hook; `live` (a Set) holds its child while it runs. Resolves `{exitCode, stdout, stderr, timedOut, durationMs}`; never rejects. */
function runCommand(hook, stdinText, { cwd, env, timeoutS }, live = new Set()) {
  return new Promise((resolve) => {
    const started = Date.now();
    const child = Array.isArray(hook.args)
      ? spawn(hook.command, hook.args.map(String), { cwd, env, detached: true, stdio: ['pipe', 'pipe', 'pipe'] })
      : spawn('/bin/sh', ['-c', hook.command], { cwd, env, detached: true, stdio: ['pipe', 'pipe', 'pipe'] });
    const out = { stdout: '', stderr: '' };
    live.add(child);
    let timedOut = false;
    let settled = false;
    const collect = (name) => (chunk) => {
      if (out[name].length < MAX_OUTPUT_BYTES) out[name] += chunk.toString('utf8');
    };
    const killGroup = (signal) => {
      try {
        process.kill(-child.pid, signal);
      } catch {
        // The group is already gone.
      }
    };
    const timer = setTimeout(() => {
      timedOut = true;
      killGroup('SIGTERM');
      setTimeout(() => killGroup('SIGKILL'), KILL_GRACE_MS).unref();
    }, timeoutS * MS_PER_S);
    const finish = (exitCode, extra = '') => {
      if (settled) return;
      settled = true;
      live.delete(child);
      clearTimeout(timer);
      killGroup('SIGKILL');
      resolve({ exitCode, stdout: timedOut ? '' : out.stdout, stderr: `${out.stderr}${extra}`, timedOut, durationMs: Date.now() - started });
    };
    child.stdout.on('data', collect('stdout'));
    child.stderr.on('data', collect('stderr'));
    child.on('error', (err) => finish(null, err.message));
    child.on('close', (code) => finish(code));
    child.stdin.on('error', () => {});
    child.stdin.end(stdinText);
  });
}

/** What a finished hook decided for `event`: `{behavior, updatedInput?, message?}` or undefined. */
function interpret(event, result) {
  if (result.timedOut) return undefined;
  if (result.exitCode === BLOCKING_EXIT && event === 'PreToolUse') return { behavior: 'deny', message: result.stderr.trim() };
  if (result.exitCode !== 0) return undefined;
  let json;
  try {
    json = JSON.parse(result.stdout);
  } catch {
    return undefined;
  }
  const specific = json && json.hookSpecificOutput;
  if (!specific || specific.hookEventName !== event) return undefined;
  if (event === 'PermissionRequest' && specific.decision && ['allow', 'deny'].includes(specific.decision.behavior)) {
    const { behavior, updatedInput, message } = specific.decision;
    return { behavior, updatedInput, message };
  }
  if (event === 'PreToolUse' && ['allow', 'deny'].includes(specific.permissionDecision)) {
    return { behavior: specific.permissionDecision, updatedInput: specific.updatedInput, message: specific.permissionDecisionReason };
  }
  return undefined;
}

/** Deny wins over allow; among allows the first one with an `updatedInput` wins; no decision stays undefined. */
function combine(decisions) {
  const given = decisions.filter(Boolean);
  return given.find((d) => d.behavior === 'deny') || given.find((d) => d.updatedInput !== undefined) || given[0];
}

/**
 * `fire(event, payload, {toolName, timeoutS})` runs every matching hook (a valid own `timeout` wins over `timeoutS`) and resolves
 * `{ran, decision, results}`. After `abortAll()` it runs nothing and resolves `{ran: 0}`: a session that is stopping starts no hook.
 * `fireFinal(event, payload, {capS})` is the one exception, for SessionEnd: it still runs, and no hook runs longer than `capS`,
 * whatever its own `timeout` says. `entries` come from `loadHookConfig`; `log(line)` receives one JSON-serialisable record per
 * hook run (payload hash, never the payload).
 */
function createHooks({ entries, cwd, env, log, defaultTimeoutS = DEFAULT_TIMEOUT_S }) {
  const background = new Set();
  const live = new Set();
  let closed = false;

  async function execute(event, payload, { toolName, timeoutS, capS } = {}) {
    const text = JSON.stringify(payload);
    const sha256 = crypto.createHash('sha256').update(text).digest('hex');
    const chosen = entries.filter((e) => e.event === event && matches(e.matcher, toolName));
    const runOne = async (hook) => {
      const own = validTimeout(hook.timeout);
      const wanted = own ?? timeoutS ?? defaultTimeoutS;
      const result = await runCommand(hook, text, { cwd, env, timeoutS: capS === undefined ? wanted : Math.min(wanted, capS) }, live);
      const decision = hook.async ? undefined : interpret(event, result);
      log({
        event, tool: toolName, command: hook.command, exitCode: result.exitCode, timedOut: result.timedOut, durationMs: result.durationMs, async: Boolean(hook.async), payloadSha256: sha256, decision: decision && decision.behavior,
        ...(hook.timeout !== undefined && own === undefined ? { timeoutIgnored: String(hook.timeout) } : {}),
      });
      return { hook, result, decision };
    };
    const blocking = chosen.filter((e) => !e.hook.async).map((e) => runOne(e.hook));
    for (const e of chosen.filter((x) => x.hook.async)) {
      const pending = runOne(e.hook).finally(() => background.delete(pending));
      background.add(pending);
    }
    const results = await Promise.all(blocking);
    return { ran: chosen.length, decision: combine(results.map((r) => r.decision)), results };
  }

  const fire = (event, payload, options) => (closed ? Promise.resolve({ ran: 0, decision: undefined, results: [] }) : execute(event, payload, options));
  const fireFinal = (event, payload, { capS }) => execute(event, payload, { capS });

  /** Resolves when every async hook started so far has ended (a worker waits for them before it exits). */
  const settle = () => Promise.all([...background]);

  /** Kills every hook still running, with its process group, and refuses new ones (the session is stopping). */
  function abortAll() {
    closed = true;
    for (const child of live) {
      try {
        process.kill(-child.pid, 'SIGKILL');
      } catch {
        // Already gone.
      }
    }
  }

  return { fire, fireFinal, settle, abortAll };
}

module.exports = { validTimeout, MAX_HOOK_TIMEOUT_S, loadHookConfig, hooksOfFile, matches, createHooks, interpret, combine, runCommand };
