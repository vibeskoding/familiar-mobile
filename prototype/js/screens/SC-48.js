(function (Fam) {
  'use strict';
  // SC-48 Update ready (notification N-05). Posted by IS-10 with {version}; a tap opens SC-40 to finish the update.
  const SURFACE = 'SC-48';
  const UPDATE_SCREEN = 'SC-40';
  const KEY = 'update';
  const TEXT = 'Tap to finish the update.';

  const shade = () => Fam.lib.system.shade;

  function titleFor(version) {
    return version ? 'Familiar ' + Fam.text.safe(version) + ' is ready' : 'A new version of Familiar is ready';
  }

  function build(payload) {
    if (!shade().notificationsAllowed()) return null;
    const open = () => shade().open({ key: KEY, go: () => Fam.ui.open(UPDATE_SCREEN) });
    return {
      id: shade().notificationId(KEY),
      key: KEY,
      channel: 'update',
      channelLabel: 'Updates',
      title: titleFor(payload.version),
      text: TEXT,
      publicTitle: 'An update is ready',
      publicText: '',
      whenTs: Fam.clock.now(),
      actions: [],
      onOpen: open,
    };
  }

  Fam.notify.define(SURFACE, { channel: 'update', build });
}(window.Fam = window.Fam || {}));
