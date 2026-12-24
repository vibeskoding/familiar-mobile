'use strict';
// Fake update server (TE-126): serves signed manifests and one release file, with a fault per address that a test picks.
// Every request is kept in `requests`, so a test can also prove that none was made.
const crypto = require('node:crypto');
const http = require('node:http');
const { envelope, rawPublicKey } = require('../../tools/release/manifest');

const DAY_S = 86400;
const MANIFEST_CAP_BYTES = 65536;
/** PKCS#8 bytes before a raw Ed25519 seed (RFC 8410 section 7). */
const PKCS8_PREFIX = Buffer.from('302e020100300506032b657004220420', 'hex');

/** A key anybody can derive: it only protects debug builds that point at this server, and a release never embeds it. */
function testKey(name) {
  const seed = crypto.createHash('sha256').update(`familiar fake update server, not a secret: ${name}`).digest();
  return crypto.createPrivateKey({ key: Buffer.concat([PKCS8_PREFIX, seed]), format: 'der', type: 'pkcs8' });
}

const sha256 = (bytes) => crypto.createHash('sha256').update(bytes).digest('hex');
const tagOf = (bytes) => `"${sha256(bytes).slice(0, 16)}"`;

/** What an address does instead of answering normally. Each takes (request, response, bytes). */
const FAULTS = {
  notFound: (_, response) => response.writeHead(404).end(),
  serverError: (_, response) => response.writeHead(503).end(),
  rateLimit: (_, response) => response.writeHead(403, { 'x-ratelimit-remaining': '0' }).end(),
  captivePortal: (_, response) => response.writeHead(200, { 'content-type': 'text/html' }).end('<html>Sign in to the network</html>'),
  malformed: (_, response) => response.writeHead(200).end('{"payload":'),
  oversized: (_, response) => response.writeHead(200).end(' '.repeat(MANIFEST_CAP_BYTES + 1)),
  wrongKey: (_, response, bytes) => {
    const payload = Buffer.from(JSON.parse(bytes.toString('utf8')).payload, 'base64');
    response.writeHead(200).end(envelope(payload, testKey('stranger')));
  },
  /** Half of what is left, then the connection breaks. */
  cut: (request, response, bytes) => {
    const { start, headers, status } = rangeOf(request, bytes);
    response.writeHead(status, headers);
    response.write(bytes.subarray(start, start + Math.floor((bytes.length - start) / 2)), () => response.destroy());
  },
};

/** The answer to a request with or without a position; a changed file (another tag) is sent from the start. */
function rangeOf(request, bytes) {
  const etag = tagOf(bytes);
  const asked = /^bytes=(\d+)-$/.exec(request.headers.range ?? '');
  const position = asked ? Number(asked[1]) : 0;
  if (asked && request.headers['if-range'] === etag && position < bytes.length) {
    const range = { 'content-range': `bytes ${position}-${bytes.length - 1}/${bytes.length}` };
    return { start: position, status: 206, headers: { etag, 'content-length': bytes.length - position, ...range } };
  }
  return { start: 0, status: 200, headers: { etag, 'content-length': bytes.length } };
}

function serve(request, response, bytes) {
  if (request.headers['if-none-match'] === tagOf(bytes)) return response.writeHead(304, { etag: tagOf(bytes) }).end();
  const { start, status, headers } = rangeOf(request, bytes);
  return response.writeHead(status, headers).end(request.method === 'HEAD' ? undefined : bytes.subarray(start));
}

/** The fields of a valid manifest for `apk`; `changes` replaces any of them. */
function manifestFields({ apk, baseUrl, nowS = Math.floor(Date.now() / 1000), changes = {} }) {
  return {
    schema: 1,
    channel: 'stable',
    versionCode: 2,
    versionName: '0.0.1',
    minSdk: 33,
    apks: { universal: { url: `${baseUrl}/releases/familiar.apk`, size: apk.bytes.length, sha256: sha256(apk.bytes), signerCertSha256: apk.signerSha256, packageName: apk.packageName } },
    issuedAt: nowS,
    validUntil: nowS + 90 * DAY_S,
    halt: false,
    blocked: [],
    notesUrl: `${baseUrl}/releases/notes`,
    ...changes,
  };
}

/** Starts the server on `host`:`port` (0 picks a free one). Close it with `close()`. */
async function start({ host = '127.0.0.1', port = 0 } = {}) {
  const files = new Map();
  const faults = new Map();
  const requests = [];
  const server = http.createServer((request, response) => {
    const path = new URL(request.url, 'http://server').pathname;
    requests.push({ method: request.method, path, headers: request.headers });
    const bytes = files.get(path);
    const fault = faults.get(path);
    if (fault) return FAULTS[fault](request, response, bytes ?? Buffer.alloc(0));
    return bytes ? serve(request, response, bytes) : response.writeHead(404).end();
  });
  await new Promise((resolve, reject) => server.once('error', reject).listen(port, host, resolve));
  const baseUrl = `http://${host}:${server.address().port}`;
  return {
    baseUrl,
    requests,
    publicKeyHex: rawPublicKey(testKey('manifest')).toString('hex'),
    put: (path, bytes) => files.set(path, Buffer.from(bytes)),
    putManifest: (path, fields) => files.set(path, Buffer.from(envelope(Buffer.from(JSON.stringify(fields)), testKey('manifest')))),
    /** `name` is a key of FAULTS; null ends the fault. */
    setFault: (path, name) => {
      if (name !== null && !Object.hasOwn(FAULTS, name)) throw new Error(`unknown fault: ${name}`);
      if (name === null) faults.delete(path);
      else faults.set(path, name);
    },
    close: () => new Promise((resolve) => {
      server.close(resolve);
      server.closeAllConnections();
    }),
  };
}

module.exports = { FAULTS, manifestFields, start, testKey };
