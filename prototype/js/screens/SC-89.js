/*
 * SC-89 MCP servers (owner b21-agentcfg). Sheet: bottom sheet on phone, dialog from 600 dp. One row per server of the computer's
 * claude configuration: transport, status dot, tool count; tap expands the tools; a switch enables or disables the server;
 * a failed server offers Reconnect (it connects on the second try). Params: sessionId. Data and actions: chat-14.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  const ac = Fam.lib.chat.agentConfig;
  const { view } = ac;
  const TRANSPORT_ICON = { stdio: 'terminal', http: 'globe' };
  const STATUS = { connected: ['ok', 'Connected'], failed: ['error', 'Failed'], disabled: ['off', 'Disabled'], connecting: ['busy', 'Connecting'] };

  function toolsBlock(server) {
    const shown = server.tools.slice(0, ac.MAX_TOOLS_SHOWN);
    const more = server.tools.length - shown.length;
    return h('div', { class: 'chat14-detail' },
      h('p', { class: 'chat14-detail__line' }, view.icon('terminal'), h('code', null, server.command)),
      h('div', { class: 'chat14-tools', role: 'list', 'aria-label': server.name + ' tools' },
        shown.map((t) => h('code', { class: 'chat14-tool', role: 'listitem' }, t)), more > 0 ? h('span', { class: 'chat14-tool is-more', role: 'listitem' }, '+' + more + ' more') : null));
  }

  function serverItem(env, server) {
    const [tone, word] = STATUS[server.status];
    const { expanded } = env;
    const open = expanded.has(server.id);
    const toggle = () => { if (open) expanded.delete(server.id); else expanded.add(server.id); env.redraw(); };
    const row = view.listRow({
      key: 'mcp-' + server.id, icon: TRANSPORT_ICON[server.transport], title: server.name, expanded: open, onPress: toggle,
      hint: server.transport + ' \u00b7 ' + server.tools.length + ' tools \u00b7 ' + word.toLowerCase(),
      trailing: [view.statusDot(tone, word), view.switchButton({
        key: 'mcp-sw-' + server.id, label: (server.enabled ? 'Disable ' : 'Enable ') + server.name, checked: server.enabled, disabled: !env.write,
        onChange: (on) => ac.actions.setMcpEnabled(env.computerId, server.id, on),
      })],
    });
    const failed = server.status === 'failed' ? h('div', { class: 'chat14-subrow' }, view.icon('error'), h('span', { class: 'chat14-subrow__text', title: server.error || 'Could not connect' }, server.error || 'Could not connect'), (() => {
      return view.actionButton({ label: 'Reconnect', ariaLabel: 'Reconnect ' + server.name, icon: 'refresh', key: 'mcp-rc-' + server.id, disabled: !env.write, onClick: () => ac.actions.reconnectMcp(env.computerId, server.id) });
    })()) : null;
    const connecting = server.status === 'connecting' ? h('div', { class: 'chat14-subrow' }, view.icon('loading~spin'), h('span', { class: 'chat14-subrow__text' }, 'Connecting\u2026')) : null;
    return h('div', { class: 'chat14-item' }, row, failed, connecting, open ? toolsBlock(server) : null);
  }

  ac.registerSheet('SC-89', {
    title: 'MCP servers', icon: 'server',
    build(env) {
      const servers = env.cfg.mcp;
      const connected = servers.filter((s) => s.status === 'connected').length;
      return h('div', null,
        view.noteLine('vm', env.computer.name + ' \u00b7 ' + connected + ' of ' + servers.length + ' connected'),
        servers.length
          ? view.sectionOf('plug', 'Servers', servers.map((s) => serverItem(env, s)), servers.length)
          : view.emptyLine('plug', 'No MCP servers are configured on this computer.'));
    },
  });
}(window.Fam = window.Fam || {}));
