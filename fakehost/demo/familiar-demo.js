#!/usr/bin/env node
'use strict';
// The host command of the demo kit (TE-160). It only works on a demo computer: the fake host container or the demo
// account that provision.sh makes, both of which hold the marker file, because `reset` deletes conversation files.
//   familiar-demo seed <scenario>...   put the computer into the state a demo step starts from
//   familiar-demo close-panel          end the editor window that holds a session
//   familiar-demo write <file>         change one byte of a demo file, keeping its size and modification time
//   familiar-demo reset                stop what the kit started and delete what it wrote
//   familiar-demo list                 the scenarios
const fs = require('fs');
const path = require('path');
const { createKit, SCENARIOS, closePanel, writeConflict, reset } = require('./seed');

const MARKER = '.familiar-demo';
const USAGE = 2;

/** The kit of this user, or an error when this is not a demo computer. */
function demoKit(env) {
  const home = env.HOME;
  if (!home || !fs.existsSync(path.join(home, MARKER))) {
    throw new Error(`not a demo computer: ${MARKER} is missing from the home folder`);
  }
  const kit = createKit({ env, home });
  const outside = [kit.config.configDir, kit.config.stateDir].find((dir) => !path.resolve(dir).startsWith(`${home}${path.sep}`));
  if (outside) throw new Error(`${outside} is outside the home folder of the demo user`);
  return kit;
}

async function run(args, env) {
  const [verb, ...rest] = args;
  if (verb === 'list') return Object.keys(SCENARIOS);
  if (verb === 'seed' && rest.length > 0) {
    const unknown = rest.find((name) => !Object.hasOwn(SCENARIOS, name));
    if (unknown) throw new Error(`unknown scenario: ${unknown}`);
    const kit = demoKit(env);
    for (const name of rest) await SCENARIOS[name](kit);
    return rest.map((name) => `seeded ${name}`);
  }
  if (verb === 'close-panel') return closePanel(demoKit(env)).then(() => ['the editor window is closed']);
  if (verb === 'write' && rest.length === 1) {
    writeConflict(demoKit(env), rest[0]);
    return [`changed one byte of ${rest[0]}`];
  }
  if (verb === 'reset') return reset(demoKit(env)).then(() => ['reset']);
  return null;
}

async function main(args, env = process.env) {
  const lines = await run(args, env);
  if (lines) {
    lines.forEach((line) => process.stdout.write(`${line}\n`));
    return 0;
  }
  process.stderr.write('usage: familiar-demo seed <scenario>... | close-panel | write <file> | reset | list\n');
  return USAGE;
}

if (require.main === module) {
  main(process.argv.slice(2)).then(
    (code) => process.exit(code),
    (err) => {
      process.stderr.write(`familiar-demo: ${err.message}\n`);
      process.exit(1);
    },
  );
}

module.exports = { main, MARKER };
