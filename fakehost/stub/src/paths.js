'use strict';
// Files and addresses of one job inside the stub state folder.
const path = require('path');

/** Where the job's worker listens: a socket file in the private run directory (see ipc.js). */
const socketEndpointOf = (config, id) => ({ dir: config.runDir, name: `${id}.sock` });

/** The raw terminal output of the job (`claude logs`). */
const logPathOf = (config, id) => path.join(config.stateDir, 'logs', `${id}.ansi`);

module.exports = { socketEndpointOf, logPathOf };
