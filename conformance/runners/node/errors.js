'use strict';
// Maps the message of an error thrown by an implementation to the language-neutral error code of the corpus.
const CODES = [
  [/did not return valid JSON/, 'invalid-json'],
  [/did not return an array/, 'not-array'],
  [/Not a valid session id/, 'invalid-session-id'],
  [/session name cannot be empty/, 'empty-name'],
];

/** The corpus error code for `err`, or undefined when the error is not one the corpus knows. */
function errorCode(err) {
  const message = err instanceof Error ? err.message : String(err);
  const hit = CODES.find(([pattern]) => pattern.test(message));
  return hit ? hit[1] : undefined;
}

module.exports = { errorCode };
