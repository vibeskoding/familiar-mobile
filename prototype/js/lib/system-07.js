(function (Fam) {
  'use strict';
  // system-07: the "Set up Familiar" wizard frame (owner b19-onboard-a), used by SC-01..SC-08 and SC-13.
  //   const wiz = Fam.lib.system.wizard;
  //   const w = wiz.mount(ctx, el, {step, guide, tone, lead, why, primary, secondary, skip, back});   // call once in render()
  //   w.task            Node: put the step's real task here (it is the only scrolling content, inside ctx.body)
  //   w.setPrimary({label, disabled, onClick})   w.setSecondary({label, onClick} | null)   w.setGuide(text, tone)
  //   w.complete()      animated check on the guide + a gentle mark wiggle (call when the step's job succeeded)
  //   w.celebrate()     light CSS confetti (<= 24 particles); nothing under reduced motion
  //   w.setBusy(text)   disables the primary and shows `text` in a status line; w.setBusy('') clears it
  //   wiz.STEPS         [{id, label}] in order: hello, computer, hi, key, check, approvals, done
  // `hero: true` centres the step vertically with a larger mark that wiggles in (the Hello step).
  // `whyLast: true` puts the Why? toggle after the task instead of before it.
  // In fold-book the guide, progress and Why? sit in the left half and the task and primary action in the right half; in
  // fold-tabletop the guide is the upper half and the task the lower half. Nothing touches the hinge (see system-07.css).
  // `step: null` mounts the same frame without progress or guide (e.g. editing a computer). Panes must register with
  // `chrome: false` (the frame draws its own 48 dp header); sheets use presentation 'fullscreen'.
  // Tone: 'friendly' (default) or 'calm' (security steps: no wiggle, no confetti, serious copy).
  const h = Fam.h;
  const lib = (Fam.lib.system = Fam.lib.system || {});

  const STEPS = Object.freeze([
    { id: 'hello', label: 'Hello' },
    { id: 'computer', label: 'Your computer' },
    { id: 'hi', label: 'Say hi' },
    { id: 'key', label: 'Key' },
    { id: 'check', label: 'Check-up' },
    { id: 'approvals', label: 'Approvals' },
    { id: 'done', label: 'Done' },
  ]);
  const MARK_SIZE = 32;
  const HERO_MARK_SIZE = 64;
  const DOT_CHECK_SIZE = 10;
  const BADGE_CHECK_SIZE = 12;
  const WIGGLE_MS = 900;
  const CONFETTI_MS = 2600;
  const CONFETTI_PARTICLES = 24;
  const CONFETTI_COLOURS = 5;

  const indexOf = (id) => STEPS.findIndex((s) => s.id === id);

  function dots(index) {
    const items = STEPS.map((s, i) => h('li', {
      class: ['fam-wiz-dot', i < index || (i === index && s.id === 'done') ? 'is-done' : '', i === index ? 'is-current' : '', i === index - 1 ? 'is-new' : ''],
    }, i < index || (i === index && s.id === 'done') ? Fam.icon('check', { size: DOT_CHECK_SIZE }) : null));
    return h('div', { class: 'fam-wiz-progress' },
      h('ol', { class: 'fam-wiz-dots', 'aria-hidden': 'true' }, items),
      h('span', { class: 'fam-sr-only' }, 'Step ' + (index + 1) + ' of ' + STEPS.length + ': ' + STEPS[index].label));
  }

  function header(ctx, o, index) {
    const first = index === 0;
    const overlay = Boolean(ctx.entry && ctx.entry.overlay);
    const back = o.back || (overlay ? () => ctx.close(undefined) : () => { if (!Fam.router.back()) Fam.router.switchDest('inbox'); });
    const lead = Fam.ui.iconButton({ icon: first ? 'close' : 'arrow-left', label: first ? 'Close setup' : 'Back', onClick: back });
    const trail = o.skip ? Fam.ui.button({ label: o.skip.label || 'Skip', variant: 'text', onClick: o.skip.onClick }) : h('span', { class: 'fam-wiz-head__spacer' });
    const middle = index >= 0 ? dots(index) : h('h1', { class: 'fam-appbar__title fam-wiz-head__title' }, o.title || '');
    return h('header', { class: 'fam-wiz-head' }, lead, middle, trail);
  }

  function guideRow(o) {
    const mark = h('span', { class: 'fam-wiz-mark' }, Fam.appMark(o.hero ? HERO_MARK_SIZE : MARK_SIZE));
    const badge = h('span', { class: 'fam-wiz-badge', 'aria-hidden': 'true' }, Fam.icon('check', { size: BADGE_CHECK_SIZE }));
    const bubble = h('p', { class: 'fam-wiz-bubble' }, o.guide);
    const el = h('div', { class: ['fam-wiz-guide', o.tone === 'calm' ? 'is-calm' : ''] }, h('span', { class: 'fam-wiz-mascot' }, mark, badge), bubble);
    return { el, mark, badge, bubble };
  }

  function whyBlock(why) {
    if (!why) return null;
    const panel = h('div', { class: 'fam-wiz-why__text', id: Fam.id('why'), hidden: true }, why);
    const toggle = h('button', { type: 'button', class: 'fam-wiz-why__toggle', 'aria-expanded': 'false', 'aria-controls': panel.id }, 'Why?');
    toggle.addEventListener('click', () => {
      const open = toggle.getAttribute('aria-expanded') !== 'true';
      toggle.setAttribute('aria-expanded', String(open));
      panel.hidden = !open;
    });
    return h('div', { class: 'fam-wiz-why' }, toggle, panel);
  }

  // Mounts the wizard frame into a screen or sheet. Returns the handle described at the top of this file.
  function mount(ctx, el, o) {
    const index = o.step ? indexOf(o.step) : -1;
    if (o.step && index < 0) throw new Error('Unknown wizard step ' + o.step);
    el.classList.add('fam-wiz-screen');
    el.prepend(header(ctx, o, index));
    const guide = index >= 0 ? guideRow(o) : null;
    const task = h('div', { class: 'fam-wiz-task' });
    const status = h('div', { class: 'fam-wiz-status', role: 'status' });
    const why = whyBlock(o.why);
    if (why && o.whyLast) why.classList.add('is-last');
    // side = guide, lead, Why? (left half in book, top half in tabletop); main = the step's task and status.
    const side = h('div', { class: 'fam-wiz-side' }, guide ? guide.el : null, o.lead ? h('p', { class: 'fam-wiz-lead' }, o.lead) : null, why);
    ctx.body.append(h('div', { class: ['fam-wiz', o.hero ? 'is-hero' : ''] }, side, h('div', { class: 'fam-wiz-main' }, task, status)));

    let primaryHandler = () => {};
    const primary = Fam.ui.button({ label: ' ', variant: 'filled', onClick: () => primaryHandler() });
    const actions = h('div', { class: 'fam-wiz-actions' }, primary);
    ctx.dock.append(actions);
    let secondary = null;
    const handle = {
      task,
      setPrimary(p) {
        if (p.label !== undefined) primary.querySelector('.fam-btn__label').textContent = p.label;
        if (p.disabled !== undefined) primary.disabled = Boolean(p.disabled);
        if (p.onClick) primaryHandler = p.onClick;
      },
      setSecondary(s) {
        if (secondary) secondary.remove();
        secondary = s ? Fam.ui.button({ label: s.label, variant: 'text', autofocus: s.autofocus, onClick: s.onClick }) : null;
        if (secondary) actions.prepend(secondary);
      },
      setGuide(text, tone) {
        if (!guide) return;
        guide.bubble.textContent = text;
        guide.el.classList.toggle('is-calm', tone === 'calm');
      },
      setBusy(text) {
        status.replaceChildren(...(text ? [Fam.ui.spinner(text)] : []));
        primary.disabled = Boolean(text);
        if (text) ctx.announce(text, 'polite');
      },
      wiggle() {
        if (!guide || guide.el.classList.contains('is-calm') || Fam.layout.get().reducedMotion) return;
        guide.mark.classList.add('is-wiggle');
        ctx.after(WIGGLE_MS, () => guide.mark.classList.remove('is-wiggle'));
      },
      complete() {
        if (guide) guide.badge.classList.add('is-on');
        handle.wiggle();
      },
      celebrate() {
        if (Fam.layout.get().reducedMotion) return;
        const burst = h('div', { class: 'fam-wiz-confetti', 'aria-hidden': 'true' },
          Array.from({ length: CONFETTI_PARTICLES }, (_, i) => h('span', { class: 'fam-wiz-piece c' + (i % CONFETTI_COLOURS), style: '--i:' + i })));
        el.append(burst);
        ctx.after(CONFETTI_MS, () => burst.remove());
      },
    };
    handle.setPrimary(o.primary || { label: 'Next' });
    handle.setSecondary(o.secondary || null);
    if (o.hero) handle.wiggle();
    return handle;
  }

  lib.wizard = Object.freeze({ STEPS, mount, indexOf });
}(window.Fam = window.Fam || {}));
