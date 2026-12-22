(function (Fam) {
  'use strict';
  /*
   * sessions-05: catch-up model for SC-77 "While you were away" (owner b03-inbox). plan() and the text helpers are pure;
   * dismiss(), show() and bannerSpec() touch the store and the router.
   * Exposes Fam.lib.sessions.catchUp. Call at render time only.
   *
   * plan({computer, sessions, now, gapMs}) -> {summary, alerts}
   *   US-058.2: gap shorter than GAP_MIN_MS or no event -> nothing; exactly 1 event -> only its own alert, no
   *   summary; 2 or more events -> one summary for the computer plus an alert for each session that still needs you.
   *   event kinds: 'needs-you' (state waiting), 'done', 'failed' (stopped). A session is an event when its last
   *   activity falls inside the gap.
   * summary = {id, computerId, computerName, sinceTs, untilTs, sessionIds, counts:{done, failed, needsYou}, text}
   * alert   = {sessionId (short id), kind}
   */
  const sessionsLib = (Fam.lib.sessions = Fam.lib.sessions || {});

  const GAP_MIN_MS = 5 * Fam.MS.minute;
  const EVENT_KIND_BY_STATE = Object.freeze({ waiting: 'needs-you', done: 'done', stopped: 'failed' });
  const SUMMARIES_PATH = 'ui.SC-77.summaries';
  const SUMMARY_PREFIX = 'While you were away: ';

  function eventKindOf(session) { return EVENT_KIND_BY_STATE[Fam.model.stateOf(session)] || null; }

  // Sessions of the computer whose last activity is later than sinceTs and whose state is an event. O(n).
  function eventsSince(sessions, computerId, sinceTs) {
    return sessions
      .filter((s) => s.computerId === computerId && s.lastActivity > sinceTs)
      .map((s) => ({ sessionId: s.id, kind: eventKindOf(s) }))
      .filter((e) => e.kind !== null);
  }

  function countKinds(events) {
    const count = (kind) => events.filter((e) => e.kind === kind).length;
    return { done: count('done'), failed: count('failed'), needsYou: count('needs-you') };
  }

  // "2 done, 1 failed, 1 needs you": parts with a zero count are left out.
  function countsText(counts) {
    const parts = [];
    if (counts.done) parts.push(counts.done + ' done');
    if (counts.failed) parts.push(counts.failed + ' failed');
    if (counts.needsYou) parts.push(counts.needsYou + (counts.needsYou === 1 ? ' needs you' : ' need you'));
    return parts.join(', ');
  }

  function summaryId(computerId) { return 'catchup-' + computerId; }

  function plan({ computer, sessions, now, gapMs }) {
    if (gapMs < GAP_MIN_MS) return { summary: null, alerts: [] };
    const sinceTs = now - gapMs;
    const events = eventsSince(sessions, computer.id, sinceTs);
    if (events.length === 0) return { summary: null, alerts: [] };
    if (events.length === 1) return { summary: null, alerts: events };
    const counts = countKinds(events);
    return {
      summary: {
        id: summaryId(computer.id),
        computerId: computer.id,
        computerName: computer.name,
        sinceTs,
        untilTs: now,
        sessionIds: events.map((e) => e.sessionId),
        counts,
        text: SUMMARY_PREFIX + countsText(counts),
        dismissed: false,
      },
      alerts: events.filter((e) => e.kind === 'needs-you'),
    };
  }

  function activeSummaries(summaries) { return (summaries || []).filter((s) => !s.dismissed); }

  // The one summary a pane shows as a banner (max 1 banner per pane): the newest by end of gap. null when none.
  function latestSummary(summaries) {
    const active = activeSummaries(summaries);
    return active.length ? active.reduce((a, b) => (a.untilTs >= b.untilTs ? a : b)) : null;
  }

  // ---- Actions on a summary (store and router; used by the Sessions banner, the notification and SC-77) ----
  function dismiss(id) {
    Fam.store.update(SUMMARIES_PATH, (list) => (list || []).map((s) => (s.id === id ? { ...s, dismissed: true } : s)));
  }

  // Opens the list for the computer that was away and focuses the first session of the gap (R1: no separate Inbox).
  function show(summary) {
    const sidebar = sessionsLib.sidebar;
    sidebar.setQuery('');
    sidebar.setFilter({ view: 'all', computerId: summary.computerId });
    Fam.router.switchDest('inbox');
    Fam.clock.after(0, () => {
      const row = document.querySelector('[data-screen="SC-09"] [data-session-id="' + summary.sessionIds[0] + '"]');
      const target = row && (row.querySelector('[tabindex], button') || row);
      if (target) target.focus();
    });
  }

  // Banner spec (Fam.ui.banner / Fam.lib.system.banner): one line, one action (Show, which also dismisses), dismissible.
  function bannerSpec(summary) {
    return {
      key: 'catch-up:' + summary.id,
      tone: 'info',
      title: summary.text,
      actions: [{ label: 'Show', onClick: () => { show(summary); dismiss(summary.id); } }],
      dismissible: true,
      onDismiss: () => dismiss(summary.id),
    };
  }

  Object.assign(sessionsLib, {
    catchUp: Object.freeze({
      GAP_MIN_MS, SUMMARIES_PATH, eventsSince, countsText, plan, activeSummaries, latestSummary, dismiss, show, bannerSpec,
    }),
  });
}(window.Fam = window.Fam || {}));
