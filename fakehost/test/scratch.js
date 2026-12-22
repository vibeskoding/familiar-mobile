'use strict';
// A scratch folder for a unit test, under <repo>/.cache/ (git-ignored), never in a system temp folder. Folders are left for
// `.cache` housekeeping: they hold a few hundred bytes of text.
const fs = require('fs');
const path = require('path');

const CACHE = path.resolve(__dirname, '..', '..', '.cache', 'stub-unit-tests');

/** A new empty folder named after `name`. */
function scratchDir(name) {
  fs.mkdirSync(CACHE, { recursive: true });
  return fs.mkdtempSync(path.join(CACHE, `${name}-`));
}

module.exports = { scratchDir, CACHE };
