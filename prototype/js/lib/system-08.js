/*
 * system-08: links inside replies (owner batch B3 "Reading replies", DEC-168). Exposes Fam.lib.system.replyLinks.
 * Two kinds of link, never decided by the text's own say-so:
 *   a local path  is a link only when it exists on the session's computer (stat through files-12); a tap checks again, then opens the viewer;
 *   a web address is shown with its real target; a tap opens a sheet with the real host and "Open in browser".
 * A long press, a right click or Shift+F10 opens Open, Copy and, for a path, Show in folder. Nothing opens while a reply is drawn.
 *
 *   replyLinks.resolver(sessionId) -> {computerId, find(path) -> {path, abs, folder} | null} | null (no session: nothing can be checked)
 *   replyLinks.hits(text, resolver) -> [{start, end, type: 'path'|'web', path?, line?, url?}]   sorted, never overlapping. O(text length)
 *   replyLinks.weave(pieces, hits) -> Node[]    pieces = [{text, node(part)}] of one line or run of text. O(pieces + hits)
 *   replyLinks.targetOf(hit, env) -> target     what a found path or address opens
 *   replyLinks.anchor(target, children) -> <a>  the link element, with its menu
 *   replyLinks.bind(element, target)            adds the long-press menu to a link element
 *   replyLinks.open(sessionId, {path, line}, show) -> bool   the existence check in front of the viewer
 *   replyLinks.showWeb(url, raw?)               the "Open in browser?" sheet
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  Fam.lib.system = Fam.lib.system || {};

  const RE_WEB = /\bhttps?:\/\/[^\s<>"'`]+/gi;
  const URL_END = /[.,;:!?'"]$/;
  const BRACKETS = { ')': '(', ']': '[', '}': '{' };
  const HIDDEN = /[\u0000-\u001F\u007F-\u009F\u200B-\u200F\u202A-\u202E\u2060-\u2069\uFEFF]/;

  const toast = (text) => Fam.ui.toast({ text });
  const chat = () => Fam.lib.chat;
  const computerOf = (id) => (Fam.store.get('computers') || []).find((c) => c.id === id);
  const computerName = (id) => Fam.text.safe((computerOf(id) || {}).name || 'the computer');

  // ---- existence -----------------------------------------------------------------------------------------------------

  function homeOf(computerId) {
    const computer = computerOf(computerId);
    return computer ? (/^macOS/.test(computer.os) ? '/Users/' : '/home/') + computer.user : '';
  }

  function absoluteOf(owner, path) {
    if (path.indexOf('~/') === 0) return homeOf(owner.computerId) + path.slice(1);
    return path.charAt(0) === '/' ? path : Fam.lib.files.resolvePath(owner.rootPath, path);
  }

  function lookup(owner, path) {
    const abs = absoluteOf(owner, path);
    const entry = Fam.lib.files.stat(owner.computerId, abs);
    return entry ? { path, abs, folder: entry.kind === 'dir' } : null;
  }

  /** One answer per path for the life of one drawn reply; a stat is O(1) in the file index. */
  function resolver(sessionId) {
    const owner = sessionId ? Fam.lib.files.ownerInfo(sessionId) : null;
    if (!owner) return null;
    const answers = new Map();
    return {
      computerId: owner.computerId,
      find(path) {
        if (!answers.has(path)) answers.set(path, lookup(owner, path));
        return answers.get(path);
      },
    };
  }

  // ---- finding links in text ----------------------------------------------------------------------------------------

  function trimUrl(url) {
    let out = url;
    for (;;) {
      if (URL_END.test(out)) { out = out.slice(0, -1); continue; }
      const last = out[out.length - 1];
      const open = BRACKETS[last];
      if (open && out.split(last).length > out.split(open).length) { out = out.slice(0, -1); continue; }
      return out;
    }
  }

  function webHits(text) {
    return Array.from(text.matchAll(RE_WEB), (m) => {
      const url = trimUrl(m[0]);
      return { start: m.index, end: m.index + url.length, type: 'web', url };
    }).filter((hit) => chat().safeUrl(hit.url).ok);
  }

  function pathHits(text, paths) {
    if (!paths) return [];
    return Fam.vendor.paths.scanPaths(text).filter((hit) => paths.find(hit.path))
      .map((hit) => ({ start: hit.start, end: hit.end, type: 'path', path: hit.path, line: hit.line || 0 }));
  }

  /** Web addresses win over a path found inside one. O(n + hits log hits). */
  function hits(text, paths) {
    const all = webHits(text).concat(pathHits(text, paths)).sort((a, b) => a.start - b.start || (a.type === 'web' ? -1 : 1));
    let end = 0;
    return all.filter((hit) => {
      if (hit.start < end) return false;
      end = hit.end;
      return true;
    });
  }

  // ---- elements ------------------------------------------------------------------------------------------------------

  function copy(text, done) {
    Fam.lib.files.fileOps.copyText(text).then((ok) => toast(ok ? done : 'Could not copy'));
  }

  /** Files opened at the folder `abs`, relative to the session folder. */
  function explore(sessionId, abs) {
    const owner = Fam.lib.files.ownerInfo(sessionId);
    Fam.router.setSupport('SC-29', { ownerId: sessionId, path: Fam.lib.files.relativePath(owner.rootPath, abs) });
  }

  const parentOf = (abs) => abs.slice(0, abs.lastIndexOf('/')) || '/';

  /** The path as found now, or null after saying why. An unreachable computer is left to the viewer, which shows its saved copy. */
  function stillThere(sessionId, path) {
    const paths = resolver(sessionId);
    if (!paths) return { path, abs: path, folder: false };
    const found = paths.find(path);
    if (found) return found;
    const computer = computerOf(paths.computerId);
    if (computer && computer.status !== 'connected') return { path, abs: path, folder: false };
    toast('File not found on ' + computerName(paths.computerId) + '.');
    return null;
  }

  /** The check in front of the viewer: a folder opens in Files, a file through `show({path, line})`. */
  function open(sessionId, target, show) {
    const found = stillThere(sessionId, target.path);
    if (!found) return false;
    if (found.folder) explore(sessionId, found.abs);
    else show(Object.assign({}, target, { path: target.path.indexOf('~/') === 0 ? found.abs : target.path }));
    return true;
  }

  // ---- web -----------------------------------------------------------------------------------------------------------

  const openInBrowser = (url) => toast('The prototype does not open a browser. It would open ' + url.host + '.');

  const fact = (label, value, cls) => h('div', { class: 'fam-web__fact' }, h('span', { class: 'fam-web__label' }, label), h('span', { class: ['fam-web__value', cls] }, value));

  /** `raw` is the address as the reply wrote it: shown when it holds hidden characters, which the parsed address encodes away. */
  function showWeb(address, raw) {
    const url = chat().safeUrl(address);
    if (!url.ok) return;
    const mail = url.href.indexOf('mailto:') === 0;
    const user = url.host && new URL(url.href).username;
    const body = h('div', { class: 'fam-web' },
      mail ? null : fact('Host', Fam.text.safe(url.host), 'fam-web__host'),
      fact('Address', url.display, 'fam-web__address'),
      raw && HIDDEN.test(raw) ? fact('Written as', Fam.text.safe(raw), 'fam-web__address') : null,
      url.idn ? h('p', { class: 'fam-web__warning' }, Fam.icon('warning'), 'Internationalised domain name, shown in its ASCII form.') : null,
      user ? h('p', { class: 'fam-web__warning' }, Fam.icon('warning'), 'The address holds a user name before the host.') : null);
    Fam.ui.dialog({
      title: mail ? 'Open in mail app?' : 'Open in browser?', body,
      actions: [{ label: 'Cancel', variant: 'text', autofocus: true }, { label: mail ? 'Open in mail app' : 'Open in browser', variant: 'filled', onClick: () => openInBrowser(url) }],
    });
  }

  // ---- long press ----------------------------------------------------------------------------------------------------

  function menuItems(element, target) {
    const openItem = { label: 'Open', icon: target.type === 'web' ? 'link-external' : 'go-to-file', onClick: () => element.click() };
    if (target.type === 'web') return [openItem, { label: 'Copy', icon: 'copy', onClick: () => copy(target.url, 'Link copied') }];
    return [
      openItem,
      { label: 'Copy', icon: 'copy', onClick: () => copy(target.path, 'Path copied') },
      { label: 'Show in folder', icon: 'folder-opened', onClick: () => { const found = stillThere(target.sessionId, target.path); if (found) explore(target.sessionId, parentOf(found.abs)); } },
    ];
  }

  function bind(element, target) {
    Fam.ui.contextMenu(element, () => menuItems(element, target));
    // The message's own long-press menu stays out of the way of a link inside it.
    ['pointerdown', 'contextmenu'].forEach((type) => element.addEventListener(type, (e) => e.stopPropagation()));
    return element;
  }

  // ---- links woven into a line of code or a run of text -------------------------------------------------------------

  function anchor(target, children) {
    const web = target.type === 'web';
    const shown = Fam.text.safe(web ? target.url : target.path);
    const el = h('a', {
      href: '#', class: web ? 'fam-tx-link fam-rl' : 'fam-tx-plink fam-rl', dataset: { kind: target.type },
      aria: { label: (web ? 'Link: ' : 'Open ') + shown },
      on: {
        click: (e) => {
          e.preventDefault();
          if (web) showWeb(target.url); else target.activate();
        },
      },
    }, children);
    return bind(el, target);
  }

  /** `env`: {sessionId, handlers.openFile}. The path target opens through the same handler as every other path in the chat. */
  function targetOf(hit, env) {
    if (hit.type === 'web') return { type: 'web', url: hit.url };
    return { type: 'path', path: hit.path, sessionId: env.sessionId, activate: () => env.handlers.openFile({ path: hit.path, line: hit.line, sessionId: env.sessionId, source: 'path' }) };
  }

  /**
   * The nodes of `pieces` with each hit wrapped in its link. A hit may cover several pieces (highlighted tokens): their parts go inside one
   * anchor. Two pointers over the pieces and the hits: O(pieces + hits).
   */
  function weave(pieces, found, env) {
    const out = [];
    let at = 0;
    let next = 0;
    let open = null;
    pieces.forEach((piece) => {
      let from = 0;
      while (from < piece.text.length) {
        const hit = found[next];
        const position = at + from;
        const inside = hit && position >= hit.start;
        const boundary = hit ? (inside ? hit.end : hit.start) - at : piece.text.length;
        const to = Math.min(piece.text.length, boundary);
        const node = piece.node(piece.text.slice(from, to));
        if (!inside) out.push(node);
        else {
          if (!open) { open = anchor(targetOf(hit, env), null); out.push(open); }
          open.append(node);
          if (at + to >= hit.end) { open = null; next += 1; }
        }
        from = to;
      }
      at += piece.text.length;
    });
    return out;
  }

  Fam.lib.system.replyLinks = { resolver, hits, weave, anchor, targetOf, bind, open, showWeb };
}(window.Fam = window.Fam || {}));
