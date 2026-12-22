(function (Fam) {
  'use strict';
  // SC-67 Keyboard shortcuts (US-126): the table of ux-large-screens.md section 4, grouped. The Enter row follows
  // the "Enter sends" setting. No shortcut ever approves a card.
  const h = Fam.h;
  const KEY_SEPARATOR = ' / ';

  function enterRow(enterSends) {
    return enterSends
      ? { keys: ['Enter', 'Shift+Enter'], action: 'Send, new line (hardware keyboard)' }
      : { keys: ['Ctrl+Enter', 'Enter'], action: 'Send, new line (hardware keyboard)' };
  }

  // Matches the handlers in core/boot.js (global), chat-02 (composer), SC-15 (Esc, Ctrl+.), SC-16 (terminal),
  // files-11 (quick open) and SC-32 (editor).
  function groups(enterSends) {
    return [
      { title: 'Composer', icon: 'send', rows: [
        enterRow(enterSends),
        { keys: ['Shift+Tab'], action: 'Cycle the permission mode (empty field)' },
        { keys: ['Ctrl+.'], action: 'Stop the running turn' },
        { keys: ['Esc'], action: 'Stop the running turn (hardware keyboard, wide window)' },
      ] },
      { title: 'Navigation', icon: 'comment-discussion', rows: [
        { keys: ['Ctrl+K'], action: 'Search sessions; in the message box: Command menu' },
        { keys: ['Ctrl+B'], action: 'Show or hide the sidebar' },
        { keys: ['Ctrl+N'], action: 'New session in the current project' },
        { keys: ['Ctrl+`'], action: 'Terminal of the open session' },
        { keys: ['Ctrl+Shift+E'], action: 'Files of the open session' },
      ] },
      { title: 'Files and editor', icon: 'file', rows: [
        { keys: ['Ctrl+P'], action: 'Quick open' },
        { keys: ['Ctrl+S'], action: 'Save' },
        { keys: ['Ctrl+F', 'Ctrl+H'], action: 'Find, replace' },
        { keys: ['Ctrl+Z', 'Ctrl+Shift+Z'], action: 'Undo, redo' },
      ] },
      { title: 'Terminal', icon: 'terminal', rows: [
        { keys: ['Ctrl+=', 'Ctrl+-'], action: 'Larger, smaller text' },
        { keys: ['Ctrl+Shift+M'], action: 'Move focus out of the terminal' },
      ] },
      { title: 'Everywhere', icon: 'keyboard-tab', rows: [
        { keys: ['Esc'], action: 'Close a sheet, menu or pane; clear search' },
        { keys: ['Ctrl+/'], action: 'Show this list' },
      ] },
    ];
  }

  function keyCell(keys) {
    const parts = [];
    keys.forEach((key, i) => {
      if (i > 0) parts.push(KEY_SEPARATOR);
      parts.push(h('kbd', { class: 'sc67__key' }, key));
    });
    return h('td', { class: 'sc67__keys' }, parts);
  }

  function groupView(group) {
    const id = Fam.id('sc67-g');
    return h('section', { class: 'sc67__group', aria: { labelledby: id } },
      h('h3', { class: 'sc67__group-title', id }, Fam.icon(group.icon, { size: 16 }), group.title),
      h('table', { class: 'sc67__table' },
        h('thead', { class: 'fam-sr-only' }, h('tr', null, h('th', { scope: 'col' }, 'Shortcut'), h('th', { scope: 'col' }, 'Action'))),
        h('tbody', null, group.rows.map((row) => h('tr', null, keyCell(row.keys), h('td', null, row.action))))));
  }

  Fam.registerScreen('SC-67', {
    title: 'Keyboard shortcuts',
    module: 'system',
    kind: 'sheet',
    size: 'md',
    presentation: { compact: 'bottom-sheet', medium: 'dialog', expanded: 'dialog' },
    render(ctx) {
      const list = h('div', { class: 'sc67__groups' });
      const render = () => list.replaceChildren(...groups(Fam.lib.system.settings.get('app.enterSends')).map(groupView));
      ctx.subscribe('app.enterSends', render, { immediate: true });
      ctx.body.append(h('div', { class: 'sc67' },
        h('p', { class: 'sc67__note' }, 'No shortcut ever approves a card.'),
        list));
    },
  });
}(window.Fam = window.Fam || {}));
