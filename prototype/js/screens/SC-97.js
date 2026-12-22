/*
 * SC-97 Status (owner b21-agentcfg). Read-only facts: Familiar version, claude CLI version, model, computer name and host,
 * connection state, MCP summary and the state of Familiar's hook on the computer. "Copy details" copies them as text. Params: sessionId.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  const ac = Fam.lib.chat.agentConfig;
  const { view } = ac;
  const MODEL_ICON = Fam.icons.has('memory') ? 'memory' : 'info'; // the chip glyph, not the agents glyph
  const HOOK_WORD = { installed: ['ok', 'Installed'], outdated: ['warn', 'Update available'], missing: ['error', 'Not installed'] };
  const CONNECTION = { connected: ['ok', 'Connected'], unreachable: ['error', 'Unreachable'], reconnecting: ['warn', 'Reconnecting'], offline: ['error', 'Offline'], disconnected: ['error', 'Disconnected'] };

  function modelOf(env) {
    const composer = Fam.lib.chat.composer;
    return (composer && composer.modelOf && composer.modelOf(env.sessionId)) || (env.session && env.session.model) || 'Unknown';
  }

  // The facts as rows: {icon, label, value, tone?}; `plain` is the line of the copied text.
  function facts(env) {
    const c = env.computer;
    const route = c.addresses.find((a) => a.route === c.routeInUse) || c.addresses[0];
    const [connTone, connWord] = CONNECTION[c.status] || ['off', c.status];
    const [hookTone, hookWord] = HOOK_WORD[c.hook] || ['off', 'Unknown'];
    const hookValue = hookWord + (c.hookVersion ? ' (v' + c.hookVersion + ')' : '');
    const host = route.host + ':' + route.port;
    return [
      { icon: 'info', label: 'Familiar', value: ac.FAMILIAR_VERSION },
      { icon: 'terminal', label: 'claude CLI', value: ac.cliVersion(env.sessionId) },
      { icon: MODEL_ICON, label: 'Model', value: modelOf(env) },
      { icon: 'vm', label: 'Computer', value: c.name + ' \u00b7 ' + host },
      { icon: 'plug', label: 'Connection', value: connWord, tone: connTone },
      { icon: 'server', label: 'MCP servers', value: ac.summary(env.sessionId).mcp },
      { icon: 'broadcast', label: 'Familiar hook', value: hookValue, tone: hookTone },
    ];
  }

  ac.registerSheet('SC-97', {
    title: 'Status', icon: 'pulse',
    build(env) {
      const list = facts(env);
      const copy = view.actionButton({ label: 'Copy details', icon: 'copy', key: 'copy-status', onClick: () => {
        Fam.lib.files.fileOps.copyText(list.map((f) => f.label + ': ' + f.value).join('\n')).then((ok) => Fam.ui.toast({ text: ok ? 'Copied' : 'Could not copy' }));
      } });
      return h('div', null,
        view.sectionOf('info', 'This session', list.map((f) => view.listRow({
          icon: f.icon, title: f.label, trailing: [f.tone ? view.statusDot(f.tone, f.value) : null, h('span', { class: 'chat14-value' }, f.value)],
        }))),
        h('div', { class: 'chat14-toolbar' }, copy));
    },
  });
}(window.Fam = window.Fam || {}));
