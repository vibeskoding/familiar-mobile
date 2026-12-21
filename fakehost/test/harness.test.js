'use strict';
// Harness hygiene that needs no container: leftover keys of a crashed run are removed with the run (Q13).
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const { removeRun, KEY_ROOT } = require('../harness/host');

const HAS_DOCKER = spawnSync('docker', ['version', '--format', '{{.Server.Version}}'], { timeout: 15000 }).status === 0;

test('removeRun removes the key folders of its own run, and only those (Q13)', { skip: !HAS_DOCKER && 'no docker daemon' }, async () => {
  const run = `hygiene${process.pid}`;
  fs.mkdirSync(KEY_ROOT, { recursive: true, mode: 0o700 });
  const make = (name) => {
    const dir = path.join(KEY_ROOT, name);
    fs.mkdirSync(dir);
    fs.writeFileSync(path.join(dir, 'id_ed25519'), 'not a key');
    return dir;
  };
  const mine = [make(`${run}-aaa111`), make(`${run}-bbb222`)];
  const others = [make(`${run}0-ccc333`), make(`other${process.pid}-ddd444`)];
  try {
    assert.deepEqual(await removeRun(run), [], 'no container carried this run label');
    for (const dir of mine) assert.equal(fs.existsSync(dir), false, `${dir} was removed`);
    for (const dir of others) assert.equal(fs.existsSync(dir), true, `${dir} belongs to another run`);
  } finally {
    for (const dir of [...mine, ...others]) fs.rmSync(dir, { recursive: true, force: true });
  }
});

test('removeRun refuses a run id that could match other folders or leave the key root', { skip: !HAS_DOCKER && 'no docker daemon' }, async () => {
  for (const bad of ['', '../x', 'a/b', '*', 'a b']) await assert.rejects(removeRun(bad), /bad run id/, JSON.stringify(bad));
});
