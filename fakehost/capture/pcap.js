'use strict';
// Lists every destination of a packet capture (TE-125): the capture the emulator writes with `-tcpdump <file>`, or one
// of `tcpdump -w` on the demo hotspot.
//   node fakehost/capture/pcap.js <file> [--allow host-or-address]... [--dns resolver-address]...
// Prints one line for each destination a connection or a datagram was opened to, and each name asked of DNS. With
// --allow or --dns, exit 1 when a line is not accounted for: a destination that is not allowed, a name that is not, a
// port-53 payload that is no DNS query, or a protocol that is not read. Port 53 is free only towards a resolver named
// with --dns (the emulator's is 10.0.2.3). Reads the file once: O(packets).
const fs = require('fs');

const MAGIC = Object.freeze({ 0xa1b2c3d4: false, 0xd4c3b2a1: true, 0xa1b23c4d: false, 0x4d3cb2a1: true });
const GLOBAL_HEADER_BYTES = 24;
const RECORD_HEADER_BYTES = 16;
const LINK = Object.freeze({ ethernet: 1, raw: 101, linuxCooked: 113 });
const ETHER_TYPE = Object.freeze({ ipv4: 0x0800, ipv6: 0x86dd, vlan: 0x8100 });
const PROTOCOL = Object.freeze({ icmp: 1, igmp: 2, tcp: 6, udp: 17, icmpv6: 58 });
// What keeps the link working and opens no connection.
const LINK_PROTOCOLS = new Set([PROTOCOL.icmp, PROTOCOL.igmp, PROTOCOL.icmpv6]);
// The IPv6 extension headers that are followed to the protocol behind them.
const EXTENSION = Object.freeze({ hopByHop: 0, routing: 43, fragment: 44, authentication: 51, destination: 60 });
const EXTENSIONS = new Set(Object.values(EXTENSION));
const DNS_HEADER_BYTES = 12;
const DNS_POINTER = 0xc0;
const MAX_LABEL_BYTES = 63;
const DNS_PORT = 53;
const SYN = 0x02;
const ACK = 0x10;
const MAX_PACKET_BYTES = 256 * 1024;

/** The IP packet inside a frame of `link` type, or null. */
function ipOf(frame, link) {
  if (link === LINK.raw) return frame;
  if (link === LINK.linuxCooked) return frame.length > 16 ? frame.subarray(16) : null;
  if (link !== LINK.ethernet || frame.length < 14) return null;
  let at = 12;
  while (frame.length >= at + 2 && frame.readUInt16BE(at) === ETHER_TYPE.vlan) at += 4;
  const type = frame.length >= at + 2 ? frame.readUInt16BE(at) : 0;
  return type === ETHER_TYPE.ipv4 || type === ETHER_TYPE.ipv6 ? frame.subarray(at + 2) : null;
}

const ipv4 = (bytes) => [...bytes].join('.');
const ipv6 = (bytes) => bytes.toString('hex').match(/.{4}/g).map((group) => group.replace(/^0+(?=.)/, '')).join(':');

/** The protocol behind the extension headers of an IPv6 packet, or null for a later fragment or a cut header. */
function behindExtensions(ip) {
  let protocol = ip[6];
  let at = 40;
  while (EXTENSIONS.has(protocol)) {
    if (ip.length < at + 8) return null;
    if (protocol === EXTENSION.fragment && (ip.readUInt16BE(at + 2) & 0xfff8) !== 0) return null;
    let length = 8;
    if (protocol === EXTENSION.authentication) length = (ip[at + 1] + 2) * 4;
    else if (protocol !== EXTENSION.fragment) length = (ip[at + 1] + 1) * 8;
    protocol = ip[at];
    at += length;
  }
  return { protocol, payload: ip.subarray(at) };
}

/** `{protocol, from, to, payload}` of an IP packet, or null for one that carries no header of its own. */
function transportOf(ip) {
  const version = ip.length > 0 ? ip[0] >> 4 : 0;
  if (version === 4 && ip.length >= 20) {
    const header = (ip[0] & 0x0f) * 4;
    // A later fragment has no transport header.
    if ((ip.readUInt16BE(6) & 0x1fff) !== 0) return null;
    return { protocol: ip[9], from: ipv4(ip.subarray(12, 16)), to: ipv4(ip.subarray(16, 20)), payload: ip.subarray(header) };
  }
  if (version !== 6 || ip.length < 40) return null;
  const inner = behindExtensions(ip);
  return inner && { ...inner, from: ipv6(ip.subarray(8, 24)), to: ipv6(ip.subarray(24, 40)) };
}

/** The offset after the name at `at`, and its labels; null when it runs out of the message. */
function nameAt(dns, at) {
  const labels = [];
  for (let next = at; next < dns.length; next += dns[next] + 1) {
    if (dns[next] === 0) return { labels, end: next + 1 };
    if (dns[next] >= DNS_POINTER) return { labels, end: next + 2, isPointer: true };
    if (dns[next] > MAX_LABEL_BYTES) return null;
    labels.push(dns.toString('latin1', next + 1, next + 1 + dns[next]));
  }
  return null;
}

/**
 * The name a DNS query asks for, or null when the message is not exactly one query: an answer, more than one question,
 * or bytes beyond the records it declares. What passes can carry data only in its name, which is checked, and in the
 * data of its extension records.
 */
function queryNameOf(dns) {
  if (dns.length < DNS_HEADER_BYTES || (dns[2] & 0x80) !== 0 || dns.readUInt16BE(4) !== 1) return null;
  const question = nameAt(dns, DNS_HEADER_BYTES);
  if (!question || question.isPointer) return null;
  let at = question.end + 4;
  const records = dns.readUInt16BE(6) + dns.readUInt16BE(8) + dns.readUInt16BE(10);
  for (let record = 0; record < records; record += 1) {
    const name = nameAt(dns, at);
    if (!name || name.end + 10 > dns.length) return null;
    at = name.end + 10 + dns.readUInt16BE(name.end + 8);
  }
  return at === dns.length ? question.labels.join('.') : null;
}

/** Notes the name of the query `dns` sent over `protocol` to `to`, or that it cannot be read. */
function noteQuery(found, protocol, to, dns) {
  const name = dns && queryNameOf(dns);
  if (name === null) found.unreadable.add(`${protocol} ${to} ${DNS_PORT}`);
  else found.names.add(name);
}

function noteTcp({ to, payload }, found) {
  if (payload.length < 14) return;
  const port = payload.readUInt16BE(2);
  if ((payload[13] & (SYN | ACK)) === SYN) found.destinations.add(`tcp ${to} ${port}`);
  const data = payload.subarray((payload[12] >> 4) * 4);
  if (port !== DNS_PORT || data.length === 0) return;
  // Over TCP a message stands behind its length.
  const isWhole = data.length >= 2 && data.readUInt16BE(0) === data.length - 2;
  noteQuery(found, 'tcp', to, isWhole ? data.subarray(2) : null);
}

function noteUdp({ from, to, payload }, found, resolvers) {
  if (payload.length < 8) return;
  // An answer of a resolver opens nothing; the same port on any other sender is a datagram like the rest.
  if (payload.readUInt16BE(0) === DNS_PORT && resolvers.has(from)) return;
  const port = payload.readUInt16BE(2);
  found.destinations.add(`udp ${to} ${port}`);
  if (port === DNS_PORT) noteQuery(found, 'udp', to, payload.subarray(8));
}

/** Adds what `packet` opens to `found`: a TCP connection (its first SYN), a datagram, a DNS question, another protocol. */
function note(packet, found, resolvers) {
  if (packet.protocol === PROTOCOL.tcp) noteTcp(packet, found);
  else if (packet.protocol === PROTOCOL.udp) noteUdp(packet, found, resolvers);
  else if (!LINK_PROTOCOLS.has(packet.protocol)) found.destinations.add(`ip ${packet.to} protocol ${packet.protocol}`);
}

/**
 * `{destinations, names, unreadable}` of the bytes of a classic pcap file, each sorted; `resolvers` are the addresses
 * whose answers from port 53 are not listed. Throws for another format.
 */
function destinationsOf(bytes, { resolvers = [] } = {}) {
  const trusted = new Set(resolvers);
  if (bytes.length < GLOBAL_HEADER_BYTES) throw new Error('not a pcap file: too short');
  const magic = bytes.readUInt32BE(0);
  if (!(magic in MAGIC)) throw new Error('not a pcap file (pcapng is not read: capture with tcpdump or the emulator)');
  const little = MAGIC[magic];
  const uint32 = (at) => (little ? bytes.readUInt32LE(at) : bytes.readUInt32BE(at));
  const link = uint32(20);
  if (!Object.values(LINK).includes(link)) throw new Error(`unsupported link type ${link}`);
  const found = { destinations: new Set(), names: new Set(), unreadable: new Set() };
  for (let at = GLOBAL_HEADER_BYTES; at + RECORD_HEADER_BYTES <= bytes.length;) {
    const length = uint32(at + 8);
    if (length > MAX_PACKET_BYTES) throw new Error(`a packet of ${length} bytes: the file is damaged`);
    const ip = ipOf(bytes.subarray(at + RECORD_HEADER_BYTES, at + RECORD_HEADER_BYTES + length), link);
    const packet = ip && transportOf(ip);
    if (packet) note(packet, found, trusted);
    at += RECORD_HEADER_BYTES + length;
  }
  return Object.fromEntries(Object.entries(found).map(([kind, lines]) => [kind, [...lines].sort()]));
}

/** What of `found` is not accounted for: not allowed, or not readable. */
function unexpected({ destinations, names, unreadable }, { allowed = [], resolvers = [] }) {
  const hosts = new Set(allowed);
  const servers = new Set(resolvers);
  return [
    ...destinations.filter((line) => {
      const [protocol, address, port] = line.split(' ');
      const isLookup = protocol !== 'ip' && Number(port) === DNS_PORT && servers.has(address);
      return !isLookup && (protocol === 'ip' || !hosts.has(address));
    }),
    ...names.filter((name) => !hosts.has(name)).map((name) => `dns ${name}`),
    ...unreadable.map((line) => `unreadable ${line}`),
  ];
}

const USAGE = 'usage: pcap.js <file> [--allow host-or-address]... [--dns resolver-address]...';

function parseArgs(argv) {
  const [file, ...rest] = argv;
  const options = { file, allowed: [], resolvers: [] };
  const lists = { '--allow': options.allowed, '--dns': options.resolvers };
  for (let i = 0; i < rest.length; i += 2) {
    if (!Object.hasOwn(lists, rest[i]) || !rest[i + 1]) throw new Error(USAGE);
    lists[rest[i]].push(rest[i + 1]);
  }
  if (!file) throw new Error(USAGE);
  return options;
}

function main(argv, out = process.stdout) {
  const { file, allowed, resolvers } = parseArgs(argv);
  const found = destinationsOf(fs.readFileSync(file), { resolvers });
  [...found.destinations, ...found.names.map((name) => `dns ${name}`), ...found.unreadable.map((line) => `unreadable ${line}`)]
    .forEach((line) => out.write(`${line}\n`));
  if (allowed.length === 0 && resolvers.length === 0) return 0;
  const extra = unexpected(found, { allowed, resolvers });
  extra.forEach((line) => out.write(`NOT ALLOWED ${line}\n`));
  return extra.length === 0 ? 0 : 1;
}

if (require.main === module) {
  try {
    process.exitCode = main(process.argv.slice(2));
  } catch (failed) {
    process.stderr.write(`pcap: ${failed.message}\n`);
    process.exitCode = 2;
  }
}

module.exports = { destinationsOf, unexpected, main };
