'use strict';
// The `demo-files/` folder of the demo kit (TE-160) and of the file corpus (TE-129): synthetic fixtures made from fixed
// text and a fixed seed, so that two runs give byte-identical files. PROVENANCE.json says how each one was made.
const crypto = require('crypto');
const { execFileSync } = require('child_process');
const fs = require('fs');
const path = require('path');

const GENERATOR = 'familiar-demo-files';
const GENERATOR_VERSION = 1;
const PROVENANCE = 'PROVENANCE.json';
const EDIT_BYTES = 204800;
const CSV_ROWS = 1000;
const BLOB_BYTES = 4096;
const BLOB_SEED = 7;
const GIT_TIMEOUT_MS = 30000;
const GIT_DATE = '2026-01-01T00:00:00Z';
// Where the script of the page would send a request; the canary of fakehost/capture records it if anything loads it.
const DEFAULT_CANARY = 'http://10.0.2.2:8477';
// A 1 x 1 transparent PNG.
const PNG = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==', 'base64');

/** `length` bytes that depend on `seed` alone. */
function seededBytes(seed, length) {
  const blocks = [];
  for (let counter = 0, size = 0; size < length; counter += 1) {
    const block = crypto.createHash('sha256').update(`${seed}:${counter}`).digest();
    blocks.push(block);
    size += block.length;
  }
  return Buffer.concat(blocks).subarray(0, length);
}

/** Windows-1252 text with CRLF line ends and none after the last line, exactly EDIT_BYTES long. */
function editText() {
  // The byte 0x80 is the euro sign in Windows-1252 and a control character in ISO 8859-1.
  const line = (n) => `line ${String(n).padStart(5, '0')}: caf\u00e9 na\u00efve \u0080 12.50 \u00bd of the whole\r\n`;
  let text = '';
  for (let n = 1; text.length < EDIT_BYTES; n += 1) text += line(n);
  // A cut through a line end would leave a lone CR, or a line end after the last line.
  return Buffer.from(text.slice(0, EDIT_BYTES).replace(/[\r\n]+$/, (end) => '.'.repeat(end.length)), 'latin1');
}

function csv() {
  const rows = ['id;name;note'];
  for (let n = 1; n <= CSV_ROWS; n += 1) rows.push(`${n};"item ${n}";"a ""quoted"" note; with a semicolon"`);
  return Buffer.from(`${rows.join('\r\n')}\r\n`);
}

const page = (canary) => Buffer.from(`<!doctype html>
<html lang="en"><head><meta charset="utf-8"><title>Demo page</title></head>
<body>
<h1>Demo page</h1>
<p>Nothing on this page may leave the phone.</p>
<script>fetch('${canary}/script')</script>
<img src="${canary}/image" alt="a remote picture">
<form action="${canary}/form" method="post"><input name="q" value="1"><button>Send</button></form>
</body></html>
`);

/** The plain files of the folder: name, bytes and how the bytes were made. */
function plainFiles(canary) {
  return [
    ['prompt.txt', Buffer.from('h\u00e9llo \u{1F44B}\u{1F3FD} \u0645\u0631\u062d\u0628\u0627'), 'fixed text: Latin, emoji with a skin tone, Arabic; no line end'],
    ['edit.txt', editText(), `Windows-1252, CRLF, no final line end, ${EDIT_BYTES} bytes`],
    ['page.html', page(canary), `script, remote picture and form that point at the canary ${canary}`],
    ['data.csv', csv(), `${CSV_ROWS} rows, ';' delimiter, quoted fields`],
    ['README.md', Buffer.from('# Demo files\n\nSynthetic files for the demo steps.\n\n| File | Kind |\n|---|---|\n| notes.txt | a PNG |\n| blob | random bytes |\n'), 'fixed Markdown'],
    ['notes.txt', PNG, 'a 1 x 1 PNG under a text name'],
    ['blob', seededBytes(BLOB_SEED, BLOB_BYTES), `SHA-256 chain, seed ${BLOB_SEED}, ${BLOB_BYTES} bytes`],
  ];
}

const write = (file, bytes) => {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, bytes);
};

/** A git repository with one commit and then every kind of change the Files screen shows. Needs `git`. */
function writeRepo(dir) {
  const git = (...args) => execFileSync('git', ['-c', 'user.name=demo', '-c', 'user.email=demo@example.invalid', '-c', 'commit.gpgsign=false',
    '-c', 'init.defaultBranch=main', ...args], {
    cwd: dir, timeout: GIT_TIMEOUT_MS, stdio: 'pipe',
    env: { ...process.env, GIT_AUTHOR_DATE: GIT_DATE, GIT_COMMITTER_DATE: GIT_DATE, GIT_CONFIG_GLOBAL: '/dev/null', GIT_CONFIG_SYSTEM: '/dev/null' },
  });
  const put = (name, text) => write(path.join(dir, name), text);
  put('.gitignore', 'ignored/\n.env\n');
  put('src/app.js', "console.log('hello');\n");
  put('src/remove-me.js', '// removed after the commit\n');
  put('docs/guide.md', '# Guide\n\nFirst line.\n');
  git('init', '--quiet');
  git('add', '.');
  git('commit', '--quiet', '-m', 'Start the demo project');
  put('src/app.js', "console.log('hello, world');\n");
  put('docs/guide.md', '# Guide\n\nFirst line.\nSecond line.\n');
  fs.rmSync(path.join(dir, 'src/remove-me.js'));
  put('src/added.js', '// staged after the commit\n');
  git('add', 'src/added.js');
  put('notes-untracked.txt', 'not tracked\n');
  put('.env', 'DEMO_ONLY=not a secret\n');
  put('ignored/output.log', 'ignored\n');
}

/**
 * Writes the folder into `dir`, which must not exist or be empty. `canary` is the address the page points at; `repo: false`
 * leaves the git repository out. O(bytes written).
 */
function writeDemoFiles(dir, { canary = DEFAULT_CANARY, repo = true } = {}) {
  if (fs.existsSync(dir) && fs.readdirSync(dir).length > 0) throw new Error(`${dir} is not empty`);
  const files = plainFiles(canary);
  files.forEach(([name, bytes]) => write(path.join(dir, name), bytes));
  write(path.join(dir, 'other', '.keep'), '');
  if (repo) writeRepo(path.join(dir, 'repo'));
  const provenance = {
    generator: GENERATOR,
    version: GENERATOR_VERSION,
    synthetic: true,
    files: files.map(([name, bytes, made]) => ({ name, sha256: crypto.createHash('sha256').update(bytes).digest('hex'), made })),
  };
  write(path.join(dir, PROVENANCE), `${JSON.stringify(provenance, null, 2)}\n`);
  return provenance;
}

module.exports = { writeDemoFiles, seededBytes, PROVENANCE, EDIT_BYTES, CSV_ROWS, DEFAULT_CANARY };
