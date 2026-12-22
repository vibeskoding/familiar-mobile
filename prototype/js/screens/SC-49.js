(function (Fam) {
  'use strict';
  // R1: Background is a filter of the blended Sessions list ("Background only"); the shell applies it for this route.
  Fam.registerScreen('SC-49', {
    title: 'Background',
    module: 'sessions',
    slot: 'list',
    dest: 'inbox',
    render(ctx) { Fam.lib.sessions.redirectTo(ctx, '#/background'); },
  });
})(window.Fam = window.Fam || {});
