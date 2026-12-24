'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const net = require('net');
const { once } = require('events');
const { createFaultProxy, createControl, parseArgs } = require('../faultproxy');

const LATENCY_MS = 80;
// A timer may fire a millisecond before the wall clock shows the whole wait.
const CLOCK_SLACK_MS = 5;

/** An echo server and a proxy in front of it; everything closes with the test. */
async function setup(t) {
  const sockets = new Set();
  const echo = net.createServer((socket) => {
    sockets.add(socket);
    socket.on('error', () => {});
    socket.on('close', () => sockets.delete(socket));
    socket.pipe(socket);
  });
  await new Promise((resolve) => echo.listen(0, '127.0.0.1', resolve));
  const proxy = createFaultProxy({ to: { host: '127.0.0.1', port: echo.address().port } });
  const port = await proxy.listen(0);
  const clients = [];
  t.after(async () => {
    clients.forEach((client) => client.destroy());
    await proxy.close();
    sockets.forEach((socket) => socket.destroy());
    await new Promise((resolve) => echo.close(resolve));
  });
  const connect = async () => {
    const client = net.connect(port, '127.0.0.1');
    clients.push(client);
    client.on('error', () => {});
    await once(client, 'connect');
    return client;
  };
  return { proxy, connect, echoSockets: sockets };
}

/** The next `length` bytes of `socket`. */
const read = (socket, length) => new Promise((resolve) => {
  let got = '';
  const take = (chunk) => {
    got += chunk;
    if (got.length < length) return;
    socket.off('data', take);
    resolve(got);
  };
  socket.on('data', take);
});

test('bytes pass both ways, and latency delays them without changing their order', async (t) => {
  const { proxy, connect } = await setup(t);
  const client = await connect();
  client.write('one ');
  assert.equal(await read(client, 4), 'one ');
  proxy.fault('latency', { ms: String(LATENCY_MS) });
  const started = Date.now();
  client.write('two ');
  client.write('three ');
  client.write('four');
  assert.equal(await read(client, 14), 'two three four');
  assert.ok(Date.now() - started >= 2 * LATENCY_MS - CLOCK_SLACK_MS, 'there and back');
});

test('a cut resets the connection and refuses new ones until restore', async (t) => {
  const { proxy, connect, echoSockets } = await setup(t);
  const client = await connect();
  client.write('x');
  await read(client, 1);
  const closed = new Promise((resolve) => client.on('close', resolve));
  proxy.fault('cut');
  await closed;
  // The connection is reset either before it opens or right after, so only its end can be waited for.
  await connect().then((socket) => new Promise((resolve) => socket.on('close', resolve)), () => 'refused');
  assert.deepEqual(proxy.state(), { mode: 'cut', latencyMs: 0, connections: 0 });
  proxy.fault('restore');
  const again = await connect();
  again.write('y');
  assert.equal(await read(again, 1), 'y');
  assert.ok(echoSockets.size >= 1);
});

test('half-open leaves the phone with a silent connection while the computer sees its side end', async (t) => {
  const { proxy, connect, echoSockets } = await setup(t);
  const client = await connect();
  client.write('x');
  await read(client, 1);
  const [computerSide] = echoSockets;
  const ended = once(computerSide, 'close');
  proxy.fault('half-open');
  await ended;
  let answered = '';
  client.on('data', (chunk) => {
    answered += chunk;
  });
  client.write('lost');
  const black = await connect();
  black.write('lost too');
  black.on('data', (chunk) => {
    answered += chunk;
  });
  // A round trip through the proxy's own control flow, long enough for an echo to have come back if one were sent.
  await new Promise((resolve) => setTimeout(resolve, LATENCY_MS));
  assert.equal(answered, '');
  assert.equal(client.destroyed, false);
  assert.equal(echoSockets.size, 0);
});

test('the control takes faults by HTTP and refuses what it does not know', async (t) => {
  const { proxy } = await setup(t);
  const control = createControl(proxy);
  await new Promise((resolve) => control.listen(0, '127.0.0.1', resolve));
  t.after(() => new Promise((resolve) => {
    control.closeAllConnections();
    control.close(resolve);
  }));
  const at = `http://127.0.0.1:${control.address().port}`;
  const call = async (path, method = 'POST') => {
    const response = await fetch(`${at}${path}`, { method });
    return [response.status, await response.json()];
  };
  assert.deepEqual(await call('/latency?ms=5'), [200, { mode: 'open', latencyMs: 5, connections: 0 }]);
  assert.equal((await call('/latency?ms=-1'))[0], 400);
  assert.equal((await call('/latency'))[0], 400);
  assert.equal((await call('/toString'))[0], 400);
  assert.equal((await call('/cut', 'GET'))[0], 405);
  assert.equal((await call('/state', 'GET'))[1].mode, 'open');
});

test('the command line needs a target and refuses unknown options', () => {
  assert.deepEqual(parseArgs(['--to', '127.0.0.1:32768']), { listen: 8022, control: 8478, maxLifeS: 3600, to: { host: '127.0.0.1', port: 32768 } });
  assert.throws(() => parseArgs([]), /--to/);
  assert.throws(() => parseArgs(['--to', 'nowhere']), /host:port/);
  assert.throws(() => parseArgs(['--to', 'a:1', '--listen', 'x']), /whole number/);
  assert.throws(() => parseArgs(['--verbose']), /unknown option/);
});
