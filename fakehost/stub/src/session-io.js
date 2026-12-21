'use strict';
// What a job shows and records about itself: its record (state), the lines for `claude logs` and attached terminals, the
// prompts it received. One place, so the worker, the local commands and the engine share the same view.
const { appendPrivate } = require('./files');
const { logPathOf } = require('./paths');

const MAX_LOG_BYTES = 256 * 1024;
const RECENT_LINES = 200;
const ANSI_LINE_START = '\x1b[1G\x1b[2K';

/** `{session(), setRecord, setState, emit, receive, addClient, recent}` for job `id`, starting from `record`. */
function createSessionIo({ config, id, store, record }) {
  let session = record;
  let logBytes = 0;
  const clients = new Set();
  const recent = [];

  const broadcast = (message) => clients.forEach((c) => c.send(message));

  function setRecord(change) {
    session = store.update(id, (r) => ({ ...r, ...change(r) }));
    return session;
  }

  function setState(state, waitingFor) {
    setRecord(() => ({ state, waitingFor }));
    broadcast({ t: 'state', state, waitingFor: waitingFor || null });
  }

  /** A line for attached terminals and `claude logs` (capped at MAX_LOG_BYTES; the screen keeps the last RECENT_LINES). */
  function emit(text) {
    recent.push(text);
    if (recent.length > RECENT_LINES) recent.shift();
    const line = `${ANSI_LINE_START}${text.replaceAll('\n', '\r\n')}\r\n`;
    if (logBytes + line.length <= MAX_LOG_BYTES) {
      appendPrivate(logPathOf(config, id), line);
      logBytes += line.length;
    }
    broadcast({ t: 'output', text });
  }

  return {
    session: () => session,
    setRecord,
    setState,
    emit,
    broadcast,
    recent,
    /** One input of the phone, verbatim, one `\n` after it. */
    receive: (text) => appendPrivate(config.receivedFile, `${text}\n`),
    addClient(connection) {
      clients.add(connection);
      connection.onClose(() => clients.delete(connection));
    },
  };
}

module.exports = { createSessionIo };
