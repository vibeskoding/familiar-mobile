'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { createInbox, Stopped } = require('../src/inbox');

test('prompts come out in order, whether they were queued before or after the consumer waited', async () => {
  const inbox = createInbox();
  inbox.push('a');
  inbox.push('b');
  assert.equal(await inbox.next(), 'a');
  assert.equal(await inbox.next(), 'b');
  const waiting = inbox.next();
  inbox.push('c');
  assert.equal(await waiting, 'c');
});

test('close rejects the waiting consumer and every later next with Stopped; a push after close is dropped', async () => {
  const inbox = createInbox();
  const waiting = inbox.next();
  inbox.close();
  await assert.rejects(waiting, Stopped);
  await assert.rejects(inbox.next(), Stopped);
  inbox.push('late');
  await assert.rejects(inbox.next(), Stopped);
});

test('prompts queued before close are still delivered, then Stopped', async () => {
  const inbox = createInbox();
  inbox.push('kept');
  inbox.close();
  assert.equal(await inbox.next(), 'kept');
  await assert.rejects(inbox.next(), Stopped);
});
