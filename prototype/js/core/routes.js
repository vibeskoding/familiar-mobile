(function (Fam) {
  'use strict';
  // Central route table. Authoritative for the slot and destination of every routable screen.
  const ROOT = { inbox: 'SC-09', setup: 'SC-01' };
  const SLOT = {
    'SC-01': 'list', 'SC-09': 'list',
    'SC-16': 'support', 'SC-17': 'support', 'SC-24': 'support', 'SC-27': 'support',
    'SC-60': 'support', 'SC-61': 'support', 'SC-62': 'support', 'SC-85': 'support',
  };
  const FULL = new Set(['SC-01', 'SC-02', 'SC-04']);
  const FILE_MODE = { preview: 'SC-31', edit: 'SC-32', grid: 'SC-33', hex: 'SC-36', html: 'SC-63' };
  const ONBOARDING = { welcome: [], add: ['SC-02'], key: ['SC-02', 'SC-04'], check: ['SC-07'] };

  const slotOf = (screen) => SLOT[screen] || 'detail';
  const el = (screen, params) => ({ screen, params: params || {}, slot: slotOf(screen) });
  const only = (keys, p) => keys.reduce((o, k) => { if (p[k] !== undefined) o[k] = p[k]; return o; }, {});

  function sessionChain(p, ...more) {
    const base = el('SC-15', only(['sessionId'], p));
    return [base].concat(more.map((s) => el(s, only(['sessionId', 'cardId'], p))));
  }

  function fileChain(p, q) {
    const isSession = (Fam.store.get('sessions') || []).some((s) => s.id === p.ownerId);
    const screen = FILE_MODE[q.mode || 'preview'] || FILE_MODE.preview;
    const params = { ownerId: p.ownerId, pathB64: p.pathB64 };
    if (q.line !== undefined) params.line = q.line;
    if (q.readonly !== undefined) params.readonly = q.readonly;
    if (isSession) return { dest: 'inbox', chain: [el('SC-15', { sessionId: p.ownerId }), { screen, params, slot: 'support' }] };
    return { dest: 'inbox', chain: [el('SC-11', { projectId: p.ownerId }), { screen, params, slot: 'detail' }] };
  }

  const ROUTES = [
    { pattern: 'inbox', dest: 'inbox', targets: ['SC-09'], chain: () => [], ui: () => ({ filter: 'all', computer: 'all', query: '' }) },
    { pattern: 'inbox/:sessionId', dest: 'inbox', targets: [], chain: (p) => sessionChain(p) },
    { pattern: 'session/:sessionId/chat', dest: 'inbox', targets: ['SC-15'], chain: (p) => sessionChain(p) },
    { pattern: 'session/:sessionId/terminal', dest: 'inbox', targets: ['SC-16'], chain: (p) => sessionChain(p, 'SC-16') },
    { pattern: 'session/:sessionId/files', dest: 'inbox', targets: ['SC-17'], chain: (p) => sessionChain(p, 'SC-17') },
    { pattern: 'session/:sessionId/card/:cardId', dest: 'inbox', targets: ['SC-24'], chain: (p) => sessionChain(p, 'SC-24') },
    { pattern: 'session/:sessionId/plan/:cardId', dest: 'inbox', targets: ['SC-27'], chain: (p) => sessionChain(p, 'SC-27') },
    { pattern: 'session/:sessionId/output', dest: 'inbox', targets: ['SC-60'], chain: (p) => sessionChain(p, 'SC-60') },
    { pattern: 'session/:sessionId/approvals', dest: 'inbox', targets: ['SC-61'], chain: (p) => sessionChain(p, 'SC-61') },
    { pattern: 'session/:sessionId/changes', dest: 'inbox', targets: [], chain: (p) => sessionChain(p, 'SC-62') },
    { pattern: 'changes/:projectId', dest: 'inbox', targets: ['SC-62'], chain: (p) => [el('SC-11', only(['projectId'], p)), el('SC-62', only(['projectId'], p))] },
    { pattern: 'projects', dest: 'inbox', targets: ['SC-10'], chain: () => [], ui: () => ({ groupBy: 'project' }) },
    { pattern: 'project/:projectId', dest: 'inbox', targets: ['SC-11'], chain: (p) => [el('SC-11', p)] },
    { pattern: 'project/:projectId/new', dest: 'inbox', targets: ['SC-14'], chain: (p) => [el('SC-11', p), el('SC-14', p)] },
    { pattern: 'project/:projectId/picker', dest: 'inbox', targets: ['SC-12'], chain: (p) => [el('SC-11', p), el('SC-12', p)] },
    { pattern: 'background', dest: 'inbox', targets: ['SC-49'], chain: () => [], ui: () => ({ filter: 'background' }) },
    { pattern: 'archived', dest: 'inbox', targets: ['SC-50'], chain: () => [], ui: () => ({ filter: 'all', archivedExpanded: true, scrollTo: 'archived' }) },
    { pattern: 'search', dest: 'inbox', targets: ['SC-51'], chain: () => [], ui: (cur, q) => ({ query: q.q || '', focusSearch: (cur.focusSearch || 0) + 1 }) },
    { pattern: 'trash', dest: 'inbox', targets: ['SC-57'], chain: () => [el('SC-57')] },
    { pattern: 'computers', dest: 'inbox', targets: ['SC-37'], chain: () => [el('SC-37')] },
    { pattern: 'computer/:computerId', dest: 'inbox', targets: ['SC-38'], chain: (p) => [el('SC-37'), el('SC-38', p)] },
    { pattern: 'computer/:computerId/check', dest: 'inbox', targets: ['SC-07'], chain: (p) => [el('SC-37'), el('SC-38', p), el('SC-07', p)] },
    { pattern: 'settings/diagnostics', dest: 'inbox', targets: ['SC-65'], chain: () => [el('SC-65')] },
    { pattern: 'settings/:section?', dest: 'inbox', targets: ['SC-39'], chain: (p) => [el('SC-39', only(['section'], p))] },
    { pattern: 'files/:ownerId', dest: null, targets: ['SC-29'], resolve: (p, q) => {
      const isSession = (Fam.store.get('sessions') || []).some((s) => s.id === p.ownerId);
      const params = { ownerId: p.ownerId };
      if (q.path !== undefined) params.path = q.path;
      return isSession
        ? { dest: 'inbox', chain: [el('SC-15', { sessionId: p.ownerId }), { screen: 'SC-29', params, slot: 'support' }] }
        : { dest: 'inbox', chain: [el('SC-11', { projectId: p.ownerId }), el('SC-29', params)] };
    } },
    { pattern: 'file/:ownerId/:pathB64', dest: null, targets: ['SC-31', 'SC-32', 'SC-33', 'SC-36', 'SC-63'], resolve: (p, q) => fileChain(p, q) },
    { pattern: 'onboarding/:step', dest: 'setup', targets: [], chain: (p) => (ONBOARDING[p.step] || []).map((s) => el(s, {})) },
    { pattern: 'setup/:step', dest: 'setup', targets: [], chain: (p) => (ONBOARDING[p.step] || []).map((s) => el(s, {})) },
    { pattern: 'lock', dest: null, targets: [], action: 'lock' },
  ];

  function matchPattern(pattern, segments) {
    const parts = pattern.split('/');
    const params = {};
    for (let i = 0; i < parts.length; i += 1) {
      const part = parts[i];
      const optional = part.endsWith('?');
      const name = part.replace(/^:/, '').replace(/\?$/, '');
      if (segments[i] === undefined) { if (optional) continue; return null; }
      if (part[0] === ':') params[name] = decodeURIComponent(segments[i]);
      else if (part !== segments[i]) return null;
    }
    return segments.length > parts.length ? null : params;
  }

  function parseHash(hash) {
    const raw = String(hash || '').replace(/^#\/?/, '');
    const qi = raw.indexOf('?');
    const path = qi < 0 ? raw : raw.slice(0, qi);
    const query = {};
    if (qi >= 0) new URLSearchParams(raw.slice(qi + 1)).forEach((v, k) => { query[k] = v; });
    return { segments: path.split('/').filter(Boolean), query };
  }

  Fam.routes = {
    rootOf(dest) { return ROOT[dest]; },
    slotOf,
    isFull(screen) { return FULL.has(screen); },
    resolve(hash) {
      const { segments, query } = parseHash(hash);
      if (!segments.length) return { dest: 'inbox', chain: [], hash: '#/inbox' };
      for (let i = 0; i < ROUTES.length; i += 1) {
        const r = ROUTES[i];
        const params = matchPattern(r.pattern, segments);
        if (params) {
          if (r.action) return { action: r.action };
          const out = r.resolve ? r.resolve(params, query) : { dest: r.dest, chain: r.chain(params, query) };
          return { dest: out.dest, chain: out.chain, ui: r.ui ? (cur) => r.ui(cur, query) : null };
        }
      }
      return null;
    },
    link(screen, params) {
      const p = params || {};
      for (let i = 0; i < ROUTES.length; i += 1) {
        const r = ROUTES[i];
        if (r.targets.indexOf(screen) < 0) continue;
        const names = r.pattern.split('/').filter((x) => x[0] === ':').map((x) => x.replace(/^:/, '').replace(/\?$/, ''));
        const required = r.pattern.split('/').filter((x) => x[0] === ':' && !x.endsWith('?')).map((x) => x.slice(1));
        if (required.some((n) => p[n] === undefined)) continue;
        const path = r.pattern.split('/').filter((seg) => !(seg[0] === ':' && p[seg.replace(/^:/, '').replace(/\?$/, '')] === undefined))
          .map((seg) => (seg[0] === ':' ? encodeURIComponent(p[seg.replace(/^:/, '').replace(/\?$/, '')]) : seg)).join('/');
        const query = new URLSearchParams();
        Object.keys(p).forEach((k) => { if (names.indexOf(k) < 0 && p[k] !== undefined) query.set(k, p[k]); });
        if (screen === 'SC-32') query.set('mode', 'edit');
        if (screen === 'SC-33') query.set('mode', 'grid');
        if (screen === 'SC-36') query.set('mode', 'hex');
        if (screen === 'SC-63') query.set('mode', 'html');
        const qs = query.toString();
        return '#/' + path + (qs ? '?' + qs : '');
      }
      return null;
    },
  };
}(window.Fam = window.Fam || {}));
