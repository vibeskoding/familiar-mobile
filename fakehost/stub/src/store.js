'use strict';
// Job records: one JSON file per background job in <state>/sessions/<id>.json, written through a rename so a reader never sees
// half a file. A record has the fields of an `agents --json` row (id, sessionId, cwd, kind, name, startedAt, state, pid,
// waitingFor) plus private fields under `fake`. A session may have several jobs (a `/cd` starts a new one under the same session
// id). Tests may write records by hand (seeded rows, including interactive ones, which need no `id`).
const fs = require('fs');
const path = require('path');

const JOB_ID = /^[0-9a-f]{6,64}$/;
const SHORT_ID_CHARS = 8;
const FILE_MODE = 0o600;
const DIR_MODE = 0o700;
const MAX_RECORD_BYTES = 256 * 1024;
const RECORD_SUFFIX = '.json';

const isJobId = (s) => typeof s === 'string' && JOB_ID.test(s);
const shortIdOf = (sessionId) => sessionId.slice(0, SHORT_ID_CHARS);

/** True while a process with this pid exists. */
function alive(pid) {
  if (!Number.isSafeInteger(pid) || pid <= 0) return false;
  try {
    process.kill(pid, 0);
    return true;
  } catch (err) {
    return err.code === 'EPERM';
  }
}

/**
 * True when process `pid` is the worker of job `id`: its command line ends with `__worker <id>`. A record can outlive its worker
 * (a SIGKILL leaves it behind) and the pid can then belong to any process, so a pid alone is never enough to treat a job as
 * running or to signal it.
 */
function isWorkerOf(pid, id, procRoot = '/proc') {
  if (!Number.isSafeInteger(pid) || pid <= 0) return false;
  let args;
  try {
    args = fs.readFileSync(`${procRoot}/${pid}/cmdline`, 'utf8').split('\0').filter(Boolean);
  } catch {
    return false;
  }
  return args.length >= 2 && args.at(-2) === '__worker' && args.at(-1) === id;
}

/** True while the process the record names exists and is that job's worker. */
const isWorkerAlive = (record, procRoot = '/proc') => alive(record.pid) && isWorkerOf(record.pid, record.id, procRoot);

function createStore(sessionsDir) {
  const fileOf = (id) => path.join(sessionsDir, `${id}${RECORD_SUFFIX}`);

  function read(file) {
    if (fs.statSync(file).size > MAX_RECORD_BYTES) throw new Error(`job record too large: ${path.basename(file)}`);
    return JSON.parse(fs.readFileSync(file, 'utf8'));
  }

  /** Every record, oldest start first. A file that is not a record is skipped. O(jobs). */
  function list() {
    if (!fs.existsSync(sessionsDir)) return [];
    const records = [];
    for (const name of fs.readdirSync(sessionsDir)) {
      if (!name.endsWith(RECORD_SUFFIX) || !isJobId(name.slice(0, -RECORD_SUFFIX.length))) continue;
      try {
        records.push(read(path.join(sessionsDir, name)));
      } catch {
        // A record being replaced or damaged by a test is not a job.
      }
    }
    return records.sort((a, b) => (a.startedAt - b.startedAt) || a.id.localeCompare(b.id));
  }

  /** The record whose job id is `key`; else the newest record whose session id is `key`; else undefined. */
  function get(key) {
    if (typeof key !== 'string' || !key) return undefined;
    if (isJobId(key) && fs.existsSync(fileOf(key))) return read(fileOf(key));
    return list().filter((s) => s.sessionId === key).pop();
  }

  function save(record) {
    if (!isJobId(record.id)) throw new Error('record without a valid job id');
    fs.mkdirSync(sessionsDir, { recursive: true, mode: DIR_MODE });
    const tmp = `${fileOf(record.id)}.${process.pid}.tmp`;
    fs.writeFileSync(tmp, JSON.stringify(record, null, 2), { mode: FILE_MODE });
    fs.renameSync(tmp, fileOf(record.id));
    return record;
  }

  /** Reads job `id`, applies `change(record)` (which may return a replacement) and writes it back. */
  function update(id, change) {
    const current = read(fileOf(id));
    return save(change(current) || current);
  }

  /** Deletes the record of job `id`. */
  function remove(id) {
    fs.unlinkSync(fileOf(id));
  }

  return { list, get, save, update, remove };
}

module.exports = { createStore, alive, isWorkerOf, isWorkerAlive, isJobId, shortIdOf };
