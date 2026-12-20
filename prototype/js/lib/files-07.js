(function (Fam) {
  'use strict';
  // files-07: virtualised line view, token builder, plain-text and code viewers (registered into files-01's registry).
  // Complexity: rendering O(visible pages x PAGE_LINES); page start states O(lines before the page), once;
  // find O(total characters of loaded lines).
  const h = Fam.h;
  const files = (Fam.lib.files = Fam.lib.files || {});
  const RESTRICTION = files.RESTRICTION;

  const PAGE_LINES = 100;
  const OVERSCAN_VIEWPORTS = 1;
  const LOAD_STEP_BYTES = files.DEFAULT_LIMIT_BYTES;
  const GUTTER_PADDING_CH = 1;
  const MIN_CODE_SCORE = 0.5;
  const MAX_CODE_SCORE = 0.75;

  const TOKEN = Object.freeze({
    comment: 'files-tok-comment', string: 'files-tok-string', number: 'files-tok-number', keyword: 'files-tok-keyword',
    type: 'files-tok-type', fn: 'files-tok-fn', key: 'files-tok-key', tag: 'files-tok-tag', attr: 'files-tok-attr',
    control: 'files-tok-control', punct: 'files-tok-punct', heading: 'files-tok-heading', meta: 'files-tok-meta',
  });

  // Collects plain runs and classed spans for one line; plain runs become one text node.
  function tokenBuilder() {
    const nodes = [];
    let plain = '';
    const flush = () => {
      if (plain !== '') { nodes.push(document.createTextNode(files.escapeVisible(plain))); plain = ''; }
    };
    return {
      plain(str) { plain += str; },
      emit(cls, str) {
        if (str === '') return;
        flush();
        nodes.push(h('span', { class: cls }, files.escapeVisible(str)));
      },
      done() { flush(); return nodes; },
    };
  }

  const plainTokenizer = Object.freeze({
    stateless: true,
    init: () => undefined,
    line(text) {
      const b = tokenBuilder();
      b.plain(text);
      return { nodes: b.done(), state: undefined };
    },
  });

  // Tokenizers per detected family, used by the source views of every viewer.
  const tokenizers = new Map();
  files.tokenizers = Object.freeze({
    register(family, tokenizer) { tokenizers.set(family, tokenizer); },
    alias(family, target) { tokenizers.set(family, tokenizers.get(target)); },
    get: (family) => tokenizers.get(family) || plainTokenizer,
  });
  files.tokenBuilder = tokenBuilder;
  files.TOKEN = TOKEN;

  // ---- virtualised line view ------------------------------------------------------------------------------------------

  function markText(root, query) {
    const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
    const nodes = [];
    while (walker.nextNode()) nodes.push(walker.currentNode);
    const needle = query.toLowerCase();
    nodes.forEach((node) => {
      const lower = node.nodeValue.toLowerCase();
      let at = lower.lastIndexOf(needle);
      while (at >= 0) {
        const tail = node.splitText(at);
        tail.splitText(needle.length);
        const mark = h('mark', { class: 'files-find' });
        tail.parentNode.replaceChild(mark, tail);
        mark.append(tail);
        at = at - needle.length >= 0 ? lower.lastIndexOf(needle, at - needle.length) : -1;
      }
    });
  }

  files.markText = markText;

  function createLineView(opts) {
    const tokenizer = opts.tokenizer || plainTokenizer;
    const source = opts.source;
    let lineCount = opts.lineCount === undefined ? source.lineCount : opts.lineCount;
    let wrap = Boolean(opts.wrap);
    const inner = h('div', { class: 'files-lines__inner' });
    const el = h('div', { class: ['files-lines', wrap ? 'files-lines--wrap' : ''], tabindex: '0', role: 'region', aria: { label: opts.label || 'File content' } }, inner);
    const startStates = [tokenizer.init()];
    let pages = [];
    let estimate = 0;
    let query = '';
    let hits = [];
    let current = -1;
    let pendingLine = opts.initialLine === undefined ? null : opts.initialLine;
    let target = pendingLine === null ? -1 : pendingLine;

    const pageCount = () => Math.ceil(lineCount / PAGE_LINES);

    function startState(p) {
      if (tokenizer.stateless) return undefined;
      for (let q = startStates.length - 1; q < p; q += 1) {
        let state = startStates[q];
        const to = Math.min((q + 1) * PAGE_LINES, lineCount);
        for (let i = q * PAGE_LINES; i < to; i += 1) state = tokenizer.line(source.line(i), state).state;
        startStates[q + 1] = state;
      }
      return startStates[p];
    }

    function renderPage(page) {
      const frag = document.createDocumentFragment();
      let state = startState(page.index);
      for (let i = page.from; i < page.to; i += 1) {
        const out = tokenizer.line(source.line(i), state);
        state = out.state;
        frag.append(h('div', { class: ['files-line', opts.lineClass ? opts.lineClass(i) : '', i === target ? 'files-line--target' : ''], dataset: { line: i } },
          h('span', { class: 'files-line__no', 'aria-hidden': 'true' }, String(i + 1)),
          h('span', { class: 'files-line__text' }, out.nodes)));
      }
      page.el.style.height = '';
      page.el.append(frag);
      page.rendered = true;
      if (query !== '') page.el.querySelectorAll('.files-line__text').forEach((t) => markText(t, query));
    }

    function evict(page) {
      page.el.style.height = page.el.offsetHeight + 'px';
      Fam.clear(page.el);
      page.rendered = false;
    }

    function appendPage(index) {
      const page = { index, from: index * PAGE_LINES, to: Math.min((index + 1) * PAGE_LINES, lineCount), el: h('div', { class: 'files-page', dataset: { page: index } }), rendered: false };
      if (estimate > 0) page.el.style.height = (page.to - page.from) * estimate + 'px';
      inner.append(page.el);
      pages.push(page);
      return page;
    }

    function setGutter() {
      el.style.setProperty('--files-gutter', String(String(lineCount).length + GUTTER_PADDING_CH) + 'ch');
    }

    // Row height from the first rendered page, once the view has a layout; sizes every page that is not rendered.
    function measureEstimate() {
      const first = pages[0];
      if (!first || !first.rendered || first.el.offsetHeight <= 0) return false;
      estimate = first.el.offsetHeight / (first.to - first.from);
      pages.forEach((p) => { if (!p.rendered) p.el.style.height = (p.to - p.from) * estimate + 'px'; });
      return true;
    }

    function update() {
      if (estimate === 0 && !measureEstimate()) return;
      const view = el.clientHeight;
      if (pendingLine !== null && view > 0) {
        const line = pendingLine;
        pendingLine = null;
        scrollToLine(line);
        return;
      }
      const lo = el.scrollTop - view * OVERSCAN_VIEWPORTS;
      const hi = el.scrollTop + view * (1 + OVERSCAN_VIEWPORTS);
      const reads = pages.map((p) => ({ p, top: p.el.offsetTop, bottom: p.el.offsetTop + p.el.offsetHeight }));
      reads.forEach(({ p, top, bottom }) => {
        const visible = bottom >= lo && top <= hi;
        if (visible && !p.rendered) renderPage(p);
        else if (!visible && p.rendered) evict(p);
      });
    }

    function build() {
      Fam.clear(inner);
      pages = [];
      estimate = 0;
      setGutter();
      if (lineCount === 0) return;
      renderPage(appendPage(0));
      for (let p = 1; p < pageCount(); p += 1) appendPage(p);
      measureEstimate();
    }

    function topLine() {
      const top = el.scrollTop;
      const page = pages.find((p) => p.el.offsetTop + p.el.offsetHeight > top);
      return page ? page.from : 0;
    }

    function scrollToLine(n) {
      if (pages.length === 0) return;
      const page = pages[Math.min(Math.floor(n / PAGE_LINES), pages.length - 1)];
      if (!page.rendered) renderPage(page);
      const lineEl = page.el.querySelector('[data-line="' + n + '"]');
      const offset = lineEl ? lineEl.offsetTop : page.el.offsetTop;
      el.scrollTop = Math.max(0, offset - el.clientHeight / 3);
      update();
    }

    function rebuild() {
      const anchor = topLine();
      build();
      if (anchor > 0) scrollToLine(anchor); else update();
    }

    function extend(newCount) {
      lineCount = newCount;
      setGutter();
      const last = pages[pages.length - 1];
      if (last && last.to - last.from < PAGE_LINES) {
        last.to = Math.min(last.from + PAGE_LINES, lineCount);
        if (last.rendered) { Fam.clear(last.el); last.rendered = false; }
        if (estimate > 0) last.el.style.height = (last.to - last.from) * estimate + 'px';
      }
      for (let p = pages.length; p < pageCount(); p += 1) appendPage(p);
      update();
    }

    function lineText(i) { return (opts.searchText ? opts.searchText(i) : source.line(i)).toLowerCase(); }

    function collectHits(needle) {
      const out = [];
      for (let i = 0; i < lineCount; i += 1) {
        const text = lineText(i);
        let at = text.indexOf(needle);
        while (at >= 0) { out.push(i); at = text.indexOf(needle, at + needle.length); }
      }
      return out;
    }

    function rerender() {
      pages.forEach((p) => { if (p.rendered) { Fam.clear(p.el); p.rendered = false; } });
      update();
    }

    function showCurrent() {
      el.querySelectorAll('.files-find--current').forEach((m) => m.classList.remove('files-find--current'));
      if (current < 0) return;
      const line = hits[current];
      scrollToLine(line);
      const nth = hits.slice(0, current).filter((l) => l === line).length;
      const marks = el.querySelectorAll('[data-line="' + line + '"] mark.files-find');
      const mark = marks[nth];
      if (mark) { mark.classList.add('files-find--current'); mark.scrollIntoView({ block: 'nearest', inline: 'nearest' }); }
    }

    // dir 0: new search from the top; +1 / -1: next / previous (wraps).
    function find(q, dir) {
      if (q !== query || dir === 0) {
        query = q;
        hits = q === '' ? [] : collectHits(q.toLowerCase());
        current = hits.length > 0 ? 0 : -1;
        rerender();
      } else if (hits.length > 0) {
        current = (current + dir + hits.length) % hits.length;
      }
      showCurrent();
      return { count: hits.length, index: current };
    }

    // 1-based line number from the user ("Go to line"): marks the line and scrolls to it; false when out of range.
    function goToLine(n) {
      if (!Number.isInteger(n) || n < 1 || n > lineCount) return false;
      target = n - 1;
      rerender();
      scrollToLine(target);
      return true;
    }

    el.addEventListener('scroll', update, { passive: true });
    const observer = typeof ResizeObserver === 'function' ? new ResizeObserver(update) : null;
    if (observer) observer.observe(el);
    if (opts.ctx && typeof opts.ctx.onLayout === 'function') opts.ctx.onLayout(update);
    build();

    return {
      el,
      find,
      extend,
      scrollToLine,
      goToLine,
      get lineCount() { return lineCount; },
      setWrap(on) {
        wrap = Boolean(on);
        el.classList.toggle('files-lines--wrap', wrap);
        rebuild();
      },
      dispose() {
        el.removeEventListener('scroll', update);
        if (observer) observer.disconnect();
      },
    };
  }

  files.lineView = Object.freeze({ create: createLineView, PAGE_LINES });

  // Find over an already rendered DOM subtree (rendered Markdown, expanded tree). O(text length) per new query.
  files.domFinder = function domFinder(root) {
    let query = '';
    let marks = [];
    let current = -1;
    const clear = () => {
      root.querySelectorAll('mark.files-find').forEach((m) => m.replaceWith(document.createTextNode(m.textContent)));
      root.normalize();
      marks = [];
    };
    return {
      clear,
      find(q, dir) {
        if (q !== query || dir === 0) {
          clear();
          query = q;
          if (q !== '') markText(root, q);
          marks = Array.from(root.querySelectorAll('mark.files-find'));
          current = marks.length > 0 ? 0 : -1;
        } else if (marks.length > 0) {
          current = (current + dir + marks.length) % marks.length;
        }
        marks.forEach((m) => m.classList.remove('files-find--current'));
        if (current >= 0) {
          marks[current].classList.add('files-find--current');
          marks[current].scrollIntoView({ block: 'nearest', inline: 'nearest' });
        }
        return { count: marks.length, index: current };
      },
    };
  };

  // ---- plain-text / code rendering with paging ------------------------------------------------------------------------

  // "1.0 MiB" reads "1 MiB" in the truncation note.
  const wholeBytes = (n) => Fam.format.bytes(n).replace('.0 ', ' ');

  function renderLines(ctx, host, file, opts, tokenizer, label, extra) {
    const more = extra || {};
    const source = files.source(file);
    let limit = opts.limitBytes || files.DEFAULT_LIMIT_BYTES;
    const loaded = () => source.readableLines(limit);
    const view = createLineView({ ctx, source, lineCount: loaded(), tokenizer, wrap: opts.wrap, label, lineClass: more.lineClass, searchText: more.searchText, initialLine: opts.line ? opts.line - 1 : undefined });
    const wrapper = h('div', { class: 'files-text' });
    const bannerHost = h('div', { class: 'files-text__banner' });
    wrapper.append(bannerHost, view.el);
    host.append(wrapper);

    const truncated = () => loaded() < source.lineCount;
    const renderBanner = () => {
      Fam.clear(bannerHost);
      if (opts.banners === false || !truncated()) return;
      bannerHost.append(Fam.ui.banner({
        tone: 'info',
        title: 'Showing the first ' + wholeBytes(limit) + ' of ' + wholeBytes(source.size),
        actions: [{ label: 'Load more', onClick: loadMore }],
      }));
    };
    function loadMore() {
      limit += LOAD_STEP_BYTES;
      view.extend(loaded());
      renderBanner();
      Fam.a11y.announce('Loaded more of the file', 'polite');
    }
    renderBanner();
    return {
      supportsWrap: true,
      setWrap: view.setWrap,
      find: view.find,
      goToLine: view.goToLine,
      loadMore,
      truncation: () => ({ truncated: truncated(), shown: limit, total: source.size }),
      cleanup: view.dispose,
    };
  }

  files.renderLines = renderLines;

  files.registry.register({
    id: 'text',
    title: 'Text',
    restriction: RESTRICTION.TEXT,
    render(ctx, host, file, opts) {
      const family = opts.view === 'source' && opts.detection ? opts.detection.family : 'text';
      return renderLines(ctx, host, file, opts, files.tokenizers.get(family), 'Text content');
    },
  });

  // ---- code: language guess, lightweight highlighter ------------------------------------------------------------------

  const JS_KEYWORDS = 'break case catch class const continue debugger default delete do else export extends finally for function if import in instanceof let new of return super switch this throw try typeof var void while with yield async await static get set true false null undefined';
  const TS_KEYWORDS = JS_KEYWORDS + ' interface type enum implements namespace declare readonly abstract public private protected as is keyof never unknown any string number boolean';
  const LANGS = Object.freeze({
    typescript: { label: 'TypeScript', kw: TS_KEYWORDS, line: ['//'], block: [['/*', '*/', TOKEN.comment], ['`', '`', TOKEN.string]], quotes: ['"', "'"] },
    javascript: { label: 'JavaScript', kw: JS_KEYWORDS, line: ['//'], block: [['/*', '*/', TOKEN.comment], ['`', '`', TOKEN.string]], quotes: ['"', "'"] },
    python: { label: 'Python', kw: 'and as assert async await break class continue def del elif else except finally for from global if import in is lambda None nonlocal not or pass raise return try while with yield True False self', line: ['#'], block: [['"""', '"""', TOKEN.string], ["'''", "'''", TOKEN.string]], quotes: ['"', "'"] },
    shell: { label: 'Shell', kw: 'if then else elif fi for while do done case esac in function return export local echo exit set unset source', line: ['#'], block: [], quotes: ['"', "'"] },
    rust: { label: 'Rust', kw: 'as async await break const continue crate dyn else enum extern false fn for if impl in let loop match mod move mut pub ref return self Self static struct super trait true type unsafe use where while', line: ['//'], block: [['/*', '*/', TOKEN.comment]], quotes: ['"'] },
    go: { label: 'Go', kw: 'break case chan const continue default defer else fallthrough for func go goto if import interface map package range return select struct switch type var true false nil', line: ['//'], block: [['/*', '*/', TOKEN.comment], ['`', '`', TOKEN.string]], quotes: ['"', "'"] },
    kotlin: { label: 'Kotlin', kw: 'as break class continue do else false for fun if in interface is null object package return super this throw true try typealias val var when while override open data sealed suspend private public internal', line: ['//'], block: [['/*', '*/', TOKEN.comment]], quotes: ['"', "'"] },
    clike: { label: 'C-family', kw: 'auto break case char class const continue default do double else enum extern float for goto if include int long namespace new private protected public return short signed sizeof static struct switch template this typedef union unsigned using virtual void volatile while true false null', line: ['//'], block: [['/*', '*/', TOKEN.comment]], quotes: ['"', "'"] },
    css: { label: 'CSS', kw: 'important', line: [], block: [['/*', '*/', TOKEN.comment]], quotes: ['"', "'"] },
    generic: { label: 'source', kw: JS_KEYWORDS, line: ['//', '#'], block: [['/*', '*/', TOKEN.comment]], quotes: ['"', "'"] },
  });
  const keywordSets = new Map();
  const keywordsOf = (lang) => {
    if (!keywordSets.has(lang)) keywordSets.set(lang, new Set(lang.kw.split(' ')));
    return keywordSets.get(lang);
  };

  const CONTROL_WORDS = new Set('if else elif for while do switch case default break continue return yield await try catch except finally throw raise import export from match'.split(' '));
  const NUMBER_RE = /(?:0x[0-9a-f_]+|\d[\d_]*(?:\.\d+)?(?:e[+-]?\d+)?)/iy;
  const IDENT_RE = /[A-Za-z_$][\w$]*/y;
  const IDENT_CHAR = /[\w$]/;

  function stickyMatch(re, text, at) {
    re.lastIndex = at;
    const m = re.exec(text);
    return m ? m[0] : null;
  }

  function scanString(text, start, quote) {
    let j = start + 1;
    while (j < text.length) {
      if (text[j] === '\\') j += 2;
      else if (text[j] === quote) return j + 1;
      else j += 1;
    }
    return text.length;
  }

  function codeTokenizer(lang) {
    const keywords = keywordsOf(lang);
    return Object.freeze({
      init: () => ({ block: null }),
      line(text, state) {
        const b = tokenBuilder();
        let block = (state && state.block) || null;
        let i = 0;
        while (i < text.length) {
          if (block) {
            const end = text.indexOf(block.end, i);
            const stop = end < 0 ? text.length : end + block.end.length;
            b.emit(block.cls, text.slice(i, stop));
            if (end >= 0) block = null;
            i = stop;
          } else if (lang.line.some((t) => text.startsWith(t, i))) {
            b.emit(TOKEN.comment, text.slice(i));
            i = text.length;
          } else if (lang.block.some(([open]) => text.startsWith(open, i))) {
            const [open, end, cls] = lang.block.find(([o]) => text.startsWith(o, i));
            b.emit(cls, open);
            block = { end, cls };
            i += open.length;
          } else if (lang.quotes.includes(text[i])) {
            const stop = scanString(text, i, text[i]);
            b.emit(TOKEN.string, text.slice(i, stop));
            i = stop;
          } else {
            i = scanWord(b, text, i, keywords);
          }
        }
        return { nodes: b.done(), state: { block } };
      },
    });
  }

  function scanWord(b, text, i, keywords) {
    const prev = i > 0 ? text[i - 1] : '';
    const num = IDENT_CHAR.test(prev) ? null : stickyMatch(NUMBER_RE, text, i);
    if (num) { b.emit(TOKEN.number, num); return i + num.length; }
    const word = stickyMatch(IDENT_RE, text, i);
    if (!word) { b.plain(text[i]); return i + 1; }
    const after = text[i + word.length];
    if (CONTROL_WORDS.has(word)) b.emit(TOKEN.control, word);
    else if (keywords.has(word)) b.emit(TOKEN.keyword, word);
    else if (after === '(') b.emit(TOKEN.fn, word);
    else if (/^[A-Z]/.test(word)) b.emit(TOKEN.type, word);
    else b.plain(word);
    return i + word.length;
  }

  const LANG_HINTS = Object.freeze([
    ['shell', /^#!.*\b(ba|z|da)?sh\b|^\s*(fi|esac|done)\s*$/m],
    ['python', /^#!.*python|^\s*def\s+\w+\(.*\)\s*(->.*)?:\s*$|^\s*(from\s+\S+\s+)?import\s+\w+.*$(?![;])|\bself\./m],
    ['rust', /^\s*(pub\s+)?fn\s+\w+|\blet\s+mut\b|^\s*impl\b/m],
    ['go', /^package\s+\w+\s*$|^func\s+(\(\w+\s+\*?\w+\)\s+)?\w+\(/m],
    ['kotlin', /^\s*(fun|val)\s+\w+/m],
    ['typescript', /:\s*(string|number|boolean|void|unknown)\b|^\s*(interface|type)\s+\w+|import\s+type\b|\bas\s+const\b/m],
    ['javascript', /\b(const|let|var)\s+[\w$]+\s*=|=>|\bfunction\b|\brequire\(/],
    ['clike', /#include\s*[<"]|\b(int|void)\s+main\s*\(|^\s*public\s+(static\s+)?class\b/m],
    ['css', /^[.#]?[\w-]+(\s*[,>+~]\s*[.#]?[\w-]+)*\s*\{[^}]*:\s*[^}]*;/m],
  ]);

  function guessLanguage(text) {
    const hit = LANG_HINTS.find(([, re]) => re.test(text));
    return hit ? hit[0] : 'generic';
  }

  const CODE_SIGNALS = Object.freeze([
    [/^#!/, 0.6],
    [/^\s*(export|import|const|let|var|function|class|return|public|private|def|fn|func|package)\b/m, 0.3],
    [/^\s*(import|export)\s.+(from\s+['"]|;\s*$)/m, 0.35],
    [/\b(const|let|var)\s+[\w$]+\s*(=|:)/, 0.3],
    [/^\s*(function|class|interface|enum|struct|trait)\s+\w+/m, 0.3],
    [/=>\s*[{(\w]/, 0.15],
    [/^\s*(def|class)\s+\w+.*:\s*$/m, 0.4],
    [/^\s*(pub\s+)?fn\s+\w+|\blet\s+mut\b|^package\s+\w+|^func\s+\w+/m, 0.4],
    [/#include\s*[<"]/, 0.5],
    [/;\s*$/m, 0.15],
    [/^\s*[}\]]\s*[;,)]?\s*$/m, 0.15],
    [/\)\s*\{\s*$/m, 0.2],
  ]);

  function codeScore(text) {
    const total = CODE_SIGNALS.reduce((sum, [re, weight]) => sum + (re.test(text) ? weight : 0), 0);
    return Math.min(MAX_CODE_SCORE, total);
  }

  const codeTokenizers = new Map();
  const tokenizerFor = (name) => {
    if (!codeTokenizers.has(name)) codeTokenizers.set(name, codeTokenizer(LANGS[name]));
    return codeTokenizers.get(name);
  };
  Object.keys(LANGS).forEach((name) => files.tokenizers.register('code:' + name, tokenizerFor(name)));
  files.tokenizers.register('code', tokenizerFor('generic'));
  files.tokenizers.register('css', tokenizerFor('css'));

  // Tokenizer for a detection: the family's own, else the language guessed from the text.
  files.tokenizerFor = function tokenizerForDetection(detection, text) {
    const family = detection && detection.family;
    const known = family && tokenizers.has(family) && family !== 'code';
    return known ? files.tokenizers.get(family) : tokenizerFor(guessLanguage(text));
  };

  files.registry.register({
    id: 'code',
    title: 'Code',
    families: ['code', 'css'],
    restriction: RESTRICTION.TEXT,
    sniff(sample) {
      if (!sample.isText || !sample.text) return null;
      const score = codeScore(sample.text);
      if (score < MIN_CODE_SCORE) return null;
      return { family: 'code', score, label: 'Code (' + LANGS[guessLanguage(sample.text)].label + ')' };
    },
    render(ctx, host, file, opts) {
      const sample = files.source(file).text(files.DEFAULT_LIMIT_BYTES).text;
      return renderLines(ctx, host, file, opts, files.tokenizerFor(opts.detection, sample), 'Code content');
    },
  });
})(window.Fam = window.Fam || {});
