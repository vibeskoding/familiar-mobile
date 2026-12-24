'use strict';
// Harness hygiene: leftover keys of a crashed run are removed with the run (Q13); the key logic needs no docker (D4).
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const { removeRun, KEY_ROOT, VARIANTS, imageExists, docker, NAME_PREFIX } = require('../harness/host');

const HAS_DOCKER = spawnSync('docker', ['version', '--format', '{{.Server.Version}}'], { timeout: 15000 }).status === 0;

const { removeRunKeys } = require('../harness/host');
const { scratchDir } = require('./scratch');

test('removeRunKeys removes the key folders of its own run, and only those (Q13, D4)', () => {
  const root = scratchDir('keys');
  const make = (name) => {
    const dir = path.join(root, name);
    fs.mkdirSync(dir);
    fs.writeFileSync(path.join(dir, 'id_ed25519'), 'not a key');
    return dir;
  };
  const mine = ['r7-aaa111', 'r7-bbb222'].map(make);
  const others = ['r70-ccc333', 'r7', 'other-ddd444'].map(make);
  assert.deepEqual(removeRunKeys('r7', root).sort(), ['r7-aaa111', 'r7-bbb222']);
  for (const dir of mine) assert.equal(fs.existsSync(dir), false, `${dir} was removed`);
  for (const dir of others) assert.equal(fs.existsSync(dir), true, `${dir} belongs to another run`);
  assert.deepEqual(removeRunKeys('r7', root), [], 'nothing left to remove');
  assert.deepEqual(removeRunKeys('r7', path.join(root, 'missing')), [], 'a missing key root is fine');
});

test('removeRunKeys refuses a run id that could match other folders or leave the key root, without docker (D4)', () => {
  const root = scratchDir('keys-bad');
  fs.mkdirSync(path.join(root, 'victim-1'));
  for (const bad of ['', '../x', 'a/b', '*', 'a b', '.', 'A']) assert.throws(() => removeRunKeys(bad, root), /bad run id/, JSON.stringify(bad));
  assert.equal(fs.existsSync(path.join(root, 'victim-1')), true);
});

test('removeRun removes the keys of its run and asks docker for the run\'s containers', { skip: !HAS_DOCKER && 'no docker daemon' }, async () => {
  const run = `hygiene${process.pid}`;
  fs.mkdirSync(KEY_ROOT, { recursive: true, mode: 0o700 });
  const dir = path.join(KEY_ROOT, `${run}-aaa111`);
  fs.mkdirSync(dir);
  try {
    assert.deepEqual(await removeRun(run), [], 'no container carried this run label');
    assert.equal(fs.existsSync(dir), false);
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
});

test('removeRun removes a container that was left under the label of its run', { skip: !HAS_DOCKER && 'no docker daemon' }, async (t) => {
  const built = [];
  for (const variant of VARIANTS) if (await imageExists(variant)) built.push(variant);
  if (built.length === 0) return t.skip('no fake host image is built');
  const run = `left${process.pid}`;
  const name = `${NAME_PREFIX}${run}`;
  assert.equal((await docker(['create', '--name', name, '--label', `fam-fakehost.run=${run}`, built[0].tag])).code, 0);
  try {
    assert.deepEqual(await removeRun(run), [name]);
    assert.notEqual((await docker(['container', 'inspect', name])).code, 0);
  } finally {
    await docker(['rm', '--force', name]);
  }
});

test('removeRun refuses a bad run id', { skip: !HAS_DOCKER && 'no docker daemon' }, async () => {
  for (const bad of ['', '../x', 'a/b']) await assert.rejects(removeRun(bad), /bad run id/, JSON.stringify(bad));
});
