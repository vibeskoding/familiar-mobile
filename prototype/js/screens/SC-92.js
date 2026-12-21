/*
 * SC-92 Instructions and memory (owner b21-agentcfg). Two groups from the computer: instruction files (CLAUDE.md of the user, the
 * project and local) and the project's memory files, with path and size. A tap closes the sheet and opens the file in the file
 * preview (SC-31, where Edit is offered). The user's CLAUDE.md lives in the config folder (SR-19): it shows path and size only,
 * with no tap. Params: sessionId, group? ('instructions' | 'memory': scrolls to it).
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  const ac = Fam.lib.chat.agentConfig;
  const { view } = ac;
  const scopeOf = (scope) => ac.SCOPES[scope].toLowerCase();

  const CONFIG_SCOPE = 'user';

  function fileRow(env, f, iconName, hint) {
    const readOnly = f.scope === CONFIG_SCOPE;
    return view.listRow({
      key: 'f-' + f.path, icon: iconName, title: f.name, hint: hint + ' \u00b7 ' + Fam.format.bytes(f.size),
      onPress: readOnly ? null : () => ac.openFile(env.sessionId, f.path), trailing: readOnly ? null : view.icon('chevron-right'),
    });
  }

  ac.registerSheet('SC-92', {
    title: 'Instructions and memory', icon: 'book',
    build(env) {
      const instructions = ac.instructionFiles(env.sessionId);
      const memory = ac.memoryFiles(env.sessionId);
      const group = env.ctx.params.group;
      const node = h('div', null,
        view.noteLine('vm', env.computer.name + ' \u00b7 files claude reads for this project'),
        h('div', { id: 'chat14-instructions' }, instructions.length
          ? view.sectionOf('book', 'Instructions', instructions.map((f) => fileRow(env, f, ac.SCOPE_ICON[f.scope], scopeOf(f.scope) + ' \u00b7 ' + f.shown)), instructions.length)
          : view.sectionOf('book', 'Instructions', view.emptyLine('book', 'No CLAUDE.md files for this project.'))),
        h('div', { id: 'chat14-memory' }, memory.length
          ? view.sectionOf('database', 'Memory', memory.map((f) => fileRow(env, f, 'note', Fam.format.age(f.mtime))), memory.length)
          : view.sectionOf('database', 'Memory', view.emptyLine('database', 'No memory files for this project yet.'))));
      if (group && !env.ctx.scrolled) { env.ctx.scrolled = true; Promise.resolve().then(() => { const t = node.querySelector('#chat14-' + group); if (t) t.scrollIntoView({ block: 'start' }); }); }
      return node;
    },
  });
}(window.Fam = window.Fam || {}));
