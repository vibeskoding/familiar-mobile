'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { validateAgentRow, validateHookPayload, validateTranscriptRow, validateFiles, check, typeOf, SCHEMA } = require('../validate');
const { scratchDir } = require('../../test/scratch');

const row = (extra = {}) => ({ cwd: '/w', kind: 'background', startedAt: 1797857010378, id: 'e9f6747c', state: 'done', sessionId: 'e9f6747c-659d-425e-bff8-341d0f9d65d7', ...extra });
const hook = (extra = {}) => ({
  session_id: 's', transcript_path: '/t.jsonl', cwd: '/w', hook_event_name: 'PreToolUse', tool_name: 'Bash', tool_input: { command: 'ls' }, tool_use_id: 'toolu_1', ...extra,
});

test('rows of a real CLI 2.1.348 session (SPK-12 shapes) have no mismatch, extra fields included', () => {
  assert.deepEqual(validateAgentRow(row({ pid: 3432195, status: 'idle' })), []);
  assert.deepEqual(validateAgentRow(row({ state: 'blocked', status: 'waiting', waitingFor: 'permission prompt', pid: 1, extra: 'additive' })), []);
  assert.deepEqual(validateAgentRow({ kind: 'interactive', cwd: '/w', sessionId: 'u', startedAt: 1, pid: 4, status: 'busy' }), [], 'an interactive row has no id and no state');
  assert.deepEqual(validateHookPayload(hook({ effort: { level: 'medium' }, model: 'm' })), []);
  assert.deepEqual(validateTranscriptRow({ type: 'assistant', uuid: 'u', parentUuid: null, timestamp: 't', sessionId: 's', message: {} }), []);
  assert.deepEqual(validateTranscriptRow({ type: 'attachment', anything: 1 }), [], 'a row type the schema does not cover is not judged');
});

test('seeded drift is detected: a missing field, a wrong type, a renamed field, an unknown state (the SPK-12 negative controls)', () => {
  const { tool_use_id: dropped, ...missing } = hook();
  assert.deepEqual(validateHookPayload(missing), ['MISSING hook:PreToolUse.tool_use_id']);
  assert.match(validateHookPayload(hook({ tool_input: 'x' }))[0], /^TYPE hook:PreToolUse\.tool_input: got string, want object$/);
  const { session_id: renamed, ...rest } = hook();
  assert.deepEqual(validateHookPayload({ ...rest, sessionId: 's' }), ['MISSING hook:PreToolUse.session_id']);
  assert.match(validateAgentRow(row({ state: 'paused' }))[0], /^ENUM agents\.state/);
  assert.match(validateAgentRow(row({ kind: 'foreground' }))[0], /^ENUM agents\.kind/);
  assert.match(validateAgentRow(row({ startedAt: 1.5 }))[0], /TYPE agents\.startedAt: got number, want integer/);
  assert.match(validateAgentRow(row({ pid: '12' }))[0], /TYPE agents\.pid/);
});

test('a background row needs id and state; a transcript row needs its type fields; an unknown hook event is judged on the common fields only', () => {
  const { id: noId, state: noState, ...bare } = row();
  assert.deepEqual(validateAgentRow(bare), ['MISSING agents.id (required for background rows)', 'MISSING agents.state (required for background rows)']);
  assert.equal(validateTranscriptRow({ type: 'user', uuid: 'u' }).length, 5);
  assert.deepEqual(validateHookPayload({ session_id: 's', transcript_path: 't', cwd: '/', hook_event_name: 'FutureEvent' }), []);
  assert.deepEqual(validateHookPayload({ hook_event_name: 'FutureEvent' }).length, 3);
});

test('typeOf distinguishes integer, number, null, array and object', () => {
  assert.deepEqual([1, 1.5, null, [], {}, 'a', true, undefined].map(typeOf), ['integer', 'number', 'null', 'array', 'object', 'string', 'boolean', 'undefined']);
  assert.deepEqual(check({ a: null }, { a: { types: ['string', 'null'], required: true } }, 'w'), []);
  assert.deepEqual(check({}, { a: { types: ['string'], required: false } }, 'w'), []);
});

test('the schema covers every hook event and row type the stub and the plan rely on', () => {
  assert.deepEqual(Object.keys(SCHEMA.hookByEvent).sort(), ['Notification', 'PermissionRequest', 'PostToolUse', 'PreToolUse', 'SessionEnd', 'SessionStart', 'Stop']);
  assert.deepEqual(Object.keys(SCHEMA.transcriptByType).sort(), ['assistant', 'system', 'user']);
  assert.ok(SCHEMA.agentRow.enums.state.includes('failed') && SCHEMA.agentRow.enums.state.includes('blocked'), 'the raw states of the corpus');
});

test('validateFiles: agent captures in both layouts, hook files and transcript lines; broken JSON throws', () => {
  const dir = scratchDir('contract');
  const write = (name, text) => fs.writeFileSync(path.join(dir, name), text) || path.join(dir, name);
  const captures = write('captures.json', JSON.stringify([{ capture: 'a', rows: [row(), row({ state: 'paused' })] }]));
  const flat = write('flat.json', JSON.stringify([row(), row()]));
  assert.deepEqual([validateFiles('agents', [captures]).checked, validateFiles('agents', [captures]).mismatches.length], [2, 1]);
  assert.deepEqual(validateFiles('agents', [flat]), { checked: 2, mismatches: [] });
  assert.equal(validateFiles('hook', [write('h.json', JSON.stringify(hook()))]).checked, 1);
  const lines = write('t.jsonl', `${JSON.stringify({ type: 'system', uuid: 'u', timestamp: 't', subtype: 's' })}\n\n${JSON.stringify({ type: 'system' })}\n`);
  assert.equal(validateFiles('transcript', [lines]).mismatches.length, 3, 'the second row misses uuid, timestamp and subtype');
  assert.throws(() => validateFiles('agents', [write('bad.json', '{broken')]), SyntaxError);
  assert.deepEqual(validateFiles('agents', [write('notarray.json', '{"rows":[]}')]), { checked: 0, mismatches: [] });
});
