'use strict';
// Command menu setup views (SC-89..SC-97), usage and status, agents and workflows (SC-85, SC-98). The oracle is the story text
// as narrowed by the real-CLI spikes (SPK-42..46, 2026-12-21): hooks have no switch, MCP rows have no tool list, plan usage bars
// are hidden, the Workflows switch is hidden, the user CLAUDE.md is path and size only.
const { C, V } = require('../c.js');
const A = 'setup';
const SESSION = 'Fix flaky login test';
const chat = (t) => ['go', '#/session/{' + (t || SESSION) + '}/chat'];
// Open a Customize / Account / Support row of the Command menu from a session.
const MENU = (row, title) => [chat(title), ['tap', 'Commands'], ['tap', row]];
const BACK = ['tap', 'Back to commands'];
const modalHas = (what, selector) => ['assert', what, (Fam, a, X) => { const m = X.modalRoot(); return (!!m && !!m.querySelector(a)) || 'not found: ' + a; }, selector];
// The sheet's own text: the page behind it (sidebar, transcript) has its own "Failed" or "Weekly".
const modalShows = (what, pattern) => ['assert', what, (Fam, a, X) => { const m = X.modalRoot(); return (!!m && new RegExp(a, 'i').test(m.innerText)) || 'missing: ' + a; }, pattern];
const modalHides = (what, pattern) => ['assert', what, (Fam, a, X) => { const m = X.modalRoot(); return (!!m && !new RegExp(a, 'i').test(m.innerText)) || 'present: ' + a; }, pattern];
const modalLacks = (what, selector) => ['assert', what, (Fam, a, X) => { const m = X.modalRoot(); return (!!m && !m.querySelector(a)) || 'found: ' + a; }, selector];

module.exports = [
  C('CFG-143-1', A, 'MCP servers: one row per server with transport and a status word; no tool count and no tool list (only the /mcp modal has them)', ['US-143'], ['SC-89', 'SC-22'], 'N', [
    ...MENU('MCP servers'), ['see', 'filesystem'], ['see', 'github'], ['see', 'postgres-readonly'], ['see', 'browser'], ['see', 'stdio'], ['see', 'Connected'], ['see', 'Failed'], ['see', 'Disabled'],
    ['assert', 'no tool count in the sheet', (Fam, a, X) => { const m = X.modalRoot(); return (!!m && !/\d+ tools?\b/.test(m.innerText)) || 'a tool count is shown'; }],
    modalLacks('no row expands to a tool list', '[aria-expanded]'), BACK, ['see', 'Customize']]),
  C('CFG-143-2', A, 'Plugins and Hooks: read-only lists; hooks grouped by event with matcher and command, Familiar\'s own hook marked', ['US-143'], ['SC-90', 'SC-91', 'SC-22'], 'N', [
    ...MENU('Plugins'), ['see', 'commit-helper'], ['see', 'v0.8.2'], ['see', 'team-marketplace'], ['see', 'release-notes'], BACK,
    ['tap', 'Hooks'], ['see', 'PreToolUse'], ['see', 'PermissionRequest'], ['see', 'guard-bash.sh'], ['see', 'Edit|Write'], ['see', 'Familiar'],
    modalHas('Familiar\'s hook shows the lock with its reason', '[aria-label="Required for approvals; cannot be removed"]')]),
  C('CFG-143-3', A, 'Instructions and Memory list files with path and size; the user CLAUDE.md is path and size only, project files open', ['US-143'], ['SC-92', 'SC-22'], 'N', [
    ...MENU('Instructions'), ['see', 'CLAUDE.md'], ['see', 'user'], ['see', 'project'], ['see', 'KiB'],
    ['assert', 'the user CLAUDE.md row has no button (read-only, SR-19)', (Fam, a, X) => { const m = X.modalRoot(); const row = m && Array.from(m.querySelectorAll('.chat14-row')).find((r) => /user/i.test(r.innerText) && /CLAUDE\.md/.test(r.innerText)); return (!!row && !row.querySelector('button')) || (row ? 'user row is a button' : 'no user row'); }],
    ['assert', 'the project CLAUDE.md row is a button', (Fam, a, X) => { const m = X.modalRoot(); const row = m && Array.from(m.querySelectorAll('.chat14-row')).find((r) => /project/i.test(r.innerText) && /CLAUDE\.md/.test(r.innerText)); return (!!row && !!row.querySelector('button')) || 'project row is not a button'; }],
    BACK, ['tap', 'Memory'], ['see', 'MEMORY.md'], ['see', 'login-flake.md']]),
  C('CFG-143-4', A, 'Permission rules with their scope, filterable by scope; Sandbox state with write paths and network allow-list', ['US-143'], ['SC-94', 'SC-95', 'SC-22'], 'N', [
    ...MENU('Permission rules'), ['see', 'Bash(npm test:*)'], ['see', 'Bash(git push:*)'], ['see', 'View only'], ['tap', '=User'], ['see', 'Bash(git status)'], ['notsee', 'Bash(npm test:*)'], ['tap', '=Project'], ['see', 'Bash(npm test:*)'], ['notsee', 'Bash(git status)'],
    BACK, ['tap', 'Sandbox'], ['see', 'Allowed write paths'], ['see', 'Network allow-list'], ['see', 'registry.npmjs.org'], ['see', '/tmp']]),
  C('CFG-144-1', A, 'Usage shows the tokens used today and Refresh, no plan session or weekly bars; sign-in is managed on the computer', ['US-144'], ['SC-96', 'SC-22'], 'N', [
    ...MENU('Usage'), ['see', 'Tokens used today'], ['see', '1.3M'], V('Refresh usage'), ['see', 'Sign-in is managed by claude on the computer'], V('Open Terminal'),
    modalHides('no plan usage, weekly or reset time', 'Plan usage|Weekly|Session|Resets'), modalLacks('no progress bar', '[role=progressbar]')]),
  C('CFG-144-2', A, 'Status lists the Familiar and claude versions, model, computer and connection read-only with Copy details; the menu footer repeats the versions', ['US-144'], ['SC-97', 'SC-22'], 'N', [
    chat(), ['tap', 'Commands'], ['see', '/Familiar 0\\.1\\.0 . claude \\d/'], ['tap', 'Status'], ['see', 'Familiar'], ['see', 'claude CLI'], ['see', 'Model'], ['see', 'Computer'], ['see', 'Studio desktop'], ['see', 'Connection'], ['see', 'Connected'], V('Copy details'),
    modalLacks('no switch on a read-only status', '[role=switch]')]),
  C('CFG-147-2', A, 'Agents panel: the tree and background tasks are listed; an agent drill-down offers Open transcript and Stop agent, which asks once and stops only that agent', ['US-147'], ['SC-85'], 'N', [
    chat(), ['tap', '/[0-9]+ agents?, [0-9]+ running/'], ['see', 'Agents'], ['see', 'Background tasks'], ['see', 'Write the fix'],
    ['tap', 'Write the fix'], V('Open transcript'), V('Stop agent'), ['tap', '=Stop agent'], ['see', 'Stop this agent?'], ['tap', 'Cancel'], ['notsee', 'Stop this agent?'],
    ['tap', '=Stop agent'], ['tap', '=Stop agent'], ['adv', 600], ['see', 'Stopped'],
    ['assert', 'the main session keeps running', (Fam, a, X) => { const s = X.sess(a); return (!!s && s.state === 'working') || 'state=' + (s && s.state); }, SESSION]]),
  C('CFG-147-3', A, 'An agent\'s own transcript opens read-only', ['US-147'], ['SC-85', 'SC-15'], 'N', [
    chat(), ['tap', '/[0-9]+ agents?, [0-9]+ running/'], ['tap', 'Write the fix'], ['tap', 'Open transcript'], ['adv', 400], ['see', 'Write the fix'],
    ['assert', 'the opened transcript is read-only: no field to type into', (Fam, a, X) => { const m = X.modalRoot(); return (!!m && !m.querySelector('textarea,input,[contenteditable=true]')) || (m ? 'a field is shown' : 'no overlay'); }]]),
  C('CFG-148-1', A, 'A workflow call is one timeline group that opens the run view: name, status, phases, agents, Stop workflow, Open transcript, Copy result', ['US-148'], ['SC-98', 'SC-15'], 'N', [
    chat(), ['see', 'Running workflow review-changes'], ['tap', 'Running workflow review-changes'], ['see', 'review-changes'], ['see', 'Running'], ['see', 'Review'], ['see', 'Verify'], ['see', '/\\d of \\d agents done/'],
    V('Stop workflow'), V('Open transcript'), ['tap', '=Stop workflow'], ['see', 'Stop workflow review-changes?'], ['tap', 'Cancel'], ['notsee', 'Stop workflow review-changes?']]),
  C('CFG-148-2', A, 'The agents panel lists each workflow run once in a Workflows section above the tree; the Command menu has Workflow runs and no Workflows switch', ['US-148'], ['SC-85', 'SC-22'], 'N', [
    chat(), ['tap', '/[0-9]+ agents?, [0-9]+ running/'], ['see', 'Workflows'], ['see', 'review-changes'],
    ['assert', 'the run is listed once in the Workflows section', (Fam, a, X) => { const m = X.modalRoot(); const n = m ? m.querySelectorAll('[data-section="workflows"] li').length : -1; return n === 1 || 'rows: ' + n; }],
    ['press', 'Escape'], ['tap', 'Commands'], ['see', 'Workflow runs'], modalHides('no Workflows switch in the Command menu', 'Run multi-agent workflows')]),
  C('CFG-150-1', A, 'MCP: each server has an enabled switch that applies at once; a failed server offers Reconnect, which connects on the second try', ['US-150'], ['SC-89'], 'N', [
    ...MENU('MCP servers'), V('Disable filesystem'), ['tap', 'Disable filesystem'], V('Enable filesystem'), ['tap', 'Enable filesystem'], V('Disable filesystem'),
    V('Reconnect postgres-readonly'), ['tap', 'Reconnect postgres-readonly'], ['see', 'Connecting'], ['adv', 1500], modalShows('the first reconnect fails again', 'Failed'), ['tap', 'Reconnect postgres-readonly'], ['adv', 1500], modalHides('the second reconnect connects', 'Failed')]),
  C('CFG-150-2', A, 'Plugins: each plugin has an enabled switch; installing is not offered', ['US-150'], ['SC-90'], 'N', [
    ...MENU('Plugins'), V('Disable commit-helper'), ['tap', 'Disable commit-helper'], V('Enable commit-helper'), ['tap', 'Enable commit-helper'], V('Disable commit-helper'), V('Enable release-notes'), ['notsee', '=Install']]),
  C('CFG-150-3', A, 'Hooks: no row has a switch (claude has no per-hook switch); Familiar\'s own hook keeps its lock row', ['US-150'], ['SC-91'], 'N', [
    ...MENU('Hooks'), ['see', 'Familiar'], modalLacks('no enabled switch on any hook', '[role=switch]'), ['notsee', 'Turn off'], ['notsee', 'Turn on'],
    modalHas('the lock row for Familiar\'s hook is there', '[aria-label="Required for approvals; cannot be removed"]')]),
  C('CFG-150-4', A, 'Output style: a centred picker titled "this project (local)"; a choice applies to every session of the project and closes', ['US-150'], ['SC-93'], 'N', [
    ...MENU('Output style'), ['see', 'Output style, this project (local)'], ['notsee', 'this session'], ['see', 'Default'], ['see', 'Explanatory'], ['see', 'Learning'], ['see', 'Terse review'],
    ['tap', 'Explanatory'], ['adv', 400], ['notsee', 'Output style, this project (local)'],
    chat('Update README badges'), ['tap', 'Commands'], ['see', 'Explanatory']]),
  C('CFG-150-5', A, 'Sandbox: the switch asks one confirmation; Cancel changes nothing, Turn off applies it', ['US-150'], ['SC-95'], 'N', [
    ...MENU('Sandbox'), ['see', 'On'], ['tap', 'Turn the sandbox off'], ['see', 'Turn the sandbox off?'], ['tap', 'Cancel'], ['notsee', 'Turn the sandbox off?'], V('Turn the sandbox off'),
    ['tap', 'Turn the sandbox off'], ['tap', '=Turn off'], ['adv', 400], V('Turn the sandbox on'), ['see', 'The sandbox is off']]),
  C('CFG-150-6', A, 'Permission rules: Edit in settings file opens the project settings.json, never the user config folder', ['US-150'], ['SC-94', 'SC-32'], 'N', [
    ...MENU('Permission rules'), ['tap', 'Edit in settings file'], ['adv', 600], ['see', 'settings.json'], ['see', 'permissions']]),
  C('CFG-145-4', A, 'Sending at 97 % of the window never compacts first: the CLI compacts by itself at the start of a turn, so the phone just sends', ['US-145'], ['SC-15', 'SC-88'], 'N', [
    ['do', 'fill the context of an idle session to 97 %', (Fam) => { const s = Fam.store.get('sessions').find((x) => x.title === 'Update README badges'); Fam.lib.chat.context.set(s.id, 970000); }],
    chat('Update README badges'), V('Context 97 % used'), ['tap', 'field:Message'], ['type', 'field:Message', 'one more thing'], ['tap', '=Send'], ['adv', 700],
    ['see', 'one more thing'], ['notsee', 'Compacting'], ['notsee', 'Compacted']]),
];
