#!/usr/bin/env node
'use strict';
// The Doze commands of TE-09, scripted for an emulator or a phone on adb:
//   node tools/device/doze.js enter|light|leave|state [--serial <id>] [--adb <path>]
// `enter` takes the device into deep Doze and `light` into light Doze, both as if unplugged; `leave` undoes it and gives
// the battery back to the device. Each adb call has a time limit. Always run `leave` after a test.
const { execFileSync } = require('child_process');

const TIMEOUT_MS = 30000;
const USAGE = 2;
const COMMANDS = Object.freeze({
  enter: [['dumpsys', 'battery', 'unplug'], ['dumpsys', 'deviceidle', 'force-idle', 'deep']],
  light: [['dumpsys', 'battery', 'unplug'], ['dumpsys', 'deviceidle', 'force-idle', 'light']],
  leave: [['dumpsys', 'deviceidle', 'unforce'], ['dumpsys', 'battery', 'reset']],
  state: [['dumpsys', 'deviceidle', 'get', 'deep'], ['dumpsys', 'deviceidle', 'get', 'light']],
});

/** The adb argument lists of `command` on the device `serial`. */
function adbCalls(command, serial) {
  if (!Object.hasOwn(COMMANDS, command)) throw new Error(`unknown command: ${command}`);
  return COMMANDS[command].map((shell) => [...(serial ? ['-s', serial] : []), 'shell', ...shell]);
}

function parseArgs(argv) {
  const [command, ...rest] = argv;
  const options = { command, serial: null, adb: 'adb' };
  for (let i = 0; i < rest.length; i += 2) {
    if (!['--serial', '--adb'].includes(rest[i]) || !rest[i + 1]) throw new Error(`unknown option or missing value: ${rest[i]}`);
    options[rest[i].slice(2)] = rest[i + 1];
  }
  return options;
}

function main(argv, run = execFileSync, out = process.stdout) {
  const { command, serial, adb } = parseArgs(argv);
  for (const args of adbCalls(command, serial)) out.write(run(adb, args, { timeout: TIMEOUT_MS, encoding: 'utf8' }));
}

if (require.main === module) {
  try {
    main(process.argv.slice(2));
  } catch (failed) {
    process.stderr.write(`doze: ${failed.message}\n`);
    process.exit(USAGE);
  }
}

module.exports = { main, adbCalls, parseArgs };
