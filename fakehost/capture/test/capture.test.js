'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('http');
const net = require('net');
const { once } = require('events');
const { createCanary, createLoggingProxy, listen, parseArgs } = require('../canary');
const { destinationsOf, unexpected } = require('../pcap');

const closing = (server) => new Promise((resolve) => {
  server.closeAllConnections();
  server.close(() => resolve());
});

/** A canary and a proxy whose records collect in one list. */
async function setup(t) {
  const records = [];
  const record = (event) => records.push(event);
  const canary = createCanary(record);
  const proxy = createLoggingProxy(record);
  const canaryPort = await listen(canary, 0);
  const proxyPort = await listen(proxy, 0);
  t.after(() => Promise.all([closing(canary), proxy.stop()]));
  return { records, canaryPort, proxyPort };
}

const status = (options) => new Promise((resolve, reject) => {
  http.request(options, (response) => {
    response.resume();
    response.on('end', () => resolve(response.statusCode));
  }).on('error', reject).end();
});

test('the canary records a request without its query, also one that came through the proxy', async (t) => {
  const { records, canaryPort, proxyPort } = await setup(t);
  assert.equal(await status({ port: canaryPort, path: '/image?secret=1' }), 204);
  assert.equal(await status({ port: proxyPort, path: `http://127.0.0.1:${canaryPort}/script?x=2` }), 204);
  assert.deepEqual(records.map((r) => [r.kind, r.path]), [['canary', '/image'], ['proxy', '/script'], ['canary', '/script']]);
  assert.doesNotMatch(JSON.stringify(records), /secret/);
});

test('a CONNECT tunnel is recorded and carries the bytes', async (t) => {
  const { records, canaryPort, proxyPort } = await setup(t);
  const socket = net.connect(proxyPort, '127.0.0.1');
  t.after(() => socket.destroy());
  socket.write(`CONNECT 127.0.0.1:${canaryPort} HTTP/1.1\r\n\r\n`);
  const [opened] = await once(socket, 'data');
  assert.match(String(opened), /200 Connection Established/);
  socket.write('GET /tunnelled HTTP/1.1\r\nHost: x\r\nConnection: close\r\n\r\n');
  const [answer] = await once(socket, 'data');
  assert.match(String(answer), /204/);
  assert.deepEqual(records.map((r) => r.method), ['CONNECT', 'GET']);
  assert.equal(await status({ port: proxyPort, path: '/not-absolute' }), 400);
});

test('the command line refuses what it does not know', () => {
  assert.equal(parseArgs(['--canary', '9', '--max-life-s', '5']).maxLifeS, 5);
  assert.throws(() => parseArgs(['--canary']), /missing value/);
  assert.throws(() => parseArgs(['--port', '1']), /unknown option/);
});

/** A little-endian pcap of raw Ethernet frames. */
function pcapOf(frames) {
  const header = Buffer.alloc(24);
  header.writeUInt32LE(0xa1b2c3d4, 0);
  header.writeUInt32LE(1, 20);
  const records = frames.map((frame) => {
    const record = Buffer.alloc(16);
    record.writeUInt32LE(frame.length, 8);
    record.writeUInt32LE(frame.length, 12);
    return Buffer.concat([record, frame]);
  });
  return Buffer.concat([header, ...records]);
}

function frame(protocol, to, transport) {
  const ethernet = Buffer.alloc(14);
  ethernet.writeUInt16BE(0x0800, 12);
  const ip = Buffer.alloc(20);
  ip[0] = 0x45;
  ip[9] = protocol;
  Buffer.from(to.split('.').map(Number)).copy(ip, 16);
  return Buffer.concat([ethernet, ip, transport]);
}

const tcp = (port, flags) => {
  const segment = Buffer.alloc(20);
  segment.writeUInt16BE(40000, 0);
  segment.writeUInt16BE(port, 2);
  segment[13] = flags;
  return segment;
};

const udp = (from, to, payload = Buffer.alloc(0)) => {
  const header = Buffer.alloc(8);
  header.writeUInt16BE(from, 0);
  header.writeUInt16BE(to, 2);
  return Buffer.concat([header, payload]);
};

const query = (name) => Buffer.concat([
  Buffer.from([0, 1, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0]),
  ...name.split('.').map((label) => Buffer.concat([Buffer.from([label.length]), Buffer.from(label)])),
  Buffer.from([0, 0, 1, 0, 1]),
]);

test('a capture lists each opened destination and each asked name, and no answers', () => {
  const found = destinationsOf(pcapOf([
    frame(6, '10.0.2.2', tcp(8022, 0x02)),
    frame(6, '10.0.2.2', tcp(8022, 0x10)),
    frame(6, '10.0.2.15', tcp(40000, 0x12)),
    frame(17, '10.0.2.3', udp(40001, 53, query('canary.example'))),
    frame(17, '10.0.2.15', udp(53, 40001, Buffer.alloc(20))),
    frame(17, '192.0.2.7', udp(40002, 443)),
    Buffer.alloc(5),
  ]));
  assert.deepEqual(found, { destinations: ['tcp 10.0.2.2 8022', 'udp 10.0.2.3 53', 'udp 192.0.2.7 443'], names: ['canary.example'] });
  assert.deepEqual(unexpected(found, ['10.0.2.2']), ['udp 192.0.2.7 443', 'dns canary.example']);
  assert.deepEqual(unexpected(found, ['10.0.2.2', '192.0.2.7', 'canary.example']), []);
});

test('another format and a damaged file are refused', () => {
  assert.throws(() => destinationsOf(Buffer.alloc(3)), /too short/);
  assert.throws(() => destinationsOf(Buffer.alloc(24, 0x0a)), /not a pcap/);
  const damaged = pcapOf([Buffer.alloc(4)]);
  damaged.writeUInt32LE(10 * 1024 * 1024, 32);
  assert.throws(() => destinationsOf(damaged), /damaged/);
});
