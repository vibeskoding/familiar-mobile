# UI standard of the app

One look for every surface, in two display densities: **Normal** (the default) and **Compact** (the look of the app up to
2026-12-25, unchanged). Decisions: DEC-240..DEC-249 in `docs/plan/07-decisions.md`. Story: US-240 (the chat line height is US-227).
Check on every screen: CAC-COMPACT in `docs/plan/05-stories.md`.

| Source | Used for |
|---|---|
| Owner, 2026-12-25: "Prepare a normal mode and a compact mode ... make the current one the compact mode ... proportional and follows my standard" (translated) | The two densities |
| The owner's UI standard as collected in familiar-vscode, `docs/ui-standard.md` (read 2026-12-25) | The principles; its pixel numbers do not apply here |
| Code of 2026-12-25: `shared-core/.../core/design/Dimensions.kt`, `ControlDimensions.kt`, `ui-system/.../theme/TextRole.kt`, and the components that use them | The Compact column |
| [Material 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3) (type scale), [Compose accessibility defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults) (48 dp), and the Material 3 token files of [androidx](https://github.com/androidx/androidx/tree/androidx-main/compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3) (list 56 / 72 / 88, button 40, chip 32, menu row 48, text field 56, top bar 64), all read 2026-12-25 | The reference for Normal |

## 1. Principles
They hold in both densities. A density changes sizes only, never what is shown, where it stands or what it does.

1. **One standard for every popup, sheet, dialog, list and code block.** A surface is built from the shared components of
   `ui-system`; a screen never draws its own button, row, field or popup.
2. **Equal insets.** Content starts and ends at the same distance from the left and the right edge, dividers and controls
   included. A list and the sheet it opens use the same inset.
3. **Consistent ratios.** Gaps come from 2, 4, 8, 12, 16 and 24 dp. The gap above every user bubble is the same.
   When something must get tighter, tighten the spacing or the line height, never the font size.
4. **No wasted line or space.** A secondary fact stands small and muted on the title row, not on a line of its own. No helper
   paragraph that repeats its label. The composer holds the message and its controls, not status information.
5. **Notices are one line**; a tap shows the detail. **Errors are one line with a red "!"** before the text; the "!" is an
   icon with a name, so the error is never told by colour alone.
6. **Selected is marked once.** In a menu, a picker and a segmented row: a check. In a list that stays beside its
   content (Sessions sidebar, Settings categories): a highlight (its fill and start bar are one mark). Never both. Opening a
   popup highlights nothing; the focus ring shows only when the last input was a key.
7. **Preview first.** A file or block that can be rendered opens rendered, with a toggle to its source. Copy turns into a
   check for a moment.
8. **Code never shouts.** Inline code has the same apparent size as the text around it (section 4), is never bold, and wraps.
   A block wraps by default, has no line cap, and every block uses one mono size and line height.
9. **Soft borders**: a hairline in the border colour. Radius **8 dp** on boxes, **6 dp** on the switch thumb, **0** on list rows and
   accent bars (DEC-93). The 4 dp control radius of familiar-vscode does not apply on the phone.
10. **Everything is live.** No refresh to see a change, typing is never blocked, no artificial limit (DEC-150).
11. **No dead button.** A control that cannot act is absent, or disabled with its reason in words.

## 2. How the two densities relate
Normal is Compact times a fixed ratio, snapped to a grid. No value is picked by eye.

| Rule | Applies to | Ratio | Snapped to |
|---|---|---|---|
| R1 | Text size | x 9/8 | the nearest even sp; the line height is Material's for that size (12/16, 14/20, 16/24, 22/28; 18 takes 24) |
| R2 | Heights of bars, rows, buttons, chips, fields | x 5/4 | the next multiple of 4 dp, rounded up |
| R3 | Icons and small marks | x 5/4 | the nearest multiple of 4 dp |
| R4 | Insets and gaps that frame content | one step up the scale: 8 → 12, 12 → 16 | 16 is the ceiling, so every surface ends at one 16 dp inset; 2, 4, 24 and the 8 between an icon and its label do not move |

R1 lands on Material's own sizes; R2 gives its 40 dp button and 88 dp three-line row.

**Five exceptions to R2**, each because today's value already holds the 48 dp touch height or because height is scarce:

| Value | R2 gives | Normal | Reason |
|---|---|---|---|
| Menu and picker row, touch (40) | 52 | **48** | One height for every one-line row; Material's menu row |
| Explorer row (32) | 40 | **48** | A tapped row in Normal is never under 48 dp |
| Text field and message box (48) | 60 | **56** | 24 line + 16 above and below; Material's text field |
| Section header of the Sessions list (48) | 60 | **48** | A label, already tall enough to tap |
| App bar in a window at most 480 dp tall (40) | 52 | **48** | Just holds the 48 dp buttons |

The line height of code follows the chat's, not Material's (section 4).

## 3. Tokens
"Compact" is what the code draws today; **do not change these numbers**. Sizes in sp for text, dp for the rest.

### 3.1 Text (size / line height)
| Role (today's token) | Compact | Normal | Weight | Use |
|---|---|---|---|---|
| Title (`title`) | 20 / 27 | **22 / 28** | 600 | Title of a page, an empty state, a confirmation |
| Row title (`row`) | 14.5 / 19.6 | **16 / 24** | 500 | Bar title, row title, button label, field text |
| Body (`medium`) | 14 / 18.9 | **16 / 24** | 400 | Dialog and menu text |
| Meta (`meta`) | 12.5 / 16.9 | **14 / 20** | 400 | Secondary facts, helper text, chips, times |
| Section (`meta`) | 12.5 / 16.9 | **14 / 20** | 600 | Section headings |
| Chat (`chat`) | 15 / 22.5 | **16 / 24** | 400 | Replies and user bubbles; the line height is the user's (section 6) |
| Message box (`chat`) | 15 / 20.3 | **16 / 24** | 400 | What the user types |
| Markdown heading 1 (`extraLarge`) | 20 / 27 | **22 / 28** | 600 | |
| Markdown heading 2 (`large`) | 16 / 21.6 | **18 / 24** | 600 | |
| Markdown heading 3 to 6 (`chat`) | 15 / 20.3 | **16 / 24** | 600 | |
| Mono in chat and viewers (`chat` x 0.87) | 13.05 / 17.6 | **14 / 19** | 400 | Fences, diffs, tool input and output, source view |
| Mono elsewhere (`meta`) | 12.5 / 16.9 | **14 / 19** | 400 | Keys, fingerprints, commands, approval input, the editor |
| Git badge letter (`extraSmall`) | 11 | **12** | 600 | |

### 3.2 Bars, rows and controls
| Token | Compact | Normal | Note |
|---|---|---|---|
| App bar, support-pane bar | 48 | **60** | Low window: 40 / **48** |
| Toolbar, sub-bar | 36 | **48** | |
| Sheet and popup head | 44 | **56** | |
| One-line row (list, settings, picker) | 36 | **48** | |
| Two-line row | 52 | **68** | |
| Three-line row | 68 | **88** | |
| Session and computer row, two lines | 60 | **76** | |
| Session row, three lines | 76 | **96** | |
| Explorer row and git line | 32 | **48** | |
| Menu row: touch / fine pointer | 40 / 32 | **48 / 40** | |
| Option of a segmented row | 36 | **48** | |
| Section header of the Sessions list | 48 | **48** | Its own token; today it borrows the app bar's |
| Section label in a list | 24 | **32** | |
| Banner line | 32 | **40** | |
| Button, visible height | 32 | **40** | As wide as its label (DEC-163) |
| Icon button, visible | 32 | **40** | |
| Chip | 28 | **36** | 48 to touch; in Normal, stacked chips stand 12 apart so their touch areas do not overlap |
| Text field | 48 | **56** | The token `textInput` (36) is used by no component: remove it |
| Message box, one line | 48 | **56** | Grows to 40 % of the window |
| Composer button row | 36 | **48** | |
| Icon in a row or menu, status mark | 16 | **20** | |
| Icon in a bar | 20 | **24** | |
| Switch: track / thumb | 36 x 20 / 16 | **44 x 24 / 20** | Inset 2 in both |
| Check mark | 16 | **20** | |
| Input box of an approval: folded / open, at most | 144 / 432 | **180 / 540** | Open never passes 60 % of the window height |
| Rule list of "Always allow", at most | 216 | **272** | |

### 3.3 Insets and gaps
Today screens use raw steps (`s1`..`s8`). They become named tokens, because one step does two jobs.

| Token | Compact | Normal | Replaces today |
|---|---|---|---|
| `edge`: side inset of rows, sheets, menus, cards, bars, code | 12 | **16** | `padding`, `s3` |
| `edgeWide`: side inset of session rows, confirmations, forms | 16 | **16** | `s4`; in Normal every inset is equal |
| `rowIcon`: icon to text in a row | 12 | **16** | `s3` |
| `block`: between chat blocks, between parts of a card | 8 | **12** | `gapBlock`, `s2` |
| `section`: between sections | 12 | **16** | `gapSection`, `s3` |
| `bubble`: inside a user bubble, sides / top and bottom | 12 / 8 | **16 / 12** | `padding`, `s2` |
| `codeInset`: inside a code box, sides / top and bottom | 12 / 8 | **16 / 12** | `padding`, `s2` |
| `rowPad`: above and below the text of a session row | 8 | **12** | `s2` |
| `buttonPad`: sides of a button | 12 | **16** | `s3` |
| `chipPad`: sides of a chip | 8 | **12** | `s2` |
| `buttonGap`: between buttons in a card / a dialog | 8 / 12 | **12 / 16** | `s2`, `s3` |
| `inline`: icon to its label, fact to fact | 8 | 8 | `s2` |
| `tight`: title to subtitle, list items | 4 | 4 | `s1` |

The gap above a user bubble is `block`, like every other gap of the chat.

### 3.4 What density does not change
| Value | Why |
|---|---|
| **Terminal text** (12 sp at start, 7 to 30 in 13 steps) and its line height | It has its own control in the terminal's ⋮; a density change must not resize the PTY by itself |
| Terminal extra-key row (29 seen, 48 to touch) | The terminal keeps its rows |
| **Touch area 48 dp**, 40 dp with a fine pointer from 840 dp | Accessibility, not looks |
| Chat timeline row 48 dp | Already 48 |
| Radius 8 / 6 / 0, hairline, focus ring 2 | DEC-93 |
| Colours, motion, icons' artwork | Contrast is the same in both |
| Widths: content 720, bottom sheet 640, dialog 560, picker 400 / 520, menu 200 to 280, sidebar 320, rail 64, drawer 360, table cell 64 to 288 | They depend on the window or the reading width |
| Breakpoints 600 / 840 / 1200, low window 480 | The layout never depends on density |
| Indents: bubble 32 at the start side, step detail 24, Explorer level 12 | Width is scarce at 360 dp |
| Empty-state padding 24 | Top of the scale |
| Content: number of facts, order, wording, folding | Principle: sizes only |

The app bar over the terminal does change (48 / 60), so all pane bars line up; the terminal then loses up to one row and gets one
resize, 150 ms after the change (US-136).

## 4. Code
- **Apparent size.** Mono letters look bigger than sans letters of the same size, so code at the body's font size looks larger. The size
  is therefore 0.87 (Compact) or 0.875 (Normal) of the text around it, which keeps the small letters 0.85 to 0.90 as high (CAC-CODE).
  Inline code takes the line height of its sentence.
- **Line height.** 0.78 (Compact) or 0.79 (Normal) of the chat's line height, so it follows the user's choice and stays under the 0.80 limit
  of CAC-CODE. It never goes under 1.2 times the code's own size, because the letters of two lines would touch; this floor acts only when
  the user picks a chat line height of 1.2 or 1.3, and the 0.80 limit does not apply there.
- **One mono in Normal**: 14 / 19 everywhere. Compact keeps its two sizes of today.
- **Box**: radius 8, hairline, `codeInset`, wraps by default, no line cap, one Copy that turns into a check.

## 5. How it is built
```mermaid
flowchart LR
  Store[Settings store] --> Root[App root]
  Root --> Theme[FamiliarTheme]
  Tables[Two size tables] --> Theme
  Theme --> Kit[Shared components]
  Theme --> Screens[Screens]
```

1. **Data.** `shared-core` holds one immutable type, `UiSizes` (type, bars, rows, controls, icons, spacing), with exactly two values:
   `UiSizes.compact` and `UiSizes.normal`. Fixed values (section 3.4) stay in their objects of today. The name avoids "Density", which is a Compose type.
2. **Theme.** `FamiliarTheme(palette, density, chatLineHeight)` provides the table through one composition local, read as
   `FamiliarTheme.sizes`. A component never asks "is it compact?"; it reads a token.
3. **Text.** `TextRole` keeps its names; its style comes from the theme instead of a constant computed once.
4. **Layout policy.** `WindowShape.appBar` takes its two heights from the active table.
5. **No literal.** The existing test `composeCodeUsesTokensOnly` stays. A new architecture test fails when a feature module reads a
   size that has two values from anywhere but the theme.
6. **No scaling trick.** The app never changes Compose's `LocalDensity` or font scale to get a density: that would also move breakpoints,
   hairlines, touch areas and the terminal.
7. **System font size.** Text stays in sp and heights are minimums, so both densities grow with the phone's font size. At 200 % no
   text is clipped in either.
8. **First frame.** The stored density is known before the first frame is drawn, so a Compact user never sees Normal flash.

## 6. Settings
Settings › **Appearance** (Indonesian "Tampilan"), after Theme. There is no separate "Display" category: it would hold the same things.

```
Theme              [ System | Light | Dark ]
Density            [ ✓ Normal | Compact ]
                   Larger text and touch areas.
Chat line height   1.2 ----------o---------- 1.8    Follows density
                   (a sample of two lines)
```

| Setting (key) | Choices | Default |
|---|---|---|
| Density (`appearance.density`) | `normal`, `compact` | `normal` |
| Chat line height (US-227) | 1.2 to 1.8 in steps of 0.1, and a reset | Follows density: **1.5 in both** (Compact has 1.5 today; Material's body text is 16/24) |

- **Live**: the whole app changes in the frame after the tap, sheets and the support pane included. No restart, no reload; drafts, scroll
  position, open sheets, the connection and the terminal session stay. The tapped row stays in view and keeps the focus.
- **One choice per phone**, for every window size and posture. The app never switches by itself.
- **Chat line height** changes replies, user bubbles and table cells, and the gaps between chat blocks in the same proportion (value ÷ 1.5),
  as `familiar.chatLineHeight` does in familiar-vscode. Font sizes, headings, rows and buttons stay. The range is 19.2 to 28.8 sp in Normal
  and 18 to 27 sp in Compact. A value the user picked stays when the density changes.
- An unknown stored value reads as the default. If a change cannot be stored, the row shows the value that is kept and the page says so (as today).
- **Keyboard**: Tab reaches the row, arrows or Tab move between choices, Space or Enter picks. **Screen reader**: "Density, Normal,
  selected, radio button, 1 of 2"; the change is not announced a second time.

| String | English | Indonesian |
|---|---|---|
| Category helper | Theme, density, line height | Tema, kerapatan, jarak baris |
| Row | Density | Kerapatan |
| Choices | Normal / Compact | Normal / Ringkas |
| Help, Normal | Larger text and touch areas. | Teks dan area sentuh lebih besar. |
| Help, Compact | Smaller text and rows, so more fits. | Teks dan baris lebih kecil, jadi lebih banyak yang muat. |
| Row | Chat line height | Jarak baris chat |
| Value until it is moved | Follows density | Mengikuti kerapatan |

## 7. Accessibility
| Check | Normal | Compact |
|---|---|---|
| Touch target (Android guidance 48 dp) | 48 dp or more everywhere | Rows of 32, 36 and 40 dp stay as they are: a known exception, chosen by the user |
| WCAG 2.2 AA, 2.5.8 (24 x 24) | Pass | Pass (smallest row 32, chip 28) |
| Text at 200 % (1.4.4) | Heights are minimums | The same |
| Contrast, focus ring, spoken names | Same tokens and names in both | |

## 8. What fits on a 360 x 800 dp phone
Computed from the tokens, without the system bars.

| | Compact | Normal |
|---|---|---|
| Whole two-line session rows under the bar and one section header | 11 | 9 |
| Text width of a session row, 1 icon | 300 | 292 |
| Chat text width | 336 | 328 |
| Fixed chrome above the list / in the sidebar | 48 / 84 | 60 / 108 |

## 9. Work per screen beyond swapping tokens
| Screen | Needs |
|---|---|
| App root (`MainActivity`) | Read the density, the line height and also the theme setting: none reaches `FamiliarTheme` today, and Theme is not in `wiredSettings` |
| Sessions list | The section header borrows `BarTokens.appBar` and would become 60: give it its own token. The computer notices use the same inset as the rows |
| Chat | The first and last list items are empty at times but still add one gap. Held messages use Body and a sent bubble uses Chat: both are 16 / 24 in Normal, but only Chat follows the line height, so a held message must take the Chat role there (Compact keeps 14 and 15). The gap takes the line-height factor |
| Composer | Buttons are as wide as the row is high: 48 each in Normal. Check the overflow order of DEC-91 at 360 and 300 dp, and the 60 % limit of the dock (DEC-158) with the keyboard open. The placeholder (Body) and the typed text (Chat) differ by 1 sp in Compact |
| Approval card | The input box is counted in row heights (4, 12 and 6 rows of 36): use the tokens of 3.2 with the 60 % limit, so Deny and Allow stay in view in a low window. The two buttons stretch to equal halves; DEC-163 says they fit their text |
| Explorer | At 48 dp a tree shows a third fewer rows: check deep folders at 360 dp. The 6 dp change dot and the 12 dp indent stay |
| File viewer and editor | The line-number column is at least 32 dp, which holds 3 digits at 14 sp; a longer number pushes its line to the side. Size it by the digits of the last line. The key row above the keyboard is made of buttons: check its height with the keyboard open |
| Terminal | Text and key row fixed. A density change causes one resize through the bar height only |
| Computers, add computer | They use a page of their own (`Panel`) with buttons at the bottom instead of the app bar, and a Back text button: move them to the shared bar |
| Settings, About | New rows; the categories highlight is the one mark |
| Sheets, menus, pickers | Head 56 with a two-line title at 200 %; the menu stays at most 280 wide, so labels wrap: check the Indonesian labels |
| Sidebar, rail, drawer | Widths are fixed: check long titles in 320 dp; the rail's 48 dp targets still fit 64 |
| Shortcut sheet, lock page, update notice | Token swap only |

**Where today's app breaks the standard in both densities** (found while reading the code; sizes do not fix them):

| Place | Break | Fix |
|---|---|---|
| Picker (`Pickers.kt`, `ActionRow`) | Fill and check on the current choice | Check only |
| Segmented row (`Chips.kt`) | Fill and accent colour, no check | Check only, as in the picker |
| Code block (`CodeBlockView.kt`) | Scrolls sideways, is cut at 200 lines, Copy never turns into a check | Wrap, no cut (draw in pieces), check for a moment |
| Errors in the chat, a field, a card | Red text without the "!" | One shared error line |
| Chat "not connected" line (`ChatScreen.kt`) | A muted line of its own | The shared banner |

## 10. Checks
- A value test compares both tables with section 3, and proves R1 to R4 and the exceptions from the Compact values, so a new token
  cannot be added with an odd number.
- Compact screenshots before and after the change are identical, except for the fixes of section 9.
- Every matrix screen is drawn in both densities at 360 and 1280 dp, font size 100 % and 200 %, light and dark, English and Indonesian.
- In Normal every element that can be tapped is at least 48 x 48 dp to touch.
- Switching the density 20 times with a chat, a sheet and the terminal open loses no draft and no scroll position, and starts no new connection.
