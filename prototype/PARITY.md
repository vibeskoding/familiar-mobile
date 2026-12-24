# Familiar for Mobile prototype: parity reference with familiar-vscode

- Author: `v-ux` (independent product designer, not a builder). Date: 2026-12-21. Status: reference and check matrix.
- Reference build: **familiar-vscode 0.1.7, `main` @ 9f7bd48** (re-baselined 2026-12-21 on the owner's request; the
  items below were first written against 0.1.4 and are amended by §12, which wins where they differ; diff
  `git diff v0.1.4 9f7bd48` in familiar-vscode, CHANGELOG [0.1.5]-[0.1.7]). Sources read on 2026-12-21:
  `package.json` (commands 143-424, menus 425-929, settings 930-1041, colours 1043-1064),
  `src/core/model.js` (STATES 16-30, `iconOf` 52-68, `tooltipRows` 195-208, `stateWord` 210-217, `accessibleLabel`
  231-238, sorts 438-476, archive 478-502, groups 504-555), `src/vscode/views.js`, `src/vscode/tooltips.js`,
  `src/vscode/removal.js`, `src/vscode/deletion.js`, `docs/concepts.md`, `README.md:82-129` (bullet legend, actions).
- Deliberate phone differences come from the plan (`docs/plan/05-stories.md` US-017.2, DEC-68) and `prototype/SPEC.md`
  §0.4, §A.2, §C. A row in §9 is **not** a defect; anything else that differs from §1-§8 is.
- Item ids (`P-nn`) are used in defect reports. **Total: 185 parity items** (§1-§8, plus P-129..P-137 in §12, P-138..P-141 in §13, P-142..P-152 in §14, P-153..P-161 in §15, P-162..P-164 in §16, P-177..P-182 in §19, P-193..P-203 in §21 and P-204..P-213 in §22) + **32 deliberate differences** (§9, D-01..D-19, DD-R1 with addenda B, D and G, DD-J, DD-I, DD-R1E; D-20..D-22 in §13; D-23..D-30 in §14; D-31 in §15)
  + **16 layout rules** (§10).

---

## 1. States, words and bullets (P-01..P-16)

| Id | State key (`model.js`) | Extension label (tooltip, `model.js:21-28`) | Phone word (DEC-68, row and Details "State") | Glyph while a process runs | Colour token | VS Code / Familiar id |
|---|---|---|---|---|---|---|
| P-01 | panel | In chat panel | In Visual Studio Code | what its process does (§16) | by status | — |
| P-02 | waiting | Needs input | Needs you | place shape | `--fam-status-input` | matrix `input` |
| P-03 | working | Working | Working | turning arc | `--fam-status-running` | matrix `running` |
| P-04 | done | Completed | Done | place shape | `--fam-status-done` | matrix `done` |
| P-05 | stopped | Stopped or failed | Stopped or failed; **Failed** when `state` or `endState` is `failed` | place shape | `--fam-status-killed` | matrix `killed` |
| P-06 | saved | Saved conversation | Saved | place shape | `--fam-status-idle` | matrix `idle` |
| P-07 | interrupted | Interrupted by you | Interrupted | place shape | `--fam-status-idle` | matrix `idle` |
| P-08 | rewound | Rewound or forked (tooltip: "Rewound or forked into a newer chat (<8 chars>)") | Rewound | place shape | `--fam-status-archived` | matrix `archived` |

| Id | Rule | Source |
|---|---|---|
| P-09 | **Icon shape** (DEC-165, replaces the ring rule): root = disc, inside = ring with its lower left half filled, outside = hollow ring; a fork has a diagonal gap or two breaks; working is one turning arc for every place | `docs/status-icons.md`, `model.js` `locationOf`, `isForked` |
| P-10 | **Place, not colour**: outside the current project (a parent of it included) is the hollow shape; the colour stays the status. The parent-folder words stay in the accessible name and in the Move rules | `model.js` `locationOf`, `relationOf` |
| P-11 | Relation is computed against the **current project of the session's own computer** (phone equivalent of "folders of this window") | SPEC §A.2, memory decision |
| P-12 | `stateOf` precedence: panel (in panel or other window) > non-background end state (rewound, done, failed→stopped, waiting, interrupted, else saved) > background waiting (`status waiting`, `waitingFor`, `blocked`) > working (`working`, `busy`) > stopped (`failed`, `stopped`) > done > pid ? working : stopped | `model.js:41-50` |
| P-13 | Unknown raw state with a pid = Working (spinner); without = Stopped or failed | `model.js:49`, US-017.2 table |
| P-14 | State words that colour alone must not carry (needs you, failed, interrupted, rewound) are emphasised; the phone always shows a word for every state | `model.js:210-217`, SPEC §A.2 |
| P-15 | Status order (sort and Inbox priority): needs you, failed/stopped, working, in panel, done, interrupted, saved, rewound | `model.js:449` |
| P-16 | Every status colour is at least 3:1 (words 4.5:1) on every surface in both themes; no outline is needed | check ST-3 |

## 2. Colours, light and dark (P-17..P-28)

VS Code values: VS Code colour registry (MIT), `microsoft/vscode` main, as cited in `prototype/css/tokens.css:1-4` and
SPEC §D.1. Familiar values: familiar-vscode `package.json:1043-1064`.

| Id | Token | Status of the familiar-vscode matrix (`docs/status-icons.md`) | Light | Dark |
|---|---|---|---|---|
| P-17 | none | In chat panel: no colour of its own, what its process does (§16) | — | — |
| P-18 | `--fam-status-running` | `running` | `#B85A00` | `#F27B21` |
| P-19 | `--fam-status-input` | `input` | `#8A6D00` | `#EBC000` |
| P-20 | `--fam-status-done` | `done` | `#1E7A32` | `#40A34D` |
| P-21 | `--fam-status-killed` | `killed` | `#C62828` | `#E24C4B` |
| P-22 | `--fam-status-idle` | `idle` (saved) | `#6A45D9` | `#8B6CF0` |
| P-23 | `--fam-status-idle` | `idle` (interrupted) | `#6A45D9` | `#8B6CF0` |
| P-24 | `--fam-status-archived` | `archived` (archived or rewound) | `#6B6B6B` | `#8E8E8E` |
| P-25 | none | Parent folder of the current project: the hollow (outside) shape, no colour of its own | — | — |
| P-26 | none | Outside the current project: the hollow (outside) shape, no colour of its own | — | — |
| P-27 | High contrast (not shipped in the prototype) | familiar-vscode uses the dark value in High Contrast and the light one in High Contrast Light | — | — |
| P-28 | No colour outside `tokens.css`: screen and lib CSS use `var(--fam-*)` only; no terracotta `#D97757`, no cream palette; no computer accent equal to (or confusable with) a status colour (UX-03) | brief, SPEC §D.1 |

## 3. Codicons per action (P-29..P-56)

familiar-vscode uses `@vscode/codicons`; this prototype maps those names to vendored Material Symbols (Apache-2.0, see `prototype/NOTICE.md`). Brand: `media/activity.svg`.
Forbidden: `sparkle` and any spark, starburst or asterisk shape.

| Id | Action or element | Codicon | familiar-vscode source |
|---|---|---|---|
| P-29 | Session status icon | drawn by `status-icon.js` (six shapes and the arc), not a codicon | `media/status/*.svg` |
| P-30 | Ring | part of the status icon (outside), see §16 | `media/status/*.svg` |
| P-31 | Working; loading rows | `loading` (spin) | `model.js:23`, `views.js:123` |
| P-32 | Refresh | `refresh` | `package.json:148` |
| P-33 | New Session (This Project) | `add` | `:154` |
| P-34 | New Session in Folder…; New Group… | `new-folder` | `:160`, `:209` |
| P-35 | Open | `go-to-file` | `:166` |
| P-36 | Attach to Terminal; Open Agent View in Terminal | `terminal` | `:182`, `:311` |
| P-37 | Send to Background (omitted on phone) | `cloud-upload` | `:188` |
| P-38 | Group by folder (toggle shown in custom mode); current project's folder group | `root-folder` | `:225`, `views.js:191` |
| P-39 | Group in my own groups (toggle shown in folder mode) | `list-tree` | `:231` |
| P-40 | Stop (menu and inline on running Background rows) | `debug-stop` | `:247`, `:684-688` |
| P-41 | Archive | `archive` | `:278` |
| P-42 | Unarchive (inline on Archived rows and menu) | `inbox` | `:284`, `:689-698` |
| P-43 | Show Recent Output | `output` | `:290` |
| P-44 | Settings | `gear` | `:317` |
| P-45 | Search Sessions… | `search` | `:323` |
| P-46 | Clear Search | `clear-all` | `:329` |
| P-47 | Sort Sessions… | `list-ordered` | `:335` |
| P-48 | Expand All | `expand-all` | `:341` |
| P-49 | Collapse All | `collapse-all` | `:347` |
| P-50 | Chat Panel node ("In Visual Studio Code" node in Project detail) | `comment-discussion` | `views.js:244` |
| P-51 | Other folder group / project folder | `folder` | `views.js:191`, `:266` |
| P-52 | Error row | `error` | `views.js:114` |
| P-53 | Search hit: your prompt | `account` | `views.js:336` |
| P-54 | Search hit: reply | `comment` | `views.js:336` |
| P-55 | Commands without an icon in familiar-vscode (Kill, Restart, Remove, Delete, Rename, Move…, Copy…) have no icon requirement; a phone icon is allowed but must not reuse a parity glyph for another meaning | `package.json` |
| P-56 | Brand mark = `activity.svg` path, `currentColor`; no other logo | brief |

## 4. Session menu per row kind (P-57..P-76)

familiar-vscode groups (dividers between them), in this order: **1 open** (Open, Attach to Terminal, Send to
Background, Show Recent Output, Move to This Project, Move to Folder…) · **2 edit** (Rename…, Move to Group…, Remove
from Group, Archive) · **3 run** (Stop, Kill, Restart on Current Version) · **4 delete** (Remove from Background,
Delete Permanently…) · **5 copy** (Copy Title, Copy Session ID, Copy Directory) (`package.json:583-698`).
Phone names per SPEC §C.1; the phone adds Unarchive in group 2 and Details at the end (§9).

| Id | Row kind (phone case) | Items that must show | Items that must **not** show | Source |
|---|---|---|---|---|
| P-57 | In Visual Studio Code (panel row) | Open · Rename… · Copy title · Copy session id · Copy folder | Open in Terminal, Stop, Kill, Restart, Remove, Move, Delete, Archive (a second process would fork it) | `:583-698`, README:51 |
| P-58 | Background, process running (Working, Needs you, Done with pid) | Open · Open in Terminal · Show recent output · Move to current project (only outside/overlap) · Move to folder… · Rename… · Move to group… and Remove from group (custom mode) · Archive · Stop · Kill… · Restart on current version · Remove from Background · Delete permanently… (refuses when run, §7) · Copy ×3 | — | `:595-688` |
| P-59 | Background, no process (ring) | Same as P-58 **without** Stop, Kill, Restart | Stop, Kill, Restart | `:640-653` |
| P-60 | Saved conversation (Project detail, Search) | Open · Open in Terminal · Move to current project (outside/overlap) · Move to folder… · Rename… (Project detail only) · Delete permanently… · Copy ×3 | Show recent output, Archive, Stop, Kill, Restart, Remove from Background | `:605`, `:615`, `:620-661` |
| P-61 | Archived row | Unarchive · Move to folder… · Rename… · Copy title · Copy folder | Open on tap (archived rows do not open, `views.js:313`), Copy session id, Stop, Kill, Remove, Archive | `:599-602`, `:665-698` |
| P-62 | Search hit row | tap opens the session; Copy title · Copy session id · Copy folder | — | `:665-677`, `views.js:333-341` |
| P-63 | Inline row action, Background | `debug-stop` Stop on running rows only | — | `:684-688` |
| P-64 | Inline row action, Archived | `inbox` Unarchive | — | `:689-693` |
| P-65 | Background folder group (folder mode) | Rename alias… · Reset alias (aliased only) · Copy folder · Stop all sessions and Kill all sessions… (only when a session runs) · Archive all sessions · Move all to current project (other folder only) · Move all to folder… · Remove all from Background · Delete all sessions… | Unarchive all | `:679-763` |
| P-66 | Archived folder group | Unarchive all sessions · Rename alias… · Reset alias · Copy folder · Move all to folder… · Remove all from Archived · Delete all sessions… | Stop all, Kill all, Archive all | `:735-761` |
| P-67 | Project folder (Projects, Project detail) | Rename alias… · Reset alias · Copy folder · Stop all / Kill all (running) · Archive all · Move all to folder… · Remove all from Background · Delete all sessions… | Unarchive all, Move all to current project | concepts.md:55 |
| P-68 | "Unknown folder" group | Archive all · Remove all · Delete all; no alias, no Copy folder, no Move all to folder… | alias, copy, move | regexes `:681`, `:746` |
| P-69 | Custom group (custom mode) | Rename group… · Delete group (sessions kept) | batch run items | `:709-718` |
| P-70 | "Ungrouped" | no menu | everything | `views.js:292` |
| P-71 | View actions, Projects | New session · New session in folder… · Refresh · Search · Sort · Expand all / Collapse all (one, by state) · Settings; overflow Restore deleted session… | — | `:426-581` |
| P-72 | View actions, Background | New group (custom mode only) · group toggle `root-folder`/`list-tree` · Open agent view in Terminal · Refresh · Search · Sort · Expand/Collapse all · Settings; overflow Restore deleted session…, This project's sessions (folder mode) | — | `:442-575` |
| P-73 | View actions, Archived | Search · Sort · Settings; overflow This project's sessions (Unarchive all, Remove all from Archived) | Refresh, Expand all | `:547-580`, `:919-928` |
| P-74 | View actions, Search | Clear search · Search · Sort · Expand/Collapse all · Settings | — | `:467-496` |
| P-75 | Submenu "This project's sessions" (Background): Stop all · Kill all… · Archive all · Move all to folder… · Remove all · Delete all… | — | — | `:893-918` |
| P-76 | Offline: every item that needs the computer is disabled with the reason; Copy and Details stay enabled | — | — | SPEC SC-19 |

## 5. Row text, tooltip and Details (P-77..P-90)

| Id | Rule | Source |
|---|---|---|
| P-77 | Row label = name, else title, else id, else folder name; one clean line, control and bidi characters made visible, at most 200 characters | `model.js:118-121`, `:366-369` |
| P-78 | Row description = `<subpath> <state word> · <age>`; age `5m` under 1 h, `13h` under 48 h, else `3d`; working sessions count as active now | `views.js:34`, `model.js:146-176` |
| P-79 | Parent row (folder, group, Chat Panel node) description = `· <count>` | `views.js:77-78` |
| P-80 | Search result description = `· <age> · <n> match(es)`, or `title` when only the title matched; up to 5 hits; results start **expanded** | `views.js:322-345`, README:79 |
| P-81 | Session tooltip/Details title bold, at most 2 lines of 60 characters | `tooltips.js:41-45` |
| P-82 | Session rows in this order, empty ones left out: **State · Folder · Session id · Job id** (background only) **· Process** (`pid N`, `not running`, "(another … window)") **· Last active** (`2026-12-21 14:02 +07:00 (3m ago)`) **· Started · Prompt** (first line) **· Summary**; each value one clean line ≤ 120 chars, wrapped at 60, ≤ 3 lines | `model.js:195-208`, `tooltips.js:53-63` |
| P-83 | Panel rows add **Window** ("this one" / "another … window") after the standard rows | `views.js:16-19` |
| P-84 | Folder tooltip: alias or name bold; real path on its own line ("Sessions without a folder" when none); state counts `2 working · 1 needs input` in status order | `tooltips.js:69-74`, `model.js:243-247` |
| P-85 | Chat Panel node tooltip: one sentence saying these sessions are open in a chat panel of this or another window | `views.js:245` |
| P-86 | Text is plain and escaped, never HTML or Markdown | `tooltips.js:1-5` |
| P-87 | Row accessible name = `<title>, <state>, <process running \| no process>[, folder outside … \| parent folder of …][, in <subpath>], last active <n> <unit(s)> ago` | `model.js:231-238` |
| P-88 | Folder group accessible name = label, whose folder ("this window's folder" / "other folder" / "unknown folder"), `<n> sessions: <counts>`, path | `views.js:67-72` |
| P-89 | Loading row "Loading background sessions…" before the first listing (never an empty view that reads as "nothing") | `views.js:121-126` |
| P-90 | One row per conversation: a running process hides older jobs of the same session; Details says how many it hides | `model.js:318-337` |

## 6. Grouping, sort, archive, search (P-91..P-108)

| Id | Rule | Source |
|---|---|---|
| P-91 | Background groups by **folder** by default; the toggle switches to **custom** groups | `package.json:1000-1012` |
| P-92 | Folder mode: current project's folder first, then other folders by label (sort never moves folders), **Unknown folder** last | concepts.md:51, README:49 |
| P-93 | Project root of a session: deepest current-project folder that contains it, else nearest ancestor with `.git`, else its own folder; a session below the root shows its sub-folder first | concepts.md:51 |
| P-94 | Group header: alias or basename, `· <count>`, parent path shortened with `~`; alias via Rename alias…, path stays in Details/tooltip | concepts.md:51 |
| P-95 | Custom mode: groups in stored order, empty groups kept, **Ungrouped** last (only when it has sessions) | `model.js:505-517` |
| P-96 | Delete group never deletes its sessions; they become Ungrouped | concepts.md:53 |
| P-97 | Archived: grouped by folder in folder mode, **one flat list** in custom mode | `views.js:299-314` |
| P-98 | Folders, groups and the panel node start **collapsed**; Expand all / Collapse all apply to the view; search results start expanded | `views.js:8-10` |
| P-99 | Project detail tree: sub-folders first (by name, sort never moves them), then the folder's own sessions in the view's sort; chains of empty folders compacted to `a/b/c` | `model.js:524-550`, README:42 |
| P-100 | Panel node ("In Visual Studio Code") first in Project detail when panel sessions exist | `views.js:239-247` |
| P-101 | 6 sorts: Name A → Z (natural: 9 before 10, case-insensitive, then newest) · Name Z → A · Last active, newest first · Last active, oldest first · Status (P-15 order, then name) · Status reversed; one setting applies to every list | `model.js:439-476` |
| P-102 | Unknown sort value falls back to Name A → Z | `model.js:468-471` |
| P-103 | Archive by hand, or automatically for a background session **without a process** idle longer than `archiveAfterDays` (default 14, `0` = never) | `model.js:493-502` |
| P-104 | A working or waiting job is never auto-archived; an archive mark is cleared when the session is used after it (2 s slack) | `model.js:478-498` |
| P-105 | Unarchive returns the session to Background, **Ungrouped**, and is not auto-archived again for N days | concepts.md:59, `model.js:500` |
| P-106 | Search matches when the title or transcript contains **all** words typed; prompts and replies only, not tool output | README:79 |
| P-107 | While a search is active the other lists step aside; Clear search brings them back as they were | README:79 |
| P-108 | Rename: empty refused; no length limit and no refusal of a leading `-` (the name is one `--name=<n>` argv element); control and bidi characters removed; runs `/rename` under the same id | `model.js:355-376` |

## 7. Flows (P-109..P-128)

| Id | Flow step | familiar-vscode behaviour and copy | Source |
|---|---|---|---|
| P-109 | Remove from Background | Acts **at once, no question**; the row leaves Background; message `Removed "<title>" from Background.` with **Restore** | removal.js:144-175 |
| P-110 | Restore window | **60 s**; Restore inside the window shows the row again untouched; nothing was stopped or deleted | removal.js:20-29, :177-186 |
| P-111 | Restore too late | `The time to restore "<title>" has passed, so nothing was done.` | removal.js:181 |
| P-112 | Use cancels removal | Any use (open, attach, needs-input notice, move, rename, restart, delete) cancels the pending removal; status `"<title>" stays in Background` | removal.js:198-212 |
| P-113 | At the deadline | fresh check first: in a panel again, or another live process = skipped and said; else `claude rm` | removal.js:279-297 |
| P-114 | Overdue on next start by > 60 s | not run; row shown again; one notice | removal.js:121-142 |
| P-115 | Remove all (group) | asks **once**, naming the count | README:57, batch.js:77 |
| P-116 | Delete permanently: refusal | while a process runs anywhere: `"<title>" is running in <the background (pid N) \| a chat panel … \| a terminal (pid N)>. Stop it first, then delete it.`; for a background process a **Stop** button that only stops; then `"<title>" is stopped. Run Delete Permanently again to delete it.` Delete never stops by itself | deletion.js:22-33, :112-133 |
| P-117 | Delete permanently: plan | Title `Delete "<title>" permanently?`; first line `<n> file(s) move to <trash root>, where Restore Deleted Session finds them:`; then the plan (≤ 12 lines: transcript, session folder, background job folder, session environment, `file-history/<id>/`, `tasks/<id>/`, only those that exist) into `trash/familiar-<UTC stamp>/` with `manifest.json`; then the note that the shared prompt history is not edited | deletion.js:104-107, :153-157, concepts.md:63 |
| P-118 | Delete permanently: confirm | one action button **Delete Permanently**; closing or no answer = no | deletion.js:10, README:71 |
| P-119 | Delete permanently: done | `Deleted "<title>". Restore it from Familiar: Restore Deleted Session.` with **Restore** (restores the newest trash entry of that session) | deletion.js:231-240 |
| P-120 | Delete all (group) | skips running and unplannable sessions with counts; one question `Delete <n> session(s) of "<label>" permanently?` listing ≤ 8 titles + "and N more"; says the folder and its files stay; result `Deleted d of n sessions of "<label>"; skipped k (r running). Restore Deleted Session brings them back.` | deletion.js:183-224 |
| P-121 | Restore deleted session | list of trash entries newest first: title, `age · folder`; empty: `No deleted session to restore.`; success `Restored "<title>".`; conflict `Could not restore "<title>": it would overwrite <names>. Nothing was moved; delete or rename those first.` | deletion.js:38-43, :242-269 |
| P-122 | Stop, Kill, Restart on current version (single) | act **at once, no question** | README:67, :118 |
| P-123 | Kill all / Stop all (group) | Stop all skips working sessions and sessions with background tasks, with a count; Kill all asks once and names the working ones | concepts.md:55 |
| P-124 | Move to current project / Move to folder… | refused while open in a panel or a terminal; an idle running session is stopped first after one confirm; working sessions skipped and counted; same session id; waits ≤ 20 s for the listing; batch ≤ 4 at a time; a move never opens the session | concepts.md:40-47 |
| P-125 | Archive / Unarchive / Archive all / Unarchive all | Archive acts at once; Unarchive returns to Ungrouped; batch skips with a count | `package.json:274-285`, concepts.md:55-59 |
| P-126 | Copy title / Copy session id / Copy folder | copies the title, the id, or the folder (a folder row copies its real path, never the alias) | README:121 |
| P-127 | Batch result | every batch reports `<Verb>ed <n> … · skipped <k> (<reason>)` and refreshes once | batch.js:28-77 |
| P-128 | Questions | never modal OS dialogs in familiar-vscode; closing = no | README:71 |

## 8. Settings that shape session management (covered by P-91..P-105)

`archiveAfterDays` (14), `background.groupBy` (folder), `sortBy` (extension default `nameAsc`), `notify`,
`move.addPreviousFolder` (off), `claudePath`: mapped in SPEC §C.3.

## 9. Deliberate phone differences (not defects)

| Id | Difference | Decision source |
|---|---|---|
| D-01 | Phone state words: In Visual Studio Code · Needs you · Working · Done · Stopped or failed (Failed) · Saved · Interrupted · Rewound; the extension labels appear only in Details as "In Familiar for Visual Studio Code" | DEC-68, US-017.2, SPEC §0.4 |
| D-02 | A state word is shown on **every** row (the extension shows one only for needs input, failed, interrupted, rewound) | SPEC §A.2 |
| D-03 | Relation **colours** (purple, orange) are not used; the place is the icon's shape in every list, the Inbox included (DEC-165) | SPEC §A.2, §D.2 |
| D-04 | "Folders of this window" (the matrix's open folders) = the current project of each computer | SPEC §A.2, §D.2 |
| D-05 | Omitted command `familiar.sendToBackground`: the phone has no chat panel; every phone session already runs in the background (reverse hand-off is US-123, Later) | SPEC §C.1 |
| D-06 | Omitted command `familiar.openInChatPanel` (Retry in Chat Panel): no chat panel on the phone; Open is the equivalent | SPEC §C.1 |
| D-07 | Omitted settings `keepOnClose`, `continueOnClose`, `autoHandoff`, `otherFolderOpen`, `searchIndexMaxMB`; `pollSeconds`/`hiddenPollSeconds` replaced by hook events and the background connection policy | SPEC §C.3 |
| D-08 | Omitted behaviour: multi-window locks (`familiar-locks`) | SPEC §C.4 |
| D-09 | Remove from Background shows a visible countdown ("59 s") and stacks several pending removals into one snackbar | SPEC SC-55 |
| D-10 | Remove from Background is disabled with a reason for a working session and for one with its own worktree (the extension offers it on every background row) | SPEC SC-55, US-097.2 |
| D-11 | Remove and Move show **disabled with the reason** when not applicable; other inapplicable items are hidden | SPEC SC-19, US-097.2, US-099.1 |
| D-12 | Kill (single) asks once on the phone (SC-58); the extension kills at once | SPEC SC-58 |
| D-13 | Delete group shows an Undo snackbar | SPEC SC-53 |
| D-14 | Default sort on the phone is **Status: needs you first** (`statusAsc`); extension default is Name A → Z | SPEC §F (settings default) |
| D-15 | Group by adds phone-only **None** and **Computer** | SPEC §C.3, US-096.1 |
| D-16 | Session menu adds **End session…** (US-029) in group 3, **Unarchive** in group 2, and a **Details** section at the end | SPEC SC-19 |
| D-17 | The current project's folder group is shown expanded with a header (the extension, with one open folder, shows those rows at the top level without a header) | SPEC SC-49 |
| D-18 | Overlays follow window size: bottom sheet at compact, anchored menu or centred dialog at medium and up (the extension uses notifications and context menus) | SPEC §0.2 LS-31 |
| D-19 | Our own neutral tokens for surfaces, text, accent and danger (`tokens.css`); only state and relation colours must equal the extension's | SPEC §D.1 |
| **DD-R1** | **One blended Sessions list in a sidebar** replaces the separate Inbox, Background and Archived views (familiar-vscode has separate Projects, Background, Archived and Search views). Sections Needs you · Working · Recent · Archived (collapsed, at the bottom); background sessions inline with their "B" badge; "Background only" is a filter; Group by Status (default) or Project (= the Projects view); Search is an inline field. Sidebar permanent from 840 dp, modal drawer below; no bottom bar, no rail of destinations. **Still at parity:** state colours, relation colours, codicons, the ring rule, the session menu (§4 P-57..P-62 per row kind), group batch actions (now in the section and group ⋯ menus, P-65..P-70), tooltips/Details, sorts, archive, remove-with-Restore and delete flows (§5-§7). Superseded: D-03 applies only to Group by Status (see note), D-17, P-71..P-75 (view-title actions move into the sidebar header, filter and section menus). | Owner feedback 2026-12-21 03:12 +07:00; redesign brief (decisions in `docs/plan/07-decisions.md`); recorded by v-ux |

DD-R1 addendum B (owner, 2026-12-21 03:2x +07:00, brief §6): no Chat / Terminal / Files pills or tab row. The view
switch is icon toggles in the session app bar: `terminal` (Ctrl+`, Terminal; parity glyph P-36), `files` (Ctrl+Shift+E,
Files; phone-only glyph) and `kebab-vertical` ⋯ (Changes, Recent output P-43, Approval history, session menu). From
840 dp Terminal or Files open in the support pane (the last one toggled wins); below 840 dp they replace the main view.
The app bar is one row (56 dp, 40 dp at compact height).

DD-R1 addendum D (owner, 2026-12-21 03:2x +07:00, brief §8; supersedes the §7.5 "mode · model" chip): the composer is
one rounded box: context chips on top (only when something is attached), the auto-growing text area, an optional
one-line status, and a footer row inside the box: mode button (icon + word + ▾; icon only below 400 dp or at font
≥ 1.5, accessible name "Mode: <mode>"), `@`, `/`, attach, then Send or Stop (never wrapping). Modes: Ask before edits
`shield` (default), Edit automatically `edit`, Plan `checklist`, Auto `zap`; Shift+Tab cycles them with a hardware
keyboard; acceptEdits and Auto keep the US-102.1 confirm + biometric. Bypass is **not offered** (US-102 out of scope;
owner decision pending, brief §8.1); the mode list is data-driven. The model leaves the composer (`/model`, or the
"Model: …" line in the mode popover). Layout follows the extension's visible UI and public docs only (clean room);
our own icons and copy. Mode button stays neutral, never purple or orange (folder-relation colours, P-10).
Bypass: superseded by DD-R1E below.

DD-R1 addendum G (owner, 2026-12-21 03:27 +07:00, brief §11; rules G1-G7 apply to every screen and replace L-08/L-11
where they differ): G1 icon-only controls below 840 dp (word in tooltip and accessible name; words stay for the session
title, destructive confirms, and from 840 dp where they help); G2 one proportion scale (app bar 48/52/56, icon button
40/48 hit below 840 and 36/40 from 840, icons 20/18, rows 44/60/76 and 36/52/68, 4 px grid, radius 6/10/16, one
accent, tints ≤ 8 %); G3 compact session app bar = ← + title + toggles + ⋯ (no ☰; drawer by edge swipe), none of them
from 840 dp; G4 no Review button on Needs-you rows (tapping the row opens the card), one "B" badge, optional 3 px
waiting bar; G5 exactly one vertical scroller per pane or sheet, horizontal scroll inside allowed, no visible
scrollbars in the frame; G6 tap on the status bar or app-bar title/empty area scrolls lists to the top, and in the
chat steps up one turn per tap; G7 order sidebar header → search + View → sections, session app bar → transcript →
composer. Addendum F (brief §10): Edit automatically, Auto and Bypass take one confirmation and no biometric; approval
cards keep the biometric on every approval; Auto icon `rocket` (`zap` absent in codicons 0.0.46).

| Id | Difference | Decision source |
|---|---|---|
| **DD-J** | ~~Needs-you is orange~~ **Superseded by DEC-165** (2026-12-23): needs you is the matrix yellow (`#8A6D00` light, `#EBC000` dark). The rest of DD-J stands: no row tint, left bar or Review button on Needs-you rows | owner 2026-12-21; DEC-165 |
| **DD-I** | **Compact menus and one onboarding wizard** (owner, 03:37 +07:00, brief §13): one menu primitive everywhere (anchored popover, no title bar, 44/32 dp rows, icon gutter only when used, ≤ 280 dp wide, ≤ 70 % high, 2-3 options as a segmented row, booleans as switches, destructive last); View menu without the computer list and the Needs you/Working filters; SC-19 keeps the familiar-vscode item set (P-57..P-62) in the same compact primitive; onboarding SC-01..SC-08 and SC-13 become one "Set up Familiar" wizard. | Owner; redesign-brief §13 |
| **DD-R1E** | **Bypass permissions is offered per session** (owner decision, option C, verbatim "tergantung sesi itu, mobile ini kan remote version. jngan ada batasan"). The mode menu and Shift+Tab list exactly the session's own `permissionModes`, in CLI order default → acceptEdits → plan → auto → bypassPermissions; the phone adds no restriction. Entry "Bypass permissions", codicon `unlock` (phone-only glyph), effect "Runs every tool without asking. No approval cards will appear." Switching needs one confirmation, no biometric. While in bypass the mode button shows `unlock` + "Bypass" in `--fam-warning` text; SC-64 shows no read-only warning. Overrides brief §8.1 and the plan's P9, SR-18, US-102/US-102.1, TE-97 (plan follow-up and a DEC recording the owner's risk acceptance come after the prototype is accepted). familiar-vscode has no mode selector, so there is no parity item to break. | Owner decision 2026-12-21 03:2x +07:00; redesign-brief §9; recorded by v-ux |

Note on DD-R1 bullets (decided in brief §5 addendum A, 2026-12-21): Group by Status keeps the Inbox rule (state colour, D-03);
Group by Project follows `iconOf()` (purple overlap, orange outside), as the familiar-vscode Projects and Background
views do.

## 10. Layout rules to check on every screen (L-01..L-16)

| Id | Rule | Source |
|---|---|---|
| L-01 | Width class keys on the **device frame**, never the browser window | SPEC §0.1 |
| L-02 | **Superseded by DD-R1:** no bottom bar; below 840 dp the home is the sidebar content at full width, a session opens full screen, ☰ or an edge swipe opens a modal drawer (85 %, ≤ 360 dp); New session is an extended FAB | redesign-brief §2 |
| L-03 | **Superseded by DD-R1:** from 840 dp a permanent 320 dp sidebar (collapsible to a 64 dp rail, Ctrl+B) holds the list; no separate nav rail or list pane | redesign-brief §2 |
| L-04 | List-detail (L + D) from **840 dp**; L 360 dp at expanded, 320 dp at large when S is open | SPEC §0.2 |
| L-05 | Supporting pane S (file preview, editor, plan) about **70/30** beside the detail at expanded and up | ux-large-screens.md |
| L-06 | Terminal **beside** the chat from **1200 dp** | ux-large-screens.md |
| L-07 | L collapses to one pane when it would hold fewer than 24 `0` glyphs at the current font scale | SPEC §0.2 LS-35 |
| L-08 | Caps: chat and forms ≤ 720, sheets ≤ 640, dialogs ≤ 560, centred; buttons never full width | SPEC §0.2 LS-03 |
| L-09 | Book posture: the L|D divider sits on the hinge; **nothing interactive inside the hinge**; single pane uses the composer side | SPEC §0.2 LS-10 |
| L-10 | Tabletop: content upper half, controls lower half, nothing interactive within 24 dp of the fold | SPEC §0.2 P-18 |
| L-11 | Compact height: bottom bar, app bar collapses on scroll, composer stays reachable | SPEC SC-09 |
| L-12 | 200 % font: text reflows, nothing clips or overlaps, rows grow, Details stacks label above value | SPEC §0.1, D.6 |
| L-13 | Light and dark: every surface, text and state colour switches; no hard-coded colour | brief |
| L-14 | State survives every layout switch (open session, scroll, sheet, selection, pending removal snackbar) | brief |
| L-15 | Focus: 2 dp `--fam-focus` ring, visible on every interactive element; sheets trap focus and return it; Esc closes the top overlay and never approves | SPEC §0.5 |
| L-16 | Labels: every icon button has an accessible name; every dot has `role="img"` and the state word; contrast ≥ 4.5:1 text, ≥ 3:1 glyphs and focus | SPEC §0.5 |

## 12. Changes in familiar-vscode 0.1.5-0.1.7 (@ 9f7bd48) and their mobile form (P-129..P-137)

Source: CHANGELOG [0.1.5]-[0.1.7]; `package.json` menus `inline@0..3`; `src/core/model.js` `isOpenChat`, `panelUri`;
`src/vscode/deletion.js`; `src/vscode/handoff.js` `RESUME_PROMPT`. Amended items: P-55 (icons), P-61 (archived row),
P-63/P-64 (inline), P-66/P-69/P-70 (group menus), P-116/P-120 (delete), P-57 (panel rows), P-56 (brand mark).

| Id | familiar-vscode 0.1.7 behaviour | Mobile form (owner rules §11-§19: compact, icon-only below 840 dp) | Owner |
|---|---|---|---|
| P-129 | **Row inline buttons** in Projects, Background, Archived and Search, in this order: **Stop · Kill · Delete**. A running background job (also a running archived one) has all three; a stopped job, a saved conversation and an archived session without a process have **Delete** only; a panel row has none. Archived rows have **Unarchive** first (`inline@0`). Stop and Kill act at once; Delete asks once | Touch: **swipe left on a row** reveals the same buttons, same order and rules, icon-only (`debug-stop`, `circle-slash`, `trash` in `--fam-danger`; archived: `inbox` first). The swipe only reveals: nothing runs on a full swipe. Fine pointer (desktop preset): the buttons appear on hover, as in familiar-vscode. Keyboard and screen reader: the same items stay in the session menu (Shift+F10, long-press), which is the WCAG 2.5.1 alternative to the swipe. Replaces the Working-only inline Stop and the Archived inline Unarchive button. Supersedes SPEC "No swipe actions (UX-30)" | b01 (row), b02 (actions) |
| P-130 | **Archived rows with a running process** match Stop, Kill and Delete Permanently in the right-click menu (`archived.running`); every archived row has Delete Permanently | SC-19 for an archived row: Unarchive · Move to folder… · Rename… · Stop/Kill (only while running) · Delete permanently… · Copy title · Copy folder | b02 |
| P-131 | **Parent row buttons:** **Delete All Sessions…** on every folder group (Background and Archived), Projects folder, custom group and Ungrouped; **Stop All Sessions** and **Kill All Sessions…** while a session below runs. Custom groups now also have Stop All, Kill All and Delete All in their right-click menu; an Archived folder group holding a running session has Stop All and Kill All. The Chat Panel group and search-hit rows have none | Section ⋯ menus (Status grouping) and group ⋯ menus (Project grouping, custom groups): Stop all · Kill all… · Delete all… under the same conditions, destructive last. Not on the "In Visual Studio Code" node or search hits | b01 (menus), b05 (batch) |
| P-132 | **Icons:** Stop and Stop All `debug-stop`; Kill and Kill All `circle-slash`; Delete and Delete All `trash` | Same glyphs everywhere (row reveal, SC-19, ⋯ menus, SC-59) | b01, b02, b05 |
| P-133 | **One-step delete of a running background session:** "Stop and delete "<title>" permanently?" shows the plan and what stopping ends (working, background tasks); one button **Stop and Delete**: cancels a waiting Remove, stops, waits until ended, lists and plans again, deletes. Nothing is stopped before the button. If it still runs, a new job appeared, or the plan grew, nothing is deleted and it says why. Panel, terminal and other-window sessions are still refused | SC-56 / SC-58: the same title, plan and one danger button "Stop and Delete" (Cancel focused); the refusal state stays for "In Visual Studio Code" and "attached in a terminal" | b02 |
| P-134 | **Delete All Sessions…** stops the running jobs of the group first: one question says how many are stopped first and names the busy ones; panel, terminal and other-window sessions are skipped and counted; a progress notice while it stops | SC-56 group mode: "Delete 5 sessions? 2 are stopped first: Fix flaky login test (working), …" + one "Stop and Delete all"; result snackbar "Deleted 4 · skipped 1 (open in Visual Studio Code)" | b02 |
| P-135 | **Hidden rows:** a chat-panel process that holds no conversation (no transcript, no tab) is not listed anywhere (`isOpenChat`); a new chat appears after its first message | The fake seed may contain such a process; no list (sections, "In Visual Studio Code" node, search, counts) shows it | proto-shell (seed), b01 |
| P-136 | **Continue prompt (0.1.7):** when Familiar had to stop a working session (or one with background tasks) to open it, the prompt box is pre-filled, not sent: "Familiar (VS Code extension): this session was stopped so it could open in the chat panel while it was working. Continue where you left off." Idle, saved and moved sessions open without it | When the phone had to stop a working session to continue it here, the composer is pre-filled (not sent): "Familiar: this session was stopped so it could continue here while it was working. Continue where you left off." One Send resumes; the user can edit or clear it. Not for idle or saved sessions | b09 (trigger), b07 (composer) |
| P-137 | **Brand:** the new cat face in `media/activity.svg` (activity bar, Chat Panel mark); text names it "Familiar for Visual Studio Code" (Marketplace display name "Familiar") | `Fam.appMark` uses the 0.1.7 `activity.svg` (done by the orchestrator); phone copy says "Visual Studio Code" in full, as now | proto-shell (done) |

Unchanged in 0.1.5-0.1.7: 51 commands and 13 settings; states, colours, the ring rule and sorts.

## 11. Check log

Defects are reported to the owning builder (SPEC §G, `LIB-CLAIMS.md`) with the item id, the preset, expected vs actual,
and a screenshot from `tools/smoke.js` (written to the git-ignored scratch folder). The final tally is in the review
report to the orchestrator.

---

## 13. Owner feedback 2026-12-22 (R3): rows that follow the extension's 2.0 design

| Id | familiar-vscode | Mobile | Where |
|---|---|---|---|
| P-138 | Add folder to a session: panel command `familiar.addFolder` (**planned for 2.0, decided 2026-12-22**; the CLI's `/add-dir`, session only, never persisted, answers the "Add directory to workspace" prompt with "Yes, for this session") | Session ⋮ > **Add folder…** opens SC-12 in add mode ("Add a folder to this session"); folders listed in ⋮ > Details; disabled with a reason when the session is not live here | SPEC SC-12, SC-15 |
| P-139 | Move to folder / Move to current project (`familiar.moveToFolder`, `familiar.moveToCurrentProject`) | Also in the session's ⋮ menu, names unchanged; live sessions use `/cd` in the real build (plan note), the prototype keeps stop, move, resume | SPEC SC-12, SC-19 |
| P-140 | Side question: the CLI's `/btw` (answer outside the conversation, no tools); the extension opens a side-question panel | SC-99: a dialog from the composer's + menu, `/btw <question>` and the Command menu; answer not in the transcript, one at a time, earlier ones dimmed (5) | SPEC SC-99 |
| D-20 | Approval prompt: the extension shows numbered choices (1 Yes, 2 Yes and do not ask again, 3 No) | Mobile shows a **two-button pair** (Deny, Allow once; icon-free, identical size) plus a **More** menu (Deny with reason, Always allow when enabled). **Intentional difference**, not a defect: touch targets, biometric on Allow once, no number keys. The terminal view keeps the CLI's numbered list | SPEC §0.6 decision pair, SC-24 |
| D-21 | Session screen layout: the extension keeps its header and composer in the layout (the transcript sits between them); mobile runs the transcript the **full height** and floats the app bar and the composer over it (semi-opaque, 12 dp gradient fade, no blur), with the scroll padding equal to each bar's height, updated in the same frame as any resize. **Intentional deviation**, decided by the owner 2026-12-22 (also in familiar-vscode): the chat is 100 % text area and the toolbar only floats | DEC-151, US-176, SPEC §0 "Sticky versus floating", checks FL-1..FL-8 |
| P-141 | **Decision digest** (familiar-vscode, `docs/chat-panel/design/decision-digest.md`, branch feat/digest-core, owner request 2026-12-22): the assistant ends a reply with one `familiar-digest` fence (JSON v1: questions with options, decisions with choice, evidence, undo); the panel draws rows in place of the fence, a footer chip "{n} waiting" and a dialog; a click sends exactly `{id}: {label}` or `undo #{n}`; Seen is local; a numbered "Decided for you" list is read as decided items only | Same schema, parser, sent text, answer detection, revisions, sections and order, copy keys and Seen (port in lib `system-17`, corpus area `digest` shared with VS Code: suites digestBlock, digestParse, digestRows, DEC-154). Rows replace the fence in the transcript (card with "Open all"); the chip sits in the composer footer after the agents chip; the dialog is SC-102 | SPEC SC-15 "Decision digest", SC-102; DEC-152, DEC-153, DEC-154; checks DG-1..DG-24 |
| D-22 | **Decision digest, mobile-only differences** (owner request 2026-12-22 via familiar-vscode; DEC-152, DEC-153): (1) the dialog is a bottom sheet below 840 dp and a centred modal from 840 dp; (2) Shift+click becomes a **long press** (with a one-time hint, a press preview showing the exact string, a haptic tick and TalkBack actions "Send" and "Put in composer"; Shift+click and right-click stay for a keyboard or mouse); (3) targets are 48 dp and the chip shows the count only below 840 dp; (4) **in bypass-permissions mode a tap puts the text in the composer as a draft instead of sending** (mobile only: no approval card can stand between a misleading label and an action); (5) Undo is two steps by putting `undo #{n}` in the composer, not an armed row; (6) a digest tap is never held in the offline outbox | DEC-152, DEC-153 |

## 14. Parity batch A (2026-12-22): gaps closed after sweep 3, and the platform differences familiar-vscode accepted

Source: `.cache/20261222_parity3/sweep.md` (H-01..H-13), the decisions received from familiar-vscode on 2026-12-22 (cache clock, header pill D-18,
user-bubble actions, accepted platform differences) and the VS Code branches `fix/cache-clock`, `fix/agents-state`, `feat/approvals-icon`. The owner rule:
mobile never lacks a feature that VS Code has; mobile may have more. Checks `PA-01..PA-23` in `tools/acceptance/checks/parity-a.js`.

| Id | familiar-vscode | Mobile | Where |
|---|---|---|---|
| P-142 | **Approvals watch indicator** (`feat/approvals-icon`): a header button that says whether approval cards can reach the panel | Session ⋮ › Details row **Approvals** (watching, not watching with **Set up approvals**, not checked yet); the warning dot on ⋮ only when not watching; no new icon (US-183, DEC-157, H-01) | SPEC SC-15 ⋮ menu, `sessions-13` |
| P-143 | "No approvals needed in this mode" in the modes the CLI does not prompt in | The sentence in the Approvals popup in Auto and Bypass, never above the composer (P-204; US-187, DEC-157, DEC-194, H-13). Edit automatically still asks for commands on mobile, so it shows no line **[UNVERIFIED against VS Code, which lists acceptEdits too]** | SPEC SC-15 |
| P-144 | Actions on a queued message (F-080) | Send now, Edit (dialog) and Remove as 48 dp text buttons under the held block at the end of the chat, disabled with the reason when they cannot run (US-184, DEC-164) | SPEC composer, `chat-02` |
| P-145 | A row runs only on evidence; finished agents no longer read Running; header "{n} agents, {m} running" | Running only with a working session on a connected computer, "Done", "No result", the chip and header sentence, main agent not counted (US-185, H-10) | SPEC SC-85, `chat-17`, `chat-10` |
| P-146 | Selection action on transcript text | Copy, Quote and **Ask about this** (opens SC-99 with the quote) in a touch selection menu (US-186, H-11) | SPEC SC-15, `chat-11` |
| P-147 | A muted row at the interrupt marker | "You stopped this turn." muted, no action (US-187, H-12) | SPEC SC-15, s11 |
| P-148 | Dock ceiling and scroll rules (Send snaps to the end, a row stays in place, a block fades in, a tall block is read from its first line) | Dock at most 60 % of the window height, the part above the box scrolls; the same four scroll rules (US-176, US-140, H-08, H-09) | SPEC composer, `sessions-14` |
| P-149 | No "Esc to stop" hint (OD-14) | No hint; the Stop button and Esc stay (US-023, US-126.2, H-15) | `chat-08` |
| P-150 | **Cache clock**: while a turn works the clock shows the full lifetime of the last real reply's TTL, warm; after the turn it counts from the last real reply (error replies do not count); hidden with nothing to show (workingClock, `fix/cache-clock` 9450310) | Built in the prototype: the footer chip replaces the elapsed run clock (`sessions-16`, checks PA-24..PA-28 with the 8 boundary cases); its corpus function `workingClock` is not part of this batch | DEC-156, US-164, SPEC composer table |
| P-151 | **Header pill counts the session's own Edit and Write lines from the transcript** (D-18, final), not git | Same source for the pill and the Changes view; a git list stays as a second source in a repository (DEC-155, US-155, US-092, Q-1). Built in the prototype: the pill, the Changes row with counts and SC-62 "Session edits" then "Git changes" (`sessions-15`, checks PA-29..PA-32) | DEC-155, SPEC SC-62 |
| P-152 | No retention cap on side questions (P2-396) | The newest-20 cap of `/btw` was not a technical safeguard: removed; older exchanges sit behind "Show N older" (DEC-142, DEC-150, US-151.5) | `chat-18`, SC-99 |

Platform differences familiar-vscode accepted (INTENTIONAL, not defects):

| Id | familiar-vscode | Mobile | Why |
|---|---|---|---|
| D-23 | Tab icon and the needs-you badge on the editor tab | None: a phone has no editor tabs; the Needs you bar, the bell and the notification carry it | Desktop concept |
| D-24 | Status icons in the tree view | The same matrix on rows, header and Agents, plus the state word (§16, D-01, D-02) | Touch rows are not a tree view |
| D-25 | Keyboard shortcuts for every command | Shortcuts only with a hardware keyboard (US-126); touch has buttons | Input class |
| D-26 | Viewers open in editor tabs | Viewers are screens or support panes (SPEC §0.2) | No editor |
| D-27 | Esc stops the turn | A **Stop button** on the composer; Esc also stops from 840 dp with a hardware keyboard, with no hint (P-149) | Touch needs a visible control |
| D-28 | Answers by key (1, 2, 3 in the terminal prompt) | **Not offered**: a key answer is not signed (the approval rules require a signed answer and biometric) | Security rule |
| D-29 | Familiar's amber is the activity colour of the mark | Status colours follow the matrix; the working line keeps the brand dots (DEC-111) | Palette |
| D-30 | The user bubble has one action, Rewind (Edit and resend was removed, Fork is not built, Copy is on assistant responses) | Mobile keeps **Rewind, Fork, Edit and resend and Copy** on the user bubble. The owner rule only forbids mobile lacking what VS Code has; touch has no hover and fork and edit are real features the owner asked for (sweep Q-3, **owner to confirm**) | Mobile may have more |

## 15. Parity batch B (2026-12-22): transcript rules, images, follow, setup gates

Source: `.cache/20261222_parity3/sweep.md` (H-03, H-04, H-05, H-07, H-14, H-16), the feature log of familiar-vscode (`docs/chat-panel/feature-log.md`, F-027, F-044, F-082..F-090) and its decisions (D-5 entries table, "Following", D-9a, D-9b O-2 and O-3, D-13). Checks `PB-01..PB-18` in `tools/acceptance/checks/parity-b.js`. The shared-corpus function the draw rule needs is a proposal (TE-196), not built here.

| Id | familiar-vscode | Mobile | Where |
|---|---|---|---|
| P-153 | Draw allow-list: only user, assistant and the compaction boundary are drawn; bookkeeping draws nothing; a user or assistant record that cannot be read is one "Unsupported item" row each; an assistant record is judged by its first block (`feat/panel-polish`, P2-367) | The same rule (US-188, DEC-159, H-03; aligned 2026-12-22): skipped silently, one Unsupported item row per unreadable record, the first block decides; demo in session "Explore caching" | SPEC SC-15 transcript, `system-19` |
| P-154 | Injected text is never raw: task notification, slash command and local-command output are one system line; reminders and editor context are cut; a hidden-tag block of a tool result stays as a collapsed "System note" | The same (US-189, DEC-159, H-03) | SPEC SC-15, `system-19`, `chat-01` |
| P-155 | Images: `[Image #N]` token, thumbnails in bubbles and chips, a viewer, a missing image hidden, no limits (`fix/image-preview`, `fix/image-viewer`, F-027, F-044) | Bubble tile (56 dp thumbnail and name), full-screen viewer SC-69 with pinch zoom and Back; composer token and 32 dp chip; ONE user record with the pictures first; tokens mean picture N from 1; on send one trailing `@path` line per picture, the bubble drops those lines and the pasted-content wrapper, the transcript is unchanged; a meta `[Image: source: ...]` record is not drawn; no cap on number or size (US-190, DEC-160, H-04); the mid-turn `attachment` / `queued_command` shape stays unverified (IS-12) | SPEC SC-15, SC-69, SC-72, `system-20` |
| P-156 | The tab follows `/clear` (new session id) and `/cd` (new folder) (`fix/e9-a`, D-"Following") | The open screen stays; one muted row "Moved to the new session" or "Now in {folder}"; the sidebar row follows; drafts and queue kept; offline: applied once at reconnect (US-191, DEC-161, H-05); scripts IS-19, IS-20 | SPEC IS-19, IS-20, `sessions-17` |
| P-157 | Setup card for a gate that exists before a session (workspace trust, first run, custom API key, `/login`) and a read-only mirror of interactive pages (D-9b O-2, O-3; `feat/e5b-hook`) | Needs-terminal card named for the step with Open Terminal and Details only; the page mirror is read-only text without Close; "Answer here" is **not built, pending the owner** (US-192, DEC-162, OB-23, H-07); scripts IS-18, IS-18f, IS-18k, IS-18l, IS-18p | SPEC SC-28, `sessions-18` |
| P-158 | The header shows the directory and git tags (F-082, F-083) | Folder and git line under the title at every width, and Details rows **Worktree**, **Branch**, **Pull request** (US-193, US-196, DEC-159, DEC-166) | SPEC SC-15, `chat-05` |
| P-159 | A path with a space is read as `@"path"`; a path with a double quote has no quoting and goes as the plain absolute path (D-13) | The same in the `@` picker and in the sent bubble (US-031.2, H-16) | SPEC SC-21, `chat-02` |
| P-160 | Enter sends at once, only Queue holds (F-093, F-094) | Send and hardware Enter go into the running turn; the Queue button (clock glyph) holds; a card, a starting session or a compaction holds even a Send. Shell commands still wait for the turn (DEC-164, US-027) | SPEC composer, `chat-02` |
| P-161 | Held messages are the last content of the chat and send by themselves (F-080, F-095..F-098) | Dashed right-aligned blocks with full text, one per turn, one-step swap into the bubble (US-194). The joined-record match and the held items of a new-session draft are host rules, not simulated (the prototype has no starting screen) | SPEC composer, `chat-02` |

| Id | familiar-vscode | Mobile difference | Why |
|---|---|---|---|
| D-31 | ~~No header git tags on the phone~~ **Superseded by DEC-166** (2026-12-23): the line under the title carries them. Still open: the folder, branch and pull-request tags are not buttons (16 dp); the web-link dialog exists since batch B3, the tag is still not a button | §16, P-163 |


### 15.1 Not done in batch B (kept open, with the reason)

| Row | familiar-vscode | Size | Why not now | Next step |
|---|---|---|---|---|
| R-23 | Streaming preview per row (spike `streaming.md`) | L | No decision on the VS Code side either; needs a terminal emulator per attached session | Defer until VS Code decides (H-17) |
| F-084 | Auto-compact: on "Prompt is too long" the host sends `/compact` once and re-queues the failed message | M | A host action that sends text on the user's behalf; the rule that every prompt comes from a person (DEC-45) needs the owner's reading first; the reference behaviour has no capture | Owner question, then a state row on the existing compaction machine |
| N-02 | Slash-command bubble in monospace, weight 600 | S | Rule not yet recorded in DEC-148's type table; the injected record of a slash command is now one system line (US-189) | Confirm with the designer whether a typed `/model x` bubble changes |

The remaining sweep rows are closed by batch A, intentional (INT) or "plan only" (stories exist, nothing to build here).

## 16. Parity batch B2 (2026-12-23): status icons, header line, context pie

Source: familiar-vscode `docs/status-icons.md` (owner matrix, final 2026-12-22), `fix/header-groups` (b8142f1), `fix/context-pie` (378b910). Checks `ST-1..ST-6`, `HD-1..HD-6`, `CR-1` in `tools/acceptance/checks/status-header.js`.

| Id | familiar-vscode | Mobile | Where |
|---|---|---|---|
| P-162 | Status bullet matrix: colour = state (idle purple, running orange, needs input yellow, done green, killed red, archived grey), shape = place (root, inside, outside), forks with gaps, one arc while running; blue only on the panel tab | The whole matrix; "open folders" = the current project of the session's computer; names say status, state word, place and fork; no blue mark (no editor tab, D-23); an archived session is grey also when it needs you, and stays listed under Needs you (US-094.1); the phone's own raw state `waiting` (not a CLI state) reads needs you, where familiar-vscode goes by the process; rows keep their state word (DEC-68). Used in rows, the header, Agents (with their session's place and fork) and the Needs you section; a waiting card keeps its card-type icon in the needs-you colour; the decision digest shows no session status | SPEC §D.2, `status-icon.js`, DEC-165, US-195 |
| P-163 | Header: left folder, "wtree", branch, diff, pull request with status glyph and colour; right task list, decisions, bookmark, history, approvals, new chat, menu; no context figure; narrow drops the pull request, then "wtree" | Line under the title with the same order and drop order; right group in the bar's ⋮ (Decisions, Bookmarks, Approval history, New session here; approvals state in Details); no context figure | SPEC SC-15, DEC-166, US-196 |
| P-164 | Context pie: 2 px purple ring, 40 % wedge at every level, one colour at every level; from 80 % and 95 % the tooltip and the popover say so in words; wedge 4..96 % | The same in the composer footer; the words are in the accessible name and SC-88 | SPEC composer, `chat-13`, DEC-167, DEC-190, US-197 |

| Id | familiar-vscode | Mobile difference | Why |
|---|---|---|---|
| D-32 | Header tags are buttons (reveal folder, copy branch, open pull request) and the task list and chat history have header buttons | The tags are facts with names, the diff opens Changes; task list and chat history are not built yet (batches B5 and B4) | 48 dp touch targets do not fit a 16 dp tag |

## 17. Parity batch B3 (2026-12-23): reading replies

Source: familiar-vscode `feat/panel-int` (`e5f82b6a`, renderer registry and renderers), the owner's render, code-block and link decisions of 2026-12-22.
Format detection, path scanning, math delimiters, CSV, ANSI, SVG-as-picture and the draw.io and Excalidraw writers are familiar-vscode's own modules,
bundled unchanged (NOTICE.md 7). Checks `RD-01..RD-19` in `tools/acceptance/checks/reading.js`, `F-062-M1..M4`.

| Id | familiar-vscode | Mobile | Where |
|---|---|---|---|
| P-165 | Code box: language or file name, Copy, Wrap, Open in editor; every line shown; colours without a size limit, in pieces; paths and web addresses are links | The same; header stays in view; Open is the phone's code viewer | SPEC SC-15, SC-103, US-198, DEC-169, DEC-191 |
| P-166 | Inline code own colour, never bold; a path is a link only when the host finds it; web links with their real target | The same; a tap checks again; web links open the "Open in browser?" dialog with the real host; long press: Open, Copy, Show in folder | US-199, DEC-168 |
| P-167 | Mermaid 12.4.1, draw.io, Excalidraw, SVG, CSV and TSV in one Source / Preview box; no size limit; no PDF, Office or HTML | The same, no size limit; a Mermaid diagram that is not small and plain asks for a tap first, by the same rule (US-154), a formula (four `$`) included; ours also asks for a `stroke-dasharray` that is not whole numbers of 1 or more | US-201, US-202, DEC-170, DEC-171 |
| P-168 | Math by Temml, ANSI colours, GitHub alerts | The same; ANSI bold shows as the bright colour (code is never bold) | US-203, US-204, DEC-172 |
| P-169 | Tables wrap; headers centred; numbers right, short values centred, text left; a written alignment wins | The same (the same vendored rule); Copy as Markdown and TSV stay | US-201, DEC-191 |
| P-170 | `>` lines in a sent message are quotes; quoting leaves no blank line | The same | US-204 |

| Id | familiar-vscode | Mobile difference | Why |
|---|---|---|---|
| D-33 | A modifier click opens a link; the terminal tooltip shows the absolute path | Tap, long press; no tooltip | Touch |
| D-34 | Excalidraw text in its own bundled fonts | The phone's fonts | The fonts are under the SIL OFL, outside the shipped licence list; an owner decision would be needed |
| D-35 | A blocked link scheme is plain Markdown text | "(…, link blocked)" struck through | Already the phone's rule (US-021) |

### 17.1 Not done in batch B3 (kept open)

| Item | Size | Why not now | Next step |
|---|---|---|---|
| JSON and YAML tree, notebook preview, Graphviz | M, M, L | Not small; shown as highlighted source | Batch B7; Graphviz stays source only (familiar-vscode security review) |
| Images in a reply (`![](...)`) and tool-result images | M | A host file read and its path rules; not part of B3 | Batch B7 |
| A Markdown link target over 600 characters is shown as text (inline scan window) | S | The window keeps parsing linear; removing it needs an index of the closing marks | A parser task under the no-limits rule (F-125, batch B6) |
| Links inside tool output and diffs | S | Tool rows keep their own path chips | Designer: decide with B5 |

## 18. Parity batch B5 (2026-12-23): agents and approvals

Source: familiar-vscode `feat/wave4-int` (F-117, F-118, F-123, F-124, F-126; `src/core/dialog-signatures.js`, `answer-keys.js`, CLI 2.1.348),
`feat/plan-review` (3a6dbc9, `src/core/plan-review.js`, not yet tested there) and `fix/decisions-compact` (c67f4b9, `src/core/digest-text.js`).
Checks `AP-1..AP-24` in `tools/acceptance/checks/approvals.js`.

| Id | familiar-vscode | Mobile | Where |
|---|---|---|---|
| P-171 | A card per waiting request, sub-agents included, with the agent's name; answering from chat is on by default | "From sub-agent {name}" on the card and its announcement; "Answer approvals and prompts in chat" on by default | SPEC SC-24, US-209, DEC-175 |
| P-172 | A key is sent only when the screen shows exactly that dialog of one unresolved call, on a tested CLI version; otherwise "Open terminal" with the reason | The same for trust, MCP server, sandbox network and hook-less permission, plan and question prompts; a biometric for every key; no "don't ask again" button | SPEC SC-28, US-205, DEC-174 |
| P-173 | A waiting dialog is not shown as working; a session without the approval hook says so | Card for "dialog open"; "Set up cards" on the card | US-206 |
| P-174 | Plan review: comments on selected text, general note, "Send feedback", approve with manual edits or auto mode | The same message byte for byte; on a phone the comments sit under the plan, not beside it | SPEC SC-27, US-207, DEC-176 |
| P-175 | Decision rows: icon Undo, Explain, Seen (green check, row stays), Show more after the ellipsis, search ignoring case and accents | The same; the same `explainText` string | SPEC SC-102, US-208 |
| P-176 | Agents window: one line a row, mark colour for state, shell icon, finished folded behind counts; counts include background tasks | The same; state word in the accessible name and title | SPEC SC-85, US-209 |

| Id | familiar-vscode | Mobile difference | Why |
|---|---|---|---|
| D-36 | `deny` is Esc; a permission "once" is the digit 1 | Every answer is the number of the tapped label, refusals too, and needs the biometric | One rule for all prompts; a refusal by key is still input to the computer |
| D-37 | Trust, MCP and network prompts get no key (only tool permission, plan, question are signed) | Also trust, MCP server and network, once SPK-56 records their screens | Owner decision 2026-12-23 (option B) |
| D-38 | Search marks the found words | No highlight | A phone list is short per result; not asked |

### 18.1 Not done in batch B5 (kept open)

| Item | Size | Why not now | Next step |
|---|---|---|---|
| Edit folder under `~`, middle-cut (part of F-128; the waiting row was built in batch C, P-201) | S | Not in the brief of this batch | Open |
| `/add-dir` asked by the agent itself | S | Phone-started add-directory already has its route (US-152) | With the guarded driver (TE-176) |

## 19. Problem reports (2026-12-23): "Report Issue" of familiar-vscode 2.0

Reference: `docs/report-format.md`, `src/core/report.js`, `redact.js` and `report-features.js` of familiar-vscode at `712fa009` (branch
`release/2.0.0`, MIT, our own; redactor and vectors refreshed to `64ea5c9b` on 2026-12-23). The redactor, the feature list and the shared vectors are vendored unchanged
(`tools/gen-report-vendor.js`). Checks: `tools/report-check.js` (node) and `RP-1..RP-12` in `tools/acceptance/checks/report.js`.

| Id | familiar-vscode | Mobile | Where |
|---|---|---|---|
| P-177 | Closed catalogue, local log of codes (40 entries, 7 days, one repeat a minute); no message text | The same bounds and shared codes with their words; adds connection, app and tap codes; errors are a closed list too | SPEC SC-81, US-210 |
| P-178 | Fixed issue layout, title, fingerprint; prefilled GitHub page; 6,000 characters of address, else clipboard | The same; repository `vibeskoding/familiar-mobile` | SPEC SC-81, US-108 |
| P-179 | Redaction classes 0..18 on every text, matched on a folded form; `extra` classes per platform after the secret rules | The shared pass unchanged, phone patterns as its extra class; 210 of 210 redact vectors hide their secret (208 byte-identical, 2 also hide the host), 40 of 40 keep, 4 of 4 fingerprint. Four dotted numbers are hidden also when written like a version. Bidi marks are removed even with nothing to hide | SPEC SC-81, US-212 |
| P-180 | Preview of the exact title and body; "I checked the preview and the images"; any change clears the tick; "issues are public" | The same; hidden values are chips with a count by kind; **Text to hide** | US-212 |
| P-181 | Images never captured, can be blacked out, re-encoded as PNG, never attached by the app | The same with the system picker; keyboard boxes; each file has Save a copy | US-213 |
| P-182 | `familiar.reportIssue.enabled`, default on; off deletes the log and shows nothing | Settings › Privacy and security › **Problem reports** | US-211 |

| Id | familiar-vscode | Mobile difference | Why |
|---|---|---|---|
| D-39 | Entry in the sidebar, the panel menu and the command palette; a Feature list | Settings, About, Command menu and the error row; no session ⋮ item; Feature asked only for "None of these" | A clean ⋮; a recorded problem names its own feature |
| D-40 | Effect carries the app's own `file:line` frames | No frames | The phone's recorder takes codes only |
| D-41 | Attachments are saved in one folder that the app opens | Each file through **Save a copy**; the user attaches it on the page | Android scoped storage |
| D-42 | Environment: editor, CLI probe, settings changed | App, Android level, device class, theme, computer system, CLI version | What a phone knows; no names |
| D-43 | Attachment line: "then drag it into this issue" | "then attach it to this issue" | No drag on a phone |

### 19.1 Kept open

| Item | Why | Next step |
|---|---|---|
| Mobile features `connection`, `files`, `terminal`, `notifications`, `updates` are not in the shared feature list | Adding a value is a change in both repos | familiar-vscode adds them to `docs/report-format.md` |
| `.github/ISSUE_TEMPLATE/bug_report.yml` does not exist in familiar-mobile | Outside the prototype; without it GitHub ignores the field parameters | TE-210, before the first release with the entry |
| Share through `ACTION_SEND` to the GitHub app | Unverified on a device | SPK-57 |

## 20. Parity batches B4 and B6 (2026-12-23): composer, history and menu; states and sync

Reference: familiar-vscode `release/2.0.0` at `b66b6540` (F-046, F-084..F-087, F-089..F-091, F-101, F-102, F-107, F-108, F-112,
F-114..F-116, F-119, F-130, F-150, F-151). Checks: `BC-*` in `tools/acceptance/checks/composer.js`; `tools/model-check.js`
(82 `stateOf` conformance cases).

| Id | familiar-vscode | Mobile | Where |
|---|---|---|---|
| P-183 | "Chat history" lists this chat; search over both sides, case and accents aside; click scrolls and flashes | The same, a sheet; paged by 50, no cap; also the first chat item of the ⋮ | SPEC SC-104, US-214 |
| P-184 | Up and Down walk sent prompts, the draft returns | The same with a hardware keyboard; touch: long press on the empty box or "Previous prompts" | SPEC SC-15, US-215 |
| P-185 | Session menu labels; Manage Directory dialog; Add Directory refuses invisible characters | One flat menu in chat and list; "Manage directory" dialog; the same refusal | SPEC SC-19, SC-106, US-216 |
| P-186 | Focus view collapses tool calls and thoughts; time above your message; ">" lines are quotes; Quote leaves no blank line | The same | SPEC SC-15, US-217 |
| P-187 | Divider "Compacted . 97% of 1M context . 14:32"; Compact now queues during a turn; "Prompt is too long" offers it | The same, the tokens and the summary under the divider | SPEC SC-15, SC-88, US-218 |
| P-188 | Cache lifetime popover writes `promptCacheTtl` | The same two-part control from the clock | SPEC SC-105, US-219 |
| P-189 | One calm loading state; a new session takes messages; failed start keeps them | 150 ms, bar and line, 10 s line, Retry | SPEC SC-15, US-220 |
| P-190 | Continue here takes over the Claude Code panel | Confirm, then the tab closes; where it cannot, the steps sheet. In the app blocked on SPK-58 | SPEC SC-18, US-221 |
| P-191 | Replies line by line, setting on | The same, at most 40 drawings per reply. Source in the app: SPK-59 | SPEC SC-15, US-222 |
| P-192 | Delete names queued messages; viewers close; restore reopens; "Ungrouped" only with a group | The same | SPEC SC-15, SC-56, US-223 |

| Id | familiar-vscode | Mobile difference | Why |
|---|---|---|---|
| D-44 | History button next to the header's other buttons at every width | From 600 dp; on a phone it is in the ⋮ | No header room (D-31) |
| D-45 | Menu items only for the session on screen | The phone's own actions (Move to current project, groups, Archive, Stop, Kill, End session) stand in the same flat menu | The list and the chat share one menu |
| D-47 | Sending a recalled prompt drops the unsent draft behind it | The same, also for Queue (accepted, kept equal) | One recall behaviour in both products |
| D-48 | Continue here takes the panel's tab over | The same, and what was queued stays held until "Send now" | The dialog names only the tab: nothing is sent unasked |
| D-49 | Shared redaction keeps a name split by `%00` and an address after "ver." | The phone hides both (more, never less); `3.1.4.1.5` reads `[ip].5` in both | Report to familiar-vscode |
| D-46 | A held message can be released by a failed compaction and matched to a joined record by the host | Planned as host rules (US-224), not simulated | The prototype has no transcript writer |

### 20.1 Kept open

| Item | Why | Next step |
|---|---|---|
| F-084 auto-compact and re-queue on "Prompt is too long" | It sends on the user's behalf (DEC-45) | Owner question; the row already offers "Compact now" |
| Long press on the empty box takes the system "Paste" menu from that box | The design names long press; paste still works once a character is typed, and from the keyboard's clipboard | Designer: keep, or recall only from "+" |
| A terminal attach: US-159.2 says "Continue here" attaches beside it | Needs SPK-50; the sheet shows today | With US-159 |
| F-095, F-098, F-125 and the sub-agent part of F-119 | Host rules, nothing to show in a prototype | US-224, US-225 |
| Writing `promptCacheTtl` | A new write to a user settings file | TE-214 with a security review (RK-37) |

## 21. Parity batch C (2026-12-24): visual walk, slash commands, limits, rewind

Reference: familiar-vscode `release/2.0.0` at `6e048b3` (F-122, F-128, F-135, F-146, F-148; the slash commands, rewind, context pie, highlighting and Mermaid
entries of its CHANGELOG 2.0.0); input: the parity re-check of 2026-12-23 (114 rows) and a walk of 48 screenshots. Checks: `PC-01..PC-36` in
`tools/acceptance/checks/parity-c.js`.

| Id | familiar-vscode | Mobile | Where |
|---|---|---|---|
| P-193 | Opaque header; the pinned prompt flush under it | The same; the header still floats over the transcript | SPEC §0 "Sticky versus floating", DEC-190, US-176 |
| P-194 | Header tags and change figures without edges | The same; the figures still open Changes | SPEC SC-15, DEC-190, US-196 |
| P-195 | A bare slash command that only the terminal has a screen for is answered in the panel; a terminal-only one says why before Open terminal; nothing is refused | The same table; its own screens where the phone has them (rules, MCP servers, hooks, memory, usage, status), else SC-107 | SPEC SC-22, SC-107, US-226, DEC-192 |
| P-196 | `/autocompact` shows the window and saves a size on a click | The same sizes, with "Saving...", "Saved", "Could not save." | SPEC SC-107, US-226 |
| P-197 | `/config`, `/hooks`, `/mcp`, `/permissions` read only; a value that can hold a secret is named, not shown | `/config` the same; the MCP servers sheet keeps its switches (US-150), the hooks sheet its commands (D-51) | SPEC SC-107, SC-89, SC-91, SC-94 |
| P-198 | Highlighting and code blocks without a size limit, in pieces while on screen | The same | DEC-191, US-198 |
| P-199 | The Rewind list holds every prompt | The same, 50 at a time, searchable | SPEC SC-22, US-139 |
| P-200 | Rewind asks: conversation, code and conversation, code; refusals stay in the dialog with Open in Terminal | The same words and order, "Conversation only" first | SPEC SC-15, US-160 |
| P-201 | A call with no result while nothing works waits: its own mark, "Waiting to run 1 call", "1 waiting" | The same, and the row says "Waiting for permission" or "Waiting for your answer" | SPEC SC-15, DEC-193, US-022 |
| P-202 | A side question needs a trusted folder: "Side questions need a trusted folder. Earlier answers stay readable." | The same words, and Open Terminal leads to the computer's own question | SPEC SC-99, DEC-193, US-151 |
| P-203 | A blank reply draws nothing | The same, one corpus case for both (`transcriptView`) | conformance FORMAT.md, DEC-189 |

| Id | familiar-vscode | Mobile difference | Why |
|---|---|---|---|
| D-50 | A small, plain diagram draws by itself (50 lines, 3,000 characters, no settings or data; not a gantt, packet or block); every other one waits for a click | The same rule and limits, 400 words of any kind, 10 line breaks and references included (P-210, P-213), and two more that ask: a text size in a style, and any kind that was not measured; a style that only paints draws | A state chart of 930 names on 10 lines passes the shared rule and takes 3.1 s on a desktop; a phone is slower |
| D-51 | The hooks view names events and matchers, never what a hook runs | The phone's sheet shows the command of a project hook and only the program of a user hook | US-143.1, DEC-128 |
| D-52 | **Close screen** for a CLI screen left open in the terminal | Open Terminal only | P-157: the app sends no key to a page it does not recognise (US-192) |
| D-53 | The group of waiting calls stands alone; the card docks above the message box | The card with the whole command stands right under the group | Cards are inline on the phone (US-034) |

### 21.1 Kept open

| Item | Size | Why | Next step |
|---|---|---|---|
| F-084 auto-compact by the app | M | An owner decision is pending | Owner |
| Notebook, JSON tree, pictures in replies and tool results, document cards (F-142, F-143, F-144, N-03) | M, M, M, M | Out of the scope of this batch | Batch B7, each library with a `dependency-evaluation` |
| Permission-mode menu refuses a switch that passes a looser mode while a turn runs; Copy of your message keeps its pictures (N-06, part of N-04) | S, S | Not in the brief of this batch | Next batch |
| "Cannot continue this session" line with one action (N-12) | S | Not in the brief of this batch | Next batch |
| A Markdown link target over 600 characters is text (F-125) | S | As in §17.1 | The same parser task |
| A reply of only no-break spaces | S | The corpus rule and the phone draw nothing; familiar-vscode's reader draws the empty reply. No case pins it | Tell familiar-vscode |

## 22. Parity batch D1 (2026-12-24): approvals popup, pending effort, live figures, resume, mentions

Reference: familiar-vscode `release/2.0.0` (source read 2026-12-24). Auto-compact and "Always allow" on approval cards wait for the owner and are not touched here.

| Id | familiar-vscode | Mobile | Where |
|---|---|---|---|
| P-204 | Answered requests and the mode note move from above the message box into a popup of an Approvals button in the composer, newest first, with the count not seen yet (e90f09b2) | The same button, count and words (SC-108); the call of an answered request stays in the chat as its row (D-54) | SPEC SC-15, SC-108, US-038.7, US-187.2, DEC-194 |
| P-205 | After an answer the focus goes to the message box; a repeated key and the second click of a double click press nothing; a held Enter sends once (0ad0695e) | The same, a double tap included, and a press within 500 ms of a card that arrived, moved or left (D-55, D-57) | SPEC SC-15, US-035.10, DEC-194 |
| P-206 | A chosen effort level stays and reads "applying" or "queued" until the CLI took it; during a turn a note says the running turn keeps the old level (68b92747) | The same words in the picker, the composer and the Command menu | SPEC SC-23, US-033.2, DEC-195 |
| P-207 | The token count of the working line is the CLI's own, read from its screen; it holds while reply text streams (76a50989) | The same, every 0.5 s while the chat is on screen | SPEC SC-15, US-023.4, DEC-195 |
| P-208 | The context share is read within 0.5 s of new records (68b92747) | The same, in the ring and in SC-88 | US-145.5, DEC-195 |
| P-209 | A session with a job record is resumed with no flag; an empty copy the CLI makes all the same is removed, nothing is sent, and no second try is made (2641e263, 16c949ab) | The same; the message stays as "Not sent" with the reason (script IS-30) | US-051.3, US-051.4, DEC-196 |
| P-210 | A diagram of any kind with more than 400 words waits for the button (5a0b20be, 06862389) | The same, counted the same way | SPEC "Mermaid blocks", US-154.3, DEC-191 |
| P-211 | `@` lists the session's folder and the folders added to it: icon, name, folder; files used in an editor first, dot files last; a link is listed and not entered (23aedc79, bd06cd5f) | The same; "used" is opened on this phone (D-56) | SPEC SC-21, US-031.1, DEC-197 |
| P-212 | (no counterpart: familiar-vscode has no drawn terminal question) | Every row of the question's title stands behind the bar, so none can look like an option | SPEC SC-15, US-041.10 |
| P-213 | A diagram with more than 10 line breaks and tags in its labels, or with a character written as a reference, with or without its semicolon, waits for the button (28e42ed7, 0ffff438) | The same | SPEC "Mermaid blocks", US-154.3, DEC-191 |

| Id | familiar-vscode | Mobile difference | Why |
|---|---|---|---|
| D-54 | Cards stand in a region above the message box | A card to answer stands in the chat (in tabletop above the message box); an answered one becomes the row of its call | Cards are inline on the phone (D-53, US-034) |
| D-55 | The message box takes the focus | The same, and on touch the on-screen keyboard stays closed until the box is tapped | A keyboard over half the screen after each answer |
| D-56 | Files used in an editor, then other open tabs, come first | Files opened on this phone, the last first | The phone has no tabs of VS Code |
| D-57 | The second click of a double click is dropped | So is any press on an answer within 500 ms of a change of the cards | A finger covers the button it presses, and the next card moves under it 400 ms later |

### 22.1 Kept open

| Item | Size | Why | Next step |
|---|---|---|---|
| F-084 auto-compact, "Always allow" on approval cards | M | Owner decisions are pending | Owner |
| Document cards, pictures, the visual restyle | M | Next batch | Batch D2 |
| How the CLI's status line and its "Set effort level" line read over the phone's terminal channel | S | Checked by familiar-vscode on CLI 2.1.357 only **[UNVERIFIED on the phone]** | With the terminal reader of US-023 |
