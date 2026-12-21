'use strict';
// The stub's own files are private to its user: the state folder holds prompts (`calls.jsonl` has every argv, `received.txt` and
// `tui-events.jsonl` every submitted text), so on a shared machine no other user may read them. Folders are 0700 and logs 0600.
const fs = require('fs');
const path = require('path');

const DIR_MODE = 0o700;
const FILE_MODE = 0o600;
const SUBFOLDERS = ['sessions', 'run', 'logs'];

/** Creates `dir` (0700) when missing and makes sure it is 0700; the folder is the stub's own, so a looser one is tightened. */
function ensurePrivateDir(dir) {
  fs.mkdirSync(dir, { recursive: true, mode: DIR_MODE });
  fs.chmodSync(dir, DIR_MODE);
}

/** The state folder and its subfolders, all 0700. */
function ensureStateDir(config) {
  ensurePrivateDir(config.stateDir);
  for (const sub of SUBFOLDERS) ensurePrivateDir(path.join(config.stateDir, sub));
}

/** Appends `text` to `file`, creating it 0600. */
const appendPrivate = (file, text) => fs.appendFileSync(file, text, { mode: FILE_MODE });

/** Appends one JSON line to `file`. */
const appendJsonl = (file, record) => appendPrivate(file, `${JSON.stringify(record)}\n`);

module.exports = { ensurePrivateDir, ensureStateDir, appendPrivate, appendJsonl, DIR_MODE, FILE_MODE };
