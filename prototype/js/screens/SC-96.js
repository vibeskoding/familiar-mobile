/*
 * SC-96 Usage (owner b21-agentcfg). Plan usage on this computer, read from claude there: a session bar and a weekly bar with their
 * reset times (local time with the UTC offset) and the tokens used today. Refresh re-reads it. No sign-in or account controls:
 * sign-in is managed by claude on the computer. Params: sessionId.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  const ac = Fam.lib.chat.agentConfig;
  const { view } = ac;
  const SIGN_IN_NOTE = 'Sign-in is managed by claude on the computer';

  // \u00b7 Open Terminal: the session's terminal view, the way to sign in.
  const openTerminal = (env) => h('button', { type: 'button', class: 'chat14-link', dataset: { key: 'open-terminal' }, on: { click: () => { Fam.ui.closeAll(); Fam.router.setSupport('SC-16', { sessionId: env.sessionId }); } } }, '\u00b7 Open Terminal');

  function meter(label, iconName, part) {
    const bar = Fam.ui.progress({ label: label + ' usage', value: part.used });
    return h('div', { class: 'chat14-meter', dataset: { level: ac.usageLevel(part.used) } },
      view.listRow({ icon: iconName, title: label, hint: 'Resets ' + ac.resetLabel(part.resetsAt), trailing: h('span', { class: 'chat14-value' }, ac.percentOf(part.used)) }), bar);
  }

  ac.registerSheet('SC-96', {
    title: 'Usage', icon: 'graph',
    actions: (env) => [{ icon: 'refresh', label: 'Refresh usage', onClick: () => { ac.actions.refreshUsage(env.computerId); env.ctx.announce('Usage refreshed', 'polite'); } }],
    build(env) {
      const u = env.cfg.usage;
      return h('div', null,
        view.noteLine('vm', 'From claude on ' + env.computer.name + ' \u00b7 updated ' + Fam.format.age(u.refreshedAt)),
        view.sectionOf('pulse', 'Plan usage', [meter('Session', 'history', u.session), meter('Weekly', 'calendar', u.weekly)]),
        view.sectionOf('database', 'Today', view.listRow({ icon: 'database', title: 'Tokens used today', trailing: h('span', { class: 'chat14-value' }, Fam.format.tokens(u.tokensToday)) })),
        h('p', { class: 'chat14-note', title: SIGN_IN_NOTE }, view.icon('lock'), h('span', null, SIGN_IN_NOTE), openTerminal(env)));
    },
  });
}(window.Fam = window.Fam || {}));
