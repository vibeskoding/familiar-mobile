(function (Fam) {
  'use strict';
  // Simulated clock. One real interval drives it, only while playing. Timers are kept in a list sorted by due time:
  // insertion O(n) (n = pending timers, tens), pop O(1).
  const DRIVER_MS = 100;
  const MAX_STEPS_PER_ADVANCE = 100000;
  const base = Date.parse(Fam.config.clockBaseIso);

  let t = base;
  let speed = 1;
  let playing = true;
  let driver = null;
  let lastReal = 0;
  let seq = 0;
  let lastMinute = Math.floor(base / Fam.MS.minute);
  let queue = [];

  function insert(entry) {
    let i = queue.length;
    while (i > 0 && (queue[i - 1].due > entry.due || (queue[i - 1].due === entry.due && queue[i - 1].seq > entry.seq))) i -= 1;
    queue.splice(i, 0, entry);
  }

  function schedule(ms, fn, repeat, owner) {
    if (!(ms >= 0)) throw new Error('clock: invalid delay ' + ms);
    seq += 1;
    const entry = { due: t + ms, seq, fn, interval: repeat ? Math.max(1, ms) : 0, owner: owner || null, live: true };
    insert(entry);
    return { cancel() { if (entry.live) { entry.live = false; queue = queue.filter((e) => e !== entry); } } };
  }

  function emitMinute() {
    const m = Math.floor(t / Fam.MS.minute);
    if (m !== lastMinute) { lastMinute = m; Fam.bus.emit('clock:minute', { now: t }); }
  }

  function advance(ms) {
    const target = t + ms;
    let steps = 0;
    while (queue.length && queue[0].due <= target) {
      steps += 1;
      if (steps > MAX_STEPS_PER_ADVANCE) throw new Error('clock: runaway timers');
      const e = queue.shift();
      t = Math.max(t, e.due);
      if (e.interval) { e.due += e.interval; seq += 1; e.seq = seq; insert(e); } else { e.live = false; }
      e.fn();
    }
    t = Math.max(t, target);
    emitMinute();
  }

  function tick() {
    const now = performance.now();
    const delta = now - lastReal;
    lastReal = now;
    advance(delta * speed);
  }

  function startDriver() {
    if (driver !== null || !playing || speed <= 0) return;
    lastReal = performance.now();
    driver = setInterval(tick, DRIVER_MS);
  }

  function stopDriver() {
    if (driver !== null) { clearInterval(driver); driver = null; }
  }

  Fam.clock = {
    now() { return t; },
    after(ms, fn, owner) { return schedule(ms, fn, false, owner); },
    every(ms, fn, owner) { return schedule(ms, fn, true, owner); },
    scope() {
      const handles = new Set();
      const track = (h) => { handles.add(h); return h; };
      return {
        after(ms, fn) {
          const h = track(Fam.clock.after(ms, () => { handles.delete(h); fn(); }));
          return h;
        },
        every(ms, fn) { return track(Fam.clock.every(ms, fn)); },
        cancelAll() { handles.forEach((h) => h.cancel()); handles.clear(); },
        get size() { return handles.size; },
      };
    },
    play() { playing = true; startDriver(); Fam.bus.emit('clock:play'); },
    pause() { playing = false; stopDriver(); Fam.bus.emit('clock:pause'); },
    setSpeed(n) { speed = n; stopDriver(); startDriver(); Fam.bus.emit('clock:speed', { speed: n }); },
    advance(ms) { if (ms > 0) advance(ms); },
    reset() {
      stopDriver();
      queue.forEach((e) => { e.live = false; });
      queue = [];
      t = base;
      lastMinute = Math.floor(base / Fam.MS.minute);
      speed = 1;
      playing = true;
      startDriver();
      Fam.bus.emit('clock:reset');
    },
    isPlaying() { return playing; },
    speed() { return speed; },
    stats() { return { now: t, speed, paused: !playing, pending: queue.length, realTimers: driver === null ? 0 : 1 }; },
  };
  Fam.onBoot(startDriver);
}(window.Fam = window.Fam || {}));
