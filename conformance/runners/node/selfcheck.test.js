'use strict';
// The corpus must be able to fail: each mutant of the reference implementation below must be caught by the named cases
// (true positives), and the unmodified reference must be caught by none (no false positives).
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('path');
const reference = require('../../reference/model');
const { loadCorpus } = require('./corpus');
const { failures } = require('./harness');

const suites = loadCorpus(path.resolve(__dirname, '..', '..'));
const failedIds = (adapter) => failures(adapter, suites).map((f) => `${f.function}/${f.id}`).sort();

test('the reference implementation passes every case', () => {
  assert.deepEqual(failedIds(reference), []);
});

test('mutant: project dir encoding by code point is caught by the astral cases', () => {
  const mutant = { ...reference, encodeProjectDir: (dir) => String(dir).replace(/[^A-Za-z0-9]/gu, '-') };
  assert.deepEqual(failedIds(mutant), ['encodeProjectDir/astral-emoji-is-two-dashes', 'encodeProjectDir/mixed-unicode']);
});

test('mutant: ASCII-only whitespace in cleanName is caught by the Unicode whitespace cases', () => {
  const clean = (name) => String(name ?? '').replace(/[ \t\n\r\f\v]+/g, ' ').replace(/[\u0000-\u001f\u007f-\u009f]/g, '').trim();
  const mutant = { ...reference, cleanName: clean };
  const caught = failedIds(mutant);
  for (const id of ['no-break-space-is-whitespace', 'ideographic-space-is-whitespace', 'line-separator-is-whitespace', 'bom-is-whitespace', 'zero-width-space-removed']) {
    assert.ok(caught.includes(`cleanName/${id}`), id);
  }
});

test('mutant: a raw failed state mapped to working is caught', () => {
  const mutant = { ...reference, stateOf: (s) => (s && s.state === 'failed' ? 'working' : reference.stateOf(s)) };
  assert.deepEqual(failedIds(mutant), [
    'stateOf/continued-failed-job-is-rewound',
    'stateOf/raw-failed',
    'stateOf/raw-failed-with-pid',
    'stateOf/rewound-ignored-for-background',
  ]);
});

test('mutant: a raw failed or stopped state overruled by the process id is caught', () => {
  const overruled = (s) => s && s.kind === 'background' && (s.state === 'failed' || s.state === 'stopped') && s.pid;
  const mutant = { ...reference, stateOf: (s) => (overruled(s) ? 'working' : reference.stateOf(s)) };
  assert.deepEqual(failedIds(mutant), [
    'stateOf/continued-job-with-negative-pid-is-rewound',
    'stateOf/continued-job-with-process-stays-stopped',
    'stateOf/raw-failed-with-pid',
    'stateOf/raw-stopped-with-pid',
  ]);
});

test('mutant: a continued job record that overrides a waiting or working state is caught', () => {
  const eager = (s) => (s && s.kind === 'background' && s.continued === true && s.rewoundTo && !s.pid ? 'rewound' : reference.stateOf(s));
  assert.deepEqual(failedIds({ ...reference, stateOf: eager }), [
    'stateOf/continued-job-blocked-stays-waiting',
    'stateOf/continued-job-busy-stays-working',
    'stateOf/continued-job-waiting-for-stays-waiting',
    'stateOf/continued-job-waiting-stays-waiting',
    'stateOf/continued-job-working-stays-working',
    'stateOf/panel-beats-continued',
  ]);
});

test('mutant: a Unicode-aware word boundary after the attach id is caught', () => {
  const mutant = { ...reference, attachIdFrom: (text) => (/claude attach ([0-9a-f]{6,64})(?![\p{L}\p{N}_])/u.exec(String(text || '')) || [])[1] };
  assert.deepEqual(failedIds(mutant), ['attachIdFrom/non-ascii-letter-after-id-ends-it']);
});

test('mutant: a name cap of 200 code units is caught by the no-cap cases', () => {
  const capped = (name) => reference.cleanName(name).slice(0, 200).trim();
  assert.deepEqual(failedIds({ ...reference, cleanName: capped }), [
    'cleanName/emoji-300-code-units-are-kept',
    'cleanName/length-201-is-kept',
    'cleanName/length-300-is-kept',
    'cleanName/length-5000-is-kept',
    'cleanName/space-at-the-old-limit-is-collapsed-not-cut',
    'cleanName/surrogate-pair-at-the-old-limit-is-kept',
  ]);
});

test('mutant: a non-zero integer instead of a positive safe integer as pid is caught', () => {
  const nonZero = (s) => (s && s.kind === 'background' && Number.isInteger(s.pid) && s.pid !== 0 && s.pid <= 0 && !s.state ? 'working' : reference.stateOf(s));
  assert.deepEqual(failedIds({ ...reference, stateOf: nonZero }), ['stateOf/pid-negative-is-no-process']);
  const unbounded = (s) => (s && s.kind === 'background' && s.pid === 2 ** 53 && !s.state ? 'working' : reference.stateOf(s));
  assert.deepEqual(failedIds({ ...reference, stateOf: unbounded }), ['stateOf/pid-two-to-the-53-is-no-process']);
});

test('mutant: pid 0 counted as a process is caught', () => {
  const mutant = { ...reference, stateOf: (s) => (s && s.kind === 'background' && s.pid === 0 && !s.state && !s.status ? 'working' : reference.stateOf(s)) };
  assert.deepEqual(failedIds(mutant), ['stateOf/pid-zero-is-no-process']);
});

test('mutant: a session id whose dashes are not checked is caught', () => {
  const lax = (id) => typeof id === 'string' && /^[0-9a-f-]{36}$/i.test(id);
  const mutant = { ...reference, renameArgs: (id, name) => (lax(id) && reference.cleanName(name) ? ['--resume', id, '--bg', '--', `/rename ${reference.cleanName(name)}`] : reference.renameArgs(id, name)) };
  assert.deepEqual(failedIds(mutant), ['renameArgs/bad-id-dashes-shifted', 'renameArgs/bad-id-hex-in-dash-position']);
});

test('mutant: truthiness instead of types in stateOf is caught by the wrong-type cases', () => {
  const truthy = (s) => {
    if (!s) return 'saved';
    if (s.inPanel || s.inOtherWindow) return 'panel';
    if (s.kind !== 'background') return s.rewoundTo ? 'rewound' : new Map([['done', 'done'], ['failed', 'stopped'], ['waiting', 'waiting'], ['interrupted', 'interrupted']]).get(s.endState) || 'saved';
    const state = (() => {
      if (s.status === 'waiting' || s.waitingFor || s.state === 'blocked') return 'waiting';
      if (s.state === 'working' || s.status === 'busy') return 'working';
      if (s.state === 'failed' || s.state === 'stopped') return 'stopped';
      if (s.state === 'done') return 'done';
      return s.pid ? 'working' : 'stopped';
    })();
    return s.continued && s.rewoundTo && !s.pid && state !== 'working' && state !== 'waiting' ? 'rewound' : state;
  };
  assert.deepEqual(failedIds({ ...reference, stateOf: truthy }), [
    'stateOf/continued-job-with-negative-pid-is-rewound',
    'stateOf/pid-negative-is-no-process',
    'stateOf/pid-two-to-the-53-is-no-process',
    'stateOf/wrong-type-continued-number-is-absent',
    'stateOf/wrong-type-continued-string-is-absent',
    'stateOf/wrong-type-in-other-window-flag-is-absent',
    'stateOf/wrong-type-in-panel-flag-is-absent',
    'stateOf/wrong-type-pid-boolean-is-no-process',
    'stateOf/wrong-type-pid-fractional-is-no-process',
    'stateOf/wrong-type-pid-string-is-no-process',
    'stateOf/wrong-type-rewound-to-is-absent',
    'stateOf/wrong-type-waiting-for-is-absent',
    'stateOf/wrong-type-waiting-for-object-is-absent',
  ]);
});

test('mutant: a truthy fold and a stringified row name are caught by the wrong-type cases', () => {
  const folded = (dirName, cwds, fold) => reference.cwdForProjectDir(dirName, cwds, Boolean(fold));
  assert.deepEqual(failedIds({ ...reference, cwdForProjectDir: folded }), ['cwdForProjectDir/wrong-type-fold-is-false']);
  const named = (s, prompt) => reference.moveToBackgroundArgs({ ...s, name: s.name === undefined ? s.name : `${s.name}` }, prompt);
  assert.deepEqual(failedIds({ ...reference, moveToBackgroundArgs: named }), ['moveToBackgroundArgs/wrong-type-name-is-absent']);
});

test('mutant: an unbounded attach id is caught at 65 digits', () => {
  const mutant = { ...reference, attachIdFrom: (text) => (/claude attach ([0-9a-f]{6,})/.exec(String(text || '')) || [])[1] };
  assert.deepEqual(failedIds(mutant), ['attachIdFrom/embedded-in-longer-word-rejected', 'attachIdFrom/sixty-five-too-long']);
});

test('mutants: a name as two argv elements, or dropped for a leading dash, is caught', () => {
  const twoElements = (prompt, name) => reference.newSessionArgs(prompt, name).flatMap((a) => (a.startsWith('--name=') ? ['--name', a.slice('--name='.length)] : [a]));
  const split = failedIds({ ...reference, newSessionArgs: twoElements });
  for (const id of ['name-and-flag-like-prompt', 'name-dash-is-kept', 'name-with-equals-is-one-element', 'name-300-characters-is-passed-in-full']) assert.ok(split.includes(`newSessionArgs/${id}`), id);
  const dropDash = (prompt, name) => reference.newSessionArgs(prompt, reference.cleanName(name).startsWith('-') ? '' : name);
  assert.deepEqual(failedIds({ ...reference, newSessionArgs: dropDash }), ['newSessionArgs/name-dash-after-trim-is-kept', 'newSessionArgs/name-dash-is-kept']);
});

test('mutant: parseAgents that keeps non-object entries is caught', () => {
  const mutant = { ...reference, parseAgents: (out) => (reference.parseAgents(out), JSON.parse(out)) };
  assert.deepEqual(failedIds(mutant), ['parseAgents/drops-array-entries', 'parseAgents/drops-non-objects', 'parseAgents/nesting-at-the-limit-is-valid']);
});

test('mutant: parseAgents that keeps nested arrays as entries is caught', () => {
  const mutant = { ...reference, parseAgents: (out) => (reference.parseAgents(out), JSON.parse(out).filter((e) => e && typeof e === 'object')) };
  assert.deepEqual(failedIds(mutant), ['parseAgents/drops-array-entries', 'parseAgents/nesting-at-the-limit-is-valid']);
});

const clockMutant = (mutate) => ({ ...reference, cacheClock: (records, now, context) => mutate(reference.cacheClock, records, now, context) });
const unmarked = (records, flag, fix) => records.map((r) => (r && r[flag] === true ? { ...r, ...fix(r) } : r));

test('mutants: a cache clock that ignores the host offset or the busy state is caught', () => {
  const noOffset = clockMutant((clock, records, now, context) => clock(records, now, { ...context, hostOffsetMs: 0 }));
  assert.deepEqual(failedIds(noOffset), [
    'cacheClock/host-offset-can-make-the-cache-cold',
    'cacheClock/host-offset-moves-now-forward',
    'cacheClock/host-offset-negative-clamps-at-zero',
  ]);
  const noBusy = clockMutant((clock, records, now, context) => clock(records, now, { ...context, sessionState: undefined }));
  assert.deepEqual(failedIds(noBusy), ['cacheClock/busy-beats-compaction', 'cacheClock/busy-beats-no-usage', 'cacheClock/busy-session-is-hidden']);
});

test('mutants: a cache clock that counts subagent or failed turns, or ignores compaction, is caught', () => {
  const sidechain = clockMutant((clock, records, now, context) => clock(unmarked(records, 'isSidechain', () => ({ isSidechain: false })), now, context));
  assert.deepEqual(failedIds(sidechain), ['cacheClock/c24', 'cacheClock/sidechain-only-is-no-usage']);
  const failedTurn = clockMutant((clock, records, now, context) => clock(unmarked(records, 'isApiErrorMessage', (r) => ({ isApiErrorMessage: false, message: { ...r.message, model: 'm' } })), now, context));
  assert.deepEqual(failedIds(failedTurn), [
    'cacheClock/c22',
    'cacheClock/c23',
    'cacheClock/error-flag-with-real-model-is-skipped',
    'cacheClock/failed-turn-after-compaction-stays-hidden',
    'cacheClock/tie-with-failed-turn-keeps-the-good-record',
  ]);
  const noCompaction = clockMutant((clock, records, now, context) => clock(records.filter((r) => !(r && r.subtype === 'compact_boundary')), now, context));
  assert.deepEqual(failedIds(noCompaction), ['cacheClock/c25', 'cacheClock/compaction-without-any-response-is-hidden', 'cacheClock/failed-turn-after-compaction-stays-hidden']);
});

const shellMutant = (mutate) => ({ ...reference, shellRecord: (content) => mutate(reference.shellRecord, content) });
const withCommand = (record, change) => (record && record.kind === 'input' ? { ...record, command: change(record.command) } : record);

test('mutants: a shell record reader that trims the command is caught by the exact-text cases', () => {
  const oneSpace = shellMutant((read, content) => withCommand(read(content), (c) => (c.startsWith(' ') ? c.slice(1) : c)));
  const caught = failedIds(oneSpace);
  for (const id of ['input-simple', 'input-two-leading-spaces-are-kept', 'input-only-a-space-is-kept', 'input-trailing-space-is-kept']) assert.ok(caught.includes(`shellRecord/${id}`), id);
  assert.ok(!caught.includes('shellRecord/input-without-a-space-after-the-bang'));
  const trimmed = shellMutant((read, content) => withCommand(read(content), (c) => c.trim()));
  assert.ok(failedIds(trimmed).includes('shellRecord/input-leading-tab-is-kept'));
});

test('mutants: a shell record reader that is looser than the contract is caught', () => {
  const loose = shellMutant((read, content) => read(typeof content === 'string' ? content.trim() : content));
  assert.deepEqual(failedIds(loose), [
    'shellRecord/input-leading-space-before-the-tags-is-not-a-record',
    'shellRecord/input-trailing-newline-is-not-a-record',
    'shellRecord/output-trailing-crlf-is-not-a-record',
    'shellRecord/output-trailing-newline-is-not-a-record',
  ]);
  const blocks = shellMutant((read, content) => read(Array.isArray(content) ? content.map((b) => b.text).join('') : content));
  assert.deepEqual(failedIds(blocks), ['shellRecord/array-of-blocks-is-plain-text']);
  const noStderr = shellMutant((read, content) => (/^<bash-stdout>[^]*<\/bash-stdout>$/.test(content) && !content.includes('<bash-stderr>') ? { kind: 'output', stdout: content.slice(13, -14), stderr: '' } : read(content)));
  assert.deepEqual(failedIds(noStderr), ['shellRecord/output-stderr-tags-missing']);
});

test('mutants: a shell record reader that decodes entities is caught by the assumed cases', () => {
  const decode = (s) => s.replace(/&lt;/g, '<').replace(/&amp;/g, '&');
  const decoder = shellMutant((read, content) => {
    const r = read(content);
    if (!r) return r;
    return r.kind === 'input' ? { ...r, command: decode(r.command) } : { ...r, stdout: decode(r.stdout), stderr: decode(r.stderr) };
  });
  assert.deepEqual(failedIds(decoder), ['shellRecord/input-entities-are-kept-literal', 'shellRecord/output-entities-are-kept-literal']);
});

test('an error the corpus does not know is raised, not counted as a mismatch', () => {
  const mutant = { ...reference, parseAgents: (out) => JSON.parse(out) };
  assert.throws(() => failures(mutant, suites), SyntaxError);
});

test('mutants: a nested input tag without its closing tag, a stderr holding its own opening tag and a CRLF rewrite are caught', () => {
  const noOpenCheck = shellMutant((read, content) => {
    const record = read(content);
    if (record) return record;
    const m = /^<bash-input>([^]*)<\/bash-input>$/.exec(typeof content === 'string' ? content : '');
    return m && !m[1].includes('</bash-input>') ? { kind: 'input', command: m[1] } : null;
  });
  assert.deepEqual(failedIds(noOpenCheck), ['shellRecord/input-holding-only-an-opening-input-tag']);
  const looseStderr = shellMutant((read, content) => {
    const record = read(content);
    if (record) return record;
    const m = /^<bash-stdout>([^]*?)<\/bash-stdout><bash-stderr>([^]*)<\/bash-stderr>$/.exec(typeof content === 'string' ? content : '');
    return m && !m[1].includes('<bash-std') && !m[2].includes('</bash-stderr>') && !m[2].includes('<bash-stdout>') ? { kind: 'output', stdout: m[1], stderr: m[2] } : null;
  });
  assert.ok(failedIds(looseStderr).includes('shellRecord/output-stderr-holding-its-own-opening-tag'));
  const lf = shellMutant((read, content) => read(typeof content === 'string' ? content.replace(/\r\n/g, '\n') : content));
  assert.deepEqual(failedIds(lf), ['shellRecord/input-keeps-crlf-inside', 'shellRecord/output-keeps-crlf-inside']);
});

test('mutant: a rename that sends an empty name is caught by the empty-name cases', () => {
  const pass = { ...reference, renameArgs: (id, name) => ['--resume', reference.renameArgs(id, 'x')[1], '--bg', '--', `/rename ${reference.cleanName(name)}`] };
  const caught = failedIds(pass);
  for (const id of ['empty-name-is-refused', 'blank-name-is-refused', 'whitespace-controls-name-is-refused', 'hidden-characters-only-name-is-refused', 'null-name-is-refused']) assert.ok(caught.includes(`renameArgs/${id}`), id);
});

const workingMutant = (mutate) => ({ ...reference, workingClock: (records, now, context) => mutate(reference.workingClock, records, now, context) });

test('mutants: a working clock that ignores the flag, or reads it by truthiness, is caught', () => {
  const never = workingMutant((clock, records, now, context) => clock(records, now, { ...context, working: false }));
  const neverFailed = failedIds(never);
  for (const id of ['working-known-1h-ttl-last-reply-two-hours-old-is-the-full-hour', 'working-without-any-timestamp-is-the-default-full-lifetime']) assert.ok(neverFailed.includes(`workingClock/${id}`), id);
  const truthy = workingMutant((clock, records, now, context) => clock(records, now, context && { ...context, working: Boolean(context.working) }));
  assert.deepEqual(failedIds(truthy).filter((id) => id.startsWith('workingClock/working-flag-as-')).length, 6);
  const noError = workingMutant((clock, records, now, context) => clock(records.map((r) => (r && r.isApiErrorMessage === true ? { ...r, isApiErrorMessage: false } : r)), now, context));
  assert.ok(failedIds(noError).includes('workingClock/failed-turn-api-error-reply-is-skipped'));
});

test('mutant: a working clock that needs a timestamp on the real reply is caught', () => {
  const { parseTimestamp } = require('../../reference/cacheClock');
  const stamped = (r) => !(r && r.type === 'assistant' && parseTimestamp(r.timestamp) === undefined);
  const needsStamp = workingMutant((clock, records, now, context) => clock(context && context.working === true ? records.filter(stamped) : records, now, context));
  assert.deepEqual(failedIds(needsStamp), [
    'workingClock/working-a-reply-with-an-offset-timestamp-is-the-default-full-lifetime',
    'workingClock/working-a-reply-without-a-timestamp-keeps-its-written-lifetime',
    'workingClock/working-a-reply-without-a-timestamp-without-tokens-is-hidden',
    'workingClock/working-without-any-timestamp-is-the-default-full-lifetime',
  ]);
});
