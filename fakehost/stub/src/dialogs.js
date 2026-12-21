'use strict';
// The one dialog a session can show at a time (a permission prompt, a question or a plan review), answered by the fake attach
// TUI or, if nobody answers within `timeoutMs`, denied. Every timer is cleared when the dialog resolves.

/**
 * `onChange(dialog|null)` is called when a dialog opens or closes.
 * `open({kind, tool, input})` resolves `{behavior, source, answers?}`; `answer(id, reply)` resolves it from the terminal.
 */
function createDialogs({ timeoutMs, onChange, newId }) {
  let current = null;

  function settle(result) {
    if (!current) return false;
    clearTimeout(current.timer);
    const { resolve } = current;
    current = null;
    onChange(null);
    resolve(result);
    return true;
  }

  return {
    pending: () => (current ? current.dialog : null),
    open(spec) {
      if (current) throw new Error('a dialog is already open');
      const dialog = { id: newId(), ...spec };
      return new Promise((resolve) => {
        current = { dialog, resolve, timer: setTimeout(() => settle({ behavior: 'deny', source: 'timeout' }), timeoutMs) };
        onChange(dialog);
      });
    },
    /** True when `id` is the open dialog and the reply was accepted. */
    answer(id, reply) {
      if (!current || current.dialog.id !== id) return false;
      if (!['allow', 'deny'].includes(reply.behavior)) return false;
      return settle({ ...reply, source: 'terminal' });
    },
    /** Ends the open dialog without an answer (the session is stopping). */
    cancel: () => settle({ behavior: 'deny', source: 'cancelled' }),
  };
}

module.exports = { createDialogs };
