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
['js/core/kernel.js', 'js/core/bus.js', 'js/core/store.js'].forEach((f) => require(path.join(ROOT, f)));
const Fam = window.Fam;
let now = Date.parse('2026-12-23T12:00:00+07:00');
Fam.clock = { now: () => now };
Fam.lib = {};
['vendor/familiar-vscode/report-rules.js', 'js/lib/sessions-19.js', 'js/lib/sessions-20.js'].forEach((f) => require(path.join(ROOT, f)));
const R = Fam.lib.system.redaction;
const P = Fam.lib.system.problemReport;
Fam.store.init({ settings: {} });

const results = [];
const check = (name, fn) => { fn(); results.push(name); };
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
  assert.ok(!body.includes('hunter2') && !body.includes('‮') && body.includes('<U+202E>'));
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

// ---- hostile sizes ----
const units = ['a', 'a.', '1.', 'a:', 'a@', ' -u ', 'ssh ', 'ssh -a ', 'ssh -a b ', 'ssh a@', 'scp -P 1 ', '~ab/', '~abc ', 'cd ~abc', '"/', '"/a/', '\'~/', '/a/', '/a', 'C:\\a\\', 'C:\\',
  'SHA256:', 'SHA256:abcdef\n', 'MD5:aa:', 'aa:', 'ssh-ed25519 ', 'ssh-ed25519 AAAA', 'ntfy ', 'ntfy topic ', 'https://a.', 'http://ntfy.', 'ntfy.sh', 'code ', 'code 1 ', 'pin 1-', '1 ', 'nonce ', 'nonce AAAAAAAA ', 'lease id ',
  '.local', 'a.local.', 'a-b.', 'host=', 'hostname: ', '1.2.3.', 'id_rsa.', 'a.pem.', 'content://', 'file://', 'abcdef:APA91', '_', ' ', '1', '-----BEGIN ', 'password=', '@', '/home/', 'a­', 'é', '[path]', '~'];
// The hostile units of familiar-vscode's own redaction test.
units.push('-eyJ', 'aa://', 'mysql ', '_key', 'A1/', 'password ', 'aa://a:', 'password:\n ', '+1 ', 'a@a:', '<token', 'sshpass ', 'define("', '<a.', '<', 'AUTH a ', '>',
  'net use ', 'vault login -a ', 'mongo ', 'keytool ', '-key-', 'login ', 'redis-cli ', 'name="key', 'secrets:\n- ', ' -p', 'a:1:', '~/a', '\\\\a\\', '<token' + 'token'.repeat(30));
const timings = units.map((unit) => {
  const input = unit.repeat(Math.ceil(200000 / unit.length)).slice(0, 200000);
  const started = process.hrtime.bigint();
  R.redact(input);
  return [Number(process.hrtime.bigint() - started) / 1e6, unit];
}).sort((a, b) => b[0] - a[0]);
const SLOWEST_ALLOWED_MS = 1500;
check('hostile 200k inputs stay linear', () => assert.ok(timings[0][0] < SLOWEST_ALLOWED_MS, JSON.stringify(timings.slice(0, 5))));
check('200k against 200 names stays linear', () => {
  const literals = Array.from({ length: 200 }, (unused, i) => ['name-number-' + i, '[session]']);
  const started = Date.now();
  R.redact('name-number- '.repeat(16000), { names: { literals, lines: new Set() } });
  assert.ok(Date.now() - started < SLOWEST_ALLOWED_MS, (Date.now() - started) + ' ms');
});

console.log('report-check ok: ' + results.length + ' checks; shared vectors ' + shared.redact + '/' + vectors.redact.length + ' redact ('
  + shared.identical + ' byte-identical, ' + (shared.redact - shared.identical) + ' also hide a host), ' + shared.keep + '/' + vectors.keep.length
  + ' keep, ' + shared.fingerprint + '/' + vectors.fingerprint.length + ' fingerprint; mobile ' + HIDE.length + ' hide, ' + KEEP.length
  + ' keep; ' + units.length + ' hostile 200k inputs, slowest ' + timings[0][0].toFixed(0) + ' ms (' + JSON.stringify(timings[0][1]) + ')');
