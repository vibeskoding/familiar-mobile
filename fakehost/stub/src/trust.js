'use strict';
// Folder trust, as the real CLI asks it before it reads a project's own settings: hooks in `<cwd>/.claude/settings.json` run
// shell commands, so a folder nobody trusted must not get them to run. The stub's trusted folders are the lines of the
// `trusted-folders` file in its state folder, or the one folder a job was started in under a scenario that marks it with
// `"trustsCwd": true` (the grant is recorded in the job and never follows `/cd`). Hooks from the config folder (the user's own
// settings) are not subject to this.
//
// With the trust gate on, as in the real CLI (SPK-12 F10), no session starts in a folder that is not trusted: `--bg` is
// refused, and `claude` without a verb asks first (trust-dialog.js). The gate is off unless a test turns it on, so that
// the scenarios that need no trust stay as they are.
const fs = require('fs');
const path = require('path');
const { appendPrivate } = require('./files');
const { chooseScenarioName, loadScenario } = require('./scenario');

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
    return rel === '' || (rel !== '..' && !rel.startsWith(`..${path.sep}`) && !path.isAbsolute(rel));
  });
}

/**
 * Called once, when a session starts: the real path of `cwd` when the scenario in force marks its folder trusted, else undefined.
 * The caller stores it in the job record, so the trust belongs to that one folder: a job that `/cd` starts in another folder is
 * created without it and is trusted only through the trust file.
 */
function scenarioTrustedCwd(config, cwd) {
  try {
    return loadScenario(chooseScenarioName(config), config.scenarioDir).trustsCwd === true ? real(cwd) : undefined;
  } catch {
    return undefined;
  }
}

/** True when the trust file lists the job's folder (or a parent), or the job was started under a trusting scenario in exactly this folder. */
function isFolderTrusted(config, record) {
  if (isTrustedFolder(config.trustFile, record.cwd)) return true;
  const granted = record.fake && record.fake.trustedCwd;
  return typeof granted === 'string' && granted === real(record.cwd);
}

const isGateOn = (config) => config.trustGate || fs.existsSync(config.trustGateFile);

/** Adds the folder to the trusted ones, as the person's "Yes" in the dialog does. */
function trustFolder(config, folder) {
  const resolved = real(folder);
  // A line break or NUL would name another folder than the one asked about.
  if (resolved && !/[\n\r\0]/.test(resolved)) appendPrivate(config.trustFile, `\n${resolved}\n`);
}

module.exports = { isTrustedFolder, trustedFolders, scenarioTrustedCwd, isFolderTrusted, isGateOn, trustFolder };
