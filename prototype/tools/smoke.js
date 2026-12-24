'use strict';
// Headless smoke test for the prototype. One browser, run it under `nice -n 10`.
//   NODE_PATH=<dir with playwright-core> nice -n 10 node tools/smoke.js [--quick] [--only SC-09,SC-15] [--out <dir>]
// MENU-ICON: every menu item, option row and settings row (SC-39, SC-65, SC-80) has an icon; menus are opened to check.
//        [--themes light,dark] [--fonts 100,200] [--force offline|empty|loading|error|...] [--lenient]   (default light, 100). Shots: <out>/<SC>/<preset>-<theme>-<font>.png
// Opens index.html from file://, boots, then for every registered screen x layout preset: navigates, records console
// errors and exceptions, asserts the screen rendered and is not a placeholder, saves a screenshot. Also checks that the
// DUP-CONTROL (same accessible name on two visible controls of one layer, rows and menus exempt) and CHROME-BUDGET
// (fixed chrome above and below the main scroller: compact list home 48 dp, sidebar header 84 dp (+32 with a status line),
// compact session app bar 48 dp) are gates too. The route survives preset switches and that no simulated or real timer leaks after a reset. Writes report.json.
const fs = require('fs');
const path = require('path');
const { chromium } = require('playwright-core');

const args = process.argv.slice(2);
const flag = (name) => args.indexOf(name) >= 0;
const opt = (name, dflt) => (args.indexOf(name) >= 0 ? args[args.indexOf(name) + 1] : dflt);
const ROOT = path.resolve(__dirname, '..');
const OUT = path.resolve(opt('--out', path.join(ROOT, '..', '.cache', '20261221_prototype', 'shots')));
const ONLY = opt('--only', '') ? opt('--only', '').split(',') : null;
const THEMES = opt('--themes', 'light').split(',');
const ONLY_PRESETS = opt('--presets', '') ? opt('--presets', '').split(',') : null;
const FONTS = opt('--fonts', '100').split(',').map((f) => Number(f) / 100);
const FORCE = opt('--force', 'auto');
const QUICK_PRESETS = ['phone', 'tablet-landscape'];
const SETTLE_MS = 120;

const SAMPLE = {
  sessionId: 's02', projectId: 'p-atlas-web', computerId: 'c-studio', cardId: 'k-perm-1', ownerId: 'p-atlas-web', section: undefined, q: 'rate',
};
const FILE_FOR = { 'SC-31': 'README.md', 'SC-32': 'src/app.ts', 'SC-33': 'data/users.csv', 'SC-36': 'bin/blob.bin', 'SC-63': 'index.html', 'SC-69': 'assets/logo.png', 'SC-70': 'dist/bundle.zip', 'SC-71': 'shared' };
// Seed text each file screen must show (content, not only presence).
// Files screens that must show real seed content: an offline, empty or not-found state fails them.
const FILE_STATE_SCREENS = ['SC-17', 'SC-29', 'SC-30', 'SC-31', 'SC-32', 'SC-33', 'SC-36', 'SC-62', 'SC-63', 'SC-69', 'SC-70', 'SC-71'];
const BAD_FILE_STATE = /not connected|need a connection|file not found|no files|couldn.t load/i;
const EXPECT = { 'SC-31': 'README', 'SC-32': 'main', 'SC-33': 'User 1', 'SC-36': '7F 45 4C 46', 'SC-63': 'index.html', 'SC-69': 'logo.png', 'SC-70': 'index.html', 'SC-62': 'login.test.ts', 'SC-98': 'review-changes', 'SC-86': 'Bookmarks', 'SC-99': 'Side question' };
// Card components are shown inside their session's chat; notification surfaces through the shade; SC-84 on a locked phone.
const VIA_SESSION = { 'SC-26': 's03', 'SC-28': 's16' };
const REDIRECTS = ['SC-10', 'SC-49', 'SC-50', 'SC-51'];
const SPECIAL = {
  'SC-27': { sessionId: 's04', cardId: 'k-plan-1' },
  'SC-24': { sessionId: 's02', cardId: 'k-perm-1' },
  'SC-17': { sessionId: 's01' }, 'SC-16': { sessionId: 's01' }, 'SC-15': { sessionId: 's01' },
  'SC-29': { ownerId: 'p-atlas-web' }, 'SC-30': { ownerId: 'p-atlas-web' },
  'SC-62': { projectId: 'p-atlas-web' }, 'SC-12': { projectId: 'p-atlas-web' },
  'SC-19': { sessionId: 's01' }, 'SC-20': { sessionIds: ['s01'] }, 'SC-58': { mode: 'kill', sessionIds: 's14' }, 'SC-54': { target: 'session', id: 's01' },
  'SC-55': { sessionId: 's06' }, 'SC-56': { sessionIds: 's10' }, 'SC-60': { sessionId: 's01' },
  'SC-98': { sessionId: 's01', runId: 'wf-s01-review-changes' },
  'SC-104': { sessionId: 's01' }, 'SC-105': { sessionId: 's01' }, 'SC-106': { sessionId: 's01' }, 'SC-107': { sessionId: 's01', command: 'autocompact' }, 'SC-108': { sessionId: 's05' },
  'SC-68': { computerId: 'c-build' }, 'SC-77': { computerId: 'c-studio', gapMs: 360000, offlineSinceTs: 0 }, 'SC-66': { computerId: 'c-travel' },
};

function b64(s) { return Buffer.from(s, 'utf8').toString('base64').replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, ''); }

async function main() {
  fs.mkdirSync(OUT, { recursive: true });
  const browser = await chromium.launch({ headless: true, executablePath: process.env.CHROME_PATH || undefined });
  const page = await browser.newPage({ viewport: { width: 1920, height: 1500 } });
  const errors = [];
  let current = 'boot';
  page.on('console', (m) => { if (m.type() === 'error') errors.push({ at: current, text: m.text().slice(0, 300) }); });
  page.on('pageerror', (e) => errors.push({ at: current, text: 'uncaught: ' + String(e.message).slice(0, 300) }));
  page.on('requestfailed', (r) => errors.push({ at: current, text: 'request failed: ' + r.url().slice(-120) }));
  await page.addInitScript(() => {
    const live = { intervals: new Set(), timeouts: new Set() };
    window.__timers = live;
    const si = window.setInterval; const ci = window.clearInterval; const st = window.setTimeout; const ct = window.clearTimeout;
    window.setInterval = function setIntervalPatched(fn, ms) { const id = si.apply(window, arguments); live.intervals.add(id); return id; };
    window.clearInterval = function clearIntervalPatched(id) { live.intervals.delete(id); return ci.call(window, id); };
    window.setTimeout = function setTimeoutPatched(fn, ms) {
      const id = st.call(window, function run() { live.timeouts.delete(id); fn.apply(this, arguments); }, ms);
      live.timeouts.add(id); return id;
    };
    window.clearTimeout = function clearTimeoutPatched(id) { live.timeouts.delete(id); return ct.call(window, id); };
  });
  await page.goto('file://' + path.join(ROOT, 'index.html'));
  await page.waitForFunction(() => window.Fam && window.Fam.booted === true, null, { timeout: 15000 });

  const report = { startedAt: new Date().toISOString(), boot: {}, presets: [], screens: [], nestedScroll: [], dupControl: [], chromeBudget: [], bannerCount: [], menuIcon: [], fabCount: [], hingeHits: [], leaks: {}, preserve: [], summary: {} };
  report.boot = { consoleErrors: errors.slice() };

  const presets = await page.evaluate(() => window.Fam.device.PRESETS.map((p) => p.id));
  const useful = ONLY_PRESETS ? presets.filter((p) => ONLY_PRESETS.indexOf(p) >= 0) : flag('--quick') ? presets.filter((p) => QUICK_PRESETS.indexOf(p) >= 0) : presets;
  const ids = await page.evaluate(() => window.Fam.screens.list().map((s) => ({ id: s.id, kind: s.kind, placeholder: s.placeholder, module: s.module })));
  const baseline = await page.evaluate(() => ({ subs: window.Fam.store.subscriberCount(), bus: window.Fam.bus.count() }));

  // 1. Every preset renders, and the route and store survive switching.
  await page.evaluate(() => { window.Fam.router.go('#/session/s01/chat'); window.Fam.store.set('ui.smokeProbe', 'kept'); });
  const hashBefore = await page.evaluate(() => window.Fam.router.current().hash);
  for (const p of presets) {
    current = 'preset ' + p;
    await page.evaluate((id) => window.Fam.device.setPreset(id), p);
    await page.waitForTimeout(SETTLE_MS);
    const info = await page.evaluate(() => {
      const L = window.Fam.layout.get();
      const app = document.getElementById('fam-app');
      const r = app.getBoundingClientRect();
      return { size: L.sizeClass, height: L.heightClass, posture: L.posture, nav: L.nav, listDetail: L.listDetail, w: L.width, h: L.height,
        hash: window.Fam.router.current().hash, probe: window.Fam.store.get('ui.smokeProbe'), shown: document.querySelectorAll('.fam-pane[data-shown="true"]').length, rendered: r.width > 0 && r.height > 0 };
    });
    fs.mkdirSync(path.join(OUT, '_presets'), { recursive: true });
    await page.screenshot({ path: path.join(OUT, '_presets', p + '-light-100.png') });
    report.presets.push(Object.assign({ preset: p }, info));
    report.preserve.push({ preset: p, routeKept: info.hash === hashBefore, storeKept: info.probe === 'kept' });
  }

  if (FORCE !== 'auto') await page.evaluate((f) => window.Fam.store.set('ui.forceState', f), FORCE);

  // 2. Every screen x preset.
  const targets = ids.filter((s) => !ONLY || ONLY.indexOf(s.id) >= 0);
  for (const s of targets) {
    for (const p of useful) for (const theme of THEMES) for (const font of FONTS) {
      current = s.id + ' @ ' + p + ' ' + theme + ' ' + font * 100;
      const before = errors.length;
      // Restore the seed first (the panel's Reset data path): an earlier screen may have changed connections, files or settings.
      await page.evaluate(({ id, theme, font }) => { window.Fam.app.reset(); window.Fam.device.setPreset(id); window.Fam.device.set({ theme, fontScale: font }); }, { id: p, theme, font });
      const params = Object.assign({}, SAMPLE, SPECIAL[s.id] || {});
      if (FILE_FOR[s.id]) params.pathB64 = b64(FILE_FOR[s.id]);
      const res = await page.evaluate(async ({ id, params, kind, redirect, VIA, force }) => {
        const Fam = window.Fam;
        const out = { mode: null, rendered: false, placeholder: false, textLength: 0, error: null };
        try {
          Fam.store.set('ui.forceState', force);
          Fam.ui.closeAll(); Fam.notify.closeShade(); Fam.notify.cancelAll(); Fam.device.setPhoneLocked(false); Fam.router.reset('inbox');
          if (window.__smokeBanner) { window.__smokeBanner.close(); window.__smokeBannerHost.remove(); window.__smokeBanner = null; }
          const def = Fam.screens.get(id);
          out.placeholder = Boolean(def.placeholder);
          if (id === 'SC-55' && Fam.lib.sessions && Fam.lib.sessions.actions && Fam.lib.sessions.actions.removeFromBackground) Fam.lib.sessions.actions.removeFromBackground('s06');
          const link = Fam.routes.link(id, params);
          if (redirect) {
            out.mode = 'redirect'; Fam.router.push(id, params);
            await new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r)));
            out.rendered = true; out.textLength = 1; return out;
          }
          if (id === 'SC-83') { out.mode = 'notify'; Fam.notify.post('SC-44', params); Fam.notify.openShade(); }
          else if (id === 'SC-84') { out.mode = 'notify'; Fam.notify.post('SC-44', params); Fam.device.setPhoneLocked(true); }
          else if (kind === 'pane' && link) {
            out.mode = 'route';
            Fam.router.go(link.split('?')[0] + (/mode=|[?&]q=/.test(link) ? '?' + link.split('?')[1].split('&').filter((x) => /^(mode|q)=/.test(x)).join('&') : ''));
          } else if (kind === 'pane') {
            out.mode = 'push'; Fam.router.push(id, params);
          } else if (kind === 'sheet' || kind === 'popover' || kind === 'overlay') {
            out.mode = 'overlay';
            const p = Object.assign({}, params);
            const bar = document.querySelector('.fam-screen[data-active="true"] .fam-appbar__actions button:last-child');
            p.anchor = bar || document.querySelector('.fam-row .fam-iconbtn') || document.getElementById('fam-app');
            Fam.ui.open(id, p);
          } else if (kind === 'banner') {
            out.mode = 'banner'; Fam.router.go('#/settings'); await new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r))); const host = document.createElement('div'); const pane = Array.from(document.querySelectorAll('.fam-screen[data-active="true"]')).find((n) => n.getClientRects().length > 0 && !n.closest('[hidden]')); (pane && (pane.querySelector('.fam-sb__notices') || pane.querySelector('.fam-subbar')) || document.getElementById('fam-app')).append(host); window.__smokeBannerHost = host; window.__smokeBanner = Fam.ui.mountBanner(id, params, host);
          } else if (kind === 'notification') {
            out.mode = 'notify'; Fam.notify.post(id, params); Fam.notify.openShade();
          } else if (VIA[id]) {
            out.mode = 'via'; Fam.router.go('#/session/' + VIA[id] + '/chat');
          } else { out.mode = 'component'; }
          await new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r)));
          const el = document.querySelector('[data-screen="' + id + '"]');
          out.rendered = Boolean(el) || out.mode === 'via' || out.mode === 'notify';
          out.textLength = el ? el.textContent.trim().length : 1;
        } catch (e) { out.error = String(e && e.message); }
        return out;
      }, { id: s.id, params, kind: s.kind, redirect: REDIRECTS.indexOf(s.id) >= 0, VIA: VIA_SESSION, force: FORCE });
      await page.waitForTimeout(SETTLE_MS);
      // --self-test-dup injects two same-named buttons to prove the DUP-CONTROL gate fires.
      if (flag('--self-test-dup')) await page.evaluate(() => { const host = document.querySelector('.fam-screen[data-active="true"] .fam-body') || document.getElementById('fam-app'); for (let i = 0; i < 2; i += 1) { const b = document.createElement('button'); b.setAttribute('aria-label', 'Self test control'); b.textContent = '+'; host.append(b); } });
      // --self-test-hinge injects a button across the hinge strip to prove the HINGE gate fires (folded presets only).
      if (flag('--self-test-hinge')) await page.evaluate(() => { if (!document.querySelector('.fam-hinge') || !window.Fam.layout.get().hinge) return; const b = document.createElement('button'); b.setAttribute('aria-label', 'Self test hinge'); b.textContent = 'x'; b.style.cssText = 'position:absolute;left:var(--fam-hinge-x,0);top:40px;width:var(--fam-hinge-w,16px);height:30px;z-index:99'; document.getElementById('fam-app').append(b); });
      // DUP-CONTROL and CHROME-BUDGET gates (see header comment).
      const gates = res.mode === 'component' || res.mode === 'notify' || res.mode === 'redirect' ? { dup: [], chrome: [], banners: [], fabs: [], hinge: [] } : await page.evaluate(() => {
        const scale = window.Fam.device.scale();
        const app = document.getElementById('fam-app');
        const visible = (n) => n.getClientRects().length > 0 && getComputedStyle(n).visibility !== 'hidden' && !n.closest('[hidden]');
        const top = window.Fam.ui.topOverlay && window.Fam.ui.topOverlay();
        const layer = top ? top.sheet : app;
        const norm = (t) => String(t || '').replace(/\s+/g, ' ').trim().toLowerCase();
        const nameOf = (n) => norm(n.getAttribute('aria-label') || n.getAttribute('title') || n.textContent);
        const controls = Array.from(layer.querySelectorAll('button, [role="button"], a[href], [role="menuitem"]')).filter((n) => visible(n)
          && !n.closest('li, [role="listitem"], [role="option"], [role="row"], .fam-menu, [role="menu"]')
          && (top || !n.closest('.fam-overlays')) && !n.closest('.fam-statusbar'));
        const groups = {};
        controls.forEach((n) => {
          const owner = (n.closest('[data-screen]') || {}).dataset ? n.closest('[data-screen]').dataset.screen : 'shell';
          const name = nameOf(n);
          if (name) { const k = 'name:' + name; (groups[k] = groups[k] || []).push(owner); }
        });
        const dup = Object.keys(groups).filter((k) => groups[k].length > 1).map((k) => ({ key: k, owners: Array.from(new Set(groups[k])), count: groups[k].length }));
        // Chrome budget: fixed height above and below the main scroller of each visible pane screen.
        const chrome = [];
        if (!top) {
          const lay = window.Fam.layout.get();
          document.querySelectorAll('.fam-screen[data-active="true"]').forEach((scr) => {
            if (!visible(scr) || scr.closest('.fam-dest[hidden]') || scr.closest('.fam-pane[data-shown="false"]') || scr.closest('[data-dest="setup"]')) return;
            const cands = Array.from(scr.querySelectorAll('*')).filter((n) => { const oy = getComputedStyle(n).overflowY; return (oy === 'auto' || oy === 'scroll') && n.clientHeight > 40; });
            const scroller = cands.sort((a, b) => b.clientHeight - a.clientHeight)[0] || scr.querySelector('.fam-body');
            if (!scroller) return;
            const sr = scr.getBoundingClientRect();
            const cr = scroller.getBoundingClientRect();
            const topH = Math.round((cr.top - sr.top) / scale);
            const bottomH = Math.round((sr.bottom - cr.bottom) / scale);
            const id = scr.dataset.screen;
            const mode = scr.dataset.sidebarMode || '';
            let budget = null; let kind = '';
            if (scr.dataset.slot === 'list') {
              if (mode === 'home' && lay.sizeClass === 'compact') { kind = 'compact list home'; budget = 48; }
              else if (mode === 'permanent' || mode === 'drawer' || mode === 'rail') { kind = 'sidebar header'; budget = 84 + (scr.querySelector('[data-status-line], .fam-sb__status') ? 32 : 0); }
            } else { kind = 'session app bar'; budget = 48; } // decision #66: 48 dp at every window size
            // One quiet banner line (at most 40 dp) directly under the bar is allowed on top of the bar budget (decision #60); a second line or a taller one still counts.
            const found = Array.from(scr.querySelectorAll('.fam-banner, [data-status-line]')).filter((n) => visible(n) && n.getBoundingClientRect().bottom <= cr.top + 1);
            const bannersAbove = found.filter((n) => !found.some((o) => o !== n && o.contains(n))); // outermost only
            const bannerH = bannersAbove.length === 1 && bannersAbove[0].getBoundingClientRect().height / scale <= 40 ? Math.round(bannersAbove[0].getBoundingClientRect().height / scale) : 0;
            const measured = (kind === 'compact list home' ? topH + bottomH : topH) - bannerH;
            if (lay.fontScale > 1) budget = null; // budgets are for 100 % text; larger text legitimately grows the bar
            chrome.push({ id, kind, top: topH, bottom: bottomH, measured, budget, fail: budget !== null && measured > budget });
          });
        }
        const banners = [];
        document.querySelectorAll('.fam-pane[data-shown="true"], .fam-sheet').forEach((pane) => {
          const n = Array.from(pane.querySelectorAll('.fam-banner')).filter((b) => visible(b)).length;
          if (n > 1) banners.push({ pane: pane.className.split(' ')[0] + ':' + (pane.dataset.slot || pane.dataset.screen || ''), count: n });
        });
        const fabs = Array.from(document.querySelectorAll('.fam-fab')).filter((f) => visible(f)).map((f) => (f.closest('[data-screen]') || { dataset: { screen: 'shell' } }).dataset.screen);
        // HINGE gate (CLAUDE.md 8): in a folded posture no visible text, control or icon box may intersect the hinge strip.
        const hinge = [];
        const hingeEl = document.querySelector('.fam-hinge');
        if (hingeEl && window.Fam.layout.get().hinge) {
          const hr = hingeEl.getBoundingClientRect();
          const leaves = Array.from(app.querySelectorAll('button, a, input, select, textarea, svg, img, p, h1, h2, h3, h4, label, li, span, code, pre'))
            .filter((n) => !n.closest('.fam-hinge, .fam-scrim, .fam-statusbar, .fam-device__chrome') && visible(n) && n.getBoundingClientRect().width > 0
              && (n.matches('button, a, input, select, textarea, svg, img') || (n.children.length === 0 && n.textContent.trim())));
          leaves.forEach((n) => {
            // Only what is really painted counts: clip the box by every scrolling or clipping ancestor first.
            let r = n.getBoundingClientRect();
            let box = { left: r.left, right: r.right, top: r.top, bottom: r.bottom };
            for (let a = n.parentElement; a && a !== document.body; a = a.parentElement) {
              const cs = getComputedStyle(a);
              if (cs.overflowX === 'visible' && cs.overflowY === 'visible') continue;
              const ar = a.getBoundingClientRect();
              box = { left: Math.max(box.left, ar.left), right: Math.min(box.right, ar.right), top: Math.max(box.top, ar.top), bottom: Math.min(box.bottom, ar.bottom) };
            }
            r = box;
            if (r.right > r.left && r.bottom > r.top && r.left < hr.right - 0.5 && r.right > hr.left + 0.5 && r.top < hr.bottom - 0.5 && r.bottom > hr.top + 0.5) {
              hinge.push((n.closest('[data-screen]') || { dataset: { screen: 'shell' } }).dataset.screen + ' <' + n.tagName.toLowerCase() + '> ' + (n.getAttribute('aria-label') || n.textContent || '').trim().slice(0, 30));
            }
          });
        }
        return { dup, chrome, banners, fabs, hinge: Array.from(new Set(hinge)).slice(0, 6) };
      });
      // MENU-ICON gate: every visible menu item, option row and settings row has an icon (opens the layer's menus to check them).
      const menuIcon = res.mode === 'component' || res.mode === 'notify' || res.mode === 'redirect' ? [] : await page.evaluate(async (id) => {
        const visible = (n) => n.getClientRects().length > 0 && getComputedStyle(n).visibility !== 'hidden' && !n.closest('[hidden]');
        const labelOf = (n) => (n.getAttribute('aria-label') || n.textContent).replace(/\s+/g, ' ').trim().slice(0, 40);
        const missing = [];
        const scan = (root, where) => {
          root.querySelectorAll('.fam-menu__item, .fam-menu__row').forEach((n) => { if (visible(n) && !n.querySelector('.fam-icon')) missing.push(where + ': menu item "' + labelOf(n) + '"'); });
          root.querySelectorAll('.fam-checkrow').forEach((n) => { if (visible(n) && !n.querySelector('.fam-icon')) missing.push(where + ': option row "' + labelOf(n) + '"'); });
        };
        const top = window.Fam.ui.topOverlay();
        const layer = top ? top.sheet : document.getElementById('fam-app');
        scan(layer, 'view');
        if (['SC-39', 'SC-65', 'SC-80'].indexOf(id) >= 0) {
          layer.querySelectorAll('[data-screen="' + id + '"] .fam-row').forEach((n) => { if (visible(n) && !n.querySelector('.fam-row__lead .fam-icon')) missing.push('settings row "' + labelOf(n) + '"'); });
        }
        if (!top) {
          const wanted = /more|options|actions|view|add to message|menu|filter|mode|model|effort|attach/i;
          const before = window.Fam.router.current().hash;
          const seen = new Set();
          const buttons = Array.from(layer.querySelectorAll('.fam-screen[data-active="true"] button, .fam-screen[data-active="true"] [role="button"]'))
            .filter((b) => visible(b) && wanted.test(b.getAttribute('aria-label') || '') && !b.closest('.fam-row, [role="listitem"]'));
          for (const b of buttons) {
            const label = b.getAttribute('aria-label');
            if (seen.has(label) || seen.size >= 5) continue;
            seen.add(label);
            b.click();
            await new Promise((r) => setTimeout(r, 140));
            const menu = document.querySelector('.fam-sheet');
            if (menu) { scan(menu, 'menu "' + label + '"'); window.Fam.ui.closeAll(); }
          }
          if (window.Fam.router.current().hash !== before) window.Fam.router.go(before); // a probed button may have navigated
        }
        return missing.slice(0, 8);
      }, s.id);
      menuIcon.forEach((m) => report.menuIcon.push({ screen: s.id, module: s.module, preset: p, item: m }));
      gates.chrome.filter((c) => c.fail).forEach((c) => report.chromeBudget.push(Object.assign({ screen: s.id, preset: p, theme, font }, c)));
      gates.banners.forEach((b) => report.bannerCount.push(Object.assign({ screen: s.id, preset: p }, b)));
      gates.hinge.forEach((what) => report.hingeHits.push({ screen: s.id, preset: p, what }));
      gates.fabs.forEach((owner) => report.fabCount.push({ screen: s.id, preset: p, owner }));
      gates.dup.forEach((d) => report.dupControl.push({ screen: s.id, preset: p, theme, font, key: d.key, owners: d.owners, count: d.count }));
      // Nested vertical scrollers in one layer (screen or sheet): an overflowing scroller inside a scroll container.
      const nested = res.mode === 'component' || res.mode === 'notify' || res.mode === 'redirect' ? [] : await page.evaluate((id) => {
        const roots = Array.from(document.querySelectorAll('[data-screen="' + id + '"]'));
        const isScroll = (n) => { const oy = getComputedStyle(n).overflowY; return oy === 'auto' || oy === 'scroll'; };
        const found = [];
        roots.forEach((root) => {
          root.querySelectorAll('*').forEach((n) => {
            if (n.tagName === 'TEXTAREA' || !isScroll(n) || n.scrollHeight <= n.clientHeight + 2) return;
            for (let a = n.parentElement; a && a !== root.parentElement; a = a.parentElement) {
              if (isScroll(a)) {
                found.push({ inner: n.tagName.toLowerCase() + '.' + String(n.className).split(' ').slice(0, 2).join('.'), outer: a.tagName.toLowerCase() + '.' + String(a.className).split(' ').slice(0, 2).join('.'), scrollHeight: n.scrollHeight, clientHeight: n.clientHeight });
                break;
              }
              if (a === root) break;
            }
          });
        });
        return found.slice(0, 5);
      }, s.id);
      if (nested.length) report.nestedScroll.push({ id: s.id, module: s.module, preset: p, theme, font, offenders: nested });
      fs.mkdirSync(path.join(OUT, s.id), { recursive: true });
      const shot = path.join(OUT, s.id, p + '-' + theme + '-' + Math.round(font * 100) + '.png');
      if (res.mode !== 'component') await page.screenshot({ path: shot });
      let contentOk = true;
      if (EXPECT[s.id] && res.rendered) {
        const text = await page.evaluate((id) => Array.from(document.querySelectorAll('[data-screen="' + id + '"]')).map((n) => n.textContent).join(' '), s.id);
        contentOk = text.indexOf(EXPECT[s.id]) >= 0;
        if (!contentOk) res.error = 'content check failed: expected "' + EXPECT[s.id] + '" (offline or file not found state?)';
      }
      if (FILE_STATE_SCREENS.includes(s.id) && res.rendered && !res.error) {
        const shown = await page.evaluate((id) => Array.from(document.querySelectorAll('[data-screen="' + id + '"]')).map((n) => n.textContent).join(' '), s.id);
        const bad = BAD_FILE_STATE.exec(shown);
        if (bad) res.error = 'files screen shows a blocked state ("' + bad[0] + '")';
      }
      const newErrors = errors.slice(before);
      const ok = !nested.length && !gates.dup.length && !gates.banners.length && !gates.fabs.length && !gates.hinge.length && !menuIcon.length && !gates.chrome.some((c) => c.fail) && (res.mode === 'component' || res.mode === 'notify' || (res.rendered && res.textLength > 0)) && !res.placeholder && !res.error && newErrors.length === 0;
      report.screens.push({ id: s.id, preset: p, theme, font, kind: s.kind, module: s.module, mode: res.mode, rendered: res.rendered, placeholder: res.placeholder, textLength: res.textLength, error: res.error, consoleErrors: newErrors, nested, ok });
    }
  }

  // 2b. Per-screen leak check at phone size: open and close each screen twice; the second cycle must not add store
  // subscriptions, bus listeners or simulated timers (the first cycle may create lazy global state).
  current = 'per-screen leaks';
  await page.evaluate(() => window.Fam.device.setPreset('phone'));
  report.screenLeaks = [];
  for (const s of targets) {
    if (s.placeholder || s.kind === 'component' || s.kind === 'notification' || s.kind === 'banner') continue;
    const params = Object.assign({}, SAMPLE, SPECIAL[s.id] || {});
    if (FILE_FOR[s.id]) params.pathB64 = b64(FILE_FOR[s.id]);
    const delta = await page.evaluate(async ({ id, params, kind }) => {
      const Fam = window.Fam;
      const count = () => ({ subs: Fam.store.subscriberCount(), bus: Fam.bus.count(), timers: Fam.clock.stats().pending });
      const cycle = async () => {
        Fam.ui.closeAll(); Fam.router.reset('inbox');
        const base = count();
        const link = Fam.routes.link(id, params);
        if (kind === 'pane') { if (link) Fam.router.go(link.split('?')[0] + (/mode=|[?&]q=/.test(link) ? '?' + link.split('?')[1].split('&').filter((x) => /^(mode|q)=/.test(x)).join('&') : '')); else Fam.router.push(id, params); }
        else Fam.ui.open(id, Object.assign({}, params, { anchor: document.getElementById('fam-app') }));
        await new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r)));
        Fam.ui.closeAll(); Fam.router.reset('inbox');
        const after = count();
        return { subs: after.subs - base.subs, bus: after.bus - base.bus, timers: after.timers - base.timers };
      };
      try { await cycle(); return await cycle(); } catch (e) { return { error: String(e && e.message) }; }
    }, { id: s.id, params, kind: s.kind });
    if (delta.error || delta.subs || delta.bus || delta.timers) report.screenLeaks.push(Object.assign({ id: s.id, module: s.module }, delta));
  }
  await page.evaluate(() => window.Fam.device.set({ theme: 'light', fontScale: 1 }));

  // 3. Leaks: dispose everything, pause, then count simulated and real timers and subscriptions.
  current = 'leak check';
  report.leaks = await page.evaluate(() => {
    const Fam = window.Fam;
    Fam.ui.closeAll(); Fam.scripts.stopAll(); Fam.router.disposeAll(); Fam.clock.pause();
    const stats = Fam.clock.stats();
    return {
      pendingSimTimers: stats.pending, realClockTimers: stats.realTimers,
      activeIntervals: window.__timers.intervals.size, activeTimeouts: window.__timers.timeouts.size,
      subscribers: Fam.store.subscriberCount(), busListeners: Fam.bus.count(),
    };
  });
  report.leaks.baseline = baseline;
  await page.evaluate(() => { window.Fam.clock.play(); window.Fam.app.reset(); window.Fam.clock.pause(); });
  report.leaks.afterReset = await page.evaluate(() => {
    const Fam = window.Fam;
    return { pendingSimTimers: Fam.clock.stats().pending, realClockTimers: Fam.clock.stats().realTimers, activeIntervals: window.__timers.intervals.size, subscribers: Fam.store.subscriberCount() };
  });

  const failed = report.screens.filter((r) => !r.ok && !r.placeholder);
  const placeholders = Array.from(new Set(report.screens.filter((r) => r.placeholder).map((r) => r.id)));
  report.summary = {
    bootConsoleErrors: report.boot.consoleErrors.length, presetsChecked: presets.length, screenCombos: report.screens.length, failed: failed.length,
    placeholders: placeholders.length, placeholderIds: placeholders, routeKeptAll: report.preserve.every((x) => x.routeKept && x.storeKept),
    leakFreeAfterPause: report.leaks.pendingSimTimers === 0 && report.leaks.realClockTimers === 0,
    leakFreeAfterReset: report.leaks.afterReset.realClockTimers === 0,
    fabCount: report.fabCount.length, hingeHits: report.hingeHits.length, menuIcon: report.menuIcon.length, bannerCount: report.bannerCount.length, dupControl: report.dupControl.length, chromeBudget: report.chromeBudget.length, screenLeaks: report.screenLeaks.length, nestedScrollScreens: Array.from(new Set(report.nestedScroll.map((n) => n.id))).length, totalConsoleErrors: errors.length,
  };
  fs.writeFileSync(path.join(OUT, 'report.json'), JSON.stringify(report, null, 2));
  console.log(JSON.stringify(report.summary, null, 2));
  const byId = {};
  failed.forEach((f) => { (byId[f.id] = byId[f.id] || []).push(f); });
  Object.keys(byId).sort().forEach((id) => {
    const f = byId[id][0];
    console.log(id + ' (' + f.module + '): ' + (f.error || (f.nested && f.nested.length ? 'nested scroll' : '') || (f.rendered ? 'gate failed (see DUP-CONTROL / CHROME-BUDGET)' : '') || (f.consoleErrors[0] && f.consoleErrors[0].text) || 'not rendered') + ' [' + byId[id].length + ' presets]');
  });
  const nestedById = {};
  report.nestedScroll.forEach((n) => { nestedById[n.id] = nestedById[n.id] || n; });
  Object.keys(nestedById).sort().forEach((id) => { const n = nestedById[id]; console.log('NESTED-SCROLL ' + id + ' (' + n.module + '): ' + n.offenders.map((o) => o.inner + ' inside ' + o.outer).join('; ')); });
  const dupSeen = new Set();
  report.dupControl.forEach((d) => { const k = d.preset + '|' + d.key + '|' + d.owners.join(','); if (dupSeen.has(k)) return; dupSeen.add(k); console.log('DUP-CONTROL ' + d.preset + ' [' + d.key + '] x' + d.count + ' in ' + d.owners.join(', ')); });
  const fabSeen = new Set();
  report.hingeHits.forEach((h) => console.log('HINGE ' + h.screen + ' ' + h.preset + ': ' + h.what));
  report.fabCount.forEach((f) => { if (fabSeen.has(f.owner)) return; fabSeen.add(f.owner); console.log('NO-FAB ' + f.owner + ': a floating action button is visible (the "+" lives in the header)'); });
  const iconSeen = new Set();
  report.menuIcon.forEach((m) => { const k = m.screen + '|' + m.item; if (iconSeen.has(k)) return; iconSeen.add(k); console.log('MENU-ICON ' + m.screen + ' (' + m.module + '): ' + m.item); });
  const bannerSeen = new Set();
  report.bannerCount.forEach((b) => { const k = b.screen + '|' + b.pane; if (bannerSeen.has(k)) return; bannerSeen.add(k); console.log('BANNER-COUNT ' + b.screen + ' ' + b.preset + ': ' + b.count + ' banners in ' + b.pane + ' (max 1 per pane)'); });
  const chromeSeen = new Set();
  report.chromeBudget.forEach((c) => { const k = c.id + '|' + c.preset; if (chromeSeen.has(k)) return; chromeSeen.add(k); console.log('CHROME-BUDGET ' + c.id + ' (' + c.kind + ') ' + c.preset + ': ' + c.measured + ' dp > ' + c.budget + ' (top ' + c.top + ', bottom ' + c.bottom + ')'); });
  report.screenLeaks.forEach((l) => console.log('LEAK ' + l.id + ' (' + l.module + '): ' + (l.error || 'subs ' + l.subs + ', bus ' + l.bus + ', sim timers ' + l.timers) + ' after reopen'));
  await browser.close();
  process.exit(failed.length || (errors.length && !flag('--lenient')) ? 1 : 0);
}

main().catch((e) => { console.error(e); process.exit(2); });
