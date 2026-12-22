'use strict';
// The prompts waiting for a job, and the error that ends it.
class Stopped extends Error {}

/** A queue of prompts with one waiting consumer; `close()` rejects the waiting and every later `next()` with Stopped. */
function createInbox() {
  const queue = [];
  let waiting = null;
  let closed = false;
  return {
    push(text) {
      if (closed) return;
      if (waiting) {
        const { resolve } = waiting;
        waiting = null;
        resolve(text);
      } else queue.push(text);
    },
    next() {
      if (queue.length) return Promise.resolve(queue.shift());
      if (closed) return Promise.reject(new Stopped('stopped'));
      return new Promise((resolve, reject) => {
        waiting = { resolve, reject };
      });
    },
    close() {
      closed = true;
      if (waiting) waiting.reject(new Stopped('stopped'));
      waiting = null;
    },
  };
}

module.exports = { createInbox, Stopped };
