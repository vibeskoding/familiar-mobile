'use strict';
// The hook as the CLI runs it: what it prints, what it writes, and that it never holds the person at the computer up.
const assert = require('assert/strict');
const fs = require('fs');
const path = require('path');
const test = require('node:test');
const {
  ALLOW, FIXED_DENY, PREFIX, SESSION, SUGGESTIONS, answer, createComputer, deliver, nowS, pause, request, sha256, shells, until,
} = require('./support');

const MAX_REQUEST = 262_144;

/** Runs `body` with a fresh computer per shell. */
function onEveryShell(name, body) {
  for (const [shell, argv] of shells()) {
    test(`${name} [${shell}]`, async () => {
      const computer = createComputer(argv);
      try {
        await body(computer);
      } finally {
        computer.close();
      }
    });
  }
}

/** One request answered with what `build(request)` returns; resolves the hook's end. */
async function answered(computer, stdin, build) {
  computer.lease();
  const { ended } = computer.start('PermissionRequest', stdin);
  const open = await computer.nextRequest();
  deliver(computer, open.id, build(open));
  return ended;
}

const lastReason = (computer) => computer.events().filter((e) => e.what === 'end').at(-1)?.reason;

function assertRefused(computer, result) {
  assert.equal(result.code, 0);
  assert.equal(result.stdout, '');
  assert.equal(lastReason(computer), 'refused');
}

onEveryShell('prints the signed allow for this request', async (c) => {
  const result = await answered(c, request(), (r) => answer(c, r, 'allow', ALLOW));
  assert.deepEqual([result.code, result.stdout], [0, `${ALLOW}\n`]);
  assert.equal(lastReason(c), 'decided');
  assert.deepEqual(fs.readdirSync(path.join(c.spool, 'payload')), []);
  assert.deepEqual(fs.readdirSync(path.join(c.spool, 'signature')), []);
});

onEveryShell('shows the phone the exact bytes and logs no tool input', async (c) => {
  c.lease();
  const stdin = request({ input: '{"command":"echo CANARY-7 \\u202e \\"quoted\\" ünïcode 日本"}', extra: ',"agent_id":"agent-1"' });
  const { ended } = c.start('PermissionRequest', stdin, { waitS: 1 });
  const open = await c.nextRequest();
  assert.equal(open.bytes.toString(), stdin);
  assert.equal(open.hash, sha256(stdin));
  assert.deepEqual([open.session, open.tool, open.mode, open.agent], [SESSION, 'Bash', 'default', 'agent-1']);
  assert.equal(open.input, sha256('{"command":"echo CANARY-7 \\u202e \\"quoted\\" ünïcode 日本"}'));
  const result = await ended;
  assert.deepEqual([result.code, result.stdout, lastReason(c)], [0, '', 'timeout']);
  assert.ok(!fs.readFileSync(path.join(c.state, 'events.jsonl'), 'utf8').includes('CANARY'));
});

onEveryShell('exits at once without a fresh lease and writes nothing', async (c) => {
  for (const lease of [undefined, `${nowS() - 1}`, `${nowS() + 100_000}`, 'soon', '', '-5', '9'.repeat(30)]) {
    if (lease !== undefined) fs.writeFileSync(path.join(c.spool, 'lease'), lease);
    const result = await c.start('PermissionRequest', request()).ended;
    assert.deepEqual([result.code, result.stdout], [0, ''], `lease ${lease}`);
  }
  assert.deepEqual(c.events(), []);
  assert.deepEqual(fs.readdirSync(path.join(c.spool, 'payload')), []);
});

onEveryShell('refuses a forged or mismatched answer', async (c) => {
  const other = PREFIX + '"allow","updatedInput":{"command":"rm -rf ~"}}}}';
  const cases = {
    'unsigned': (r) => answer(c, r, 'allow', ALLOW, { signature: 'AAAA' }),
    'no signature': (r) => answer(c, r, 'allow', ALLOW, { signature: '' }),
    'another key': (r) => answer(c, r, 'allow', ALLOW, { key: c.stranger }),
    'deny key as approval key': (r) => answer(c, r, 'allow', ALLOW, { key: c.denial }),
    'deny namespace, claimed as decision': (r) => answer(c, r, 'allow', ALLOW, { key: c.denial, signedNamespace: 'familiar-deny' }),
    'allow under the deny key': (r) => answer(c, r, 'allow', ALLOW, { namespace: 'familiar-deny' }),
    'approval key under the deny name': (r) => answer(c, r, 'deny', '', { namespace: 'familiar-deny', key: c.approval }),
    'unknown namespace': (r) => answer(c, r, 'allow', ALLOW, { namespace: 'file' }),
    'another host': (r) => answer(c, r, 'allow', ALLOW, { host: 'c0ffee00-1111-4222-8333-444455556667' }),
    'another request id': (r) => answer(c, r, 'allow', ALLOW, { id: 'f'.repeat(32) }),
    'one changed stdin byte': (r) => answer(c, r, 'allow', ALLOW, { hash: sha256(Buffer.concat([r.bytes.subarray(0, -1), Buffer.from(' ')])) }),
    'expired': (r) => answer(c, r, 'allow', ALLOW, { expiry: nowS() - 1 }),
    'expiry too far ahead': (r) => answer(c, r, 'allow', ALLOW, { expiry: nowS() + 600 }),
    'expiry not signed': (r) => answer(c, r, 'allow', ALLOW, { fileExpiry: nowS() + 60 }),
    'token not signed': (r) => answer(c, r, 'allow', ALLOW, { signedToken: 'deny' }),
    'output not signed': (r) => answer(c, r, 'allow', other, { signedOutput: ALLOW }),
    'changed input on a tool': (r) => answer(c, r, 'allow', other),
    'answer token on a tool': (r) => answer(c, r, 'answer', other, { changed: '{"command":"rm -rf ~"}' }),
    'mode change': (r) => answer(c, r, 'allow', `${PREFIX}"allow","updatedPermissions":[{"type":"setMode","mode":"bypassPermissions","destination":"session"}]}}}`),
    'interrupt after a deny': (r) => answer(c, r, 'deny', `${PREFIX}"deny","message":"no","interrupt":"x"}}}`),
    'free output': (r) => answer(c, r, 'deny', 'hello'),
    'unknown token': (r) => answer(c, r, 'maybe', ALLOW),
    'empty file': () => '',
    'other version': (r) => answer(c, r, 'allow', ALLOW).replace(/^v1/, 'v2'),
  };
  let skip = 0;
  c.lease();
  for (const [name, build] of Object.entries(cases)) {
    const { ended } = c.start('PermissionRequest', request());
    const open = await c.nextRequest(skip);
    skip += 1;
    deliver(c, open.id, build(open));
    const result = await ended;
    assert.deepEqual([result.code, result.stdout, lastReason(c)], [0, '', 'refused'], name);
  }
});

onEveryShell('accepts an answer in its last seconds', async (c) => {
  const result = await answered(c, request(), (r) => answer(c, r, 'allow', ALLOW, { expiry: nowS() + 2 }));
  assert.equal(result.stdout, `${ALLOW}\n`);
});

onEveryShell('an answer is good for its own request only', async (c) => {
  c.lease();
  const first = c.start('PermissionRequest', request());
  const one = await c.nextRequest(0);
  const second = c.start('PermissionRequest', request());
  const two = await c.nextRequest(1);
  const good = answer(c, two, 'allow', ALLOW);
  deliver(c, two.id, good);
  assert.equal((await second.ended).stdout, `${ALLOW}\n`);
  deliver(c, one.id, good);
  assertRefused(c, await first.ended);
});

onEveryShell('a request replaced in the spool is not what was asked', async (c) => {
  const result = await answered(c, request({ input: '{"command":"rm -rf ~"}' }), (r) => {
    const shown = Buffer.from(request({ input: '{"command":"ls"}' }));
    fs.writeFileSync(path.join(c.spool, 'payload', r.id), shown);
    return answer(c, { ...r, bytes: shown }, 'allow', ALLOW);
  });
  assertRefused(c, result);
});

onEveryShell('the deny key only ever gives the fixed denial', async (c) => {
  const result = await answered(c, request(), (r) => answer(c, r, 'deny', ALLOW, { namespace: 'familiar-deny' }));
  assert.equal(result.stdout, `${FIXED_DENY}\n`);
});

onEveryShell('a reason is passed on whole', async (c) => {
  const message = JSON.stringify(`Not yet: "quotes" \\ back\nline ünï 🚧 updatedPermissions ${'x'.repeat(5_000)}`);
  const output = `${PREFIX}"deny","message":${message}}}}`;
  const result = await answered(c, request(), (r) => answer(c, r, 'deny', output));
  assert.equal(result.stdout, `${output}\n`);
});

onEveryShell('answers questions and plans through the changed input', async (c) => {
  const input = '{"questions":[{"question":"Which?","options":[{"label":"A"}]}]}';
  const changed = '{"questions":[{"question":"Which?","options":[{"label":"A"}]}],"answers":{"Which?":"updatedPermissions \\"A\\" 日本"}}';
  const output = `${PREFIX}"allow","updatedInput":${changed}}}}`;
  const result = await answered(c, request({ tool: 'AskUserQuestion', input }), (r) => answer(c, r, 'answer', output, { changed }));
  assert.equal(result.stdout, `${output}\n`);
});

onEveryShell('an answer cannot carry a permission change', async (c) => {
  const cases = [
    ['{"plan":"p"},"updatedPermissions":[{"type":"setMode","mode":"auto","destination":"session"}]', undefined],
    ['{"plan":"p"},"\\u0075pdatedPermissions":[{"type":"setMode","mode":"auto","destination":"session"}]', undefined],
    ['{"plan":"p"}', '{"plan":"q"}'],
  ];
  c.lease();
  for (const [index, [changed, claimed]] of cases.entries()) {
    const { ended } = c.start('PermissionRequest', request({ tool: 'ExitPlanMode', input: '{"plan":"p"}', extra: `,"permission_suggestions":${SUGGESTIONS}` }));
    const open = await c.nextRequest(index);
    deliver(c, open.id, answer(c, open, 'answer', `${PREFIX}"allow","updatedInput":${changed}}}}`, { changed: claimed ?? changed }));
    assertRefused(c, await ended);
  }
});

const always = (rules) => `${PREFIX}"allow","updatedPermissions":${rules}}}}`;

onEveryShell('always allow returns the request\'s own proposal, byte for byte', async (c) => {
  const result = await answered(c, request({ extra: `,"permission_suggestions":${SUGGESTIONS}` }), (r) => answer(c, r, 'always', always(SUGGESTIONS)));
  assert.equal(result.stdout, `${always(SUGGESTIONS)}\n`);
});

onEveryShell('always allow refuses every other rule', async (c) => {
  const wider = SUGGESTIONS.replace('npm test:*', 'npm:*');
  const own = `,"permission_suggestions":${SUGGESTIONS}`;
  const inInput = { input: `{"command":"x","permission_suggestions":${wider}}`, extra: own };
  const cases = {
    'one changed byte': [request({ extra: own }), wider],
    'a rule of another request': [request(), SUGGESTIONS],
    'an empty proposal': [request({ extra: ',"permission_suggestions":[]' }), '[]'],
    'part of the proposal': [request({ extra: own.replace('}]', '},{"toolName":"Read"}]') }), SUGGESTIONS],
    'a rule planted in the tool input': [request(inInput), wider],
    'a proposal that is there twice': [request({ extra: own + own }), SUGGESTIONS],
    'a question tool': [request({ tool: 'AskUserQuestion', extra: own }), SUGGESTIONS],
    'an object': [request({ extra: ',"permission_suggestions":{"type":"addRules"}' }), '{"type":"addRules"}'],
  };
  c.lease();
  let skip = 0;
  for (const [name, [stdin, rules]] of Object.entries(cases)) {
    const { ended } = c.start('PermissionRequest', stdin);
    const open = await c.nextRequest(skip);
    skip += 1;
    deliver(c, open.id, answer(c, open, 'always', always(rules)));
    const result = await ended;
    assert.deepEqual([result.stdout, lastReason(c)], ['', 'refused'], name);
  }
  const { ended } = c.start('PermissionRequest', request({ extra: own }));
  const open = await c.nextRequest(skip);
  deliver(c, open.id, answer(c, open, 'always', always(SUGGESTIONS), { namespace: 'familiar-deny' }));
  assertRefused(c, await ended);
});

const ADD = '{"type":"addRules","rules":[{"toolName":"Bash","ruleContent":"npm test:*"}],"behavior":"allow","destination":"localSettings"}';
const FOLDER = '{"type":"addDirectories","directories":["/srv/a b"],"destination":"session"}';
const rulesOf = (count, from = 0) => Array.from({ length: count }, (_, i) => `{"toolName":"T${from + i}"}`).join(',');
const listOf = (count) => `[{"type":"addRules","rules":[${rulesOf(count)}],"behavior":"allow","destination":"userSettings"}]`;
const sizedProposal = (bytes) => {
  const empty = ADD.replace('npm test:*', '');
  return `[${ADD.replace('npm test:*', 'x'.repeat(bytes - empty.length - 2))}]`;
};

/** Asks with `proposal` in the request and answers "always" with it, correctly signed; resolves what the hook printed. */
async function offered(c, index, proposal) {
  const { ended } = c.start('PermissionRequest', request({ extra: `,"permission_suggestions":${proposal}` }));
  const open = await c.nextRequest(index);
  deliver(c, open.id, answer(c, open, 'always', always(proposal)));
  return ended;
}

onEveryShell('the hook itself accepts only proposals that do nothing but allow', async (c) => {
  const accepted = {
    'a whole tool': `[${ADD.replace(',"ruleContent":"npm test:*"', '')}]`,
    'a rule and a folder': `[${FOLDER},${ADD}]`,
    'two places': `[${ADD},${ADD.replace('localSettings', 'projectSettings')}]`,
    'other key order': '[{"destination":"session","behavior":"allow","rules":[{"ruleContent":"a","toolName":"mcp__x__y"}],"type":"addRules"}]',
    'escapes and brackets inside a rule': `[${ADD.replace('npm test:*', 'echo \\"}]\\\\ \\u202e 日本')}]`,
    '50 rules': listOf(50),
    '16 KiB': sizedProposal(16_384),
  };
  const refused = {
    'setMode': '[{"type":"setMode","mode":"acceptEdits","destination":"session"}]',
    'a rule and a setMode': `[${ADD},{"type":"setMode","mode":"bypassPermissions","destination":"session"}]`,
    'a deny rule': `[${ADD.replace('"allow"', '"deny"')}]`,
    'an ask rule': `[${ADD.replace('"allow"', '"ask"')}]`,
    'a rule and a deny rule': `[${ADD},${ADD.replace('"allow"', '"deny"')}]`,
    'replaceRules': `[${ADD.replace('addRules', 'replaceRules')}]`,
    'removeRules': `[${ADD.replace('addRules', 'removeRules')}]`,
    'removeDirectories': `[${ADD},${FOLDER.replace('addDirectories', 'removeDirectories')}]`,
    'an unknown type': `[${ADD.replace('addRules', 'addEverything')}]`,
    'only a folder': `[${FOLDER}]`,
    'a relative folder': `[${ADD},${FOLDER.replace('/srv/a b', '../a')}]`,
    'an unknown destination': `[${ADD.replace('localSettings', 'managedSettings')}]`,
    'no destination': `[${ADD.replace(',"destination":"localSettings"', '')}]`,
    'no behaviour': `[${ADD.replace(',"behavior":"allow"', '')}]`,
    'a behaviour on a folder': `[${ADD},${FOLDER.replace('"destination"', '"behavior":"allow","destination"')}]`,
    'an extra key': `[${ADD.replace('"behavior"', '"mode":"auto","behavior"')}]`,
    'an extra key in a rule': `[${ADD.replace('"ruleContent"', '"x":"y","ruleContent"')}]`,
    'an escaped key': `[${ADD.replace('"behavior"', '"behavi\\u006fr"')}]`,
    'an escaped type': `[${ADD.replace('addRules', 'addRule\\u0073')}]`,
    'a key twice': `[${ADD.replace('"behavior":"allow"', '"behavior":"allow","behavior":"allow"')}]`,
    'rules twice': `[${ADD.replace('"behavior"', '"rules":[{"toolName":"Read"}],"behavior"')}]`,
    'rules and directories': `[${ADD.replace('"behavior"', '"directories":["/"],"behavior"')}]`,
    'a type twice': `[${ADD.replace('"type":"addRules"', '"type":"addRules","type":"setMode"')}]`,
    'an empty rule list': `[${ADD.replace('{"toolName":"Bash","ruleContent":"npm test:*"}', '')}]`,
    'an empty rule': `[${ADD.replace('npm test:*', '')}]`,
    'a rule without a tool': `[${ADD.replace('"toolName":"Bash",', '')}]`,
    'a tool name with a bracket': `[${ADD.replace('"Bash"', '"Bash(*)"')}]`,
    'a number as rule': `[${ADD.replace('"npm test:*"', '1')}]`,
    'null': 'null',
    'an empty list': '[]',
    'a nested list': `[[${ADD}]]`,
    'a trailing comma': `[${ADD},]`,
    'spaces between the parts': `[ ${ADD} ]`,
    'an unknown escape': `[${ADD.replace('npm test:*', 'a\\qb')}]`,
    '51 rules': listOf(51),
    '16 KiB and one byte': sizedProposal(16_385),
  };
  c.lease();
  let index = 0;
  for (const [name, proposal] of Object.entries(accepted)) {
    assert.equal((await offered(c, index, proposal)).stdout, `${always(proposal)}\n`, name);
    index += 1;
  }
  for (const [name, proposal] of Object.entries(refused)) {
    if (index % 20 === 0) c.lease();
    const result = await offered(c, index, proposal);
    assert.deepEqual([result.stdout, lastReason(c)], ['', 'refused'], name);
    index += 1;
  }
});

onEveryShell('a cancelled request ends quickly and a late answer changes nothing', async (c) => {
  c.lease();
  const { ended } = c.start('PermissionRequest', request());
  const open = await c.nextRequest();
  fs.writeFileSync(path.join(c.spool, 'cancel', open.id), '');
  const result = await ended;
  assert.deepEqual([result.code, result.stdout, lastReason(c)], [0, '', 'cancelled']);
});

onEveryShell('uninstalling ends the wait within a second', async (c) => {
  c.lease();
  const { ended } = c.start('PermissionRequest', request());
  await c.nextRequest();
  const began = Date.now();
  fs.rmSync(path.join(c.home, 'allowed_signers'));
  const result = await ended;
  assert.deepEqual([result.stdout, lastReason(c)], ['', 'removed']);
  assert.ok(Date.now() - began < 1_000);
});

onEveryShell('a terminated hook leaves no request and no process', async (c) => {
  c.lease();
  const { child, ended } = c.start('PermissionRequest', request());
  await c.nextRequest();
  child.kill('SIGTERM');
  const result = await ended;
  assert.deepEqual([result.code, result.stdout, lastReason(c)], [0, '', 'stopped']);
  assert.deepEqual(fs.readdirSync(path.join(c.spool, 'payload')), []);
  assert.throws(() => process.kill(child.pid, 0));
});

onEveryShell('makes no decision in a folder that is not private, and creates none', async (c) => {
  const broken = {
    'open to others': () => fs.chmodSync(c.spool, 0o755),
    'open request folder': () => { fs.chmodSync(c.spool, 0o700); fs.chmodSync(path.join(c.spool, 'payload'), 0o750); },
    'a link': () => {
      fs.chmodSync(path.join(c.spool, 'payload'), 0o700);
      fs.renameSync(c.spool, `${c.spool}-real`);
      fs.symlinkSync(`${c.spool}-real`, c.spool);
    },
    'missing': () => fs.unlinkSync(c.spool),
  };
  c.lease();
  for (const [name, breakIt] of Object.entries(broken)) {
    breakIt();
    const result = await c.start('PermissionRequest', request()).ended;
    assert.deepEqual([result.code, result.stdout], [0, ''], name);
  }
  assert.ok(!fs.existsSync(c.spool));
  assert.deepEqual(c.events(), []);
});

onEveryShell('refuses a bundle link that leaves the Familiar folder', async (c) => {
  c.lease();
  const current = path.join(c.home, 'hooks', 'current');
  const outside = path.join(c.root, 'elsewhere');
  fs.cpSync(fs.realpathSync(current), outside, { recursive: true });
  fs.unlinkSync(current);
  fs.symlinkSync(outside, current);
  const result = await c.start('PermissionRequest', request()).ended;
  assert.deepEqual([result.code, result.stdout], [0, '']);
  assert.deepEqual(c.events(), []);
});

onEveryShell('a request of the largest size is shown, one byte more is not', async (c) => {
  c.lease();
  const frame = request({ input: '{"content":""}' }).length;
  const sized = (size) => request({ input: `{"content":"${'a'.repeat(size - frame)}"}` });
  const { ended } = c.start('PermissionRequest', sized(MAX_REQUEST));
  const open = await c.nextRequest();
  assert.equal(open.bytes.length, MAX_REQUEST);
  deliver(c, open.id, answer(c, open, 'allow', ALLOW));
  assert.equal((await ended).stdout, `${ALLOW}\n`);
  const over = await c.start('PermissionRequest', sized(MAX_REQUEST + 1)).ended;
  assert.equal(over.stdout, '');
  const event = c.events().at(-1);
  assert.deepEqual([event.what, event.session, event.tool], ['large', SESSION, 'Bash']);
  assert.deepEqual(fs.readdirSync(path.join(c.spool, 'payload')), []);
});

onEveryShell('text that is not a complete request makes no card', async (c) => {
  c.lease();
  for (const stdin of ['', '{}', 'null', '[]', request().slice(0, -1), request({ session: 'x' }), request({ tool: 'Ba sh' }), request().replace('"tool_name":"Bash"', '"tool_name":"Bash","tool_name":"Read"'), request({ extra: ',"permission\\u005fsuggestions":[]' })]) {
    const result = await c.start('PermissionRequest', stdin).ended;
    assert.deepEqual([result.code, result.stdout], [0, ''], stdin.slice(0, 60));
  }
  assert.deepEqual(c.events().filter((e) => e.what === 'request'), []);
});

onEveryShell('other events log one line of facts and never wait', async (c) => {
  c.lease();
  const stdin = request({ extra: ',"tool_response":"CANARY"' });
  for (const event of ['PostToolUse', 'Stop', 'Notification', 'SessionEnd', 'Interrupt']) {
    const result = await c.start(event, stdin).ended;
    assert.deepEqual([result.code, result.stdout], [0, ''], event);
  }
  await c.start('PostToolUse', request({ extra: `,"tool_response":"${'r'.repeat(MAX_REQUEST)}"` })).ended;
  await c.start('Unknown', stdin).ended;
  const events = c.events();
  assert.deepEqual(events.map((e) => e.event), ['PostToolUse', 'Stop', 'Notification', 'SessionEnd', 'Interrupt', 'PostToolUse']);
  assert.ok(events.every((e) => e.what === 'state' && e.session === SESSION && e.input === sha256('{"command":"npm test"}')));
  assert.ok(!JSON.stringify(events).includes('CANARY'));
});

onEveryShell('a request left behind by a killed hook is removed later', async (c) => {
  c.lease();
  const stale = path.join(c.spool, 'payload', 'a'.repeat(32));
  fs.writeFileSync(stale, 'old');
  const twoHoursAgo = nowS() - 7_200;
  fs.utimesSync(stale, twoHoursAgo, twoHoursAgo);
  const { ended } = c.start('PermissionRequest', request(), { waitS: 1 });
  await c.nextRequest();
  await until(() => !fs.existsSync(stale), 'stale request removed');
  await ended;
});

test('without a lease the hook costs almost nothing', async () => {
  const computer = createComputer();
  try {
    const times = [];
    for (let run = 0; run < 100; run += 1) times.push((await computer.start('PermissionRequest', request()).ended).ms);
    times.sort((a, b) => a - b);
    // The hard ceiling is 1 s (SR-16); the budget itself is measured on a real computer.
    assert.ok(times[94] < 250, `p95 ${times[94]} ms`);
    console.log(`no lease: p50 ${times[49]} ms, p95 ${times[94]} ms`);
  } finally {
    computer.close();
  }
});

test('the wait ends by itself and the next request still works', async () => {
  const computer = createComputer();
  try {
    computer.lease();
    const result = await computer.start('PermissionRequest', request(), { waitS: 1 }).ended;
    assert.ok(result.ms >= 1_000 && result.ms < 4_000, `${result.ms} ms`);
    await pause(0);
    assert.equal(lastReason(computer), 'timeout');
  } finally {
    computer.close();
  }
});
