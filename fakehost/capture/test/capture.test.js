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

const PHONE = '10.0.2.15';
const RESOLVER = '10.0.2.3';

function frame(protocol, to, transport, from = PHONE) {
  const ethernet = Buffer.alloc(14);
  ethernet.writeUInt16BE(0x0800, 12);
  const ip = Buffer.alloc(20);
  ip[0] = 0x45;
  ip[9] = protocol;
  Buffer.from(from.split('.').map(Number)).copy(ip, 12);
  Buffer.from(to.split('.').map(Number)).copy(ip, 16);
  return Buffer.concat([ethernet, ip, transport]);
}

/** An IPv6 frame to 2001:db8::1 whose header names `next` and carries `rest`. */
function frame6(next, rest) {
  const ethernet = Buffer.alloc(14);
  ethernet.writeUInt16BE(0x86dd, 12);
  const ip = Buffer.alloc(40);
  ip[0] = 0x60;
  ip[6] = next;
  Buffer.from('20010db8000000000000000000000001', 'hex').copy(ip, 24);
  return Buffer.concat([ethernet, ip, rest]);
}

const tcp = (port, flags) => {
  const segment = Buffer.alloc(20);
  segment.writeUInt16BE(40000, 0);
  segment.writeUInt16BE(port, 2);
  segment[12] = 0x50;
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

const found = (frames, resolvers = [RESOLVER]) => destinationsOf(pcapOf(frames), { resolvers });
const refused = (frames, allowed = [], resolvers = [RESOLVER]) => unexpected(found(frames, resolvers), { allowed, resolvers });

test('a capture lists each opened destination and each asked name, and no answers of a named resolver', () => {
  const capture = found([
    frame(6, '10.0.2.2', tcp(8022, 0x02)),
    frame(6, '10.0.2.2', tcp(8022, 0x10)),
    frame(6, PHONE, tcp(40000, 0x12), '10.0.2.2'),
    frame(17, RESOLVER, udp(40001, 53, query('canary.example'))),
    frame(17, PHONE, udp(53, 40001, Buffer.alloc(20)), RESOLVER),
    frame(17, '192.0.2.7', udp(40002, 443)),
    Buffer.alloc(5),
  ]);
  assert.deepEqual(capture, { destinations: ['tcp 10.0.2.2 8022', 'udp 10.0.2.3 53', 'udp 192.0.2.7 443'], names: ['canary.example'], unreadable: [] });
  assert.deepEqual(unexpected(capture, { allowed: ['10.0.2.2'], resolvers: [RESOLVER] }), ['udp 192.0.2.7 443', 'dns canary.example']);
  assert.deepEqual(unexpected(capture, { allowed: ['10.0.2.2', '192.0.2.7', 'canary.example'], resolvers: [RESOLVER] }), []);
});

test('port 53 is free only towards a resolver that was named', () => {
  const elsewhere = [frame(17, '192.0.2.53', udp(40001, 53, query('ok.example'))), frame(6, '192.0.2.53', tcp(53, 0x02))];
  assert.deepEqual(refused(elsewhere, ['ok.example']), ['tcp 192.0.2.53 53', 'udp 192.0.2.53 53']);
  const resolver = [frame(17, RESOLVER, udp(40001, 53, query('ok.example'))), frame(6, RESOLVER, tcp(53, 0x02))];
  assert.deepEqual(refused(resolver, ['ok.example']), []);
  assert.deepEqual(refused(resolver, ['ok.example'], []), ['tcp 10.0.2.3 53', 'udp 10.0.2.3 53']);
});

test('a datagram from port 53 is an answer only when a named resolver sent it', () => {
  const posing = frame(17, '192.0.2.9', udp(53, 4444, Buffer.from('secret')));
  assert.deepEqual(refused([posing]), ['udp 192.0.2.9 4444']);
  assert.deepEqual(refused([frame(17, PHONE, udp(53, 40001), RESOLVER)]), []);
});

test('a port-53 payload that is no DNS query is refused, also towards a resolver', () => {
  const short = Buffer.from('data to carry away');
  const answer = query('a.example');
  answer[2] |= 0x80;
  const trailing = Buffer.concat([query('a.example'), Buffer.from('hidden')]);
  for (const payload of [short, answer, trailing, Buffer.alloc(0)]) {
    assert.deepEqual(refused([frame(17, RESOLVER, udp(40001, 53, payload))], ['a.example']), ['unreadable udp 10.0.2.3 53'], payload.toString('hex'));
  }
  const framed = Buffer.concat([Buffer.from([0, short.length]), short]);
  assert.deepEqual(refused([frame(6, RESOLVER, Buffer.concat([tcp(53, 0x18), framed]))]), ['unreadable tcp 10.0.2.3 53']);
});

test('a query with its extension record and one over TCP are read', () => {
  const extended = Buffer.concat([query('ok.example'), Buffer.from([0, 0, 41, 16, 0, 0, 0, 0, 0, 0, 0])]);
  extended.writeUInt16BE(1, 10);
  const overTcp = query('tcp.example');
  const length = Buffer.from([0, overTcp.length]);
  const capture = found([
    frame(17, RESOLVER, udp(40001, 53, extended)),
    frame(6, RESOLVER, Buffer.concat([tcp(53, 0x18), length, overTcp])),
  ]);
  assert.deepEqual([capture.names, capture.unreadable], [['ok.example', 'tcp.example'], []]);
});

test('a next header that is not known is reported, and the known extension headers are followed', () => {
  const hop = (next) => Buffer.from([next, 0, 0, 0, 0, 0, 0, 0]);
  assert.deepEqual(refused([frame6(132, Buffer.alloc(8))]), ['ip 2001:db8:0:0:0:0:0:1 protocol 132']);
  assert.deepEqual(refused([frame6(0, Buffer.concat([hop(253), Buffer.alloc(8)]))]), ['ip 2001:db8:0:0:0:0:0:1 protocol 253']);
  assert.deepEqual(refused([frame6(0, Buffer.concat([hop(6), tcp(8022, 0x02)]))]), ['tcp 2001:db8:0:0:0:0:0:1 8022']);
  assert.deepEqual(refused([frame6(0, Buffer.concat([hop(58), Buffer.alloc(8)])), frame6(58, Buffer.alloc(8))]), []);
  assert.deepEqual(refused([frame(47, '192.0.2.1', Buffer.alloc(8))]), ['ip 192.0.2.1 protocol 47']);
});

test('another format and a damaged file are refused', () => {
  assert.throws(() => destinationsOf(Buffer.alloc(3)), /too short/);
  assert.throws(() => destinationsOf(Buffer.alloc(24, 0x0a)), /not a pcap/);
  const damaged = pcapOf([Buffer.alloc(4)]);
  damaged.writeUInt32LE(10 * 1024 * 1024, 32);
  assert.throws(() => destinationsOf(damaged), /damaged/);
});
