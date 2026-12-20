(function (Fam) {
  'use strict';
  // R1: search is the inline field of the Sessions list; the shell focuses it (and fills it with `q`) for this route.
  Fam.registerScreen('SC-51', {
    title: 'Search',
    module: 'sessions',
    slot: 'list',
    dest: 'inbox',
    render(ctx) {
      const query = ctx.params.q ? '?q=' + encodeURIComponent(ctx.params.q) : '';
      Fam.lib.sessions.redirectTo(ctx, '#/search' + query);
    },
  });
})(window.Fam = window.Fam || {});
