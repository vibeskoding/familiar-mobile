'use strict';
// Parity batch B2 (2026-12-23): the familiar-vscode status icon matrix (US-195, DEC-165), the folder and git line under the session title
// (US-196, DEC-166) and the context pie (US-197, DEC-167). Each area has positive and negative runs. Step functions are serialised into
// the page: no closure over this file.
const { C, INBOX } = require('../c.js');

const chat = (t) => ['go', '#/session/{' + t + '}/chat'];
const MORE = ['tap', '=More actions'];
const THEMES = ['phone', 'phone:dark'];

// Probes: colour and contrast of what is drawn, the same oracle for icons, tags and the pie.
const PROBE = ['do', 'install the colour probe', () => {
  const rgba = (c) => {
    const srgb = /^color\(srgb ([\d.]+) ([\d.]+) ([\d.]+)(?: \/ ([\d.]+))?/.exec(c);
    if (srgb) return [srgb[1] * 255, srgb[2] * 255, srgb[3] * 255, srgb[4] === undefined ? 1 : Number(srgb[4])];
    const m = /rgba?\(([^)]+)\)/.exec(c);
    if (m) { const p = m[1].split(',').map(Number); return [p[0], p[1], p[2], p.length > 3 ? p[3] : 1]; }
    const hex = /^#([0-9a-f]{6})/i.exec(c.trim());
    return hex ? [0, 2, 4].map((i) => parseInt(hex[1].slice(i, i + 2), 16)).concat(1) : null;
  };
  const over = (top, under) => [0, 1, 2].map((i) => top[i] * top[3] + under[i] * (1 - top[3])).concat(1);
  // The colour behind an element: its own and its ancestors' backgrounds, composited from the page's background up.
  const behind = (el) => {
    const layers = [];
    for (let n = el; n; n = n.parentElement) { const c = rgba(getComputedStyle(n).backgroundColor); if (c && c[3] > 0) layers.push(c); if (c && c[3] === 1) break; }
    const base = rgba(getComputedStyle(document.getElementById('fam-app')).getPropertyValue('--fam-bg')) || [255, 255, 255, 1];
    return layers.reduceRight((under, top) => over(top, under), base);
  };
  const lum = (c) => [0, 1, 2].map((i) => c[i] / 255).map((v) => (v <= 0.03928 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4)).reduce((s, v, i) => s + v * [0.2126, 0.7152, 0.0722][i], 0);
  const ratio = (a, b) => { const [x, y] = [lum(a), lum(b)].sort((m, n) => n - m); return (x + 0.05) / (y + 0.05); };
  const hue = ([r, g, b]) => { const mx = Math.max(r, g, b); const d = mx - Math.min(r, g, b); if (!d) return null; const h = mx === r ? ((g - b) / d) % 6 : mx === g ? (b - r) / d + 2 : (r - g) / d + 4; return (h * 60 + 360) % 360; };
  const token = (name) => rgba(getComputedStyle(document.getElementById('fam-app')).getPropertyValue(name));
  const same = (a, b) => Boolean(a && b) && [0, 1, 2].every((i) => Math.abs(a[i] - b[i]) < 1.5);
  window.__st = { rgba, over, behind, ratio, hue, token, same };
}];

// The matrix of familiar-vscode docs/status-icons.md, written out here: the check does not ask the code under test for the expected name.
const BUILD_CELLS = ['do', 'draw every cell of the matrix in the pane', () => {
  const locations = ['root', 'inside', 'outside'];
  const forks = [false, true];
  const statuses = { idle: { kind: 'saved', state: 'saved' }, running: { kind: 'background', state: 'working', status: 'busy', hasProcess: true }, input: { kind: 'background', state: 'working', status: 'waiting', hasProcess: true },
    done: { kind: 'background', state: 'done' }, killed: { kind: 'background', state: 'stopped' }, archived: { kind: 'background', state: 'done' } };
  const cwd = { root: '/w', inside: '/w/a/b', outside: '/x' };
  const box = document.createElement('div');
  box.id = 'st-cells';
  box.style.cssText = 'display:flex;flex-wrap:wrap;gap:4px;width:200px';
  const cells = [];
  locations.forEach((location) => forks.forEach((fork) => Object.keys(statuses).forEach((status) => {
    const session = Object.assign({ cwd: cwd[location], forkedFrom: fork ? 'other' : undefined }, statuses[status]);
    const info = Fam.model.iconOf(session, ['/w'], { archived: status === 'archived' });
    const node = Fam.ui.statusMark(info, Fam.model.describeIcon(info, ''));
    box.append(node);
    cells.push({ location, fork, status, info, node, want: status === 'running' ? 'running' : location + (fork ? '-fork' : '') + '-' + status });
  })));
  document.querySelector('.fam-sidebar, [data-screen="SC-09"], .fam-pane').append(box);
  window.__cells = cells;
}];

module.exports = [
  // ---------------------------------------------------------------- the status matrix
  C('ST-1', 'chat', 'DEC-165: all 36 cells of the matrix (6 places and forks x 6 states) have their name, their status colour and a text label naming state, place and fork; running is one arc for every place (TP); light and dark', ['US-195'], ['SC-09'], THEMES, [
    INBOX, PROBE, BUILD_CELLS,
    ['assert', 'every cell has the matrix name and 31 names differ (one arc for running)', () => {
      const bad = window.__cells.filter((c) => c.node.dataset.icon !== c.want || c.info.name !== c.want).map((c) => c.want + ' got ' + c.node.dataset.icon);
      const names = new Set(window.__cells.map((c) => c.node.dataset.icon));
      return (window.__cells.length === 36 && !bad.length && names.size === 31) || JSON.stringify({ n: window.__cells.length, names: names.size, bad: bad.slice(0, 4) });
    }],
    ['assert', 'each cell is painted with the token of its status, and the six tokens are the matrix values of this theme', () => {
      const theme = document.getElementById('fam-app').dataset.theme;
      const want = theme === 'dark' ? { idle: '#8B6CF0', running: '#F27B21', input: '#EBC000', done: '#40A34D', killed: '#E24C4B', archived: '#8E8E8E' }
        : { idle: '#6A45D9', running: '#B85A00', input: '#8A6D00', done: '#1E7A32', killed: '#C62828', archived: '#6B6B6B' };
      const S = window.__st;
      const bad = window.__cells.filter((c) => !S.same(S.rgba(getComputedStyle(c.node).color), S.rgba(want[c.status])) || !S.same(S.token('--fam-status-' + c.status), S.rgba(want[c.status])));
      return !bad.length || bad.slice(0, 3).map((c) => c.want + ' ' + getComputedStyle(c.node).color).join();
    }],
    ['assert', 'every cell has role img and a label with the state word, the place and "forked" only for a fork', () => {
      const words = { idle: 'Idle', running: 'Working', input: 'Needs you', done: 'Done', killed: 'Stopped or failed', archived: 'Archived' };
      const place = { root: 'in the current project folder', inside: 'below the current project folder', outside: 'outside the current project folder' };
      const bad = window.__cells.filter((c) => {
        const name = c.node.getAttribute('aria-label') || '';
        return c.node.getAttribute('role') !== 'img' || name !== words[c.status] + ', ' + place[c.location] + (c.fork ? ', forked' : '') || c.node.title !== name;
      });
      return !bad.length || bad.slice(0, 3).map((c) => c.node.getAttribute('aria-label')).join(' | ');
    }],
    ['assert', 'the running cells all draw the same arc, whatever the place and the fork', () => {
      const shapes = new Set(window.__cells.filter((c) => c.status === 'running').map((c) => c.node.innerHTML));
      return (shapes.size === 1 && /fam-status__arc/.test(Array.from(shapes)[0])) || shapes.size;
    }]]),
  C('ST-2', 'chat', 'DEC-165: the shapes are the matrix shapes: disc, ring with its lower left half, hollow ring; a fork has a diagonal gap or two breaks (hit-tested on the SVG, TP and TN points)', ['US-195'], ['SC-09'], 'P', [
    INBOX, BUILD_CELLS,
    ['assert', 'each shape fills and strokes the right points and leaves the others empty', () => {
      const probe = (cell, x, y) => Array.from(cell.node.querySelectorAll('svg > *')).some((el) => {
        const p = new DOMPoint(x, y);
        return (el.getAttribute('fill') !== 'none' && el.isPointInFill(p)) || (el.getAttribute('stroke') && el.isPointInStroke(p));
      });
      // Points in the 16 box. centre; lower left and upper right of the diagonal; top of the ring; the ring at 310, 325 and 40 degrees.
      const at = (deg, r) => [8 + r * Math.sin((deg * Math.PI) / 180), 8 - r * Math.cos((deg * Math.PI) / 180)];
      const points = { centre: [8, 8], low: [6, 10], high: [10, 6], r40: at(40, 4.75), r310: at(310, 4.75), r325: at(325, 4.75), r225: at(225, 4.75), off: [1, 1] };
      const want = {
        root: { centre: 1, low: 1, high: 1, off: 0 }, 'root-fork': { centre: 0, low: 1, high: 1, off: 0 },
        inside: { low: 1, high: 0, r40: 1, r325: 1, r310: 1, off: 0 }, 'inside-fork': { low: 1, high: 0, r40: 1, r325: 0, off: 0 },
        outside: { centre: 0, low: 0, high: 0, r40: 1, r310: 1, r225: 1, off: 0 }, 'outside-fork': { centre: 0, low: 0, r40: 1, r310: 0, r225: 1, off: 0 },
      };
      const bad = [];
      window.__cells.filter((c) => c.status === 'done').forEach((c) => {
        const shape = c.location + (c.fork ? '-fork' : '');
        if (c.node.querySelector('svg').dataset.shape !== shape) bad.push(shape + ' tagged ' + c.node.querySelector('svg').dataset.shape);
        Object.entries(want[shape]).forEach(([name, on]) => { if (probe(c, ...points[name]) !== Boolean(on)) bad.push(shape + ' ' + name + ' should be ' + on); });
      });
      return !bad.length || bad.slice(0, 6).join('; ');
    }]]),
  C('ST-3', 'chat', 'DEC-165: every status colour is at least 3:1 against every surface it sits on, light and dark, and none is blue (TP); the oracle fails on a yellow on white and reads a blue as blue (TN)', ['US-195'], ['SC-09'], THEMES, [
    INBOX, PROBE,
    ['assert', 'six colours against background, sidebar, surface, raised surface and the selected row tint: 3:1 at least, the two text colours 4.5:1', () => {
      const S = window.__st;
      const tint = S.token('--fam-tint-accent') || [0, 95, 184, 0.08];
      const grounds = ['--fam-bg', '--fam-sidebar-bg', '--fam-surface', '--fam-surface-2'].map((n) => S.token(n));
      grounds.push(S.over(tint, S.token('--fam-sidebar-bg')));
      const bad = [];
      ['idle', 'running', 'input', 'done', 'killed', 'archived'].forEach((n) => grounds.forEach((g, i) => { const r = S.ratio(S.token('--fam-status-' + n), g); if (!(r >= 3)) bad.push(n + ' on ' + i + ' ' + r.toFixed(2)); }));
      ['input-text', 'running-text'].forEach((n) => grounds.forEach((g, i) => { const r = S.ratio(S.token('--fam-status-' + n), g); if (!(r >= 4.5)) bad.push(n + ' on ' + i + ' ' + r.toFixed(2)); }));
      return (grounds.every(Boolean) && !bad.length) || bad.join('; ');
    }],
    ['assert', 'every drawn icon is at least 3:1 against what is really behind it', () => {
      const S = window.__st;
      const marks = Array.from(document.querySelectorAll('#fam-app .fam-bullet[data-status]')).filter((e) => e.getBoundingClientRect().width > 0);
      const bad = marks.filter((e) => !(S.ratio(S.rgba(getComputedStyle(e).color), S.behind(e)) >= 3));
      return (marks.length >= 8 && !bad.length) || JSON.stringify({ n: marks.length, bad: bad.slice(0, 3).map((e) => e.getAttribute('aria-label')) });
    }],
    ['assert', 'no status colour is blue (hue 190 to 260): needs input is yellow', () => {
      const S = window.__st;
      const bad = ['idle', 'running', 'input', 'done', 'killed', 'archived'].filter((n) => { const h = S.hue(S.token('--fam-status-' + n)); return h !== null && h >= 190 && h <= 245; });
      const yellow = S.hue(S.token('--fam-status-input'));
      return (!bad.length && yellow >= 40 && yellow <= 60) || bad.join() + ' input hue ' + yellow;
    }],
    ['assert', 'negative control: yellow on white is under 3:1 and the old working blue reads as blue', () => {
      const S = window.__st;
      const r = S.ratio(S.rgba('#EBC000'), S.rgba('#FFFFFF'));
      const h = S.hue(S.rgba('#0063D3'));
      return (r < 3 && h >= 190 && h <= 245) || r + ' ' + h;
    }]]),
  C('ST-4', 'chat', 'DEC-165: the seeded sessions draw their cell in the list: place against the current project (root, inside, outside and a parent folder), a fork, a rewound original, an archived one and a waiting archived one', ['US-195'], ['SC-09'], 'N', [
    INBOX, ['tap', 'Archived'],
    ['assert', 'each row has the expected icon and its accessible name carries what the icon says', () => {
      const want = {
        'Fix flaky login test': ['running', 'in the current project folder'], 'Add rate limiter': ['outside-input', 'outside the current project folder'],
        'Migrate invoices table': ['root-input', 'in the current project folder'], 'Split auth module': ['inside-done', 'below the current project folder'],
        'Docs sweep': ['inside-done', 'below the current project folder'], 'Refactor parser': ['outside-killed', 'outside the current project folder'],
        'Try new router (fork)': ['root-fork-done', 'forked'], 'Try new router': ['root-archived', 'rewound'], 'Sketch onboarding copy': ['root-idle', 'saved'],
        'Logo experiments': ['root-archived', 'archived'], 'Waiting archived': ['root-input', 'needs you'], 'Workspace-wide lint': ['running', 'parent folder of the current project'],
      };
      const rows = Array.from(document.querySelectorAll('.fam-srow')).filter((e) => e.getBoundingClientRect().width > 0);
      const bad = [];
      Object.entries(want).forEach(([title, [icon, words]]) => {
        const row = rows.find((e) => e.querySelector('.fam-srow__title').textContent === title);
        if (!row) { bad.push('no row ' + title); return; }
        const mark = row.querySelector('.fam-bullet');
        const name = row.querySelector('.fam-srow__main').getAttribute('aria-label').toLowerCase();
        if (mark.dataset.icon !== icon) bad.push(title + ' icon ' + mark.dataset.icon);
        if (!name.includes(words)) bad.push(title + ' name: ' + name);
      });
      return !bad.length || bad.slice(0, 4).join('; ');
    }],
    ['assert', 'a chat panel session shows what its process does and says both, and no icon or name reads null or undefined (TN)', () => {
      const rows = Array.from(document.querySelectorAll('.fam-srow')).filter((e) => e.getBoundingClientRect().width > 0);
      const panel = rows.find((e) => e.querySelector('.fam-srow__title').textContent === 'Refactor in VS Code').querySelector('.fam-bullet');
      const names = Array.from(document.querySelectorAll('#fam-app .fam-bullet, #fam-app .fam-srow__main')).map((e) => e.getAttribute('aria-label'));
      return (panel.dataset.status === 'running' && /^Working, In Visual Studio Code, /.test(panel.getAttribute('aria-label')) && names.every((n) => n && !/null|undefined/.test(n))) || panel.getAttribute('aria-label');
    }],
    // The seeded mark is older than the session's last activity, which cleared it. Archiving it now holds.
    ['do', 'archive the waiting session', (Fam) => { Fam.store.update('store', (s) => Object.assign({}, s, { archived: Object.assign({}, s.archived, { s24: Fam.clock.now() }) })); }],
    ['assert', 'its icon turns archived grey, its name still says Needs you, and it stays listed under Needs you', () => {
      const row = Array.from(document.querySelectorAll('.fam-srow')).find((e) => e.getBoundingClientRect().width > 0 && e.querySelector('.fam-srow__title').textContent === 'Waiting archived');
      const mark = row && row.querySelector('.fam-bullet');
      const kind = row && row.closest('.fam-sb__section').dataset.kind; const name = mark && mark.getAttribute('aria-label');
      return (!!mark && mark.dataset.icon === 'root-archived' && kind === 'needs-you' && /^Archived, Needs you, /.test(name)) || kind + ' ' + name;
    }]]),
  C('ST-5', 'chat', 'DEC-165: the status rules exactly: idle, running, needs you, done, stopped, archived; fork and place boundaries (TP and TN)', ['US-195'], ['SC-09'], 'P', [
    INBOX,
    ['assert', 'statusOf, isForked and locationOf over a truth table', () => {
      const m = Fam.model; const bg = (o) => Object.assign({ kind: 'background' }, o); const live = (o) => Object.assign({ kind: 'saved', state: 'saved', hasProcess: true, pid: 7 }, o);
      const st = [
        [{ kind: 'saved', state: 'saved' }, {}, 'idle'], [{ kind: 'saved', state: 'interrupted' }, {}, 'idle'], [{ kind: 'saved', state: 'done', endState: 'done' }, {}, 'done'],
        [live({ status: 'busy' }), {}, 'running'], [live({ status: 'waiting' }), {}, 'input'], [live({ state: 'done', endState: 'failed' }), {}, 'idle'], [live({ state: 'done', endState: 'failed', status: 'idle' }), {}, 'killed'],
        [bg({ state: 'failed' }), {}, 'killed'], [bg({ state: 'stopped' }), {}, 'killed'], [bg({ state: 'working' }), {}, 'running'], [bg({ state: 'blocked' }), {}, 'input'],
        [{ kind: 'saved', state: 'rewound' }, {}, 'archived'], [bg({ state: 'done' }), { archived: true }, 'archived'], [bg({ state: 'working' }), { archived: true }, 'archived'],
        [bg({ status: 'waiting' }), { archived: true }, 'archived'], [null, {}, 'idle'],
        [{ kind: 'saved', hasProcess: true, pid: 7, status: 'busy', endState: 'waiting' }, {}, 'running'], [{ kind: 'saved', hasProcess: true, pid: 7, endState: 'waiting' }, {}, 'input'],
        [{ kind: 'saved', hasProcess: true, pid: 7, status: 'busy', rewoundTo: 'x' }, {}, 'archived'],
        [bg({ hasProcess: true, pid: 7 }), {}, 'idle'], [bg({ state: 'new-thing', pid: 7 }), {}, 'idle'], [bg({ state: 'new-thing', pid: 7, status: 'busy' }), {}, 'running'],
        [bg({ state: 'stopped', continued: true, rewoundTo: 'x' }), {}, 'archived'], [bg({ state: 'stopped', rewoundTo: 'x' }), {}, 'killed'],
      ];
      const bad = st.filter(([s, o, want]) => m.statusOf(s, o) !== want).map(([s, , want]) => want + ' for ' + JSON.stringify(s));
      const fork = [[{ forkedFrom: 's1' }, true], [{ forkedFrom: ['s1'] }, true], [{ copiedFrom: 's1' }, true], [{ forkedFrom: '' }, false], [{ forkedFrom: [] }, false], [{ rewoundTo: 's2' }, false], [{}, false], [null, false]];
      fork.forEach(([s, want]) => { if (m.isForked(s) !== want) bad.push('fork ' + JSON.stringify(s)); });
      const place = [['/w', ['/w'], 'root'], ['/w/', ['/w'], 'root'], ['/w/a', ['/w'], 'inside'], ['/w-old', ['/w'], 'outside'], ['/', ['/w'], 'outside'], ['/w', [], 'outside'], ['', ['/w'], 'outside'], ['/x', ['/w', '/x'], 'root']];
      place.forEach(([cwd, folders, want]) => { if (m.locationOf({ cwd }, folders) !== want) bad.push('place ' + cwd + ' in ' + folders); });
      return !bad.length || bad.slice(0, 4).join('; ');
    }]]),
  C('ST-6', 'chat', 'DEC-165: the same icon in every place a session status appears: header, Agents panel (main row and agents), Needs you section, waiting card; the arc stands still under reduced motion (TP) and turns otherwise (TN)', ['US-195'], ['SC-15', 'SC-85', 'SC-09'], ['tablet-landscape'], [
    chat('Add rate limiter'), PROBE,
    ['assert', 'header icon, Needs you section icon and the waiting card icon are the needs-you yellow', () => {
      const S = window.__st; const want = S.token('--fam-status-input');
      const head = document.querySelector('[data-screen="SC-15"] .chat05-bullet');
      const sec = document.querySelector('.fam-sb__section[data-kind="needs-you"] .fam-sb__secicon');
      const card = document.querySelector('[data-screen="SC-15"] .fam-card[data-status="pending"] .fam-card__icon');
      const got = [head, sec, card].map((e) => e && getComputedStyle(e).color);
      return (head.dataset.icon === 'outside-input' && got.every((c) => c && S.same(S.rgba(c), want))) || JSON.stringify(got);
    }],
    chat('Fix flaky login test'),
    ['assert', 'the header arc turns', () => { const arc = document.querySelector('[data-screen="SC-15"] .chat05-bullet .fam-status__arc'); return (!!arc && getComputedStyle(arc).animationName === 'fam-status-turn') || 'no turning arc'; }],
    ['tap', '/\\d+ agents?, \\d+ running/'],
    ['assert', 'the main row carries the session icon and every agent dot is a status icon with its own word', () => {
      const main = document.querySelector('.chat10-main .fam-bullet');
      const dots = Array.from(document.querySelectorAll('.chat10-row[data-agent] .chat10-dot'));
      const words = { running: 'running', finished: 'done', stopped: 'killed', failed: 'killed', queued: 'idle', unknown: 'archived' };
      const bad = dots.filter((d) => { const row = d.closest('.chat10-row'); return d.dataset.status !== words[row.dataset.status] || !d.getAttribute('aria-label'); });
      return (!!main && main.dataset.status === 'running' && dots.length > 3 && !bad.length) || JSON.stringify({ main: main && main.dataset.status, dots: dots.length, bad: bad.length });
    }],
    ['press', 'Escape'], ['do', 'reduced motion on', () => { document.documentElement.dataset.reducedMotion = 'true'; document.getElementById('fam-app').dataset.reducedMotion = 'true'; }],
    ['assert', 'the arc stands still', () => getComputedStyle(document.querySelector('[data-screen="SC-15"] .chat05-bullet .fam-status__arc')).animationName === 'none' || 'still turning']]),

  C('ST-7', 'chat', 'DEC-165: an agent dot draws the place and fork of its session and carries the full name (status, the agent word, place, forked) (TP)', ['US-195'], ['SC-85'], ['tablet-landscape'], [
    chat('Fix flaky login test'),
    ['do', 'the session is a fork outside the current project', (Fam) => { Fam.store.patchById('sessions', 's01', { cwd: '/home/dev/labs/kite-cli', forkedFrom: 's12' }); }],
    ['tap', '/\\d+ agents?, \\d+ running/'],
    ['assert', 'every agent dot is outside and forked, and its name says so', () => {
      const dots = Array.from(document.querySelectorAll('.chat10-row[data-agent] .chat10-dot'));
      const bad = dots.filter((d) => {
        const status = d.closest('.chat10-row').dataset.status;
        const want = { running: 'Working, Running', finished: 'Done', stopped: 'Stopped or failed, Stopped', failed: 'Stopped or failed, Failed' }[status];
        const shape = d.querySelector('svg').dataset.shape;
        return d.dataset.location !== 'outside' || d.dataset.fork !== 'true' || shape !== (status === 'running' ? 'running' : 'outside-fork')
          || d.getAttribute('aria-label') !== want + ', outside the current project folder, forked';
      });
      return (dots.length > 3 && !bad.length) || JSON.stringify({ n: dots.length, bad: bad.slice(0, 2).map((d) => d.getAttribute('aria-label') + ' ' + d.dataset.location) });
    }]]),
  C('ST-8', 'chat', 'DEC-165: with no current project the project screen draws the same outside shape as the list and the header, not a root one (TN)', ['US-195'], ['SC-11', 'SC-09'], 'P', [
    INBOX,
    ['do', 'the computer has no current project', (Fam) => { Fam.store.patchById('computers', 'c-studio', { currentProjectId: null }); }],
    ['go', '#/project/p-atlas-api'],
    ['assert', 'the project screen row is outside', () => {
      const row = Array.from(document.querySelectorAll('[data-screen="SC-11"] .fam-srow')).find((e) => e.querySelector('.fam-srow__title').textContent === 'Long investigation');
      const mark = row && row.querySelector('.fam-bullet');
      return (!!mark && mark.dataset.location === 'outside') || (mark ? mark.dataset.icon : 'no row');
    }]]),

  // ---------------------------------------------------------------- the folder and git line
  C('HD-1', 'chat', 'DEC-166: the line under the title has folder, "wtree", branch, the diff and the pull request in this order, each with a text name; Details lists worktree, branch and pull request (TP)', ['US-196'], ['SC-15'], ['tablet-landscape'], [
    chat('Split auth module'),
    ['do', 'the session edits one file', (Fam) => { Fam.lib.chat.turns.append('s21', { type: 'tool', tool: 'Edit', input: { path: 'src/auth.ts', oldText: 'a', newText: 'b\nc' }, status: 'ok' }); }], ['adv', 300],
    ['assert', 'five tags in order with their names', () => {
      const line = document.querySelector('[data-screen="SC-15"] .chat05-head');
      const tags = Array.from(line.children);
      const kinds = tags.map((t) => /chat05-tag--(\w+)/.exec(t.className)[1]).join();
      const names = tags.map((t) => (t.querySelector('button') ? t.querySelector('button').getAttribute('aria-label') : t.querySelector('.fam-sr-only').textContent));
      const want = ['Folder /home/dev/work/atlas-web/.worktrees/split-auth', 'Git worktree split-auth', 'Branch feat/split-auth', '2 lines added, 1 line removed. Open changes', 'Pull request #51, draft'];
      return (line.getAttribute('aria-label') === 'Folder and git' && kinds === 'dir,tree,branch,diff,pr' && JSON.stringify(names) === JSON.stringify(want)) || kinds + ' ' + JSON.stringify(names);
    }],
    ['see', 'split-auth'], ['see', 'wtree'], ['see', 'feat/split-auth'], ['see', '#51'],
    ['assert', 'the diff opens Changes', () => { document.querySelector('[data-screen="SC-15"] .chat05-head button').click(); return true; }], ['adv', 400], ['see', 'Session edits'],
    MORE, ['tap', 'Details'], ['see', 'Worktree'], ['see', 'Pull request'], ['see', '#51 · draft']]),
  C('HD-2', 'chat', 'DEC-166: each of the seven pull request statuses has its own glyph, colour token and words, 3:1 against the bar, light and dark (TP); an unknown status or a bad number draws no tag (TN)', ['US-196'], ['SC-15'], THEMES, [
    chat('Add rate limiter'), PROBE,
    ['assert', 'seven statuses: seven glyphs, the token colour, the words, contrast', (Fam) => {
      const S = window.__st;
      const tokens = { open: 'done', draft: 'archived', review: 'input', approved: 'done', changes: 'killed', merged: 'idle', closed: 'killed' };
      const words = { open: 'open', draft: 'draft', review: 'review required', approved: 'approved', changes: 'changes requested', merged: 'merged', closed: 'closed' };
      const glyphs = new Set(); const bad = [];
      Object.keys(tokens).forEach((status) => {
        Fam.store.patchById('projects', 'p-atlas-api', { pr: { number: 7, status } });
        const tag = document.querySelector('[data-screen="SC-15"] .chat05-tag--pr');
        if (!tag) { bad.push('no tag ' + status); return; }
        const icon = tag.querySelector('.fam-icon');
        const colour = S.rgba(getComputedStyle(icon).color);
        glyphs.add(icon.dataset.icon);
        if (tag.dataset.state !== status || tag.querySelector('.fam-sr-only').textContent !== 'Pull request #7, ' + words[status]) bad.push(status + ' name');
        if (!S.same(colour, S.token('--fam-status-' + tokens[status]))) bad.push(status + ' colour');
        if (!(S.ratio(colour, S.behind(icon)) >= 3)) bad.push(status + ' contrast ' + S.ratio(colour, S.behind(icon)).toFixed(2));
      });
      const known = Array.from(glyphs).every((g) => Fam.icons.has(g));
      return (!bad.length && glyphs.size === 7 && known) || JSON.stringify({ glyphs: glyphs.size, bad });
    }],
    ['assert', 'the folder, worktree and branch glyph colours are 3:1 too', () => {
      const S = window.__st;
      const bad = Array.from(document.querySelectorAll('[data-screen="SC-15"] .chat05-tag > .fam-icon')).filter((i) => !(S.ratio(S.rgba(getComputedStyle(i).color), S.behind(i)) >= 3));
      return !bad.length || bad.length;
    }],
    ['assert', 'an unknown status, a zero, a text number and no pull request draw no tag and no "null"', (Fam) => {
      const cases = [{ number: 7, status: 'weird' }, { number: 0, status: 'open' }, { number: '7', status: 'open' }, { status: 'open' }, { number: 7, status: 'constructor' }, null];
      const shown = cases.filter((pr) => { Fam.store.patchById('projects', 'p-atlas-api', { pr }); return document.querySelector('[data-screen="SC-15"] .chat05-tag--pr'); });
      const text = document.querySelector('[data-screen="SC-15"] .chat05-head').textContent;
      return (!shown.length && !/null|undefined/.test(text)) || JSON.stringify(shown) + ' ' + text;
    }]]),
  C('HD-3', 'chat', 'DEC-166 negative: a folder that is not a repository, or has no known branch, shows the folder and the diff only, even with a pull request on record (TN); branch names with hidden characters are made visible', ['US-196'], ['SC-15'], 'N', [
    chat('Add rate limiter'),
    ['do', 'not a repository', (Fam) => { Fam.store.patchById('projects', 'p-atlas-api', { git: false }); }],
    ['assert', 'folder only, besides the diff', () => { const l = document.querySelector('[data-screen="SC-15"] .chat05-head'); const k = Array.from(l.children).map((t) => /chat05-tag--(\w+)/.exec(t.className)[1]).filter((x) => x !== 'diff').join(); return (k === 'dir' && !/null|undefined/.test(l.textContent)) || k; }],
    ['do', 'a repository with no branch', (Fam) => { Fam.store.patchById('projects', 'p-atlas-api', { git: true, branch: null }); }],
    ['assert', 'still the folder only', () => !document.querySelector('[data-screen="SC-15"] .chat05-tag--branch, [data-screen="SC-15"] .chat05-tag--pr, [data-screen="SC-15"] .chat05-tag--tree') || 'a git tag shows'],
    ['do', 'a branch with a bidi override', (Fam) => { Fam.store.patchById('projects', 'p-atlas-api', { branch: 'fix/‮abc' }); }],
    ['assert', 'the override is visible text', () => { const t = document.querySelector('[data-screen="SC-15"] .chat05-tag--branch').textContent; return (!t.includes('‮') && /202E/.test(t)) || JSON.stringify(t); }]]),
  C('HD-4', 'chat', 'DEC-166: the narrow line drops the pull request first, then "wtree", then the branch keeps its glyph; the folder is cut and the diff always stays; the bar stays 48 dp (TP and TN)', ['US-196'], ['SC-15'], ['phone', 'phone-land'], [
    chat('Split auth module'),
    ['do', 'the session edits one file', (Fam) => { Fam.lib.chat.turns.append('s21', { type: 'tool', tool: 'Edit', input: { path: 'src/auth.ts', oldText: 'a', newText: 'b' }, status: 'ok' }); }], ['adv', 300],
    ['assert', 'from 460 px down to 90 px: a monotonic drop order and the diff in every state', (Fam) => {
      const line = document.querySelector('[data-screen="SC-15"] .chat05-head');
      const shown = (sel) => { const e = line.querySelector(sel); return !!e && e.getBoundingClientRect().width > 0; };
      const seen = [];
      for (let w = 460; w >= 90; w -= 5) {
        line.style.flex = '0 0 ' + w + 'px'; line.style.width = w + 'px';
        Fam.lib.chat.layoutHead(line);
        seen.push({ w, pr: shown('.chat05-tag--pr'), tree: shown('.chat05-tag--tree'), text: shown('.chat05-tag--branch .chat05-tag__text'), branch: shown('.chat05-tag--branch'), diff: shown('.chat05-tag--diff') });
      }
      line.style.flex = ''; line.style.width = ''; Fam.lib.chat.layoutHead(line);
      const bad = seen.filter((s) => !s.diff || !s.branch || (s.pr && !s.tree) || (!s.text && (s.pr || s.tree)));
      const full = seen[0]; const prFirst = seen.some((s) => !s.pr && s.tree); const both = seen.some((s) => !s.pr && !s.tree && s.text); const glyph = seen.some((s) => !s.text);
      return (!bad.length && full.pr && full.tree && full.text && prFirst && both && glyph) || JSON.stringify({ full, prFirst, both, glyph, bad: bad.slice(0, 3) });
    }],
    ['assert', 'the line fits the bar, the diff is inside it and the bar is not taller', () => {
      const bar = document.querySelector('[data-screen="SC-15"] .fam-appbar'); const line = bar.querySelector('.chat05-head'); const diff = line.querySelector('.chat05-pill');
      const scale = Fam.device.scale() || 1; const h = Math.round(bar.getBoundingClientRect().height / scale);
      const want = Fam.layout.get().heightClass === 'compact' ? 40 : 48;
      return (h === want && diff.getBoundingClientRect().right <= line.getBoundingClientRect().right + 1 && line.getBoundingClientRect().bottom <= bar.getBoundingClientRect().bottom + 1) || JSON.stringify({ h, want });
    }]]),
  C('HD-7', 'chat', 'DEC-166: the hit area of the diff is not overflow: at 130 % text a line that fits keeps every tag (TP); narrowing still drops them (TN)', ['US-196'], ['SC-15'], ['phone'], [
    ['font', 1.3], chat('Fix flaky login test'), ['adv', 300],
    ['assert', 'folder, branch and diff fit, so the branch keeps its name', () => {
      const line = document.querySelector('[data-screen="SC-15"] .chat05-head');
      const gap = parseFloat(getComputedStyle(line).columnGap);
      const items = Array.from(line.children);
      const used = items.reduce((n, li) => n + li.offsetWidth, 0) + gap * (items.length - 1);
      const text = line.querySelector('.chat05-tag--branch .chat05-tag__text');
      return (text.offsetWidth > 0 && !('glyph' in line.dataset) && used <= line.clientWidth) || JSON.stringify({ used, width: line.clientWidth, data: Object.keys(line.dataset) });
    }],
    ['assert', 'a line too narrow for them still gives up the branch name', (Fam) => {
      const line = document.querySelector('[data-screen="SC-15"] .chat05-head');
      line.style.flex = '0 0 90px'; line.style.width = '90px'; Fam.lib.chat.layoutHead(line);
      const dropped = 'glyph' in line.dataset;
      line.style.flex = ''; line.style.width = ''; Fam.lib.chat.layoutHead(line);
      return dropped || 'kept at 90 px';
    }]]),
  C('HD-5', 'chat', 'DEC-166: the right group sits in the bar and its ⋮ menu (Decisions, Bookmarks, Approval history, New session here) within the icon budget; no context figure in the header (TN)', ['US-196'], ['SC-15', 'SC-102', 'SC-14'], 'N', [
    chat('Fix flaky login test'),
    ['assert', 'two icon buttons on compact, four from 600 dp (Chat history, US-214), no pill among them and no percent in the bar', () => {
      const bar = document.querySelector('[data-screen="SC-15"] .fam-appbar');
      const n = Array.from(bar.querySelectorAll('.fam-appbar__actions button')).filter((b) => b.getBoundingClientRect().width > 0).length;
      const want = Fam.layout.get().sizeClass === 'compact' ? 2 : 4;
      return (n === want && !bar.querySelector('.fam-appbar__actions .chat05-pill') && !/%|context/i.test(bar.textContent)) || n + ' ' + bar.textContent;
    }],
    MORE, ['see', 'Decisions'], ['see', 'Bookmarks'], ['see', 'Approval history'], ['see', 'New session here'], ['tap', 'Decisions'], ['see', 'No decisions yet'], ['press', 'Escape'],
    MORE, ['tap', 'New session here'],
    ['assert', 'the new session screen opens for this project', () => /\/new-session|session\/new|SC-14/.test(location.hash) || !!document.querySelector('[data-screen="SC-14"]') || location.hash]]),
  C('HD-6', 'chat', 'DEC-166: at 200 % text the line is hidden like the subtitle; the Changes row carries the counts and Details the branch (TP); the terminal view draws the diff as text, not a button (icon budget)', ['US-196'], ['SC-15', 'SC-16'], ['phone:fs2'], [
    chat('Fix flaky login test'),
    ['assert', 'the line is not shown', () => { const l = document.querySelector('[data-screen="SC-15"] .chat05-head'); return (!!l && l.getBoundingClientRect().width === 0) || 'shown'; }],
    MORE, ['see', 'Changes +1 −1'], ['tap', 'Details'], ['see', 'Branch'], ['see', 'main'], ['press', 'Escape'],
    ['preset', 'phone'], ['go', '#/session/{Fix flaky login test}/terminal'], ['adv', 1500],
    ['assert', 'the diff is text in the terminal view, with its words for a screen reader', () => {
      const scr = Array.from(document.querySelectorAll('[data-screen="SC-16"]')).find((e) => e.getBoundingClientRect().width > 0);
      const tag = scr.querySelector('.chat05-tag--diff');
      return (!!tag && !tag.querySelector('button') && /1 added, 1 removed/.test(tag.querySelector('.fam-sr-only').textContent)) || (tag ? tag.innerHTML : 'no diff tag');
    }]]),

  // ---------------------------------------------------------------- the context pie
  C('CR-1', 'chat', 'DEC-167: the pie at 0, 1, 79, 80, 94, 95 and 100 %: shown at every level, wedge 4 to 96 % between empty and full, purple below 80, orange from 80, red from 95, 2 px ring, wedge at 40 %, 3:1 against the composer; light and dark (TP, TN)', ['US-197'], ['SC-15'], THEMES, [
    chat('Update README badges'), PROBE,
    ['assert', 'the boundary table', (Fam) => {
      const S = window.__st; const bad = [];
      const table = [[0, 0, 'ok'], [1, 4, 'ok'], [79, 79, 'ok'], [80, 80, 'warn'], [94, 94, 'warn'], [95, 95, 'danger'], [100, 100, 'danger']];
      const tone = { ok: '--fam-status-idle', warn: '--fam-status-running', danger: '--fam-status-killed' };
      table.forEach(([pct, drawn, want]) => {
        Fam.lib.chat.context.set('s05', pct * 10000);
        const btn = document.querySelector('[data-screen="SC-15"] .chat02-btn--ring');
        const svg = btn.querySelector('.chat13-ring'); const track = svg.querySelector('.chat13-ring__track'); const wedge = svg.querySelector('.chat13-ring__fill');
        const stroke = S.rgba(getComputedStyle(track).stroke);
        const say = (m) => bad.push(pct + ' ' + m);
        if (btn.getAttribute('aria-label') !== 'Context ' + pct + ' % used') say('name ' + btn.getAttribute('aria-label'));
        if (svg.getBoundingClientRect().width < 15 && btn.getBoundingClientRect().width > 0) say('not shown');
        if (svg.dataset.tone !== want) say('tone ' + svg.dataset.tone);
        if (!S.same(stroke, S.token(tone[want])) || !S.same(S.rgba(getComputedStyle(wedge).stroke), stroke)) say('colour ' + getComputedStyle(track).stroke);
        if (getComputedStyle(track).strokeWidth !== '2px' || getComputedStyle(wedge).strokeOpacity !== '0.4') say('ring width or wedge opacity');
        if (Number(wedge.getAttribute('stroke-dashoffset')) !== 100 - drawn) say('offset ' + wedge.getAttribute('stroke-dashoffset'));
        if ((getComputedStyle(wedge).visibility === 'hidden') !== (pct === 0)) say('wedge visibility');
        if ((wedge.getAttribute('stroke-dasharray') === 'none') !== (pct === 100)) say('dash');
        if (!(S.ratio(stroke, S.behind(svg)) >= 3)) say('contrast ' + S.ratio(stroke, S.behind(svg)).toFixed(2));
      });
      return !bad.length || bad.join('; ');
    }],
    ['assert', 'between the whole percents the wedge still tells empty and full apart', (Fam) => {
      const p = Fam.lib.chat.context.pieShare; const got = [p(0), p(0.004), p(0.04), p(0.5), p(0.96), p(0.996), p(1), p(-1), p(2)].map((v) => Math.round(v * 10) / 10);
      return JSON.stringify(got) === JSON.stringify([0, 4, 4, 50, 96, 96, 100, 0, 100]) || JSON.stringify(got);
    }]]),
];
