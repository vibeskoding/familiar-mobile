'use strict';
// Demo computers in containers, for the end-to-end steps on an emulator, which reaches them at 10.0.2.2.
//   node fakehost/demo/computer.js up [scenario]...      a new computer, seeded; prints how to add it to the app
//   node fakehost/demo/computer.js demo <name> <args>... runs `familiar-demo <args>` on it (seed, close-panel, write, reset)
//   node fakehost/demo/computer.js down                  removes every demo computer and its keys
// The computer takes the printed password so that the app can install its own key, as the set-up steps do. It is a
// throw-away password of a container that listens on 127.0.0.1 only.
const crypto = require('crypto');
const fs = require('fs');
const host = require('../harness/host');

const RUN_ID = 'demo';
const VARIANT = 'debian-12';
const MEMORY = '1g';
const PASSWORD_BYTES = 12;
const EMULATOR_HOST = '10.0.2.2';
const DEMO_TIMEOUT_MS = 180000;
const USAGE = 2;

/** `familiar-demo args` as the test user of the container `name`. */
const demoOn = (name, args) => host.docker(
  ['exec', '--user', host.TEST_USER, '--env', `HOME=${host.TEST_HOME}`, name, `${host.TEST_HOME}/.local/bin/familiar-demo`, ...args],
  { timeoutMs: DEMO_TIMEOUT_MS },
);

/** The SHA-256 fingerprint of an `ssh-ed25519 AAAA…` line, as `ssh-keygen -lf` prints it. */
const fingerprintOf = (keyLine) => `SHA256:${crypto.createHash('sha256').update(Buffer.from(keyLine.split(' ')[1], 'base64')).digest('base64').replace(/=+$/, '')}`;

async function up(scenarios, out) {
  const variant = host.variantNamed(VARIANT);
  await host.buildImage(variant);
  const computer = await host.startHost(variant, { runId: RUN_ID, memory: MEMORY, env: { FAKEHOST_PASSWORD_AUTH: '1', FAKEHOST_DEMO: '1' } });
  try {
    const password = crypto.randomBytes(PASSWORD_BYTES).toString('base64url');
    const set = await computer.dockerExec(['chpasswd'], { input: `${host.TEST_USER}:${password}\n` });
    if (set.code !== 0) throw new Error(`setting the password failed: ${set.stderr}`);
    if (scenarios.length > 0) {
      const seeded = await demoOn(computer.name, ['seed', ...scenarios]);
      if (seeded.code !== 0) throw new Error(seeded.stderr.trim());
      out.write(seeded.stdout);
    }
    const keyLine = fs.readFileSync(computer.knownHosts, 'utf8').trim().split(' ').slice(1).join(' ');
    out.write([
      `name:        ${computer.name}`,
      `address:     ${EMULATOR_HOST}:${computer.port} from the emulator, 127.0.0.1:${computer.port} from this machine`,
      `user:        ${host.TEST_USER}`,
      `password:    ${password}`,
      `fingerprint: ${fingerprintOf(keyLine)} (ed25519)`,
      '',
    ].join('\n'));
  } catch (failed) {
    await computer.stop();
    throw failed;
  }
  return 0;
}

async function run(argv, out = process.stdout, err = process.stderr) {
  const [verb, ...rest] = argv;
  if (verb === 'up') return up(rest, out);
  if (verb === 'demo' && rest.length > 1 && rest[0].startsWith(host.NAME_PREFIX)) {
    const done = await demoOn(rest[0], rest.slice(1));
    out.write(done.stdout);
    err.write(done.stderr);
    return done.code;
  }
  if (verb === 'down' && rest.length === 0) {
    (await host.removeRun(RUN_ID)).forEach((name) => out.write(`removed ${name}\n`));
    return 0;
  }
  err.write('usage: computer.js up [scenario]... | demo <name> <args>... | down\n');
  return USAGE;
}

if (require.main === module) {
  run(process.argv.slice(2)).then(
    (code) => process.exit(code),
    (failed) => {
      process.stderr.write(`computer: ${failed.message}\n`);
      process.exit(1);
    },
  );
}

module.exports = { run, fingerprintOf };
