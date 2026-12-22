(function (Fam) {
  'use strict';
  // SC-66 Connection banner and status chip. The banner and chip are built by Fam.lib.system (js/lib/system-03.js);
  // this file registers the screen (kind 'banner', usable by the shell) and the scripts IS-04 and IS-04b.
  const STUDIO = 'c-studio';
  const TRAVEL = 'c-travel';
  const SHADE_ID_PATH = 'ui.SC-66.shadeId';

  // IS-04 timeline in simulated ms after the start (SPEC E).
  const AT = Object.freeze({ drop: 0, heartbeatLost: 1000, attempt2: 3000, attempt3: 7000, staleMinute: 9000, restore: 11900 });
  const AWAY_MS = 6 * Fam.MS.minute;
  const BLOCK_MS = AT.restore + 100;
  const DROP_REASON = 'Keep-alive timed out: no answer for 15 s';
  const TRAVEL_CONNECT_MS = 1000;
  const TRAVEL_FAILED_ATTEMPTS = 3;

  const sys = () => Fam.lib.system;

  // Puts a computer back in a known state without emitting connection events (scripts are idempotent).
  function resetComputer(id, patch) {
    if (Fam.store.get('computers').some((c) => c.id === id)) Fam.store.patchById('computers', id, patch);
  }

  function cancelShade() {
    const id = Fam.store.get(SHADE_ID_PATH);
    if (id) Fam.notify.cancel(id);
    Fam.store.set(SHADE_ID_PATH, null);
  }

  function postShade() {
    cancelShade();
    Fam.store.set(SHADE_ID_PATH, Fam.notify.post('SC-46', { computerId: STUDIO }));
  }

  Fam.scripts.register('IS-04', {
    title: 'Drop the connection',
    description: 'Connection lost, reconnecting (attempts 1 to 3, VPN hint), restored on Tailscale after a 6 min gap.',
    run(api) {
      cancelShade();
      resetComputer(STUDIO, { status: 'connected', attempt: 0, routeInUse: 'lan' });
      sys().block(STUDIO, BLOCK_MS);
      sys().setConnection(STUDIO, { status: 'reconnecting', attempt: 1, reason: DROP_REASON });
      api.say('Connection to Studio desktop lost. Reconnecting, attempt 1.');
      api.at(AT.heartbeatLost, () => { postShade(); api.say('Connection-lost notification posted.'); });
      api.at(AT.attempt2, () => sys().setConnection(STUDIO, { status: 'reconnecting', attempt: 2 }));
      api.at(AT.attempt3, () => {
        sys().setConnection(STUDIO, { status: 'reconnecting', attempt: 3 });
        api.say('Attempt 3: the banner adds the VPN hint.');
      });
      // The offline minute passes (data turns stale), then the restore comes with a 6 min gap for SC-77. The clock is
      // not fast-forwarded from inside a timer: the gap is recorded by moving the loss time back.
      api.at(AT.staleMinute, () => {
        sys().markStale(STUDIO);
        api.say('One minute offline: the cached data is now stale.');
      });
      api.at(AT.restore, () => {
        resetComputer(STUDIO, { lostAt: Fam.clock.now() - AWAY_MS });
        cancelShade();
        sys().unblock(STUDIO);
        sys().setConnection(STUDIO, { status: 'connected', routeInUse: 'tailscale' });
        api.say('Connected again over Tailscale after 6 min.');
      });
    },
  });

  Fam.scripts.register('IS-04b', {
    title: 'Bring Travel laptop back',
    description: 'The unreachable Travel laptop connects; its sessions leave the Not connected section.',
    run(api) {
      resetComputer(TRAVEL, { status: 'unreachable', attempt: TRAVEL_FAILED_ATTEMPTS });
      sys().unblock(TRAVEL);
      sys().setConnection(TRAVEL, { status: 'connecting' });
      api.say('Connecting to Travel laptop.');
      api.at(TRAVEL_CONNECT_MS, () => {
        sys().setConnection(TRAVEL, { status: 'connected', routeInUse: 'lan' });
        api.say('Travel laptop connected.');
      });
    },
  });

  Fam.registerScreen('SC-66', {
    title: 'Connection status',
    module: 'system',
    kind: 'banner',
    render(ctx) {
      ctx.body.append(sys().connectionBanner(ctx, { computerId: ctx.params.computerId }));
    },
  });
}(window.Fam = window.Fam || {}));
