(function (Fam) {
  'use strict';
  // SC-74 Remove computer (dialog). Opened with Fam.ui.open('SC-74', {computerId}); closes with {removed: boolean}.
  const h = Fam.h;
  const ui = Fam.ui;
  const DIALOG = { compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' };

  // Removes the computer and everything this phone cached for it. Nothing changes on the computer itself.
  function removeComputer(computerId) {
    Fam.store.batch(() => {
      Fam.store.removeById('computers', computerId);
      Fam.store.update('sessions', (list) => (list || []).filter((s) => s.computerId !== computerId));
      Fam.store.update('projects', (list) => (list || []).filter((p) => p.computerId !== computerId));
    });
  }

  function confirmationText(name, keyRemoved) {
    return keyRemoved
      ? name + ' was removed. This phone\'s key was removed from the computer.'
      : name + ' was removed from this phone.';
  }

  Fam.registerScreen('SC-74', {
    title: 'Remove computer',
    module: 'system',
    kind: 'sheet',
    presentation: DIALOG,
    size: 'sm',
    render(ctx) {
      const computer = (Fam.store.get('computers') || []).find((c) => c.id === ctx.params.computerId);
      if (!computer) {
        ctx.body.append(ui.banner({ tone: 'error', title: 'This computer is already removed' }));
        ctx.dock.append(ui.button({ label: 'Close', variant: 'filled', autofocus: true, onClick: () => ctx.close({ removed: false }) }));
        return;
      }
      const name = Fam.text.safe(computer.name);
      const connected = Fam.lib.system.connectionInfo(computer).status === 'connected';
      ctx.setTitle('Remove ' + name + '?');
      const keyRow = ui.switchRow({
        icon: 'key',
        label: 'Also remove this phone\'s key from the computer',
        text: connected ? '' : 'Connect to ' + name + ' first to remove the key.',
        checked: connected,
      });
      keyRow.input.disabled = !connected;
      ctx.body.append(h('div', { class: 'sc74-body' },
        h('p', { class: 'sc74-text', text: 'Removes it from this phone, with its sessions and projects. Nothing is deleted on the computer.' }),
        keyRow.el));
      ctx.dock.append(h('div', { class: 'sc74-actions' },
        ui.button({ label: 'Cancel', variant: 'text', autofocus: true, onClick: () => ctx.close({ removed: false }) }),
        ui.button({
          label: 'Remove',
          variant: 'danger',
          onClick: () => {
            const keyRemoved = connected && keyRow.value();
            removeComputer(computer.id);
            ctx.close({ removed: true, keyRemoved });
            ui.toast({ text: confirmationText(name, keyRemoved) });
          },
        })));
    },
  });
}(window.Fam = window.Fam || {}));
