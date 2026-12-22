(function (Fam) {
  'use strict';
  // SC-68 Version drift and known-bad version banner. Built by Fam.lib.system.driftBanner (js/lib/system-03.js).
  Fam.registerScreen('SC-68', {
    title: 'Version notices',
    module: 'system',
    kind: 'banner',
    render(ctx) {
      ctx.body.append(Fam.lib.system.driftBanner(ctx, { computerId: ctx.params.computerId }));
    },
  });
}(window.Fam = window.Fam || {}));
