/*
 * SC-90 Plugins (owner b21-agentcfg). Installed plugins of the computer's claude configuration: name, version, source, an enabled
 * switch; tap expands the description. Installing is done in the computer's terminal (muted line). Params: sessionId.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  const ac = Fam.lib.chat.agentConfig;
  const { view } = ac;

  function pluginItem(env, p) {
    const open = env.expanded.has(p.id);
    const toggle = () => { if (open) env.expanded.delete(p.id); else env.expanded.add(p.id); env.redraw(); };
    const row = view.listRow({
      key: 'pl-' + p.id, icon: 'package', title: p.name, hint: 'v' + p.version + ' \u00b7 ' + p.source, expanded: open, onPress: toggle,
      trailing: view.switchButton({
        key: 'pl-sw-' + p.id, label: (p.enabled ? 'Disable ' : 'Enable ') + p.name, checked: p.enabled, disabled: !env.write,
        onChange: (on) => ac.actions.setPluginEnabled(env.computerId, p.id, on),
      }),
    });
    return h('div', { class: 'chat14-item' }, row, open ? h('div', { class: 'chat14-detail' }, h('p', { class: 'chat14-detail__line' }, view.icon('info'), p.text)) : null);
  }

  ac.registerSheet('SC-90', {
    title: 'Plugins', icon: 'plug',
    build(env) {
      const plugins = env.cfg.plugins;
      return h('div', null,
        view.noteLine('vm', env.computer.name + ' \u00b7 ' + plugins.filter((p) => p.enabled).length + ' of ' + plugins.length + ' enabled'),
        plugins.length ? view.sectionOf('package', 'Installed', plugins.map((p) => pluginItem(env, p)), plugins.length) : view.emptyLine('package', 'No plugins are installed on this computer.'),
        view.noteLine('terminal', 'Install from the computer\u2019s terminal'));
    },
  });
}(window.Fam = window.Fam || {}));
