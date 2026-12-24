'use strict';
// A TCP proxy that breaks the network on command (TE-09), put between the phone (or a test) and a fake host:
//   node fakehost/net/faultproxy.js --to 127.0.0.1:32768 [--listen 8022] [--control 8478] [--max-life-s 3600]
// Then `curl -X POST http://127.0.0.1:8478/<fault>` with
//   latency?ms=300   every byte, both ways, arrives that much later, in order
//   cut              every connection is reset and new ones are refused, until `restore`
//   half-open        the computer's side is closed while the phone's side stays open and silent; new connections are
//                    accepted and never answered: what a phone sees after it moved to a network that drops packets
//   restore          no latency, and new connections work again (cut and half-open connections stay broken)
// `GET /state` shows the fault in force and the connections. It listens on 127.0.0.1 only and ends by itself after its
// longest life, so a forgotten proxy does not stay.
const http = require('http');
const net = require('net');

const LOOPBACK = '127.0.0.1';
const DEFAULTS = Object.freeze({ listen: 8022, control: 8478, maxLifeS: 3600 });
const MAX_LATENCY_MS = 60000;
const MS_PER_S = 1000;
const HIGH_WATER_BYTES = 4 * 1024 * 1024;
const FAULTS = Object.freeze(['latency', 'cut', 'half-open', 'restore']);

/**
 * Sends what `from` reads to `to`, each chunk `latency()` milliseconds after it came and never before the one ahead of
 * it. Reading pauses while more than HIGH_WATER_BYTES wait, so memory stays bounded. One timer at a time.
 */
function delayedPipe(from, to, latency) {
  const waiting = [];
  let bytes = 0;
  let timer = null;
  let ended = false;

  function release() {
    timer = null;
    while (waiting.length > 0 && waiting[0].at <= Date.now()) {
      const { chunk } = waiting.shift();
      bytes -= chunk.length;
      to.write(chunk);
    }
    if (bytes < HIGH_WATER_BYTES) from.resume();
    if (waiting.length > 0) timer = setTimeout(release, waiting[0].at - Date.now());
    else if (ended) to.end();
  }

  from.on('data', (chunk) => {
    const at = Math.max(waiting.length > 0 ? waiting[waiting.length - 1].at : 0, Date.now() + latency());
    waiting.push({ at, chunk });
    bytes += chunk.length;
    if (bytes >= HIGH_WATER_BYTES) from.pause();
    if (!timer) release();
  });
  from.on('end', () => {
    ended = true;
    if (waiting.length === 0) to.end();
  });
  return () => {
    clearTimeout(timer);
    waiting.length = 0;
    from.removeAllListeners('data');
    from.removeAllListeners('end');
  };
}

/** `{listen(port), fault(name, params), state(), close()}` for connections to `to = {host, port}`. */
function createFaultProxy({ to }) {
  let latencyMs = 0;
  let mode = 'open';
  const connections = new Set();
  const latency = () => latencyMs;

  function accept(phone) {
    if (mode === 'cut') return phone.resetAndDestroy();
    const connection = { phone, computer: null, stops: [] };
    connections.add(connection);
    phone.on('error', () => {});
    phone.on('close', () => drop(connection));
    if (mode === 'half-open') return phone.resume();
    const computer = net.connect(to.port, to.host);
    connection.computer = computer;
    computer.on('error', () => phone.destroy());
    computer.on('close', () => {
      if (connection.computer === computer) phone.end();
    });
    connection.stops = [delayedPipe(phone, computer, latency), delayedPipe(computer, phone, latency)];
    return undefined;
  }

  function drop(connection) {
    connections.delete(connection);
    connection.stops.forEach((stop) => stop());
    connection.computer?.destroy();
    connection.computer = null;
  }

  /** Leaves the phone's side open while nothing answers and nothing it sends arrives anywhere. */
  function halfOpen(connection) {
    connection.stops.forEach((stop) => stop());
    connection.stops = [];
    const computer = connection.computer;
    connection.computer = null;
    computer?.destroy();
    connection.phone.resume();
  }

  const server = net.createServer({ allowHalfOpen: true }, accept);
  const faults = {
    latency: ({ ms }) => {
      const value = Number(ms);
      if (ms === undefined || !Number.isInteger(value) || value < 0 || value > MAX_LATENCY_MS) throw new Error(`ms must be 0 to ${MAX_LATENCY_MS}`);
      latencyMs = value;
    },
    cut: () => {
      mode = 'cut';
      [...connections].forEach((connection) => {
        connection.phone.resetAndDestroy();
        drop(connection);
      });
    },
    'half-open': () => {
      mode = 'half-open';
      connections.forEach(halfOpen);
    },
    restore: () => {
      mode = 'open';
      latencyMs = 0;
    },
  };

  return {
    listen: (port) => new Promise((resolve, reject) => {
      server.once('error', reject);
      server.listen(port, LOOPBACK, () => resolve(server.address().port));
    }),
    fault(name, params = {}) {
      if (!FAULTS.includes(name)) throw new Error(`unknown fault: ${name}`);
      faults[name](params);
    },
    state: () => ({ mode, latencyMs, connections: connections.size }),
    close: () => new Promise((resolve) => {
      connections.forEach((connection) => {
        connection.phone.destroy();
        drop(connection);
      });
      server.close(() => resolve());
    }),
  };
}

/** The HTTP control of `proxy`: `GET /state` and `POST /<fault>`. */
function createControl(proxy) {
  return http.createServer((request, response) => {
    const url = new URL(request.url, `http://${LOOPBACK}`);
    const answer = (status, body) => response.writeHead(status, { 'content-type': 'application/json' }).end(`${JSON.stringify(body)}\n`);
    if (request.method === 'GET' && url.pathname === '/state') return answer(200, proxy.state());
    if (request.method !== 'POST') return answer(405, { error: 'use POST /<fault> or GET /state' });
    try {
      proxy.fault(url.pathname.slice(1), Object.fromEntries(url.searchParams));
    } catch (refused) {
      return answer(400, { error: refused.message });
    }
    return answer(200, proxy.state());
  });
}

/** The options of the command line, or an error that names the wrong one. */
function parseArgs(argv) {
  const options = { ...DEFAULTS, to: null };
  const number = (flag, value) => {
    const parsed = Number(value);
    if (!Number.isInteger(parsed) || parsed < 0) throw new Error(`${flag} needs a whole number`);
    return parsed;
  };
  for (let i = 0; i < argv.length; i += 2) {
    const [flag, value] = [argv[i], argv[i + 1]];
    if (flag === '--to') {
      const found = /^([^:]+):(\d+)$/.exec(value ?? '');
      if (!found) throw new Error('--to needs host:port');
      options.to = { host: found[1], port: Number(found[2]) };
    } else if (flag === '--listen') options.listen = number(flag, value);
    else if (flag === '--control') options.control = number(flag, value);
    else if (flag === '--max-life-s') options.maxLifeS = number(flag, value);
    else throw new Error(`unknown option: ${flag}`);
  }
  if (!options.to) throw new Error('--to host:port is required');
  return options;
}

async function main(argv) {
  const options = parseArgs(argv);
  const proxy = createFaultProxy({ to: options.to });
  const control = createControl(proxy);
  const port = await proxy.listen(options.listen);
  await new Promise((resolve, reject) => {
    control.once('error', reject);
    control.listen(options.control, LOOPBACK, resolve);
  });
  const life = setTimeout(stop, options.maxLifeS * MS_PER_S);
  function stop() {
    clearTimeout(life);
    control.closeAllConnections();
    control.close();
    proxy.close();
  }
  process.on('SIGINT', stop);
  process.on('SIGTERM', stop);
  process.stdout.write(`proxy ${LOOPBACK}:${port} -> ${options.to.host}:${options.to.port}, control http://${LOOPBACK}:${control.address().port}\n`);
}

if (require.main === module) {
  main(process.argv.slice(2)).catch((failed) => {
    process.stderr.write(`faultproxy: ${failed.message}\n`);
    process.exit(1);
  });
}

module.exports = { createFaultProxy, createControl, parseArgs, delayedPipe };
