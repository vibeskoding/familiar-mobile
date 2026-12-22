(function (Fam) {
  'use strict';
  // system-02: biometric flow helper and app-lock timing rule (owner b15-sys-lib).
  //   Fam.lib.system.confirmBiometric({title?, subtitle, allowCredential?, method?:'credential'}) -> Promise<Result>
  //   Fam.lib.system.lockPolicy.shouldLock({backgroundedAt, now?}) -> boolean
  // Every Allow / Submit / Approve goes through confirmBiometric. There is no skip option, and the app-lock grace
  // period is never read here: a grace only decides whether the app locks after background, never an approval.

  const DEFAULT_TITLE = 'Confirm it\u2019s you';
  const SUBTITLE_MAX_CHARS = 240;
  const MS_PER_MINUTE = 60000;
  const DEFAULT_LOCK_AFTER_MIN = 5;

  const OUTCOME = Object.freeze({
    success: 'success',
    credential: 'credential',
    failure: 'failure',
    lockout: 'lockout',
    cancelled: 'cancelled',
  });
  const REASON_OF = Object.freeze({
    failure: 'failed', lockout: 'lockout', cancelled: 'cancelled',
  });

  const pending = new Set(); // resolvers of prompts that are open or waiting; settled on app reset
  let tail = Promise.resolve(); // serialises prompts: one system prompt at a time

  function result(outcome) {
    const ok = outcome === OUTCOME.success || outcome === OUTCOME.credential;
    const out = { ok, outcome };
    if (ok) out.method = outcome === OUTCOME.success ? 'biometric' : 'credential';
    else out.reason = REASON_OF[outcome];
    return Object.freeze(out);
  }

  // Maps the raw answer of Fam.biometric.prompt to a Result. Only an explicit ok === true with a known method counts
  // as success; anything else fails closed. A prompt closed with no answer (Esc, scrim, Close) is a cancel.
  function normalise(raw) {
    if (raw === undefined || raw === null) return result(OUTCOME.cancelled);
    if (raw.ok !== true) {
      if (raw.reason === 'lockout') return result(OUTCOME.lockout);
      if (raw.reason === 'cancelled') return result(OUTCOME.cancelled);
      return result(OUTCOME.failure);
    }
    if (raw.method === 'biometric') return result(OUTCOME.success);
    if (raw.method === 'credential') return result(OUTCOME.credential);
    return result(OUTCOME.failure);
  }

  function buildRequest(opts) {
    const o = opts || {};
    return {
      title: o.title ? Fam.text.safe(o.title) : DEFAULT_TITLE,
      subtitle: Fam.text.truncate(Fam.text.safe(o.subtitle || ''), SUBTITLE_MAX_CHARS),
      allowCredential: o.allowCredential !== false,
      method: o.method === 'credential' ? 'credential' : 'biometric',
    };
  }

  function openPrompt(request) {
    return new Promise((resolve) => {
      const api = Fam.biometric;
      if (!api || typeof api.prompt !== 'function') { resolve(result(OUTCOME.failure)); return; }
      resolve(api.prompt(request));
    }).then(normalise, () => result(OUTCOME.failure));
  }

  function confirmBiometric(opts) {
    const request = buildRequest(opts);
    return new Promise((resolve) => {
      pending.add(resolve);
      const run = tail.then(() => (pending.has(resolve) ? openPrompt(request) : result(OUTCOME.cancelled)));
      tail = run.then(() => undefined);
      run.then((res) => { pending.delete(resolve); resolve(res); });
    });
  }

  // After an app reset a prompt that was open is gone: settle it as cancelled so no card stays "Sending".
  function settleAllCancelled() {
    const cancelled = result(OUTCOME.cancelled);
    pending.forEach((resolve) => resolve(cancelled));
    pending.clear();
    tail = Promise.resolve();
  }

  // App lock timing. Reads app.appLock (default on) and app.lockAfterMin (minutes, default 5) from the store.
  // Time since the app went to background; exactly the grace counts as expired, and a clock that went backwards
  // locks (fail closed).
  const lockPolicy = {
    graceMs() {
      const min = Fam.store.get('app.lockAfterMin');
      return (Number.isFinite(min) && min >= 0 ? min : DEFAULT_LOCK_AFTER_MIN) * MS_PER_MINUTE;
    },
    isEnabled() { return Fam.store.get('app.appLock') !== false; },
    shouldLock({ backgroundedAt, now }) {
      if (!lockPolicy.isEnabled()) return false;
      if (!Number.isFinite(backgroundedAt)) return true;
      const elapsed = (Number.isFinite(now) ? now : Fam.clock.now()) - backgroundedAt;
      return elapsed < 0 || elapsed >= lockPolicy.graceMs();
    },
  };

  Fam.lib = Fam.lib || {};
  Fam.lib.system = Object.assign(Fam.lib.system || {}, {
    confirmBiometric,
    lockPolicy,
    BIOMETRIC_OUTCOME: OUTCOME,
  });
  Fam.bus.on('app:before-reset', settleAllCancelled);
}(window.Fam = window.Fam || {}));
