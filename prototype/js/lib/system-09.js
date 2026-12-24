/*
 * system-09: code blocks of a reply (owner batch B3 "Reading replies", DEC-169). Exposes Fam.lib.system.codeBlock and .ansi.
 *
 *   codeBlock.render(text, {info, env, key, bare}) -> figure
 *     info   the fence's info string: "ts", "ts src/app.ts", "ts title=x.ts", "ts:src/app.ts" or a file name alone
 *     env    the renderer's environment {sessionId, handlers, state, paths}; paths and web addresses in the code become links
 *     bare   no header: the source view of a preview box
 *     A header (file name or language, Copy, Wrap, Open) stays in view while the block scrolls by. Every line is in the page from the start
 *     and none is folded (DEC-191): the first piece (PIECE_LINES lines or PIECE_CHARS characters) is coloured at once, each further piece is
 *     plain text until it comes near the view, so the length of a block has no limit and costs no frame. A line with very many tokens or
 *     links stays plain. Nothing is executed or written to disk. O(length) in all; O(piece) at a time.
 *   codeBlock.pre(text, {lang, label, env}) -> <pre>   the lines alone, for a tool row. Never read as terminal output, whatever it holds: a
 *                                            command must show every character it has, escape codes as <U+001B>
 *   codeBlock.parseInfo(info) -> {lang, file}
 *   codeBlock.fillLines(host, lines, draw)   lines without a block of their own; draw = textLine (plain text) or ansiLine (styled runs). A very long
 *                                            line is cut into boxes
 *   ansi.has(text) -> bool; ansi.lines(text) -> [[{text, style}]]; ansi.node(run) -> Node; ansi.plain(text) -> string   for the output of a
 *                                            program only: SGR colours are drawn, any other sequence is dropped and DROPPED stands in its place
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  Fam.lib.system = Fam.lib.system || {};

  const PIECE_LINES = 100;
  const PIECE_CHARS = 4000;        // renderCost counts one piece of a block: what is drawn before anything scrolls
  const BOX_CHARS = 2000;          // a longer line is laid out in boxes of this length: the browser takes quadratic time to break one long line
  const SLICE_MS = 8;              // reading ahead to a piece far down the text gives way to the frame after this long
  const NEAR = '600px';            // how far outside the view a piece is already coloured
  const LINE_MAX_LINKS = 100;      // a line naming more paths and addresses is drawn without links
  const VIEWER_SCREEN = 'SC-103';
  const COPIED = 'Code copied';
  // Runs of escape sequences that are not a colour: cursor moves, line clears, window titles. One mark stands for a run, so nothing is
  // left out in silence.
  const NON_SGR = /(?:\u001b\[[0-9;:?]*[ -/]*[@-ln-~]|\u001b\][^\u0007\u001b]*(?:\u0007|\u001b\\))+/g;
  const DROPPED = '\u241b';
  const HEAD_CHARS = 512;          // what the shared format detector reads
  const INFO_ATTR = /(?:^|\s)(?:title|file|filename)=(?:"([^"]*)"|'([^']*)'|(\S+))/i;
  const INFO_PAIR = /^([A-Za-z0-9_+#.-]{1,24}):(.+)$/;

  const chat = () => Fam.lib.chat;
  const vendor = () => Fam.vendor;
  const toast = (text) => Fam.ui.toast({ text });

  // ---- ANSI ----------------------------------------------------------------------------------------------------------

  const hasSgr = (text) => text.indexOf('\u001b[') >= 0 && vendor().sgr.hasSgr(text);

  const ansiPlain = (text) => String(text).replace(NON_SGR, DROPPED);

  /** Styled runs split at line ends. O(length). */
  function ansiLines(text) {
    const lines = [[]];
    vendor().sgr.runs(ansiPlain(text)).forEach((run) => {
      run.text.replace(/\r\n?/g, '\n').split('\n').forEach((part, i) => {
        if (i > 0) lines.push([]);
        if (part) lines[lines.length - 1].push({ text: part, style: run.style });
      });
    });
    return lines;
  }

  // Code is never bold: "bold" shows as the bright variant of a named colour, the classic terminal reading.
  const colourName = (colour, bold) => (bold && colour.indexOf('bright-') !== 0 ? 'bright-' + colour : colour);

  /** A run as a span with classes (a 256 or true colour goes through a custom property) or as plain text. */
  function ansiNode(run) {
    const style = run.style || {};
    const classes = ['dim', 'italic', 'underline', 'inverse', 'strike'].filter((flag) => style[flag]).map((flag) => 'fam-ansi-' + flag);
    const custom = [];
    ['fg', 'bg'].forEach((layer) => {
      const colour = style[layer];
      if (colour === undefined) return;
      if (typeof colour === 'string') classes.push('fam-ansi-' + layer + '-' + colourName(colour, layer === 'fg' && style.bold));
      else { classes.push('fam-ansi-' + layer + '-rgb'); custom.push(['--fam-ansi-' + layer, 'rgb(' + colour.join(' ') + ')']); }
    });
    const text = Fam.text.safe(run.text);
    if (!classes.length) return document.createTextNode(text);
    const el = h('span', { class: classes }, text);
    custom.forEach(([name, value]) => el.style.setProperty(name, value));
    return el;
  }

  // ---- the info string ------------------------------------------------------------------------------------------------

  const extOf = (file) => { const m = /\.([A-Za-z0-9]+)$/.exec(file); return m ? m[1].toLowerCase() : ''; };
  const fileWord = (word) => Boolean(word) && (word.indexOf('/') >= 0 || Boolean(vendor().paths.pathOf(word)));

  function parseInfo(info) {
    const text = String(info || '').trim();
    const words = text.split(/\s+/).filter(Boolean);
    const first = words[0] || '';
    const pair = INFO_PAIR.exec(first);
    if (pair && fileWord(pair[2])) return { lang: pair[1].toLowerCase(), file: pair[2] };
    if (fileWord(first)) return { lang: extOf(first), file: first };
    const lang = vendor().formats.langOf(first);
    const attr = INFO_ATTR.exec(text);
    const named = attr ? attr[1] || attr[2] || attr[3] : (fileWord(words[1]) ? words[1] : '');
    return { lang, file: named || '' };
  }

  // ---- lines ---------------------------------------------------------------------------------------------------------

  const tokenNode = (cls) => (part) => (cls ? h('span', { class: 'fam-tx-tok-' + cls }, part) : document.createTextNode(part));

  const ansiPieces = (runs) => runs.map((run) => ({ text: Fam.text.prose(run.text), node: (part) => ansiNode({ text: part, style: run.style }) }));
  const tokenPieces = (tokens) => tokens.map((tok) => ({ text: tok.text, node: tokenNode(tok.cls) }));

  // What a block draws: {lines, reader?, styled(from, to)}; `lines` are its lines as plain text. The lines of a piece are lists of
  // {text, node(part)}, the shape replyLinks.weave takes.

  /** Program output: its colours are read at once, in one pass. */
  function terminalSource(text) {
    const runs = ansiLines(text);
    return { lines: runs.map((line) => line.map((run) => Fam.text.prose(run.text)).join('')), styled: (from, to) => runs.slice(from, to).map(ansiPieces) };
  }

  /** Any other text: every hidden character visible, read by `reader` a piece at a time. */
  function codeSource(text, lang) {
    const reader = chat().highlighter(Fam.text.prose(text), lang);
    return { lines: reader.text.split('\n'), reader };
  }

  /** A fence is program output when it says `ansi`, or names no language and holds colours (the shared detector: a named language decides). */
  const isTerminal = (text, lang) => vendor().formats.detect({ lang, head: text.slice(0, HEAD_CHARS) }).kind === 'ansi';

  /** Cuts lines into pieces {from, to, end}: `end` is the offset in the text where the piece's last line ends. At least one line each. O(lines). */
  function piecesOf(lines) {
    const pieces = [];
    let offset = 0;
    for (let from = 0; from < lines.length;) {
      const limit = offset + PIECE_CHARS;
      let to = from;
      while (to < lines.length && to - from < PIECE_LINES && (to === from || offset + lines[to].length <= limit)) { offset += lines[to].length + 1; to += 1; }
      pieces.push({ from, to, end: offset - 1 });
      from = to;
    }
    return pieces;
  }

  const maxTokens = () => Fam.lib.system.renderCost.LINE_MAX_TOKENS;

  const lengthOf = (pieces) => pieces.reduce((sum, p) => sum + p.text.length, 0);
  const isLowSurrogate = (code) => code >= 0xDC00 && code <= 0xDFFF;

  /** Pieces of at most BOX_CHARS characters (one more where a pair would be cut). O(length). */
  function cutPieces(pieces) {
    return pieces.flatMap((piece) => {
      const parts = [];
      for (let from = 0; from < piece.text.length;) {
        let to = Math.min(piece.text.length, from + BOX_CHARS);
        if (isLowSurrogate(piece.text.charCodeAt(to))) to += 1;
        parts.push({ text: piece.text.slice(from, to), node: piece.node });
        from = to;
      }
      return parts;
    });
  }

  /** The nodes of a very long line in boxes of about BOX_CHARS characters, each laid out by itself. O(length). */
  function boxed(nodes) {
    const boxes = [];
    let room = 0;
    nodes.forEach((node) => {
      if (room <= 0) { boxes.push(h('span', { class: 'fam-tx-box' })); room = BOX_CHARS; }
      boxes[boxes.length - 1].append(node);
      room -= node.textContent.length;
    });
    return boxes;
  }

  /** `draw` turns the pieces of one line into its nodes; a line past BOX_CHARS is cut and boxed around it. */
  const fitLine = (pieces, draw) => (lengthOf(pieces) > BOX_CHARS ? boxed(draw(cutPieces(pieces))) : draw(pieces));
  const drawPieces = (pieces) => pieces.map((p) => p.node(p.text));
  const plainPiece = (text) => ({ text, node: (part) => document.createTextNode(part) });
  const textLine = (text) => fitLine([plainPiece(text)], drawPieces);
  const ansiLine = (runs) => fitLine(ansiPieces(runs), drawPieces);
  /** Shows `lines` in `host`, each drawn by `draw` (textLine or ansiLine). O(length). */
  function fillLines(host, lines, draw) {
    const all = document.createDocumentFragment();
    let text = [];
    const flush = () => { if (text.length) all.append(text.join('')); text = []; };
    lines.forEach((line, i) => {
      if (i) text.push('\n');
      draw(line).forEach((node) => { if (node.nodeType === Node.TEXT_NODE) text.push(node.data); else { flush(); all.append(node); } });
    });
    flush();
    host.replaceChildren(all);
    return host;
  }
  const joinLines = (lines) => lines.flatMap((nodes, i) => (i ? ['\n'] : []).concat(nodes));

  function lineNode(pieces, env) {
    const links = Fam.lib.system.replyLinks;
    const plain = pieces.length > maxTokens();
    const text = plain || env ? pieces.map((p) => p.text).join('') : '';
    const found = env ? links.hits(text, env.paths) : [];
    const linked = found.length > 0 && found.length <= LINE_MAX_LINKS;
    return h('span', { class: 'fam-tx-line' }, fitLine(plain ? [plainPiece(text)] : pieces, (shown) => (linked ? links.weave(shown, found, env) : drawPieces(shown))));
  }

  // ---- the block -----------------------------------------------------------------------------------------------------

  // Pieces that are still plain text: element -> draw(). An element that leaves the page leaves with its entry.
  const waiting = new WeakMap();
  const nearView = typeof IntersectionObserver === 'function' ? new IntersectionObserver((entries) => entries.forEach((entry) => {
    const draw = entry.isIntersecting ? waiting.get(entry.target) : null;
    if (!draw) return;
    waiting.delete(entry.target);
    nearView.unobserve(entry.target);
    draw();
  }), { rootMargin: NEAR, scrollMargin: NEAR }) : null;

  const lineNodes = (styled, env) => joinLines(styled.map((line) => [lineNode(line, env)]));

  /** The `pre` with every line of `source`: the first piece coloured, the others as they come near the view. */
  function linesOf(source, o) {
    const pieces = piecesOf(source.lines);
    const states = source.reader ? [source.reader.start] : null; // states[k]: where the reader stands at the start of piece k
    const code = h('code', { class: o.lang ? 'language-' + o.lang.replace(/[^\w+#.-]/g, '') : null });

    /** The lines of piece k with their colours; the reader must have reached it. */
    function styled(k) {
      const { from, to, end } = pieces[k];
      if (!states) return source.styled(from, to);
      const { lines, next } = source.reader.take(states[k], end);
      states[k + 1] = after(next);
      return lines.map(tokenPieces);
    }

    // The line feed between two pieces belongs to neither.
    const after = (state) => ({ pos: state.pos + 1, cls: state.cls, end: Math.max(state.end, state.pos + 1) });

    /** Colours piece k in `el`. A jump far down reads the text up to there first, a slice at a time, while the plain lines stay. */
    function colour(el, k) {
      const until = performance.now() + SLICE_MS;
      while (states && states.length <= k) {
        const at = states.length - 1;
        states.push(after(source.reader.take(states[at], pieces[at].end).next));
        if (states.length <= k && performance.now() > until) { setTimeout(() => { if (el.isConnected) colour(el, k); }, 0); return; }
      }
      el.replaceChildren(...lineNodes(styled(k), o.env), ...(k < pieces.length - 1 ? ['\n'] : []));
    }

    function piece(k) {
      const { from, to } = pieces[k];
      const el = h('span', { class: 'fam-cb__piece' }, joinLines(source.lines.slice(from, to).map(textLine)), k < pieces.length - 1 ? '\n' : null);
      el.style.setProperty('--fam-cb-lines', String(to - from));
      if (nearView) { waiting.set(el, () => colour(el, k)); nearView.observe(el); }
      return el;
    }

    code.append(...lineNodes(styled(0), o.env));
    if (pieces.length > 1) code.append('\n', ...pieces.slice(1).map((_, i) => piece(i + 1)));
    return h('pre', { class: 'fam-tx-pre', tabindex: '0', role: 'group', aria: { label: o.label } }, code);
  }

  const pre = (text, o) => linesOf(codeSource(String(text === undefined || text === null ? '' : text), o.lang), o);

  function copyButton(text) {
    const button = h('button', { type: 'button', class: 'fam-cb__btn', title: 'Copy code', aria: { label: 'Copy code' } }, Fam.icon('copy', { size: 16 }));
    const reset = () => { button.setAttribute('aria-label', 'Copy code'); Fam.clear(button).append(Fam.icon('copy', { size: 16 })); };
    button.addEventListener('click', () => {
      Fam.lib.files.fileOps.copyText(text).then((ok) => {
        if (!ok) { toast('Could not copy'); return; }
        button.setAttribute('aria-label', COPIED);
        Fam.clear(button).append(Fam.icon('check', { size: 16 }));
        Fam.a11y.announce(COPIED, 'polite');
      });
    });
    button.addEventListener('blur', reset);
    return button;
  }

  function wrapButton(figure, o) {
    const state = o.env && o.env.state;
    const key = o.key + ':nowrap';
    const button = h('button', { type: 'button', class: 'fam-cb__btn', title: 'Wrap long lines', aria: { label: 'Wrap long lines' } }, Fam.icon('word-wrap', { size: 16 }));
    const set = (wrap) => { figure.dataset.wrap = wrap ? 'on' : 'off'; button.setAttribute('aria-pressed', String(wrap)); };
    button.addEventListener('click', () => {
      const wrap = figure.dataset.wrap !== 'on';
      set(wrap);
      if (state) state.setOpen(key, !wrap);
    });
    set(!(state && state.isOpen(key)));
    return button;
  }

  /** The header's name: the file (a link when it exists on the computer), else the language. */
  function nameNode(info, env) {
    const hit = info.file && env && env.paths ? vendor().paths.codePathOf(info.file) : null;
    if (hit && env.paths.find(hit.path)) {
      const links = Fam.lib.system.replyLinks;
      return links.anchor(links.targetOf({ type: 'path', path: hit.path, line: hit.line || 0 }, env), Fam.text.safe(info.file));
    }
    return Fam.text.safe(info.file || info.lang || 'text');
  }

  // The viewer names the chat it shows, so it closes with it.
  function openViewer(text, info, env) {
    Fam.ui.open(VIEWER_SCREEN, { title: info.file ? Fam.path.basename(info.file) : info.lang || 'Code', text, sessionId: env && env.sessionId });
  }

  /** What Copy and Open hand on: hidden characters made visible, terminal colour codes left out. */
  const plainOf = (text, terminal) => (terminal ? terminalSource(text).lines.join('\n') : Fam.text.prose(text));

  function render(text, opts) {
    const source = String(text === undefined || text === null ? '' : text);
    const o = Object.assign({ key: Fam.id('fam-cb') }, opts);
    if (!o.key) o.key = Fam.id('fam-cb');
    const info = parseInfo(o.info);
    const label = 'Code' + (info.lang ? ', ' + info.lang : '');
    const terminal = isTerminal(source, info.lang);
    const body = linesOf(terminal ? terminalSource(source) : codeSource(source, info.lang), { lang: info.lang, label, env: o.env });
    if (o.bare) return h('figure', { class: 'fam-tx-code fam-tx-code-bare fam-cb', dataset: { wrap: 'on' } }, body);
    const figure = h('figure', { class: 'fam-tx-code fam-cb' });
    const plain = plainOf(source, terminal);
    const head = h('figcaption', { class: 'fam-cb__head' },
      h('span', { class: 'fam-cb__name' }, nameNode(info, o.env)),
      copyButton(plain), wrapButton(figure, o),
      h('button', { type: 'button', class: 'fam-cb__btn', title: 'Open in code viewer', aria: { label: 'Open in code viewer' }, on: { click: () => openViewer(plain, info, o.env) } }, Fam.icon('go-to-file', { size: 16 })));
    figure.append(head, body);
    return figure;
  }

  Fam.lib.system.ansi = { has: hasSgr, lines: ansiLines, node: ansiNode, plain: ansiPlain, DROPPED };
  Fam.lib.system.codeBlock = { PIECE_LINES, PIECE_CHARS, BOX_CHARS, render, pre, parseInfo, fillLines, textLine, ansiLine };
}(window.Fam = window.Fam || {}));
