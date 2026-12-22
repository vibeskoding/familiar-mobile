'use strict';
// `/rename`, `/cd` and `/compact`: commands the job handles itself, never a model.
const crypto = require('crypto');
const fs = require('fs');
const { cleanName } = require('../../../conformance/reference/model');
const { isWorkerAlive, isWorkerOf, alive, shortIdOf } = require('./store');
const { spawnWorker } = require('./spawn');
const { createDetachedTranscript, transcriptPath } = require('./transcript');

const MAX_PATH_CHARS = 4096;
const COMPACT_PRE_TOKENS = 120_000;
const COMPACT_POST_TOKENS = 8_000;
const COMPACT_DURATION_MS = 1000;
const ID_CHARS = 8;

/**
 * `{run(text)}` over the job's `io` (session-io.js). `transcript` is `{get(), set(t)}`: the job's current transcript writer.
 * `env` is the environment a successor worker is started with.
 */
function createLocalCommands({ config, env, store, source, io, transcript }) {
  /** folder -> {id, pid} of the successor this job started there. Its worker records its pid only once it listens, so until then the record alone cannot show that it runs. */
  const started = new Map();
  const startedAndRunning = (folder) => {
    const job = started.get(folder);
    return job && alive(job.pid) && isWorkerOf(job.pid, job.id) ? job : undefined;
  };

  /** True for an absolute, existing directory of a sane length. */
  const isFolder = (folder) => folder.startsWith('/') && folder.length <= MAX_PATH_CHARS && !folder.includes('\0') && fs.existsSync(folder) && fs.statSync(folder).isDirectory();

  /** A job id for a new job in `folder`: stable for (session, folder), or a fresh one when that id is already taken. */
  function newJobId(sessionId, folder) {
    let id = crypto.createHash('sha1').update(`${sessionId}:${folder}`).digest('hex').slice(0, shortIdOf(sessionId).length);
    while (store.get(id)) id = source.uuid().replaceAll('-', '').slice(0, ID_CHARS);
    return id;
  }

  /**
   * `/cd <folder>`: the session's transcript moves to the folder's project storage and a NEW job of the session starts there; this
   * job stays listed but no longer owns the transcript, so it writes nothing to it (see createDetachedTranscript). A live job of
   * the session already in that folder is reused, never started twice.
   */
  function changeFolder(folder) {
    const { sessionId, name } = io.session();
    if (!isFolder(folder)) return io.emit(`Cannot change to ${folder}`);
    const open = store.list().find((r) => r.sessionId === sessionId && r.cwd === folder && isWorkerAlive(r)) || startedAndRunning(folder);
    if (open) return io.emit(`Already open in ${folder} as ${open.id}`);
    const current = transcript.get();
    if (current.detached && current.file !== transcriptPath(config.configDir, folder, sessionId)) return io.emit('Cannot change folder: this job gave the session to the job in the folder it moved to');
    const file = current.moveTo(config.configDir, folder);
    transcript.set(createDetachedTranscript(file, source));
    const id = newJobId(sessionId, folder);
    // No `trustedCwd`: a scenario's trust belongs to the folder the session started in and never follows `/cd`.
    store.save({
      kind: 'background', id, sessionId, cwd: folder, name, startedAt: source.now(), state: 'done', fake: { resumed: true },
    });
    started.set(folder, { id, pid: spawnWorker(id, env) });
    return io.emit(`Moved to ${folder}`);
  }

  function rename(argument) {
    const name = cleanName(argument);
    io.setRecord(() => ({ name }));
    transcript.get().title(name);
    io.emit(`Renamed to ${name}`);
  }

  function compact() {
    transcript.get().compact({
      trigger: 'manual', preTokens: COMPACT_PRE_TOKENS, postTokens: COMPACT_POST_TOKENS, durationMs: COMPACT_DURATION_MS, summary: 'Summary of the earlier conversation.',
    });
    io.emit('Conversation compacted');
  }

  return {
    run(text) {
      const [command, ...rest] = text.split(' ');
      const argument = rest.join(' ');
      io.receive(text);
      if (command === '/rename' && cleanName(argument)) rename(argument);
      else if (command === '/cd') changeFolder(argument);
      else if (command === '/compact') compact();
      else io.emit(`Unknown command: ${command}`);
    },
  };
}

module.exports = { createLocalCommands };
