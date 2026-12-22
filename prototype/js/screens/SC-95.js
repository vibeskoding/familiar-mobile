/*
 * SC-95 Sandbox (owner b21-agentcfg). Whether the sandbox is on for this computer, its allowed write paths and its network
 * allow-list. The switch asks for one confirmation, then applies to the computer. Params: sessionId.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  const ac = Fam.lib.chat.agentConfig;
  const { view } = ac;
  const CONFIRM = {
    on: { title: 'Turn the sandbox on?', text: 'Commands run on this computer can then write only to the allowed paths and reach only the allowed hosts.', confirmLabel: 'Turn on' },
    off: { title: 'Turn the sandbox off?', text: 'Commands run on this computer will no longer be limited to the allowed paths and hosts.', confirmLabel: 'Turn off', tone: 'danger' },
  };
  const code = (text) => h('code', { class: 'chat14-cmd' }, text);

  ac.registerSheet('SC-95', {
    title: 'Sandbox', icon: 'lock',
    build(env) {
      const sb = env.cfg.sandbox;
      const projectPath = env.project ? env.project.path : '~';
      const change = (next) => Fam.ui.confirm(Object.assign({ cancelLabel: 'Cancel' }, CONFIRM[next ? 'on' : 'off'])).then((ok) => {
        if (!ok) return;
        ac.actions.setSandbox(env.computerId, next);
        env.ctx.announce('Sandbox ' + (next ? 'on' : 'off'), 'polite');
      });
      const status = view.listRow({
        icon: 'workspace-trusted', title: 'Sandbox', hint: 'On ' + env.computer.name,
        trailing: [view.chipOf(sb.enabled ? 'On' : 'Off', sb.enabled ? 'ok' : 'warn'), view.switchButton({
          key: 'sb-sw', label: sb.enabled ? 'Turn the sandbox off' : 'Turn the sandbox on', checked: sb.enabled, disabled: !env.write, onChange: change,
        })],
      });
      return h('div', { class: sb.enabled ? '' : 'is-sandbox-off' },
        view.sectionOf('shield', 'Status', status),
        view.sectionOf('folder', 'Allowed write paths', sb.writePaths.map((p) => view.listRow({ icon: 'folder', title: code(p.replace('{project}', projectPath)) })), sb.writePaths.length),
        view.sectionOf('globe', 'Network allow-list', sb.network.map((n) => view.listRow({ icon: 'globe', title: code(n) })), sb.network.length),
        sb.enabled ? null : view.noteLine('warning', 'The sandbox is off: these lists are not enforced.'));
    },
  });
}(window.Fam = window.Fam || {}));
