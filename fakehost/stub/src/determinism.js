'use strict';
// Ids and timestamps of the transcript and the hook payloads. With a seed they repeat exactly from run to run; without one
// they are random ids and the wall clock.
const crypto = require('crypto');

const SEEDED_START_MS = Date.UTC(2026, 0, 1, 0, 0, 0);
const SEEDED_STEP_MS = 1000;
const UUID_BYTES = 16;
const TOKEN_BYTES = 12;

/** A UUID-shaped string (version 4, variant 8-b) from 16 bytes. */
function uuidFrom(bytes) {
  const b = Buffer.from(bytes);
  b[6] = (b[6] & 0x0f) | 0x40;
  b[8] = (b[8] & 0x3f) | 0x80;
  const h = b.toString('hex');
  return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20, 32)}`;
}

/** `{ uuid(), token(prefix), now() }`: seeded and repeatable when `seed` is a string, random and real otherwise. */
function createSource(seed) {
  if (seed === undefined) {
    return {
      uuid: () => crypto.randomUUID(),
      token: (prefix) => `${prefix}${crypto.randomBytes(TOKEN_BYTES).toString('base64url')}`,
      now: () => Date.now(),
    };
  }
  let counter = 0;
  const next = () => crypto.createHash('sha256').update(`${seed}:${counter++}`).digest();
  let tick = 0;
  return {
    uuid: () => uuidFrom(next().subarray(0, UUID_BYTES)),
    token: (prefix) => `${prefix}${next().subarray(0, TOKEN_BYTES).toString('base64url')}`,
    now: () => SEEDED_START_MS + SEEDED_STEP_MS * tick++,
  };
}

module.exports = { createSource, uuidFrom };
