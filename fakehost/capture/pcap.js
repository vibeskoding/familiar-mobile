'use strict';
// Lists every destination of a packet capture (TE-125): the capture the emulator writes with `-tcpdump <file>`, or one
// of `tcpdump -w` on the demo hotspot.
//   node fakehost/capture/pcap.js <file> [--allow host-or-address]...
// Prints one line for each destination a connection or a datagram was opened to, and each name asked of DNS. With
// --allow, exit 1 when a destination is neither allowed nor a DNS server. Reads the file once: O(packets).
const fs = require('fs');

const MAGIC = Object.freeze({ 0xa1b2c3d4: false, 0xd4c3b2a1: true, 0xa1b23c4d: false, 0x4d3cb2a1: true });
const GLOBAL_HEADER_BYTES = 24;
const RECORD_HEADER_BYTES = 16;
const LINK = Object.freeze({ ethernet: 1, raw: 101, linuxCooked: 113 });
const ETHER_TYPE = Object.freeze({ ipv4: 0x0800, ipv6: 0x86dd, vlan: 0x8100 });
const PROTOCOL = Object.freeze({ tcp: 6, udp: 17 });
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

/** `{protocol, to, payload}` of an IP packet, or null. IPv6 extension headers are not followed. */
function transportOf(ip) {
  const version = ip.length > 0 ? ip[0] >> 4 : 0;
  if (version === 4 && ip.length >= 20) {
    const header = (ip[0] & 0x0f) * 4;
    // A later fragment has no transport header.
    if ((ip.readUInt16BE(6) & 0x1fff) !== 0) return null;
    return { protocol: ip[9], to: ipv4(ip.subarray(16, 20)), payload: ip.subarray(header) };
  }
  if (version === 6 && ip.length >= 40) return { protocol: ip[6], to: ipv6(ip.subarray(24, 40)), payload: ip.subarray(40) };
  return null;
}

/** The name of the first question of a DNS query, or null. */
function questionOf(dns) {
  if (dns.length < 13 || (dns[2] & 0x80) !== 0 || dns.readUInt16BE(4) === 0) return null;
  const labels = [];
  for (let at = 12; at < dns.length; at += dns[at] + 1) {
    if (dns[at] === 0) return labels.join('.');
    if (dns[at] > 63 || at + 1 + dns[at] > dns.length) return null;
    labels.push(dns.toString('latin1', at + 1, at + 1 + dns[at]));
  }
  return null;
}

/** Adds what `packet` opens to `found`: a TCP connection (its first SYN), a datagram, a DNS question. */
function note(packet, found) {
  const { protocol, to, payload } = packet;
  if (protocol === PROTOCOL.tcp && payload.length >= 14) {
    if ((payload[13] & (SYN | ACK)) === SYN) found.destinations.add(`tcp ${to} ${payload.readUInt16BE(2)}`);
  } else if (protocol === PROTOCOL.udp && payload.length >= 8) {
    const port = payload.readUInt16BE(2);
    const from = payload.readUInt16BE(0);
    // An answer of a DNS server comes from port 53 and opens nothing.
    if (from === DNS_PORT) return;
    found.destinations.add(`udp ${to} ${port}`);
    const name = port === DNS_PORT ? questionOf(payload.subarray(8)) : null;
    if (name) found.names.add(name);
  }
}

/** `{destinations, names}` of the bytes of a classic pcap file, each sorted. Throws for another format. */
function destinationsOf(bytes) {
  if (bytes.length < GLOBAL_HEADER_BYTES) throw new Error('not a pcap file: too short');
  const magic = bytes.readUInt32BE(0);
  if (!(magic in MAGIC)) throw new Error('not a pcap file (pcapng is not read: capture with tcpdump or the emulator)');
  const little = MAGIC[magic];
  const uint32 = (at) => (little ? bytes.readUInt32LE(at) : bytes.readUInt32BE(at));
  const link = uint32(20);
  if (!Object.values(LINK).includes(link)) throw new Error(`unsupported link type ${link}`);
  const found = { destinations: new Set(), names: new Set() };
  for (let at = GLOBAL_HEADER_BYTES; at + RECORD_HEADER_BYTES <= bytes.length;) {
    const length = uint32(at + 8);
    if (length > MAX_PACKET_BYTES) throw new Error(`a packet of ${length} bytes: the file is damaged`);
    const ip = ipOf(bytes.subarray(at + RECORD_HEADER_BYTES, at + RECORD_HEADER_BYTES + length), link);
    const packet = ip && transportOf(ip);
    if (packet) note(packet, found);
    at += RECORD_HEADER_BYTES + length;
  }
  return { destinations: [...found.destinations].sort(), names: [...found.names].sort() };
}

/** What of `found` is not in `allowed` (addresses or DNS names); DNS servers are always allowed. */
function unexpected({ destinations, names }, allowed) {
  const set = new Set(allowed);
  return [
    ...destinations.filter((line) => {
      const [protocol, address, port] = line.split(' ');
      return !(protocol === 'udp' && Number(port) === DNS_PORT) && !set.has(address);
    }),
    ...names.filter((name) => !set.has(name)).map((name) => `dns ${name}`),
  ];
}

function main(argv, out = process.stdout) {
  const [file, ...rest] = argv;
  const allowed = [];
  for (let i = 0; i < rest.length; i += 2) {
    if (rest[i] !== '--allow' || !rest[i + 1]) throw new Error('usage: pcap.js <file> [--allow host-or-address]...');
    allowed.push(rest[i + 1]);
  }
  if (!file) throw new Error('usage: pcap.js <file> [--allow host-or-address]...');
  const found = destinationsOf(fs.readFileSync(file));
  [...found.destinations, ...found.names.map((name) => `dns ${name}`)].forEach((line) => out.write(`${line}\n`));
  if (allowed.length === 0) return 0;
  const extra = unexpected(found, allowed);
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
