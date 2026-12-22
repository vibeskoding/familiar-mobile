(function (Fam) {
  'use strict';
  // R1: Archived is the collapsed last section of the Sessions list; the shell expands it and scrolls to it for this route.
  Fam.registerScreen('SC-50', {
    title: 'Archived',
    module: 'sessions',
    slot: 'list',
    dest: 'inbox',
    render(ctx) { Fam.lib.sessions.redirectTo(ctx, '#/archived'); },
  });
})(window.Fam = window.Fam || {});
