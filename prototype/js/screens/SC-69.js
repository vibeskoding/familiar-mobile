(function (Fam) {
  'use strict';
  // SC-69 Image viewer: fit, zoom up to 8x, pan, EXIF orientation note. The picture is an inline SVG placeholder of
  // the right size and aspect ratio (no real decoding). Params: ownerId, pathB64.
  const h = Fam.h;
  const kit = () => Fam.lib.files.kit;
  const DEFAULT_SIDE = 512;

  const PROBLEMS = Object.freeze({
    decode: { icon: 'error', title: 'Cannot decode this image', text: 'The picture data is damaged or cut short.' },
    unsupported: { icon: 'file-media', title: 'Not supported on this device', text: 'This phone cannot show this image format.' },
    slow: { icon: 'warning', title: 'Took too long', text: 'Decoding was stopped after 5 s.' },
  });

  // -> {icon, title, text} when the image cannot be shown, else null. Over 50 MP is "Too large" (US-063.2).
  function problemOf(meta, width, height) {
    const k = kit();
    if (k.tooLarge(width, height)) {
      return { icon: 'warning', title: 'Too large to show', text: kit().num(width) + ' \u00d7 ' + kit().num(height) + ' is ' + Math.round(k.megapixels(width, height)) + ' MP. Images up to 50 MP can be shown.' };
    }
    return PROBLEMS[meta.problem] || null;
  }

  // HEIF and AVIF show only when the panel's "Device supports HEIF" is on; otherwise an info state with Save to phone.
  function heifProblem(file, meta) {
    const isHeif = meta.format === 'heif' || /HEIF|HEIC|AVIF/i.test(file.detect || '');
    if (!isHeif || Fam.store.get('ui.deviceHeif')) return null;
    return { icon: 'file-media', title: 'This phone cannot show HEIF images', text: 'Save it to your phone to open it in another app.', saveToPhone: true };
  }

  const DOCK_CONTROLS_FROM = ['expanded', 'large'];

  Fam.registerScreen('SC-69', {
    title: 'Image',
    module: 'files',
    wide: true,
    render(ctx) {
      const k = kit();
      // A picture of the chat (US-190): param `chat` = "<sessionId>:<entryId>:<n>", never a project file; Mention in chat does not apply to it.
      const chat = ctx.params.chat ? ctx.params.chat.split(':') : null;
      const file = chat ? Fam.lib.system.images.fileOf(chat[0], chat[1], Number(chat[2])) : k.fileOf(ctx.params);
      if (!file) { ctx.body.append(k.missing()); return; }
      const meta = k.metaOf(file);
      const width = meta.width || DEFAULT_SIDE;
      const height = meta.height || DEFAULT_SIDE;
      const orientation = meta.exifOrientation || 1;
      const label = Fam.lib.files.registry.detect(file).label;
      const info = width + ' \u00d7 ' + height + ' \u00b7 ' + label + ' \u00b7 ' + Fam.format.bytes(file.size);
      const details = () => [['Dimensions', width + ' \u00d7 ' + height], ['Format', label], ['Size', Fam.format.bytes(file.size)],
        ['Orientation', k.ORIENTATIONS[orientation].text + ' (EXIF ' + orientation + ')'], ['Decoding', 'At screen size']];
      ctx.setTitle(Fam.text.safe(file.name));
      const content = h('div', { class: 'fv-root fv-image' });
      ctx.body.append(content);
      let disposer = null;
      let viewer = null;

      // Compact: no sub-bar and no subtitle; Fit is an app bar icon and the other zoom commands sit in the overflow menu
      // (pinch, double tap, Ctrl+wheel and +/- also work). From 840 dp the zoom bar sits in the bottom dock (the app bar stays 48 dp).
      function applyLayout(layout) {
        const wide = DOCK_CONTROLS_FROM.indexOf(layout.sizeClass) >= 0;
        ctx.setSubtitle(layout.sizeClass === 'compact' ? '' : info);
        Fam.clear(ctx.dock);
        const lead = viewer && !wide ? [
          { icon: 'screen-full', label: 'Fit to screen', onClick: viewer.commands.fit },
          { icon: 'zoom-in', label: 'Zoom in', onClick: viewer.commands.zoomIn },
          { icon: 'zoom-out', label: 'Zoom out', onClick: viewer.commands.zoomOut },
          { icon: 'search', label: 'Actual size', onClick: viewer.commands.actual },
        ] : [];
        const actions = k.screenActions(file, 'image/*', details);
        if (chat) actions[0].menu = actions[0].menu.filter((item) => item.label !== 'Mention in chat');
        ctx.setActions(lead.concat(actions));
        if (viewer && wide) ctx.dock.append(viewer.controls);
      }

      const build = () => {
        if (disposer) disposer.dispose();
        viewer = null;
        Fam.clear(content);
        if (k.gate(content, file, build)) { applyLayout(ctx.layout.get()); return; }
        const problem = heifProblem(file, meta) || problemOf(meta, width, height);
        if (problem) {
          const actions = [{ label: 'Show info and hex', variant: 'tonal', onClick: () => Fam.router.push('SC-36', ctx.params) }];
          if (problem.saveToPhone) actions.unshift({ label: 'Save to phone', variant: 'filled', onClick: () => k.saveToPhone(file, 'image/heic') });
          content.append(Fam.ui.emptyState({ icon: problem.icon, title: problem.title, text: problem.text, actions }));
          applyLayout(ctx.layout.get());
          return;
        }
        disposer = k.disposer();
        viewer = k.imageViewer({ file, width, height, orientation, label: Fam.text.safe(file.name), disposer });
        if (orientation !== 1) content.append(h('p', { class: 'fv-meta' }, Fam.icon('info'), h('span', null, k.ORIENTATIONS[orientation].text + ' (EXIF ' + orientation + ')')));
        content.append(viewer.stage);
        applyLayout(ctx.layout.get());
      };
      build();
      ctx.onLayout(applyLayout);
      ctx.onDispose(() => { if (disposer) disposer.dispose(); });
    },
  });
}(window.Fam = window.Fam || {}));
