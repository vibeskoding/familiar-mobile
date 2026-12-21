'use strict';
// `claude attach <id>`: the fake terminal UI of a running job. It draws the job's output, enables bracketed paste, feeds every
// input byte to the state machine in tui.js, forwards submitted prompts and dialog answers to the worker, and appends the
// oracle events (paste-begin, paste-end, submit, dialog-input, paste-incomplete, eof, ...) to tui-events.jsonl.
const { appendJsonl } = require('./files');
const { createInput } = require('./tui');
const ipc = require('./ipc');
const { socketEndpointOf } = require('./paths');
const { createStore, isWorkerAlive } = require('./store');

const ESC_TIMEOUT_MS = 50;
const BRACKETED_PASTE_ON = '\x1b[?2004h';
const BRACKETED_PASTE_OFF = '\x1b[?2004l';
const CRLF = '\r\n';

class AttachError extends Error {}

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
 * Attaches `io.stdin` and `io.stdout` to job `key`. Resolves when the input ends, the worker goes away, or `io.onSignal`
 * delivers a hang-up. Never leaves a listener, timer or socket behind.
 */
async function attach(config, key, io) {
  const record = createStore(config.sessionsDir).get(key);
  if (!record) throw new AttachError(`no such session: ${key}`);
  if (!isWorkerAlive(record)) throw new AttachError(`session ${record.id} is not running; run: claude respawn ${record.id}`);
  const connection = await ipc.connect(socketEndpointOf(config, record.id));
  let dialog = null;
  let finished = false;
  let escTimer = null;

  const oracle = (event) => appendJsonl(config.keystrokeLog, { at: new Date().toISOString(), job: record.id, ...event });
  const input = createInput({
    getDialog: () => dialog,
    emit: oracle,
    submit: (text) => connection.send({ t: 'submit', text }),
    answer: (d, reply) => connection.send({ t: 'answer', dialogId: d.id, behavior: reply.behavior, answers: reply.answers }),
  });

  return new Promise((resolve) => {
    let ready = false; // input is held back until the worker has shown the screen, as a real terminal shows it before you type
    let inputEnded = false;
    const held = [];
    const feed = (chunk) => {
      input.write(chunk);
      clearTimeout(escTimer);
      escTimer = setTimeout(input.flush, ESC_TIMEOUT_MS);
    };
    const finish = async () => {
      if (finished) return;
      finished = true;
      clearTimeout(escTimer);
      input.end();
      io.stdout.write(BRACKETED_PASTE_OFF);
      io.detach();
      await connection.close(); // the worker must read every prompt we sent before we exit
      resolve();
    };
    const show = (text) => io.stdout.write(`${text}${CRLF}`);
    connection.onMessage((m) => {
      if (m.t === 'screen') {
        m.recent.forEach(show);
        dialog = m.dialog;
        ready = true;
        held.splice(0).forEach(feed);
        if (inputEnded) return void finish();
      } else if (m.t === 'output') show(m.text);
      else if (m.t === 'dialog') dialog = m.dialog;
      if (dialog && (m.t === 'dialog' || m.t === 'screen')) show(describeDialog(dialog));
      return undefined;
    });
    connection.onClose(() => void finish());
    io.stdout.write(`${BRACKETED_PASTE_ON}claude ${record.id}${record.name ? ` ${record.name}` : ''}${CRLF}`);
    io.onData((chunk) => (ready ? feed(chunk) : held.push(chunk)));
    io.onEnd(() => {
      inputEnded = true;
      if (ready) void finish();
    });
  });
}

module.exports = { attach, describeDialog, AttachError };
