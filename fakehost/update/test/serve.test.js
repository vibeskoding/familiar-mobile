'use strict';
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const fs = require('node:fs');
const path = require('node:path');
const { test } = require('node:test');
const { read, serve } = require('../serve');

const SIGNER = 'ab'.repeat(32);
const args = (...extra) => ['--apk', 'a.apk', '--signer', SIGNER, '--version-code', '2', ...extra];

test('the command line is checked before anything starts', () => {
  assert.equal(read(args()).versionCode, 2);
  assert.throws(() => read(args().slice(2)), /--apk/);
  assert.throws(() => read(['--apk', 'a', '--signer', 'ab', '--version-code', '2']), /--signer/);
  for (const bad of ['0', '-1', '1.5', 'x', '']) {
    assert.throws(() => read(['--apk', 'a', '--signer', SIGNER, `--version-code=${bad}`]), /--version-code/, bad);
  }
  assert.throws(() => read(args('--channel', 'beta')), /--channel/);
  assert.throws(() => read(args('--unknown')));
});

test('an emulator gets a manifest that names this computer, and the file it describes', async (t) => {
  const folder = fs.mkdtempSync(path.join(__dirname, '.serve-'));
  t.after(() => fs.rmSync(folder, { recursive: true }));
  const apk = path.join(folder, 'a.apk');
  fs.writeFileSync(apk, 'not a real apk');
  const server = await serve(read(['--apk', apk, '--signer', SIGNER, '--version-code', '7', '--channel', 'pre', '--notes', 'Baru']), 0);
  t.after(() => server.close());
  const payload = async (at) => JSON.parse(Buffer.from((await (await fetch(server.baseUrl + at)).json()).payload, 'base64'));
  const pre = await payload('/update-pre.json');
  assert.deepEqual([pre.channel, pre.versionCode, pre.notes], ['pre', 7, 'Baru']);
  assert.equal(pre.apks.universal.url, 'http://10.0.2.2:8099/releases/familiar.apk');
  assert.equal((await payload('/update.json')).channel, 'stable');
  const file = Buffer.from(await (await fetch(`${server.baseUrl}/releases/familiar.apk`)).arrayBuffer());
  assert.equal(crypto.createHash('sha256').update(file).digest('hex'), pre.apks.universal.sha256);
});
