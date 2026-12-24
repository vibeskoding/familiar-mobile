'use strict';
// Serves one debug APK as an update to an emulator, until Ctrl+C:
//   node fakehost/update/serve.js --apk <file> --signer <sha256 of its certificate> --version-code <n> [--channel pre]
// The signer is what `apksigner verify --print-certs` prints. Only debug builds look here (BuildSource.kt of feature-settings).
const fs = require('node:fs');
const { parseArgs } = require('node:util');
const { manifestFields, start } = require('./server');

/** The port that a debug build asks, and the address of this computer as an emulator sees it. */
const PORT = 8099;
const SEEN_BY_EMULATOR = `http://10.0.2.2:${PORT}`;
const PACKAGE = 'com.vibeskoding.familiar';
const MANIFESTS = { stable: '/update.json', pre: '/update-pre.json' };

const OPTIONS = {
  apk: { type: 'string' },
  signer: { type: 'string' },
  'version-code': { type: 'string' },
  'version-name': { type: 'string', default: 'test' },
  channel: { type: 'string', default: 'stable' },
  notes: { type: 'string', default: '' },
  halt: { type: 'boolean', default: false },
};

/** The checked command line; throws with a readable reason. */
function read(argv) {
  const { values } = parseArgs({ args: argv, options: OPTIONS });
  const versionCode = Number(values['version-code']);
  if (!values.apk) throw new Error('--apk is missing');
  if (!/^[0-9a-f]{64}$/.test(values.signer ?? '')) throw new Error('--signer must be 64 lower-case hex digits');
  if (!Number.isInteger(versionCode) || versionCode < 1) throw new Error('--version-code must be a whole number from 1');
  if (!Object.hasOwn(MANIFESTS, values.channel)) throw new Error('--channel must be stable or pre');
  return { ...values, versionCode, versionName: values['version-name'] };
}

/** Starts the server with the release on it. `port` is 0 in tests. */
async function serve(options, port = PORT) {
  const server = await start({ port });
  const apk = { bytes: fs.readFileSync(options.apk), signerSha256: options.signer, packageName: PACKAGE };
  const fields = (changes) => manifestFields({ apk, baseUrl: SEEN_BY_EMULATOR, changes });
  const { channel, versionCode, versionName, notes, halt } = options;
  server.put('/releases/familiar.apk', apk.bytes);
  // Without a readable stable manifest a pre-release is never offered, so there is always one.
  if (channel === 'pre') server.putManifest(MANIFESTS.stable, fields({ versionCode: 1 }));
  server.putManifest(MANIFESTS[channel], fields({ channel, versionCode, versionName, halt, ...(notes ? { notes } : {}) }));
  return server;
}

async function main() {
  const options = read(process.argv.slice(2));
  const server = await serve(options);
  console.log(`version ${options.versionCode} is served on port ${PORT}`);
  const end = () => server.close();
  process.once('SIGINT', end);
  process.once('SIGTERM', end);
}

if (require.main === module) main().catch((error) => { console.error(error.message); process.exitCode = 1; });

module.exports = { read, serve };
