'use strict';
// The worker socket: only the owner may reach it, however deep the state folder is.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const ipc = require('../src/ipc');
const { scratchDir } = require('../../test/scratch');

const NAME = 'abcdef12.sock';
const answered = (connection) => new Promise((resolve) => connection.onMessage(resolve));

/** A listening echo server in `dir`; resolves `{server, endpoint}`. */
async function serve(dir) {
  const endpoint = { dir, name: NAME };
  const server = await ipc.listen(endpoint, (c) => c.onMessage((m) => c.send({ t: 'echo', got: m.t })));
  return { server, endpoint };
}

test('a client and a server talk through a private run directory, at any path length', async (t) => {
  const deep = path.join(scratchDir('ipc-deep'), 'a'.repeat(60), 'b'.repeat(60), 'run');
  assert.ok(path.join(deep, NAME).length > 150, 'longer than the 107-byte socket path limit');
  const { server, endpoint } = await serve(deep);
  t.after(() => server.close());
  const client = await ipc.connect(endpoint);
  client.send({ t: 'ping' });
  assert.deepEqual(await answered(client), { t: 'echo', got: 'ping' });
  client.close();
});

test('the run directory is 0700 and the socket file is 0600', async (t) => {
  const dir = path.join(scratchDir('ipc-modes'), 'run');
  const { server } = await serve(dir);
  t.after(() => server.close());
  assert.equal(fs.statSync(dir).mode & 0o777, 0o700);
  assert.equal(fs.statSync(path.join(dir, NAME)).mode & 0o777, 0o600);
});

test('a run directory that allows group or other access is refused, also when it already exists', async () => {
  const dir = path.join(scratchDir('ipc-loose'), 'run');
  fs.mkdirSync(dir, { mode: 0o755 });
  fs.chmodSync(dir, 0o755);
  await assert.rejects(serve(dir), (err) => err instanceof ipc.UnsafeSocketDir && /mode 755/.test(err.message));
  for (const mode of [0o770, 0o707, 0o701, 0o710]) {
    fs.chmodSync(dir, mode);
    assert.throws(() => ipc.openPrivateDir(dir), ipc.UnsafeSocketDir, mode.toString(8));
  }
  fs.chmodSync(dir, 0o700);
  const { fd } = ipc.openPrivateDir(dir);
  fs.closeSync(fd);
});

test('a client refuses to connect when the directory was loosened after the server started', async (t) => {
  const dir = path.join(scratchDir('ipc-loosened'), 'run');
  const { server, endpoint } = await serve(dir);
  t.after(() => server.close());
  fs.chmodSync(dir, 0o755);
  await assert.rejects(ipc.connect(endpoint), ipc.UnsafeSocketDir);
  fs.chmodSync(dir, 0o700);
  (await ipc.connect(endpoint)).close();
});

test('a directory owned by another user is refused (checked with a different expected uid)', () => {
  const dir = path.join(scratchDir('ipc-owner'), 'run');
  assert.throws(() => ipc.openPrivateDir(dir, process.getuid() + 1), (err) => err instanceof ipc.UnsafeSocketDir && /owned by uid/.test(err.message));
});

test('a symlink in place of the run directory is refused, even when it points at a private directory', () => {
  const base = scratchDir('ipc-symlink');
  const real = path.join(base, 'real');
  fs.mkdirSync(real, { mode: 0o700 });
  const link = path.join(base, 'run');
  fs.symlinkSync(real, link);
  assert.throws(() => ipc.openPrivateDir(link), (err) => err instanceof ipc.UnsafeSocketDir && /not a plain directory/.test(err.message));
});

test('a file in place of the run directory is refused', () => {
  const file = path.join(scratchDir('ipc-file'), 'run');
  fs.writeFileSync(file, 'x');
  assert.throws(() => ipc.openPrivateDir(file), Error);
});

test('connecting where nothing listens fails; a stale socket file is replaced by a new server', async (t) => {
  const dir = path.join(scratchDir('ipc-stale'), 'run');
  fs.mkdirSync(dir, { mode: 0o700 });
  await assert.rejects(ipc.connect({ dir, name: NAME }));
  const first = await serve(dir);
  await first.server.close();
  fs.writeFileSync(path.join(dir, NAME), 'stale');
  const second = await serve(dir);
  t.after(() => second.server.close());
  const client = await ipc.connect(second.endpoint);
  client.send({ t: 'again' });
  assert.deepEqual(await answered(client), { t: 'echo', got: 'again' });
  client.close();
});

test('closing the server removes the socket file and ends the clients', async () => {
  const dir = path.join(scratchDir('ipc-close'), 'run');
  const { server, endpoint } = await serve(dir);
  const client = await ipc.connect(endpoint);
  const closed = new Promise((resolve) => client.onClose(resolve));
  await server.close();
  await closed;
  assert.equal(fs.existsSync(path.join(dir, NAME)), false);
});

test('the directory descriptor of a connection is closed exactly once, even when the socket fails after it connected (Q7)', async (t) => {
  const dir = path.join(scratchDir('ipc-fd'), 'run');
  // A server that drops every connection at once: the client connects, writes into the closed peer and its socket emits `error` (EPIPE).
  const { fd, address } = ipc.openPrivateDir(dir);
  const raw = require('net').createServer((s) => s.destroy());
  await new Promise((resolve) => raw.listen(address('reset.sock'), resolve));
  fs.closeSync(fd);
  t.after(() => new Promise((resolve) => raw.close(resolve)));
  const events = [];
  const { openSync, closeSync } = fs;
  fs.openSync = (...args) => { const opened = openSync(...args); events.push(['open', opened]); return opened; };
  fs.closeSync = (descriptor) => { events.push(['close', descriptor]); return closeSync(descriptor); };
  try {
    for (let i = 0; i < 20; i += 1) {
      const client = await ipc.connect({ dir, name: 'reset.sock' }).catch(() => null);
      if (client) {
        client.send({ t: 'x' });
        client.send({ t: 'y' });
      }
      await new Promise((resolve) => setTimeout(resolve, 5));
    }
  } finally {
    fs.openSync = openSync;
    fs.closeSync = closeSync;
  }
  assert.ok(events.length >= 40, 'twenty connections opened and closed a descriptor each');
  const open = new Set();
  for (const [kind, descriptor] of events) {
    if (kind === 'open') open.add(descriptor);
    else {
      assert.ok(open.has(descriptor), `descriptor ${descriptor} was closed twice (or closed without being opened by this test)`);
      open.delete(descriptor);
    }
  }
});

test('the stub refuses a platform other than Linux, where the socket cannot be bound without a check-to-use gap (S2)', () => {
  assert.throws(() => ipc.openPrivateDir(path.join(scratchDir('ipc-platform'), 'run'), undefined, 'darwin'), ipc.UnsupportedPlatform);
  assert.throws(() => ipc.openPrivateDir(path.join(scratchDir('ipc-platform'), 'run'), undefined, 'win32'), /Linux/);
  const { fd } = ipc.openPrivateDir(path.join(scratchDir('ipc-platform'), 'run'), undefined, 'linux');
  fs.closeSync(fd);
});

test('close() resolves once the peer has read everything and closed; every message written before it was delivered (D2)', async (t) => {
  const dir = path.join(scratchDir('ipc-graceful'), 'run');
  const got = [];
  const server = await ipc.listen({ dir, name: NAME }, (c) => c.onMessage((m) => { got.push(m.n); c.send({ t: 'ack', n: m.n }); }));
  t.after(() => server.close());
  const client = await ipc.connect({ dir, name: NAME });
  for (let n = 0; n < 50; n += 1) client.send({ t: 'x', n });
  await client.close();
  assert.deepEqual(got, Array.from({ length: 50 }, (_, n) => n), 'all 50 reached the server, in order, although the client closed at once');
  await client.close();
});

test('close() is bounded: a peer that never closes does not hold the caller beyond the close timeout (D2)', async (t) => {
  const dir = path.join(scratchDir('ipc-bounded'), 'run');
  const { fd, address } = ipc.openPrivateDir(dir);
  const sockets = [];
  const raw = require('net').createServer({ allowHalfOpen: true }, (s) => sockets.push(s));
  await new Promise((resolve) => raw.listen(address('mute.sock'), resolve));
  fs.closeSync(fd);
  t.after(() => new Promise((resolve) => { sockets.forEach((x) => x.destroy()); raw.close(resolve); }));
  const client = await ipc.connect({ dir, name: 'mute.sock' });
  const started = Date.now();
  await client.close();
  const took = Date.now() - started;
  assert.ok(took >= 1800 && took < 4000, `closed after ${took} ms`);
});
