(function (Fam) {
  'use strict';

  Fam.config = Object.freeze({
    breakpoints: Object.freeze({ medium: 600, expanded: 840, large: 1200 }),
    heightCompactBelow: 480,
    heightMediumBelow: 900,
    capContent: 720,
    capSheet: 640,
    capDialog: 560,
    railWidth: 64,
    barHeight: 64,
    barHeightCompact: 48,
    appbarHeight: 56,
    appbarHeights: Object.freeze({ compact: 48, medium: 48, expanded: 48, large: 48 }), // decision #66: 48 dp at every window size
    appbarHeightCompact: 40,
    statusbarHeight: 24,
    softKeyboardHeight: 280, // the simulated on-screen keyboard (panel toggle): the window shrinks by this much, like adjustResize
    listPaneWidth: 360,
    listPaneWidthLarge: 320,
    supportMinWidth: 280,
    supportShare: 0.3,
    hingeSize: 16,
    listGlyphCount: 14,
    sidebarWidth: 320,
    railCollapsedWidth: 64,
    fabClearance: 88,
    supportChatMin: 400,
    supportHeaderHeight: 40,
    drawerShare: 0.85,
    drawerMaxWidth: 360,
    edgeSwipeZone: 20,
    edgeSwipeDistance: 48,
    tzOffsetMin: 420,
    clockBaseIso: '2026-12-21T14:00:00+07:00',
    skeletonDelayMs: 300,
    undoWindowMs: 60000,
    headsUpMs: 5000,
    longPressMs: 500,
    toastMs: 4000,
    minWindowWidth: 300,
    minWindowHeight: 360,
  });

  const MS_MINUTE = 60000;
  const MS_HOUR = 3600000;
  const MS_DAY = 86400000;
  const JUST_NOW_MS = 45000;
  const MS_PER_MIN_UNIT = 60000;
  const TOKENS_PER_K = 1000;
  const MS_PER_SECOND = 1000;
  const SECONDS_PER_MINUTE = 60;
  const MINUTES_PER_HOUR = 60;
  const PRECISE_BELOW_MS = 10000;
  const HOURS_PER_DAY = 24;

  let idCounter = 0;
  Fam.id = function id(prefix) {
    idCounter += 1;
    return (prefix || 'fam') + '-' + idCounter;
  };

  const SVG_NS = 'http://www.w3.org/2000/svg';

  function appendChild(el, child) {
    if (child === null || child === undefined || child === false) return;
    if (Array.isArray(child)) { child.forEach((c) => appendChild(el, c)); return; }
    el.append(child instanceof Node ? child : document.createTextNode(String(child)));
  }

  function applyProps(el, props) {
    Object.keys(props).forEach((key) => {
      const value = props[key];
      if (value === null || value === undefined || value === false) return;
      if (key === 'class') {
        const cls = Array.isArray(value) ? value.filter(Boolean).join(' ') : value;
        if (cls) el.setAttribute('class', cls);
      } else if (key === 'dataset') {
        Object.keys(value).forEach((k) => { if (value[k] !== null && value[k] !== undefined) el.dataset[k] = value[k]; });
      } else if (key === 'aria') {
        Object.keys(value).forEach((k) => { if (value[k] !== null && value[k] !== undefined) el.setAttribute('aria-' + k, String(value[k])); });
      } else if (key === 'on') {
        Object.keys(value).forEach((type) => el.addEventListener(type, value[type]));
      } else if (key === 'text') {
        el.textContent = value;
      } else if (key === 'value' || key === 'checked' || key === 'disabled' || key === 'selected') {
        el[key] = value;
        if (key === 'disabled' && value) el.setAttribute('disabled', '');
      } else {
        el.setAttribute(key, value === true ? '' : String(value));
      }
    });
  }

  Fam.h = function h(tag, props) {
    const svg = tag.indexOf('svg:') === 0;
    const el = svg ? document.createElementNS(SVG_NS, tag.slice(4)) : document.createElement(tag);
    let children = Array.prototype.slice.call(arguments, 2);
    if (props !== undefined && props !== null) {
      const isProps = typeof props === 'object' && !(props instanceof Node) && !Array.isArray(props);
      if (isProps) applyProps(el, props); else children = [props].concat(children);
    }
    children.forEach((child) => appendChild(el, child));
    return el;
  };

  Fam.clear = function clear(el) {
    while (el.firstChild) el.removeChild(el.firstChild);
    return el;
  };

  const pad2 = (n) => String(n).padStart(2, '0');
  function zoned(ts) { return new Date(ts + Fam.config.tzOffsetMin * MS_MINUTE); }

  Fam.format = {
    age(ts) {
      const diff = Fam.clock.now() - ts;
      if (diff < JUST_NOW_MS) return 'just now';
      if (diff < MS_HOUR) return Math.max(1, Math.round(diff / MS_PER_MIN_UNIT)) + ' min ago';
      if (diff < MS_DAY) return Math.floor(diff / MS_HOUR) + ' h ago';
      if (diff < 2 * MS_DAY) return 'yesterday';
      return Math.floor(diff / MS_DAY) + ' d ago';
    },
    time(ts) { const d = zoned(ts); return pad2(d.getUTCHours()) + ':' + pad2(d.getUTCMinutes()); },
    date(ts) { const d = zoned(ts); return d.getUTCFullYear() + '-' + pad2(d.getUTCMonth() + 1) + '-' + pad2(d.getUTCDate()); },
    dateTime(ts) { return Fam.format.date(ts) + ' ' + Fam.format.time(ts); },
    bytes(n) {
      const units = ['B', 'KiB', 'MiB', 'GiB'];
      let v = n;
      let i = 0;
      while (v >= 1024 && i < units.length - 1) { v /= 1024; i += 1; }
      return (i === 0 ? String(v) : v.toFixed(v < 10 ? 1 : 0)) + ' ' + units[i];
    },
    count(n, noun) { return n + ' ' + noun + (n === 1 ? '' : 's'); },
    // Token counts (decision #63): integer below 1,000, then one decimal in k, then in M; never "1000.0k"; null, NaN and negatives read 0.
    tokens(n) {
      const v = Math.max(0, Math.round(Number(n) || 0));
      if (v < TOKENS_PER_K) return String(v);
      const k = Math.round(v / (TOKENS_PER_K / 10)) / 10;
      return k < TOKENS_PER_K ? k.toFixed(1) + 'k' : (v / (TOKENS_PER_K * TOKENS_PER_K)).toFixed(1) + 'M';
    },
    // Elapsed time: "18s" below a minute, "59m 59s" below an hour, "3h 0m" from an hour, "3d 4h" from a day (whole seconds, floored; null, NaN and negatives read 0s).
    // {precise: true} shows one decimal below 10 s ("2.1s", for tool timings); {compact: true} drops zero seconds ("2m" instead of "2m 0s").
    duration(ms, opts) {
      const o = opts || {};
      const raw = Math.max(0, Number(ms) || 0);
      if (o.precise && raw < PRECISE_BELOW_MS) return (Math.floor(raw / 100) / 10).toFixed(1) + 's';
      const total = Math.floor(raw / MS_PER_SECOND);
      const minutes = Math.floor(total / SECONDS_PER_MINUTE);
      if (minutes === 0) return total + 's';
      if (minutes < MINUTES_PER_HOUR) {
        const rest = total % SECONDS_PER_MINUTE;
        return minutes + 'm' + (rest || !o.compact ? ' ' + rest + 's' : '');
      }
      const hours = Math.floor(minutes / MINUTES_PER_HOUR);
      if (hours >= HOURS_PER_DAY) return Math.floor(hours / HOURS_PER_DAY) + 'd ' + (hours % HOURS_PER_DAY) + 'h';
      return hours + 'h ' + (minutes % MINUTES_PER_HOUR) + 'm';
    },
  };

  Fam.path = {
    basename(p) { const s = String(p).replace(/\/+$/, ''); return s.slice(s.lastIndexOf('/') + 1) || '/'; },
    dirname(p) {
      const s = String(p).replace(/\/+$/, '');
      const i = s.lastIndexOf('/');
      return i <= 0 ? '/' : s.slice(0, i);
    },
    join() {
      const parts = Array.prototype.slice.call(arguments).filter((x) => x !== '');
      return parts.join('/').replace(/\/{2,}/g, '/');
    },
    isInside(child, parents) {
      return parents.some((p) => {
        const base = String(p).replace(/\/+$/, '');
        return child === base || child.indexOf(base + '/') === 0;
      });
    },
    shorten(p, max) {
      if (p.length <= max) return p;
      const keep = Math.max(1, max - 1);
      return '…' + p.slice(p.length - keep);
    },
  };

  Fam.b64 = {
    encode(str) {
      const bytes = new TextEncoder().encode(str);
      let bin = '';
      bytes.forEach((b) => { bin += String.fromCharCode(b); });
      return btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
    },
    decode(s) {
      const std = s.replace(/-/g, '+').replace(/_/g, '/');
      const bin = atob(std + '==='.slice((std.length + 3) % 4));
      return new TextDecoder().decode(Uint8Array.from(bin, (c) => c.charCodeAt(0)));
    },
  };

  // The one set of characters that hide or reorder text, for every place a person reads, approves or copies from: controls (tab and line feed
  // stay), lone carriage returns, line and paragraph separators, everything Unicode calls default ignorable (soft hyphen, fillers, zero-width,
  // bidi, tag and variation characters), the blank Braille cell and the interlinear marks.
  const HIDDEN = '(?![\\t\\n])[\\p{Cc}\\p{Default_Ignorable_Code_Point}\\u2028\\u2029\\u2800\\uFFF9-\\uFFFB]';
  // An emoji keeps the joiners and selectors that make it: a keycap, a joined sequence, and the flags of England, Scotland and Wales, the only
  // ones spelt with tag characters.
  const PICTURE = '\\p{Extended_Pictographic}(?:[\\uFE0E\\uFE0F]|\\p{Emoji_Modifier})?';
  const FLAG = '\\u{1F3F4}\\u{E0067}\\u{E0062}(?:\\u{E0065}\\u{E006E}\\u{E0067}|\\u{E0073}\\u{E0063}\\u{E0074}|\\u{E0077}\\u{E006C}\\u{E0073})\\u{E007F}';
  const EMOJI = FLAG + '|[0-9#*]\\uFE0F\\u20E3|' + PICTURE + '(?:\\u200D' + PICTURE + ')*';
  const EMOJI_OR_HIDDEN = new RegExp(EMOJI + '|(' + HIDDEN + ')', 'gu');
  // Where the zero-width joiner and non-joiner are spelling, after the context rules of UAX #31 (2.3.1): between two letters of one cursive script,
  // or right beside a virama inside a word of an Indic script (Malayalam also ends words with virama and joiner). One rule is wider than UAX #31:
  // the letter before a non-joiner may be one that never joins on its left, since Persian is typed that way. Two joiners in a row are never spelling.
  const CURSIVE = ['Arabic', 'Syriac', 'Nko', 'Mongolian', 'Adlam', 'Hanifi_Rohingya'];
  const INDIC = ['Devanagari', 'Bengali', 'Gurmukhi', 'Gujarati', 'Oriya', 'Tamil', 'Telugu', 'Kannada', 'Malayalam', 'Sinhala', 'Khmer', 'Myanmar'];
  const VIRAMA = '[\\u094D\\u09CD\\u0A4D\\u0ACD\\u0B4D\\u0BCD\\u0C4D\\u0CCD\\u0D4D\\u0DCA\\u17D2\\u1039]';
  const letterOf = (script) => '(?=\\p{L})\\p{Script_Extensions=' + script + '}';
  // The joiner is matched first and the text around it only then, so each run of marks is read at most twice: O(length) in all.
  const JOINER = '[\\u200C\\u200D]';
  const JOINERS = CURSIVE.map((script) => JOINER + '(?<=' + letterOf(script) + '\\p{M}*' + JOINER + ')(?=\\p{M}*' + letterOf(script) + ')')
    .concat(INDIC.flatMap((script) => [
      JOINER + '(?<=' + letterOf(script) + '\\p{M}*' + VIRAMA + JOINER + ')(?=\\p{M}*' + letterOf(script) + ')',
      JOINER + '(?<=' + letterOf(script) + '\\p{M}*' + JOINER + ')(?=' + VIRAMA + '\\p{M}*' + letterOf(script) + ')',
    ]), '\\u200D(?<=' + letterOf('Malayalam') + '\\p{M}*' + VIRAMA + '\\u200D)(?!\\p{M}|' + JOINER + ')').join('|');
  const SPELT_OR_HIDDEN = new RegExp(EMOJI + '|' + JOINERS + '|(' + HIDDEN + ')', 'gu');
  const HEX_RADIX = 16;
  const HEX_MIN_DIGITS = 4;
  const written = (str, pattern) => String(str).replace(/\r\n/g, '\n')
    .replace(pattern, (match, hidden) => (hidden === undefined ? match : '<U+' + Fam.text.hexOf(hidden) + '>'));
  Fam.text = {
    /** The text cut at its hidden characters: [{text} | {hidden: the character}] in order. O(length). */
    pieces(str) {
      const source = String(str);
      const out = [];
      let last = 0;
      for (const match of source.matchAll(EMOJI_OR_HIDDEN)) {
        if (match[1] === undefined) continue;
        if (match.index > last) out.push({ text: source.slice(last, match.index) });
        out.push({ hidden: match[1] });
        last = match.index + match[1].length;
      }
      if (last < source.length) out.push({ text: source.slice(last) });
      return out;
    },
    /**
     * Text to show or copy: Windows line ends as line feeds, every hidden character as <U+202E>. For all that a person decides on (the input of a
     * tool, a card, an address, a path) and for names. Applying it twice changes nothing. O(length).
     */
    safe(str) { return written(str, EMOJI_OR_HIDDEN); },
    /** The same for text that is read or copied (prose, code, program output): a joiner that is part of the spelling of a word stays. O(length). */
    prose(str) { return written(str, SPELT_OR_HIDDEN); },
    /** `str` without the line feeds at its end. O(their number): /\n+$/ takes quadratic time on a long run of them inside a text. */
    trimEndLines(str) {
      const source = String(str);
      let end = source.length;
      while (end > 0 && source[end - 1] === '\n') end -= 1;
      return source.slice(0, end);
    },
    /** The code point of a character in hexadecimal, at least four digits. */
    hexOf(char) { return char.codePointAt(0).toString(HEX_RADIX).toUpperCase().padStart(HEX_MIN_DIGITS, '0'); },
    truncate(str, max) {
      const chars = Array.from(String(str));
      return chars.length <= max ? String(str) : chars.slice(0, Math.max(1, max - 1)).join('') + '…';
    },
  };

  Fam.shallowEqual = function shallowEqual(a, b) {
    if (Object.is(a, b)) return true;
    if (!a || !b || typeof a !== 'object' || typeof b !== 'object') return false;
    const ka = Object.keys(a);
    if (ka.length !== Object.keys(b).length) return false;
    return ka.every((k) => Object.is(a[k], b[k]));
  };

  Fam.deepFreeze = function deepFreeze(o) {
    if (o && typeof o === 'object' && !Object.isFrozen(o)) {
      Object.freeze(o);
      Object.keys(o).forEach((k) => deepFreeze(o[k]));
    }
    return o;
  };

  Fam.clone = function clone(o) { return o === undefined ? undefined : JSON.parse(JSON.stringify(o)); };

  Fam.lib = Fam.lib || {};
  Fam.MS = Object.freeze({ minute: MS_MINUTE, hour: MS_HOUR, day: MS_DAY });
  Fam.onBootHooks = [];
  Fam.onBoot = function onBoot(fn) { Fam.onBootHooks.push(fn); };
}(window.Fam = window.Fam || {}));
