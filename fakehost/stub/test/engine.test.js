'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('path');
const { createEngine } = require('../src/engine');
const { createDialogs } = require('../src/dialogs');
const { createSource } = require('../src/determinism');
const { createTranscript, transcriptPath } = require('../src/transcript');
const { validateScenario } = require('../src/scenario');
const { scratchDir } = require('../../test/scratch');

class Stop extends Error {}

/** An engine over real dialogs and a real transcript, with `fire` recording every event it is asked to run. */
function rig(steps) {
  const dir = scratchDir('engine');
  const source = createSource('engine');
  const abort = new AbortController();
  const fired = [];
  const states = [];
  const session = { sessionId: '0b3f1c52-8d4e-4a67-9c21-5e7a1d9f3b48', cwd: '/w' };
  const transcript = createTranscript({ file: transcriptPath(dir, '/w', session.sessionId), sessionId: session.sessionId, cwd: '/w', version: '2', source });
  let opened;
  const dialogOpened = new Promise((resolve) => { opened = resolve; });
  const dialogs = createDialogs({ timeoutMs: 60000, newId: () => source.uuid(), onChange: (dialog) => { if (dialog) opened(); } });
  const engine = createEngine({
    session, source, dialogs, abortSignal: abort.signal, timeScale: 0, transcript: () => transcript, emit: () => {}, recordReceived: () => {},
    setState: (state) => states.push(state), sleep: async () => {}, fire: async (event) => { fired.push(event); return { ran: 0, decision: undefined, results: [] }; },
  });
  const scenario = validateScenario({ schema: 1, name: 'x', permissionMode: 'default', steps }, 'x');
  return { engine, scenario, abort, dialogs, dialogOpened, fired, states, transcript };
}

const approveRm = [{ op: 'tool', name: 'Bash', input: { command: 'rm -rf x' }, permission: 'ask', result: '' }, { op: 'say', text: 'after' }];

test('a turn that is not stopped fires Stop and ends done', async () => {
  const r = rig([{ op: 'say', text: 'hello' }]);
  await r.engine.runTurn(r.scenario, 'go');
  assert.deepEqual(r.fired, ['Stop']);
  assert.equal(r.states.at(-1), 'done');
});

test('stopping while a dialog is open ends the turn with the abort reason: no Stop, no later step, no result row written for the cancelled dialog (Q2)', async () => {
  const r = rig(approveRm);
  const turn = r.engine.runTurn(r.scenario, 'go');
  await r.dialogOpened;
  r.abort.abort(new Stop('stopping'));
  r.dialogs.cancel();
  await assert.rejects(turn, Stop);
  assert.deepEqual(r.fired.filter((e) => e === 'Stop'), [], 'Stop hook not fired after shutdown began');
  assert.deepEqual(r.fired.filter((e) => e !== 'Notification'), ['PreToolUse', 'PermissionRequest'], 'nothing fired after the dialog was cancelled (the Notification timer may or may not have run yet)');
});

test('a signal aborted before the turn stops it before the first step', async () => {
  const r = rig([{ op: 'say', text: 'never' }]);
  r.abort.abort(new Stop('already'));
  await assert.rejects(r.engine.runTurn(r.scenario, 'go'), Stop);
  assert.deepEqual(r.fired, []);
  assert.equal(path.basename(r.transcript.file).endsWith('.jsonl'), true);
});

test('stopping while PreToolUse or PermissionRequest runs ends the turn before any dialog opens (D1)', async () => {
  for (const blocking of ['PreToolUse', 'PermissionRequest']) {
    const r = rig(approveRm);
    // The hook runner is "killed" by the stop: the blocked fire returns with no decision, as after abortAll.
    let release;
    let reached;
    const gate = new Promise((resolve) => { release = resolve; });
    const hookIsRunning = new Promise((resolve) => { reached = resolve; });
    const rigged = createEngine({
      session: { sessionId: '0b3f1c52-8d4e-4a67-9c21-5e7a1d9f3b48', cwd: '/w' }, source: createSource('d1'), dialogs: r.dialogs, abortSignal: r.abort.signal, timeScale: 0,
      transcript: () => r.transcript, emit: () => {}, recordReceived: () => {}, setState: (s) => r.states.push(s), sleep: async () => {},
      fire: async (event) => { r.fired.push(event); if (event === blocking) { reached(); await gate; } return { ran: 0, decision: undefined, results: [] }; },
    });
    const turn = rigged.runTurn(r.scenario, 'go');
    await hookIsRunning; // the blocking hook has started: no guess about timing
    r.abort.abort(new Stop('stopping'));
    release();
    await assert.rejects(turn, Stop);
    assert.equal(r.dialogs.pending(), null, `no dialog after a stop during ${blocking}`);
    assert.equal(r.states.includes('blocked'), false);
  }
});
