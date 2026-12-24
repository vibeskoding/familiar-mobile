#!/usr/bin/env node
'use strict';
/*
 * Familiar for Mobile prototype: acceptance runner (owner: v-qa).
 *
 * One Chromium, opened on file://.../prototype/index.html, driven through the real UI (taps, typing, panel controls,
 * Fam.scripts through the panel) and asserted on visible text, Fam.layout and the store.
 *
 *   nice -n 10 node prototype/tools/acceptance.js [--filter <regex>] [--presets P|N|CORE|ALL|<id,id>] [--bail]
 *   node prototype/tools/acceptance.js --emit-md      rewrite prototype/ACCEPTANCE.md from the check tables (checklist only)
 *   node prototype/tools/acceptance.js --final        --emit-md, then merge every report in the output folder and append the results
 *   node prototype/tools/acceptance.js --stories      rewrite tools/acceptance/stories.json from docs/plan/05-stories.md (or --plan <file>)
 *   node prototype/tools/acceptance.js --list         print check ids and presets
 *   node prototype/tools/acceptance.js --coverage     verify every US-nnn M1..M3 story and parity row has a check
 *
 * Output: <repo>/.cache/20261221_prototype/acceptance/{report.json,report.md,shots/}; `--out <dir>` or FAM_ACCEPT_OUT moves it
 * (use it in a git worktree, so no run output lands inside the worktree). `--shard i/n` splits a long run.
 * Stories (M1..M3) come from docs/plan/05-stories.md when that file exists, else from the committed snapshot
 * tools/acceptance/stories.json, so --emit-md and --coverage need no manual setup.
 * Check tables: tools/acceptance/checks/*.js (declarative steps; also the source of ACCEPTANCE.md).
 */
const fs = require('fs');
const os = require('os');
const path = require('path');
const { PRESET_SETS, PRESET_NAMES, expandPresets, human, INIT_SCRIPT } = require('./acceptance/engine.js');
const { OWNERS, ownerOf } = require('./acceptance/owners.js');

const PROTO = path.resolve(__dirname, '..');
const ROOT = path.resolve(PROTO, '..');
const OUT = path.resolve(arg('out', null) || process.env.FAM_ACCEPT_OUT || path.join(ROOT, '.cache', '20261221_prototype', 'acceptance'));
const PLAN_STORIES = path.resolve(arg('plan', null) || path.join(ROOT, 'docs', 'plan', '05-stories.md'));
const STORIES_SNAPSHOT = path.join(__dirname, 'acceptance', 'stories.json');
const STORY_MILESTONES = ['M1', 'M2', 'M3'];
const STEP_TIMEOUT_MS = 4000;
const POLL_MS = 60;
const RELOAD_EVERY = 1; // a fresh page per check: panel controls, focus and device state never bleed between checks
const BRAND_RE = /\b(Claude|Anthropic)\b/;
const BRAND_ALLOWED = [/works with Claude Code/gi, /Familiar is an independent, unofficial (app|project)[^\n]*/gi, /It is not affiliated with, endorsed by, or sponsored by Anthropic\.?/gi, /Claude and Claude Code are trademarks of Anthropic PBC\.?/gi, /Claude Code/gi];
const MIN_TOUCH_DP = 44;
const STEP_WATCHDOG_MS = 30000; // no single step may block a run (a pending page promise once cost 9 minutes)
const DEFAULT_BUDGET_S = 540; // browser-slot.sh kills a command after 600 s; stop cleanly before that

function loadChecks() {
  const dir = path.join(__dirname, 'acceptance', 'checks');
  return fs.readdirSync(dir).filter((f) => f.endsWith('.js')).sort().flatMap((f) => require(path.join(dir, f)));
}

function arg(name, def) {
  const i = process.argv.indexOf('--' + name);
  if (i < 0) return def;
  const v = process.argv[i + 1];
  return v && !v.startsWith('--') ? v : true;
}

// Stories of milestones M1..M3 as {id: {title, ms}}: a `### US-nnn Title` heading whose next line starts with the milestone.
// Time O(lines).
function parseStories(markdown) {
  const lines = markdown.split('\n');
  const stories = {};
  lines.forEach((line, i) => {
    const head = /^### (US-\d{3}) (.+)$/.exec(line);
    const ms = head && /^(M\d|Later)\b/.exec(lines[i + 1] || '');
    if (head && ms && STORY_MILESTONES.includes(ms[1])) stories[head[1]] = { title: head[2].trim(), ms: ms[1] };
  });
  return stories;
}

function loadStories() {
  if (fs.existsSync(PLAN_STORIES)) return parseStories(fs.readFileSync(PLAN_STORIES, 'utf8'));
  return JSON.parse(fs.readFileSync(STORIES_SNAPSHOT, 'utf8'));
}

function writeStoriesSnapshot() {
  if (!fs.existsSync(PLAN_STORIES)) throw new Error('docs/plan/05-stories.md not found next to prototype/');
  const stories = parseStories(fs.readFileSync(PLAN_STORIES, 'utf8'));
  const body = Object.keys(stories).sort().map((id) => '  ' + JSON.stringify(id) + ': ' + JSON.stringify(stories[id])).join(',\n');
  fs.writeFileSync(STORIES_SNAPSHOT, '{\n' + body + '\n}\n');
  console.log('stories.json:', Object.keys(stories).length, 'stories');
}

// Every decision a check file cites (DEC-n) exists in the plan. O(length of the files).
function missingDecisions() {
  const log = path.join(path.dirname(PLAN_STORIES), '07-decisions.md');
  if (!fs.existsSync(log)) return [];
  const known = new Set(Array.from(fs.readFileSync(log, 'utf8').matchAll(/^\| (DEC-\d+) \|/gm), (m) => m[1]));
  const dir = path.join(__dirname, 'acceptance', 'checks');
  return fs.readdirSync(dir).filter((f) => f.endsWith('.js'))
    .flatMap((f) => (fs.readFileSync(path.join(dir, f), 'utf8').match(/DEC-\d+/g) || []).filter((id) => !known.has(id)).map((id) => f + ' ' + id));
}

function loadPlaywright() {
  const cands = [path.resolve(ROOT, '..', 'vibeskoding', 'node_modules', 'playwright'), path.resolve(ROOT, '..', 'node_modules', 'playwright'), path.resolve(ROOT, 'node_modules', 'playwright'), 'playwright', 'playwright-core'];
  for (const c of cands) { try { return require(c); } catch (e) { /* next */ } }
  throw new Error('playwright not found; looked in ' + cands.join(', '));
}

// ---------------------------------------------------------------- markdown emission
function emitMd(checks) {
  const byArea = {};
  checks.forEach((c) => { (byArea[c.area] = byArea[c.area] || []).push(c); });
  const lines = [];
  const stories = loadStories();
  const presetRuns = checks.reduce((n, c) => n + expandPresets(c.presets).length, 0);
  lines.push('# Familiar for Mobile prototype: acceptance checklist', '',
    '- Owner: `v-qa` (independent of the builders). Generated from `tools/acceptance/checks/*.js` by `node tools/acceptance.js --emit-md`; the same tables drive `tools/acceptance.js`, so this list and the run cannot drift.',
    '- Sources: `SPEC.md` §A screens, §C parity, §E scripts IS-01..16, §H story coverage; `docs/plan/05-stories.md` (' + Object.keys(stories).length + ' M1-M3 stories); familiar-vscode `package.json` (49 mapped commands, 4 views, settings, colours).',
    '- Size: **' + checks.length + ' checks**, **' + presetRuns + ' check x layout runs**. Run it: `nice -n 10 node prototype/tools/acceptance.js` (one browser, file://).', '',
    '## How to read a check', '',
    '- `Steps` are real interactions: tap, long-press (= right-click), type, key press, panel controls, and the Interaction scripts from the panel. "Open route" is a deep link and is used only to reach the state under test.',
    '- `Expected` lines (`Expect visible`, `Expect NOT visible`, `Assert`) are the pass/fail oracle, taken from SPEC, the story criteria or familiar-vscode, never from what the prototype does.',
    '- `Presets`: P = phone 360x800; N = phone + tablet landscape; CORE = phone, foldable book, tablet landscape, foldable tabletop; ALL = 9 presets + phone dark + phone 200 % font + tablet dark. A step marked `[only: ...]` runs only in that layout class.',
    '- Every run also asserts invariants: no uncaught error, no network request, no brand name in chrome, no content wider than the window, nothing interactive on the hinge (book) or within 24 dp of the fold (tabletop).', '',
    '## Coverage', '');
  const usAll = Object.keys(stories);
  const covered = new Set(checks.flatMap((c) => c.us || []));
  lines.push('| Scope | Items | Covered by a check |', '|---|---|---|');
  ['M1', 'M2', 'M3'].forEach((m) => {
    const ids = usAll.filter((u) => stories[u].ms === m);
    lines.push('| ' + m + ' stories | ' + ids.length + ' | ' + ids.filter((u) => covered.has(u)).length + ' |');
  });
  const parityIds = checks.filter((c) => c.area === 'parity');
  lines.push('| familiar-vscode parity checks (commands, views, settings, colours, behaviours) | ' + parityIds.length + ' | ' + parityIds.length + ' |');
  lines.push('| Interaction scripts IS-01..IS-16 | 16 | ' + new Set(checks.filter((c) => c.area === 'scripts').flatMap((c) => c.sc.filter((s) => /^IS-/.test(s)))).size + ' |', '');
  lines.push('Not provable in a browser (listed in SPEC §H.4, never claimed): device timing and budgets, Keystore and crypto internals, OS flags, real decoders, real fold sensors. The prototype shows their UI states and the checks assert those states only.', '');
  Object.keys(byArea).sort().forEach((area) => {
    lines.push('## ' + area, '');
    byArea[area].forEach((c) => {
      lines.push('### ' + c.id + ' ' + c.title, '',
        '- Stories: ' + ((c.us || []).join(', ') || 'none') + ' | Screens: ' + (c.sc || []).join(', ') + ' | Owner: ' + ownerOf(c.sc) + ' | Presets: ' + expandPresets(c.presets).join(', '));
      c.steps.forEach((s, i) => {
        const opts = s[s.length - 1] && typeof s[s.length - 1] === 'object' && 'when' in s[s.length - 1] ? s[s.length - 1] : null;
        lines.push((i + 1) + '. ' + human(s) + (opts ? ' [only: ' + opts.when + ']' : ''));
      });
      lines.push('');
    });
  });
  fs.writeFileSync(path.join(PROTO, 'ACCEPTANCE.md'), lines.join('\n') + '\n');
  return lines.length;
}

// ---------------------------------------------------------------- run
function withWatchdog(promise, ms, label) {
  let timer;
  const guard = new Promise((_, rej) => { timer = setTimeout(() => rej(new Error(label + ' for ' + ms + ' ms')), ms); });
  return Promise.race([promise, guard]).finally(() => clearTimeout(timer));
}
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function poll(fn, timeout) {
  const end = Date.now() + timeout;
  let last;
  for (;;) {
    last = await fn();
    if (last === true) return true;
    if (Date.now() > end) return last;
    await sleep(POLL_MS);
  }
}

async function settle(page) {
  await page.evaluate(() => new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r))));
  // CSS transitions run on real time even while the simulated clock is paused: wait until none is running
  await poll(() => page.evaluate(() => document.getAnimations().every((a) => a.playState !== 'running')), 800);
}

function splitOpts(step) {
  const last = step[step.length - 1];
  if (step.length > 1 && last && typeof last === 'object' && !Array.isArray(last) && ('when' in last || 'timeout' in last || 'append' in last)) return [step.slice(0, -1), last];
  return [step, {}];
}

async function resolveTemplate(page, s) {
  if (typeof s !== 'string' || !/\{[^}]+\}/.test(s)) return s;
  const names = Array.from(s.matchAll(/\{([^}]+)\}/g)).map((m) => m[1]);
  const ids = await page.evaluate((ns) => ns.map((n) => window.__acc.sid(n)), names);
  let out = s;
  names.forEach((n, i) => { if (!ids[i]) throw new Error('No session titled "' + n + '" in the store'); out = out.replace('{' + n + '}', encodeURIComponent(ids[i])); });
  return out;
}

// The check tables are our own trusted test code: their assertion functions are serialised and re-created in the page
// with eval, because Playwright cannot pass closures. No page, network or user data is ever evaluated.
async function evalFn(page, fn, args) {
  return page.evaluate(([src, a]) => { const f = eval('(' + src + ')'); const out = f(window.Fam, a, window.__acc); return out && typeof out.then === 'function' ? 'async-not-awaited' : out; }, [fn.toString(), args]);
}

const ANSWER_CONTROL = '.fam-card__actions, .fam-decision, .fam-card__option';
const READ_CARD_MS = 510; // a press answers only when the cards have stood still for 500 ms of real time (US-035.10)

// A person reads a card before answering it; what a quicker press does is tested with real input at exact times (the `input` steps).
async function readCard(loc) {
  if (await loc.evaluate((el, answers) => Boolean(el.closest(answers)), ANSWER_CONTROL)) await sleep(READ_CARD_MS);
}

// The real input of an `input` step: the mouse and the keyboard of the page, and touch as the browser itself reports it. {page, sleep, centre, press}
function handOf(page) {
  // The middle of the control named `name` on the request `cardId`.
  const centre = async (cardId, name) => {
    const loc = page.locator('[data-card-id="' + cardId + '"]').locator('button, label', { hasText: name }).first();
    await loc.scrollIntoViewIfNeeded();
    await settle(page);
    const box = await loc.boundingBox();
    return { x: box.x + box.width / 2, y: box.y + box.height / 2 };
  };
  // Presses one place at each of `times` (ms after the first press).
  const press = async (device, { x, y }, times) => {
    const cdp = device === 'touch' ? await page.context().newCDPSession(page) : null;
    if (cdp) await cdp.send('Emulation.setTouchEmulationEnabled', { enabled: true });
    const once = async () => {
      if (!cdp) { await page.mouse.click(x, y); return; }
      await cdp.send('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: [{ x, y }] });
      await cdp.send('Input.dispatchTouchEvent', { type: 'touchEnd', touchPoints: [] });
    };
    const started = Date.now();
    for (const at of times) { await sleep(Math.max(0, started + at - Date.now())); await once(); }
    if (cdp) { await cdp.send('Emulation.setTouchEmulationEnabled', { enabled: false }); await cdp.detach(); }
  };
  return { page, sleep, centre, press };
}

async function actOn(page, spec, opts, click) {
  const timeout = opts.timeout || STEP_TIMEOUT_MS;
  let desc = null;
  const ok = await poll(async () => { desc = await page.evaluate(([s, o]) => window.__acc.mark(s, o), [spec, { panel: Boolean(opts.panel) }]); return desc !== null; }, timeout);
  if (ok !== true) {
    const vis = await page.evaluate(() => window.__acc.norm(window.__acc.text()).slice(0, 260));
    throw new Error('target not found: "' + spec + '". Visible: ' + vis);
  }
  const loc = page.locator('[data-acc-target="1"]').first();
  await readCard(loc);
  await click(loc, desc);
  await settle(page);
}

async function runStep(page, raw, state) {
  const [step, opts] = splitOpts(raw);
  const [op, a, b] = step;
  if (opts.when && !(await page.evaluate((w) => window.__acc.when(w), opts.when))) return;
  const timeout = opts.timeout || STEP_TIMEOUT_MS;
  switch (op) {
    case 'go': { const h = await resolveTemplate(page, a); await page.evaluate((x) => window.Fam.router.go(x), h); await settle(page); return; }
    case 'tap': return actOn(page, a, opts, (loc) => loc.click({ timeout }));
    case 'longpress': return actOn(page, a, opts, (loc) => loc.click({ button: 'right', timeout }));
    case 'type': return actOn(page, a, opts, async (loc) => { await loc.click({ timeout }); if (opts.append) await page.keyboard.type(b); else await loc.fill(b, { timeout }); });
    case 'hold': return actOn(page, a, opts, async (loc) => {
      const box = await loc.boundingBox();
      await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
      await page.mouse.down();
      await page.evaluate(() => window.Fam.clock.advance(800));
      await page.waitForTimeout(700); // a real long-press needs real elapsed time for pointer timers
      await page.mouse.up();
    });
    case 'tapif': { // tap a only when it shows up within 1 s (optional confirmation dialogs)
      const there = await poll(() => page.evaluate((x) => !!window.__acc.find(x), a), 1000);
      if (there !== true) return;
      return actOn(page, a, opts, (loc) => loc.click({ timeout }));
    }
    case 'tapunless': {
      // tap a (e.g. Unlock) only when b (e.g. the SC-73 sheet) is not visible within 1 s
      const shown = await poll(() => page.evaluate((x) => window.__acc.sees(x), b), 1000);
      if (shown === true) return;
      return actOn(page, a, opts, (loc) => loc.click({ timeout }));
    }
    case 'tripleclick': return actOn(page, a, opts, (loc) => loc.click({ clickCount: 3, timeout }));
    case 'press': await page.keyboard.press(a); await settle(page); return;
    case 'see': {
      const r = await poll(() => page.evaluate((s) => window.__acc.sees(s), a), timeout);
      if (r !== true) throw new Error('expected visible: "' + a + '". Visible: ' + (await page.evaluate(() => window.__acc.norm(window.__acc.text()).slice(0, 260))));
      return;
    }
    case 'notsee': {
      const r = await poll(async () => !(await page.evaluate((s) => window.__acc.sees(s), a)), Math.min(timeout, 2000));
      if (r !== true) throw new Error('expected NOT visible but it is: "' + a + '"');
      return;
    }
    case 'count': {
      const n = await page.evaluate((s) => window.__acc.count(s), a);
      if (n !== b) throw new Error('expected ' + b + ' matches of "' + a + '", found ' + n);
      return;
    }
    case 'scrollto': {
      const dir = b === 'down' ? 1 : -1;
      for (let i = 0; i < 120; i += 1) {
        if (await page.evaluate((x) => window.__acc.sees(x), a)) return;
        const moved = await page.evaluate((d) => window.__acc.scrollStep(d), dir);
        await settle(page);
        if (!moved && i > 0) break;
      }
      if (!(await page.evaluate((x) => window.__acc.sees(x), a))) throw new Error('scrolled to the end, never saw: "' + a + '"');
      return;
    }
    case 'drag': {
      const src = await page.evaluate((s) => !!window.__acc.mark(s), a);
      if (!src) throw new Error('drag source not found: ' + a);
      const from = page.locator('[data-acc-target="1"]').first();
      await from.evaluate((el) => el.setAttribute('data-acc-src', '1'));
      const dst = await page.evaluate((s) => !!window.__acc.mark(s), b);
      if (!dst) throw new Error('drop target not found: ' + b);
      await page.locator('[data-acc-src="1"]').dragTo(page.locator('[data-acc-target="1"]').first(), { timeout });
      await settle(page);
      return;
    }
    case 'adv': await page.evaluate((ms) => window.Fam.clock.advance(ms), a); await settle(page); return;
    case 'script': { // exact script id: IS-12 must not match IS-12b or IS-12w
      const exact = '/^' + String(a).replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + '\\s/i';
      return actOn(page, exact, { panel: true, timeout }, (loc) => loc.click({ timeout }));
    }
    case 'panel': return actOn(page, a, { panel: true, timeout }, (loc) => loc.click({ timeout }));
    case 'newuser': return actOn(page, 'Start as new user', { panel: true, timeout }, (loc) => loc.click({ timeout }));
    case 'toggle': { await page.locator('.fam-panel label.fam-panel__check', { hasText: a }).locator('input').setChecked(Boolean(b), { timeout }); await settle(page); return; }
    case 'select': { await page.locator('.fam-panel label.fam-panel__field', { hasText: a }).locator('select').selectOption({ label: b }, { timeout }); await settle(page); return; }
    case 'preset': await page.locator('.fam-panel [data-preset="' + a + '"]').click({ timeout }); await settle(page); return;
    case 'theme': await runStep(page, ['select', 'Theme', a === 'dark' ? 'Dark' : 'Light'], state); return;
    case 'font': await runStep(page, ['select', 'Font scale', { 1: '100 %', 1.3: '130 %', 2: '200 %' }[a]], state); return;
    case 'layout': { const r = await page.evaluate((w) => window.__acc.layoutIs(w), a); if (r !== true) throw new Error('layout mismatch, actual ' + r); return; }
    case 'focus': {
      const r = await poll(() => page.evaluate((s) => window.__acc.focusName().toLowerCase().includes(String(s).toLowerCase()), a), timeout);
      if (r !== true) throw new Error('expected focus on "' + a + '", actual "' + (await page.evaluate(() => window.__acc.focusName())) + '"');
      return;
    }
    case 'assert': {
      const r = await poll(async () => { const v = await evalFn(page, b, step[3]); state.last = v; return v === true; }, opts.timeout || 1500);
      if (r !== true) throw new Error('assertion failed: ' + a + (typeof state.last === 'string' ? ' (' + state.last + ')' : ''));
      return;
    }
    case 'input': await b(handOf(page)); await settle(page); return;
    case 'do': await evalFn(page, b, step[3]); await settle(page); return;
    default: throw new Error('unknown step op ' + op);
  }
}

async function invariants(page, ctxInfo) {
  const out = [];
  const info = await page.evaluate(([brandRe, allowed, minTouch]) => {
    const A = window.__acc;
    let text = A.text();
    allowed.forEach(([src, fl]) => { text = text.replace(new RegExp(src, fl), ''); });
    const brand = new RegExp(brandRe).exec(text);
    const app = document.getElementById('fam-app');
    const overflow = app ? app.scrollWidth - app.clientWidth : 0;
    const scale = window.Fam.device.scale() || 1;
    const l = window.Fam.layout.get();
    const ar = app.getBoundingClientRect();
    const hinge = l.hinge;
    const hits = [];
    const small = [];
    const touchableIn = (el, r, ar, sc, [zx, zy, zw, zh]) => {
      const x0 = Math.max(r.left, ar.left + zx * sc); const x1 = Math.min(r.right, ar.left + (zx + zw) * sc);
      const y0 = Math.max(r.top, ar.top + zy * sc); const y1 = Math.min(r.bottom, ar.top + (zy + zh) * sc);
      const points = [[(x0 + x1) / 2, (y0 + y1) / 2], [x0 + 1, y0 + 1], [x1 - 1, y1 - 1], [x0 + 1, y1 - 1], [x1 - 1, y0 + 1]];
      return points.some(([px, py]) => { const t = document.elementFromPoint(px, py); return Boolean(t) && (t === el || el.contains(t)); });
    };
    if (app) {
      Array.from(app.querySelectorAll('button,a[href],input,select,textarea,[role=button],[role=tab],[role=menuitem],[role=option],[role=switch],[role=checkbox],[role=radio]')).forEach((el) => {
        if (!A.isVisible(el)) return;
        const r = el.getBoundingClientRect();
        const x = (r.left - ar.left) / scale; const y = (r.top - ar.top) / scale; const w = r.width / scale; const h = r.height / scale;
        if (hinge) {
          const pad = hinge.orientation === 'horizontal' ? 24 : 0;
          const hx = hinge.x; const hy = hinge.y - pad; const hw = hinge.w; const hh = hinge.h + 2 * pad;
          // An element scrolled out of its viewport still has a rect in the zone but cannot be touched: count it only
          // when a point of its overlap with the zone hits the element itself.
          if (x < hx + hw && x + w > hx && y < hy + hh && y + h > hy && touchableIn(el, r, ar, scale, [hx, hy, hw, hh])) hits.push(A.describe(el));
        }
        if (Math.min(w, h) < minTouch) small.push(A.describe(el));
      });
    }
    return { brand: brand ? brand[0] : null, overflow: Math.round(overflow), hits: hits.slice(0, 5), hitCount: hits.length, small: small.length, smallSample: small.slice(0, 3) };
  }, [BRAND_RE.source, BRAND_ALLOWED.map((r) => [r.source, r.flags]), MIN_TOUCH_DP]);
  if (info.brand) out.push({ kind: 'brand', msg: 'brand name "' + info.brand + '" in visible chrome' });
  if (info.overflow > 1) out.push({ kind: 'overflow', msg: 'content is ' + info.overflow + ' dp wider than the window' });
  if (info.hitCount) out.push({ kind: 'hinge', msg: info.hitCount + ' interactive element(s) on or near the hinge, e.g. ' + info.hits.join('; ') });
  return { fails: out, warn: info.small ? [info.small + ' touch targets under ' + MIN_TOUCH_DP + ' dp, e.g. ' + info.smallSample.join('; ')] : [] };
}

async function applyPreset(page, presetSpec) {
  const [id, ...flags] = presetSpec.split(':');
  await page.locator('.fam-panel [data-preset="' + id + '"]').click();
  await page.locator('.fam-panel label.fam-panel__field', { hasText: 'Theme' }).locator('select').selectOption({ label: flags.includes('dark') ? 'Dark' : 'Light' });
  await page.locator('.fam-panel label.fam-panel__field', { hasText: 'Font scale' }).locator('select').selectOption({ label: flags.includes('fs2') ? '200 %' : '100 %' });
  await settle(page);
}

async function freshState(page) {
  await page.evaluate(() => { window.Fam.app.reset(); window.Fam.clock.pause(); });
  await settle(page);
}

async function main() {
  const checks = loadChecks();
  const ids = new Set();
  checks.forEach((c) => { if (ids.has(c.id)) throw new Error('duplicate check id ' + c.id); ids.add(c.id); });
  const missing = missingDecisions();
  if (missing.length) throw new Error('decisions cited by a check and not in docs/plan/07-decisions.md: ' + Array.from(new Set(missing)).join(', '));
  if (process.argv.includes('--emit-md')) { console.log('ACCEPTANCE.md lines:', emitMd(checks)); return; }
  if (process.argv.includes('--stories')) { writeStoriesSnapshot(); return; }
  if (process.argv.includes('--final')) { finalMerge(checks); return; }
  const presetOverride = arg('presets', null);
  const filter = arg('filter', null) ? new RegExp(arg('filter'), 'i') : null;
  const selected = checks.filter((c) => !filter || filter.test([c.id, c.area, (c.us || []).join(' '), (c.sc || []).join(' '), c.title].join(' ')));
  const shard = String(arg('shard', '')).match(/^(\d+)\/(\d+)$/);
  const inShard = (c, i) => !shard || i % Number(shard[2]) === Number(shard[1]) - 1;
  const plan = selected.filter((c, i) => inShard(c, i)).flatMap((c) => (presetOverride ? expandPresets(presetOverride.includes(',') ? presetOverride.split(',') : presetOverride) : expandPresets(c.presets)).map((p) => ({ c, p })));
  if (process.argv.includes('--list')) { plan.forEach(({ c, p }) => console.log(c.id, p, c.title)); console.log(selected.length, 'checks,', plan.length, 'runs'); return; }
  if (process.argv.includes('--coverage')) {
    const stories = loadStories();
    const covered = new Set(checks.flatMap((c) => c.us || []));
    const missing = Object.keys(stories).filter((u) => !covered.has(u));
    console.log('stories', Object.keys(stories).length, 'missing', missing.length, missing.join(' '));
    process.exitCode = missing.length ? 1 : 0;
    return;
  }

  try { os.setPriority(0, 10); } catch (e) { /* already niced */ }
  fs.mkdirSync(path.join(OUT, 'shots'), { recursive: true });
  const { chromium } = loadPlaywright();
  const browser = await chromium.launch({ headless: true, executablePath: process.env.CHROME_PATH || undefined });
  const context = await browser.newContext({ viewport: { width: 1920, height: 1200 }, deviceScaleFactor: 1 });
  const net = [];
  await context.route('**/*', (route) => { const u = route.request().url(); if (u.startsWith('file://') || u.startsWith('data:') || u.startsWith('blob:')) return route.continue(); net.push(u); return route.abort(); });
  await context.addInitScript(INIT_SCRIPT);
  const page = await context.newPage();
  const errors = [];
  page.on('pageerror', (e) => errors.push('pageerror: ' + e.message));
  const knownIcons = new Set();
  page.on('console', (m) => {
    if (m.type() !== 'error' || /favicon/.test(m.text())) return;
    // KNOWN DEFECT (proto-shell, Material icon map incomplete): counted once in the report, never per check
    if (/unknown icon/i.test(m.text())) { knownIcons.add(m.text().slice(0, 120)); return; }
    errors.push('console.error: ' + m.text().slice(0, 200));
  });
  const url = 'file://' + path.join(PROTO, 'index.html');
  const loadPage = async () => { await page.goto(url); await page.waitForFunction(() => window.Fam && window.Fam.booted === true, null, { timeout: 15000 }); };
  const results = [];
  const started = Date.now();
  const budgetMs = Number(arg('budget', DEFAULT_BUDGET_S)) * 1000;
  const skipped = [];
  let sincereload = 0;
  let aborted = false;
  try {
    await loadPage();
    for (const { c, p } of plan) {
      if (aborted) break;
      if (Date.now() - started > budgetMs) { skipped.push(c.id + ' ' + p); continue; }
      const t0 = Date.now();
      const res = { id: c.id, title: c.title, area: c.area, us: c.us || [], sc: c.sc || [], preset: p, owner: ownerOf(c.sc), status: 'pass', kind: null, error: null, step: null, shot: null, warn: [] };
      errors.length = 0; net.length = 0;
      try {
        if (sincereload >= RELOAD_EVERY) { await loadPage(); sincereload = 0; }
        sincereload += 1;
        await freshState(page);
        await applyPreset(page, p);
        const state = {};
        for (let i = 0; i < c.steps.length; i += 1) {
          res.step = i + 1;
          try { await withWatchdog(runStep(page, c.steps[i], state), STEP_WATCHDOG_MS, 'step hung'); } catch (e) { e.step = i; throw e; }
        }
        res.step = null;
        const inv = await invariants(page);
        res.warn = inv.warn;
        if (net.length) inv.fails.push({ kind: 'network', msg: 'network request(s): ' + net.slice(0, 3).join(', ') });
        // A check that provokes an error on purpose names it (`expects`, a RegExp): only those messages are left out.
        const unexpected = c.expects ? errors.filter((e) => !c.expects.test(e)) : errors;
        if (unexpected.length) inv.fails.push({ kind: 'pageerror', msg: unexpected.slice(0, 2).join(' | ') });
        if (inv.fails.length) { res.status = 'fail'; res.kind = inv.fails[0].kind; res.error = inv.fails.map((f) => f.kind + ': ' + f.msg).join(' || '); }
      } catch (e) {
        res.status = 'fail'; res.kind = 'step';
        const si = typeof e.step === 'number' ? e.step : res.step - 1;
        res.error = 'step ' + (si + 1) + ' [' + (c.steps[si] ? human(c.steps[si]) : '?') + ']: ' + String(e.message).split('\n')[0].slice(0, 420);
        if (errors.length) res.error += ' || ' + errors.slice(0, 1).join('');
      }
      if (res.status === 'fail') {
        const shot = path.join(OUT, 'shots', (c.id + '_' + p.replace(/:/g, '-')) + '.png');
        try { await page.screenshot({ path: shot }); res.shot = shot; } catch (e) { /* page may be gone */ }
        console.log('FAIL', c.id, p, '|', c.sc.join(','), '|', res.error.slice(0, 200));
      }
      res.ms = Date.now() - t0;
      results.push(res);
      if (arg('bail', false) && res.status === 'fail') aborted = true;
    }
  } finally {
    await browser.close();
  }
  if (skipped.length) console.log('BUDGET REACHED: not run (' + skipped.length + '): ' + skipped.slice(0, 5).join(', ') + ' ... rerun with --filter or --resume');
  if (knownIcons.size) { console.log('KNOWN DEFECT unknown icon (' + knownIcons.size + ' names):', Array.from(knownIcons).slice(0, 12).join(' | ')); fs.writeFileSync(path.join(OUT, 'known-icons-' + arg('tag', 'run') + '.txt'), Array.from(knownIcons).join('\n')); }
  writeReports(results, checks, selected, Date.now() - started, skipped);
}

function writeReports(results, checks, selected, ms, skipped) {
  const tag = arg('tag', 'run');
  const mods = {};
  results.forEach((r) => { const m = (mods[r.area] = mods[r.area] || { pass: 0, fail: 0 }); m[r.status] += 1; });
  const pass = results.filter((r) => r.status === 'pass').length;
  const meta = { date: new Date().toISOString(), checks: selected.length, runs: results.length, pass, fail: results.length - pass, ms, node: process.version };
  meta.notRun = skipped.length;
  fs.writeFileSync(path.join(OUT, 'report-' + tag + '.json'), JSON.stringify({ meta, modules: mods, results }, null, 1));
  const failing = results.filter((r) => r.status === 'fail');
  const byOwner = {};
  failing.forEach((r) => { (byOwner[r.owner] = byOwner[r.owner] || []).push(r); });
  const md = ['# Acceptance run ' + meta.date, '', '- Checks ' + meta.checks + ', runs ' + meta.runs + ', **pass ' + pass + ', fail ' + meta.fail + '**, ' + Math.round(ms / 1000) + ' s', '',
    '| Module | Pass | Fail |', '|---|---|---|'];
  Object.keys(mods).sort().forEach((m) => md.push('| ' + m + ' | ' + mods[m].pass + ' | ' + mods[m].fail + ' |'));
  md.push('', '## Failures by owner', '');
  Object.keys(byOwner).sort().forEach((o) => {
    md.push('### ' + o + ' (' + byOwner[o].length + ')', '');
    byOwner[o].forEach((r) => md.push('- `' + r.id + '` [' + r.preset + '] ' + r.sc.join(',') + ': ' + r.title + '. ' + r.error + (r.shot ? ' Screenshot: ' + r.shot : '')));
    md.push('');
  });
  fs.writeFileSync(path.join(OUT, 'report-' + tag + '.md'), md.join('\n'));
  mergeReports();
  console.log('runs', results.length, 'pass', pass, 'fail', meta.fail, 'modules', JSON.stringify(mods));
  console.log('report:', path.join(OUT, 'report.md'), '(merged of all tags)');
  process.exitCode = meta.fail ? 1 : 0;
}

main().catch((e) => { console.error(e); process.exitCode = 2; });
void OWNERS; void PRESET_SETS; void PRESET_NAMES;

// Merge every report-<tag>.json (newest run wins per check id and preset) into report.json and report.md.
function mergeReports() {
  const latest = new Map();
  fs.readdirSync(OUT).filter((f) => /^report-.*\.json$/.test(f)).map((f) => ({ f, t: fs.statSync(path.join(OUT, f)).mtimeMs })).sort((a, b) => a.t - b.t).forEach(({ f }) => {
    JSON.parse(fs.readFileSync(path.join(OUT, f), 'utf8')).results.forEach((r) => latest.set(r.id + '|' + r.preset, r));
  });
  // runs that are invalid by construction (a phone-only check run on a wide preset) are listed in residual-notes.json under ignorePresets
  const nf = path.join(OUT, 'residual-notes.json');
  const ign = fs.existsSync(nf) ? JSON.parse(fs.readFileSync(nf, 'utf8')) : {};
  const known = new Set(loadChecks().map((c) => c.id));
  const results = Array.from(latest.values()).filter((r) => known.has(r.id) && !((ign[r.id] || {}).ignorePresets || []).includes(r.preset));
  const mods = {};
  results.forEach((r) => { const m = (mods[r.area] = mods[r.area] || { pass: 0, fail: 0 }); m[r.status] += 1; });
  const pass = results.filter((r) => r.status === 'pass').length;
  const stories = {};
  results.forEach((r) => (r.us || []).forEach((u) => { const x = (stories[u] = stories[u] || { pass: 0, fail: 0 }); x[r.status] += 1; }));
  const storyPass = Object.keys(stories).filter((u) => stories[u].fail === 0).length;
  const failing = results.filter((r) => r.status === 'fail');
  const byOwner = {};
  failing.forEach((r) => { (byOwner[r.owner] = byOwner[r.owner] || []).push(r); });
  fs.writeFileSync(path.join(OUT, 'report.json'), JSON.stringify({ meta: { merged: new Date().toISOString(), runs: results.length, pass, fail: results.length - pass, storiesWithChecks: Object.keys(stories).length, storiesAllGreen: storyPass }, modules: mods, results }, null, 1));
  const md = ['# Acceptance (merged) ' + new Date().toISOString(), '', '- Runs ' + results.length + ': **pass ' + pass + ', fail ' + (results.length - pass) + '**. Stories with all their runs green: **' + storyPass + ' of ' + Object.keys(stories).length + '**.', '', '| Module | Pass | Fail |', '|---|---|---|'];
  Object.keys(mods).sort().forEach((m) => md.push('| ' + m + ' | ' + mods[m].pass + ' | ' + mods[m].fail + ' |'));
  md.push('', '## Failures by owner', '');
  Object.keys(byOwner).sort().forEach((o) => {
    md.push('### ' + o + ' (' + byOwner[o].length + ')', '');
    byOwner[o].forEach((r) => md.push('- `' + r.id + '` [' + r.preset + '] ' + r.sc.join(',') + ': ' + r.title + '. ' + r.error + (r.shot ? ' Screenshot: ' + r.shot : '')));
    md.push('');
  });
  fs.writeFileSync(path.join(OUT, 'report.md'), md.join('\n'));
}

// --final: regenerate ACCEPTANCE.md, merge every report-<tag>.json and append a per-check result table to ACCEPTANCE.md and
// report.md. Helper reports stay in the local scratch folder; they are never copied into the published checklist.
function finalMerge(checks) {
  emitMd(checks);
  mergeReports();
  const rep = JSON.parse(fs.readFileSync(path.join(OUT, 'report.json'), 'utf8'));
  const byId = {};
  rep.results.forEach((r) => { (byId[r.id] = byId[r.id] || []).push(r); });
  const rows = ['', '## Latest results (merged ' + new Date().toISOString() + ')', '',
    '- Runs: ' + rep.meta.runs + ', pass ' + rep.meta.pass + ', fail ' + rep.meta.fail + '. Stories all green: ' + rep.meta.storiesAllGreen + ' of ' + rep.meta.storiesWithChecks + ' with a run.',
    '- Checks with no run in any report: ' + checks.filter((c) => !byId[c.id]).length + ' (listed as not run below).', '',
    '| Check | Result | Presets run | First failure |', '|---|---|---|---|'];
  checks.forEach((c) => {
    const rs = byId[c.id] || [];
    const f = rs.find((r) => r.status === 'fail');
    rows.push('| ' + c.id + ' | ' + (!rs.length ? 'not run' : f ? 'FAIL' : 'pass') + ' | ' + rs.map((r) => r.preset).join(', ') + ' | ' + (f ? f.error.replace(/\|/g, '/').slice(0, 140) : '') + ' |');
  });
  // residual failures with owner, class (product defect, oracle drift, owner decision) and reason, from residual-notes.json
  const notesFile = path.join(OUT, 'residual-notes.json');
  const notes = fs.existsSync(notesFile) ? JSON.parse(fs.readFileSync(notesFile, 'utf8')) : {};
  const failing = {};
  rep.results.filter((r) => r.status === 'fail').forEach((r) => { (failing[r.id] = failing[r.id] || { r, presets: [] }).presets.push(r.preset); });
  const failingIds = Object.keys(failing).sort();
  const resid = ['', '## Residual failures (' + failingIds.length + ' checks)', ''];
  if (!failingIds.length) resid.push('None.');
  else resid.push('| Check | Presets | Owner | Class | Reason |', '|---|---|---|---|---|');
  failingIds.forEach((id) => {
    const f = failing[id]; const n = notes[id] || {};
    resid.push('| ' + id + ' | ' + f.presets.join(', ') + ' | ' + (n.owner || f.r.owner) + ' | ' + (n.class || 'unclassified') + ' | ' + String(n.reason || f.r.error).replace(/\|/g, '/').slice(0, 200) + ' |');
  });
  rows.push(...resid);
  fs.appendFileSync(path.join(PROTO, 'ACCEPTANCE.md'), rows.join('\n') + '\n');
  fs.appendFileSync(path.join(OUT, 'report.md'), '\n' + resid.join('\n') + '\n');
  console.log('final merge: runs', rep.meta.runs, 'pass', rep.meta.pass, 'fail', rep.meta.fail);
}
