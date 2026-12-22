/*
 * SC-96 Usage (owner b21-agentcfg). The tokens used today on this computer, read from the transcripts there. The plan session and
 * weekly bars are hidden until a subscription machine proves a source for them (SPK-42). Refresh re-reads it. No sign-in or account
 * controls: sign-in is managed by claude on the computer. Params: sessionId.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  const ac = Fam.lib.chat.agentConfig;
  const { view } = ac;
  const SIGN_IN_NOTE = 'Sign-in is managed by claude on the computer';

  // \u00b7 Open Terminal: the session's terminal view, the way to sign in.
  const openTerminal = (env) => h('button', { type: 'button', class: 'chat14-link', dataset: { key: 'open-terminal' }, on: { click: () => { Fam.ui.closeAll(); Fam.router.setSupport('SC-16', { sessionId: env.sessionId }); } } }, '\u00b7 Open Terminal');

  ac.registerSheet('SC-96', {
    title: 'Usage', icon: 'graph',
    actions: (env) => [{ icon: 'refresh', label: 'Refresh usage', onClick: () => { ac.actions.refreshUsage(env.computerId); env.ctx.announce('Usage refreshed', 'polite'); } }],
    build(env) {
      const u = env.cfg.usage;
      return h('div', null,
        view.noteLine('vm', 'From claude on ' + env.computer.name + ' \u00b7 updated ' + Fam.format.age(u.refreshedAt)),
        view.sectionOf('database', 'Today', view.listRow({ icon: 'database', title: 'Tokens used today', trailing: h('span', { class: 'chat14-value' }, Fam.format.tokens(u.tokensToday)) })),
        h('p', { class: 'chat14-note', title: SIGN_IN_NOTE }, view.icon('lock'), h('span', null, SIGN_IN_NOTE), openTerminal(env)));
    },
  });
}(window.Fam = window.Fam || {}));
