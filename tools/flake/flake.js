#!/usr/bin/env node
'use strict';
// The flake job (TE-131): runs one test task many times and lists the tests that did not always pass.
//   node tools/flake/flake.js <gradle test task>... [--runs 20] [--quarantine tools/flake/quarantine.tsv]
// Every run goes through tools/gradle-slot.sh, after a look at the load: it waits while the 1-minute load is above the
// number of cores or less than a fifth of the memory is free. A test that failed in more than 1 % of its runs is flaky.
// A flaky test passes the job only with an entry in the quarantine file that names an owner and a day it runs out:
//   <class>.<test><TAB><owner><TAB><YYYY-MM-DD><TAB><why>
// An entry past its day fails the job, flaky or not.
const { spawnSync } = require('child_process');
const fs = require('fs');
const os = require('os');
const path = require('path');

const REPO = path.resolve(__dirname, '..', '..');
const DEFAULT_RUNS = 20;
const FLAKY_SHARE = 0.01;
const FREE_MEMORY_SHARE = 0.2;
const LOAD_WAIT_MS = 30000;
const LOAD_TRIES = 60;
const RUN_TIMEOUT_MS = 60 * 60 * 1000;
const MAX_REPORT_BYTES = 16 * 1024 * 1024;

const ENTITIES = Object.freeze({ '&lt;': '<', '&gt;': '>', '&quot;': '"', '&apos;': "'", '&amp;': '&' });
const unescapeXml = (text) => text.replace(/&(lt|gt|quot|apos|amp);/g, (entity) => ENTITIES[entity]);
const attribute = (attributes, name) => unescapeXml(new RegExp(`\\s${name}="([^"]*)"`).exec(attributes)?.[1] ?? '');

/** `[{id, failed}]` for every test of one JUnit XML report that ran. O(length of the report). */
function casesOf(xml) {
  const cases = [];
  const pattern = /<testcase\b((?:[^>"]|"[^"]*")*?)(?:\/>|>([\s\S]*?)<\/testcase>)/g;
  for (const [, attributes, body = ''] of xml.matchAll(pattern)) {
    if (/<skipped\b/.test(body)) continue;
    cases.push({ id: `${attribute(attributes, 'classname')}.${attribute(attributes, 'name')}`, failed: /<(failure|error)\b/.test(body) });
  }
  return cases;
}

/** Adds the runs and failures of `cases` to `tally`, a map of test id to `{runs, failures}`. */
function addRun(tally, cases) {
  for (const { id, failed } of cases) {
    const seen = tally.get(id) ?? { runs: 0, failures: 0 };
    tally.set(id, { runs: seen.runs + 1, failures: seen.failures + (failed ? 1 : 0) });
  }
  return tally;
}

/** The entries of the quarantine file; a line without an owner or a real day is refused. */
function quarantineOf(text) {
  return text.split('\n').filter((line) => line.trim() && !line.startsWith('#')).map((line) => {
    const [id, owner, until, why] = line.split('\t').map((field) => field?.trim());
    const isDay = /^\d{4}-\d{2}-\d{2}$/.test(until ?? '') && !Number.isNaN(Date.parse(until));
    if (!id || !owner || !isDay || !why) throw new Error(`quarantine entry needs test, owner, day and reason: ${line}`);
    return { id, owner, until, why };
  });
}

/** `{flaky, expired, failing}`: what the tally and the quarantine say on the day `today` (`YYYY-MM-DD`). */
function judge(tally, quarantine, today) {
  const flaky = [...tally.entries()]
    .filter(([, t]) => t.failures / t.runs > FLAKY_SHARE)
    .map(([id, t]) => ({ id, ...t, entry: quarantine.find((q) => q.id === id) }))
    .sort((a, b) => a.id.localeCompare(b.id));
  const expired = quarantine.filter((q) => q.until < today);
  const failing = expired.length > 0 || flaky.some((f) => !f.entry);
  return { flaky, expired, failing };
}

/** True while the machine has room for one more build. */
const hasRoom = (load = os.loadavg()[0], cores = os.cpus().length, free = freeMemoryShare()) => load <= cores && free >= FREE_MEMORY_SHARE;

/** `MemAvailable` over `MemTotal`; `os.freemem` leaves the reclaimable memory out. */
function freeMemoryShare(meminfo = fs.readFileSync('/proc/meminfo', 'utf8')) {
  const of = (name) => Number(new RegExp(`^${name}:\\s+(\\d+)`, 'm').exec(meminfo)?.[1]);
  return of('MemAvailable') / of('MemTotal');
}

async function waitForRoom(out) {
  for (let tries = 0; !hasRoom(); tries += 1) {
    if (tries >= LOAD_TRIES) throw new Error('the machine stayed too busy');
    out.write('waiting for the load to fall\n');
    await new Promise((resolve) => setTimeout(resolve, LOAD_WAIT_MS));
  }
}

/** Every JUnit report written at or after `since` below a `build/test-results` folder of a module. */
function reportsSince(root, since) {
  return fs.readdirSync(root, { withFileTypes: true })
    .filter((entry) => entry.isDirectory())
    .map((entry) => path.join(root, entry.name, 'build', 'test-results'))
    .filter((dir) => fs.existsSync(dir))
    .flatMap((dir) => fs.readdirSync(dir, { recursive: true }).map((name) => path.join(dir, String(name))))
    .filter((file) => file.endsWith('.xml') && fs.statSync(file).mtimeMs >= since)
    .filter((file) => fs.statSync(file).size <= MAX_REPORT_BYTES);
}

function parseArgs(argv) {
  const options = { tasks: [], runs: DEFAULT_RUNS, quarantine: path.join(__dirname, 'quarantine.tsv') };
  for (let i = 0; i < argv.length; i += 1) {
    if (argv[i] === '--runs' && /^[1-9]\d*$/.test(argv[i + 1] ?? '')) options.runs = Number(argv[++i]);
    else if (argv[i] === '--quarantine' && argv[i + 1]) options.quarantine = argv[++i];
    else if (/^:[\w:-]+$/.test(argv[i])) options.tasks.push(argv[i]);
    else throw new Error(`unknown argument: ${argv[i]}`);
  }
  if (options.tasks.length === 0) throw new Error('name at least one test task, as :module:test');
  return options;
}

async function main(argv, out = process.stdout) {
  const { tasks, runs, quarantine } = parseArgs(argv);
  const entries = fs.existsSync(quarantine) ? quarantineOf(fs.readFileSync(quarantine, 'utf8')) : [];
  const tally = new Map();
  for (let run = 1; run <= runs; run += 1) {
    await waitForRoom(out);
    const since = Date.now();
    const result = spawnSync(path.join(REPO, 'tools', 'gradle-slot.sh'), [...tasks.flatMap((task) => [task, '--rerun']), '--continue'], {
      cwd: REPO, stdio: 'ignore', timeout: RUN_TIMEOUT_MS,
    });
    const cases = reportsSince(REPO, since).flatMap((file) => casesOf(fs.readFileSync(file, 'utf8')));
    if (cases.length === 0) throw new Error(`run ${run} wrote no test report (gradle exit ${result.status})`);
    addRun(tally, cases);
    out.write(`run ${run}/${runs}: ${cases.length} tests, ${cases.filter((c) => c.failed).length} failed\n`);
  }
  const verdict = judge(tally, entries, new Date().toISOString().slice(0, 10));
  verdict.flaky.forEach((f) => out.write(`FLAKY ${f.id} ${f.failures}/${f.runs}${f.entry ? ` quarantined by ${f.entry.owner} until ${f.entry.until}` : ''}\n`));
  verdict.expired.forEach((q) => out.write(`EXPIRED ${q.id} (${q.owner}, ${q.until})\n`));
  return verdict.failing ? 1 : 0;
}

if (require.main === module) {
  main(process.argv.slice(2)).then(
    (code) => process.exit(code),
    (failed) => {
      process.stderr.write(`flake: ${failed.message}\n`);
      process.exit(2);
    },
  );
}

module.exports = { casesOf, addRun, quarantineOf, judge, hasRoom, freeMemoryShare, parseArgs, reportsSince };
