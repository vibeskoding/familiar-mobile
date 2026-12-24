'use strict';
// Where the stub keeps its state and how it is tuned. Every knob is an environment variable so a test can set it per ssh command.
//   CLAUDE_CONFIG_DIR             Claude config folder (settings.json, projects/)         default ~/.claude
//   FAKE_CLAUDE_STATE             stub state folder (sessions, sockets, logs)             default ~/.fake-claude
//   FAKE_CLAUDE_PTY=1             a session runs in a terminal of its own (needs `script`)  default: on when the state folder has a file `terminal`
//   FAKE_CLAUDE_TRUST_GATE=1      sessions start in a trusted folder only (trust.js)   default: on when the state folder has a file `trust-gate`
//   FAKE_CLAUDE_VERSION           printed by `claude --version`                           default 2.1.348
//   FAKE_CLAUDE_SCENARIO          scenario of new turns (see scenario.js)                 default: the `scenario` file, else `echo`
//   FAKE_CLAUDE_TIME_SCALE        multiplier of every scripted delay; 0 = no waiting      default 1
//   FAKE_CLAUDE_MODES             modes Shift+Tab steps through, comma separated         default default,acceptEdits,plan
//   FAKE_CLAUDE_SCENARIO_DIR      folder of scenario files, an absolute path              default: the shipped scenarios
//   FAKE_CLAUDE_SEED              when set, ids and timestamps are deterministic
//   FAKE_CLAUDE_DIALOG_TIMEOUT_S  a pending dialog nobody answers is denied after this    default 300
//   FAKE_CLAUDE_MAX_LIFETIME_S    a session worker ends itself after this                 default 900
//   FAKE_CLAUDE_ATTACH_TIMEOUT_S  `attach` gives up when the worker shows no screen        default 10
const os = require('os');
const path = require('path');
const { MS_PER_S } = require('../../lib/wait');

const DEFAULTS = Object.freeze({ version: '2.1.348', timeScale: 1, dialogTimeoutS: 300, maxLifetimeS: 900, attachTimeoutS: 10 });
const SCENARIO_NAME = /^[a-z][a-z0-9-]{0,40}$/;
const SCENARIO_DIR = path.join(__dirname, '..', 'scenarios');

/** A finite number >= 0 from `raw`, or `fallback` when `raw` is unset; anything else is a configuration error. */
function nonNegative(name, raw, fallback) {
  if (raw === undefined || raw === '') return fallback;
  const value = Number(raw);
  if (!Number.isFinite(value) || value < 0) throw new Error(`${name} must be a number >= 0, got ${JSON.stringify(raw)}`);
  return value;
}

/** The scenario folder: the shipped one, or an absolute folder named by the environment. */
function scenarioDirOf(raw) {
  if (raw === undefined || raw === '') return SCENARIO_DIR;
  if (!path.isAbsolute(raw) || raw.includes('\0')) throw new Error('FAKE_CLAUDE_SCENARIO_DIR must be an absolute path');
  return raw;
}

function resolveConfig(env = process.env, home = os.homedir()) {
  const stateDir = env.FAKE_CLAUDE_STATE || path.join(home, '.fake-claude');
  const scenario = env.FAKE_CLAUDE_SCENARIO;
  if (scenario !== undefined && !SCENARIO_NAME.test(scenario)) throw new Error(`FAKE_CLAUDE_SCENARIO is not a scenario name: ${JSON.stringify(scenario)}`);
  return {
    configDir: env.CLAUDE_CONFIG_DIR || path.join(home, '.claude'),
    stateDir,
    sessionsDir: path.join(stateDir, 'sessions'),
    runDir: path.join(stateDir, 'run'),
    callLog: path.join(stateDir, 'calls.jsonl'),
    hookLog: path.join(stateDir, 'hooks.jsonl'),
    workerErrorLog: path.join(stateDir, 'worker-errors.log'),
    keystrokeLog: path.join(stateDir, 'tui-events.jsonl'),
    receivedFile: path.join(stateDir, 'received.txt'),
    scenarioFile: path.join(stateDir, 'scenario'),
    terminalFile: path.join(stateDir, 'terminal'),
    scenarioDir: scenarioDirOf(env.FAKE_CLAUDE_SCENARIO_DIR),
    trustFile: path.join(stateDir, 'trusted-folders'),
    trustGate: env.FAKE_CLAUDE_TRUST_GATE === '1',
    trustGateFile: path.join(stateDir, 'trust-gate'),
    scenario,
    modes: env.FAKE_CLAUDE_MODES ? env.FAKE_CLAUDE_MODES.split(',') : undefined,
    version: env.FAKE_CLAUDE_VERSION || DEFAULTS.version,
    timeScale: nonNegative('FAKE_CLAUDE_TIME_SCALE', env.FAKE_CLAUDE_TIME_SCALE, DEFAULTS.timeScale),
    seed: env.FAKE_CLAUDE_SEED,
    dialogTimeoutMs: nonNegative('FAKE_CLAUDE_DIALOG_TIMEOUT_S', env.FAKE_CLAUDE_DIALOG_TIMEOUT_S, DEFAULTS.dialogTimeoutS) * MS_PER_S,
    attachTimeoutMs: nonNegative('FAKE_CLAUDE_ATTACH_TIMEOUT_S', env.FAKE_CLAUDE_ATTACH_TIMEOUT_S, DEFAULTS.attachTimeoutS) * MS_PER_S,
    maxLifetimeMs: nonNegative('FAKE_CLAUDE_MAX_LIFETIME_S', env.FAKE_CLAUDE_MAX_LIFETIME_S, DEFAULTS.maxLifetimeS) * MS_PER_S,
  };
}

module.exports = { resolveConfig, SCENARIO_NAME, SCENARIO_DIR, DEFAULTS };
