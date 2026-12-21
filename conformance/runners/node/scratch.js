'use strict';
// Scratch folders of the tests live under <repo>/.cache/ (git-ignored), never in a system temp folder.
const fs = require('fs');
const path = require('path');

const CACHE = path.resolve(__dirname, '..', '..', '..', '.cache', 'conformance-tests');
const created = [];

/** A new empty folder below the cache; removed by `cleanup`. */
function scratchDir() {
  fs.mkdirSync(CACHE, { recursive: true });
  const dir = fs.mkdtempSync(path.join(CACHE, 'run-'));
  created.push(dir);
  return dir;
}

/** Writes `files` ({relative path: text}) below `dir`, creating folders. */
function writeTree(dir, files) {
  for (const [rel, text] of Object.entries(files)) {
    fs.mkdirSync(path.dirname(path.join(dir, rel)), { recursive: true });
    fs.writeFileSync(path.join(dir, rel), text);
  }
  return dir;
}

/** Removes the folders this process created (and nothing else). */
function cleanup() {
  for (const dir of created.splice(0)) {
    if (path.dirname(dir) === CACHE) fs.rmSync(dir, { recursive: true, force: true });
  }
}

module.exports = { scratchDir, writeTree, cleanup };
