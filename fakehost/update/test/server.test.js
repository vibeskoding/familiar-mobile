'use strict';
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const { after, before, beforeEach, test } = require('node:test');
const { CONTEXT } = require('../../../tools/release/manifest');
const { FAULTS, manifestFields, start, testKey } = require('../server');

const MANIFEST = '/stable/update.json';
const APK = '/releases/familiar.apk';
const apk = { bytes: Buffer.alloc(1000, 7), signerSha256: 'cd'.repeat(32), packageName: 'com.vibeskoding.familiar.debug' };

let server;
const get = (path, headers = {}) => fetch(server.baseUrl + path, { headers });

before(async () => {
  server = await start();
});
after(() => server.close());
beforeEach(() => {
  server.setFault(MANIFEST, null);
  server.setFault(APK, null);
  server.put(APK, apk.bytes);
  server.putManifest(MANIFEST, manifestFields({ apk, baseUrl: server.baseUrl }));
  server.requests.length = 0;
});

const verifies = (file, key) => {
  const payload = Buffer.from(file.payload, 'base64');
  return crypto.verify(null, Buffer.concat([Buffer.from(CONTEXT), payload]), key, Buffer.from(file.signature, 'base64'));
};

test('a manifest is signed with the test key and names the served file', async () => {
  const file = await (await get(MANIFEST)).json();
  assert.ok(verifies(file, crypto.createPublicKey(testKey('manifest'))));
  const fields = JSON.parse(Buffer.from(file.payload, 'base64').toString('utf8'));
  assert.equal(fields.apks.universal.url, server.baseUrl + APK);
  assert.equal(fields.apks.universal.sha256, crypto.createHash('sha256').update(apk.bytes).digest('hex'));
});

test('a known manifest is not sent again', async () => {
  const etag = (await get(MANIFEST)).headers.get('etag');
  assert.equal((await get(MANIFEST, { 'if-none-match': etag })).status, 304);
  assert.equal((await get(MANIFEST, { 'if-none-match': '"other"' })).status, 200);
});

test('a download goes on only while the file is the same', async () => {
  const etag = (await get(APK)).headers.get('etag');
  const headers = { range: 'bytes=600-', 'if-range': etag };
  const rest = await get(APK, headers);
  assert.equal(rest.status, 206);
  assert.equal(rest.headers.get('content-range'), 'bytes 600-999/1000');
  assert.equal((await rest.arrayBuffer()).byteLength, 400);

  server.put(APK, Buffer.alloc(1000, 8));
  const changed = await get(APK, headers);
  assert.equal(changed.status, 200);
  assert.equal((await changed.arrayBuffer()).byteLength, 1000);
});

test('each fault answers as its name says', async () => {
  const statusOf = { notFound: 404, serverError: 503, rateLimit: 403, captivePortal: 200, malformed: 200, oversized: 200, wrongKey: 200 };
  for (const [fault, status] of Object.entries(statusOf)) {
    server.setFault(MANIFEST, fault);
    const answer = await get(MANIFEST);
    assert.equal(answer.status, status, fault);
    const text = await answer.text();
    if (fault === 'malformed' || fault === 'captivePortal') assert.throws(() => JSON.parse(text), fault);
    if (fault === 'oversized') assert.equal(text.length, 65537);
    if (fault === 'wrongKey') assert.ok(!verifies(JSON.parse(text), crypto.createPublicKey(testKey('manifest'))));
  }
  assert.deepEqual(Object.keys(FAULTS).sort(), [...Object.keys(statusOf), 'cut'].sort());
});

test('a cut breaks the connection before the end', async () => {
  server.setFault(APK, 'cut');
  await assert.rejects(async () => (await get(APK)).arrayBuffer());
  server.setFault(APK, null);
  assert.equal((await (await get(APK)).arrayBuffer()).byteLength, 1000);
});

test('an unknown fault is refused, an unknown path is 404, and every request is kept', async () => {
  assert.throws(() => server.setFault(APK, 'toString'), /unknown fault/);
  assert.equal((await get('/other')).status, 404);
  assert.deepEqual(server.requests.map((request) => request.path), ['/other']);
});
