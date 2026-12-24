'use strict';
// `claude attach <id>`: the fake terminal UI of a running job. On a terminal it draws whole screens (screen.js); into a pipe it
// writes the job's output line by line. It enables bracketed paste, feeds every
// input byte to the state machine in tui.js, forwards submitted prompts and dialog answers to the worker, and appends the
// oracle events (paste-begin, paste-end, submit, dialog-input, paste-incomplete, eof, ...) to tui-events.jsonl.
const { MS_PER_S } = require('../../lib/wait');
const { appendJsonl } = require('./files');
const { createScreen } = require('./screen');
const { createInput } = require('./tui');
const ipc = require('./ipc');
const { socketEndpointOf } = require('./paths');
const { createStore, isWorkerAlive } = require('./store');

const ESC_TIMEOUT_MS = 50;
const BRACKETED_PASTE_ON = '\x1b[?2004h';
const BRACKETED_PASTE_OFF = '\x1b[?2004l';
const CRLF = '\r\n';
const HOME_AND_CLEAR = '\x1b[H\x1b[2J';
const DEFAULT_COLUMNS = 80;
const DEFAULT_ROWS = 24;
const EMPTY_UI = Object.freeze({ mode: 'default', prompts: [] });

class AttachError extends Error {}

/** The drawn terminal of one attach: keeps what the screen shows and draws it again after every change. */
function createDrawing({ stdout, connection }) {
  const shown = { conversation: [], dialog: null, isWorking: false };
  let screen = createScreen({ ui: EMPTY_UI });
  return {
    isOpen: () => screen.isOpen(),
    key(bytes, draft) {
      const did = screen.key(bytes, { draft, isWorking: shown.isWorking });
      if (did?.mode) connection.send({ t: 'mode', mode: did.mode });
      if (did?.rewind) connection.send({ t: 'rewind', ...did.rewind });
      return did;
    },
    update(message, dialog) {
      if (message.t === 'screen') {
        screen = createScreen({ ui: message.ui });
        shown.conversation = [...message.recent];
      }
      if (message.t === 'output') shown.conversation.push(message.text);
      if (message.t === 'prompts') screen.setPrompts(message.prompts);
      if (message.t === 'changes') screen.setChanges(message.changes);
      if (message.state) shown.isWorking = message.state === 'working';
      shown.dialog = dialog;
    },
    draw(draft) {
      const size = { columns: stdout.columns || DEFAULT_COLUMNS, rows: stdout.rows || DEFAULT_ROWS };
      stdout.write(HOME_AND_CLEAR + screen.render({ ...shown, ...size, draft }).join(CRLF));
    },
  };
}

/** The text of a dialog as a terminal would show it. */
function describeDialog(dialog) {
  if (dialog.kind === 'question') {
    const [first] = dialog.input.questions;
    return [first.question, ...first.options.map((o, i) => `  ${i + 1}) ${o.label}`)].join(CRLF);
  }
  if (dialog.kind === 'plan') return `Ready to code?${CRLF}${dialog.input.plan}${CRLF}  1) Yes, proceed${CRLF}  2) No, keep planning`;
  return `Allow ${dialog.tool}? ${JSON.stringify(dialog.input)}${CRLF}  1) Yes${CRLF}  2) No (Esc)`;
}

/**
 * Attaches `io.stdin` and `io.stdout` to job `key`. Resolves when the input ends (after the worker has drawn the screen), the
 * worker goes away, or a signal arrives (at once, at any moment). If the worker shows no screen within
 * `config.attachTimeoutMs` (a frozen worker accepts the connection and never answers) it rejects with AttachError. Never leaves
 * a listener, timer or socket behind.
 */
/** With `owns`, the session ends with this terminal: the worker stops when this connection closes, however that happens. */
async function attach(config, key, io, { owns = false } = {}) {
  const record = createStore(config.sessionsDir).get(key);
  if (!record) throw new AttachError(`no such session: ${key}`);
  if (!isWorkerAlive(record)) throw new AttachError(`session ${record.id} is not running; run: claude respawn ${record.id}`);
  const connection = await ipc.connect(socketEndpointOf(config, record.id));
  if (owns) connection.send({ t: 'own' });
  let dialog = null;
  let finished = false;
  let escTimer = null;

  const oracle = (event) => appendJsonl(config.keystrokeLog, { at: new Date().toISOString(), job: record.id, ...event });
  const drawing = io.stdout.isTTY ? createDrawing({ stdout: io.stdout, connection }) : null;
  const input = createInput({
    screen: drawing,
    getDialog: () => dialog,
    emit: oracle,
    submit: (text) => connection.send({ t: 'submit', text }),
    answer: (d, reply) => connection.send({ t: 'answer', dialogId: d.id, behavior: reply.behavior, answers: reply.answers }),
  });

  return new Promise((resolve, reject) => {
    let ready = false; // input is held back until the worker has shown the screen, as a real terminal shows it before you type
    let inputEnded = false;
    const held = [];
    const feed = (chunk) => {
      input.write(chunk);
      clearTimeout(escTimer);
      escTimer = setTimeout(() => {
        input.flush();
        drawing?.draw(input.draft());
      }, ESC_TIMEOUT_MS);
      drawing?.draw(input.draft());
    };
    let screenTimer = null;
    /** Ends the attach. `graceful`: the worker must read every prompt we sent first. Otherwise (signal, no answer) the socket is dropped at once. */
    const finish = async ({ graceful = true, error } = {}) => {
      if (finished) return;
      finished = true;
      clearTimeout(escTimer);
      clearTimeout(screenTimer);
      input.end();
      io.stdout.write((drawing ? CRLF : '') + BRACKETED_PASTE_OFF);
      io.detach();
      if (graceful) await connection.close();
      else connection.destroy();
      if (error) reject(error);
      else resolve();
    };
    const show = (text) => {
      if (!drawing) io.stdout.write(`${text}${CRLF}`);
    };
    connection.onMessage((m) => {
      if (m.t === 'screen') {
        m.recent.forEach(show);
        dialog = m.dialog;
        drawing?.update(m, dialog);
        ready = true;
        clearTimeout(screenTimer);
        held.splice(0).forEach(feed);
        if (inputEnded) return void finish();
      } else if (m.t === 'output') show(m.text);
      else if (m.t === 'dialog') dialog = m.dialog;
      if (dialog && (m.t === 'dialog' || m.t === 'screen')) show(describeDialog(dialog));
      if (m.t !== 'screen') drawing?.update(m, dialog);
      drawing?.draw(input.draft());
      return undefined;
    });
    connection.onClose(() => void finish());
    io.stdout.write(`${BRACKETED_PASTE_ON}claude ${record.id}${record.name ? ` ${record.name}` : ''}${CRLF}`);
    screenTimer = setTimeout(() => void finish({ graceful: false, error: new AttachError(`session ${record.id} did not answer within ${config.attachTimeoutMs / MS_PER_S} s`) }), config.attachTimeoutMs);
    io.onData((chunk) => (ready ? feed(chunk) : held.push(chunk)));
    io.onEnd(() => {
      inputEnded = true;
      if (ready) void finish();
    });
    io.onSignal(() => void finish({ graceful: false }));
  });
}

module.exports = { attach, describeDialog, AttachError };
