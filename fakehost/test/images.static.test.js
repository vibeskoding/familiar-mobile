'use strict';
// Static checks of the fake host image definitions (no docker needed): every image reference is pinned by version and digest,
// every package by exact version, and the three images really differ in OpenSSH version. A reference that is not pinned,
// or a pin that is missing, fails here before any build.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { REPO } = require('./support');

const IMAGES = path.join(REPO, 'fakehost', 'images');
const VARIANTS = JSON.parse(fs.readFileSync(path.join(IMAGES, 'variants.json'), 'utf8')).variants;
const DIGEST = /^sha256:[0-9a-f]{64}$/;
const PINNED_REFERENCE = /^([a-z0-9./-]+):([A-Za-z0-9._-]+)@(sha256:[0-9a-f]{64})$/;
const BARE_MAJOR = /^\d+(-[a-z0-9]+)?$/;
const read = (file) => fs.readFileSync(file, 'utf8');
const dockerfileOf = (variant) => read(path.join(REPO, variant.dockerfile));

/** The image references of the FROM lines of a Dockerfile (stage names dropped). */
const referencesOf = (text) => [...text.matchAll(/^FROM\s+(\S+)(?:\s+AS\s+\S+)?\s*$/gm)].map((m) => m[1]);

/** The problems with an image reference: none when it is `name:exact-tag@sha256:<64 hex>`. */
function referenceProblems(reference) {
  const match = PINNED_REFERENCE.exec(reference);
  if (!match) return ['not name:tag@sha256:digest'];
  const [, , tag] = match;
  const problems = [];
  if (tag === 'latest' || tag === 'stable' || tag === 'lts') problems.push(`floating tag ${tag}`);
  if (BARE_MAJOR.test(tag)) problems.push(`bare major tag ${tag}`);
  if (!/\d/.test(tag)) problems.push(`tag ${tag} has no version`);
  return problems;
}

test('referenceProblems: true and false positives', () => {
  const sha = `sha256:${'a'.repeat(64)}`;
  assert.deepEqual(referenceProblems(`node:24.23.0-bookworm-slim@${sha}`), []);
  assert.deepEqual(referenceProblems(`ubuntu:jammy-20261110@${sha}`), []);
  assert.deepEqual(referenceProblems(`debian:12.14-slim@${sha}`), []);
  assert.deepEqual(referenceProblems(`registry.example/team/img:1.2.3@${sha}`), []);
  for (const bad of ['node:24.23.0', `node@${sha}`, `node:latest@${sha}`, `node:24@${sha}`, `node:24-slim@${sha}`, `node:lts@${sha}`, 'node', `node:24.23.0@sha256:${'a'.repeat(63)}`, `node:24.23.0@sha1:${'a'.repeat(40)}`, `node:jammy@${sha}`, `node:24.23.0@${sha.toUpperCase()}`]) {
    assert.notDeepEqual(referenceProblems(bad), [], bad);
  }
});

for (const variant of VARIANTS) {
  test(`${variant.name}: every FROM is pinned by exact version and digest`, () => {
    const references = referencesOf(dockerfileOf(variant));
    assert.equal(references.length, 2, 'the node stage and the base');
    for (const reference of references) assert.deepEqual(referenceProblems(reference), [], reference);
    assert.ok(references.every((r) => r.includes('@sha256:')), 'image references contain @sha256:');
  });

  test(`${variant.name}: packages are installed by exact version, and the installed version is checked`, () => {
    const text = dockerfileOf(variant);
    const installs = [...text.matchAll(/(?:apt-get install|apk add)([^&\\\n]*)/g)].map((m) => m[1]);
    assert.equal(installs.length, 1);
    const quoted = installs[0].match(/"[^"]+"/g) || [];
    assert.ok(quoted.length >= 2, 'openssh-server and tini at least');
    for (const spec of quoted) assert.match(spec, /^"[a-z0-9+.-]+(\+\+)?=\$\{[A-Z_]+\}"$/, `${spec} is name=\${PIN}`);
    for (const [, arg, value] of text.matchAll(/^ARG ([A-Z_]+_VERSION)=(\S+)$/gm)) assert.ok(value.length > 2 && !/^\*|latest/.test(value), `${arg}=${value}`);
    assert.ok(text.includes(variant.openssh), `the build checks OpenSSH ${variant.openssh}`);
    assert.match(text, new RegExp(`fam\\.fakehost\\.openssh="${variant.openssh.replace('.', '\\.')}"`));
    assert.match(text, new RegExp(`fam\\.fakehost\\.variant="${variant.name}"`));
  });

  test(`${variant.name}: the image runs as sshd under tini with no secret and no unpinned download in the build`, () => {
    const text = dockerfileOf(variant);
    assert.match(text, /ENTRYPOINT \["tini", "--", "\/opt\/fakehost\/entrypoint\.sh"\]/);
    assert.doesNotMatch(text, /curl|wget|npm |pip |git clone|ADD https?:/, 'nothing is downloaded outside pinned packages and images');
    assert.doesNotMatch(text, /PRIVATE KEY|password|passwd/i);
    assert.match(text, /sed -i 's\/\^famtest:!:\/famtest:\*:\/' \/etc\/shadow/, 'the account is unlocked without a password');
  });
}

test('the three variants have different OpenSSH versions, one name each, and tags that carry the version', () => {
  assert.deepEqual(new Set(VARIANTS.map((v) => v.openssh)).size, 3);
  assert.deepEqual(new Set(VARIANTS.map((v) => v.name)).size, 3);
  assert.deepEqual(VARIANTS.map((v) => v.openssh), ['8.9p1', '9.2p1', '10.3p1']);
  for (const v of VARIANTS) assert.equal(v.tag, `fam-fakehost/${v.name}:openssh-${v.openssh}`);
});

test('no shipped file under fakehost uses a floating tag, and no private key is committed', () => {
  const files = [];
  const walk = (dir) => fs.readdirSync(dir, { withFileTypes: true }).forEach((e) => (e.isDirectory() ? walk(path.join(dir, e.name)) : files.push(path.join(dir, e.name))));
  walk(path.join(REPO, 'fakehost'));
  const shipped = files.filter((f) => !f.includes(`${path.sep}test${path.sep}`));
  assert.ok(shipped.length > 20);
  for (const file of shipped) {
    const text = read(file);
    assert.doesNotMatch(text, /:latest\b/, file);
    assert.doesNotMatch(text, /-----BEGIN [A-Z ]*PRIVATE KEY-----/, file);
  }
});

test('the entry point refuses bad input before it starts sshd', () => {
  const text = read(path.join(IMAGES, 'common', 'entrypoint.sh'));
  assert.match(text, /^set -eu$/m);
  assert.match(text, /^set -- -D -e -f \/etc\/fakehost\/sshd_config$/m);
  assert.match(text, /^exec \/usr\/sbin\/sshd "\$@"$/m);
  // A password is taken only when the caller asks for it, as the demo computers do.
  assert.equal(text.match(/PasswordAuthentication=yes/g).length, 1);
  assert.match(text, /^if \[ "\$\{FAKEHOST_PASSWORD_AUTH:-\}" = 1 \]; then set -- -o PasswordAuthentication=yes "\$@"; fi$/m);
  for (const refusal of ['one line', 'OpenSSH public key line', 'login or plain', 'set FAKEHOST_AUTHORIZED_KEY']) assert.ok(text.includes(refusal), refusal);
  assert.match(read(path.join(IMAGES, 'common', 'sshd_config')), /^PasswordAuthentication no$/m);
  assert.match(read(path.join(IMAGES, 'common', 'sshd_config')), /^AcceptEnv FAMILIAR_\*$/m);
});

test('the build context lists only what the images copy', () => {
  const ignore = read(path.join(REPO, '.dockerignore')).split('\n').filter((l) => l && !l.startsWith('#'));
  assert.deepEqual(ignore, ['*', '!fakehost/stub', '!fakehost/oracle', '!fakehost/lib', '!fakehost/demo', '!fakehost/images/common', '!conformance/reference', 'fakehost/stub/test', 'fakehost/oracle/test', 'fakehost/demo/test', 'fakehost/lib/test']);
  for (const variant of VARIANTS) {
    const copies = [...dockerfileOf(variant).matchAll(/^COPY (?!--from)(\S+) /gm)].map((m) => m[1]);
    // Only the Debian image is a demo computer: it also holds git and the demo kit.
    const demo = variant.name === 'debian-12' ? ['fakehost/demo'] : [];
    assert.deepEqual(copies, ['fakehost/images/common/sshd_config', 'fakehost/images/common/entrypoint.sh', 'fakehost/stub', 'fakehost/oracle', 'fakehost/lib', ...demo, 'conformance/reference']);
  }
});
