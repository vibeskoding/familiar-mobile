(function (Fam) {
  'use strict';
  // SC-01 Hello (wizard step 1 of 7). Next screen: SC-02 (Add computer).
  const h = Fam.h;
  const T = Object.freeze({
    guide: 'Hi! I\'ll help you reach your computer from here.',
    add: 'Add a computer',
    why: 'Three short steps: tell me where your computer is, compare its fingerprint, and give this phone a key. Then I check that everything works.',
  });

  function requirements() {
    const code = (text) => h('code', { class: 'sc01-code' }, text);
    const rows = [
      ['server', ['A computer you can reach with SSH (home network or Tailscale)']],
      ['terminal', ['The ', code('claude'), ' command installed and signed in on that computer (works with Claude Code)']],
      ['clockface', ['About 5 minutes']],
    ];
    return h('ul', { class: 'sc01-reqs', 'aria-label': 'What you need', tabindex: '-1', dataset: { autofocus: '' } },
      rows.map(([icon, content]) => h('li', { class: 'sc01-reqs__item' }, Fam.icon(icon, { size: 16 }), h('span', null, content))));
  }

  Fam.registerScreen('SC-01', {
    title: 'Welcome',
    module: 'system',
    slot: 'list',
    dest: 'setup',
    nav: false,
    chrome: false,
    render(ctx, el) {
      const o = Fam.lib.system.onboarding;
      o.bindLayout(ctx, el);
      const next = () => Fam.router.push('SC-02');
      const w = Fam.lib.system.wizard.mount(ctx, el, { step: 'hello', hero: true, guide: T.guide, why: T.why, primary: { label: T.add, onClick: next } });
      w.task.append(requirements());
      ctx.listen(el, 'keydown', (e) => {
        if (e.key === 'Enter' && !e.target.closest('button, a, input, select, textarea')) next();
      });
    },
  });
}(window.Fam = window.Fam || {}));
