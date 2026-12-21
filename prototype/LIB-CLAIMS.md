# Lib slot claims (owner: proto-shell). Final. A slot not listed here is free; ask proto-shell before using it.

| Slot | Claimant | Exposes |
|---|---|---|
| sessions-01, sessions-02 | b01-sess-lib | session row; sort/group/tree/archive pure functions |
| sessions-03 | b02-sess-actions | `Fam.lib.sessions.actions` |
| sessions-04, sessions-05 | b03-inbox | `inboxView`; `catchUp` |
| sessions-06 | b05-background | `groupedList` |
| sessions-07 | b04-projects | project helpers |
| sessions-08 | b03-inbox | `pullToRefresh` |
| sessions-09 | b05-background | `searchSessions` (pure search core) |
| chat-01 | b06-chat-render | transcript renderers |
| chat-02 | b07-composer | composer |
| chat-03 | b08-cards | cards (`css/lib/chat-03.css`, prefix `.fam-card`) |
| chat-04, chat-05 | b09-chat-screen | `readOnly`; session header and tabs |
| chat-06, chat-07 | b10-terminal | `term` (ANSI emulator); `pty` |
| chat-08 | b09-chat-screen | `overlays` |
| files-01 | b11-viewers-a | viewer registry core |
| files-02 | b13-browser | breadcrumb browser |
| files-03, files-04, files-05 | b12-viewers-b | shared viewer helpers + CSV/HTML/SVG; PDF/media/SQLite/font; image/archive/hex |
| files-06 | b14-preview | fileOps, recent files, fuzzy match |
| files-07 .. files-10 | b11-viewers-a | text+code; markdown; JSON/YAML/TOML/XML tree; log/ANSI + diff |
| files-11, files-12 | b13-browser | explorer toolbar/browser/menu; fake filesystem model |
| system-01, system-02 | b15-sys-lib | banner; biometric flow helper |
| system-03 | b17-connection | connection banners and helpers |
| system-04 | b16-settings | settings, cache, usage |
| system-05 | b18-shade | `Fam.lib.system.shade` |

Each slot has a matching `css/lib/<slot>.css` (loaded after components.css, before screens). Selectors use the lib's own
prefix (`.fam-srow`, `.fam-card`, `.fv-`, ...). Screens use `[data-screen="SC-nn"]`.
| files-13 | b14-preview | phone storage (`Fam.lib.files.phone`) |
| chat-09 | b09-chat-screen | `Fam.lib.chat.turns` (send, interrupt, simulated reply timeline engine) |
| files-14 | b14-preview | `Fam.lib.files.diff` (line diff for SC-35/SC-62) |
| files-15 | b14-preview | `Fam.lib.files.editing` (undo history, line endings, find/replace) for SC-32/SC-34; recorded by orchestrator 2026-12-21 |
| sessions-10 | b01-sess-lib | `Fam.lib.sessions.sidebar` (R1 sidebar) |
| sessions-11 | b03-inbox | `Fam.lib.sessions.hero` (main-area hero) |
| system-07 | b19-onboard-a | `Fam.lib.system.wizard` (onboarding wizard frame) |
| files-16, files-17 | b13-browser | `Fam.lib.files.createTree` (Explorer tree for SC-29/SC-17) |
| chat-10 | b09-chat-screen | `Fam.lib.chat.activity` (SC-85 activity panel, also embedded in the SC-15 dock in tabletop) |
| chat-11 | b09-chat-screen | `Fam.lib.chat.quote`, `Fam.lib.chat.messageMenu` |
| chat-12 | b09-chat-screen | `Fam.lib.chat.history` (rewind and fork; fork adds a session to the store) |
| chat-13 | b07b-composer | `Fam.lib.chat.context` (context window share per session; ring; SC-88 popover) — addendum T2, 04:35 |
| chat-14 | b21-agentcfg | `Fam.lib.chat.agentConfig` (fake MCP servers, plugins, hooks, instructions, memory, output styles, rules, sandbox, usage, status for SC-89..SC-97) — addendum T1, 04:35 |
| chat-15 | b20-cmdmenu | `Fam.lib.chat.bookmarks` (saved responses: toggle/has/list; SC-86) and SC-87 export helper — addendum T1/T5, 04:35 |
| chat-16 | b24-workflows | `Fam.lib.chat.workflows` (fake workflow runs: phases, agents, status, tokens; SC-98) — addendum Z, 04:58 |
| chat-17 | b09-chat-screen | `Fam.lib.chat.agents` (agents registry: seed `agents.<sid>`, counts, stop, settle; sets `sessions[].agentsRunning` via `Fam.data.extend`; SC-85 is a headless picker-style popup sheet) |
| chat-18 | frontend-engineer (owner feedback 2026-12-22, OF2) | `Fam.lib.chat.sideQuestion` (`/btw` side questions: parse, availability, ask, retry, list, clear, restore, answerFor; store `ui.btw.<sid>`; SC-99) |
| chat-19 | frontend-engineer (owner feedback 2026-12-22, OF3) | `Fam.lib.chat.stickyTurn` (the sticky prompt of the turn in view inside the SC-15 scroller: mount, pick) |
| chat-20 | frontend-engineer (owner feedback 2026-12-22, OF4) | `Fam.lib.chat.tables` (GFM tables: render, toMarkdown, toTsv, summary, row cap; demo transcript seed of s13) |
| sessions-12 | frontend-engineer (owner feedback 2026-12-22, OF8) | `Fam.lib.sessions.folders` (Add folder: of, availability, check, state, add; the transcript's `folder-added` records; SC-12 mode `add`) |
