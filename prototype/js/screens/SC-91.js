/*
 * SC-91 Hooks (owner b21-agentcfg). Hooks of the computer's claude configuration grouped by event, each with its matcher and command.
 * Familiar's own hook is marked "Familiar" and cannot be switched off or removed (it carries the approvals); other hooks have an
 * enabled switch. Params: sessionId.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  const ac = Fam.lib.chat.agentConfig;
  const { view } = ac;
  const EVENTS = [['PreToolUse', 'play'], ['PermissionRequest', 'shield'], ['PostToolUse', 'check'], ['Notification', 'bell'], ['Stop', 'stop-circle'], ['SessionStart', 'play-circle']];
  const SOURCE_WORD = { project: 'project', user: 'user' };

  function hookRow(env, x) {
    const own = x.source === 'familiar';
    const hint = (x.matcher === '*' ? 'any tool' : x.matcher) + (own ? '' : ' \u00b7 ' + SOURCE_WORD[x.source]);
    const trailing = own
      ? [x.note ? view.chipOf(x.note, 'warn') : null, view.chipOf('Familiar', 'brand'), h('span', { class: 'chat14-lock', title: 'Required for approvals; cannot be removed', role: 'img', 'aria-label': 'Required for approvals; cannot be removed' }, view.icon('lock'))]
      : view.switchButton({ key: 'hk-sw-' + x.id, label: (x.enabled ? 'Turn off ' : 'Turn on ') + x.command, checked: x.enabled, disabled: !env.write, onChange: (on) => ac.actions.setHookEnabled(env.computerId, x.id, on) });
    return h('div', { class: ['chat14-item', x.enabled ? '' : 'is-off'] },
      view.listRow({ icon: own ? 'plug' : 'terminal', title: h('code', { class: 'chat14-cmd' }, x.command), hint, trailing }));
  }

  ac.registerSheet('SC-91', {
    title: 'Hooks', icon: 'link',
    build(env) {
      const hooks = env.cfg.hooks;
      const groups = EVENTS.map(([event, iconName]) => [event, iconName, hooks.filter((x) => x.event === event)]).filter((g) => g[2].length);
      return h('div', null,
        view.noteLine('vm', env.computer.name + ' \u00b7 ' + hooks.filter((x) => x.enabled).length + ' of ' + hooks.length + ' on'),
        groups.length ? groups.map(([event, iconName, list]) => view.sectionOf(iconName, event, list.map((x) => hookRow(env, x)), list.length)) : view.emptyLine('plug', 'No hooks are configured on this computer.'));
    },
  });
}(window.Fam = window.Fam || {}));
