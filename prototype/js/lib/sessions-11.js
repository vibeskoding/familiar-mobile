(function (Fam) {
  'use strict';
  /*
   * sessions-11: the main-area hero shown when no session is selected (owner b03-inbox; R1 redesign).
   * Styles: css/lib/sessions-11.css (prefix .fam-hero). Call at render time, never at load time.
   *
   *   hero(ctx) -> Node
   *       "Pick a session" and the keyboard hint row. Only while the sidebar is collapsed to the rail, also up to
   *       HERO_MAX_CARDS Needs-you cards (the pending ask and a Review button that opens the card; approving still
   *       needs the biometric prompt on the card itself): with the sidebar open they would repeat its Needs-you section.
   *       In the tabletop posture (the host is only the upper half) it is compact: the title, one summary line
   *       ("4 need you · 3 working") and one row of hints, no cards.
   *       Live: it follows the store through ctx.subscribe, so ctx is the scope of the screen that mounts it.
   */
  const h = Fam.h;
  const MODE_RAIL = 'rail';
  const POSTURE_TABLETOP = 'tabletop';
  const COPY = Object.freeze({
    title: 'Pick a session',
    text: 'Choose a session from the list to see its chat.',
    needsTitle: 'Needs you',
    review: 'Review',
    more: (n) => 'and ' + n + ' more in the list',
    hintsLabel: 'Keyboard shortcuts',
  });
  const HINTS = Object.freeze([
    { keys: 'Ctrl+K', label: 'Search' },
    { keys: 'Ctrl+N', label: 'New session' },
    { keys: 'Ctrl+B', label: 'Sidebar' },
  ]);

  function buildCard({ session, parts, review }) {
    const lib = Fam.lib.sessions;
    const computer = lib.computerOf(session);
    const open = () => Fam.router.go(Fam.router.link(review.screen, review.params));
    return h('li', { class: 'fam-hero__card' },
      Fam.ui.stateBullet(session, { folders: [] }),
      h('div', { class: 'fam-hero__main' },
        h('p', { class: 'fam-hero__name' }, lib.labelOf(session)),
        h('p', { class: 'fam-hero__ask' }, parts.lead, parts.code ? h('code', { class: 'fam-hero__code' }, parts.code) : null),
        h('p', { class: 'fam-hero__meta' }, [lib.ageShort(lib.recency(session)), computer ? Fam.text.safe(computer.name) : '']
          .filter(Boolean).join(' · '))),
      Fam.ui.button({ label: COPY.review, variant: 'tonal', onClick: open }));
  }

  function buildHints() {
    return h('ul', { class: 'fam-hero__hints', 'aria-label': COPY.hintsLabel }, HINTS.map((hint) => h('li', null,
      h('kbd', { class: 'fam-hero__kbd' }, hint.keys), ' ', hint.label)));
  }

  function hero(ctx) {
    const needsHost = h('section', { class: 'fam-hero__needs', hidden: true });
    const summary = h('p', { class: 'fam-hero__summary', hidden: true });
    const root = h('div', { class: 'fam-hero' },
      Fam.icon('inbox', { size: 32 }),
      h('h2', { class: 'fam-hero__title' }, COPY.title),
      h('p', { class: 'fam-hero__text' }, COPY.text),
      summary, needsHost, buildHints());
    let signature = null;

    function update() {
      const inView = Fam.lib.sessions.inboxView;
      const compact = Fam.layout.get().posture === POSTURE_TABLETOP;
      const summaryOf = Fam.lib.sessions.sidebar.homeSummary();
      const needsAll = summaryOf.needsYou;
      const needs = !compact && Fam.shell.sidebar.mode() === MODE_RAIL ? needsAll : [];
      const { cards, more } = inView.heroCards(needs, Fam.store.get('cards') || []);
      const line = compact ? inView.summaryLine({ needsYou: needsAll.length, working: summaryOf.working.length }) : '';
      const next = compact + '|' + line + '|' + cards.map((c) => c.session.id + '|' + c.ask).join('~') + '+' + more;
      if (next === signature) return;
      signature = next;
      root.dataset.compact = String(compact);
      summary.hidden = !compact;
      summary.textContent = line;
      needsHost.hidden = cards.length === 0;
      Fam.clear(needsHost);
      if (cards.length === 0) return;
      const titleId = Fam.id('fam-hero');
      needsHost.setAttribute('aria-labelledby', titleId);
      needsHost.append(
        h('h3', { class: 'fam-hero__needs-title', id: titleId }, COPY.needsTitle),
        h('ul', { class: 'fam-hero__cards' }, cards.map(buildCard)),
        ...(more ? [h('p', { class: 'fam-hero__more' }, COPY.more(more))] : []));
    }

    ['sessions', 'cards', 'computers', 'store'].forEach((path) => ctx.subscribe(path, update));
    ctx.onDispose(Fam.shell.sidebar.subscribe(update));
    ctx.onLayout(update);
    update();
    return root;
  }

  Fam.lib.sessions = Fam.lib.sessions || {};
  Fam.lib.sessions.hero = hero;
}(window.Fam = window.Fam || {}));
