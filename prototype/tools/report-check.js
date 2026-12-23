// Node check of the problem report (run: node prototype/tools/report-check.js): the vectors shared with familiar-vscode,
// the mobile redaction cases (true and false positives and negatives), canaries, the local log, the link limit and the
// time of hostile 200k inputs.
'use strict';
const assert = require('assert');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');

const ROOT = path.join(__dirname, '..');
global.window = global;
global.Fam = undefined;
['js/core/kernel.js', 'js/core/bus.js', 'js/core/store.js', 'js/core/name-matcher.js'].forEach((f) => require(path.join(ROOT, f)));
const Fam = window.Fam;
let now = Date.parse('2026-12-23T12:00:00+07:00');
Fam.clock = { now: () => now };
Fam.lib = {};
['vendor/familiar-vscode/report-rules.js', 'js/lib/sessions-19.js', 'js/lib/sessions-20.js', 'js/lib/system-04.js'].forEach((f) => require(path.join(ROOT, f)));
const R = Fam.lib.system.redaction;
const P = Fam.lib.system.problemReport;
Fam.store.init({ settings: {} });

const results = [];
const failures = [];
const check = (name, fn) => {
  try {
    fn();
    results.push(name);
  } catch (error) {
    failures.push(name + ': ' + String(error.message).split('\n').slice(0, 2).join(' '));
  }
};
const vectorsFile = fs.readFileSync(path.join(ROOT, 'vendor/familiar-vscode/report-vectors.json'), 'utf8');
const vectors = JSON.parse(vectorsFile);

// Mobile hides host names (R-M1), so these two differ from the shared output by the host only; the secret still goes.
const MOBILE_OUTPUT = {
  'db.internal:5432:app:svc:Zq7canaryh8': '[host]:5432:app:svc:[redacted]',
  'bob:Zq7!kR9w@tcp(db.example.test:3306)/app': 'bob:[redacted]@tcp([host]:3306)/app',
};

check('the vendored vectors are the pinned ones', () => {
  const pinned = /sha256 of report-vectors\.json: ([0-9a-f]{64})/.exec(fs.readFileSync(path.join(ROOT, 'vendor/familiar-vscode/report-rules.js'), 'utf8'));
  assert.strictEqual(crypto.createHash('sha256').update(vectorsFile).digest('hex'), pinned[1]);
});

const shared = { redact: 0, identical: 0, keep: 0, fingerprint: 0 };
check('shared vectors: every secret goes, the words around it stay', () => {
  vectors.redact.forEach((v) => {
    const got = R.redact(v.in, { context: vectors.context }).text;
    assert.strictEqual(got, MOBILE_OUTPUT[v.in] || v.out, v.class + ': ' + v.in);
    assert.doesNotMatch(got, /canary|\bada\b|workbench/i, v.in);
    (v.gone || []).forEach((mark) => assert.ok(!got.includes(mark), v.class + ': ' + mark));
    assert.strictEqual(R.redact(got, { context: vectors.context }).text, got, 'second pass: ' + v.in);
    shared.redact += 1;
    if (got === v.out) shared.identical += 1;
  });
});
check('shared vectors: false positives stay as they are', () => {
  vectors.keep.forEach((text) => { assert.strictEqual(R.redact(text, { context: vectors.context }).text, text); shared.keep += 1; });
});
check('shared vectors: fingerprint', () => {
  vectors.fingerprint.forEach((v) => { assert.strictEqual(P.fingerprint(v.feature, v.code), v.out); shared.fingerprint += 1; });
});

// ---- mobile cases: [rule, input, parts that must be gone, expected text (optional)] ----
const PEM = '-----BEGIN OPENSSH PRIVATE KEY-----\r\nb3BlbnNzaC1rZXktdjEAAAAA\r\n-----END OPENSSH PRIVATE KEY-----';
const FINGERPRINT = 'SHA256:nThbg6kXUpJWGl7E1IGOCspRomTxdCARLviKw6E5SY8';
const FCM = 'dXh3Kq9fR2c:APA91b' + 'Hq7_x-'.repeat(23);
const HIDE = [
  ['M1', 'ssh dev@build-01.corp.example:2222', ['dev@', 'build-01'], 'ssh [user]@[host]:2222'],
  ['M1', 'ping 192.168.1.20 and fe80::1ff:fe23:4567', ['192.168', 'fe80'], 'ping [ip] and [ip]'],
  ['M1', 'at 192.168.001.020 or ::1', ['192.168', '::1'], 'at [ip] or [ip]'],
  ['M1', 'open laptop.tail1234.ts.net or BUILD-01.CORP or studio.home.arpa', ['tail1234', 'BUILD-01', 'studio'], 'open [host] or [host] or [host]'],
  ['M1', 'tailscale 100.101.7.9', ['100.101'], 'tailscale [ip]'],
  ['M1', 'hostname: build-01 port 22', ['build-01'], 'hostname: [host] port 22'],
  ['M1', 'curl api.example.com:8443 fails', ['api.example'], 'curl [host]:8443 fails'],
  ['M2', 'ssh alice@host', ['alice'], 'ssh [user]@[host]'],
  ['M2', 'ssh -p 22 alice @ host', ['alice'], 'ssh -p 22 [user]@[host]'],
  ['M2', 'logged in as alice@buildbox', ['alice', 'buildbox'], 'logged in as [user]@[host]'],
  ['M2', 'the user is alice@\nsecond line', ['alice'], 'the user is [user]@\nsecond line'],
  ['M2', 'cd ~alice and ls ~alice/src/app', ['alice'], 'cd ~[user] and ls ~[user]/[path]'],
  ['M3', 'key ' + FINGERPRINT + ' changed', ['nThbg'], 'key SHA256:[fingerprint] changed'],
  ['M3', 'key SHA256:nThbg6kXUpJWGl7E1IGO\n  CspRomTxdCARLviKw6E5SY8', ['nThbg', 'CspRom'], 'key SHA256:[fingerprint]'],
  ['M3', 'md5 MD5:16:27:ac:a5:76:28:2d:36:63:1b:56:4d:eb:df:a6:48', ['16:27', 'df:a6'], 'md5 [fingerprint]'],
  ['M3', 'added ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIFAKEFAKEFAKE familiar@Pixel', ['AAAAC3', 'familiar@'], 'added [key]'],
  ['M3', PEM, ['b3Blbn'], '[redacted]'],
  ['M3', 'load id_ed25519 and server.pem', ['id_ed25519', 'server.pem'], 'load [key file] and [key file]'],
  ['M4', '/home/alice/proj/app.kt', ['alice', 'proj'], '~/[path]'],
  ['M4', 'content://com.android.externalstorage.documents/tree/primary%3AX', ['externalstorage'], '[path]'],
  ['M4', 'file:///storage/emulated/0/Download/x.txt', ['emulated'], '[path]'],
  ['M4', 'saved to /storage/emulated/0/Download/x.txt', ['emulated'], 'saved to [path]'],
  ['M4', 'read "/home/alice/My Documents/plan b.txt" now', ['alice', 'Documents'], 'read "[path]" now'],
  ['M4', '/home/ålice/プロジェクト', ['ålice', 'プロジェクト'], '~/[path]'],
  ['M4', '\\\\server\\share\\file', ['server', 'share'], '[path]'],
  ['M4', 'cat /etc/hosts and /tmp/client-x', ['/etc', 'client-x'], 'cat [path] and [path]'],
  ['M4', 'open D:\\clients\\acme', ['acme'], 'open [path]'],
  ['M6', 'token ' + FCM, ['APA91', 'dXh3Kq9'], null],
  ['M6', 'push to ' + FCM, ['APA91'], 'push to [push token]'],
  ['M6', 'https://ntfy.sh/familiar-alice-7f3a and ntfy.sh/other-topic', ['alice', 'other-topic'], '[push token] and [push token]'],
  ['M6', 'ntfy topic: familiar-alice-7f3a', ['alice'], 'ntfy topic: [push token]'],
  ['M6', 'https://up.unifiedpush.example.org/UP?up=1&id=abc', ['id=abc'], '[push token]'],
  ['M6', 'ghp_0123456789abc­def0123456789 split', ['0123456789abc'], '[redacted] split'],
  ['M8', 'pairing code 12345678', ['12345678'], 'pairing code [pairing secret]'],
  ['M8', 'the code is 1234 5678', ['1234 5678'], 'the code is [pairing secret]'],
  ['M8', 'nonce 9F2C4E1A 7B3D5F60 89AB12CD', ['9F2C4E1A', '89AB12CD'], 'nonce [pairing secret]'],
  ['M8', 'lease id: hook-7f3a-22', ['7f3a'], 'lease id: [pairing secret]'],
  ['M8', 'key alias familiar-approval-1', ['approval-1'], 'key alias [pairing secret]'],
  ['both', 'ghp_' + 'a1B2'.repeat(9), ['a1B2a1B2'], '[redacted]'],
  ['both', 'https://bob:s3cret@git.example/x', ['bob', 's3cret'], 'https://[redacted]@git.example/x'],
  ['both', '{"password": "hunter2"}', ['hunter2'], '{"password": [redacted]'],
  ['both', 'mail bob@corp.example', ['bob@'], 'mail [email]'],
];
const KEEP = [
  'Familiar 2.5.3 at 12:04:59', 'ratio 4:3 and a:b', 'app version 1.2.3', 'connection timed out', 'send failed', 'host key changed',
  'the word SHA256 alone', '2026/12/22 is a date', 'half is 1/2 and/or more', 'Save a copy failed', 'a short code 0xA3',
  'exit code 1', 'no nonce was expected', 'at 20261223 the app closed', 'the ghp prefix', 'input/output and km/h',
  'type /compact in the box', 'the ssh connection dropped', 'panel.js:12:3 and app.module.ts:42',
  'see https://github.com/vibeskoding/familiar-mobile/issues/new', 'Claude Code: 2.5.3', 'Android: 15 (API level 35)', '',
];

check('mobile rules hide what they must (true positives, false-negative guards)', () => {
  HIDE.forEach(([rule, input, gone, expected]) => {
    const got = R.redact(input).text;
    gone.forEach((part) => assert.ok(!got.includes(part), rule + ': "' + part + '" left in ' + got));
    if (expected) assert.strictEqual(got, expected, rule + ': ' + input);
    assert.strictEqual(R.redact(got).text, got, 'second pass: ' + input);
  });
});
check('mobile rules keep what they must (false positives, true negatives)', () => {
  KEEP.forEach((text) => {
    const out = R.redact(text);
    assert.strictEqual(out.text, text);
    assert.deepStrictEqual(out.hidden, {});
  });
});

// ---- names the phone knows, and chat lines ----
const PROMPT = 'Please refactor the CANARY-PROMPT billing module for Acme';
function seedStore() {
  Fam.store.init({
    settings: {},
    computers: [{ id: 'c1', name: "Alice's workstation", user: 'alice', status: 'connected', os: 'Linux (Ubuntu 26.04)', addresses: [{ host: 'ws01' }] }],
    projects: [{ id: 'p1', name: 'Home', path: '/srv/acme-billing' }, { id: 'p2', name: '🚀 Projekt مشروع', path: '/srv/a+b(' }],
    sessions: [{ id: 's1', title: 'Fix a+b( parser' }, { id: 's2', title: 'Réunion' }],
    transcripts: { s1: [{ type: 'user', text: PROMPT }, { type: 'tool', input: { command: 'psql -d CANARY-DB --list --all-databases' } }] },
  });
}

check('names the phone knows are literals, whole words only', () => {
  seedStore();
  const names = P.names();
  const run = (text) => R.redact(text, { names });
  assert.strictEqual(run("Alice's workstation lost ws01").text, '[computer] lost [host]');
  assert.strictEqual(run('ALICE ran it on Pixel Fold').text, '[user] ran it on [device]');
  assert.strictEqual(run('my Home screen, not the Homepage').text, 'my [project] screen, not the Homepage');
  assert.strictEqual(run('opened Fix a+b( parser in acme-billing').text, 'opened [session] in [project]');
  assert.strictEqual(run('🚀 Projekt مشروع broke').text, '[project] broke');
  assert.strictEqual(run('Réunion'.normalize('NFD') + ' again').text, '[session] again');
  assert.strictEqual(run('the workstation is slow').text, 'the workstation is slow', 'a part of a label is not the label');
  assert.strictEqual(R.summary(run('ws01 ws01 alice').hidden), '3 items hidden: 2 hosts, 1 name');
});
check('a pasted chat line is hidden, a description in other words stays', () => {
  const names = P.names();
  assert.strictEqual(R.redact('it broke after:\n  ' + PROMPT + '  \nthen nothing', { names }).text, 'it broke after:\n[chat text]\nthen nothing');
  assert.strictEqual(R.redact('the billing refactor never answered', { names }).text, 'the billing refactor never answered');
});

// ---- the log, the canaries and the layout ----
check('the recorder takes catalogued codes only; no string can reach the log, the file or the link', () => {
  seedStore();
  assert.strictEqual(P.action(PROMPT), false);
  assert.strictEqual(P.action('composer.send'), true);
  assert.strictEqual(P.record(PROMPT), false);
  assert.strictEqual(P.record('toString'), false);
  assert.strictEqual(P.record('send.failed', { state: PROMPT, error: 'CANARY /srv/acme-billing' }), true);
  const problem = P.problems()[0];
  assert.strictEqual(problem.cause, 'Send clicked');
  const report = P.render({ problem, names: P.names(), environment: P.environment ? 'Familiar: 0.4.0' : '' });
  const all = JSON.stringify(Fam.store.get('problemReports')) + decodeURIComponent(P.linkOf(report).url) + P.diagnosticsFile(report, P.problems()) + P.reportFile(report);
  ['CANARY', 'acme', 'alice', 'ws01', 'a+b('].forEach((c) => assert.ok(!all.includes(c), c));
  assert.ok(report.sections.steps.includes('1. Clicked Send'));
});
check('one entry per code, state and error; a repeat within 60 s is not counted', () => {
  seedStore();
  assert.strictEqual(P.record('send.failed'), true);
  now += 59999;
  assert.strictEqual(P.record('send.failed'), false);
  now += 1;
  assert.strictEqual(P.record('send.failed'), true);
  assert.strictEqual(P.record('send.failed', { error: 'timeout', state: 'working' }), true);
  const list = P.problems();
  assert.deepStrictEqual(list.map((p) => [p.code, p.count]), [['send.failed', 1], ['send.failed', 2]]);
  assert.strictEqual(list[0].effect, 'The message was not delivered (timeout)');
  assert.strictEqual(list[0].cause, 'Send clicked while the session was working');
});
check('the log holds 40 entries and 7 days', () => {
  seedStore();
  const combos = [];
  Object.keys(P.CATALOGUE).forEach((code) => [null, 'working', 'waiting'].forEach((state) => P.ERRORS.slice(0, 2).forEach((error) => combos.push([code, { state, error }]))));
  combos.slice(0, 41).forEach(([code, detail]) => { now += 1; P.record(code, detail); });
  assert.strictEqual(P.problems().length, 40);
  seedStore();
  P.record('start.failed');
  now += 7 * 86400000;
  assert.strictEqual(P.problems().length, 1);
  now += 1;
  assert.strictEqual(P.problems().length, 0);
});
check('an entry with a field outside its closed shape is not read', () => {
  seedStore();
  const good = { code: 'send.failed', state: null, error: null, count: 1, firstSeen: now, lastSeen: now, steps: ['composer.send', 'nope'] };
  Fam.store.set('problemReports.ring', [good, Object.assign({}, good, { error: 'CANARY' }), Object.assign({}, good, { code: 'x' }), Object.assign({}, good, { count: 0 }), null]);
  assert.deepStrictEqual(P.problems().map((p) => p.steps), [['Clicked Send']]);
});
check('off is silent: nothing is recorded and the log and the draft are deleted', () => {
  seedStore();
  P.record('send.failed');
  Fam.store.set('ui.SC-81', { note: 'draft' });
  Fam.store.set('settings.problemReports', false);
  assert.strictEqual(Fam.store.get('problemReports.ring'), undefined);
  assert.strictEqual(Fam.store.get('ui.SC-81'), undefined);
  assert.strictEqual(P.record('send.failed'), false);
  assert.strictEqual(P.action('composer.send'), false);
  assert.deepStrictEqual(P.problems(), []);
  Fam.store.set('settings.problemReports', true);
  assert.deepStrictEqual(P.problems(), []);
});

const render = (note) => P.render({ note, environment: 'Familiar: 0.4.0', feature: 'composer' });
check('the sections stay the same and in order, the note stays in a fence, nothing can ping', () => {
  const hostile = ['# Heading', '### Effect', '@octocat please', '```', '````js', '<!-- x', '</details>', '| a | b |', 'password=hunter2', 'bidi ‮ here'].join('\r\n');
  const report = P.render({ note: hostile, environment: 'a | b: c\n@team\n<img src=x>: `y`', files: ['screenshot-1.png'] });
  const body = P.bodyOf(report);
  const outside = body.replace(/(`{3,})text\n[\s\S]*?\n\1(?=\n|$)/g, 'FENCE');
  assert.deepStrictEqual(outside.match(/^### .*$/gm), P.SECTIONS.map(([, heading]) => '### ' + heading));
  assert.ok(report.sections.notes.startsWith('`````text\n') && report.sections.notes.endsWith('\n`````'));
  assert.ok(!body.includes('hunter2') && !body.includes('\u202E') && body.includes('bidi  here'));
  assert.doesNotMatch(outside, /@(octocat|team)|(?<!\\)<img/);
  assert.strictEqual(report.title, '[Something else] Reported by the user → No failure was recorded');
  assert.match(report.sections.summary, /^<!-- familiar-report v=1 feature=other code=none -->/);
  assert.strictEqual(report.sections.attachments, '- [ ] `screenshot-1.png` (check it, then attach it to this issue)');
  assert.ok(!body.includes('null') && !body.includes('undefined'));
});

// A note of `extra` characters more than the longest one whose link fits, in the given unit.
function noteAtLimit() {
  const base = P.linkOf(render('ab.')).url.length;
  return 'ab' + '.'.repeat(1 + P.MAX_URL_CHARS - base);
}
check('the link takes up to 6000 characters; one more sends the whole report to the clipboard, nothing cut', () => {
  const fits = noteAtLimit();
  [fits.slice(0, -1), fits].forEach((note) => {
    const link = P.linkOf(render(note));
    assert.ok(link.url.length <= P.MAX_URL_CHARS && link.clipboard === undefined, String(link.url.length));
  });
  assert.strictEqual(P.linkOf(render(fits)).url.length, P.MAX_URL_CHARS);
  [fits + '.', '漢字 '.repeat(900), '🚀 '.repeat(900), 'ab\n'.repeat(2000), 'word '.repeat(40000)].forEach((note) => {
    const report = render(note);
    const link = P.linkOf(report);
    const params = new URL(link.url).searchParams;
    assert.ok(link.url.length <= P.MAX_URL_CHARS, String(link.url.length));
    assert.strictEqual(params.get('cause'), P.PASTE_NOTE);
    assert.strictEqual(params.get('notes'), null);
    assert.strictEqual(params.get('title'), report.title);
    assert.ok(params.get('summary').includes('familiar-report v=1'));
    assert.ok(link.clipboard.includes(note.trim()), 'the note is whole');
  });
});

check('a text the user chooses to hide goes wherever it stands, and is counted', () => {
  const out = R.redact('Orion is late. orion, Orion!', { hide: ['Orion', ''] });
  assert.strictEqual(out.text, '[hidden] is late. orion, [hidden]!');
  assert.deepStrictEqual(out.hidden, { 'hidden text': 2 });
  const report = P.render({ note: 'project Orion on Ubuntu', hide: ['Orion', 'Ubuntu 26.04'], environment: 'Computer system: Linux (Ubuntu 26.04)' });
  assert.ok(!P.bodyOf(report).includes('Orion') && !P.bodyOf(report).includes('26.04'));
  assert.deepStrictEqual(report.hidden, { 'hidden text': 2 });
});

// ---- security review of 2026-12-23: each block failed before its fix ----
const SECRET = 'Hunter2Canary';
const gone = (out, part, label) => assert.ok(!out.toLowerCase().includes(part.toLowerCase()), label + ': ' + JSON.stringify(out));
const world = (extra) => Fam.store.init(Object.assign({ settings: {}, sessions: [], computers: [], projects: [], transcripts: {} }, extra));

check('H1: a hidden text or a known name never uncovers a secret', () => {
  ['password', 'pass', 'ghp_'].forEach((hide) => {
    gone(R.redact('password: ' + SECRET, { hide: [hide] }).text, SECRET, 'hide ' + hide);
    gone(R.redact('ghp_Canary' + 'a1B2c3D4'.repeat(3), { hide: [hide] }).text, 'Canary', 'hide ' + hide);
  });
  [['Reset password', 'Reset password: '], ['Authorization', 'Authorization: Basic ']].forEach(([title, lead]) => {
    world({ sessions: [{ id: 's', title }] });
    gone(R.redact(lead + SECRET, { names: P.names() }).text, SECRET, 'title ' + title);
  });
  world({ computers: [{ name: 'token', user: 'xyz', addresses: [] }] });
  gone(R.redact('token=' + SECRET, { names: P.names() }).text, SECRET, 'computer token');
});

const ESC = String.fromCharCode(27);
const DISGUISED = [
  ['ANSI around the name', ESC + '[31mpassword' + ESC + '[0m=' + SECRET], ['ANSI after =', 'password=' + ESC + '[1m' + SECRET],
  ['OSC inside the word', 'pass' + ESC + ']0;title\u0007word=' + SECRET], ['zero width space before =', 'password​=' + SECRET],
  ['U+2063', 'pass⁣word=' + SECRET], ['U+034F', 'pass͏word=' + SECRET], ['U+FE0F', 'pass️word=' + SECRET],
  ['tag character', 'pass\u{E0041}word=' + SECRET], ['NUL', 'pass\u0000word=' + SECRET], ['C1 control', 'pass\u0085word=' + SECRET],
  ['full width', 'ｐａｓｓｗｏｒｄ=' + SECRET], ['Cyrillic a', 'pаssword=' + SECRET], ['Greek o', 'passwοrd=' + SECRET],
  ['U+2063 in a token', 'ghp_Ab12⁣Canaryx9Y8z7W6v5U4t3S2'], ['bidi in the value', 'password=‮' + SECRET],
];
check('H2: escapes, invisible, width and look-alike characters do not slip past', () => {
  DISGUISED.forEach(([label, input]) => gone(R.redact(input).text, 'Canary', label));
  gone(R.redact('ip 100.88' + ESC + '[0m.12.7 ok').text, '12.7', 'ANSI split address');
  world({ computers: [{ name: 'Studio desktop', user: 'rahmat', addresses: [{ host: 'kirana-srv' }] }] });
  const names = P.names();
  gone(R.redact('Ｓｔｕｄｉｏ desktop', { names }).text, 'desktop', 'full width name');
  gone(R.redact('Ѕtudio desktop', { names }).text, 'desktop', 'Cyrillic S name');
  gone(R.redact('rahmat＠kirana-srv', { names }).text, 'rahmat', 'full width at sign');
  assert.strictEqual(R.redact('Привет мир').text, 'Привет мир', 'a word wholly in another script stays');
  assert.strictEqual(R.redact('abc\u202Edef').text, 'abcdef', 'a bidi mark goes even with nothing to hide');
  assert.strictEqual(R.redact('line one\n\tline two\r\n').text, 'line one\n\tline two\n', 'tab and newline stay');
});

check('H3: credential shapes the shared rules do not know yet', () => {
  [['my pw: ' + SECRET, 'Canary'], ['pw is ' + SECRET, 'Canary'], ['sandi saya ' + SECRET, 'Canary'], ['passwordku ' + SECRET, 'Canary'],
    ['tskey-auth-kAbC123CNTRL-xYz', 'kAbC123'], ['dop_v1_0123456789abcdef', '0123456789abcdef'], ['dor_v1_0123456789abcdef', '0123456789abcdef'],
    ['ghp_ABCDEF1234 5678abcdEFGH9876zz', '5678abcd'], ['ghp_ABCDEF1234\n5678abcdEFGH9876zz', '5678abcd'],
    ['sk-ant-api03-\nAbCdEf1234567890XyZ', 'AbCdEf1234567890'], ['eyJhbGciOiJIUzI1NiJ9\n.eyJzdWIiOiIxIn0.sigPart', 'eyJzdWIi'],
    ['eyJhbGciOiJIUzI1NiJ9.\n  eyJzdWIiOiIxIn0.\n  sigPart1234', 'sigPart'], ['github_pat_11ABCDEF\n0123456789abcdefgh', '0123456789abc'], ['pwku ' + SECRET, 'Canary'], ['sandi saya ' + SECRET, 'Canary'], ['ghp_Ab1cD', 'Ab1cD'], ['sk-ant-oat01-Ab', 'oat01']].forEach(([input, part]) => gone(R.redact(input).text, part, input));
  ['the ghp_ prefix was in the log', 'ghp_ then nothing else', 'sandi salah terus', 'the pwa opened', 'a risk-free change'].forEach((text) => assert.strictEqual(R.redact(text).text, text));
});

const LINE = (field) => 'Canary ' + field + ' field line that is long enough to match';
check('M1: chat text is recognised from every rendered string, also partial or reflowed', () => {
  const fields = ['text', 'output', 'result', 'preview', 'summary', 'content', 'prompt', 'old', 'step', 'card', 'agent'];
  world({
    transcripts: { s: [{ type: 'tool', text: LINE('text'), output: LINE('output'), result: LINE('result'), preview: LINE('preview'), summary: LINE('summary'),
      input: { content: LINE('content'), prompt: LINE('prompt'), edits: [{ old_string: LINE('old') }] }, steps: [{ lines: [LINE('step')] }] },
    { type: 'user', text: 'Please refactor the billing module for the Zephyr client today' }] },
    cards: [{ id: 'k', command: LINE('card') }], agents: { s: { agents: [{ prompt: LINE('agent') }] } },
  });
  const names = P.names();
  fields.forEach((field) => gone(R.redact(LINE(field), { names }).text, 'Canary', field));
  gone(R.redact('I asked: refactor the billing module for the Zephyr client', { names }).text, 'billing module', 'partial');
  gone(R.redact('Please refactor the billing module\nfor the Zephyr client today', { names }).text, 'billing module', 'reflowed');
  assert.strictEqual(R.redact('the billing module broke for a client', { names }).text, 'the billing module broke for a client', 'own words stay');
});

check('M2: a known name in other spellings, short user names and a wrapped fingerprint', () => {
  world({ computers: [{ name: 'Studio desktop', user: 'ci', addresses: [{ host: 'kirana-srv' }] }, { name: 'Build box', user: 'rahmat', addresses: [] }],
    sessions: [{ id: 's', title: 'Fix Zephyr invoice rounding' }] });
  const names = P.names();
  const run = (text) => R.redact(text, { names }).text;
  [['Studio  desktop', 'studio'], ['Studio\ndesktop', 'studio'], ['studio_desktop', 'studio'], ['Studio-desktop', 'studio'], ['kirana_srv', 'kirana'],
    ['GET /?n=Studio%20desktop', 'studio'], ['ssh%20rahmat%40kirana-srv', 'rahmat'], ['%2Fhome%2Frahmat%2Fwork%2Fsecret', 'rahmat'],
    ['logged in as ci on the box', ' ci '], ['user ci failed', ' ci '], ['ci@buildbox', 'ci@'], ['/home/ci/x', '/ci/'], ['ssh -l ci host', ' ci '],
    ['invoice rounding in Zephyr fails', 'invoice rounding']].forEach(([input, part]) => gone(run(input), part, input));
  assert.strictEqual(run('Ubuntu 26.04 with ci tools'), 'Ubuntu 26.04 with ci tools');
  assert.strictEqual(run('50%25 done, %20 kept'), '50%25 done, %20 kept', 'decoding that reveals nothing changes nothing');
  gone(R.redact('SHA256:nThbg6kXUpJW\nGl7E1IGOCspRo\nmTxdCARLviKw6E5SY8').text, 'mTxdCARL', 'three lines');
});

check('Low: the environment gets the names too; pairing codes spaced or unlabelled; fewer false positives', () => {
  world({ computers: [{ name: 'Ubuntu box', user: 'abc', addresses: [] }] });
  const report = P.render({ environment: 'Computer system: Ubuntu box 26.04', names: P.names() });
  gone(report.sections.environment, 'Ubuntu box', 'environment');
  [['pairing: 123 456 78', '456'], ['the 8 digits were 12345678', '12345678'], ['it showed 4821 9377 on screen', '9377'],
    ['pairing code ABCD-EFGH', 'ABCD-EFGH'], ['mac a4b1.c2d3.e4f5', 'a4b1']].forEach(([input, part]) => gone(R.redact(input).text, part, input));
  ['error code 4040404 from the server', 'exit code 12345678', 'v2.4.1 at 12:04', 'version 1.2.3-beta', 'a@b', 'run 20261223 failed',
    'commit 1a2b3c4'].forEach((text) => assert.strictEqual(R.redact(text).text, text));
});

check('Low: "off" stored before the app starts deletes the record at boot', () => {
  world({ settings: { problemReports: false }, problemReports: { ring: [{}], actions: ['composer.send'] } });
  Fam.bus.emit('app:boot');
  assert.strictEqual(Fam.store.get('problemReports.ring'), undefined);
  assert.strictEqual(Fam.store.get('problemReports.actions'), undefined);
});

check('the issue form has a field for every section and the features of the report', () => {
  const form = fs.readFileSync(path.join(ROOT, '..', '.github/ISSUE_TEMPLATE/bug_report.yml'), 'utf8');
  const ids = Array.from(form.matchAll(/^ {4}id: ([a-z]+)$/gm), (m) => m[1]);
  assert.deepStrictEqual(ids, ['feature'].concat(P.SECTIONS.map(([id]) => id)));
  assert.deepStrictEqual(Array.from(form.matchAll(/^ {8}- "(.+)"$/gm), (m) => m[1]), P.features().map((f) => f.label));
  assert.match(form, /^labels: \["bug"\]$/m);
});

// The three ways a normalisation took redaction away in the shared rules (their fix f92e7b7a), against the phone's own.
check('a split-token rule does not swallow the next line\'s key name', () => {
  ['github_pat_11ABCDEF012345', 'glpat-AbC123xyz', 'hf_AbC123xyzAbC123', 'ghp_Ab12Cd34'].forEach((token) => ['password1', 'token2', 'Secret3key'].forEach((name) => {
    gone(R.redact(token + '\n' + name + ': ' + SECRET).text, 'Canary', token + ' then ' + name);
  }));
});
check('a look-alike that becomes a space does not end a value early', () => {
  const DIAERESIS = String.fromCharCode(0xA8);
  [['ntfy topic: abc' + DIAERESIS + 'Canary1', 'Canary'], ['nonce 9F2C4E1A' + DIAERESIS + 'Canary12345', 'Canary'], ['lease id: hook7' + DIAERESIS + 'Canary', 'Canary'],
    ['password=abc' + DIAERESIS + SECRET, 'Canary']].forEach(([input, part]) => gone(R.redact(input).text, part, JSON.stringify(input)));
});
check('a removed control does not join two words so that a rule or a name misses them', () => {
  const SOH = String.fromCharCode(1);
  world({ computers: [{ name: 'Studio desktop', user: 'rahmat', addresses: [{ host: 'kirana-srv' }] }] });
  const names = P.names();
  [['x' + SOH + 'pw is ' + SECRET, 'Canary'], ['nonce' + SOH + '9F2C4E1ACanary99', 'Canary'], ['pairing code' + SOH + 'ABCD-EFGH', 'ABCD'],
    ['cd' + SOH + '~rahmatx', 'rahmatx']].forEach(([input, part]) => gone(R.redact(input).text, part, JSON.stringify(input)));
  gone(R.redact('Studio' + SOH + 'desktop dropped', { names }).text, 'desktop', 'name split by a control');
  gone(R.redact('my' + SOH + 'kirana-srv', { names }).text, 'kirana', 'host after a control');
});
check('normalising only adds: the phone hides at least what the shared pass hides', () => {
  const shared = Fam.famivsReport.redaction.redactReport;
  vectors.redact.concat(DISGUISED.map(([, input]) => ({ in: input }))).forEach((v) => {
    const theirs = shared(v.in, {});
    const mine = R.redact(v.in).text;
    (v.in.match(/Zq7[A-Za-z0-9]+|Canary[A-Za-z0-9]*/g) || []).forEach((part) => { if (!theirs.includes(part)) assert.ok(!mine.includes(part), part + ' in ' + JSON.stringify(mine)); });
  });
});

// The source preview masking of familiar-vscode covers the "short-token" class; here the report preview and the log preview do.
check('a short token is a chip in the report preview and masked in the diagnostics log preview', () => {
  ['ghp_Ab1cD', 'tskey-auth-kAb1-Cd2', 'dop_v1_0a1b2c3d4e'].forEach((token) => {
    const out = R.redact('got ' + token + ' here');
    assert.deepStrictEqual(R.segments(out.text).filter((part) => part.chip).map((part) => part.text), ['[redacted]'], token);
    assert.deepStrictEqual(out.hidden, { secret: 1 }, token);
    gone(Fam.lib.system.diagnostics.redactLine('got ' + token + ' here', {}).text, token.slice(-4), 'log ' + token);
  });
  assert.strictEqual(Fam.lib.system.diagnostics.redactLine('the ghp_ prefix was in the log', {}).text, 'the ghp_ prefix was in the log');
});

// Four dotted numbers are an address, also written like a version (the shared rules); a known name or a hidden text goes first.
check('a known host or a hidden text that looks like a version is hidden; three-part versions stay', () => {
  world({ computers: [{ name: 'Lab', user: 'abc', addresses: [{ host: '10.20.30.40' }, { host: 'v1.2.3.4' }] }],
    transcripts: { s: [{ type: 'user', text: 'upgrade to v5.6.7.8 before tonight please' }] } });
  const names = P.names();
  const run = (input, hide) => R.redact(input, { names, hide }).text;
  ['v10.20.30.40', '10.20.30.40-beta', 'version 10.20.30.40', 'ssh%20v10.20.30.40', 'V10.20.30.40​'].forEach((input) => gone(run('at ' + input), '20.30.40', input));
  gone(run('at v1.2.3.4 now'), '1.2.3.4', 'a host called v1.2.3.4');
  gone(R.redact('built v9.9.9.9', { hide: ['9.9.9.9'] }).text, '9.9.9', 'hidden text');
  gone(run('upgrade to v5.6.7.8 before tonight please'), 'tonight', 'a chat line with a version');
  assert.strictEqual(run('v2.4.1.0 and 3.4.5.6-rc'), 'v[ip] and [ip]-rc', 'four parts are an address');
  assert.strictEqual(run('v2.4.1 and 3.4.5-rc stay'), 'v2.4.1 and 3.4.5-rc stay', 'three-part versions stay');
});

// Automated review 2026-12-23: the known names are read at the seams too, and a known address is found in every spelling VERSION_STEP sets apart.
check('a known name after and around the same kind of noise is hidden (the seams)', () => {
  world({ computers: [{ name: 'Studio desktop', user: 'rahmat', addresses: [{ host: 'kirana-srv' }, { host: '10.20.30.40' }] }] });
  const names = P.names();
  [String.fromCharCode(1), '\u200b', ESC + '[0m'].forEach((mark) => {
    gone(R.redact('my' + mark + 'kirana-s' + mark + 'rv', { names }).text, 'kirana', 'host ' + JSON.stringify(mark));
    gone(R.redact('my' + mark + 'Studio desk' + mark + 'top', { names }).text, 'studio', 'computer ' + JSON.stringify(mark));
    gone(R.redact('at' + mark + '10.20.30' + mark + '.40', { names }).text, '20.30', 'address ' + JSON.stringify(mark));
  });
});
check('a known address takes its own mark wherever no octet is cut through; another address is only an address', () => {
  world({ computers: [{ name: 'Lab', user: 'abc', addresses: [{ host: '10.20.30.40' }] }] });
  const names = P.names();
  const run = (input) => R.redact(input, { names }).text;
  ['version10.20.30.40', 'VERSION10.20.30.40', 'v10.20.30.40x', 'version 10.20.30.40rc1', 'v10.20.30.40-beta', 'v10.20.30.40_2', 'x10.20.30.40',
    'host.10.20.30.40.', 'v10.20.30.40.5', '10.20.30.40.22 > 192.0.2.7.51000', 'port.1.10.20.30.40'].forEach((input) => gone(run('at ' + input), '20.30.40', input));
  assert.strictEqual(run('at version10.20.30.41 and v110.20.30.40x'), 'at version[ip] and v[ip]x', 'other octets are not the known host');
  assert.strictEqual(run('at v10.20.30.401'), 'at v10.20.30.401', 'no octet of 401');
});

check('a known name ends where noise was removed, also when the same kind of noise broke it', () => {
  world({ computers: [{ name: 'Studio desktop', user: 'rahmat', addresses: [{ host: 'kirana-srv' }] }] });
  const names = P.names();
  [String.fromCharCode(1), '\u200b', ESC + '[0m'].forEach((mark) => {
    gone(R.redact('on kirana-s' + mark + 'rv' + mark + 'now', { names }).text, 'kirana', 'host before a word ' + JSON.stringify(mark));
    gone(R.redact('see' + mark + 'Studio desk' + mark + 'top' + mark + 'more', { names }).text, 'studio', 'computer between words ' + JSON.stringify(mark));
  });
  assert.strictEqual(R.redact('the kirana-srvnow log', { names }).text, 'the kirana-srvnow log', 'a longer word without noise is another word');
});

// Review of 2026-12-23: percent-encoded noise inside a name or an address, and an address written after "ver.".
check('a %00 inside a known name or address does not save it', () => {
  world({ computers: [{ name: 'Studio desktop', user: 'rahmat', addresses: [{ host: 'kirana-srv' }, { host: '10.20.30.40' }] }] });
  const names = P.names();
  [['on kirana%00-srv', 'kirana'], ['kira%00na-srv', 'na-srv'], ['Studio des%00ktop', 'studio'], ['Studio%00desktop', 'desktop'], ['rah%00mat@box', 'mat@'],
    ['ssh%20kirana-s%00rv%00now', 'kirana'], ['ip 10.20.3%000.40', '20.3'], ['kirana%01-srv', 'kirana'], ['password%00=' + SECRET, 'Canary']]
    .forEach(([input, part]) => gone(R.redact(input, { names }).text, part, input));
  assert.strictEqual(R.redact('100%00 done, %00 kept', { names }).text, '100%00 done, %00 kept', 'decoding that reveals nothing changes nothing');
});
check('an address after "ver." or another word and a dot is hidden; a longer dotted number stays', () => {
  // The shared vectors cover plain octets; leading zeros are the phone's own.
  ['ver.192.168.007.009', 'v.010.020.030.040', 'host.192.168.001.020', '.192.168.001.020'].forEach((input) => assert.doesNotMatch(R.redact('at ' + input).text, /\d{3}/, input));
  assert.strictEqual(R.redact('1.002.003.004.5.6').text, '1.002.003.004.5.6');
});

// An invalid percent run is never decoded, so only reading the encoded control as noise finds what stands beside it.
check('an encoded control byte is noise also where the percent run cannot be decoded', () => {
  world({ computers: [{ name: 'Studio desktop', user: 'rahmat', addresses: [{ host: 'kirana-srv' }] }] });
  const names = P.names();
  [['%FF%00kirana-srv', 'kirana'], ['on %E2%00rahmat', 'rahmat'], ['%FF%00Studio%00desktop', 'desktop']].forEach(([input, part]) => gone(R.redact(input, { names }).text, part, input));
  [['x%FF%00ghp_Canary12345678', 'Canary'], ['%FF%00sk-ant-Canary12345', 'Canary'], ['at %FF%0010.20.30.40', '20.30']].forEach(([input, part]) => gone(R.redact(input).text, part, input));
});

// ---- hostile sizes ----
const units = ['a', 'a.', '1.', 'a:', 'a@', ' -u ', 'ssh ', 'ssh -a ', 'ssh -a b ', 'ssh a@', 'scp -P 1 ', '~ab/', '~abc ', 'cd ~abc', '"/', '"/a/', '\'~/', '/a/', '/a', 'C:\\a\\', 'C:\\',
  'SHA256:', 'SHA256:abcdef\n', 'MD5:aa:', 'aa:', 'ssh-ed25519 ', 'ssh-ed25519 AAAA', 'ntfy ', 'ntfy topic ', 'https://a.', 'http://ntfy.', 'ntfy.sh', 'code ', 'code 1 ', 'pin 1-', '1 ', 'nonce ', 'nonce AAAAAAAA ', 'lease id ',
  '.local', 'a.local.', 'a-b.', 'host=', 'hostname: ', '1.2.3.', 'id_rsa.', 'a.pem.', 'content://', 'file://', 'abcdef:APA91', '_', ' ', '1', '-----BEGIN ', 'password=', '@', '/home/', 'a­', 'é', '[path]', '~'];
// The hostile units of familiar-vscode's own redaction test.
units.push('\u001b[', '\u001b]', '\u001b', '%41', '%2', '%', 'eyJab.', 'ghp_ a1b2 ', 'ghp_\n', 'sk-ant- ', 'SHA256:abcdef\nab\n', 'pw ', 'pw: ', 'sandi saya ', 'sandi',
  '1234 ', '1234 5678 ', 'pairing ', 'pairing code ABCD ', 'v1.2.3.4 ', '1.2.3.4-beta ', 'a b c d e ', '\u0405a', '\u200b', '\uff50', 'e\u0301', 'a\u0301', 'studio ',
  '-eyJ', 'aa://', 'mysql ', '_key', 'A1/', 'password ', 'aa://a:', 'password:\n ', '+1 ', 'a@a:', '<token', 'sshpass ', 'define("', '<a.', '<', 'AUTH a ', '>',
  'net use ', '%00', 'a%00', 'vault login -a ', 'mongo ', 'keytool ', '-key-', 'login ', 'redis-cli ', 'name="key', 'secrets:\n- ', ' -p', 'a:1:', '~/a', '\\\\a\\', '<token' + 'token'.repeat(30));
const timeOf = (unit, length) => {
  const input = unit.repeat(Math.ceil(length / unit.length)).slice(0, length);
  const started = process.hrtime.bigint();
  R.redact(input);
  return Number(process.hrtime.bigint() - started) / 1e6;
};
// The best of three: a single run also times whatever else the machine is doing.
const bestOf = (unit, length) => Math.min(timeOf(unit, length), timeOf(unit, length), timeOf(unit, length));
const timings = units.map((unit) => [timeOf(unit, 200000), unit]).sort((a, b) => b[0] - a[0]);
// The slowest input takes about 1.3 s; the ceiling leaves room for a loaded machine. What must hold is that four times the
// text costs about four times as much.
const SLOWEST_ALLOWED_MS = 2500;
const LINEAR_FACTOR = 6;
const TIMER_NOISE_MS = 150;
check('hostile 200k inputs stay under the ceiling', () => assert.ok(timings[0][0] < SLOWEST_ALLOWED_MS, JSON.stringify(timings.slice(0, 5))));
// Delta review M2: a form is built only for the noise the text holds, so these stay near one pass (they re-run on each typing pause).
check('200k of one kind of noise or of full-width text takes under 1.5 s (2.2 s before)', () => ['​', 'ｐ', '\u0000', 'a '].forEach((unit) => {
  const ms = bestOf(unit, 200000);
  assert.ok(ms < 1500, JSON.stringify(unit) + ': ' + Math.round(ms) + ' ms');
}));
check('the slowest inputs grow linearly', () => timings.slice(0, 6).forEach(([, unit]) => {
  const short = bestOf(unit, 50000);
  const long = bestOf(unit, 200000);
  assert.ok(long < short * LINEAR_FACTOR + TIMER_NOISE_MS, JSON.stringify(unit) + ': ' + Math.round(short) + ' ms at 50k, ' + Math.round(long) + ' ms at 200k');
}));
check('a 200k note against 2 million characters of chat stays linear', () => {
  const chat = R.chatIndex(['alpha beta gamma delta epsilon zeta eta theta '.repeat(45000)]);
  let started = Date.now();
  R.redact('alpha beta gamma delta epsilon zeta eta theta '.repeat(4400), { names: { chat } });
  assert.ok(Date.now() - started < SLOWEST_ALLOWED_MS, (Date.now() - started) + ' ms');
  started = Date.now();
  R.chatIndex(['one two three four five six '.repeat(75000)]);
  assert.ok(Date.now() - started < SLOWEST_ALLOWED_MS, 'index ' + (Date.now() - started) + ' ms');
});
check('200k against 200 names stays linear', () => {
  const literals = Array.from({ length: 200 }, (unused, i) => ['name-number-' + i, '[session]']);
  const started = Date.now();
  R.redact('name-number- '.repeat(16000), { names: { literals, short: [['ci', '[user]']] } });
  assert.ok(Date.now() - started < SLOWEST_ALLOWED_MS, (Date.now() - started) + ' ms');
});

// ---- the known-name matcher ------------------------------------------------------------------------------------
const escaped = (text) => text.replace(/[.*+?^${}()|[\]\\/]/g, '\\$&');

check('the matcher folds case exactly as a case-insensitive Unicode pattern does', () => {
  const cased = [];
  for (let code = 0; code <= 0x10FFFF; code += 1) {
    const character = String.fromCodePoint(code);
    if (character.toUpperCase() !== character || character.toLowerCase() !== character) cased.push(character);
  }
  const all = cased.join('');
  cased.forEach((character) => {
    const equal = all.match(new RegExp(escaped(character), 'giu'));
    equal.forEach((other) => assert.strictEqual(Fam.nameMatcher.fold(other), Fam.nameMatcher.fold(character), character + ' ' + other));
    assert.ok(equal.includes(Fam.nameMatcher.fold(character)), 'the fold of ' + character + ' is one of its forms');
  });
});

// The alternation the matcher replaced, as the oracle: the longest name first, a word boundary after it.
check('the matcher takes what the alternation of every name took', () => {
  let seed = 7;
  const next = (n) => (seed = (seed * 48271) % 2147483647) % n;
  const pick = (from, length) => Array.from({ length }, () => from[next(from.length)]).join('');
  const LETTERS = ['a', 'b', 'A', 'B', 's', 'ſ', 'Σ', 'ς', '1', '.', '\u{1d538}', '\u{1f680}'];
  const GAPS = [' ', '_', '-', '\n', '  ', ' _'];
  const WORD = /[\p{L}\p{N}_]/iu;
  for (let round = 0; round < 3000; round += 1) {
    const names = Array.from({ length: 1 + next(7) }, () => Array.from({ length: 1 + next(3) }, () => pick(LETTERS, 1 + next(2))).join(' '));
    const text = Array.from({ length: next(14) }, () => pick(LETTERS, 1 + next(2)) + (next(3) ? pick(GAPS, 1) : '')).join('');
    const body = names.slice().sort((a, b) => b.length - a.length).map((name) => name.split(' ').map(escaped).join('[\\s_-]+')).join('|');
    const oracle = new RegExp('(?:' + body + ')(?![\\p{L}\\p{N}_])', 'iuy');
    const got = Fam.nameMatcher(names, { separated: true, never: WORD }).endsOf(text, (all, start, end) => !/^[\p{L}\p{N}_]/iu.test(all.slice(end)));
    for (let i = 0; i < text.length; i += 1) {
      if (/[\udc00-\udfff]/.test(text[i])) continue;
      oracle.lastIndex = i;
      const found = oracle.exec(text);
      assert.strictEqual(got[i], found ? i + found[0].length : -1, JSON.stringify({ names, text, i }));
    }
  }
});

check('short names are found where they are used as names, in one pass for all of them', () => {
  const names = { literals: [], short: [['ci', '[user]'], ['ci', '[host]'], ['c#', '[project]'], ['Δς', '[session]'], ['', '[user]']] };
  const run = (text) => R.redact(text, { names }).text;
  assert.strictEqual(run('user CI, as c#, account δσ, ci@'), 'user [user], as [project], account [session], [user]@');
  ['ci tools', 'a.ci@ x', 'user cix', 'misuser ci', 'user  ', 'basic c#'].forEach((text) => assert.strictEqual(run(text), text));
  gone(run('x\u0001ci@ y'), 'ci@', 'at a seam');
});

// 4,004 literals as one alternation took 20 s and more on 200k of hostile text.
const manyNames = (name) => Array.from({ length: 4000 }, (unused, i) => [name(i), '[session]']).concat([['Studio desktop', '[computer]'], ['kirana-srv', '[host]'], ['rahmat', '[user]'], ['Pixel Fold', '[device]']]);
const PAIRS = 'abcdefghijklmnopqrstuvwxyz0123456789';
check('200k against 4,004 names and 1,296 short names stays linear', () => {
  const short = Array.from({ length: PAIRS.length * PAIRS.length }, (unused, i) => [PAIRS[Math.floor(i / PAIRS.length)] + PAIRS[i % PAIRS.length], '[user]']);
  [[(i) => 'name-number-' + i, 'name-number- '], [(i) => 'name-number-' + i, 'name-number-7 '], [(i) => 'zq ' + i.toString(36), 'zq '], [(i) => 'a'.repeat(3 + (i % 500)), 'a']]
    .forEach(([name, unit]) => {
      const literals = manyNames(name);
      const input = unit.repeat(Math.ceil(200000 / unit.length)).slice(0, 200000);
      const started = Date.now();
      R.redact(input, { names: { literals, short } });
      assert.ok(Date.now() - started < SLOWEST_ALLOWED_MS, JSON.stringify(unit) + ': ' + (Date.now() - started) + ' ms');
    });
});

if (failures.length) {
  console.log('report-check FAILED ' + failures.length + ' of ' + (failures.length + results.length) + ':\n  ' + failures.join('\n  '));
  process.exit(1);
}
console.log('report-check ok: ' + results.length + ' checks; shared vectors ' + shared.redact + '/' + vectors.redact.length + ' redact ('
  + shared.identical + ' byte-identical, ' + (shared.redact - shared.identical) + ' also hide a host), ' + shared.keep + '/' + vectors.keep.length
  + ' keep, ' + shared.fingerprint + '/' + vectors.fingerprint.length + ' fingerprint; mobile ' + HIDE.length + ' hide, ' + KEEP.length
  + ' keep; ' + units.length + ' hostile 200k inputs, slowest ' + timings[0][0].toFixed(0) + ' ms (' + JSON.stringify(timings[0][1]) + ')');
