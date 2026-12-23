(function (Fam) {
  'use strict';
  // SC-46 Connection lost (notification N-03). Posted by IS-04 / SC-66 with {computerId}; they cancel it on restore.
  const SURFACE = 'SC-46';
  const COMPUTER_SCREEN = 'SC-38';
  const RETRY_EVENT = 'system:connection:retry';

  const shade = () => Fam.lib.system.shade;
  const keyOf = (computerId) => 'conn:' + computerId;

  function workingSessionsOn(computerId) {
    return (Fam.store.get('sessions') || []).filter((s) => s.computerId === computerId && Fam.model.shownStateOf(s) === 'working');
  }

  // "1 session is working there." / "2 sessions are working there."
  function workingText(count) {
    return Fam.format.count(count, 'session') + (count === 1 ? ' is' : ' are') + ' working there.';
  }

  function build(payload) {
    const computer = (Fam.store.get('computers') || []).find((c) => c.id === payload.computerId);
    if (!computer || !shade().notificationsAllowed()) return null;
    const working = workingSessionsOn(computer.id).length;
    if (!working) return null; // only while a watched session runs there
    const name = Fam.text.safe(computer.name);
    const key = keyOf(computer.id);
    const target = { key, go: () => Fam.router.go(Fam.router.link(COMPUTER_SCREEN, { computerId: computer.id })) };
    const open = () => shade().open(target);
    return {
      id: shade().notificationId(key),
      key,
      channel: 'connection',
      channelLabel: 'Connection',
      title: 'Lost connection to ' + name,
      text: workingText(working),
      subText: name,
      computerId: computer.id,
      computerLabel: name,
      group: computer.id,
      publicTitle: 'Connection lost',
      publicText: '',
      whenTs: Fam.clock.now(),
      actions: [
        { id: 'open', label: 'Open', onAction: open },
        { id: 'retry', label: 'Retry', onAction: () => Fam.bus.emit(RETRY_EVENT, { computerId: computer.id }) },
      ],
      onOpen: open,
    };
  }

  Fam.notify.define(SURFACE, { channel: 'connection', build });
}(window.Fam = window.Fam || {}));
