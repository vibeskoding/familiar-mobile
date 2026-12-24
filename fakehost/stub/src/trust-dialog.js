'use strict';
// The question the real CLI asks on a terminal before it works in a folder that nobody trusted. The words are those the
// driver of the phone recognises; those of the real CLI are not recorded here. Every input byte is written to the oracle
// (tui-events.jsonl), so a test can prove that the app sends no key to this dialog (TE-39).
const { appendJsonl } = require('./files');

const HOME_AND_CLEAR = '\x1b[H\x1b[2J';
const UP = '\x1b[A';
const DOWN = '\x1b[B';
const ESCAPE = '\x1b';
const INTERRUPT = '\x03';
const OPTIONS = Object.freeze(['Yes, proceed', 'No, exit']);
const YES = 0;
const NO = 1;

function screenOf(folder, selected) {
  const options = OPTIONS.map((label, i) => ` ${i === selected ? '❯' : ' '} ${i + 1}. ${label}`);
  return ['Do you trust the files in this folder?', folder, '', ...options, '', ' Enter to confirm · Esc to cancel'].join('\r\n');
}

/** What `keys` do with `selected` in front: the new selection, and the answer once one is given. */
function press(keys, selected) {
  if (keys === UP) return { selected: YES };
  if (keys === DOWN) return { selected: NO };
  if (keys === '1') return { selected: YES, answer: true };
  if (keys === '2' || keys === ESCAPE || keys === INTERRUPT) return { selected: NO, answer: false };
  if (keys === '\r') return { selected, answer: selected === YES };
  return { selected };
}

/**
 * Draws the dialog on the terminal `io` (cli.js) until the person answers. Resolves true for "Yes"; false for "No", for
 * Escape and when the terminal ends.
 */
function askTrust(config, folder, io) {
  const emit = (event) => appendJsonl(config.keystrokeLog, { at: new Date().toISOString(), pid: process.pid, ...event });
  return new Promise((resolve) => {
    let selected = YES;
    let isDone = false;
    const finish = (answer) => {
      if (isDone) return;
      isDone = true;
      emit({ k: 'trust-answer', folder, trusted: answer });
      io.detach();
      resolve(answer);
    };
    const draw = () => io.stdout.write(HOME_AND_CLEAR + screenOf(folder, selected));
    io.onData((bytes) => {
      if (isDone) return;
      emit({ k: 'trust-input', hex: bytes.toString('hex') });
      const did = press(bytes.toString('utf8'), selected);
      selected = did.selected;
      if (did.answer === undefined) draw();
      else finish(did.answer);
    });
    io.onEnd(() => finish(false));
    io.onSignal(() => finish(false));
    emit({ k: 'trust-asked', folder });
    draw();
  });
}

module.exports = { askTrust, screenOf };
