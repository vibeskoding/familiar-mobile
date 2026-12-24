'use strict';
// Records what the phone or the computer asks the network for (TE-125): a canary that nothing should ever call, and a
// forward proxy that notes every destination it passes on.
//   node fakehost/capture/canary.js [--canary 8477] [--proxy 8476] [--log <file>] [--max-life-s 3600]
// The hostile pages of the corpus and demo-files/page.html point at the canary (the emulator reaches it at 10.0.2.2), so
// one line there is a failed test. Start the emulator with `-http-proxy http://127.0.0.1:8476` to route its HTTP
// through the proxy. Both listen on 127.0.0.1 only and end by themselves after their longest life. One JSON object for
// each request goes to stdout and, with --log, to the file. Neither records headers, bodies or query strings.
const fs = require('fs');
const http = require('http');
const net = require('net');

const LOOPBACK = '127.0.0.1';
const DEFAULTS = Object.freeze({ canary: 8477, proxy: 8476, maxLifeS: 3600 });
const MS_PER_S = 1000;
const BAD_GATEWAY = 502;
const BAD_REQUEST = 400;
const DEFAULT_PORTS = Object.freeze({ http: 80, https: 443 });

const listen = (server, port) => new Promise((resolve, reject) => {
  server.once('error', reject);
  server.listen(port, LOOPBACK, () => resolve(server.address().port));
});

/** A server that answers every request with an empty page and reports it to `record`. */
function createCanary(record) {
  return http.createServer((request, response) => {
    record({ kind: 'canary', method: request.method, path: request.url.split('?')[0], host: request.headers.host ?? '' });
    response.writeHead(204).end();
  });
}

/** An HTTP forward proxy, plain requests and CONNECT tunnels, that reports each destination to `record`. */
function createLoggingProxy(record) {
  const tunnels = new Set();

  const server = http.createServer((request, response) => {
    let target;
    try {
      target = new URL(request.url);
    } catch {
      return response.writeHead(BAD_REQUEST).end();
    }
    record({ kind: 'proxy', method: request.method, host: target.hostname, port: Number(target.port) || DEFAULT_PORTS.http, path: target.pathname });
    const forwarded = http.request(target, { method: request.method, headers: request.headers }, (answer) => {
      response.writeHead(answer.statusCode, answer.headers);
      answer.pipe(response);
    });
    forwarded.on('error', () => response.writeHead(BAD_GATEWAY).end());
    return request.pipe(forwarded);
  });

  server.on('connect', (request, client, head) => {
    const found = /^\[?([^\]]+?)\]?:(\d+)$/.exec(request.url);
    client.on('error', () => {});
    if (!found) return client.end('HTTP/1.1 400 Bad Request\r\n\r\n');
    const [, host, port] = found;
    record({ kind: 'proxy', method: 'CONNECT', host, port: Number(port) });
    const upstream = net.connect(Number(port), host, () => {
      client.write('HTTP/1.1 200 Connection Established\r\n\r\n');
      upstream.write(head);
      upstream.pipe(client);
      client.pipe(upstream);
    });
    tunnels.add(upstream).add(client);
    upstream.on('error', () => client.destroy());
    upstream.on('close', () => tunnels.delete(upstream));
    client.on('close', () => {
      tunnels.delete(client);
      upstream.destroy();
    });
    return undefined;
  });

  /** Ends the server and every tunnel through it. */
  server.stop = () => new Promise((resolve) => {
    tunnels.forEach((socket) => socket.destroy());
    server.closeAllConnections();
    server.close(() => resolve());
  });
  return server;
}

function parseArgs(argv) {
  const options = { ...DEFAULTS, log: null };
  for (let i = 0; i < argv.length; i += 2) {
    const [flag, value] = [argv[i], argv[i + 1]];
    if (flag === '--log' && value) options.log = value;
    else if (['--canary', '--proxy', '--max-life-s'].includes(flag) && /^\d+$/.test(value ?? '')) {
      options[flag === '--max-life-s' ? 'maxLifeS' : flag.slice(2)] = Number(value);
    } else throw new Error(`unknown option or missing value: ${flag}`);
  }
  return options;
}

async function main(argv) {
  const options = parseArgs(argv);
  const record = (event) => {
    const line = `${JSON.stringify({ at: new Date().toISOString(), ...event })}\n`;
    process.stdout.write(line);
    if (options.log) fs.appendFileSync(options.log, line);
  };
  const canary = createCanary(record);
  const proxy = createLoggingProxy(record);
  await listen(canary, options.canary);
  await listen(proxy, options.proxy);
  const life = setTimeout(stop, options.maxLifeS * MS_PER_S);
  function stop() {
    clearTimeout(life);
    canary.closeAllConnections();
    canary.close();
    proxy.stop();
  }
  process.on('SIGINT', stop);
  process.on('SIGTERM', stop);
}

if (require.main === module) {
  main(process.argv.slice(2)).catch((failed) => {
    process.stderr.write(`canary: ${failed.message}\n`);
    process.exit(1);
  });
}

module.exports = { createCanary, createLoggingProxy, listen, parseArgs };
