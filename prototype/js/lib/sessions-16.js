(function (Fam) {
  'use strict';
  /*
   * sessions-16: the prompt-cache clock (H-02, DEC-146, DEC-156, US-164). Exposes Fam.lib.sessions.cacheClock. Pure, no store access.
   *
   *   cacheClock.compute(entries, {now, working}) -> {state: 'hidden'|'warm'|'cooling'|'cold', minutes, ttlMs}
   *       A REAL reply is an assistant entry that is not a sidechain, not an error reply (`error`) and not synthetic. Its `cache` is
   *       {ttl: '1h'|'5m', tokens}; an unknown ttl is five minutes. The clock is hidden when there is nothing to show: no real reply, a real reply
   *       without cache tokens, a compaction after it, or only error replies.
   *       Working turn: the full lifetime of the last real reply's TTL, warm, never cooling or cold, even past the TTL (the turn's own requests
   *       refresh the cache); a real reply without a timestamp counts too (the default lifetime).
   *       Idle: elapsed = max(0, now - ts of the last real reply); left = ttl - elapsed; minutes = ceil(left / 60 s) while above 0, else 0;
   *       warm above one fifth of the TTL, cooling in the last fifth, cold at 0 or below. An error reply of a failed or stopped turn never counts.
   *   cacheClock.describe(result) -> "Prompt cache: 4 minutes left" | "Prompt cache: cold"
   * Complexity: O(n) backward scan that stops at the last real reply.
   */
  Fam.lib = Fam.lib || {};
  Fam.lib.sessions = Fam.lib.sessions || {};

  const MS_MINUTE = 60000;
  const TTL_MS = Object.freeze({ '1h': 60 * MS_MINUTE, '5m': 5 * MS_MINUTE });
  const DEFAULT_TTL_MS = TTL_MS['5m'];
  const COOLING_SHARE = 0.2;
  const HIDDEN = Object.freeze({ state: 'hidden', minutes: null, ttlMs: null });

  const isReal = (e) => e.type === 'assistant' && !e.sidechain && !e.error && !e.synthetic;

  function compute(entries, opts) {
    const list = entries || [];
    let compacted = false;
    for (let i = list.length - 1; i >= 0; i -= 1) {
      const e = list[i];
      if (e.type === 'compaction') { compacted = true; continue; }
      if (!isReal(e)) continue;
      if (compacted || !e.cache || !(e.cache.tokens > 0)) return HIDDEN;
      const ttlMs = TTL_MS[e.cache.ttl] || DEFAULT_TTL_MS;
      if (opts.working) return { state: 'warm', minutes: Math.ceil(ttlMs / MS_MINUTE), ttlMs };
      if (!Number.isFinite(e.ts)) return HIDDEN;
      const left = ttlMs - Math.max(0, opts.now - e.ts);
      if (left <= 0) return { state: 'cold', minutes: 0, ttlMs };
      return { state: left > ttlMs * COOLING_SHARE ? 'warm' : 'cooling', minutes: Math.ceil(left / MS_MINUTE), ttlMs };
    }
    return HIDDEN;
  }

  const describe = (result) => (result.state === 'cold' ? 'Prompt cache: cold' : 'Prompt cache: ' + result.minutes + (result.minutes === 1 ? ' minute' : ' minutes') + ' left');

  // The CLI's `promptCacheTtl` user setting of a computer ('5m' | '1h'; needs CLI 2.1.242), or null when nobody chose one.
  const SETTING = 'promptCacheTtl';
  function settingOf(computerId) {
    const value = computerId ? Fam.store.get('ui.agentConfig.' + computerId + '.' + SETTING) : null;
    return value && Object.hasOwn(TTL_MS, value) ? value : null;
  }

  Fam.lib.sessions.cacheClock = { compute, describe, settingOf, SETTING, TTL_MS, DEFAULT_TTL_MS };
}(window.Fam = window.Fam || {}));
