(function (Fam) {
  'use strict';
  /*
   * SC-77 While you were away (owner b03-inbox). One banner on the Sessions home plus one notification after a reconnect with a
   * gap of 5 minutes or more (US-058). The pure plan is Fam.lib.sessions.catchUp (sessions-05); SC-09 mounts this
   * banner with Fam.ui.mountBanner('SC-77', {summaryId}, container). Trigger: bus 'system:connection:restored'
   * {computerId, gapMs} (SC-66 / IS-04), or the script "catch-up" in the control panel. Params: {summaryId} or
   * {computerId, gapMs}.
   */
  const RESTORED_EVENT = 'system:connection:restored';
  const DEMO_COMPUTER_ID = 'c-studio';
  const DEMO_GAP_MS = 35 * Fam.MS.minute;
  const SCRIPT_ID = 'catch-up';

  const catchUp = () => Fam.lib.sessions.catchUp;

  const ALERT_COPY = Object.freeze({
    'needs-you': { channel: 'needs-you', text: 'Needs you' },
    done: { channel: 'finished', text: 'Done' },
    failed: { channel: 'finished', text: 'Stopped or failed' },
  });

  function findSummary(id) {
    return (Fam.store.get(catchUp().SUMMARIES_PATH) || []).find((s) => s.id === id);
  }

  // The summary a banner shows: the stored one (summaryId), else one planned from {computerId, gapMs} against the
  // current data (the route and the smoke open it without stored state). null when there is nothing to report.
  function resolveSummary(params) {
    if (params.summaryId) return findSummary(params.summaryId) || null;
    const computer = (Fam.store.get('computers') || []).find((c) => c.id === (params.computerId || DEMO_COMPUTER_ID));
    if (!computer) return null;
    const gapMs = Number(params.gapMs) || DEMO_GAP_MS;
    return catchUp().plan({ computer, sessions: Fam.store.get('sessions') || [], now: Fam.clock.now(), gapMs }).summary;
  }

  function awayText(summary) {
    return summary.computerName + ' · away from ' + Fam.format.time(summary.sinceTs) + ' to ' + Fam.format.time(summary.untilTs);
  }

  function postSummary(summary, computer) {
    Fam.notify.post({
      channel: 'finished',
      title: summary.text,
      text: awayText(summary),
      computerLabel: computer.name,
      actions: [{ id: 'show', label: 'Show', onAction: () => catchUp().show(summary) }],
      onOpen: () => catchUp().show(summary),
    });
  }

  function postAlert(alert, computer) {
    const session = (Fam.store.get('sessions') || []).find((s) => s.id === alert.sessionId);
    if (!session) return;
    const copy = ALERT_COPY[alert.kind];
    Fam.notify.post({
      channel: copy.channel,
      title: Fam.lib.sessions.labelOf(session),
      text: copy.text,
      computerLabel: computer.name,
      onOpen: { route: Fam.router.link('SC-15', { sessionId: session.id }) },
    });
  }

  function onRestored({ computerId, gapMs }) {
    const computer = (Fam.store.get('computers') || []).find((c) => c.id === computerId);
    if (!computer) return;
    const plan = catchUp().plan({ computer, sessions: Fam.store.get('sessions') || [], now: Fam.clock.now(), gapMs });
    if (plan.summary) {
      Fam.store.upsert(catchUp().SUMMARIES_PATH, plan.summary);
      postSummary(plan.summary, computer);
    }
    plan.alerts.forEach((alert) => postAlert(alert, computer));
  }

  Fam.registerScreen('SC-77', {
    title: 'While you were away',
    module: 'system',
    kind: 'banner',
    render(ctx) {
      const summary = resolveSummary(ctx.params);
      if (!summary) return;
      const banner = Fam.ui.banner(catchUp().bannerSpec(summary));
      banner.title = awayText(summary);
      ctx.body.append(banner);
    },
  });

  Fam.scripts.register(SCRIPT_ID, {
    title: 'Catch-up after a gap',
    description: 'The Studio desktop comes back after 35 minutes: one summary banner and one notification, plus an alert for each session that still needs you (US-058).',
    run(api) {
      api.say('Studio desktop is back after 35 minutes.');
      api.at(0, () => api.bus.emit(RESTORED_EVENT, { computerId: DEMO_COMPUTER_ID, gapMs: DEMO_GAP_MS, route: 'lan' }));
    },
  });

  Fam.onBoot(() => Fam.bus.on(RESTORED_EVENT, onRestored));
}(window.Fam = window.Fam || {}));
