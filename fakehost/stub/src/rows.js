'use strict';
// A session record as one row of `claude agents --json`, following what the real CLI printed in SPK-12 (CLI 2.1.348):
//  - a live background session has `pid`; `status` is busy (working), waiting (blocked, with `waitingFor`) or idle (done);
//  - a stopped session keeps its row with state `stopped` and no `pid` or `status`;
//  - a finished session whose process is gone has state `done` and no `pid` or `status`.
const ROW_FIELDS = ['id', 'cwd', 'kind', 'name', 'sessionId', 'startedAt', 'state', 'pid', 'status', 'waitingFor'];
const STATUS_OF_STATE = Object.freeze({ working: 'busy', blocked: 'waiting', done: 'idle' });
const LIVE_STATES = new Set(['working', 'blocked']);

const pick = (record) => Object.fromEntries(ROW_FIELDS.filter((k) => record[k] !== undefined).map((k) => [k, record[k]]));

/** The row of `record`; `isAlive(pid)` says whether its process exists. Interactive rows are returned as recorded. */
function toRow(record, isAlive) {
  if (record.kind !== 'background') return pick(record);
  const base = pick({ ...record, pid: undefined, status: undefined, waitingFor: undefined });
  if (!isAlive(record.pid)) return { ...base, state: LIVE_STATES.has(record.state) ? 'stopped' : record.state };
  const live = { ...base, pid: record.pid, status: STATUS_OF_STATE[record.state] };
  if (record.state === 'blocked' && record.waitingFor) live.waitingFor = record.waitingFor;
  return pick(live);
}

module.exports = { toRow, ROW_FIELDS };
