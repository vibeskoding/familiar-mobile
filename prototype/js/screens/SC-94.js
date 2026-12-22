/*
 * SC-94 Permission rules (owner b21-agentcfg). View only: the allow, ask and deny rules of the computer's claude settings with
 * their scope (user, project, local), filterable by scope. "Edit in settings file" opens .claude/settings.json in the editor.
 * Familiar never adds a rule on its own (project rule). Params: sessionId.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  const ac = Fam.lib.chat.agentConfig;
  const { view } = ac;
  const KINDS = [['allow', 'check', 'Allow'], ['ask', 'question', 'Ask'], ['deny', 'circle-slash', 'Deny']];
  const ALL = 'all';

  ac.registerSheet('SC-94', {
    title: 'Permission rules', icon: 'shield',
    build(env) {
      const filter = env.ctx.ruleScope || ALL;
      const seg = Fam.ui.segmented({
        label: 'Scope', value: filter,
        items: [{ id: ALL, label: 'All' }].concat(Object.keys(ac.SCOPES).map((k) => ({ id: k, label: ac.SCOPES[k] }))),
        onChange: (v) => { env.ctx.ruleScope = v; env.redraw(); },
      });
      seg.querySelectorAll('button').forEach((b) => { b.dataset.key = 'scope-' + b.dataset.id; });
      const edit = view.actionButton({ label: 'Edit in settings file', icon: 'edit', key: 'edit-settings', onClick: () => ac.openSettingsFile(env.sessionId) });
      const sections = KINDS.map(([kind, iconName, title]) => {
        const rules = env.cfg.rules.filter((r) => r.kind === kind && (filter === ALL || r.scope === filter));
        const rows = rules.length
          ? rules.map((r) => view.listRow({ icon: ac.SCOPE_ICON[r.scope], title: h('code', { class: 'chat14-cmd' }, r.text), hint: ac.SCOPES[r.scope] + ' scope' }))
          : view.emptyLine(iconName, 'No ' + title.toLowerCase() + ' rules' + (filter === ALL ? '' : ' in this scope') + '.');
        return view.sectionOf(iconName, title, rows, rules.length);
      });
      return h('div', null,
        view.noteLine('shield', 'View only \u00b7 rules live in the settings file on ' + env.computer.name),
        h('div', { class: 'chat14-toolbar' }, seg, edit), sections);
    },
  });
}(window.Fam = window.Fam || {}));
