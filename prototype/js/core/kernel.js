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

  const INVISIBLE = /[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F-\u009F\u061C\u200B-\u200F\u202A-\u202E\u2060-\u2064\u2066-\u2069\uFEFF]/g;
  Fam.text = {
    safe(str) {
      return String(str).replace(INVISIBLE, (c) => '<U+' + c.charCodeAt(0).toString(16).toUpperCase().padStart(4, '0') + '>');
    },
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
