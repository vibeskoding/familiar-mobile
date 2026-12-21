'use strict';
// Newline-delimited JSON over a Unix socket: how `claude attach` (the fake TUI) and `claude --resume` talk to the session
// worker. A line over MAX_LINE_BYTES, or one that is not a JSON object with a string `t`, closes the connection.
const fs = require('fs');
const net = require('net');
const path = require('path');
const { isAbstract } = require('./paths');

const MAX_LINE_BYTES = 1024 * 1024;
const DIR_MODE = 0o700;
const CONNECT_TIMEOUT_MS = 2000;

/** Splits a byte stream into JSON messages; calls `onMessage(obj)` or `onError(err)` (then stops). O(bytes). */
function createReader(onMessage, onError) {
  let buffered = '';
  let failed = false;
  return (chunk) => {
    if (failed) return;
    buffered += chunk.toString('utf8');
    let at = buffered.indexOf('\n');
    while (at >= 0 && !failed) {
      const line = buffered.slice(0, at);
      buffered = buffered.slice(at + 1);
      try {
        const message = JSON.parse(line);
        if (!message || typeof message !== 'object' || typeof message.t !== 'string') throw new Error('message without a type');
        onMessage(message);
      } catch (err) {
        failed = true;
        onError(err);
      }
      at = buffered.indexOf('\n');
    }
    if (!failed && buffered.length > MAX_LINE_BYTES) {
      failed = true;
      onError(new Error('message line too long'));
    }
  };
}

const send = (socket, message) => {
  if (!socket.destroyed) socket.write(`${JSON.stringify(message)}\n`);
};

/**
 * Listens on `socketPath` (a file path, or an abstract address that starts with NUL). `onConnection(connection)` gets `{send(msg), close(), onMessage(fn), onClose(fn)}` per client.
 * Resolves `{close()}`; `close` ends every client and removes the socket file.
 */
function listen(socketPath, onConnection) {
  if (!isAbstract(socketPath)) {
    fs.mkdirSync(path.dirname(socketPath), { recursive: true, mode: DIR_MODE });
    fs.rmSync(socketPath, { force: true });
  }
  const sockets = new Set();
  const server = net.createServer((socket) => {
    sockets.add(socket);
    const handlers = { message: [], close: [] };
    const read = createReader((m) => handlers.message.forEach((h) => h(m)), () => socket.destroy());
    socket.on('data', read);
    socket.on('error', () => socket.destroy());
    socket.on('close', () => {
      sockets.delete(socket);
      handlers.close.forEach((h) => h());
    });
    onConnection({
      send: (m) => send(socket, m),
      close: () => socket.end(),
      onMessage: (h) => handlers.message.push(h),
      onClose: (h) => handlers.close.push(h),
    });
  });
  return new Promise((resolve, reject) => {
    server.once('error', reject);
    server.listen(socketPath, () => resolve({
      close: () => new Promise((done) => {
        for (const s of sockets) s.destroy();
        server.close(() => {
          if (!isAbstract(socketPath)) fs.rmSync(socketPath, { force: true });
          done();
        });
      }),
    }));
  });
}

/** Connects to a worker; rejects after CONNECT_TIMEOUT_MS. Resolves a connection like the one `listen` hands out. */
function connect(socketPath) {
  return new Promise((resolve, reject) => {
    const socket = net.connect(socketPath);
    const timer = setTimeout(() => {
      socket.destroy();
      reject(new Error(`no worker answered`));
    }, CONNECT_TIMEOUT_MS);
    const handlers = { message: [], close: [] };
    socket.on('error', (err) => {
      clearTimeout(timer);
      reject(err);
    });
    socket.on('data', createReader((m) => handlers.message.forEach((h) => h(m)), () => socket.destroy()));
    socket.on('close', () => handlers.close.forEach((h) => h()));
    socket.once('connect', () => {
      clearTimeout(timer);
      resolve({
        send: (m) => send(socket, m),
        close: () => socket.end(),
        onMessage: (h) => handlers.message.push(h),
        onClose: (h) => handlers.close.push(h),
      });
    });
  });
}

module.exports = { listen, connect, createReader, MAX_LINE_BYTES };
