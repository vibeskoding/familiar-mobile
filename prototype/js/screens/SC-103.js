(function (Fam) {
  'use strict';
  // SC-103 Code viewer: a code block of a reply, or a large item, full screen in the app's code viewer (files-01, `code`): wrap, find, go to line.
  // Nothing is written to disk and nothing is run. Not a route; Fam.ui.open('SC-103', {title, text}) or {title, bytes, preview} for a large item.
  const h = Fam.h;
  const SAMPLE = 'const greeting = "hello";\nconsole.log(greeting);';
  const ICON_PX = 20;
  const LINE_BYTES = 64; // the large item's sample lines: its size decides how many there are
  const VIEW_PATH = 'reply-block';

  // A large item is paged by the viewer: lines are made on demand, never all at once.
  const largeContent = (bytes, preview) => ({
    lineCount: Math.max(1, Math.ceil(bytes / LINE_BYTES)),
    line: (i) => (i === 0 ? preview : 'output line ' + (i + 1)),
  });

  function recordOf(params) {
    const large = typeof params.bytes === 'number';
    const text = String(params.text === undefined || params.text === null ? SAMPLE : params.text);
    return {
      path: VIEW_PATH, relPath: VIEW_PATH, name: 'snippet.txt', family: 'text',
      content: large ? largeContent(params.bytes, Fam.text.safe(String(params.preview || ''))) : text,
      size: large ? params.bytes : new TextEncoder().encode(text).length,
    };
  }

  Fam.registerScreen('SC-103', {
    title: 'Code viewer',
    module: 'files',
    kind: 'overlay',
    render(ctx) {
      const params = ctx.params;
      const record = recordOf(params);
      const title = h('h2', { class: 'sc103-title' }, Fam.text.safe(params.title || 'Code'));
      const stage = h('div', { class: 'sc103-stage' });
      const copy = () => {
        const source = Fam.lib.files.source(record);
        Fam.lib.files.fileOps.copyText(source.lines(0, source.lineCount).join('\n')).then((ok) => Fam.ui.toast({ text: ok ? 'Code copied' : 'Could not copy' }));
      };
      ctx.body.append(
        h('header', { class: 'sc103-bar' }, title,
          typeof params.bytes === 'number' ? null : Fam.ui.iconButton({ icon: 'copy', label: 'Copy all', size: ICON_PX, onClick: copy }),
          Fam.ui.iconButton({ icon: 'close', label: 'Close', size: ICON_PX, onClick: () => ctx.close() })),
        stage);
      const handle = Fam.lib.files.registry.mount(ctx, stage, record, { forceViewer: 'code', wrap: true });
      ctx.onDispose(() => handle.cleanup());
    },
  });
}(window.Fam = window.Fam || {}));
