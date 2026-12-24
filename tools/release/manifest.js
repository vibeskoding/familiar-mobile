#!/usr/bin/env node
'use strict';
// Writes the signed update manifest `update.json` (docs/plan/02-architecture.md section 10.2, TE-72, TE-73).
//
//   node tools/release/manifest.js sign --fields fields.json --key <private key, PEM> --out update.json
//   node tools/release/manifest.js public-key --key <private key, PEM>     prints the 32 bytes the app embeds, as hex
//
// The owner runs it on the offline computer. The key is read from the path given and is never printed or copied.
// The file is {"payload": base64, "signature": base64}; the Ed25519 signature covers CONTEXT and then the payload bytes.
const crypto = require('node:crypto');
const fs = require('node:fs');
const { parseArgs } = require('node:util');

/** The same text as MANIFEST_CONTEXT in the app: a signature made for something else never fits a manifest. */
const CONTEXT = 'familiar-update-v1\n';
const RAW_KEY_BYTES = 32;

const message = (payload) => Buffer.concat([Buffer.from(CONTEXT), payload]);

/** The text of `update.json` for the bytes of a payload. */
function envelope(payload, privateKey) {
  if (privateKey.asymmetricKeyType !== 'ed25519') throw new Error('the manifest key must be an Ed25519 key');
  const signature = crypto.sign(null, message(payload), privateKey);
  return `${JSON.stringify({ payload: payload.toString('base64'), signature: signature.toString('base64') })}\n`;
}

/** The raw public key, 32 bytes. */
function rawPublicKey(privateKey) {
  return crypto.createPublicKey(privateKey).export({ type: 'spki', format: 'der' }).subarray(-RAW_KEY_BYTES);
}

function main(argv) {
  const { positionals, values } = parseArgs({
    args: argv,
    allowPositionals: true,
    options: { fields: { type: 'string' }, key: { type: 'string' }, out: { type: 'string' } },
  });
  const [command] = positionals;
  if (!values.key || (command === 'sign' && !(values.fields && values.out))) throw new Error('see the head of this file for the arguments');
  const key = crypto.createPrivateKey(fs.readFileSync(values.key));
  if (command === 'public-key') {
    process.stdout.write(`${rawPublicKey(key).toString('hex')}\n`);
  } else if (command === 'sign') {
    const payload = fs.readFileSync(values.fields);
    JSON.parse(payload.toString('utf8'));
    fs.writeFileSync(values.out, envelope(payload, key), { flag: 'wx' });
  } else {
    throw new Error(`unknown command: ${command}`);
  }
}

if (require.main === module) {
  try {
    main(process.argv.slice(2));
  } catch (error) {
    console.error(`manifest: ${error.message}`);
    process.exitCode = 1;
  }
}

module.exports = { CONTEXT, envelope, rawPublicKey };
