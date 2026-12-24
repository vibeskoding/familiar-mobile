'use strict';
// Scenarios are event scripts: JSON files in ../scenarios/<name>.json that say what a session does in one turn.
// The scenario of a turn is chosen by (1) FAKE_CLAUDE_SCENARIO, (2) the `scenario` file in the state folder, (3) `echo`. It is
// never taken from the prompt: what the phone sends must reach the transcript and received.txt untouched.
//
//   { "schema": 1, "name": "approve-rm", "description": "...", "permissionMode": "default", "trustsCwd": false, "steps": [ {op}, ... ] }
//
// `trustsCwd` (optional, default false) marks the session's folder trusted, so the hooks of its own `.claude/settings.json` run
// (see trust.js); without it only the hooks of the config folder do.
//
// Ops (all text may use {{prompt}}; `numbered` also {{n}}):
//   say        { text, tokens? }                         an assistant message; `tokens` is what its context then holds
//   agent      { agentType, description, prompt, tools: [{name, input, result}], running, answer }   a subagent beside the
//                                                        conversation, with its own files (subagents.js)
//   background { command, description }                  a shell command that goes on beside the conversation
//   tool       { name, input, permission, result, isError? }   permission "auto" (no dialog) or "ask" (PermissionRequest, then a dialog)
//   ask        { questions }                             AskUserQuestion: answered by a hook (updatedInput.answers) or the terminal
//   plan       { plan }                                  ExitPlanMode: approved or kept in planning by a hook or the terminal
//   compact    { trigger, preTokens, postTokens, durationMs?, summary }   a compaction boundary and summary row (shape: SPK-43)
//   sleep      { ms }                                    scripted work time, multiplied by FAKE_CLAUDE_TIME_SCALE
//   numbered   { count, everyMs, text }                  `count` assistant messages, `everyMs` apart
const fs = require('fs');
const path = require('path');
const { SCENARIO_DIR, SCENARIO_NAME } = require('./config');

const SCHEMA_VERSION = 1;
const MAX_STEPS = 2000;
const MAX_NUMBERED = 1000;
const MAX_DELAY_MS = 60 * 60 * 1000;
const MAX_FILE_BYTES = 256 * 1024;
const PERMISSION_MODES = new Set(['default', 'acceptEdits', 'plan', 'auto', 'dontAsk', 'bypassPermissions']);

const isString = (v) => typeof v === 'string';
const isCount = (v, max) => Number.isInteger(v) && v >= 0 && v <= max;
const isObject = (v) => v !== null && typeof v === 'object' && !Array.isArray(v);

const STEP_CHECKS = {
  say: (s) => isString(s.text) && (s.tokens === undefined || isCount(s.tokens, Number.MAX_SAFE_INTEGER)),
  agent: (s) => [s.agentType, s.description, s.prompt, s.answer].every(isString) && typeof s.running === 'boolean'
    && Array.isArray(s.tools) && s.tools.length > 0 && s.tools.every((t) => isString(t.name) && isObject(t.input) && isString(t.result)),
  background: (s) => isString(s.command) && isString(s.description),
  tool: (s) => isString(s.name) && isObject(s.input) && ['auto', 'ask'].includes(s.permission) && isString(s.result),
  ask: (s) => Array.isArray(s.questions) && s.questions.length > 0 && s.questions.every((q) => isString(q.question) && Array.isArray(q.options) && q.options.length > 0),
  plan: (s) => isString(s.plan),
  compact: (s) => ['manual', 'auto'].includes(s.trigger) && isCount(s.preTokens, Number.MAX_SAFE_INTEGER) && isCount(s.postTokens, s.preTokens)
    && (s.durationMs === undefined || isCount(s.durationMs, MAX_DELAY_MS)) && isString(s.summary),
  sleep: (s) => isCount(s.ms, MAX_DELAY_MS),
  numbered: (s) => isCount(s.count, MAX_NUMBERED) && isCount(s.everyMs, MAX_DELAY_MS) && isString(s.text),
};

/** Throws when `doc` is not a valid scenario named `name`; returns it otherwise. */
function validateScenario(doc, name) {
  if (!isObject(doc) || doc.schema !== SCHEMA_VERSION) throw new Error(`scenario ${name}: schema must be ${SCHEMA_VERSION}`);
  if (doc.name !== name) throw new Error(`scenario ${name}: name field is ${JSON.stringify(doc.name)}`);
  if (!PERMISSION_MODES.has(doc.permissionMode)) throw new Error(`scenario ${name}: unknown permissionMode ${JSON.stringify(doc.permissionMode)}`);
  if (doc.trustsCwd !== undefined && typeof doc.trustsCwd !== 'boolean') throw new Error(`scenario ${name}: trustsCwd must be true or false`);
  if (!Array.isArray(doc.steps) || doc.steps.length === 0 || doc.steps.length > MAX_STEPS) throw new Error(`scenario ${name}: steps must hold 1-${MAX_STEPS} items`);
  doc.steps.forEach((step, i) => {
    const check = isObject(step) && STEP_CHECKS[step.op];
    if (!check || !check(step)) throw new Error(`scenario ${name}: step ${i} is not a valid ${step && step.op} step`);
  });
  return doc;
}

/** Loads `<name>.json` from the scenario folder. */
function loadScenario(name, dir = SCENARIO_DIR) {
  if (!SCENARIO_NAME.test(name)) throw new Error(`not a scenario name: ${JSON.stringify(name)}`);
  const file = path.join(dir, `${name}.json`);
  if (!fs.existsSync(file)) throw new Error(`unknown scenario: ${name}`);
  if (fs.statSync(file).size > MAX_FILE_BYTES) throw new Error(`scenario ${name}: file too large`);
  return validateScenario(JSON.parse(fs.readFileSync(file, 'utf8')), name);
}

/** The scenario name in force: the environment, else the control file, else `echo`. */
function chooseScenarioName(config) {
  if (config.scenario) return config.scenario;
  try {
    const fromFile = fs.readFileSync(config.scenarioFile, 'utf8').trim();
    if (fromFile) return fromFile;
  } catch {
    // No control file: the default applies.
  }
  return 'echo';
}

/** The names of the shipped scenarios, sorted. */
const listScenarios = (dir = SCENARIO_DIR) => fs.readdirSync(dir).filter((f) => f.endsWith('.json')).map((f) => f.slice(0, -'.json'.length)).sort();

module.exports = { loadScenario, validateScenario, chooseScenarioName, listScenarios, SCENARIO_DIR, PERMISSION_MODES };
