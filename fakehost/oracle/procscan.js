'use strict';
// Reads the process table from /proc (Linux, no dependency). Nothing here interprets the processes; leftovers.js does.
// Cost: O(processes) reads; each environ and cmdline read is capped.
const fs = require('fs');
const path = require('path');

const MAX_ENVIRON_BYTES = 256 * 1024;
const MAX_CMDLINE_BYTES = 8 * 1024;

/** Reads at most `max` bytes of `file`; null when it cannot be read (the process ended, or it is not ours to read). */
function readCapped(file, max) {
  let fd;
  try {
    fd = fs.openSync(file, 'r');
    const buffer = Buffer.alloc(max);
    const n = fs.readSync(fd, buffer, 0, max, 0);
    return buffer.subarray(0, n);
  } catch {
    return null;
  } finally {
    if (fd !== undefined) fs.closeSync(fd);
  }
}

/**
 * `/proc/<pid>/stat` as `{state, ppid, pgid, sid, comm}`. The command name sits in parentheses and may itself contain spaces and
 * parentheses, so the fields after it are found from the LAST closing parenthesis.
 */
function parseStat(text) {
  const open = text.indexOf('(');
  const close = text.lastIndexOf(')');
  if (open < 0 || close < open) return null;
  const rest = text.slice(close + 2).split(' ');
  const [state, ppid, pgid, sid] = [rest[0], Number(rest[1]), Number(rest[2]), Number(rest[3])];
  if (!state || ![ppid, pgid, sid].every(Number.isInteger)) return null;
  return { comm: text.slice(open + 1, close), state, ppid, pgid, sid };
}

/** The real uid from the text of `/proc/<pid>/status`, or null. */
function parseUid(text) {
  const m = /^Uid:\s+(\d+)/m.exec(text);
  return m ? Number(m[1]) : null;
}

/**
 * `NAME=value` entries of an environ block (NUL-separated) as a Map. A block that fills `max` bytes was cut by the read cap, so its
 * last entry may be a prefix (`FAMILIAR_RUN=r1` of `FAMILIAR_RUN=r10`): it is dropped, never matched.
 */
function parseEnviron(block, max = MAX_ENVIRON_BYTES) {
  const env = new Map();
  const entries = block.toString('utf8').split('\0');
  if (block.length >= max) entries.pop();
  for (const entry of entries) {
    const eq = entry.indexOf('=');
    if (eq > 0) env.set(entry.slice(0, eq), entry.slice(eq + 1));
  }
  return env;
}

/** The command line (NUL-separated argv) as one string with spaces. */
const parseCmdline = (block) => block.toString('utf8').split('\0').filter(Boolean).join(' ');

/** One process, or null when it vanished while being read. `environ` is null when it is unreadable (not ours, or a zombie). */
function readProcess(pid, procRoot = '/proc') {
  const dir = path.join(procRoot, String(pid));
  const statBlock = readCapped(path.join(dir, 'stat'), MAX_CMDLINE_BYTES);
  if (!statBlock) return null;
  const stat = parseStat(statBlock.toString('utf8'));
  const statusBlock = readCapped(path.join(dir, 'status'), MAX_CMDLINE_BYTES);
  const environBlock = readCapped(path.join(dir, 'environ'), MAX_ENVIRON_BYTES);
  const cmdBlock = readCapped(path.join(dir, 'cmdline'), MAX_CMDLINE_BYTES);
  if (!stat || !statusBlock) return null;
  return {
    pid,
    ...stat,
    uid: parseUid(statusBlock.toString('utf8')),
    cmdline: cmdBlock ? parseCmdline(cmdBlock) : '',
    environ: environBlock && environBlock.length ? parseEnviron(environBlock) : null,
  };
}

/** Every readable process. */
function snapshot(procRoot = '/proc') {
  const out = [];
  for (const name of fs.readdirSync(procRoot)) {
    if (!/^\d+$/.test(name)) continue;
    const proc = readProcess(Number(name), procRoot);
    if (proc) out.push(proc);
  }
  return out;
}

module.exports = { MAX_ENVIRON_BYTES, snapshot, readProcess, parseStat, parseUid, parseEnviron, parseCmdline };
