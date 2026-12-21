'use strict';
// Files and addresses of one job inside the stub state folder.
const crypto = require('crypto');
const path = require('path');

const ABSTRACT_PREFIX = '\0';
const STATE_HASH_CHARS = 12;

/**
 * Where the job's worker listens. On Linux an abstract Unix socket (no file, no cleanup, and no 107-byte path limit, which a deep
 * working tree exceeds); elsewhere a socket file in the state folder. Distinct state folders never share an address.
 */
function socketAddressOf(config, id) {
  if (process.platform !== 'linux') return path.join(config.runDir, `${id}.sock`);
  const scope = crypto.createHash('sha1').update(config.stateDir).digest('hex').slice(0, STATE_HASH_CHARS);
  return `${ABSTRACT_PREFIX}fam-fakeclaude-${scope}-${id}`;
}

const isAbstract = (address) => address.startsWith(ABSTRACT_PREFIX);

/** The raw terminal output of the job (`claude logs`). */
const logPathOf = (config, id) => path.join(config.stateDir, 'logs', `${id}.ansi`);

module.exports = { socketAddressOf, isAbstract, logPathOf };
