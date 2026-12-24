'use strict';
// Stands in for an editor window that holds a session: the phone takes a session for held when the parent of its process
// was started with `--type=extensionHost`. This process starts one child, writes the child's pid into the file named
// first, and ends it when it is told to end or after its longest life, so nothing is left behind.
//   node panel.js <pid file> --type=extensionHost
const { spawn } = require('child_process');
const fs = require('fs');

const MAX_LIFE_MS = 4 * 60 * 60 * 1000;
const SIGNALS = ['SIGTERM', 'SIGINT', 'SIGHUP'];

function main(pidFile) {
  const child = spawn(process.execPath, ['-e', `setTimeout(() => {}, ${MAX_LIFE_MS})`], { stdio: 'ignore' });
  fs.writeFileSync(pidFile, `${child.pid}\n`, { mode: 0o600 });
  const timer = setTimeout(() => child.kill('SIGTERM'), MAX_LIFE_MS);
  SIGNALS.forEach((signal) => process.on(signal, () => child.kill('SIGTERM')));
  child.on('exit', () => {
    clearTimeout(timer);
    fs.rmSync(pidFile, { force: true });
    process.exit(0);
  });
}

main(process.argv[2]);
