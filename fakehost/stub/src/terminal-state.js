'use strict';
// What the terminal of a session keeps between two attaches: the permission mode, the prompts one can rewind to and the
// files the session changed.
const { MODES } = require('./screen');

const RESTORES_CONVERSATION = new Set(['both', 'conversation']);

/** `transcript()` gives the current transcript writer; `io` is the session io of the worker. */
function createTerminalState({ io, transcript }) {
  let mode = MODES[0].mode;
  let prompts = [];
  let changes = [];

  return {
    view: () => ({ mode, prompts: prompts.map((p) => p.text), changes }),
    /** A tool wrote a file; `input` is that of the tool. */
    changed(input) {
      const text = input.new_string ?? input.content ?? '';
      changes = [...changes, { path: String(input.file_path ?? input.notebook_path ?? ''), text: String(text) }];
      io.broadcast({ t: 'changes', changes });
    },
    /** Call it before the turn writes: a rewind goes back to the row that is the last one now. */
    remember(text) {
      prompts.push({ text, before: transcript().tip() });
      io.broadcast({ t: 'prompts', prompts: prompts.map((p) => p.text) });
    },
    setMode(next) {
      if (MODES.some((m) => m.mode === next)) mode = next;
    },
    /** Goes back to before prompt `index`. Code only leaves the conversation alone (the stub changes no files). Not during a turn. */
    rewind({ index, scope }) {
      const target = Number.isInteger(index) ? prompts[index] : undefined;
      if (!target || io.session().state === 'working' || !RESTORES_CONVERSATION.has(scope)) return;
      transcript().rewindTo(target.before);
      prompts = prompts.slice(0, index);
      io.broadcast({ t: 'prompts', prompts: prompts.map((p) => p.text) });
    },
  };
}

module.exports = { createTerminalState };
