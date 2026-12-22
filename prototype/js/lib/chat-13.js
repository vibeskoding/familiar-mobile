(function (Fam) {
  'use strict';
  // chat-13: context window usage per session (addendum T2). Owner b07b-composer.
  //
  // Public API (Fam.lib.chat.context), all pure and O(1):
  //   get(sessionId) -> {used, limit, share}   tokens used, window size, share 0..1; stored under `context.<sessionId>`,
  //                                            seeded for s01, s02, s05, s14, a stable 20-60 % derived from the id otherwise; `limit` is the
  //                                            session's model window (1M tokens on the seeded models, SPK-43), never a fixed 95 % rule
  //   set(sessionId, used)                     writes the store (subscribers of `context.<sessionId>` redraw)
  //   thresholds                               {WARN: .80, DANGER: .95} (ring tones only: the CLI compacts at turn start, the phone never does)
  //   toneOf(share) -> 'ok' | 'warn' | 'danger'
  //   percent(share) -> whole percent; format(tokens) -> "124k" or "1M"; describe(info) -> "Context 62 % used"
  //   ring(info) -> {el, update(info)}         the 16 px SVG ring (stroke = share, colour = tone); styled in chat-13.css
  //   compact(sessionId, {auto}) -> Promise    runs chat-09's compaction turn (turns.compact)
  const SVG_NS = 'http://www.w3.org/2000/svg';
  Fam.lib.chat = Fam.lib.chat || {};

  const CONTEXT_LIMIT = 1000000; // window of the seeded models
  const THRESHOLDS = Object.freeze({ WARN: 0.8, DANGER: 0.95 });
  const SEED_USED = Object.freeze({ s01: 620000, s14: 880000, s05: 310000, s02: 960000 });
  const DERIVED_MIN_SHARE = 0.2;
  const DERIVED_SPAN = 0.4;
  const TOKEN_STEP = 1000;
  const MILLION = 1000000;
  const HASH_PRIME = 16777619;
  const HASH_OFFSET = 2166136261;
  const HASH_RANGE = 4294967296;
  const PERCENT = 100;
  const RING_VIEW = 16;
  const RING_STROKE = 2.5;
  const RING_RADIUS = (RING_VIEW - RING_STROKE) / 2;
  const RING_CENTER = RING_VIEW / 2;
  const PATH_LENGTH = 1;

  const pathOf = (sessionId) => 'context.' + sessionId;
  const clamp01 = (n) => Math.min(1, Math.max(0, n));

  /** FNV-1a of the id, as a fraction in [0, 1). O(len). */
  function hashFraction(id) {
    let hash = HASH_OFFSET;
    for (let i = 0; i < id.length; i += 1) hash = Math.imul(hash ^ id.charCodeAt(i), HASH_PRIME) >>> 0;
    return hash / HASH_RANGE;
  }

  function defaultUsed(sessionId) {
    if (SEED_USED[sessionId] !== undefined) return SEED_USED[sessionId];
    const share = DERIVED_MIN_SHARE + hashFraction(String(sessionId)) * DERIVED_SPAN;
    return Math.round((share * CONTEXT_LIMIT) / TOKEN_STEP) * TOKEN_STEP;
  }

  function get(sessionId) {
    const stored = Fam.store.get(pathOf(sessionId));
    const limit = (stored && stored.limit) || CONTEXT_LIMIT;
    const used = stored && Number.isFinite(stored.used) ? stored.used : defaultUsed(sessionId);
    return { used, limit, share: clamp01(used / limit) };
  }

  function set(sessionId, used) {
    const limit = get(sessionId).limit;
    Fam.store.set(pathOf(sessionId), { used: Math.max(0, Math.round(used)), limit });
  }

  function toneOf(share) {
    if (share >= THRESHOLDS.DANGER) return 'danger';
    return share >= THRESHOLDS.WARN ? 'warn' : 'ok';
  }

  const percent = (share) => Math.round(share * PERCENT);

  /** 124000 -> "124k", 1500 -> "1.5k", 900 -> "900", 1000000 -> "1M". */
  function format(tokens) {
    if (tokens >= MILLION) return String(Math.round(tokens / (MILLION / 10)) / 10) + 'M';
    if (tokens < TOKEN_STEP) return String(tokens);
    const k = tokens / TOKEN_STEP;
    return (k >= 10 ? String(Math.round(k)) : String(Math.round(k * 10) / 10)) + 'k';
  }

  const describe = (info) => 'Context ' + percent(info.share) + ' % used';

  const svgEl = (name, attrs) => {
    const el = document.createElementNS(SVG_NS, name);
    Object.keys(attrs).forEach((key) => el.setAttribute(key, attrs[key]));
    return el;
  };

  /** A 16 px ring: a track and an arc that starts at 12 o'clock and fills clockwise. The arc length uses pathLength 1. */
  function ring(info) {
    const circle = (cls) => svgEl('circle', {
      class: cls, cx: RING_CENTER, cy: RING_CENTER, r: RING_RADIUS, fill: 'none', 'stroke-width': RING_STROKE, pathLength: PATH_LENGTH,
    });
    const fill = circle('chat13-ring__fill');
    fill.setAttribute('stroke-dasharray', PATH_LENGTH + ' ' + PATH_LENGTH);
    fill.setAttribute('transform', 'rotate(-90 ' + RING_CENTER + ' ' + RING_CENTER + ')');
    const el = svgEl('svg', { class: 'chat13-ring', viewBox: '0 0 ' + RING_VIEW + ' ' + RING_VIEW, width: RING_VIEW, height: RING_VIEW, 'aria-hidden': 'true', focusable: 'false' });
    el.append(circle('chat13-ring__track'), fill);
    function update(next) {
      fill.setAttribute('stroke-dashoffset', String(PATH_LENGTH - next.share));
      el.dataset.tone = toneOf(next.share);
    }
    update(info);
    return { el, update };
  }

  /** Runs chat-09's compaction turn. Resolves {ok: true, before, after} or {ok: false, reason: 'working' | 'read-only' | 'missing' | 'stopped'}. */
  function compact(sessionId, opts) {
    return Fam.lib.chat.turns.compact(sessionId, opts);
  }

  Fam.lib.chat.context = { get, set, thresholds: THRESHOLDS, toneOf, percent, format, describe, ring, compact, LIMIT: CONTEXT_LIMIT };
}(window.Fam = window.Fam || {}));
