'use strict';
// QA F-4 (2026-12-22): every decision-card button has a touch target of at least 48 dp (the visual height may stay 32 dp, the target is the ::after hit area), and the two
// buttons of a pair keep the same height (each is as wide as its own label, DEC-163). SC-24 (permission) and SC-27 (plan review) are measured as screens of their own and the pair as a unit.
const { C } = require('../c.js');

const MEASURE = ['do', 'define the measurer: visual size and hit area (the ::after extension) of every decision button on screen', () => {
  window.__hit = (sel) => Array.from(document.querySelectorAll(sel || '.fam-decision .fam-btn')).filter((b) => b.getBoundingClientRect().width > 0).map((b) => {
    const after = getComputedStyle(b, '::after'); const hitH = after.content === 'none' ? 0 : parseFloat(after.height) + 2; // the 1 px border is outside the padding box
    return { name: b.textContent.trim(), w: b.offsetWidth, h: b.offsetHeight, hit: Math.max(hitH, b.offsetHeight) };
  });
}];
const PAIR = (label) => ['assert', label + ': a pair of two buttons, the same height (each as wide as its own label, DEC-163), each with a 48 dp or larger hit area and a visual height of at least 30 dp', () => {
  const list = window.__hit(); if (list.length !== 2) return 'buttons found: ' + JSON.stringify(list);
  const [a, b] = list;
  if (a.h !== b.h) return 'heights differ: ' + JSON.stringify(list);
  return (list.every((x) => x.hit >= 48 && x.h >= 30)) || JSON.stringify(list);
}];

module.exports = [
  C('C-024-T1', 'chat', 'Decision cards: the Deny / Allow once and Keep planning / Approve pairs have the same height and at least a 48 dp touch target, on the card screens and in the chat', ['US-035', 'US-036'], ['SC-24', 'SC-27'], ['phone', 'fold-book', 'tablet-landscape'], [
    MEASURE,
    ['do', 'open the permission card (SC-24)', (Fam) => { Fam.router.push('SC-24', { sessionId: 's02', cardId: 'k-perm-1' }); }], ['adv', 800],
    PAIR('SC-24'),
    ['do', 'open the plan review card (SC-27)', (Fam) => { Fam.router.push('SC-27', { sessionId: 's04', cardId: 'k-plan-1' }); }], ['adv', 800],
    PAIR('SC-27'),
    ['assert', 'negative control: a 22 dp button with no hit extension is rejected by the same measure', () => {
      const host = document.createElement('div'); host.className = 'neg-probe'; host.innerHTML = '<button class="neg-btn" style="all:unset;display:block;height:22px;width:100px">A</button><button class="neg-btn" style="all:unset;display:block;height:22px;width:100px">B</button>';
      document.querySelector('.fam-app').append(host); const list = window.__hit('.neg-probe .neg-btn'); host.remove();
      const small = list.filter((x) => x.h === 22);
      return (small.length === 2 && small.every((x) => x.hit < 48)) || JSON.stringify(list);
    }]]),
];
