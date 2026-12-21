'use strict';
// Newline-delimited JSON over a Unix socket: how `claude attach` (the fake TUI) and `claude --resume` talk to the session
// worker. A line over MAX_LINE_BYTES, or one that is not a JSON object with a string `t`, closes the connection.
//
// Who may connect: the socket is a file in a private directory under the stub state folder. The directory must be a real
// directory (not a symlink), owned by this user, with no group or other permission bits, and that is checked every time the
// directory is opened, also when it already exists; the socket file itself is mode 0600. Any other local user is stopped by
// the directory before it ever reaches the socket.
//
// Path length and races: a socket path is limited to about 107 bytes, which a deep working tree exceeds, and checking a directory
// and then binding by path leaves a gap in which the directory could be replaced. The directory is therefore opened first (that
// open is the ownership check) and the socket is addressed through /proc/self/fd/<fd>/<name>: short, and bound to the checked
// directory. This needs Linux; the stub refuses to run on another system rather than bind by path.
const fs = require('fs');
const net = require('net');
const path = require('path');

const MAX_LINE_BYTES = 1024 * 1024;
const CONNECT_TIMEOUT_MS = 2000;
const CLOSE_TIMEOUT_MS = 2000;
const DIR_MODE = 0o700;
const SOCKET_MODE = 0o600;
const GROUP_AND_OTHER_BITS = 0o077;
const OPEN_DIRECTORY = fs.constants.O_RDONLY | fs.constants.O_DIRECTORY | fs.constants.O_NOFOLLOW;

class UnsafeSocketDir extends Error {}
class UnsupportedPlatform extends Error {}

/**
 * Creates `dir` (0700) when missing, opens it without following a symlink and verifies it. Returns `{fd, address(name)}`; the
 * caller closes `fd` once the socket call is done. Throws UnsafeSocketDir when the directory is not private to `uid`, and
 * UnsupportedPlatform when `platform` is not Linux.
 */
function openPrivateDir(dir, uid = process.getuid(), platform = process.platform) {
  if (platform !== 'linux') throw new UnsupportedPlatform(`the fake claude needs Linux (it binds sockets through /proc/self/fd), not ${platform}`);
  fs.mkdirSync(dir, { recursive: true, mode: DIR_MODE });
  let fd;
  try {
    fd = fs.openSync(dir, OPEN_DIRECTORY);
  } catch (err) {
    throw new UnsafeSocketDir(`${dir} is not a plain directory (${err.code})`);
  }
  const stat = fs.fstatSync(fd);
  if (stat.uid !== uid) {
    fs.closeSync(fd);
    throw new UnsafeSocketDir(`${dir} is owned by uid ${stat.uid}, not ${uid}`);
  }
  if (stat.mode & GROUP_AND_OTHER_BITS) {
    fs.closeSync(fd);
    throw new UnsafeSocketDir(`${dir} has mode ${(stat.mode & 0o777).toString(8)}; it must allow no group or other access`);
  }
  const address = (name) => `/proc/self/fd/${fd}/${name}`;
  return { fd, address };
}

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
 * Ends our side and resolves when the connection is closed (the peer reads everything we wrote, sees the end and closes), or after
 * CLOSE_TIMEOUT_MS. A client that exits right after writing must wait for this: a peer that answers a message while the client is
 * already gone gets a write error, destroys the socket and never reads the messages still queued behind the first one.
 */
function closeGracefully(socket) {
  return new Promise((resolve) => {
    if (socket.destroyed) return resolve();
    const timer = setTimeout(() => {
      socket.destroy();
      resolve();
    }, CLOSE_TIMEOUT_MS);
    socket.once('close', () => {
      clearTimeout(timer);
      resolve();
    });
    socket.end();
    return undefined;
  });
}

/** The `{send, close, destroy, onMessage, onClose}` face of a connected socket; `close()` resolves when the connection is closed, `destroy()` drops it at once. */
function wrap(socket, handlers) {
  return {
    send: (m) => send(socket, m),
    close: () => closeGracefully(socket),
    destroy: () => socket.destroy(),
    onMessage: (h) => handlers.message.push(h),
    onClose: (h) => handlers.close.push(h),
  };
}

/**
 * Listens on the socket `endpoint = {dir, name}`. `onConnection(connection)` gets `{send(msg), close(), onMessage(fn), onClose(fn)}` per client.
 * Resolves `{close()}`; `close` ends every client and removes the socket file. Rejects with UnsafeSocketDir when `dir` is not
 * private to this user.
 */
function listen({ dir, name }, onConnection, uid) {
  const { fd, address } = openPrivateDir(dir, uid);
  const sockets = new Set();
  const server = net.createServer((socket) => {
    sockets.add(socket);
    const handlers = { message: [], close: [] };
    socket.on('data', createReader((m) => handlers.message.forEach((h) => h(m)), () => socket.destroy()));
    socket.on('error', () => socket.destroy());
    socket.on('close', () => {
      sockets.delete(socket);
      handlers.close.forEach((h) => h());
    });
    onConnection(wrap(socket, handlers));
  });
  return new Promise((resolve, reject) => {
    const done = (err) => {
      fs.closeSync(fd);
      if (err) reject(err);
    };
    try {
      fs.rmSync(address(name), { force: true });
    } catch (err) {
      return done(err);
    }
    server.once('error', done);
    server.listen(address(name), () => {
      server.removeListener('error', done);
      fs.chmodSync(address(name), SOCKET_MODE);
      fs.closeSync(fd);
      resolve({
        close: () => new Promise((closed) => {
          for (const s of sockets) s.destroy();
          server.close(() => {
            fs.rmSync(path.join(dir, name), { force: true });
            closed();
          });
        }),
      });
    });
    return undefined;
  });
}

/** Connects to the worker at `endpoint = {dir, name}`; rejects after CONNECT_TIMEOUT_MS, or at once when `dir` is not private to this user. */
function connect({ dir, name }, uid) {
  return new Promise((resolve, reject) => {
    let opened;
    try {
      opened = openPrivateDir(dir, uid);
    } catch (err) {
      return reject(err);
    }
    const socket = net.connect(opened.address(name));
    const handlers = { message: [], close: [] };
    let released = false;
    const release = () => {
      if (released) return; // a socket error after `connect` must not close a descriptor number that has been reused since
      released = true;
      clearTimeout(timer);
      fs.closeSync(opened.fd);
    };
    const timer = setTimeout(() => {
      socket.destroy();
      release();
      reject(new Error('no worker answered'));
    }, CONNECT_TIMEOUT_MS);
    socket.on('error', (err) => {
      release();
      reject(err);
    });
    socket.on('data', createReader((m) => handlers.message.forEach((h) => h(m)), () => socket.destroy()));
    socket.on('close', () => handlers.close.forEach((h) => h()));
    socket.once('connect', () => {
      release();
      resolve(wrap(socket, handlers));
    });
    return undefined;
  });
}

module.exports = { listen, connect, createReader, openPrivateDir, UnsafeSocketDir, UnsupportedPlatform, MAX_LINE_BYTES };
