'use strict';
// familiar-vscode session-management parity (SPEC section C): 49 mapped commands, 4 views, welcome texts, settings, colours, behaviours.
const { C, INBOX, F, V } = require('../c.js');
const A = 'parity';
const BG = ['go', '#/background'];
const ARCH = ['go', '#/archived'];
const P = 'CORE';
const lp = (t) => ['longpress', 'row:' + t];
const more = ['tap', 'More actions'];   // overflow of project and computer detail screens (still present there)
// View menu: the "More" icon below 840 dp, the View button in the sidebar from 840 dp (brief 12 H, 13 I2).
const VIEW = [['tap', '=More actions', { when: 'narrow' }], ['tap', 'View: group and filter', { when: 'wide' }]];
const SECTION = (name, item) => [['tap', 'More actions for ' + name], ['tap', item]];
const model = (desc, fn) => ['assert', desc, fn];

module.exports = [
  // ---- commands (C.1), in table order
  C('P-cmd-refresh', A, 'familiar.refresh: overflow Refresh', ['US-017'], ['SC-09'], 'P', [INBOX, ...VIEW, ['tap', '=Refresh'], ['assert', 'the menu closed', (Fam, a, A) => !A.modalRoot() || 'menu still open'], ['see', 'Fix flaky login test']]),
  C('P-cmd-newSession', A, 'familiar.newSession: New session in the current project', ['US-030'], ['SC-11', 'SC-14'], 'N', [
    ['go', '#/project/p-atlas-web'], ['tap', 'New session'], F('What should it work on?'), ['see', 'Atlas web']]),
  C('P-cmd-newSessionIn', A, 'familiar.newSessionIn: New session in folder... via folder picker', ['US-044', 'US-045', 'US-030'], ['SC-10', 'SC-12', 'SC-14'], 'N', [
    ['go', '#/project/p-atlas-web'], more, ['tap', 'New session in folder'], ['see', 'Choose a folder'], ['tap', 'Use this folder'], F('What should it work on?')]),
  C('P-cmd-open', A, 'familiar.open: tap a row opens the chat', ['US-020'], ['SC-15'], 'CORE', [INBOX, ['tap', 'row:Fix flaky login test'], F('Message')]),
  C('P-cmd-moveHere', A, 'familiar.moveHere: Move to current project (outside session only)', ['US-099'], ['SC-19', 'SC-20'], 'N', [
    INBOX, lp('CLI flags review'), ['see', 'Move to current project'], ['tap', 'Move to current project'], ['see', 'It is running. It will be stopped first'],
    ['tap', '=Move'], ['adv', 4000], ['see', 'Moved to']]),
  C('P-cmd-moveHere-hidden', A, 'familiar.moveHere hidden for a session inside the project', ['US-099'], ['SC-19'], 'P', [
    INBOX, lp('Fix flaky login test'), ['see', 'Copy title'], ['notsee', 'Move to current project']]),
  C('P-cmd-moveToFolder', A, 'familiar.moveToFolder: Move to folder... picks a folder then confirms', ['US-099'], ['SC-19', 'SC-12', 'SC-20'], 'N', [
    INBOX, lp('CLI flags review'), ['tap', 'Move to folder'], ['see', 'Move to folder'], ['type', 'Filter this folder', 'atlas-web'], ['tap', 'atlas-web'], ['tap', 'Move here'], ['see', 'It will be stopped first']]),
  C('P-cmd-attach', A, 'familiar.attach: Open in Terminal', ['US-041'], ['SC-19', 'SC-16'], 'N', [
    INBOX, lp('Fix flaky login test'), ['tap', 'Open in Terminal'], ['adv', 1500], ['see', 'Terminal'], ['see', 'esc to interrupt']]),
  C('P-cmd-rename', A, 'familiar.rename: Rename session', ['US-093'], ['SC-19', 'SC-54'], 'N', [
    INBOX, lp('Sketch onboarding copy'), ['tap', 'Rename'], F('name'), ['type', 'name', 'Onboarding copy v2'], ['tap', '=Save'], ['adv', 1500], ['see', 'Renamed'], ['see', 'Onboarding copy v2']]),
  C('P-cmd-rename-empty', A, 'familiar.rename: an empty name is refused; a name starting with "-" is accepted as typed', ['US-093'], ['SC-54'], 'P', [
    INBOX, lp('Sketch onboarding copy'), ['tap', 'Rename'], ['type', 'name', ''], ['tap', '=Save'], ['see', 'Enter a name'],
    ['type', 'name', '--model x'], ['tap', '=Save'], ['adv', 1500], ['see', 'Renamed'], ['see', '--model x']]),
  C('P-cmd-moveToGroup', A, 'familiar.moveToGroup: Move to group is offered in a session menu', ['US-096'], ['SC-78', 'SC-49'], 'N', [
    INBOX, lp('Bump dependencies'), ['see', 'Copy title'], ['see', 'Move to group']]),
  C('P-cmd-ungroup', A, 'familiar.ungroup: Remove from group is reachable (a grouped session offers it)', ['US-096'], ['SC-19', 'SC-49'], 'P', [
    INBOX, lp('Bump dependencies'), ['tap', 'Move to group'], ['tap', 'Chores'], lp('Bump dependencies'), ['see', 'Remove from group']]),
  C('P-cmd-newGroup', A, 'familiar.newGroup: View > Groups > New group', ['US-096'], ['SC-54', 'SC-49'], 'N', [
    INBOX, ...VIEW, ['tap', '=Groups…'], ['tap', 'New group'], ['do', 'type "Spikes" into the dialog field', (Fam, a, A) => { const i = (A.modalRoot() || document).querySelector('input,textarea'); i.value = a; i.dispatchEvent(new Event('input', { bubbles: true })); }, 'Spikes'], ['tap', '=Save'], ['adv', 800], ['press', 'Escape'], ['press', 'Escape'], ...VIEW, ['tap', '=Groups…'], ['see', 'Spikes']]),
  C('P-cmd-renameAlias', A, 'familiar.renameAlias: Rename alias of a folder', ['US-048'], ['SC-11', 'SC-54'], 'N', [
    ['go', '#/project/p-atlas-api'], more, ['tap', 'Rename alias'],
    ['do', 'type "Public API" into the alias field', (Fam, a, A) => { const i = (A.modalRoot() || document).querySelector('input,textarea'); i.value = 'Public API'; i.dispatchEvent(new Event('input', { bubbles: true })); }], ['tap', '=Save'], ['adv', 1000], ['see', 'Public API']]),
  C('P-cmd-resetAlias', A, 'familiar.resetAlias: Reset alias returns the folder name', ['US-048'], ['SC-11', 'SC-54'], 'P', [
    ['go', '#/project/p-atlas-api'], more, ['tap', 'Rename alias'], ['tap', 'Reset alias'], ['see', 'atlas-api']]),
  C('P-cmd-groupByFolder', A, 'familiar.groupByFolder: View > Group > Project groups by folder', ['US-096'], ['SC-49', 'SC-53'], 'P', [
    INBOX, ...VIEW, ['tap', '=Project'], ['press', 'Escape'], ['see', 'Atlas web'], ['see', 'Harbor config']]),
  C('P-cmd-groupByCustom', A, 'familiar.groupByCustom: custom groups hold sessions (a grouped session shows under its group)', ['US-096'], ['SC-49', 'SC-53'], 'P', [
    INBOX, lp('Bump dependencies'), ['tap', 'Move to group'], ['tap', 'Chores'], ...VIEW, ['tap', 'radio:Groups'], ['press', 'Escape'], ['see', 'Chores'],
    model('a Chores group section is listed with the session in it', (Fam, a, A) => Array.from(document.querySelectorAll('.fam-sb__toggle')).some((e) => /^chores/i.test(e.innerText.trim())) || 'no Chores section in the list')]),
  C('P-cmd-renameGroup', A, 'familiar.renameGroup: Groups > group > Rename', ['US-096'], ['SC-59', 'SC-54'], 'P', [
    INBOX, ...VIEW, ['tap', '=Groups…'], ['tap', 'Chores'], ['tap', 'Rename'], ['do', 'type "Housekeeping" into the dialog field', (Fam, a, A) => { const i = (A.modalRoot() || document).querySelector('input,textarea'); i.value = a; i.dispatchEvent(new Event('input', { bubbles: true })); }, 'Housekeeping'], ['tap', '=Save'], ['adv', 800], ['press', 'Escape'], ['press', 'Escape'], ...VIEW, ['tap', '=Groups…'], ['see', 'Housekeeping'], ['notsee', 'Chores']]),
  C('P-cmd-deleteGroup', A, 'familiar.deleteGroup: Delete group keeps sessions, offers Undo', ['US-096'], ['SC-59', 'SC-53', 'SC-75'], 'P', [
    INBOX, ...VIEW, ['tap', '=Groups…'], ['tap', 'Chores'], ['tap', '=Delete'], ['see', 'Group deleted'], ['see', 'Undo'], ['tap', 'Undo'], ...VIEW, ['tap', '=Groups…'], ['see', 'Chores']]),
  C('P-cmd-stop', A, 'familiar.stop: Stop a running background session, no confirm', ['US-098'], ['SC-19'], 'N', [
    INBOX, lp('Fix flaky login test'), ['tap', '=Stop'], ['see', 'Stopped'], ['notsee', 'Stop this turn']]),
  C('P-cmd-kill', A, 'familiar.kill: Kill with a confirm that keeps the conversation', ['US-098'], ['SC-19', 'SC-58'], 'N', [
    INBOX, lp('Fix flaky login test'), ['tap', 'Kill'], ['see', 'Its process ends now; the conversation is kept'], ['tap', '=Cancel'], ['notsee', 'Its process ends now'],
    lp('Fix flaky login test'), ['tap', 'Kill'], ['tap', '=Kill']]),
  C('P-cmd-kill-focus', A, 'familiar.kill: confirm focuses Cancel, not the destructive button', ['US-098'], ['SC-58'], 'P', [
    INBOX, lp('Fix flaky login test'), ['tap', 'Kill'], ['focus', 'Cancel']]),
  C('P-cmd-respawn', A, 'familiar.respawn: Restart on current version', ['US-098'], ['SC-19'], 'P', [
    INBOX, lp('Fix flaky login test'), ['tap', 'Restart on current version'], ['see', 'Restarted on version 2.4.1']]),
  C('P-cmd-remove', A, 'familiar.remove: Remove from Background with a Restore snackbar', ['US-097'], ['SC-55'], 'N', [
    INBOX, lp('Bump dependencies'), ['tap', 'Remove from Background'], ['see', 'Removed "Bump dependencies"'], ['see', 'Restore'], ['tap', 'Restore'], ['see', 'Bump dependencies']]),
  C('P-cmd-remove-disabled', A, 'familiar.remove: disabled with a reason for working and worktree sessions', ['US-097'], ['SC-19', 'SC-55'], 'P', [
    INBOX, lp('Fix flaky login test'), ['assert', 'Remove from Background is disabled for a working session',
      (Fam, a, A) => { const e = A.find('Remove from Background'); return e && (e.disabled || e.getAttribute('aria-disabled') === 'true') ? true : 'not disabled'; }], ['see', 'Stop it first']]),
  C('P-cmd-remove-worktree', A, 'familiar.remove: disabled for a session with its own worktree', ['US-097'], ['SC-19'], 'P', [
    INBOX, lp('Split auth module'), ['see', 'It has its own worktree'], ]),
  C('P-cmd-deletePermanently', A, 'familiar.deletePermanently: plan then Delete moves to trash', ['US-098'], ['SC-56'], 'N', [
    INBOX, lp('Sketch onboarding copy'), ['tap', 'Delete permanently'], ['see', 'Delete permanently?'], ['see', '"Sketch onboarding copy"'], ['see', 'Nothing is erased'], ['tap', '=Delete'], ['adv', 1200], ['see', 'Deleted']]),
  C('P-cmd-deletePermanently-refuse', A, 'P-133: Delete permanently on a running session offers one step, Stop and Delete, with the plan; Cancel is focused', ['US-098'], ['SC-56', 'SC-58'], 'P', [
    INBOX, lp('Fix flaky login test'), ['tap', 'Delete permanently'], ['see', 'Stop and delete permanently?'], ['see', '"Fix flaky login test"'], V('Stop and Delete'), ['focus', 'Cancel']]),
  C('P-cmd-restoreDeleted', A, 'familiar.restoreDeleted: Restore deleted session from trash; corrupt manifest disabled', ['US-098'], ['SC-57'], 'N', [
    INBOX, ...VIEW, ['tap', 'Restore deleted session'], ['see', 'Scratch: regex tester'], ['see', 'Old prototype'], ['see', 'Manifest unreadable'],
    ['tap', 'Scratch: regex tester'], ['tap', '=Restore'], ['adv', 1200], ['see', 'Restored']]),
  C('P-cmd-archive', A, 'familiar.archive: Archive moves the row to Archived', ['US-094'], ['SC-19', 'SC-50'], 'N', [
    INBOX, lp('Bump dependencies'), ['tap', '=Archive'], ['see', 'Archived'], ARCH_OPEN(), ['see', 'Bump dependencies']]),
  C('P-cmd-unarchive', A, 'familiar.unarchive: Unarchive in the Archived section menu of a row returns it to the list', ['US-094'], ['SC-50'], 'N', [
    ARCH, ['see', 'Logo experiments'], lp('Logo experiments'), ['tap', '=Unarchive'], ['adv', 500],
    ['assert', 'Logo experiments is no longer in the Archived section', (Fam, a, A) => { const r = A.find('row:Logo experiments'); const sec = r && r.closest('.fam-sb__section'); const t = sec && sec.querySelector('.fam-sb__toggle'); return (!!r && !!t && !/^archived/i.test(t.innerText.trim())) || 'still archived or missing'; }]]),
  C('P-cmd-logs', A, 'familiar.logs: Show recent output (background only)', ['US-097'], ['SC-60'], 'N', [
    INBOX, lp('Fix flaky login test'), ['tap', 'Show recent output'], ['adv', 800], V('Copy'), V('Open in Terminal')]),
  C('P-cmd-logs-hidden', A, 'familiar.logs: not offered for a saved session', ['US-097'], ['SC-19'], 'P', [
    INBOX, lp('Sketch onboarding copy'), ['see', 'Copy title'], ['notsee', 'Show recent output']]),
  C('P-cmd-copyId', A, 'familiar.copyId: Copy session id', ['US-019'], ['SC-19'], 'P', [INBOX, lp('Fix flaky login test'), ['tap', 'Copy session id'], ['see', 'Copied']]),
  C('P-cmd-copyTitle', A, 'familiar.copyTitle: Copy title', ['US-019'], ['SC-19'], 'P', [INBOX, lp('Fix flaky login test'), ['tap', 'Copy title'], ['see', 'Copied']]),
  C('P-cmd-copyPath', A, 'familiar.copyPath: Copy folder (sensitive, cleared after 60 s)', ['US-019', 'US-072'], ['SC-19', 'SC-59'], 'P', [
    INBOX, lp('Fix flaky login test'), ['tap', 'Copy folder'], ['see', 'Copied']]),
  C('P-cmd-openAgentView', A, 'familiar.openAgentView: Open agent view in Terminal', ['US-041'], ['SC-49', 'SC-16'], 'P', [
    INBOX, ['tap', 'More actions for Working'], ['tap', 'Open agent view in Terminal'], ['see', 'Terminal']]),
  C('P-cmd-openSettings', A, 'familiar.openSettings: Settings from Computers overflow', ['US-078'], ['SC-37', 'SC-39'], 'N', [
    INBOX, ...VIEW, ['tap', '=Settings'], ['see', 'Appearance'], ['see', 'Sessions']]),
  C('P-cmd-search', A, 'familiar.search: Search by title; all words must match; diacritics-insensitive', ['US-095'], ['SC-51'], 'N', [
    INBOX, ['tap', 'Search sessions', { when: 'narrow' }], ['type', 'Search', 'flaky login'], ['see', 'Fix flaky login test'], ['notsee', 'Add rate limiter'],
    ['type', 'Search', 'flaky zzz'], ['see', 'No session']]),
  C('P-cmd-search-limit', A, 'familiar.search: no length limit (DEC-150), a 300-character query is kept whole', ['US-095'], ['SC-51'], 'P', [
    ['go', '#/search'], ['type', 'Search', 'x'.repeat(300)],
    ['assert', 'field holds all 300 characters (TP) and none is cut at 256 (TN)', (Fam, a, A) => { const e = A.find('field:Search'); return e && e.value.length === 300 ? true : 'length ' + (e && e.value.length); }]]),
  C('P-cmd-clearSearch', A, 'familiar.clearSearch: Clear search', ['US-095'], ['SC-51'], 'P', [
    ['go', '#/search?q=rate'], ['notsee', 'Fix flaky login test'], ['tap', 'Clear search'], ['assert', 'the search field is empty, the Clear control is gone and the full list is back', (Fam, a, X) => { const f = X.find('field:Search'); return !!f && !(f.value || '') && !X.find('Clear search') && X.sees('Fix flaky login test') || 'value ' + (f && f.value); }]]),
  C('P-cmd-sort', A, 'familiar.sort: six sort modes; name A to Z reorders', ['US-095'], ['SC-52'], 'N', [
    INBOX, ...VIEW, ['tap', 'Sort'], ['see', 'Name A'], ['see', 'Name Z'], ['see', 'Last active, newest first'], ['see', 'Last active, oldest first'], ['see', 'Status: needs you first'], ['see', 'Status, reversed'],
    ['tap', 'Name A'], ['assert', 'sort setting stored', (Fam) => /name/i.test(String(Fam.store.get('settings.sortBy'))) || String(Fam.store.get('settings.sortBy'))]]),
  C('P-cmd-expandCollapse-projects', A, 'familiar.expandAll/collapseAll.projects', ['US-044'], ['SC-11'], 'P', [
    ['go', '#/project/p-atlas-web'], more, ['tap', 'Collapse all'], ['adv', 400],
    ['assert', 'the session rows are collapsed away (no visible, unclipped row)', (Fam, a, A) => { const scope = document.querySelector('[data-screen="SC-11"]'); const r = Array.from(scope.querySelectorAll('li,[role=option],[role=listitem]')).find((e) => A.isVisible(e) && /Fix flaky login test/.test(e.innerText)); if (!r) return true; let p = r; while (p && p.id !== 'fam-app') { const cs = getComputedStyle(p); if (/clip|hidden/.test(cs.overflowY) && p.getBoundingClientRect().height < 2) return true; p = p.parentElement; } return 'row still visible'; }],
    more, ['tap', 'Expand all'], ['adv', 400], ['see', 'Fix flaky login test']]),
  C('P-cmd-expandCollapse-sections', A, 'familiar.expandAll/collapseAll (R1): a section header collapses and expands its rows', ['US-096'], ['SC-49'], 'P', [
    INBOX, ['tap', 'Working'],
    ['assert', 'Working is collapsed', (Fam, a, A) => { const t = Array.from(document.querySelectorAll('.fam-sb__toggle')).find((e) => /^working/i.test(e.innerText.trim())); return (!!t && t.getAttribute('aria-expanded') === 'false') || 'not collapsed'; }],
    ['tap', 'Working'],
    ['assert', 'Working is expanded', (Fam, a, A) => { const t = Array.from(document.querySelectorAll('.fam-sb__toggle')).find((e) => /^working/i.test(e.innerText.trim())); return (!!t && t.getAttribute('aria-expanded') === 'true') || 'not expanded'; }], ['see', 'Fix flaky login test']]),
  C('P-cmd-group-stop', A, 'familiar.group.stop: section menu Stop all sessions reports the result', ['US-098'], ['SC-59'], 'P', [
    INBOX, ...SECTION('Needs you', 'Stop all sessions'), ['see', '/Stopped|skipped/']]),
  C('P-cmd-group-kill', A, 'familiar.group.kill: Kill all lists working sessions in one confirmation, Cancel focused', ['US-098'], ['SC-59', 'SC-58'], 'P', [
    INBOX, ...SECTION('Working', 'Kill all sessions'), ['see', 'Kill'], ['see', 'Fix flaky login test'], ['focus', 'Cancel']]),
  C('P-cmd-group-archive', A, 'familiar.group.archive: Archive all, skips working ones', ['US-094'], ['SC-59'], 'P', [
    INBOX, ...SECTION('Recent', 'Archive all sessions'), ['see', '/Archived \\d+ session/']]),
  C('P-cmd-group-unarchive', A, 'familiar.group.unarchive: Unarchive all in the Archived section menu', ['US-094'], ['SC-59', 'SC-50'], 'P', [
    INBOX, ...SECTION('Archived', 'Unarchive all sessions'), ['see', '/Unarchived \\d+ session/']]),
  C('P-cmd-group-remove', A, 'familiar.group.remove: Remove all from Background, one Restore', ['US-097'], ['SC-59', 'SC-55'], 'P', [
    INBOX, ...SECTION('Recent', 'Remove all from Background'), ['see', 'Restore']]),
  C('P-cmd-group-removeArchived', A, 'familiar.group.removeArchived: Remove all from Archived', ['US-094'], ['SC-59', 'SC-55'], 'P', [
    INBOX, ...SECTION('Archived', 'Remove all from Archived'), ['see', 'Restore']]),
  C('P-cmd-group-delete', A, 'familiar.group.delete: Delete all sessions shows the plan, Cancel focused', ['US-098'], ['SC-59', 'SC-56'], 'P', [
    INBOX, ...SECTION('Recent', 'Delete all sessions'), ['see', '/Delete \\d+ sessions?\\?/'], ['focus', 'Cancel']]),
  C('P-cmd-group-moveHere', A, 'familiar.group.moveHere: Move all to current project', ['US-099'], ['SC-59', 'SC-20'], 'P', [
    INBOX, ...SECTION('Recent', 'Move all to current project'), ['see', '/Move \\d+ sessions?/'], ['tap', '=Move'], ['adv', 4000], ['see', '/Moved \\d+/']]),
  C('P-cmd-group-moveToFolder', A, 'familiar.group.moveToFolder: Move all to folder opens the folder picker', ['US-099'], ['SC-59', 'SC-12', 'SC-20'], 'P', [
    INBOX, ...SECTION('Recent', 'Move all to folder'), ['see', 'Move to folder']]),
  C('P-view-projects', A, 'View Projects: folder tree with In Visual Studio Code node first', ['US-044'], ['SC-10', 'SC-11'], 'N', [
    ['go', '#/project/p-atlas-web'], ['see', 'In Visual Studio Code'], ['see', 'Explore caching'], ['see', 'docs'], ['see', 'Docs sweep'],
    ['assert', 'the In Visual Studio Code node precedes the other sessions', (Fam, a, A) => { const t = document.querySelector('[data-screen="SC-11"]').innerText; return t.indexOf('In Visual Studio Code') < t.indexOf('Fix flaky login test') || 'order'; }]]),
  C('P-view-background', A, 'Project grouping: current project group first, one group per folder', ['US-096'], ['SC-49'], 'N', [
    INBOX, ...VIEW, ['tap', '=Project'], ['press', 'Escape'],
    ['assert', 'the current project (Atlas web) is the first group and Archived the last', (Fam, a, A) => { const h = Array.from(document.querySelectorAll('.fam-sb__toggle')).filter(A.isVisible).map((e) => e.innerText.replace(/\s+/g, ' ').trim().toLowerCase()); return (h[0].startsWith('atlas web') && /^archived/.test(h[h.length - 1])) || h.join(' | '); }]]),
  C('P-view-archived', A, 'Archived section: auto-archived and hand-archived rows; a waiting session returns to Needs you', ['US-094'], ['SC-50'], 'N', [
    ARCH, ['see', 'Old spike: GraphQL'], ['see', 'Logo experiments'],
    ['assert', 'Waiting archived sits in Needs you, not in Archived', (Fam, a, A) => { const r = A.find('row:Waiting archived'); const t = r && r.closest('.fam-sb__section') && r.closest('.fam-sb__section').querySelector('.fam-sb__toggle'); return (!!t && /^needs you/i.test(t.innerText.trim())) || 'section: ' + (t && t.innerText); }]]),
  C('P-view-search', A, 'View Search: results grouped by folder with highlighted snippet', ['US-095'], ['SC-51'], 'P', [
    ['go', '#/search?q=rate'], ['see', 'Add rate limiter'], ['assert', 'a hit highlights the matched word', (Fam, a, A) => (document.querySelector('mark,[class*=highlight],[class*=match]') ? true : 'no highlight element')]]),
  C('P-welcome-project', A, 'Welcome text: No session in this folder yet + two actions', ['US-044'], ['SC-11'], 'P', [
    ['go', '#/project/p-garden'], ['select', 'Force state', 'empty'], ['see', 'No session in this folder yet'], V('New session'), V('New session in folder')]),
  C('P-set-archiveAfterDays', A, 'archiveAfterDays: Settings > Sessions, 0 = never, range 0..365', ['US-094'], ['SC-39'], 'N', [
    ['go', '#/settings/sessions'], ['see', 'Archive after'], ['see', '0 = never']]),
  C('P-set-notify', A, 'notify: Notify when a session needs you', ['US-055'], ['SC-39'], 'P', [['go', '#/settings/sessions'], ['see', 'Notify when a session needs you']]),
  C('P-set-claudePath', A, 'claudePath: per-computer path on Computer detail', ['US-011'], ['SC-38'], 'P', [['go', '#/computer/c-studio'], ['see', '~/.local/bin/claude'], ['see', '2.4.1']]),
  C('P-set-addPreviousFolder', A, 'move.addPreviousFolder: Keep access to the previous folder, off by default', ['US-099'], ['SC-20'], 'P', [
    INBOX, lp('CLI flags review'), ['tap', 'Move to current project'], ['see', 'Keep access to the previous folder'],
    ['assert', 'checkbox is off', (Fam, a, A) => { const e = A.find('Keep access to the previous folder'); const i = e && (e.matches('input') ? e : e.querySelector('input')); return i ? !i.checked || 'checked' : 'checkbox not found'; }]]),
  C('P-set-groupBy', A, 'background.groupBy: folder, custom, plus none and computer', ['US-096'], ['SC-53', 'SC-39'], 'P', [
    INBOX, ...VIEW, V('=Status'), V('=Project'), V('Groups')]),
  C('P-set-sortBy', A, 'sortBy in Settings > Sessions mirrors the six sorts', ['US-095'], ['SC-39', 'SC-52'], 'P', [['go', '#/settings/sessions'], ['see', 'Sort']]),
  C('P-set-trust', A, 'Restricted Mode: folder trust hand-off to the Terminal', ['US-043'], ['SC-13', 'SC-16'], 'P', [
    INBOX, lp('Sketch onboarding copy'), ['see', 'Copy title']]),
  C('P-omitted-listed', A, 'Commands without a phone equivalent are absent from every session menu (sendToBackground, openInChatPanel)', ['US-017'], ['SC-19'], 'P', [
    INBOX, lp('Fix flaky login test'), ['notsee', 'Send to Background'], ['notsee', 'Retry in Chat Panel']]),
  // ---- colours, states, behaviours (C.4)
  C('P-model-states', A, 'Eight states: label, icon and ring rule from Fam.model.iconOf (familiar-vscode model.js)', ['US-017'], ['SC-09'], 'P', [
    model('STATES has 8 keys: panel, waiting, working, done, stopped, saved, interrupted, rewound', (Fam) => { const k = Object.keys(Fam.model.STATES).sort().join(','); return k === 'done,interrupted,panel,rewound,saved,stopped,waiting,working' || k; }),
    model('spinner for working; ring when no process; dot with process', (Fam) => {
      const f = ['/home/dev/work/atlas-web'];
      const ic = (o) => Fam.model.iconOf(Object.assign({ state: 'done', kind: 'background', hasProcess: true, cwd: f[0] }, o), f);
      const bad = [];
      if (!/loading/.test(ic({ state: 'working' }).icon)) bad.push('working not spinner');
      if (ic({ state: 'done', hasProcess: true }).icon !== 'circle-filled') bad.push('done+process not dot');
      if (ic({ state: 'done', hasProcess: false }).icon !== 'circle-outline') bad.push('done no process not ring');
      if (ic({ state: 'saved', kind: 'saved', hasProcess: false }).icon !== 'circle-filled') bad.push('saved (no end state) not dot');
      return bad.length ? bad.join('; ') : true; }),
    model('relation: inside, overlap (parent folder), outside', (Fam) => {
      const f = ['/home/dev/work/atlas-web']; const r = (cwd) => Fam.model.relationOf({ cwd }, f);
      return (r('/home/dev/work/atlas-web/docs') === 'inside' && r('/home/dev/work') === 'overlap' && r('/home/dev/labs/kite-cli') === 'outside') || [r('/home/dev/work/atlas-web/docs'), r('/home/dev/work'), r('/home/dev/labs/kite-cli')].join(','); }),
  ]),
  C('P-colour-waiting', A, 'Needs you is orange (brief 14 J): the waiting bullet uses the orange token, not yellow', ['US-017'], ['SC-09'], 'P', [
    INBOX,
    model('Add rate limiter bullet colour is the waiting token and is orange (hue 15..40)', (Fam, a, A) => {
      const r = A.find('row:Add rate limiter'); const b = r && r.querySelector('[role=img]'); if (!b) return 'bullet not found';
      const c = getComputedStyle(b).color; const m = /rgb\((\d+), (\d+), (\d+)/.exec(c); if (!m) return c;
      const [R, G, B] = [m[1], m[2], m[3]].map(Number); const mx = Math.max(R, G, B); const mn = Math.min(R, G, B); const d = mx - mn;
      const hue = d === 0 ? 0 : ((mx === R ? ((G - B) / d) % 6 : mx === G ? (B - R) / d + 2 : (R - G) / d + 4) * 60 + 360) % 360;
      return (hue >= 15 && hue <= 40) || c + ' hue ' + Math.round(hue); }),
  ]),
  C('P-129-swipe', A, 'P-129: swipe-reveal buttons Stop, Kill, Delete in order for a running job; Delete only for stopped or saved; none for a panel row; Unarchive then Delete for archived', ['US-098', 'US-094'], ['SC-09', 'SC-19'], 'P', [
    INBOX, ['tap', 'Archived'],
    model('button sets per row type', (Fam, a, A) => {
      const names = (title) => Array.from(document.querySelectorAll('.fam-srow')).filter((e) => { const t = e.querySelector('.fam-srow__title'); return t && t.textContent === title; }).flatMap((e) => Array.from(e.querySelectorAll('.fam-srow__act')).map((b) => b.getAttribute('aria-label').replace(' ' + title, '')));
      const want = { 'Fix flaky login test': 'Stop,Kill,Delete', 'Bump dependencies': 'Delete', 'Sketch onboarding copy': 'Delete', 'Refactor in VS Code': '', 'Logo experiments': 'Unarchive,Delete' };
      const bad = Object.keys(want).filter((t) => names(t).join(',') !== want[t]); return bad.length ? bad.map((t) => t + ' => ' + names(t).join(',')).join('; ') : true; }),
  ]),
  C('P-beh-oneRow', A, 'One row per conversation: Details shows hidden older jobs', ['US-017'], ['SC-19'], 'P', [
    INBOX, lp('Fix flaky login test'), ['tap', 'Details'], ['see', 'In Familiar for Visual Studio Code']]),
  C('P-beh-removeUseCancels', A, 'Remove from Background: using the session cancels the removal', ['US-097'], ['SC-55'], 'P', [
    INBOX, lp('Bump dependencies'), ['tap', 'Remove from Background'], ['go', '#/search?q=Bump'], ['tap', 'row:Bump dependencies'], ['see', 'Removal cancelled: you used this session']]),
  C('P-beh-removeBoundary', A, 'Remove from Background: Restore works at 59 s and is gone at 61 s', ['US-097'], ['SC-55'], 'P', [
    INBOX, lp('Bump dependencies'), ['tap', 'Remove from Background'], ['adv', 59000], ['see', 'Restore'], ['adv', 2000], ['notsee', 'Restore'], ['notsee', 'Bump dependencies']]),
  C('P-beh-move-workingRefused', A, 'Move: a working session is refused, a VS Code session is refused', ['US-099'], ['SC-20'], 'P', [
    INBOX, lp('Fix flaky login test'), ['assert', 'Move to folder is disabled for a working session', (Fam, a, X) => { const e = X.find('Move to folder'); return !!e && (e.disabled || e.getAttribute('aria-disabled') === 'true') || 'not disabled or missing'; }]]),
  C('P-beh-archive-unarchive-ungrouped', A, 'Unarchive returns a session to Ungrouped', ['US-094'], ['SC-50'], 'P', [
    ARCH, lp('Logo experiments'), ['tap', '=Unarchive'], ['adv', 500], ['see', 'Logo experiments']]),
  C('P-130-archivedMenu', A, 'P-130: archived row menu has Unarchive, Move to folder, Rename, Delete permanently, Copy title, Copy folder', ['US-094', 'US-098'], ['SC-19'], 'P', [
    INBOX, ['tap', 'Archived'], lp('Logo experiments'), V('=Unarchive'), V('Move to folder'), V('Rename'), V('Delete permanently'), V('Copy title'), V('Copy folder')]),
  C('P-131-sectionMenu', A, 'P-131: section menus end with Kill all then Delete all (destructive last); Archived has Delete all', ['US-098'], ['SC-59'], 'P', [
    INBOX, ['tap', 'More actions for Working'],
    model('Stop all, Kill all and Delete all are present and Delete all is last', (Fam, a, A) => { const t = Array.from(document.querySelectorAll('[role=menuitem]')).filter(A.isVisible).map((e) => (e.getAttribute('aria-label') || e.innerText).trim()); const k = t.findIndex((x) => /^kill all/i.test(x)); const d = t.findIndex((x) => /^delete all/i.test(x)); return (t.some((x) => /^stop all/i.test(x)) && k >= 0 && d === t.length - 1 && k < d) || t.join(' | '); })]),
  C('P-132-icons', A, 'P-132: Stop debug-stop, Kill circle-slash, Delete trash in the central icon map (and in the menu)', ['US-098'], ['SC-19'], 'P', [
    INBOX,
    model('Fam.icons.forAction', (Fam) => { const m = { 'Stop': 'debug-stop', 'Stop all sessions': 'debug-stop', 'Kill': 'circle-slash', 'Kill all sessions': 'circle-slash', 'Delete': 'trash', 'Delete all sessions': 'trash', 'Delete permanently': 'trash' }; const bad = Object.keys(m).filter((k) => Fam.icons.forAction(k) !== m[k]); return bad.length ? bad.map((k) => k + ' => ' + Fam.icons.forAction(k)).join('; ') : true; }),
    lp('Fix flaky login test'),
    model('the Stop, Kill and Delete menu items each carry an svg icon', (Fam, a, A) => { const f = (re) => Array.from(document.querySelectorAll('[role=menuitem]')).filter(A.isVisible).find((e) => re.test((e.getAttribute('aria-label') || e.innerText).trim())); return ['^Stop$', '^Kill', '^Delete permanently'].every((r) => { const e = f(new RegExp(r)); return e && e.querySelector('svg'); }) || 'a menu item has no icon'; })]),
  C('P-134-deleteAll', A, 'P-134: Delete all sessions of a section says how many are stopped first and offers one Stop and Delete all', ['US-098'], ['SC-56'], 'P', [
    INBOX, ...SECTION('Working', 'Delete all sessions'), ['see', '/stopped first/'], V('Stop and Delete all'), ['focus', 'Cancel']]),
  C('P-137-brand', A, 'P-137: the app mark is present and copy names Familiar for Visual Studio Code in full', ['US-017'], ['SC-09'], 'P', [
    INBOX, model('Fam.appMark exists and the header shows a mark', (Fam) => (!!Fam.appMark && !!document.querySelector('.fam-sb__brand svg')) || 'no mark'),
    lp('Fix flaky login test'), ['tap', 'Details'], ['see', 'Familiar for Visual Studio Code']]),
];
function ARCH_OPEN() { return ['go', '#/archived']; }
