(function (Fam) {
  'use strict';
  // SC-10 Projects: the projects view is now the Sessions list grouped by Project (redesign R1, DD-R1). This screen only
  // redirects a programmatic push to that view.
  Fam.registerScreen('SC-10', {
    title: 'Projects',
    module: 'sessions',
    slot: 'list',
    dest: 'projects',
    render(ctx) {
      ctx.body.append(Fam.ui.emptyState({ icon: 'root-folder', title: 'Projects are in Sessions', text: 'Opening Sessions grouped by Project…' }));
      // After the router has finished mounting this screen.
      Promise.resolve().then(() => Fam.router.go('#/projects'));
    },
  });
}(window.Fam = window.Fam || {}));
