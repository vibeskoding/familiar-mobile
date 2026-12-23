'use strict';
// Adapter `vsc`: the real functions of familiar-vscode, to prove the corpus describes what that extension does.
// FAMILIAR_VSC_MODEL is the path of familiar-vscode's src/core/model.js (a checkout of that repository).
const path = require('path');

const modelPath = process.env.FAMILIAR_VSC_MODEL;
if (!modelPath) throw new Error('FAMILIAR_VSC_MODEL is not set: point it at familiar-vscode/src/core/model.js');

// familiar-vscode has no cache clock in model.js yet: FAMILIAR_VSC_CACHE_CLOCK optionally points at the module that exports
// `cacheClock(records, now, context)`; without it the cacheClock suite fails with "adapter vsc lacks cacheClock".
const adapter = { ...require(path.resolve(modelPath)) };
// The same module may also export `workingClock(records, now, context)`: the clock while a turn works (context.working);
// FAMILIAR_VSC_WORKING_CLOCK points at a module that exports it when it is a different file. The sibling's code is on its own
// branch (fix/cache-clock, 9ccb871 passes every case) and is not in this repository, so until a module is given the area is pending.
if (process.env.FAMILIAR_VSC_CACHE_CLOCK) {
  const clock = require(path.resolve(process.env.FAMILIAR_VSC_CACHE_CLOCK));
  Object.assign(adapter, { cacheClock: clock.cacheClock });
  if (clock.workingClock) Object.assign(adapter, { workingClock: clock.workingClock });
}
if (process.env.FAMILIAR_VSC_WORKING_CLOCK) Object.assign(adapter, { workingClock: require(path.resolve(process.env.FAMILIAR_VSC_WORKING_CLOCK)).workingClock });

// familiar-vscode does not map the CLI shell records (`shellRecord`) yet: FAMILIAR_VSC_SHELL_RECORD optionally points at the module
// that exports `shellRecord(content)`. Until one of them provides it, that area is marked pending (skipped with the reason),
// not failed; once the function exists the suite runs and must pass.
if (process.env.FAMILIAR_VSC_SHELL_RECORD) Object.assign(adapter, { shellRecord: require(path.resolve(process.env.FAMILIAR_VSC_SHELL_RECORD)).shellRecord });

// familiar-vscode has not mapped the decision digest to the three corpus functions yet (its validateBlock, parseMessage and
// DigestIndex differ in shape and, for duplicate member names, in behaviour): FAMILIAR_VSC_DIGEST optionally points at a module
// that exports `digestParse(text)`, `digestBlock(text)` and `digestRows(events)`. Until it does, the area is pending.
if (process.env.FAMILIAR_VSC_DIGEST) {
  const digest = require(path.resolve(process.env.FAMILIAR_VSC_DIGEST));
  Object.assign(adapter, { digestParse: digest.digestParse, digestBlock: digest.digestBlock, digestRows: digest.digestRows });
}
// familiar-vscode has not mapped renderer detection to the corpus yet: FAMILIAR_VSC_RENDER_DETECT optionally points at a module that
// exports its `detect(input)`, which returns `{ kind, confidence }` (src/webview/renderers/detect.js); the corpus pins the kind.
if (process.env.FAMILIAR_VSC_RENDER_DETECT) {
  const { detect } = require(path.resolve(process.env.FAMILIAR_VSC_RENDER_DETECT));
  adapter.renderDetect = (input) => detect(input).kind;
}
// The transcript view has no single function in familiar-vscode (an index and an item builder over a file):
// FAMILIAR_VSC_TRANSCRIPT_VIEW optionally points at a module that exports a synchronous `transcriptView(records)`.
if (process.env.FAMILIAR_VSC_TRANSCRIPT_VIEW) adapter.transcriptView = require(path.resolve(process.env.FAMILIAR_VSC_TRANSCRIPT_VIEW)).transcriptView;

const DIGEST_PENDING = 'familiar-vscode has not mapped the decision digest yet (set FAMILIAR_VSC_DIGEST to a module exporting digestParse, digestBlock and digestRows)';
adapter.pending = {
  workingClock: 'pending until the sibling\'s module is available (set FAMILIAR_VSC_WORKING_CLOCK, or FAMILIAR_VSC_CACHE_CLOCK, to a module exporting workingClock(records, now, context) that reads context.working)',
  shellRecord: 'familiar-vscode has not mapped the shell-mode records yet (set FAMILIAR_VSC_SHELL_RECORD to a module exporting shellRecord)',
  digestParse: DIGEST_PENDING,
  digestBlock: DIGEST_PENDING,
  digestRows: DIGEST_PENDING,
  renderDetect: 'familiar-vscode has not mapped renderer detection yet (set FAMILIAR_VSC_RENDER_DETECT to its src/webview/renderers/detect.js)',
  transcriptView: 'familiar-vscode has not mapped the transcript view yet (set FAMILIAR_VSC_TRANSCRIPT_VIEW to a module exporting transcriptView)',
};

module.exports = adapter;
