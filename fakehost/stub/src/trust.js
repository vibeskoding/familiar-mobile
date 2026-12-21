'use strict';
// Folder trust, as the real CLI asks it before it reads a project's own settings: hooks in `<cwd>/.claude/settings.json` run
// shell commands, so a folder nobody trusted must not get them to run. The stub's trusted folders are the lines of the
// `trusted-folders` file in its state folder, or any folder a scenario marks with `"trustsCwd": true`. Hooks from the config
// folder (the user's own settings) are not subject to this.
const fs = require('fs');
const path = require('path');

const MAX_TRUST_FILE_BYTES = 64 * 1024;
const MAX_PATH_CHARS = 4096;

/** The absolute folders listed in `trustFile` (one per line; blank lines, `#` comments and non-absolute lines are ignored). */
function trustedFolders(trustFile) {
  let text;
  try {
    if (fs.statSync(trustFile).size > MAX_TRUST_FILE_BYTES) return [];
    text = fs.readFileSync(trustFile, 'utf8');
  } catch {
    return [];
  }
  return text.split('\n').map((l) => l.trim()).filter((l) => l && !l.startsWith('#') && l.length <= MAX_PATH_CHARS && path.isAbsolute(l) && !l.includes('\0'));
}

const real = (p) => {
  try {
    return fs.realpathSync(p);
  } catch {
    return undefined;
  }
};

/** True when `cwd` is a trusted folder or lies inside one. Symlinks are resolved on both sides. O(entries). */
function isTrustedFolder(trustFile, cwd) {
  const here = real(cwd);
  if (!here) return false;
  return trustedFolders(trustFile).some((folder) => {
    const root = real(folder);
    if (!root) return false;
    const rel = path.relative(root, here);
    return rel === '' || (!rel.startsWith('..') && !path.isAbsolute(rel));
  });
}

module.exports = { isTrustedFolder, trustedFolders };
