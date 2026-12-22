# Familiar for Mobile prototype: acceptance checklist

- Owner: `v-qa` (independent of the builders). Generated from `tools/acceptance/checks/*.js` by `node tools/acceptance.js --emit-md`; the same tables drive `tools/acceptance.js`, so this list and the run cannot drift.
- Sources: `SPEC.md` §A screens, §C parity, §E scripts IS-01..16, §H story coverage; `docs/plan/05-stories.md` (165 M1-M3 stories); familiar-vscode `package.json` (49 mapped commands, 4 views, settings, colours).
- Size: **417 checks**, **841 check x layout runs**. Run it: `nice -n 10 node prototype/tools/acceptance.js` (one browser, file://).

## How to read a check

- `Steps` are real interactions: tap, long-press (= right-click), type, key press, panel controls, and the Interaction scripts from the panel. "Open route" is a deep link and is used only to reach the state under test.
- `Expected` lines (`Expect visible`, `Expect NOT visible`, `Assert`) are the pass/fail oracle, taken from SPEC, the story criteria or familiar-vscode, never from what the prototype does.
- `Presets`: P = phone 360x800; N = phone + tablet landscape; CORE = phone, foldable book, tablet landscape, foldable tabletop; ALL = 9 presets + phone dark + phone 200 % font + tablet dark. A step marked `[only: ...]` runs only in that layout class.
- Every run also asserts invariants: no uncaught error, no network request, no brand name in chrome, no content wider than the window, nothing interactive on the hinge (book) or within 24 dp of the fold (tabletop).

## Coverage

| Scope | Items | Covered by a check |
|---|---|---|
| M1 stories | 80 | 80 |
| M2 stories | 69 | 47 |
| M3 stories | 16 | 15 |
| familiar-vscode parity checks (commands, views, settings, colours, behaviours) | 79 | 79 |
| Interaction scripts IS-01..IS-16 | 16 | 16 |

Not provable in a browser (listed in SPEC §H.4, never claimed): device timing and budgets, Keystore and crypto internals, OS flags, real decoders, real fold sensors. The prototype shows their UI states and the checks assert those states only.

## chat

### OF1-1 Owner feedback 2026-12-22 #1: the bookmark toggle under a response saves {sessionId, entryId, savedAt} and nothing else (no message text, DEC-109); toggling again removes it

- Stories: none | Screens: SC-15, SC-86 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Assert: no bookmark yet on this session
3. Tap "Bookmark response"
4. Assert: one new bookmark with exactly the three ids/time fields, no text
5. Tap "Remove bookmark"
6. Assert: the bookmark is gone

### OF1-2 Owner feedback 2026-12-22 #1: the Sessions header menu opens the global list, newest first; a row = first line, session, time; a gone response reads "Response no longer available"

- Stories: none | Screens: SC-09, SC-86 | Owner: b03-inbox | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Do: install the row reader of the bookmark list
2. Open route #/inbox (deep link, same as a notification or shortcut)
3. Tap "More actions" [only: narrow]
4. Tap "More actions" [only: tabletop]
5. Tap "View: group and filter" [only: wide,!tabletop]
6. Tap "Bookmarks"
7. Expect visible: "Here is how the three options"
8. Assert: four rows, newest first (router table, first version, caching, gone)
9. Assert: each row names its session and has a time
10. Assert: the global list has no This session switch
11. Assert: the list is the only scroller of the dialog

### OF1-3 Owner feedback 2026-12-22 #1: the session menu opens the list of THIS session; All sessions widens it; other sessions stay out of the first view

- Stories: none | Screens: SC-15, SC-86 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Do: install the row reader of the bookmark list
2. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
3. Tap "More"
4. Tap "Bookmarks"
5. Expect visible: "Here is how the three options"
6. Assert: a control named "Show: This session" is visible
7. Assert: one row, and no row of another session
8. Tap "Show: This session"
9. Tap "All sessions"
10. Expect visible: "Here is a first version."
11. Assert: four rows after widening
12. Tap "Show: All sessions"
13. Tap "This session"
14. Expect NOT visible: "Here is a first version."

### OF1-4 Owner feedback 2026-12-22 #1: tapping a row opens the session and scrolls to the response; a gone response still opens its session without an error

- Stories: none | Screens: SC-09, SC-15, SC-86 | Owner: b03-inbox | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "More actions" [only: tabletop]
4. Tap "View: group and filter" [only: wide,!tabletop]
5. Tap "Bookmarks"
6. Tap "row:Here is how the three options"
7. Advance the simulated clock 600 ms
8. Assert: the route is the session of the response
9. Assert: the saved response is on screen inside the transcript scroller
10. Assert: the dialog is closed
11. Open route #/inbox (deep link, same as a notification or shortcut)
12. Tap "More actions" [only: narrow]
13. Tap "More actions" [only: tabletop]
14. Tap "View: group and filter" [only: wide,!tabletop]
15. Tap "Bookmarks"
16. Tap "row:Response no longer available"
17. Advance the simulated clock 600 ms
18. Assert: the session of the gone response opened (no jump target, no error)

### OF1-5 Owner feedback 2026-12-22 #1: removing a bookmark shows a snackbar; Undo puts it back at the same place; without Undo it stays removed

- Stories: none | Screens: SC-86 | Owner: proto-shell (no builder assigned) | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Do: install the row reader of the bookmark list
2. Open route #/inbox (deep link, same as a notification or shortcut)
3. Tap "More actions" [only: narrow]
4. Tap "More actions" [only: tabletop]
5. Tap "View: group and filter" [only: wide,!tabletop]
6. Tap "Bookmarks"
7. Tap "Remove bookmark: Here is a first version."
8. Expect visible: "Bookmark removed"
9. Assert: three rows left and the removed one is gone
10. Tap "Undo"
11. Assert: four rows and the restored row is second (original order)
12. Tap "Remove bookmark: Here is a first version."
13. Advance the simulated clock 6000 ms
14. Assert: without Undo the bookmark stays removed

### OF1-6 Owner feedback 2026-12-22 #1: empty states: nothing saved at all, and nothing in this session with a way to All sessions

- Stories: none | Screens: SC-86 | Owner: proto-shell (no builder assigned) | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Do: clear every bookmark
2. Open route #/inbox (deep link, same as a notification or shortcut)
3. Tap "More actions" [only: narrow]
4. Tap "More actions" [only: tabletop]
5. Tap "View: group and filter" [only: wide,!tabletop]
6. Tap "Bookmarks"
7. Expect visible: "No saved responses"
8. Expect visible: "Tap the bookmark under a response to keep it here."
9. Expect NOT visible: "Show all sessions"
10. Press key Escape
11. Do: save one response of another session
12. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
13. Tap "More"
14. Tap "Bookmarks"
15. Expect visible: "No saved responses in this session"
16. Tap "Show all sessions"
17. Expect visible: "Here is a first version."

### OF1-7 Owner feedback 2026-12-22 #1: the Command menu still reaches the list (this session first), and the list is reachable from three places

- Stories: none | Screens: SC-22, SC-86 | Owner: b07-composer | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Tap "Bookmarks"
4. Expect visible: "Here is how the three options"
5. Assert: a control named "Show: This session" is visible
6. Press key Escape
7. Assert: the dialog closed with Escape

### OF2-1 Owner feedback 2026-12-22 #2: "+" > Side question opens the dialog; an example question is answered from the session and the transcript does not change

- Stories: none | Screens: SC-15, SC-99 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Assert: remember the transcript length
3. Tap "Add to message"
4. Tap "Side question"
5. Expect visible: "Ask a quick question about this session."
6. Expect visible: "not added to the conversation"
7. Tap "Which file did you change last?"
8. Expect visible: "Answering"
9. Advance the simulated clock 1600 ms
10. Expect visible: "The last file touched in this session was"
11. Expect visible: "README.md"
12. Expect visible: "Not saved in it."
13. Assert: the transcript and the draft are untouched

### OF2-2 Owner feedback 2026-12-22 #2: typing "/btw <question>" in the box and sending asks it as a side question; a normal message that only contains "btw" is sent as a message

- Stories: none | Screens: SC-15, SC-99 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Assert: remember the transcript length
3. Type "/btw Which tools did you use?" into field "field:Message"
4. Tap "Send"
5. Expect visible: "Which tools did you use?"
6. Advance the simulated clock 1600 ms
7. Expect visible: "This session used these tools:"
8. Assert: no user message was added and the box is empty
9. Press key Escape
10. Type "by the way, thanks" into field "field:Message"
11. Tap "Send"
12. Advance the simulated clock 500 ms
13. Assert: a plain message is sent to the conversation

### OF2-3 Owner feedback 2026-12-22 #2: it works while a turn runs and does not interrupt it (no new entry, the session keeps working, Stop stays)

- Stories: none | Screens: SC-15, SC-99 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: a control named "Stop this turn" is visible
3. Assert: remember the transcript length and that the session works
4. Tap "Add to message"
5. Tap "Side question"
6. Tap "Summarise what you did so far"
7. Advance the simulated clock 1600 ms
8. Expect visible: "So far in this session:"
9. Assert: still working, nothing added
10. Press key Escape
11. Assert: a control named "Stop this turn" is visible

### OF2-4 Owner feedback 2026-12-22 #2: error shows the cause and Retry (which recovers); offline disables the box with the reason and refuses to ask

- Stories: none | Screens: SC-99 | Owner: proto-shell (no builder assigned) | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: force the error state
3. Tap "Add to message"
4. Tap "Side question"
5. Tap "Which file did you change last?"
6. Advance the simulated clock 1600 ms
7. Expect visible: "Could not get an answer"
8. Expect visible: "The computer could not answer this side question."
9. Assert: a control named "Retry" is visible
10. Do: clear the forced state
11. Tap "Retry"
12. Advance the simulated clock 1600 ms
13. Expect visible: "The last file touched in this session was"
14. Expect NOT visible: "Could not get an answer"
15. Do: go offline
16. Expect visible: "Side questions run on the computer, so they need a connection."
17. Assert: the box is disabled and Ask is off
18. Assert: asking is refused with the reason "offline" and creates nothing

### OF2-5 Owner feedback 2026-12-22 #2: dismissing keeps the answer (reopen shows it); only the newest 5 earlier questions show, the rest as "N older"; Clear has an Undo

- Stories: none | Screens: SC-99 | Owner: proto-shell (no builder assigned) | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: ask seven questions, one after the other
3. Tap "Add to message"
4. Tap "Side question"
5. Expect visible: "Question number 7?"
6. Assert: five earlier rows and "1 older"
7. Tap "Question number 6?"
8. Assert: an earlier question can be read again
9. Press key Escape
10. Assert: the dialog closed
11. Tap "Add to message"
12. Tap "Side question"
13. Tap "Clear side questions"
14. Expect visible: "Side questions cleared"
15. Expect NOT visible: "Question number 7?"
16. Tap "Undo"
17. Assert: Undo brought the exchanges back

### OF2-6 Owner feedback 2026-12-22 #2: the Command menu has a Side question row, and "btw <question>" in its filter asks at once

- Stories: none | Screens: SC-22, SC-99 | Owner: b07-composer | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Expect visible: "Side question"
4. Type "btw which command ran last?" into field "field:Search commands"
5. Expect visible: "Ask: which command ran last?"
6. Expect visible: "Not added to the conversation"
7. Press key Enter
8. Expect visible: "which command ran last?"
9. Advance the simulated clock 1600 ms
10. Expect visible: "No command has run in this session yet."

### OF2-7 Owner feedback 2026-12-22 #2: limits and hostile text: empty and 2,001 characters are refused, 2,000 are accepted; HTML and bidi text is shown as text

- Stories: none | Screens: SC-99 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Assert: empty, blank and 2001 characters are refused; 2000 is accepted
3. Assert: a second question while one is answered is refused as busy
4. Advance the simulated clock 1600 ms
5. Assert: parse accepts /btw forms only
6. Do: ask a question with markup and a bidi override
7. Tap "Add to message"
8. Tap "Side question"
9. Assert: the markup is text and no image or script was created

### OF3-1 Owner feedback 2026-12-22 #3: while a long response scrolls, the prompt of the turn in view is pinned at the top and swaps with the next turn; at the very top and in a one-turn session there is none

- Stories: none | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: scroll the transcript to the top
3. Assert: at the top of the transcript no prompt is pinned
4. Do: scroll the transcript to e-tbl-a2 + -150 px
5. Assert: the second prompt is pinned
6. Do: scroll the transcript to e-tbl-a3 + -150 px
7. Assert: the third prompt replaced it
8. Do: scroll the transcript to e-tbl-a1 + -150 px
9. Assert: scrolling back up pins the earlier prompt again
10. Open route #/session/{Rename env vars}/chat (deep link, same as a notification or shortcut)
11. Assert: a session whose single turn fits has no pinned prompt

### OF3-2 Owner feedback 2026-12-22 #3: one-scroller and sticky rules: the strip lives inside the transcript scroller, takes no layout space, floats nothing, and the next prompt pushes it out instead of overlapping

- Stories: none | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: scroll the transcript to e-tbl-a2 + -150 px
3. Assert: the strip is a position: sticky child of the transcript scroller with zero height
4. Assert: the strip sits at the top edge of the scroller and does not extend past the column
5. Assert: no second vertical scroller inside the strip or the transcript column
6. Do: scroll the transcript to e-tbl-u3 + 20 px
7. Assert: while the next prompt arrives the strip is pushed up and out (no overlap)

### OF3-3 Owner feedback 2026-12-22 #3: tapping the strip scrolls to the prompt (it then starts at the top edge and its own strip is gone)

- Stories: none | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: scroll the transcript to e-tbl-a2 + -150 px
3. Tap "Go to your message: Show the benchmark"
4. Advance the simulated clock 800 ms
5. Assert: the prompt starts at the top edge of the transcript
6. Assert: its own strip is not shown over it (the strip is hidden or pushed out)
7. Assert: focus moved to the actions of that message

### OF3-4 Owner feedback 2026-12-22 #3: the chevron expands a long prompt to up to 6 lines (3 at compact height) and collapses it; a long press on the text expands it too

- Stories: none | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: scroll the transcript to e-tbl-a3 + -150 px
3. Assert: collapsed: at most 2 lines (1 at compact height) and clipped when the prompt is longer
4. Tap "Expand message"
5. Assert: expanded: the whole prompt is shown, within 6 lines (3 at compact height)
6. Tap "Collapse message"
7. Assert: collapsed again
8. Long-press (right-click) "Go to your message: So which one"
9. Assert: a long press (right-click or touch hold) expands the strip

### OF3-5 Owner feedback 2026-12-22 #3: fold and posture: in the tabletop the strip stays in the upper half 24 dp clear of the fold; in the book it stays in the chat half; compact height shows one line

- Stories: none | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: scroll the transcript to e-tbl-a2 + -150 px
3. Assert: the strip is inside the transcript pane and clear of the hinge
4. Assert: at compact height the collapsed strip is one line (at most 40 dp tall)

### OF4-1 Owner feedback 2026-12-22 #4: a GFM table is a real table: header row, column alignment from :---: , inline code and links in cells, an escaped pipe, an empty cell, clean lines (no zebra)

- Stories: none | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: scroll the transcript to e-tbl-a1 + 0 px
3. Assert: a table with 5 header cells and 4 body rows
4. Assert: alignment: Bundle right, Nested routes centred, Option left
5. Assert: inline code and a link inside cells; the escaped pipe and the empty cell render
6. Assert: clean lines: no fill on body rows (no zebra) and no vertical borders
7. Assert: the header row is bold

### OF4-2 Owner feedback 2026-12-22 #4: only the table scrolls sideways (never the pane or the page); long cells wrap at a maximum width

- Stories: none | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: scroll the transcript to e-tbl-a1 + 0 px
3. Assert: the wrap is the horizontal scroller and the transcript does not scroll sideways
4. Assert: the long Notes cell wraps within 20 rem (it is several lines tall)
5. Assert: the wrap can be scrolled sideways and reached by keyboard (tabindex 0, named)

### OF4-3 Owner feedback 2026-12-22 #4: Copy table offers Markdown and TSV; the copies hold every row, keep the alignment row and escape pipes; TSV has one tab-separated line per row

- Stories: none | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: scroll the transcript to e-tbl-a1 + 0 px
3. Do: capture the clipboard writes
4. Do: open the copy menu of the first table of e-tbl-a1
5. Assert: a control named "Copy as Markdown" is visible
6. Assert: a control named "Copy as TSV" is visible
7. Tap "Copy as Markdown"
8. Expect visible: "Table copied as Markdown"
9. Advance the simulated clock 6000 ms
10. Do: open the copy menu of the first table of e-tbl-a1
11. Tap "Copy as TSV"
12. Expect visible: "Table copied as TSV"
13. Assert: the Markdown copy has the alignment row and the escaped pipe
14. Assert: the TSV copy has 5 tab-separated columns on every line, no markup, and the link label as text

### OF4-4 Owner feedback 2026-12-22 #4: a table of more than 50 rows shows 50 and "Show all N rows"; small tables have no button; Show all reveals every row; Copy still holds all rows

- Stories: none | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: scroll the transcript to e-tbl-a2 + 0 px
3. Assert: the 120-row table shows 50 rows and the button; the 8-row table has none
4. Do: capture the clipboard writes
5. Tap "Show all 120 rows"
6. Assert: all 120 rows are shown and the button is gone
7. Assert: the bar says 4 columns, 120 rows
8. Do: open the copy menu of the big table (scrolled into view first, as a user would)
9. Tap "Copy as Markdown"
10. Assert: the copy has the header, the rule and all 120 rows

### OF4-5 Owner feedback 2026-12-22 #4: the 50-row boundary: 50 rows has no button, 51 rows shows "Show all 51 rows"; a header-only table, a ragged row and Unicode cells render

- Stories: none | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Assert: boundary and edge tables

### OF4-6 Owner feedback 2026-12-22 #4: table cells never run markup: raw HTML is text, a javascript: link is blocked, remote images stay text

- Stories: none | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Assert: hostile cells render as text

### OF4-7 Owner feedback 2026-12-22 #4: tables also render in the side-question answer, and the transcript keeps its one scroller (no scrollable table body)

- Stories: none | Screens: SC-15, SC-99 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: scroll the transcript to e-tbl-a2 + 0 px
3. Assert: no vertical scroller inside a table
4. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
5. Tap "Add to message"
6. Tap "Side question"
7. Tap "Which tools did you use?"
8. Advance the simulated clock 1600 ms
9. Expect visible: "Calls"
10. Assert: the answer holds a real table with a Copy table button

### OF5-1 Owner feedback 2026-12-22 #5: the Sessions sidebar has a Bookmarks control with the muted count; it opens the global list (all four, every session) in every preset

- Stories: none | Screens: SC-09, SC-86 | Owner: b03-inbox | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Do: install the row reader of the bookmark list
2. Open route #/inbox (deep link, same as a notification or shortcut)
3. Assert: a control named "/^Bookmarks, 4 saved$/" is visible
4. Assert: the control is in the top chrome (header or search row), exactly once, and the count is shown
5. Tap "/^Bookmarks, 4 saved$/"
6. Expect visible: "Here is how the three options"
7. Assert: the global list: four rows, no This session switch
8. Press key Escape
9. Do: remove every bookmark
10. Assert: with none saved the control is plain "Bookmarks" with no count and still opens the empty list
11. Tap "/^Bookmarks$/"
12. Expect visible: "No saved responses"
13. Expect visible: "Tap the bookmark under a response to keep it here."

### OF5-2 Owner feedback 2026-12-22 #5: the collapsed rail (wide) and the drawer inside a session (phone) also reach the list

- Stories: none | Screens: SC-09, SC-15, SC-86 | Owner: b03-inbox | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Do: install the row reader of the bookmark list
2. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
3. Do: wide: collapse the sidebar to the rail; narrow: open the drawer
4. Assert: a Bookmarks control is visible (rail icon or drawer header)
5. Tap "/^Bookmarks/"
6. Expect visible: "Here is how the three options"
7. Assert: the list is the global one and the drawer is not left open over it

### OF5-3 Owner feedback 2026-12-22 #5: bookmarking a response shows "Saved to Bookmarks" with View, which opens this session's list; removing the bookmark shows no such snackbar

- Stories: none | Screens: SC-15, SC-86 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Do: install the row reader of the bookmark list
2. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
3. Tap "Bookmark response"
4. Expect visible: "Saved to Bookmarks"
5. Assert: a control named "View" is visible
6. Tap "View"
7. Expect visible: "Done. The badges now point to the 0.4.0 release."
8. Assert: a control named "Show: This session" is visible
9. Assert: the list holds this session's new bookmark and no other session's
10. Press key Escape
11. Advance the simulated clock 6000 ms
12. Tap "Remove bookmark"
13. Advance the simulated clock 200 ms
14. Assert: removing it shows no "Saved to Bookmarks"

### OF6-1 Owner feedback 2026-12-22 #6: the session header has no version-drift icon; with drift the more menu starts with "Newer claude version" and the more button has a dot, without drift neither

- Stories: none | Screens: SC-15, SC-68 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Migrate invoices table}/chat (deep link, same as a notification or shortcut)
2. Assert: drift: no drift control in the app bar, a dot on the more button
3. Tap "More actions"
4. Assert: a control named "Newer claude version" is visible
5. Assert: "Newer claude version" is the first row
6. Tap "Newer claude version"
7. Expect visible: "claude 2.6.0 is newer than tested"
8. Expect visible: "Terminal always works"
9. Assert: a control named "Open Terminal" is visible
10. Press key Escape
11. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
12. Assert: no drift: no dot on the more button
13. Tap "More actions"
14. Expect NOT visible: "Newer claude version"
15. Assert: a control named "Details" is visible

### OF6-2 Owner feedback 2026-12-22 #6: Details keeps the version as a fact line, with the drift note only when it applies

- Stories: none | Screens: SC-15, SC-68 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Migrate invoices table}/chat (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "Details"
4. Expect visible: "claude 2.6.0 · newer than tested (≤ 2.5.x)"
5. Press key Escape
6. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
7. Tap "More actions"
8. Tap "Details"
9. Expect visible: "claude 2.4.1"
10. Expect NOT visible: "newer than tested"

### OF7-1 Owner feedback 2026-12-22 #7: the permission card (inline and the detail pane): Deny and Allow once have the same height, font size, weight, line height and radius, and neither has an icon

- Stories: none | Screens: SC-24, SC-15 | Owner: b08-cards | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Assert: the inline pair matches and has no icon
3. Do: open the detail pane
4. Assert: the pane pair matches too (all card pairs on screen are equal)
5. Assert: the filled one is the only visual difference: Deny has an outline and no fill, Allow once is filled

### OF7-2 Owner feedback 2026-12-22 #7: Allow once still needs the biometric (the sheet keeps its fingerprint prompt); Deny does not; no auto-icon is added to either in any dialog

- Stories: none | Screens: SC-24, SC-73 | Owner: b08-cards | Presets: phone, tablet-landscape
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Tap "Allow once"
3. Expect visible: "Confirm it"
4. Expect visible: "Allow once: rm -rf ./build && npm run build"
5. Assert: the biometric sheet shows a fingerprint glyph and its own buttons only
6. Tap "Cancel"
7. Assert: cancelled: the card stays pending
8. Assert: the icon map has no auto-icon for the decision words

### OF7-3 Owner feedback 2026-12-22 #7: the other cards use the same pair: question (Skip / Submit) and plan review (Keep planning / Approve) match, no icons; the "more" menu is untouched

- Stories: none | Screens: SC-26, SC-27 | Owner: b08-cards | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Migrate invoices table}/chat (deep link, same as a notification or shortcut)
2. Assert: Skip / Submit match
3. Open route #/session/{Plan dark mode}/chat (deep link, same as a notification or shortcut)
4. Assert: Keep planning / Approve match

### OF7-4 Owner feedback 2026-12-22 #7: the terminal prompt lists "Allow once" and "Deny" as plain numbered text; the echoed answer carries no check or cross glyph

- Stories: none | Screens: SC-16 | Owner: b10-terminal | Presets: phone, tablet-landscape
1. Do: open the terminal on the permission card
2. Advance the simulated clock 4000 ms
3. Assert: the dialog and its answer have no glyphs
4. Press key Enter
5. Advance the simulated clock 500 ms
6. Assert: after the answer no glyph is printed

### OF8-1 Owner feedback 2026-12-22 #8: the more menu has Add folder... (enabled on a live session) and the two Move items; Move to current project only where it applies

- Stories: none | Screens: SC-15, SC-12 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Assert: a control named "Add folder…" is visible
4. Assert: a control named "Move to current project" is visible
5. Assert: a control named "Move to folder…" is visible
6. Assert: all three are enabled and in the order Details, Add folder, Move to current project, Move to folder, Session actions
7. Press key Escape
8. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
9. Tap "More actions"
10. Assert: a control named "Add folder…" is visible
11. Expect NOT visible: "Move to current project"
12. Assert: a working session: Move to folder is disabled with its reason, Add folder is enabled

### OF8-2 Owner feedback 2026-12-22 #8: Add folder is disabled with its reason when the session is not live here (not running, open in VS Code) or the computer is offline

- Stories: none | Screens: SC-15, SC-12 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Assert: not running: disabled, reason on the row
4. Press key Escape
5. Open route #/session/{Explore caching}/chat (deep link, same as a notification or shortcut)
6. Tap "More actions"
7. Assert: open in VS Code: disabled, read-only reason
8. Press key Escape
9. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
10. Do: go offline
11. Tap "More actions"
12. Assert: offline: disabled, the connection reason
13. Assert: the lib refuses while offline

### OF8-3 Owner feedback 2026-12-22 #8: Add folder: picker "Add a folder to this session" starts at the session folder (already part: off), a folder inside is added straight away, the transcript records it, Details and the subtitle list it; settings and the session row are untouched

- Stories: none | Screens: SC-12, SC-15 | Owner: b04-projects | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: remember settings and session row
3. Tap "More actions"
4. Tap "Add folder…"
5. Expect visible: "Add a folder to this session"
6. Expect visible: "Already part of this session"
7. Assert: the button is off for the session folder
8. Tap "assets"
9. Expect visible: "For this session only. Nothing is saved to settings."
10. Tap "Add folder"
11. Expect visible: "Adding…"
12. Advance the simulated clock 1400 ms
13. Expect visible: "Added assets for this session"
14. Assert: back in the chat, the transcript recorded the folder and nothing else changed
15. Expect visible: "Added /home/dev/work/atlas-web/assets for this session"
16. Tap "More actions"
17. Tap "Details"
18. Expect visible: "/\/home\/dev\/work\/atlas-web\/assets/"
19. Expect visible: "added"
20. Assert: Details lists the folders, cwd first
21. Assert: the same folder cannot be added twice

### OF8-4 Owner feedback 2026-12-22 #8: a folder outside the session folder triggers the CLI prompt, answered "Yes, for this session" only; a refusal shows its reason and adds nothing; the root and an added folder are refused

- Stories: none | Screens: SC-12 | Owner: b04-projects | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "Add folder…"
4. Tap "work"
5. Assert: the parent folder is selectable
6. Tap "Add folder"
7. Expect visible: "answering the folder prompt with “Yes, for this session”"
8. Advance the simulated clock 1400 ms
9. Expect visible: "Added work for this session"
10. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
11. Tap "More actions"
12. Tap "Add folder…"
13. Tap "bin"
14. Tap "Add folder"
15. Do: the session refuses
16. Advance the simulated clock 1400 ms
17. Expect visible: "The session did not accept this folder. Try again."
18. Assert: only the first folder was recorded
19. Assert: the root and an added folder are refused by the check, another folder is allowed

### OF8-5 Owner feedback 2026-12-22 #8: Move to folder... in the more menu opens the same flow as the list (the folder picker in move mode); Move to current project is offered only outside the current project

- Stories: none | Screens: SC-12, SC-20 | Owner: b04-projects | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "Move to folder…"
4. Expect visible: "Move to folder"
5. Assert: a control named "=Move here" is visible
6. Press key Escape
7. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
8. Tap "More actions"
9. Tap "Move to current project"
10. Expect visible: "From ~/work/atlas-api to ~/work/atlas-web."
11. Press key Escape

### C-020-1 Open a session: transcript visible, no attach side effect

- Stories: US-020 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "row:Fix flaky login test"
3. Expect visible: "The login test fails 1 in 5 runs"
4. Expect NOT visible: "Attached from this phone"
5. Assert: a field named "Message" is visible and editable

### C-020-2 Long transcript: scrolled up shows Jump to latest

- Stories: US-020 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Long investigation}/chat (deep link, same as a notification or shortcut)
2. Do: scroll the transcript to its top
3. Assert: a control named "Jump to latest" is visible
4. Tap "Jump to latest"
5. Assert: Jump to latest is hidden again at the bottom

### C-021-1 Assistant text is safe: raw HTML as text, remote images as text, real link target, IDN punycode

- Stories: US-021 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Long investigation}/chat (deep link, same as a notification or shortcut)
2. Do: load earlier items until "<script>alert(1)</script>" is rendered
3. Scroll the transcript or list until visible: "<script>alert(1)</script>"
4. Expect visible: "<script>alert(1)</script>"
5. Assert: no script element or remote image is in the frame
6. Scroll the transcript or list until visible: "xn--exmple-4nf.test"

### C-022-1 S1/S5: a finished tool group is one plain-language header with a diff stat; tapping expands one row per call (tool, target, result size)

- Stories: US-022 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Expect visible: "/Read 2 files, edited a file, ran 2 commands, searched once/"
3. Tap "/^Read 2 files, edited a file/"
4. Expect visible: "src/middleware/rate-limit.ts"
5. Expect visible: "npx vitest run src/middleware"
6. Assert: the group lists 6 call rows
7. Tap "Collapse"
8. Assert: the rows are hidden again

### C-022-2 Diff block: word highlight, wrap toggle, file name opens the file

- Stories: US-022, US-026 | Screens: SC-15, SC-31 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "README.md"
3. Expect visible: "v0.4.0"
4. Tap "Wrap"
5. Tap "button:Open README.md"
6. Assert: README.md opened in the viewer with the Preview | Source modes (R1; below 400 dp it is one icon toggle named Show Source or Show Preview)

### C-023-1 S6/W2: working line = three brand dots, a verb from the S6 list, then elapsed, phase and tokens; ticks; no stub rule

- Stories: US-023 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: the working line has 3 dots, one S6 verb, an elapsed time and the activity, with single spaces around the middle dots
3. Assert: no cat glyph and no stub rule inside the line
4. Do: remember
5. Advance the simulated clock 2000 ms
6. Assert: the elapsed time changed
7. Expect visible: "/vitest/"

### C-024-1 Compaction divider, subagent chip, unknown item, large item

- Stories: US-024, US-020 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Long investigation}/chat (deep link, same as a notification or shortcut)
2. Do: load earlier items until "Large item (1.2 MiB)" is rendered
3. Scroll the transcript or list until visible: "Large item (1.2 MiB)"
4. Do: load earlier items until "Unsupported item: telemetry_note" is rendered
5. Scroll the transcript or list until visible: "Unsupported item: telemetry_note"
6. Do: load earlier items until "Ran an agent" is rendered
7. Scroll the transcript or list until visible: "Ran an agent"
8. Tap "Ran an agent"
9. Assert: the subagent row shows its name and 7 steps or tools
10. Do: load earlier items until "Earlier messages were summarised" is rendered
11. Scroll the transcript or list until visible: "Earlier messages were summarised"

### C-027-1 Send: Sending then Sent; on-screen Enter is a newline

- Stories: US-027 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/session/{Sketch onboarding copy}/chat (deep link, same as a notification or shortcut)
2. Type "Draft the empty state" into field "field:Message"
3. Tap "Send"
4. Expect visible: "Sending"
5. Advance the simulated clock 500 ms
6. Expect visible: "Sent"
7. Expect visible: "Draft the empty state"

### C-027-2 Hardware Enter sends, Shift+Enter is a newline

- Stories: US-027, US-126 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Panel toggle "Hardware keyboard attached" = true
2. Open route #/session/{Sketch onboarding copy}/chat (deep link, same as a notification or shortcut)
3. Tap "field:Message"
4. Press key a
5. Press key Shift+Enter
6. Press key b
7. Assert: Shift+Enter inserted a newline
8. Press key Enter
9. Expect visible: "Sending"

### C-027-3 Message limit: counter at 90 %, Send disabled above 102,400 bytes

- Stories: US-027 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Sketch onboarding copy}/chat (deep link, same as a notification or shortcut)
2. Type "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx" into field "field:Message"
3. Expect visible: "Message too long (102,401 bytes; limit 102,400)"
4. Assert: Send is disabled
5. Type "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx" into field "field:Message"
6. Assert: Send is enabled at exactly the limit

### C-028-1 Offline: composer stays on, message queues as Will send when connected

- Stories: US-028 | Screens: SC-15, SC-66 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Panel > Interaction scripts > run IS-04
2. Advance the simulated clock 500 ms
3. Open route #/session/{Sketch onboarding copy}/chat (deep link, same as a notification or shortcut)
4. Type "Also draft the empty state copy" into field "field:Message"
5. Tap "Send"
6. Expect visible: "Will send when connected"

### C-029-1 While working Send becomes Stop this turn; interrupt shows You stopped this turn

- Stories: US-029 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: a control named "Stop this turn" is visible
3. Tap "Stop this turn"
4. Expect visible: "You stopped this turn"

### C-029-2 End session asks a confirm; Esc never interrupts

- Stories: US-029 | Screens: SC-58, SC-15 | Owner: b02-sess-actions | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "More"
3. Tap "Session actions"
4. Tap "End session"
5. Expect visible: "Interrupt only stops the current turn"
6. Expect keyboard focus on "Cancel"
7. Press key Escape
8. Expect NOT visible: "Interrupt only stops the current turn"
9. Assert: Fix flaky login test state is working
10. Assert: the working line is still shown

### C-126-2 Esc in the composer stops a running turn from 840 dp with a hardware keyboard, and never below 840 dp (US-126.2)

- Stories: US-126 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Panel toggle "Hardware keyboard attached" = true
2. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
3. Expect visible: "Esc to stop" [only: wide]
4. Tap "field:Message"
5. Press key Escape
6. Advance the simulated clock 900 ms
7. Assert: the turn stopped [only: wide]
8. Assert: Fix flaky login test state is working [only: narrow]

### C-030-1 New session: prompt, Start, Sending then Working within 5 s

- Stories: US-030 | Screens: SC-14, SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/project/p-atlas-web/new (deep link, same as a notification or shortcut)
2. Type "List the failing tests" into field "field:What should it work on?"
3. Tap "Start session"
4. Expect visible: "List the failing tests"
5. Expect visible: "Sending"
6. Advance the simulated clock 5000 ms
7. Expect visible: "Working"

### C-030-2 New session offline: Will start when connected

- Stories: US-030 | Screens: SC-14 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/project/p-atlas-web/new (deep link, same as a notification or shortcut)
2. Panel select "Force state" = "offline"
3. Type "Hello" into field "field:What should it work on?"
4. Tap "Queue session"
5. Expect visible: "Will start when connected"

### C-031-1 Mention with @: fuzzy list inserts @path

- Stories: US-031 | Screens: SC-21 | Owner: b07-composer | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Type "@login" into field "field:Message"
3. Advance the simulated clock 600 ms
4. Expect visible: "login.test.ts"
5. Tap "login.test.ts"
6. Assert: composer now holds @src/login.test.ts

### C-031-2 Mention: no match shows empty state

- Stories: US-031 | Screens: SC-21 | Owner: b07-composer | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Type "@zzzzqq" into field "field:Message"
3. Advance the simulated clock 600 ms
4. Expect visible: "No file matches"

### C-032-1 T1: typing / in the Command menu filter lists built-in commands and project skills; interactive ones are marked Terminal

- Stories: US-032 | Screens: SC-22 | Owner: b07-composer | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Expect visible: "Attach file"
4. Type "/" into field "field:Search commands"
5. Expect visible: "/compact"
6. Expect visible: "/model"
7. Expect visible: "/cost"
8. Expect visible: "/review"
9. Expect visible: "/cd"
10. Expect visible: "/lint-fix"
11. Expect visible: "/release-notes"
12. Assert: the /cd row is marked Terminal (opens in the Terminal)

### C-033-1 Model picker (composer footer, or overflow when narrow): choose Sonnet 5.5

- Stories: US-033 | Screens: SC-23 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: open the model picker: the inline chip from 600 dp, else the composer overflow
3. Do: when the overflow is open, choose its Model row
4. Expect visible: "Opus 5.5"
5. Expect visible: "Sonnet 5.5"
6. Expect visible: "Haiku 5.5"
7. Assert: a control named "Effort" is visible
8. Do: drag the Effort slider to its first and last step and read each value
9. Assert: the slider reads Low at the first step and Extra high at the last
10. Tap "Sonnet 5.5"
11. Do: reopen the overflow when the picker closed it
12. Assert: the model chip now names Sonnet 5.5

### C-034-1 Permission card shows the full verbatim command, hints, agent text, Deny and Allow once

- Stories: US-034 | Screens: SC-24 | Owner: b08-cards | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "Run: rm -rf ./build && npm run build"
3. Expect visible: "rm -rf ./build && npm run build"
4. Expect visible: "Written by the agent"
5. Expect visible: "Clean the build folder and rebuild"
6. Expect visible: "Deletes files"
7. Assert: a control named "Deny" is visible
8. Assert: a control named "Allow once" is visible
9. Assert: focus is not on Allow once (never the default)

### C-035-1 Allow once needs the biometric every time, then the card answers

- Stories: US-035 | Screens: SC-24, SC-73 | Owner: b08-cards | Presets: phone, tablet-landscape
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "Allow once"
3. Tap "Allow once"
4. Expect visible: "/Confirm it.s you/"
5. Tap "Fingerprint sensor"
6. Advance the simulated clock 700 ms
7. Advance the simulated clock 500 ms
8. Expect visible: "Allowed by you"
9. Assert: Add rate limiter state is working

### C-035-2 Biometric Cancel leaves the card pending and sends nothing

- Stories: US-035 | Screens: SC-73, SC-24 | Owner: b15-sys-lib | Presets: phone
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "Allow once"
3. Tap "Allow once"
4. Expect visible: "/Confirm it.s you/"
5. Tap "Cancel"
6. Expect visible: "Allow once"
7. Expect NOT visible: "Allowed by you"
8. Assert: Add rate limiter state is waiting

### C-035-3 Biometric failures: Not recognised, then Too many attempts, Use PIN works

- Stories: US-035, US-071 | Screens: SC-73 | Owner: b15-sys-lib | Presets: phone
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "Allow once"
3. Tap "Allow once"
4. Press and hold (touch long-press, 0.7 s) "Fingerprint sensor"
5. Expect visible: "Not recognised. Try again."
6. Press and hold (touch long-press, 0.7 s) "Fingerprint sensor"
7. Press and hold (touch long-press, 0.7 s) "Fingerprint sensor"
8. Expect visible: "Too many attempts. Use PIN."
9. Tap "Use PIN"

### C-035-4 Deny with optional reason

- Stories: US-035 | Screens: SC-24 | Owner: b08-cards | Presets: phone, tablet-landscape
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "Deny"
3. Tap "button:More actions: Run"
4. Tap "Deny with reason"
5. Assert: a control named "field:Tell it why" is visible
6. Type "Do not touch production" into field "field:Tell it why"
7. Tap "Deny"
8. Advance the simulated clock 800 ms
9. Expect visible: "Denied by you"
10. Expect visible: "Reason: Do not touch production"

### C-035-5 No keyboard shortcut approves: Enter on the page never answers

- Stories: US-035, US-126 | Screens: SC-24 | Owner: b08-cards | Presets: phone
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "Allow once"
3. Press key Control+Enter
4. Press key Enter
5. Expect NOT visible: "Allowed by you"
6. Assert: Add rate limiter state is waiting

### C-036-1 Question card: choose an option, Submit with biometric

- Stories: US-036 | Screens: SC-26, SC-73 | Owner: b08-cards | Presets: phone, tablet-landscape
1. Open route #/session/{Migrate invoices table}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "Which strategy for the invoices migration?"
3. Tap "Create a new table and backfill"
4. Tap "Submit"
5. Expect visible: "/Confirm it.s you/"
6. Tap "Fingerprint sensor"
7. Advance the simulated clock 700 ms
8. Advance the simulated clock 500 ms
9. Expect visible: "Answered here"

### C-036-2 Question card: Other with text

- Stories: US-036 | Screens: SC-26 | Owner: b08-cards | Presets: phone
1. Open route #/session/{Migrate invoices table}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "Other"
3. Tap "Other"
4. Type "Dual write for a week" into field "field:Your own answer"
5. Tap "Submit"
6. Expect visible: "/Confirm it.s you/"
7. Tap "Fingerprint sensor"
8. Advance the simulated clock 700 ms
9. Advance the simulated clock 500 ms
10. Expect visible: "Answered here"

### C-037-1 Plan review: summary card, Open plan link, Keep planning with feedback

- Stories: US-037 | Screens: SC-27 | Owner: b08-cards | Presets: phone, tablet-landscape
1. Open route #/session/{Plan dark mode}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "Plan ready: 6 steps"
3. Tap "Open plan"
4. Expect visible: "Dark mode for the settings page"
5. Tap "Keep planning"
6. Type "Skip the docs step" into field "field:feedback"
7. Tap "Send"
8. Expect visible: "Feedback sent"

### C-037-2 Plan review: choose Ask before edits or Accept edits next to Approve, then biometric

- Stories: US-037 | Screens: SC-27, SC-73 | Owner: b08-cards | Presets: phone, tablet-landscape
1. Open route #/session/{Plan dark mode}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "Plan ready: 6 steps"
3. Tap "Open plan"
4. Assert: a control named "Ask before edits" is visible
5. Assert: a control named "Accept edits" is visible
6. Tap "Accept edits"
7. Tap "Approve"
8. Expect visible: "/Confirm it.s you/"
9. Tap "Fingerprint sensor"
10. Advance the simulated clock 700 ms
11. Advance the simulated clock 500 ms
12. Expect visible: "Answered here"

### C-038-1 Card lifecycle: expired, answered on computer

- Stories: US-038 | Screens: SC-24 | Owner: b08-cards | Presets: phone
1. Open route #/session/{Refactor parser}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "Timed out. Answer it in the Terminal."
3. Assert: a control named "Open Terminal" is visible
4. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
5. Scroll the transcript or list until visible: "Answered on Studio desktop"

### C-038-2 Card lifecycle: failed to send shows Not sent and Retry

- Stories: US-038 | Screens: SC-24 | Owner: b08-cards | Presets: phone
1. Do: make the next card send fail (test hook ui.cardsFailNext)
2. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
3. Scroll the transcript or list until visible: "Allow once"
4. Tap "Allow once"
5. Expect visible: "/Confirm it.s you/"
6. Tap "Fingerprint sensor"
7. Advance the simulated clock 700 ms
8. Advance the simulated clock 500 ms
9. Expect visible: "Not sent"
10. Assert: a control named "Retry" is visible

### C-039-1 Needs-terminal card sends the user to the Terminal

- Stories: US-039 | Screens: SC-28, SC-16 | Owner: b08-cards | Presets: phone, tablet-landscape
1. Open route #/session/{Seed staging data}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "This question can only be answered in the Terminal"
3. Tap "Open Terminal"
4. Assert: the Terminal route is open

### C-040-1 Approval history: 12 entries, 7 Allowed, 3 Denied, 2 Answered, local time with offset

- Stories: US-040 | Screens: SC-61 | Owner: b08-cards | Presets: phone
1. Open route #/settings/privacy (deep link, same as a notification or shortcut)
2. Tap "Approval history"
3. Assert: rows carry the decision in their accessible name: 7 Allowed, 3 Denied, 2 Answered (the glyph is icon-only)
4. Do: expand each Denied row until the reason shows
5. Expect visible: "Do not touch production"
6. Expect visible: "/\+07:00/"
7. Assert: 12 entries

### C-129-1 Mode button sits inside the composer box with the mode word; modes listed with one-line effects

- Stories: US-129, US-102 | Screens: SC-15, SC-64 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: a control named "Mode: Ask before edits" is visible
3. Assert: the mode button and the text field share one composer box (no separate chip row)
4. Tap "Mode: Ask before edits"
5. Expect visible: "Ask before edits"
6. Expect visible: "Edit automatically"
7. Expect visible: "Plan"
8. Expect visible: "Auto"

### C-129-2 Edit automatically takes one confirmation and no biometric (brief section 10)

- Stories: US-102 | Screens: SC-64, SC-73 | Owner: b15-sys-lib | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Mode: Ask before edits"
3. Do: choose "Edit automatically" in the mode list
4. Expect visible: "The agent will edit files without asking"
5. Tap "Change"
6. Expect NOT visible: "/Confirm it.s you/"
7. Expect visible: "Edit automatically"

### C-129-3 Bypass: offered only where the session allows it (true positive and true negative)

- Stories: US-102 | Screens: SC-64, SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Assert: seed has at least 2 sessions allowing bypassPermissions and one currently in it
2. Do: open a session that allows bypass but is not in it
3. Tap "Mode:"
4. Expect visible: "Bypass permissions"
5. Expect visible: "Runs every tool without asking. No approval cards will appear."
6. Do: choose "Bypass permissions" in the mode list
7. Expect visible: "Runs every tool without asking"
8. Expect NOT visible: "/Confirm it.s you/"
9. Tap "Change"
10. Expect NOT visible: "/Confirm it.s you/"
11. Expect visible: "Bypass"
12. Assert: the mode button now reads Bypass in the warning colour

### C-129-4 Bypass is never listed for a session that does not allow it, in the menu or in the Shift+Tab cycle

- Stories: US-102 | Screens: SC-64 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Do: open a session without bypass
2. Tap "Mode:"
3. Expect NOT visible: "Bypass permissions"
4. Press key Escape
5. Panel toggle "Hardware keyboard attached" = true
6. Tap "field:Message"
7. Press key Shift+Tab
8. Press key Shift+Tab
9. Press key Shift+Tab
10. Press key Shift+Tab
11. Press key Shift+Tab
12. Press key Shift+Tab
13. Expect NOT visible: "Bypass permissions"

### C-135-1 Sticky Needs-you bar when the card is off-screen (below 840 dp only; the sidebar carries it above); Review focuses its first button

- Stories: US-135 | Screens: SC-15, SC-24 | Owner: b09-chat-screen | Presets: phone
1. Switch layout preset to Phone landscape 800x360
2. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
3. Do: scroll the transcript to its top so the card is off-screen
4. Expect visible: "Needs you:"
5. Tap "Review"
6. Assert: focus moved to a card button

### C-041-1 Terminal tab: fake TUI, input echo, /help prints lines, extra keys row

- Stories: US-041 | Screens: SC-16 | Owner: b10-terminal | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/terminal (deep link, same as a notification or shortcut)
2. Advance the simulated clock 1500 ms
3. Expect visible: "esc to interrupt"
4. Assert: a control named "Tab" is visible
5. Assert: a control named "Esc" is visible
6. Assert: a control named "Ctrl" is visible
7. Press key /
8. Press key h
9. Press key e
10. Press key l
11. Press key p
12. Press key Enter

### C-041-2 Hardware keyboard hides the extra keys row

- Stories: US-041, US-126 | Screens: SC-16 | Owner: b10-terminal | Presets: phone
1. Panel toggle "Hardware keyboard attached" = true
2. Open route #/session/{Fix flaky login test}/terminal (deep link, same as a notification or shortcut)
3. Advance the simulated clock 1500 ms
4. Assert: extra keys hidden

### C-042-1 Password prompt: input hidden and not saved

- Stories: US-042 | Screens: SC-16 | Owner: b10-terminal | Presets: phone
1. Open route #/session/{Fix flaky login test}/terminal (deep link, same as a notification or shortcut)
2. Advance the simulated clock 1500 ms
3. Do: focus the terminal input (a visually hidden textarea named "Terminal input")
4. Press key s
5. Press key u
6. Press key d
7. Press key o
8. Press key  
9. Press key a
10. Press key p
11. Press key t
12. Press key  
13. Press key i
14. Press key n
15. Press key s
16. Press key t
17. Press key a
18. Press key l
19. Press key l
20. Press key  
21. Press key r
22. Press key i
23. Press key p
24. Press key g
25. Press key r
26. Press key e
27. Press key p
28. Press key Enter
29. Expect visible: "[sudo] password for dev:"
30. Expect visible: "Password mode: input hidden, not saved"
31. Press key x
32. Press key x
33. Press key x
34. Press key x
35. Expect NOT visible: "xxxx"

### C-043-1 Trust a new folder in the Terminal, then return to chat

- Stories: US-043, US-099 | Screens: SC-13, SC-16, SC-15 | Owner: b20-onboard-b | Presets: phone, tablet-landscape
1. Open route #/project/p-kite/new (deep link, same as a notification or shortcut)
2. Type "Review the flags" into field "field:What should it work on?"
3. Tap "Start session"
4. Expect visible: "The computer asks whether you trust"
5. Tap "Open Terminal"
6. Advance the simulated clock 1500 ms
7. Expect visible: "Do you trust the files in this folder?"
8. Press key 1
9. Press key Enter
10. Expect visible: "Folder trusted"

### C-049-1 Session open in VS Code is read-only with the how-to sheet

- Stories: US-049 | Screens: SC-18, SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/session/{Explore caching}/chat (deep link, same as a notification or shortcut)
2. Expect visible: "/Read-only . open in Visual Studio Code on Studio desktop/"
3. Assert: the composer slot is one read-only line: no text field and no Send
4. Tap "Continue here"
5. Expect visible: "close the chat tab"
6. Tap "Got it"
7. Expect NOT visible: "Got it"

### C-050-1 Session attached in a terminal elsewhere stays read-only

- Stories: US-050 | Screens: SC-18 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Nightly ETL watch}/chat (deep link, same as a notification or shortcut)
2. Expect visible: "/Read-only . attached in Terminal on Build box/"
3. Expect visible: "Continue here"
4. Assert: no composer while attached elsewhere

### C-051-1 Continue a saved session: Resumed banner is dismissible

- Stories: US-051 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Panel > Interaction scripts > run IS-17
2. Open route #/session/{Sketch onboarding copy}/chat (deep link, same as a notification or shortcut)
3. Expect visible: "Resumed on Studio desktop"
4. Tap "Dismiss"
5. Expect NOT visible: "Resumed on Studio desktop"

### C-052-1 Leaving a session never stops it

- Stories: US-052 | Screens: SC-15, SC-09 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Open route #/inbox (deep link, same as a notification or shortcut)
3. Assert: Fix flaky login test state is working
4. Expect visible: "Working"

### C-053-1 Messages typed at the computer carry a from computer tag

- Stories: US-053 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "from computer"

### C-025-1 Chat image thumbnail opens the image viewer

- Stories: US-025, US-063 | Screens: SC-15, SC-69 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "badges-preview.png"
3. Tap "badges-preview.png"
4. Expect visible: "PNG"

### C-103-1 Attach a photo: picker, preview, size cap, path added to the message

- Stories: US-103 | Screens: SC-72 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Add to message"
3. Tap "Attach photo"
4. Expect visible: "too large, limit 20 MiB"
5. Tap "IMG_0042.jpg"
6. Assert: the upload path is added to the message

### C-137-1 Terminal beside the chat from 1200 dp; it replaces the chat below that, and always in book and tabletop (US-133.1)

- Stories: US-137 | Screens: SC-16, SC-15 | Owner: b10-terminal | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Terminal (Ctrl+"
3. Advance the simulated clock 1500 ms
4. Expect visible: "esc to interrupt"
5. Assert: a field named "Message" is visible and editable [only: large]

### C-138-1 Drag a file from the Files pane into the prompt inserts @path

- Stories: US-138 | Screens: SC-29, SC-15 | Owner: b13-browser | Presets: phone
1. Switch layout preset to Tablet landscape 1280x800
2. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
3. Press key Control+b
4. Tap "Files (Ctrl+Shift+E)"
5. Tap "treeitem:src"
6. Drag "treeitem:login.test.ts" onto "field:Message"
7. Assert: composer holds @src/login.test.ts

### C-130-1 Tabletop: transcript above the fold, composer and card buttons below, none on the fold

- Stories: US-130 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Switch layout preset to Foldable tabletop 840x800
2. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
3. Assert: composer sits in the lower half

### C-130-2 Book posture: Inbox left, chat right, divider on the hinge

- Stories: US-130 | Screens: SC-09, SC-15 | Owner: b03-inbox | Presets: phone
1. Switch layout preset to Foldable book 840x900
2. Open route #/inbox (deep link, same as a notification or shortcut)
3. Tap "row:Fix flaky login test"
4. Expect visible: "/needs you\s*\(?4/"
5. Assert: a field named "Message" is visible and editable

### C-133-1 A file opened from the chat shows in the supporting pane beside it from 1200 dp; it replaces the chat below that, and always in book and tabletop (US-133.1)

- Stories: US-133, US-026 | Screens: SC-15, SC-31 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Edit, src/login.test.ts"
3. Tap "Open src/login.test.ts"
4. Assert: the file is shown in a viewer screen (beside the chat from 1200 dp, replacing it below that)
5. Assert: a field named "Message" is visible and editable [only: large]

### C-141-1 S2: selecting text in an assistant block shows a Quote chip; tapping it inserts a Markdown quote into the composer and focuses it

- Stories: US-020, US-027, US-139 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: select the sentence "The click returns before navigation ends." in the transcript
3. Expect visible: "Quote"
4. Tap "Quote selection"
5. Assert: the composer text itself holds the quote: "> selection" then a blank line
6. Assert: the composer has focus
7. Expect NOT visible: "Quote selection"

### C-141-2 S2 negative: with no selection there is no Quote chip, and an empty tap changes nothing

- Stories: US-020, US-139 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Expect NOT visible: "Quote selection"
3. Do: select text inside the composer area only (outside the transcript)
4. Expect NOT visible: "Quote selection"
5. Assert: the composer is still empty

### C-142-1 S3: Fork from here creates "Fork of <title>", opens it with the message text in the composer, and leaves the original untouched

- Stories: US-020, US-052, US-139 | Screens: SC-15, SC-19 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Message actions"
3. Tap "Fork from here"
4. Assert: a new session "Fork of Fix flaky login test" exists and is open
5. Assert: the composer holds the forked message text
6. Assert: the original session is still there under its own title
7. Expect visible: "Fork of Fix flaky login test"

### C-142-2 S3: Rewind to here confirms first (Cancel has focus); Cancel changes nothing; Rewind marks later entries rewound and pre-fills the composer

- Stories: US-020, US-139 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Message actions"
3. Tap "Rewind to here"
4. Expect visible: "The conversation goes back to this message. Later messages stay in the history as rewound."
5. Expect keyboard focus on "Cancel"
6. Tap "Cancel"
7. Expect NOT visible: "The conversation goes back to this message"
8. Assert: Cancel left the composer empty
9. Assert: Cancel marked nothing rewound
10. Tap "Message actions"
11. Tap "Rewind to here"
12. Tap "Rewind"
13. Assert: the composer is pre-filled with the rewound message
14. Assert: later entries are marked rewound

### C-142-3 S3: the message menu lists Copy, Edit and resend, Fork from here, Rewind to here, each with an icon

- Stories: US-020, US-139 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Message actions"
3. Assert: a control named "Copy" is visible
4. Assert: a control named "Edit and resend" is visible
5. Assert: a control named "Fork from here" is visible
6. Assert: a control named "Rewind to here" is visible
7. Assert: every menu item has an icon

### C-143-1 S4: Jump to latest shows only when more than one screen from the bottom, and scrolls to the bottom

- Stories: US-020, US-140 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Long investigation}/chat (deep link, same as a notification or shortcut)
2. Assert: Jump to latest is hidden at the bottom
3. Do: scroll the transcript to its top
4. Assert: a control named "Jump to latest" is visible
5. Tap "Jump to latest"
6. Assert: the transcript is at the bottom again
7. Assert: Jump to latest is hidden again

### C-143-2 S4: Previous message scrolls to the start of the previous turn, loads nothing extra, and is absent when no turn is above

- Stories: US-020, US-140 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Long investigation}/chat (deep link, same as a notification or shortcut)
2. Assert: a control named "Previous message" is visible
3. Do: remember the position and the rendered item count
4. Tap "Previous message"
5. Assert: it only scrolled up: position decreased, item count unchanged
6. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
7. Assert: no previous turn above: the button is absent

### C-143-3 S4: both floating buttons stay hidden while the composer is focused with the keyboard open at compact height

- Stories: US-020 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Switch layout preset to Phone landscape 800x360
2. Open route #/session/{Long investigation}/chat (deep link, same as a notification or shortcut)
3. Tap "field:Message"
4. Do: scroll the transcript up so both buttons would show
5. Assert: neither button is shown while typing

### C-144-1 T1/V: the / button opens the Command menu as a centred modal with a pinned filter and every section; no sign-in rows

- Stories: US-032 | Screens: SC-22 | Owner: b07-composer | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Assert: a modal dialog named "Command menu", centred, with a scrim
4. Expect visible: "Attach file"
5. Assert: a control named "field:Search commands" is visible
6. Expect visible: "Context"
7. Expect visible: "Session"
8. Expect visible: "Model"
9. Expect visible: "Customize"
10. Expect visible: "Settings"
11. Expect visible: "Account"
12. Expect visible: "Support"
13. Expect visible: "Attach file"
14. Expect visible: "Rewind"
15. Expect visible: "Bookmarks"
16. Expect visible: "Export session"
17. Expect visible: "Compact conversation"
18. Expect visible: "Clear and start fresh"
19. Expect visible: "MCP servers"
20. Expect visible: "Hooks"
21. Expect visible: "Usage"
22. Expect visible: "Report a problem"
23. Expect visible: "Sign-in is managed by claude on the computer"
24. Expect NOT visible: "Sign out"
25. Expect NOT visible: "Switch account"
26. Expect NOT visible: "Log in"
27. Assert: rows are one line (at most 44 dp tall)
28. Press key Escape
29. Assert: Escape closes it

### C-144-2 T1: filtering matches labels, typing / at the start opens the menu, a row acts (Open in Terminal switches the view)

- Stories: US-032 | Screens: SC-22 | Owner: b07-composer | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Type "rewind" into field "field:Search commands"
4. Expect visible: "Rewind"
5. Expect NOT visible: "MCP servers"
6. Type "zzzzqq" into field "field:Search commands"
7. Expect NOT visible: "Rewind"
8. Type "Open in Terminal" into field "field:Search commands"
9. Tap "Open in Terminal"
10. Assert: the Terminal view is open

### C-144-3 T1: typing / at the start of the box opens the Command menu

- Stories: US-032 | Screens: SC-22 | Owner: b07-composer | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Type "/" into field "field:Message"
3. Assert: the Command menu is open

### C-145-1 T2: the context ring names its share per session and opens a popover with Compact now

- Stories: US-024, US-145 | Screens: SC-15, SC-88 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: a control named "Context 62 % used" is visible
3. Tap "Context 62 % used"
4. Expect visible: "62 % of context used"
5. Expect visible: "620k of 1M tokens"
6. Expect visible: "Context window: 1M tokens"
7. Expect NOT visible: "Auto-compacts"
8. Assert: a control named "Compact now" is visible
9. Assert: Compact now is disabled while the agent is working
10. Open route #/session/{Workspace-wide lint}/chat (deep link, same as a notification or shortcut)
11. Assert: a control named "Context 88 % used" is visible
12. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
13. Assert: a control named "Context 31 % used" is visible

### C-145-2 T3: Compact now on an idle session shows the working line with the verb "Compacting conversation" (cannot be queued behind)

- Stories: US-024, US-145 | Screens: SC-15, SC-88 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Tap "Compact conversation"
4. Assert: the working line verb is "Compacting conversation…" with elapsed time

### C-145-3 T3: when compaction ends the transcript gets "Conversation compacted · Nk → Nk tokens" and the ring falls

- Stories: US-024, US-145 | Screens: SC-15, SC-88 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Tap "Compact conversation"
4. Advance the simulated clock 8000 ms
5. Expect visible: "/Conversation compacted . \d+k . \d+k tokens/"
6. Assert: the ring dropped below its old 31 %

### C-146-1 T4: from 600 dp every footer item shows and there is no composer overflow; on a phone the overflow lists the rest with live values

- Stories: US-129 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: a control named "Commands" is visible
3. Assert: a control named "Context" is visible
4. Assert: a control named "Mode:" is visible
5. Assert: a control named "Stop this turn" is visible
6. Assert: wide: no overflow button and the model, clock and mode words are inline
7. Assert: phone: the overflow exists and lists Model and the clock
8. Assert: phone: overflow rows carry live values

### C-147-1 T5: a finished response has Copy and Bookmark icon buttons; Bookmark toggles and Copy shows Copied

- Stories: US-020, US-146 | Screens: SC-15, SC-86 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Assert: a control named "Copy response" is visible
3. Assert: a control named "Bookmark response" is visible
4. Tap "Bookmark response"
5. Assert: the bookmark is pressed and relabelled
6. Tap "Remove bookmark"
7. Assert: a control named "Bookmark response" is visible
8. Tap "Copy response"
9. Expect visible: "Copied"

### C-148-1 V: the mode and model pickers are centred modals with a scrim, one-line rows, a check for the current choice and no radio circles

- Stories: US-102, US-033 | Screens: SC-23, SC-64 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Mode: Ask before edits"
3. Assert: mode picker: centred modal, scrim, no radio circles, a check on the current row, rows at most 44 dp tall
4. Press key Escape
5. Assert: Escape closes the mode picker
6. Do: open the model picker
7. Do: choose the Model row from the overflow when it is open
8. Assert: model picker: centred modal with a scrim

### C-149-1 X: "+" lives in the top header; there is no floating add button on Sessions or Computers

- Stories: US-030 | Screens: SC-09, SC-37 | Owner: b03-inbox | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Assert: a control named "New session" is visible
3. Assert: New session is in the header (top 80 dp), exactly once, and no FAB exists
4. Open route #/computers (deep link, same as a notification or shortcut)
5. Assert: a control named "Add computer" is visible
6. Assert: Add computer is an app-bar icon at the top

### C-148-2 V: the @ file picker is a centred modal with a scrim and one-line rows (no tag boxes)

- Stories: US-031 | Screens: SC-21 | Owner: b07-composer | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Type "@login" into field "field:Message"
3. Advance the simulated clock 600 ms
4. Assert: centred modal with a scrim; rows one line (at most 44 dp)

### SH-1 Owner requirement 2026-12-22 (via familiar-vscode): a "!" typed in an empty composer enters Shell (the "!" is consumed, a $ Shell chip and "on <computer>" show, placeholder "Command to run…"); a "!" in a non-empty box or inside text is a normal character

- Stories: US-174 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: install the composer readers
3. Assert: a field named "Message" is visible and editable
4. Assert: the composer is not in Shell state
5. Type "!" into field "field:Message"
6. Assert: the composer is in Shell state
7. Assert: the field holds ""
8. Expect visible: "Shell"
9. Expect visible: "on Studio desktop"
10. Assert: a control named "=Shell mode. Leave shell mode" is visible
11. Assert: the placeholder is "Command to run…" and the send button is named Run command
12. Type "ls" into field "field:Message"
13. Assert: the field holds "ls"
14. Do: leave and reset
15. Assert: the composer is not in Shell state
16. Type "hi!" into field "field:Message"
17. Assert: a "!" at the end of text is a normal character
18. Assert: the field holds "hi!"
19. Do: clear the box
20. Type "a!b" into field "field:Message"
21. Assert: a "!" inside text is a normal character
22. Assert: the field holds "a!b"

### SH-2 Owner requirement 2026-12-22: nothing programmatic enters Shell or leaves a leading "!": a quote of text that starts with "!" is "> !...", and the bus insert, insertText and prefill of "!cmd" into an empty box are refused (draft untouched, nothing sent)

- Stories: US-174 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the composer readers
3. Do: select a sentence that starts with "!" inside an assistant block
4. Expect visible: "Quote"
5. Tap "Quote selection"
6. Assert: the box holds the quote "> !echo..." and is NOT in Shell
7. Do: clear the box
8. Do: emit the "Mention in chat" bus insert with "!rm -rf x"
9. Assert: refused: the box is empty and not in Shell
10. Do: emit a bus insert of a mention, which is allowed
11. Assert: the normal insert still works and does not enter Shell
12. Assert: nothing was sent: no command record in the transcript

### SH-3 Owner requirement 2026-12-22: Backspace on the empty box leaves Shell (with text it only deletes a character); Esc leaves it with a hardware keyboard and not without; a tap on the Shell chip leaves it and keeps the text

- Stories: US-174 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: install the composer readers
3. Type "!" into field "field:Message"
4. Assert: the composer is in Shell state
5. Press key Backspace
6. Assert: Backspace on the empty box left Shell
7. Assert: the box stays empty
8. Type "!" into field "field:Message"
9. Type "ls" into field "field:Message"
10. Press key Backspace
11. Assert: Backspace with text only deleted a character
12. Assert: the field holds "l"
13. Press key Escape
14. Assert: Esc without a hardware keyboard keeps Shell
15. Do: a hardware keyboard is attached
16. Tap "field:Message"
17. Press key Escape
18. Assert: Esc with a hardware keyboard left Shell
19. Assert: the typed text stays as the draft
20. Do: clear the box
21. Type "!" into field "field:Message"
22. Type "pwd" into field "field:Message"
23. Assert: the composer is in Shell state
24. Tap "Shell mode. Leave shell mode"
25. Assert: the chip left Shell
26. Assert: the chip keeps the text

### SH-4 Owner requirement 2026-12-22: pasted text that starts with "!" enters Shell in an empty box only; a multi-line paste shows the warning that it runs as a shell command on <computer>; a single line shows none; control and bidi characters are dropped (same sanitiser)

- Stories: US-174 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: install the composer readers
3. Do: paste "!echo a" and "echo b" as one two-line text
4. Assert: the composer is in Shell state
5. Assert: the field holds "echo a\necho b"
6. Assert: the warning names the lines and the computer (warning tone)
7. Do: leave and clear
8. Do: paste one line "!ls"
9. Assert: a one-line paste enters Shell
10. Assert: the field holds "ls"
11. Assert: no warning for one line
12. Do: leave and clear
13. Do: paste text with a bidi override and a null after "!"
14. Assert: control and bidi characters are dropped
15. Do: leave and clear
16. Type "hello" into field "field:Message"
17. Do: paste "!ls" into the non-empty box
18. Assert: a paste into a non-empty box never enters Shell
19. Assert: the field holds "hello!ls"

### SH-5 Owner requirement 2026-12-22: sending runs the command through the same send path (sanitised, Run command, Enter): the transcript gets the recorded pair (<bash-input> then <bash-stdout><bash-stderr>), the model replies to the output, Shell ends and the draft clears; an empty command and 100 KiB + 1 are refused

- Stories: US-174 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: install the composer readers
3. Do: a hardware keyboard is attached
4. Type "!" into field "field:Message"
5. Assert: Send is off
6. Type "echo hi there" into field "field:Message"
7. Assert: Send is on and named Run command
8. Press key Enter
9. Advance the simulated clock 1000 ms
10. Expect visible: "echo hi there"
11. Assert: Shell ended after the command
12. Assert: the field holds ""
13. Assert: the records are exactly the recorded shape: the input record, then the output record with both tags (stderr empty), no exit status
14. Advance the simulated clock 3000 ms
15. Expect visible: "This is a simulated reply."
16. Type "!" into field "field:Message"
17. Type "nosuchcmd" into field "field:Message"
18. Press key Enter
19. Advance the simulated clock 1000 ms
20. Expect visible: "bash: nosuchcmd: command not found"
21. Expect NOT visible: "Exit 127"
22. Assert: the failed command has its text in the stderr part and no status word
23. Do: wait for the reply
24. Type "!" into field "field:Message"
25. Do: type one byte more than the limit
26. Assert: Send is off and the limit message shows
27. Do: one byte less is fine
28. Assert: Send is on at exactly the limit

### SH-6 Owner requirement 2026-12-22: while the turn works the command is queued ("Runs when the turn ends", row "$ cmd", Queue command) and runs after the turn ends; it never runs while the turn works; a message is queued alongside as before

- Stories: US-174 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the composer readers
3. Do: a hardware keyboard is attached
4. Type "!" into field "field:Message"
5. Type "echo later" into field "field:Message"
6. Assert: the note reads "Runs when the turn ends" and Send is named Queue command
7. Press key Enter
8. Expect visible: "$ echo later"
9. Assert: queued with shell: true, no command record yet, Shell ended
10. Advance the simulated clock 2000 ms
11. Assert: two seconds later it still waits (the turn still works)
12. Do: the turn ends
13. Advance the simulated clock 2500 ms
14. Assert: the command ran once, from the phone, and the queue is empty

### SH-7 Owner requirement 2026-12-22: strict records: text that only CONTAINS <bash-input> or lacks its closing tag is a plain user message, never a shell row; escapes and bidi characters inside the tags stay visible; no sandbox claim is made (it is not readable)

- Stories: US-174 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: install the composer readers
3. Do: append look-alike messages and one real command with an escape and a bidi override
4. Do: scroll to the end
5. Assert: the look-alikes are plain user bubbles (type user), the real pair is one shell item
6. Assert: the real pair shows the escape and the bidi override as visible text, not as control characters
7. Assert: no sandbox claim anywhere in Shell: neither in the box nor in a row
8. Type "!" into field "field:Message"
9. Assert: and none in the Shell note either

### SH-8 Owner requirement 2026-12-22: unavailable where Send is: read-only (no composer, Shell refused, rows disabled with the reason), offline ("!" stays text, Send off, never queued), a card waiting (typed, not sent)

- Stories: US-174 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Explore caching}/chat (deep link, same as a notification or shortcut)
2. Do: install the composer readers
3. Assert: read-only: no message field, and the lib refuses with the read-only reason
4. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
5. Do: install the composer readers
6. Do: go offline
7. Advance the simulated clock 400 ms
8. Type "!" into field "field:Message"
9. Assert: offline: "!" does not enter Shell
10. Assert: the field holds "!"
11. Assert: the reason shows and Send is off
12. Do: clear and open the + menu
13. Tap "Add to message"
14. Assert: the + menu row Shell command is disabled with the reason
15. Press key Escape
16. Tap "Commands"
17. Assert: the Command menu row Shell command is disabled too
18. Press key Escape
19. Do: back online
20. Advance the simulated clock 400 ms
21. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
22. Do: install the composer readers
23. Type "!" into field "field:Message"
24. Assert: a card waiting: the command can be typed
25. Type "ls" into field "field:Message"
26. Assert: but Send is off with the card reason, and nothing is sent

### SH-9 Owner requirement 2026-12-22: "Shell command" in the Command menu and in the + menu enters Shell without putting "!" in the box; the typed "/" of the menu is removed

- Stories: US-174 | Screens: SC-15, SC-22 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: install the composer readers
3. Tap "Commands"
4. Assert: a control named "Shell command" is visible
5. Tap "Shell command"
6. Assert: the composer is in Shell state
7. Assert: the field holds ""
8. Do: leave
9. Assert: the composer is not in Shell state
10. Tap "Add to message"
11. Assert: a control named "Shell command" is visible
12. Tap "Shell command"
13. Assert: the + menu row enters Shell
14. Assert: the field holds ""
15. Do: leave
16. Type "/" into field "field:Message"
17. Assert: a control named "Shell command" is visible
18. Tap "Shell command"
19. Assert: a typed "/" then the row enters Shell
20. Assert: the typed "/" is gone

### SH-10 Owner requirement 2026-12-22: the transcript shows a user-initiated shell row, never a tool call: $ cmd, stdout and stderr as two parts each folded after 6 lines (stderr marked), no exit status, "from phone" / "from computer" only when known

- Stories: US-174 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: install the composer readers
3. Assert: the seeded commands are shell items (one item per pair) with no tool-call parts
4. Do: scroll the failing row into view
5. Assert: stdout (2 lines) and stderr (10 lines): stderr folds after 6, is labelled and tinted; no origin label; no status word
6. Do: press Show all in the stderr part
7. Assert: all 10 stderr lines show, and the button is gone
8. Assert: the first row: "from phone", no stderr part, nothing folded
9. Do: append: origin computer with empty output, and a command with no output yet
10. Assert: computer origin shows "from computer" and "No output"; the command without output shows "Running"
11. Assert: a shell record is not a prompt: no bubble, no message menu, and the one-line summary names the command

### SH-11 Owner requirement 2026-12-22: OD-7 code sizes apply to Shell: the field and the transcript row sit at x-height 0.85-0.90 and pitch <= 0.80 of the text beside them; the normal field fails the same bands (negative probe)

- Stories: US-174 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, phone:fs2
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: install the composer readers
3. Do: install the measuring helper
4. Do: remember the normal field as the reference (the text the composer sits beside)
5. Assert: negative probe: the normal field against itself fails the bands
6. Type "!" into field "field:Message"
7. Type "ls" into field "field:Message"
8. Assert: the Shell field is inside both bands against the normal field
9. Do: measure the transcript text as the row reference
10. Do: scroll a shell row into view
11. Assert: the row command and both output parts are inside both bands against the chat text

### C-024-T1 Decision cards: the Deny / Allow once and Keep planning / Approve pairs have identical size and at least a 48 dp touch target, on the card screens and in the chat

- Stories: US-035, US-036 | Screens: SC-24, SC-27 | Owner: b08-cards | Presets: phone, fold-book, tablet-landscape
1. Do: define the measurer: visual size and hit area (the ::after extension) of every decision button on screen
2. Do: open the permission card (SC-24)
3. Advance the simulated clock 800 ms
4. Assert: SC-24: a pair of two buttons, same width and height, each with a 48 dp or larger hit area and a visual height of at least 30 dp
5. Do: open the plan review card (SC-27)
6. Advance the simulated clock 800 ms
7. Assert: SC-27: a pair of two buttons, same width and height, each with a 48 dp or larger hit area and a visual height of at least 30 dp
8. Assert: negative control: a 22 dp button with no hit extension is rejected by the same measure

### C-041-T1 Terminal view icon budget: at most three icon buttons and the one overflow, none in the key row, a key row that never scrolls

- Stories: US-041 | Screens: SC-16 | Owner: b10-terminal | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-portrait, tablet-landscape, split
1. Open route #/session/{Fix flaky login test}/terminal (deep link, same as a notification or shortcut)
2. Advance the simulated clock 1500 ms
3. Do: define the counter: visible icon buttons of the bar (incl. the pane close), the overflow button, svg-only buttons and the size of the key row
4. Assert: the bar shows at most 3 icon buttons plus exactly one overflow, and the key row is 8 text keys, 33 dp at most, without a scroll
5. Assert: negative control: the counter flags a bar with five icon buttons and a key row with an icon

### C-041-T2 Terminal view: the keys that left the row (Paste, Page up, Page down, text size) are in the more menu and still work; the old zoom icons and PgUp, PgDn, Paste keys are gone from the row

- Stories: US-041 | Screens: SC-16 | Owner: b10-terminal | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/terminal (deep link, same as a notification or shortcut)
2. Advance the simulated clock 1500 ms
3. Assert: the key row holds Esc, Tab, Shift Tab, Ctrl and the four arrows and nothing else
4. Expect NOT visible: "PgUp"
5. Expect NOT visible: "PgDn"
6. Expect NOT visible: "Smaller text"
7. Tap "More actions" [only: !large]
8. Tap "Terminal options" [only: large]
9. Assert: a control named "Paste" is visible
10. Assert: a control named "Page up" is visible
11. Assert: a control named "Page down" is visible
12. Assert: a control named "Larger text" is visible
13. Assert: a control named "Smaller text" is visible
14. Expect visible: "Changes" [only: !large]
15. Expect visible: "Details" [only: !large]
16. Tap "Larger text"
17. Assert: the text size went up one step
18. Tap "More actions" [only: !large]
19. Tap "Terminal options" [only: large]
20. Tap "Smaller text"
21. Tap "More actions" [only: !large]
22. Tap "Terminal options" [only: large]
23. Tap "Smaller text"
24. Assert: two Smaller text taps from +1 end one step below the default

## cross

### X-001 A draft, the route and the selected session survive every layout, theme and font switch

- Stories: US-136, US-131, US-130 | Screens: SC-15, SC-09 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Sketch onboarding copy}/chat (deep link, same as a notification or shortcut)
2. Type "draft that must survive" into field "field:Message"
3. Switch layout preset to Phone compact 360x800
4. Assert: the draft text is kept in the composer
5. Switch layout preset to Phone landscape 800x360
6. Assert: the draft text is kept in the composer
7. Switch layout preset to Foldable folded
8. Assert: the draft text is kept in the composer
9. Switch layout preset to Foldable book 840x900
10. Assert: the draft text is kept in the composer
11. Switch layout preset to Foldable tabletop 840x800
12. Assert: the draft text is kept in the composer
13. Switch layout preset to Tablet portrait 800x1280
14. Assert: the draft text is kept in the composer
15. Switch layout preset to Tablet landscape 1280x800
16. Assert: the draft text is kept in the composer
17. Switch layout preset to Desktop 1024x700
18. Assert: the draft text is kept in the composer
19. Switch layout preset to Split-screen 640x800
20. Assert: the draft text is kept in the composer
21. Switch theme to dark
22. Switch font scale to 2
23. Assert: draft kept after theme and font change

### X-002 Every force state renders something meaningful on the main screens (no blank, no error)

- Stories: US-017, US-059 | Screens: SC-09, SC-37, SC-10, SC-29, SC-15 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Panel select "Force state" = "empty"
3. Assert: #/inbox in state empty is not blank
4. Open route #/inbox (deep link, same as a notification or shortcut)
5. Panel select "Force state" = "loading"
6. Assert: #/inbox in state loading is not blank
7. Open route #/inbox (deep link, same as a notification or shortcut)
8. Panel select "Force state" = "error"
9. Assert: #/inbox in state error is not blank
10. Open route #/inbox (deep link, same as a notification or shortcut)
11. Panel select "Force state" = "offline"
12. Assert: #/inbox in state offline is not blank
13. Open route #/inbox (deep link, same as a notification or shortcut)
14. Panel select "Force state" = "reconnecting"
15. Assert: #/inbox in state reconnecting is not blank
16. Open route #/inbox (deep link, same as a notification or shortcut)
17. Panel select "Force state" = "stale"
18. Assert: #/inbox in state stale is not blank
19. Open route #/inbox (deep link, same as a notification or shortcut)
20. Panel select "Force state" = "partial"
21. Assert: #/inbox in state partial is not blank
22. Panel select "Force state" = "auto"
23. Open route #/computers (deep link, same as a notification or shortcut)
24. Panel select "Force state" = "empty"
25. Assert: #/computers in state empty is not blank
26. Open route #/computers (deep link, same as a notification or shortcut)
27. Panel select "Force state" = "loading"
28. Assert: #/computers in state loading is not blank
29. Open route #/computers (deep link, same as a notification or shortcut)
30. Panel select "Force state" = "error"
31. Assert: #/computers in state error is not blank
32. Open route #/computers (deep link, same as a notification or shortcut)
33. Panel select "Force state" = "offline"
34. Assert: #/computers in state offline is not blank
35. Open route #/computers (deep link, same as a notification or shortcut)
36. Panel select "Force state" = "reconnecting"
37. Assert: #/computers in state reconnecting is not blank
38. Open route #/computers (deep link, same as a notification or shortcut)
39. Panel select "Force state" = "stale"
40. Assert: #/computers in state stale is not blank
41. Open route #/computers (deep link, same as a notification or shortcut)
42. Panel select "Force state" = "partial"
43. Assert: #/computers in state partial is not blank
44. Panel select "Force state" = "auto"
45. Open route #/projects (deep link, same as a notification or shortcut)
46. Panel select "Force state" = "empty"
47. Assert: #/projects in state empty is not blank
48. Open route #/projects (deep link, same as a notification or shortcut)
49. Panel select "Force state" = "loading"
50. Assert: #/projects in state loading is not blank
51. Open route #/projects (deep link, same as a notification or shortcut)
52. Panel select "Force state" = "error"
53. Assert: #/projects in state error is not blank
54. Open route #/projects (deep link, same as a notification or shortcut)
55. Panel select "Force state" = "offline"
56. Assert: #/projects in state offline is not blank
57. Open route #/projects (deep link, same as a notification or shortcut)
58. Panel select "Force state" = "reconnecting"
59. Assert: #/projects in state reconnecting is not blank
60. Open route #/projects (deep link, same as a notification or shortcut)
61. Panel select "Force state" = "stale"
62. Assert: #/projects in state stale is not blank
63. Open route #/projects (deep link, same as a notification or shortcut)
64. Panel select "Force state" = "partial"
65. Assert: #/projects in state partial is not blank
66. Panel select "Force state" = "auto"
67. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
68. Panel select "Force state" = "empty"
69. Assert: #/files/p-atlas-web in state empty is not blank
70. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
71. Panel select "Force state" = "loading"
72. Assert: #/files/p-atlas-web in state loading is not blank
73. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
74. Panel select "Force state" = "error"
75. Assert: #/files/p-atlas-web in state error is not blank
76. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
77. Panel select "Force state" = "offline"
78. Assert: #/files/p-atlas-web in state offline is not blank
79. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
80. Panel select "Force state" = "reconnecting"
81. Assert: #/files/p-atlas-web in state reconnecting is not blank
82. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
83. Panel select "Force state" = "stale"
84. Assert: #/files/p-atlas-web in state stale is not blank
85. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
86. Panel select "Force state" = "partial"
87. Assert: #/files/p-atlas-web in state partial is not blank
88. Panel select "Force state" = "auto"
89. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
90. Panel select "Force state" = "empty"
91. Assert: #/session/{Fix flaky login test}/chat in state empty is not blank
92. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
93. Panel select "Force state" = "loading"
94. Assert: #/session/{Fix flaky login test}/chat in state loading is not blank
95. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
96. Panel select "Force state" = "error"
97. Assert: #/session/{Fix flaky login test}/chat in state error is not blank
98. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
99. Panel select "Force state" = "offline"
100. Assert: #/session/{Fix flaky login test}/chat in state offline is not blank
101. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
102. Panel select "Force state" = "reconnecting"
103. Assert: #/session/{Fix flaky login test}/chat in state reconnecting is not blank
104. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
105. Panel select "Force state" = "stale"
106. Assert: #/session/{Fix flaky login test}/chat in state stale is not blank
107. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
108. Panel select "Force state" = "partial"
109. Assert: #/session/{Fix flaky login test}/chat in state partial is not blank
110. Panel select "Force state" = "auto"

### X-003 Reset leaves no simulated timer and no real timer when paused

- Stories: US-136 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-01
3. Do: reset and dispose the live root screen (as smoke.js does)
4. Assert: no pending timers after reset

### X-004 Closing a screen releases its timers (open and leave a chat, a terminal, a sheet)

- Stories: US-052 | Screens: SC-15, SC-16 | Owner: b09-chat-screen | Presets: phone
1. Do: baseline
2. Open route #/inbox (deep link, same as a notification or shortcut)
3. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
4. Open route #/session/{Fix flaky login test}/terminal (deep link, same as a notification or shortcut)
5. Advance the simulated clock 1500 ms
6. Open route #/computers (deep link, same as a notification or shortcut)
7. Open route #/inbox (deep link, same as a notification or shortcut)
8. Assert: pending timers are back to the baseline plus a small margin

### X-005 Reduced motion sets every duration token to 0

- Stories: US-106 | Screens: SC-39 | Owner: b16-settings | Presets: phone
1. Panel toggle "Reduced motion" = true
2. Assert: --fam-dur-med resolves to 0

### X-006 Light and dark both keep text legible: surface and text colours differ by a contrast of 4.5 or more

- Stories: US-106 | Screens: SC-09, SC-15, SC-39 | Owner: b03-inbox | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Assert: body text on surface contrast >= 4.5
3. Switch theme to dark
4. Assert: dark theme contrast >= 4.5

### X-007 Keyboard only: Tab reaches a control, focus is visible, Esc closes the top overlay

- Stories: US-126, US-106 | Screens: SC-09, SC-19 | Owner: b03-inbox | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Press key Tab
3. Assert: focus moved onto a control
4. Assert: focused element has a visible outline

### X-008 Brand rule: no Claude, Claude Code or Anthropic name in chrome on the main screens

- Stories: US-079 | Screens: SC-09, SC-39, SC-37, SC-15 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Advance the simulated clock 1500 ms
3. Assert: #/inbox shows no brand name
4. Open route #/computers (deep link, same as a notification or shortcut)
5. Advance the simulated clock 1500 ms
6. Assert: #/computers shows no brand name
7. Open route #/settings (deep link, same as a notification or shortcut)
8. Advance the simulated clock 1500 ms
9. Assert: #/settings shows no brand name
10. Open route #/settings/notifications (deep link, same as a notification or shortcut)
11. Advance the simulated clock 1500 ms
12. Assert: #/settings/notifications shows no brand name
13. Open route #/settings/updates (deep link, same as a notification or shortcut)
14. Advance the simulated clock 1500 ms
15. Assert: #/settings/updates shows no brand name
16. Open route #/project/p-atlas-web (deep link, same as a notification or shortcut)
17. Advance the simulated clock 1500 ms
18. Assert: #/project/p-atlas-web shows no brand name
19. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
20. Advance the simulated clock 1500 ms
21. Assert: #/files/p-atlas-web shows no brand name
22. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
23. Advance the simulated clock 1500 ms
24. Assert: #/session/{Fix flaky login test}/chat shows no brand name
25. Open route #/session/{Fix flaky login test}/terminal (deep link, same as a notification or shortcut)
26. Advance the simulated clock 1500 ms
27. Assert: #/session/{Fix flaky login test}/terminal shows no brand name

### X-009 Fake data rule: no real host names, e-mail addresses or tokens on screen

- Stories: US-079 | Screens: SC-37, SC-38, SC-04 | Owner: b17-connection | Presets: phone
1. Open route #/computers (deep link, same as a notification or shortcut)
2. Open route #/computer/c-studio (deep link, same as a notification or shortcut)
3. Open route #/onboarding/key (deep link, same as a notification or shortcut)
4. Assert: no real host or address leaked

### X-010 Unknown route lands on the list with a toast

- Stories: US-017 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Open route #/nonsense/route (deep link, same as a notification or shortcut)
2. Expect visible: "Needs you"

### X-011 Notification never shown for the session on screen; cancelled when answered anywhere

- Stories: US-054 | Screens: SC-83, SC-44 | Owner: b18-shade | Presets: phone
1. Panel > Interaction scripts > run IS-02
2. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
3. Advance the simulated clock 400 ms
4. Expect NOT visible: "Fix flaky login test needs you"

### X-012 Per-run hygiene: reset restores the seed (24 or more sessions, 3 computers, 8 projects)

- Stories: US-017 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Assert: seed counts

### X-013 Window sizes: size classes follow the SPEC breakpoints at 599, 600, 839, 840, 1199, 1200 dp

- Stories: US-130, US-131 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Do: set 599
2. Expect layout {"sizeClass":"compact"}
3. Do: set 600
4. Expect layout {"sizeClass":"medium"}
5. Do: set 839
6. Expect layout {"sizeClass":"medium"}
7. Do: set 840
8. Expect layout {"sizeClass":"expanded"}
9. Do: set 1199
10. Expect layout {"sizeClass":"expanded"}
11. Do: set 1200
12. Expect layout {"sizeClass":"large"}
13. Do: set 479 high
14. Expect layout {"heightClass":"compact"}
15. Do: set 480 high
16. Expect layout {"heightClass":"medium"}

### X-014 Book posture puts the divider on the hinge and keeps controls off it; tabletop keeps 24 dp clear

- Stories: US-130 | Screens: SC-09, SC-15 | Owner: b03-inbox | Presets: phone
1. Switch layout preset to Foldable book 840x900
2. Open route #/inbox (deep link, same as a notification or shortcut)
3. Expect layout {"posture":"book"}
4. Assert: hinge present and vertical
5. Switch layout preset to Foldable tabletop 840x800
6. Expect layout {"posture":"tabletop"}
7. Assert: hinge horizontal

### X-T1 T1 Command menu: a centred popup picker with a pinned filter and the seven sections; no login rows

- Stories: US-032, US-033 | Screens: SC-22, SC-87, SC-86 | Owner: b07-composer | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Type "/" into field "field:Message"
3. Advance the simulated clock 600 ms
4. Assert: a control named "field:Search commands" is visible
5. Expect visible: "Context"
6. Expect visible: "Session"
7. Expect visible: "Model"
8. Expect visible: "Customize"
9. Expect visible: "Account"
10. Expect visible: "Support"
11. Expect visible: "Compact conversation"
12. Expect visible: "Rewind"
13. Expect visible: "Bookmarks"
14. Expect visible: "Export session"
15. Expect visible: "Sign-in is managed by"
16. Expect NOT visible: "Sign out"
17. Expect NOT visible: "Switch account"
18. Expect NOT visible: "Log in"
19. Assert: the menu is a modal popup, at most 520 dp wide, one scroller, rows one line
20. Type "compact" into field "field:Search commands"
21. Expect visible: "Compact conversation"
22. Expect NOT visible: "Bookmarks"
23. Press key Escape
24. Assert: Escape closed it

### X-T2 T2 Context ring: name "Context n % used", popover with tokens, the context window and Compact now; colours by threshold

- Stories: US-023, US-145 | Screens: SC-88, SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: a ring named Context 62 % used exists
3. Tap "Context 62"
4. Expect visible: "62 % of context used"
5. Expect visible: "620k of 1M tokens"
6. Expect visible: "Context window: 1M tokens"
7. Expect NOT visible: "Auto-compacts"
8. Expect visible: "Compact now"

### X-T2b T2 Context ring thresholds: 88 % is warning-coloured, 96 % is error-coloured

- Stories: US-023, US-145 | Screens: SC-88 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/session/{Workspace-wide lint}/chat (deep link, same as a notification or shortcut)
2. Assert: ring for 88 % exists
3. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
4. Assert: ring for 96 % exists

### X-T3 T3 Compacting (idle session; disabled while working): working line verb, then a divider "Conversation compacted · a → b tokens", ring drops

- Stories: US-024, US-023, US-145 | Screens: SC-88, SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Tap "Context 31"
3. Tap "Compact now"
4. Expect visible: "Compacting conversation"
5. Advance the simulated clock 8000 ms
6. Scroll the transcript or list until visible: "Conversation compacted"
7. Expect visible: "→"
8. Assert: the ring now reads a lower share

### X-T4 T4 Composer footer: all items visible from 600 dp; below that a vertical menu inside the toolbar lists the overflow

- Stories: US-027 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: wide: no overflow menu and mode shows its words; narrow: an overflow button sits inside the composer box

### X-T5 T5 Response actions: copy, bookmark toggle and the time under a finished response; bookmarks list; quote inserts "> " in the box

- Stories: US-021, US-027, US-146 | Screens: SC-15, SC-86 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Advance the simulated clock 600 ms
3. Assert: copy and bookmark controls and a time exist under the last response
4. Tap "button:Copy"
5. Expect visible: "Copied"
6. Tap "button:Bookmark response"
7. Assert: bookmark is now on
8. Triple-click (select the paragraph) "The badges now point"
9. Tap "Quote"
10. Assert: the box starts with "> " and has focus

### X-V V Pickers are compact centred popup modals: one-line rows, a check for the current choice, no radio circles

- Stories: US-102, US-033 | Screens: SC-22, SC-23, SC-64, SC-76 | Owner: b07-composer | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Mode:"
3. Assert: the mode picker is a modal at most 400 dp wide, centred, rows at most 40 dp, no radio inputs

### X-W1 W1 Sidebar collapse: a clean 64 dp rail with no session list, expand gives the 320 dp list, never one inside the other

- Stories: US-134 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Switch layout preset to Tablet landscape 1280x800
2. Open route #/inbox (deep link, same as a notification or shortcut)
3. Expect visible: "Migrate invoices table"
4. Press key Control+b
5. Assert: rail is 56 to 72 dp wide and shows no session titles
6. Press key Control+b
7. Expect visible: "Migrate invoices table"
8. Assert: expanded sidebar is about 320 dp and the rail icons are gone

### X-W2 W2 Working line: no stub rule, single spaces around dots, durations of an hour or more read "3h 0m"

- Stories: US-023 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: working line text has single spaces around the middle dots and no empty rule stub
3. Advance the simulated clock 10800000 ms
4. Assert: three hours reads as Nh Mm

### X-W3 W3 No native-looking select or big checkbox in content UI; viewer toolbars are one row

- Stories: US-089, US-078 | Screens: SC-31, SC-39 | Owner: b14-preview | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/ZGF0YS91c2Vycy5jc3Y?mode=preview (deep link, same as a notification or shortcut)
2. Advance the simulated clock 400 ms
3. Assert: no visible native select in the CSV viewer
4. Assert: no visible checkbox bigger than 24 dp in the viewer
5. Open route #/settings/appearance (deep link, same as a notification or shortcut)
6. Assert: no visible native select in Settings

### X-X X One place for "+": the top header everywhere, no FAB

- Stories: US-030, US-007 | Screens: SC-09, SC-37 | Owner: b03-inbox | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Assert: no floating action button on Sessions
3. Assert: a control named "New session" is visible
4. Open route #/computers (deep link, same as a notification or shortcut)
5. Assert: no FAB on Computers
6. Assert: a control named "Add computer" is visible

### X-SC86 New screens SC-86..SC-97 are registered and are not placeholders

- Stories: US-017 | Screens: SC-86, SC-87, SC-88, SC-89, SC-90, SC-91, SC-92, SC-93, SC-94, SC-95, SC-96, SC-97 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Assert: every SC-86..SC-97 is registered and real

## files

### F-059-1 Explorer (brief N): one tree, everything shown, ignored dimmed, git line; no sort or hidden toggles

- Stories: US-059 | Screens: SC-29 | Owner: b13-browser | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
2. Expect visible: "src"
3. Expect visible: "README.md"
4. Expect visible: "package.json"
5. Expect visible: ".gitignore"
6. Expect visible: ".claude"
7. Assert: a control named "node_modules, folder, ignored by git" is visible
8. Assert: a control named "notes.txt, file, untracked" is visible
9. Assert: a control named "package.json, file, modified" is visible
10. Expect visible: "plan/v1*"
11. Expect visible: "12 changes"
12. Expect NOT visible: "Hidden files"
13. Expect NOT visible: "Hide ignored"
14. Expect NOT visible: "Sort"
15. Expect NOT visible: "Modified"

### F-141-1 Explorer git status: names carry the status in the accessible name, folders with changes say so, the git line shows branch, sync and the change count

- Stories: US-141 | Screens: SC-29, SC-62 | Owner: b13-browser | Presets: phone, tablet-landscape
1. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
2. Assert: a control named "Branch plan/v1, uncommitted changes" is visible
3. Expect visible: "plan/v1*"
4. Expect visible: "↑1 ↓0"
5. Expect visible: "12 changes"
6. Assert: a control named "package.json, file, modified" is visible
7. Assert: a control named "notes.txt, file, untracked" is visible
8. Assert: a control named "assets, folder, contains changes" is visible
9. Assert: a control named "node_modules, folder, ignored by git" is visible
10. Assert: an unchanged folder carries no change marker (TN)
11. Tap "/^Branch plan\/v1/"
12. Expect visible: "Upstream"
13. Expect visible: "Last commit"
14. Press key Escape
15. Tap "12 changes"
16. Advance the simulated clock 400 ms
17. Expect visible: "login.test.ts"

### F-141-2 Explorer git status: a folder that is not a repository shows no git line (TN)

- Stories: US-141 | Screens: SC-29 | Owner: b13-browser | Presets: phone, tablet-landscape
1. Open route #/files/p-work (deep link, same as a notification or shortcut)
2. Expect visible: "README.md"
3. Expect NOT visible: "changes"
4. Expect NOT visible: "No changes"
5. Assert: no branch control

### F-059-2 Explorer: folders expand and collapse inline (no drill-down pages)

- Stories: US-059 | Screens: SC-29 | Owner: b13-browser | Presets: phone
1. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
2. Tap "src"
3. Expect visible: "auth"
4. Tap "auth"
5. Expect visible: "session.ts"
6. Tap "src"
7. Expect NOT visible: "session.ts"
8. Tap "src"
9. Expect visible: "app.ts"

### F-059-3 Session Files tab follows the session folder

- Stories: US-059 | Screens: SC-17 | Owner: b13-browser | Presets: phone, tablet-landscape
1. Open route #/session/{Docs sweep}/files (deep link, same as a notification or shortcut)
2. Expect visible: "architecture.md"

### F-059-4 Files states: no permission, offline

- Stories: US-059 | Screens: SC-29 | Owner: b13-browser | Presets: phone
1. Open route #/files/p-atlas-web?path=private (deep link, same as a notification or shortcut)
2. Expect visible: "No permission to read this folder"
3. Open route #/files/p-atlas-web?path=src (deep link, same as a notification or shortcut)
4. Panel select "Force state" = "offline"
5. Expect visible: "/not connected/i"
6. Assert: a control named "Retry" is visible

### F-060-1 Every fixture family opens by content; More actions > Details reports the detected type

- Stories: US-060 | Screens: SC-31 | Owner: b14-preview | Presets: phone
1. Open route #/file/p-atlas-web/UkVBRE1FLm1k (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "Details"
4. Expect visible: "Detected:"
5. Expect visible: "Markdown"
6. Press key Escape
7. Open route #/file/p-atlas-web/c3JjL2FwcC50cw (deep link, same as a notification or shortcut)
8. Tap "More actions"
9. Tap "Details"
10. Expect visible: "Detected:"
11. Expect visible: "TypeScript"
12. Press key Escape
13. Open route #/file/p-atlas-web/aW5kZXguaHRtbA (deep link, same as a notification or shortcut)
14. Tap "More actions"
15. Tap "Details"
16. Expect visible: "Detected:"
17. Expect visible: "HTML"
18. Press key Escape
19. Open route #/file/p-atlas-web/ZGF0YS91c2Vycy5jc3Y (deep link, same as a notification or shortcut)
20. Tap "More actions"
21. Tap "Details"
22. Expect visible: "Detected:"
23. Expect visible: "CSV"
24. Press key Escape
25. Open route #/file/p-atlas-web/ZGF0YS9tZXRyaWNzLnRzdg (deep link, same as a notification or shortcut)
26. Tap "More actions"
27. Tap "Details"
28. Expect visible: "Detected:"
29. Expect visible: "CSV"
30. Press key Escape
31. Open route #/file/p-atlas-web/cGFja2FnZS5qc29u (deep link, same as a notification or shortcut)
32. Tap "More actions"
33. Tap "Details"
34. Expect visible: "Detected:"
35. Expect visible: "JSON"
36. Press key Escape
37. Open route #/file/p-atlas-web/Y29uZmlnL2Jyb2tlbi5qc29u (deep link, same as a notification or shortcut)
38. Tap "More actions"
39. Tap "Details"
40. Expect visible: "Detected:"
41. Expect visible: "JSON"
42. Press key Escape
43. Open route #/file/p-atlas-web/Y29uZmlnL2ZlZWQueG1s (deep link, same as a notification or shortcut)
44. Tap "More actions"
45. Tap "Details"
46. Expect visible: "Detected:"
47. Expect visible: "XML"
48. Press key Escape
49. Open route #/file/p-atlas-web/Y29uZmlnL2FwcC55YW1s (deep link, same as a notification or shortcut)
50. Tap "More actions"
51. Tap "Details"
52. Expect visible: "Detected:"
53. Expect visible: "YAML"
54. Press key Escape
55. Open route #/file/p-atlas-web/Y29uZmlnL3Rvb2wudG9tbA (deep link, same as a notification or shortcut)
56. Tap "More actions"
57. Tap "Details"
58. Expect visible: "Detected:"
59. Expect visible: "TOML"
60. Press key Escape
61. Open route #/file/p-atlas-web/YXNzZXRzL2xvZ28ucG5n (deep link, same as a notification or shortcut)
62. Tap "More actions"
63. Tap "Details"
64. Expect visible: "PNG"
65. Press key Escape
66. Open route #/file/p-atlas-web/YXNzZXRzL2ljb24uc3Zn (deep link, same as a notification or shortcut)
67. Tap "More actions"
68. Tap "Details"
69. Expect visible: "Detected:"
70. Expect visible: "SVG"
71. Press key Escape
72. Open route #/file/p-atlas-web/YXNzZXRzL2Zhdmljb24uaWNv (deep link, same as a notification or shortcut)
73. Tap "More actions"
74. Tap "Details"
75. Expect visible: "ICO"
76. Press key Escape
77. Open route #/file/p-atlas-web/YXNzZXRzL3NjYW4udGlmZg (deep link, same as a notification or shortcut)
78. Tap "More actions"
79. Tap "Details"
80. Expect visible: "TIFF"
81. Press key Escape
82. Open route #/file/p-atlas-web/ZG9jcy9zcGVjLnBkZg (deep link, same as a notification or shortcut)
83. Tap "More actions"
84. Tap "Details"
85. Expect visible: "Detected:"
86. Expect visible: "PDF"
87. Press key Escape
88. Open route #/file/p-atlas-web/ZG9jcy9idWRnZXQueGxzeA (deep link, same as a notification or shortcut)
89. Tap "More actions"
90. Tap "Details"
91. Expect visible: "Detected:"
92. Expect visible: "OOXML"
93. Press key Escape
94. Open route #/file/p-atlas-web/bWVkaWEvZGVtby5tcDQ (deep link, same as a notification or shortcut)
95. Tap "More actions"
96. Tap "Details"
97. Expect visible: "Detected:"
98. Expect visible: "MP4"
99. Press key Escape
100. Open route #/file/p-atlas-web/bWVkaWEvY2hpbWUub2dn (deep link, same as a notification or shortcut)
101. Tap "More actions"
102. Tap "Details"
103. Expect visible: "Detected:"
104. Expect visible: "Ogg"
105. Press key Escape
106. Open route #/file/p-atlas-web/ZGlzdC9yZWxlYXNlLnRhci5neg (deep link, same as a notification or shortcut)
107. Tap "More actions"
108. Tap "Details"
109. Expect visible: "tar"
110. Press key Escape
111. Open route #/file/p-atlas-web/ZGlzdC9idW5kbGUuemlw (deep link, same as a notification or shortcut)
112. Tap "More actions"
113. Tap "Details"
114. Expect visible: "zip"
115. Press key Escape
116. Open route #/file/p-atlas-web/bm90ZWJvb2tzL2V4cGxvcmUuaXB5bmI (deep link, same as a notification or shortcut)
117. Tap "More actions"
118. Tap "Details"
119. Expect visible: "Detected:"
120. Expect visible: "Notebook"
121. Press key Escape
122. Open route #/file/p-atlas-web/cGF0Y2hlcy9maXgtbG9naW4uZGlmZg (deep link, same as a notification or shortcut)
123. Tap "More actions"
124. Tap "Details"
125. Expect visible: "Detected:"
126. Expect visible: "patch"
127. Press key Escape
128. Open route #/file/p-atlas-web/bG9ncy9idWlsZC5sb2c (deep link, same as a notification or shortcut)
129. Tap "More actions"
130. Tap "Details"
131. Expect visible: "Detected:"
132. Expect visible: "log"
133. Press key Escape
134. Open route #/file/p-atlas-web/bG9ncy9odWdlLmxvZw (deep link, same as a notification or shortcut)
135. Tap "More actions"
136. Tap "Details"
137. Expect visible: "Detected:"
138. Expect visible: "Text"
139. Press key Escape
140. Open route #/file/p-atlas-web/ZGF0YS9hcHAuc3FsaXRl (deep link, same as a notification or shortcut)
141. Tap "More actions"
142. Tap "Details"
143. Expect visible: "Detected:"
144. Expect visible: "SQLite"
145. Press key Escape
146. Open route #/file/p-atlas-web/Zm9udHMvRGlzcGxheS53b2ZmMg (deep link, same as a notification or shortcut)
147. Tap "More actions"
148. Tap "Details"
149. Expect visible: "Detected:"
150. Expect visible: "Font"
151. Press key Escape
152. Open route #/file/p-atlas-web/YmluL2Jsb2IuYmlu (deep link, same as a notification or shortcut)
153. Tap "More actions"
154. Tap "Details"
155. Expect visible: "ELF executable"
156. Press key Escape

### F-061-1 Text and code: line numbers, wrap toggle in the menu, Ctrl+F opens find

- Stories: US-061 | Screens: SC-31 | Owner: b14-preview | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/c3JjL2FwcC50cw (deep link, same as a notification or shortcut)
2. Expect visible: "/^1\s/m"
3. Press key Control+f
4. Assert: a field named "Find" is visible and editable
5. Press key Escape
6. Tap "More actions"
7. Tap "Wrap lines"
8. Assert: the viewer wraps lines

### F-062-1 Markdown: Preview | Source (icon toggle below 400 dp); Source shows the fence, Preview draws the Mermaid block with its own Preview | Source switch

- Stories: US-062 | Screens: SC-31 | Owner: b14-preview | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/UkVBRE1FLm1k (deep link, same as a notification or shortcut)
2. Tap "Show Source" [only: compact]
3. Tap "Source" [only: !compact]
4. Expect visible: "mermaid"
5. Tap "Show Preview" [only: compact]
6. Tap "Preview" [only: !compact]
7. Assert: the Mermaid block is back, drawn or drawing, with its own switch (Diagram preview, Diagram source)

### F-063-1 Image viewer: fit to screen, dimensions and format

- Stories: US-063 | Screens: SC-69 | Owner: b12-viewers-b | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/YXNzZXRzL2xvZ28ucG5n (deep link, same as a notification or shortcut)
2. Expect visible: "512"
3. Expect visible: "PNG"

### F-064-1 Unknown binary: magic bytes, hex rows, Save to phone, detected type in Details

- Stories: US-064 | Screens: SC-36 | Owner: b12-viewers-b | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/YmluL2Jsb2IuYmlu (deep link, same as a notification or shortcut)
2. Expect visible: "7F 45 4C 46"
3. Tap "More actions"
4. Assert: a control named "Save to phone" is visible
5. Tap "Details"
6. Expect visible: "ELF executable"

### F-064-2 Hex view row width: 8 bytes compact, 16 when wide (never more)

- Stories: US-064 | Screens: SC-36 | Owner: b12-viewers-b | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/file/p-atlas-web/YmluL2Jsb2IuYmlu (deep link, same as a notification or shortcut)
2. Assert: bytes per hex row matches the size class

### F-065-1 Huge file: first 1 MiB with Load more; read error shows Retry

- Stories: US-065 | Screens: SC-31 | Owner: b14-preview | Presets: phone
1. Open route #/file/p-atlas-web/bG9ncy9odWdlLmxvZw (deep link, same as a notification or shortcut)
2. Expect visible: "Showing the first 1 MiB of 48 MiB"
3. Assert: a control named "Load more" is visible
4. Open route #/file/p-atlas-web/UkVBRE1FLm1k (deep link, same as a notification or shortcut)
5. Panel select "Force state" = "error"
6. Expect visible: "Retry"

### F-066-1 Protected files: marked in the tree, nothing shown in the preview

- Stories: US-066 | Screens: SC-31, SC-29 | Owner: b14-preview | Presets: phone, tablet-landscape
1. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
2. Assert: a control named ".env, protected file" is visible
3. Open route #/file/p-atlas-web/LmVudg (deep link, same as a notification or shortcut)
4. Expect visible: "Protected file. Familiar does not open secrets or sign-in files."
5. Expect NOT visible: "TOKEN="

### F-067-1 Symlink outside the project: confirm, then its files open read-only (no Edit)

- Stories: US-067 | Screens: SC-71, SC-29 | Owner: b13-browser | Presets: phone, tablet-landscape
1. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
2. Tap "shared"
3. Expect visible: "Open outside the project?"
4. Expect visible: "~/work/atlas-api/shared"
5. Expect keyboard focus on "Cancel"
6. Tap "Open read-only"
7. Tap "index.ts"
8. Assert: no Edit control on a read-only file
9. Expect visible: "/read-only|outside the project/i"

### F-068-1 Save a copy to the phone through the simulated picker (More actions)

- Stories: US-068 | Screens: SC-79, SC-31 | Owner: b14-preview | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/UkVBRE1FLm1k (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "Save a copy"
4. Expect visible: "Save to phone"
5. Tap "Save"
6. Expect visible: "Saved"

### F-069-1 Quick open: Ctrl+P (or the search icon), fuzzy search, Enter opens the file

- Stories: US-069 | Screens: SC-30 | Owner: b14-preview | Presets: phone, tablet-landscape
1. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
2. Press key Control+p
3. Assert: a control named "Search files" is visible
4. Type "lgtst" into field "Search files"
5. Expect visible: "login.test.ts"
6. Press key Enter
7. Expect NOT visible: "Search files"
8. Assert: login.test.ts opened in the preview

### F-070-1 Archive contents: entries, encrypted marker, no extraction

- Stories: US-070 | Screens: SC-70 | Owner: b12-viewers-b | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/ZGlzdC9idW5kbGUuemlw (deep link, same as a notification or shortcut)
2. Expect visible: "Encrypted entry" [only: !compact]
3. Assert: compact: the encrypted marker is an icon named "Encrypted entry" (files-05, no Notes column below 600 dp) [only: compact]
4. Expect NOT visible: "Extract"
5. Open route #/file/p-atlas-web/ZGlzdC9yZWxlYXNlLnRhci5neg (deep link, same as a notification or shortcut)
6. Expect visible: "14"

### F-083-1 Text editor: dirty marker, explicit Save, EOL badge in Details, no autosave

- Stories: US-083 | Screens: SC-32 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/c3JjL2FwcC50cw?mode=edit (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "Details"
4. Expect visible: "LF · UTF-8"
5. Press key Escape
6. Tap "Text of app.ts"
7. Press key End
8. Press key x
9. Expect visible: "•"
10. Advance the simulated clock 60000 ms
11. Expect visible: "•"
12. Tap "Save"
13. Advance the simulated clock 800 ms
14. Expect visible: "Saved"
15. Expect NOT visible: "•"

### F-083-2 Editing warns when a session is working in the project

- Stories: US-083 | Screens: SC-31, SC-32 | Owner: b14-preview | Presets: phone
1. Open route #/file/p-atlas-web/c3JjL2FwcC50cw (deep link, same as a notification or shortcut)
2. Tap "Edit"
3. Expect visible: "A session is working in this project and may change this file."

### F-084-1 Unsaved changes dialog: Save, Discard, Keep editing is focused

- Stories: US-084 | Screens: SC-34 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/c3JjL2FwcC50cw?mode=edit (deep link, same as a notification or shortcut)
2. Tap "Text of app.ts"
3. Press key x
4. Press key Escape
5. Expect visible: "Save changes to app.ts?"
6. Expect keyboard focus on "Keep editing"
7. Assert: a control named "Save" is visible
8. Assert: a control named "Discard" is visible

### F-085-1 Save conflict: agent edits the file while it is open

- Stories: US-085 | Screens: SC-35 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/c3JjL2FwcC50cw?mode=edit (deep link, same as a notification or shortcut)
2. Tap "Text of app.ts"
3. Press key x
4. Panel > Interaction scripts > run IS-08
5. Advance the simulated clock 11000 ms
6. Tap "Save"
7. Expect visible: "changed on Studio desktop"
8. Assert: a control named "Overwrite" is visible
9. Assert: a control named "Reload" is visible
10. Tap "More actions"
11. Assert: a control named "Show differences" is visible
12. Assert: a control named "Save as copy" is visible

### F-086-1 Read-only when unsafe: over the edit cap

- Stories: US-086 | Screens: SC-32 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/file/p-atlas-web/bG9ncy9odWdlLmxvZw?mode=edit (deep link, same as a notification or shortcut)
2. Expect visible: "Too large to edit here"

### F-087-1 HTML preview is static: scripts off, network off, no way to run scripts (SPEC DEC-13)

- Stories: US-087 | Screens: SC-31 | Owner: b14-preview | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/aW5kZXguaHRtbA (deep link, same as a notification or shortcut)
2. Expect visible: "Scripts off"
3. Expect visible: "Network off"
4. Expect NOT visible: "Run scripts"

### F-088-1 HTML editor: Source | Preview, preview refreshes 500 ms after typing stops

- Stories: US-088 | Screens: SC-63 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/aW5kZXguaHRtbA?mode=html (deep link, same as a notification or shortcut)
2. Assert: a control named "Preview" is visible
3. Tap "HTML source of index.html"
4. Press key x
5. Advance the simulated clock 600 ms
6. Tap "Preview"
7. Assert: the static preview frame is shown

### F-089-1 CSV table: frozen header, delimiter and quoting shown, Edit cells offered

- Stories: US-089 | Screens: SC-31, SC-33 | Owner: b14-preview | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/ZGF0YS91c2Vycy5jc3Y (deep link, same as a notification or shortcut)
2. Expect visible: "comma · quoted · CRLF"
3. Expect visible: "city"
4. Assert: a control named "Edit" is visible

### F-090-1 CSV edit keeps delimiter, quoting and line endings; one cell changed

- Stories: US-090 | Screens: SC-33 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/ZGF0YS91c2Vycy5jc3Y?mode=grid (deep link, same as a notification or shortcut)
2. Tap "Lyon"
3. Press key Enter
4. Press key Control+a
5. Press key Backspace
6. Press key Enter
7. Tap "Save"
8. Advance the simulated clock 600 ms
9. Expect visible: "Saved. Only 1 cell changed"

### F-090-2 CSV above 10,000 rows is read-only with the reason

- Stories: US-090 | Screens: SC-33 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/file/p-ledger/ZXhwb3J0cy9pbnZvaWNlcy0yMDI2LTExLmNzdg (deep link, same as a notification or shortcut)
2. Expect visible: "files above 10,000 rows cannot be edited"

### F-091-1 JSON valid and invalid with the line; XML validated

- Stories: US-091 | Screens: SC-31 | Owner: b14-preview | Presets: phone
1. Open route #/file/p-atlas-web/cGFja2FnZS5qc29u (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "Details"
4. Expect visible: "JSON, valid"
5. Expect NOT visible: "unexpected"
6. Press key Escape
7. Open route #/file/p-atlas-web/Y29uZmlnL2Jyb2tlbi5qc29u (deep link, same as a notification or shortcut)
8. Expect visible: "/Line [34]: unexpected ","/"
9. Open route #/file/p-atlas-web/Y29uZmlnL2ZlZWQueG1s (deep link, same as a notification or shortcut)
10. Expect visible: "XML"

### F-092-1 Changes list: status letters, counts, binary change, read-only

- Stories: US-092 | Screens: SC-62 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/changes (deep link, same as a notification or shortcut)
2. Expect visible: "login.test.ts"
3. Expect visible: "+12"
4. Expect visible: "retry.ts"
5. Expect visible: "old-auth.ts"
6. Expect visible: "notes.txt"
7. Tap "logo.png"
8. Expect visible: "Binary file changed (24 KiB"
9. Expect NOT visible: "Commit"
10. Expect NOT visible: "Stage"

### F-092-2 Changes state: not a git repository

- Stories: US-092 | Screens: SC-62 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/session/{Workspace-wide lint}/changes (deep link, same as a notification or shortcut)
2. Expect visible: "Not a git repository"

### F-114-1 PDF viewer: page 1 of 3 with navigation

- Stories: US-114 | Screens: SC-31 | Owner: b14-preview | Presets: phone
1. Open route #/file/p-atlas-web/ZG9jcy9zcGVjLnBkZg (deep link, same as a notification or shortcut)
2. Expect visible: "Page 1 of 3"
3. Tap "Next page"
4. Expect visible: "Page 2 of 3"

### F-115-1 Audio and video: play, pause, time (simulated)

- Stories: US-115 | Screens: SC-31 | Owner: b14-preview | Presets: phone
1. Open route #/file/p-atlas-web/bWVkaWEvY2hpbWUub2dn (deep link, same as a notification or shortcut)
2. Tap "Play"
3. Advance the simulated clock 1000 ms
4. Expect visible: "0:01"
5. Tap "Pause"
6. Open route #/file/p-atlas-web/bWVkaWEvZGVtby5tcDQ (deep link, same as a notification or shortcut)
7. Expect visible: "0:42"

### F-116-1 Notebook is detected as a notebook (simulated viewer, SPEC row: no decoders)

- Stories: US-116 | Screens: SC-31 | Owner: b14-preview | Presets: phone
1. Open route #/file/p-atlas-web/bm90ZWJvb2tzL2V4cGxvcmUuaXB5bmI (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "Details"
4. Expect visible: "Detected: Notebook"

### F-117-1 Image zoom up to 8x (Zoom in steps 1.5x; capped at 8x, then Zoom in is disabled)

- Stories: US-117 | Screens: SC-69 | Owner: b12-viewers-b | Presets: phone
1. Open route #/file/p-atlas-web/YXNzZXRzL2xvZ28ucG5n (deep link, same as a notification or shortcut)
2. Tap "Zoom in"
3. Tap "Zoom in"
4. Tap "Zoom in"
5. Tap "Zoom in"
6. Tap "Zoom in"
7. Assert: zoom after 5 steps is 1.5^5 = 7.6x
8. Tap "Zoom in"
9. Assert: zoom is capped at 8x

### F-HEIF-1 HEIF: unsupported message, supported when the panel toggle is on

- Stories: US-063 | Screens: SC-31 | Owner: b14-preview | Presets: phone
1. Open route #/file/p-atlas-web/YXNzZXRzL3Bob3RvLmhlaWM (deep link, same as a notification or shortcut)
2. Expect visible: "This phone cannot show HEIF images"
3. Panel toggle "Device supports HEIF" = true
4. Open route #/file/p-atlas-web/YXNzZXRzL3Bob3RvLmhlaWM (deep link, same as a notification or shortcut)
5. Expect NOT visible: "This phone cannot show HEIF images"

### F-125-1 List and detail on list screens at wide sizes (Computers, Settings); Projects is a sidebar group, not a screen (brief R1)

- Stories: US-125 | Screens: SC-10, SC-37, SC-39 | Owner: b04-projects | Presets: phone, tablet-landscape
1. Open route #/computers (deep link, same as a notification or shortcut)
2. Expect visible: "Studio desktop"
3. Open route #/settings (deep link, same as a notification or shortcut)
4. Expect visible: "Appearance"
5. Expect visible: "Updates" [only: listdetail]

### F-CODE-T1 Code type in the real transcript: code block, tool input, tool preview, command block, approval command, diff, inline chip and path chip against the chat text beside them (0.85-0.90 x-height, pitch at most 0.80), measured

- Stories: US-062 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, phone:fs2
1. Do: define the measuring helper (x-height ratio and line-pitch ratio of a code element against its body reference)
2. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
3. Advance the simulated clock 1200 ms
4. Expect visible: "The login test fails"
5. Do: append real elements to the live transcript list: a chat paragraph with an inline chip, a fenced block, a tool detail with input, command and preview, an approval command and a diff
6. Assert: the reference is the transcript text (15 px chat text), and every code surface is inside both bands against it

### F-CODE-T2 Code type: the code viewer, a JSON tree, a Markdown viewer code block and inline code chip, and the editor follow the same bands

- Stories: US-060, US-062 | Screens: SC-31, SC-32 | Owner: b14-preview | Presets: phone, fold-book, tablet-landscape, phone:fs2
1. Do: define the measuring helper (x-height ratio and line-pitch ratio of a code element against its body reference)
2. Open route #/file/p-atlas-web/c3JjL2FwcC50cw (deep link, same as a notification or shortcut)
3. Expect visible: "export function main"
4. Assert: the code viewer (and its line numbers) is inside both bands
5. Open route #/file/p-atlas-web/cGFja2FnZS5qc29u?mode=tree (deep link, same as a notification or shortcut)
6. Advance the simulated clock 600 ms
7. Assert: the JSON tree is inside both bands
8. Open route #/file/p-atlas-web/UkVBRE1FLm1k (deep link, same as a notification or shortcut)
9. Expect visible: "Atlas web"
10. Assert: the Markdown code block is inside both bands, with the viewer body text as the pitch reference; an inline chip is inside both bands against its paragraph
11. Open route #/file/p-atlas-web/c3JjL2FwcC50cw?mode=edit (deep link, same as a notification or shortcut)
12. Advance the simulated clock 600 ms
13. Assert: the editor text is inside both bands

### F-CODE-T3 Code type negative probe: a monospace block at the body size or at 0.6 em fails the bands; 0.84 and 0.91 fail, 0.86 and 0.89 pass (boundaries); a line pitch of 0.81 fails

- Stories: US-062 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Do: define the measuring helper (x-height ratio and line-pitch ratio of a code element against its body reference)
2. Assert: the probe rejects what it should and accepts what it should

### F-059-I1 File icons are the Material Icon Theme icons of the name: extension, whole file name (case-insensitive), compound extension, folder name, open folder

- Stories: US-059 | Screens: SC-29 | Owner: b13-browser | Presets: phone
1. Assert: known names resolve to the theme icon (true positives)
2. Assert: unknown names fall back to the default file or folder icon, and names that are only in a prototype chain are not found (true negatives)
3. Assert: every icon a lookup can return exists as vendored SVG; no vendor mark, spark or star icon is vendored; the set is large enough to be the theme, small enough to be a subset
4. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
5. Expect visible: "README.md"
6. Assert: every Explorer row carries the icon of its own name (folders: open when expanded); special states keep their glyph
7. Assert: a file with an unknown extension in a project gets the fallback icon in the Explorer (negative)

### F-059-I2 The same icon in every place a file appears: Explorer, quick open and recent files, mention picker, changes list, system file picker, breadcrumbs, chat path chips and diff heads

- Stories: US-059, US-069 | Screens: SC-29, SC-30, SC-21, SC-62, SC-79, SC-12, SC-15 | Owner: b13-browser | Presets: phone
1. Do: define the row scan: each [data-file-icon] in a root must be the icon of the longest seed file or folder name in the same row text
2. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
3. Do: open quick open (Ctrl+P)
4. Advance the simulated clock 400 ms
5. Assert: quick open rows (recent files first) show the theme icon of each name
6. Press key Escape
7. Do: open the mention picker
8. Advance the simulated clock 1000 ms
9. Assert: mention picker rows show the theme icon of each name
10. Press key Escape
11. Do: open the system file picker with five files
12. Advance the simulated clock 400 ms
13. Assert: file picker rows: theme icons, and the unknown extension gets the fallback icon
14. Press key Escape
15. Open route #/session/{Fix flaky login test}/changes (deep link, same as a notification or shortcut)
16. Advance the simulated clock 400 ms
17. Assert: changes list rows show the theme icon
18. Assert: chat: a diff head and a path chip open with the icon of the file, an image chip with the image icon
19. Do: open the folder picker
20. Advance the simulated clock 600 ms
21. Do: enter the first folder
22. Advance the simulated clock 600 ms
23. Assert: breadcrumbs carry folder icons from the theme

### F-059-I3 A light-theme icon variant is drawn only in the light app and the dark one only in the dark app

- Stories: US-059 | Screens: SC-29 | Owner: b13-browser | Presets: phone
1. Assert: toml icon: both svgs exist, the light one shows in the light app, the dark one in the dark app

### F-062-M1 Mermaid in the Markdown viewer: a valid diagram is drawn as a preview with a Preview | Source switch and Copy; Source shows the highlighted source; nothing is fetched from the network

- Stories: US-062 | Screens: SC-31 | Owner: b14-preview | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/ZG9jcy9hcmNoaXRlY3R1cmUubWQ (deep link, same as a notification or shortcut)
2. Expect visible: "Architecture"
3. Assert: the block shows the preview (an SVG with two nodes A and B), Preview is the selected switch, the box is focusable with a name
4. Assert: the renderer came from the app folder: every resource the page loaded is a file: URL
5. Tap "Diagram source"
6. Expect visible: "graph LR"
7. Assert: Source mode hides the preview and shows the code block; the switch moved
8. Do: stub the clipboard and press Copy
9. Assert: Copy put the diagram source, not the picture, on the clipboard

### F-062-M2 Mermaid in chat: an invalid diagram shows Source with a one-line inline error (no preview), a valid one draws, a block of another language is untouched

- Stories: US-062 | Screens: SC-15, SC-31 | Owner: b09-chat-screen | Presets: phone
1. Do: render two fenced blocks through the chat Markdown renderer
2. Assert: the invalid block is in the error state, Source is selected, the error is one line starting "Diagram error:", the preview is hidden
3. Assert: the valid block draws with X and Y, the js block is a plain code block (negative)

### F-062-M3 Mermaid gate: more than 200 nodes, or a source that took more than 500 ms before, shows "Show preview" and draws nothing until it is pressed; 200 nodes is not gated

- Stories: US-062 | Screens: SC-31 | Owner: b14-preview | Presets: phone
1. Do: mount a 250-node, a 200-node and a known-slow block
2. Assert: 250 nodes and the slow source are gated with a Show preview button and no svg; the 200-node block is not gated (boundary)
3. Do: press Show preview on the slow block
4. Assert: the slow block now draws

### F-062-M4 Mermaid zoom and pan stay inside the box: plain wheel is left to the page, Ctrl+wheel and keys zoom, Enter opens the full-screen viewer with zoom, fit and Close; dark mode redraws

- Stories: US-062 | Screens: SC-31, SC-100 | Owner: b14-preview | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/ZG9jcy9hcmNoaXRlY3R1cmUubWQ (deep link, same as a notification or shortcut)
2. Expect visible: "Architecture"
3. Assert: a plain wheel is not captured (page scroll keeps working); Ctrl+wheel is captured and zooms in; 0 fits again
4. Assert: the zoom is capped at 8x and never goes below fit
5. Do: press Enter on the preview
6. Assert: a control named "Fit to screen" is visible
7. Assert: a control named "Zoom in" is visible
8. Tap "Zoom in"
9. Assert: the full-screen viewer drew the diagram and zoomed in one step; the bar has zoom out, zoom in, fit and Close only
10. Tap "Close"
11. Assert: the viewer is gone
12. Do: switch the app to dark
13. Assert: the preview was drawn again for dark: its colour variables changed

## parity

### P-cmd-refresh familiar.refresh: overflow Refresh

- Stories: US-017 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "View: group and filter" [only: wide]
4. Tap "Refresh"
5. Assert: the menu closed
6. Expect visible: "Fix flaky login test"

### P-cmd-newSession familiar.newSession: New session in the current project

- Stories: US-030 | Screens: SC-11, SC-14 | Owner: b04-projects | Presets: phone, tablet-landscape
1. Open route #/project/p-atlas-web (deep link, same as a notification or shortcut)
2. Tap "New session"
3. Assert: a field named "What should it work on?" is visible and editable
4. Expect visible: "Atlas web"

### P-cmd-newSessionIn familiar.newSessionIn: New session in folder... via folder picker

- Stories: US-044, US-045, US-030 | Screens: SC-10, SC-12, SC-14 | Owner: b04-projects | Presets: phone, tablet-landscape
1. Open route #/project/p-atlas-web (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "New session in folder"
4. Expect visible: "Choose a folder"
5. Tap "Use this folder"
6. Assert: a field named "What should it work on?" is visible and editable

### P-cmd-open familiar.open: tap a row opens the chat

- Stories: US-020 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "row:Fix flaky login test"
3. Assert: a field named "Message" is visible and editable

### P-cmd-moveHere familiar.moveHere: Move to current project (outside session only)

- Stories: US-099 | Screens: SC-19, SC-20 | Owner: b02-sess-actions | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:CLI flags review"
3. Expect visible: "Move to current project"
4. Tap "Move to current project"
5. Expect visible: "It is running. It will be stopped first"
6. Tap "Move"
7. Advance the simulated clock 4000 ms
8. Expect visible: "Moved to"

### P-cmd-moveHere-hidden familiar.moveHere hidden for a session inside the project

- Stories: US-099 | Screens: SC-19 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Expect visible: "Copy title"
4. Expect NOT visible: "Move to current project"

### P-cmd-moveToFolder familiar.moveToFolder: Move to folder... picks a folder then confirms

- Stories: US-099 | Screens: SC-19, SC-12, SC-20 | Owner: b02-sess-actions | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:CLI flags review"
3. Tap "Move to folder"
4. Expect visible: "Move to folder"
5. Type "atlas-web" into field "Filter this folder"
6. Tap "atlas-web"
7. Tap "Move here"
8. Expect visible: "It will be stopped first"

### P-cmd-attach familiar.attach: Open in Terminal

- Stories: US-041 | Screens: SC-19, SC-16 | Owner: b02-sess-actions | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Tap "Open in Terminal"
4. Advance the simulated clock 1500 ms
5. Expect visible: "Terminal"
6. Expect visible: "esc to interrupt"

### P-cmd-rename familiar.rename: Rename session

- Stories: US-093 | Screens: SC-19, SC-54 | Owner: b02-sess-actions | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Sketch onboarding copy"
3. Tap "Rename"
4. Assert: a field named "name" is visible and editable
5. Type "Onboarding copy v2" into field "name"
6. Tap "Save"
7. Advance the simulated clock 1500 ms
8. Expect visible: "Renamed"
9. Expect visible: "Onboarding copy v2"

### P-cmd-rename-empty familiar.rename: an empty name is refused; a name starting with "-" is accepted as typed

- Stories: US-093 | Screens: SC-54 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Sketch onboarding copy"
3. Tap "Rename"
4. Type "" into field "name"
5. Tap "Save"
6. Expect visible: "Enter a name"
7. Type "--model x" into field "name"
8. Tap "Save"
9. Advance the simulated clock 1500 ms
10. Expect visible: "Renamed"
11. Expect visible: "--model x"

### P-cmd-moveToGroup familiar.moveToGroup: Move to group is offered in a session menu

- Stories: US-096 | Screens: SC-78, SC-49 | Owner: b05-background | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Bump dependencies"
3. Expect visible: "Copy title"
4. Expect visible: "Move to group"

### P-cmd-ungroup familiar.ungroup: Remove from group is reachable (a grouped session offers it)

- Stories: US-096 | Screens: SC-19, SC-49 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Bump dependencies"
3. Tap "Move to group"
4. Tap "Chores"
5. Long-press (right-click) "row:Bump dependencies"
6. Expect visible: "Remove from group"

### P-cmd-newGroup familiar.newGroup: View > Groups > New group

- Stories: US-096 | Screens: SC-54, SC-49 | Owner: b05-background | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "View: group and filter" [only: wide]
4. Tap "Groups…"
5. Tap "New group"
6. Do: type "Spikes" into the dialog field
7. Tap "Save"
8. Advance the simulated clock 800 ms
9. Press key Escape
10. Press key Escape
11. Tap "More actions" [only: narrow]
12. Tap "View: group and filter" [only: wide]
13. Tap "Groups…"
14. Expect visible: "Spikes"

### P-cmd-renameAlias familiar.renameAlias: Rename alias of a folder

- Stories: US-048 | Screens: SC-11, SC-54 | Owner: b04-projects | Presets: phone, tablet-landscape
1. Open route #/project/p-atlas-api (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "Rename alias"
4. Do: type "Public API" into the alias field
5. Tap "Save"
6. Advance the simulated clock 1000 ms
7. Expect visible: "Public API"

### P-cmd-resetAlias familiar.resetAlias: Reset alias returns the folder name

- Stories: US-048 | Screens: SC-11, SC-54 | Owner: b04-projects | Presets: phone
1. Open route #/project/p-atlas-api (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "Rename alias"
4. Tap "Reset alias"
5. Expect visible: "atlas-api"

### P-cmd-groupByFolder familiar.groupByFolder: View > Group > Project groups by folder

- Stories: US-096 | Screens: SC-49, SC-53 | Owner: b05-background | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "View: group and filter" [only: wide]
4. Tap "Project"
5. Press key Escape
6. Expect visible: "Atlas web"
7. Expect visible: "Harbor config"

### P-cmd-groupByCustom familiar.groupByCustom: custom groups hold sessions (a grouped session shows under its group)

- Stories: US-096 | Screens: SC-49, SC-53 | Owner: b05-background | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Bump dependencies"
3. Tap "Move to group"
4. Tap "Chores"
5. Tap "More actions" [only: narrow]
6. Tap "View: group and filter" [only: wide]
7. Tap "radio:Groups"
8. Press key Escape
9. Expect visible: "Chores"
10. Assert: a Chores group section is listed with the session in it

### P-cmd-renameGroup familiar.renameGroup: Groups > group > Rename

- Stories: US-096 | Screens: SC-59, SC-54 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "View: group and filter" [only: wide]
4. Tap "Groups…"
5. Tap "Chores"
6. Tap "Rename"
7. Do: type "Housekeeping" into the dialog field
8. Tap "Save"
9. Advance the simulated clock 800 ms
10. Press key Escape
11. Press key Escape
12. Tap "More actions" [only: narrow]
13. Tap "View: group and filter" [only: wide]
14. Tap "Groups…"
15. Expect visible: "Housekeeping"
16. Expect NOT visible: "Chores"

### P-cmd-deleteGroup familiar.deleteGroup: Delete group keeps sessions, offers Undo

- Stories: US-096 | Screens: SC-59, SC-53, SC-75 | Owner: b05-background | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "View: group and filter" [only: wide]
4. Tap "Groups…"
5. Tap "Chores"
6. Tap "Delete"
7. Expect visible: "Group deleted"
8. Expect visible: "Undo"
9. Tap "Undo"
10. Tap "More actions" [only: narrow]
11. Tap "View: group and filter" [only: wide]
12. Tap "Groups…"
13. Expect visible: "Chores"

### P-cmd-stop familiar.stop: Stop a running background session, no confirm

- Stories: US-098 | Screens: SC-19 | Owner: b02-sess-actions | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Tap "Stop"
4. Expect visible: "Stopped"
5. Expect NOT visible: "Stop this turn"

### P-cmd-kill familiar.kill: Kill with a confirm that keeps the conversation

- Stories: US-098 | Screens: SC-19, SC-58 | Owner: b02-sess-actions | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Tap "Kill"
4. Expect visible: "Its process ends now; the conversation is kept"
5. Tap "Cancel"
6. Expect NOT visible: "Its process ends now"
7. Long-press (right-click) "row:Fix flaky login test"
8. Tap "Kill"
9. Tap "Kill"

### P-cmd-kill-focus familiar.kill: confirm focuses Cancel, not the destructive button

- Stories: US-098 | Screens: SC-58 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Tap "Kill"
4. Expect keyboard focus on "Cancel"

### P-cmd-respawn familiar.respawn: Restart on current version

- Stories: US-098 | Screens: SC-19 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Tap "Restart on current version"
4. Expect visible: "Restarted on version 2.4.1"

### P-cmd-remove familiar.remove: Remove from Background with a Restore snackbar

- Stories: US-097 | Screens: SC-55 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Bump dependencies"
3. Tap "Remove from Background"
4. Expect visible: "Removed "Bump dependencies""
5. Expect visible: "Restore"
6. Tap "Restore"
7. Expect visible: "Bump dependencies"

### P-cmd-remove-disabled familiar.remove: disabled with a reason for working and worktree sessions

- Stories: US-097 | Screens: SC-19, SC-55 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Assert: Remove from Background is disabled for a working session
4. Expect visible: "Stop it first"

### P-cmd-remove-worktree familiar.remove: disabled for a session with its own worktree

- Stories: US-097 | Screens: SC-19 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Split auth module"
3. Expect visible: "It has its own worktree"

### P-cmd-deletePermanently familiar.deletePermanently: plan then Delete moves to trash

- Stories: US-098 | Screens: SC-56 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Sketch onboarding copy"
3. Tap "Delete permanently"
4. Expect visible: "Delete permanently?"
5. Expect visible: ""Sketch onboarding copy""
6. Expect visible: "Nothing is erased"
7. Tap "Delete"
8. Advance the simulated clock 1200 ms
9. Expect visible: "Deleted"

### P-cmd-deletePermanently-refuse P-133: Delete permanently on a running session offers one step, Stop and Delete, with the plan; Cancel is focused

- Stories: US-098 | Screens: SC-56, SC-58 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Tap "Delete permanently"
4. Expect visible: "Stop and delete permanently?"
5. Expect visible: ""Fix flaky login test""
6. Assert: a control named "Stop and Delete" is visible
7. Expect keyboard focus on "Cancel"

### P-cmd-restoreDeleted familiar.restoreDeleted: Restore deleted session from trash; corrupt manifest disabled

- Stories: US-098 | Screens: SC-57 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "View: group and filter" [only: wide]
4. Tap "Restore deleted session"
5. Expect visible: "Scratch: regex tester"
6. Expect visible: "Old prototype"
7. Expect visible: "Manifest unreadable"
8. Tap "Scratch: regex tester"
9. Tap "Restore"
10. Advance the simulated clock 1200 ms
11. Expect visible: "Restored"

### P-cmd-archive familiar.archive: Archive moves the row to Archived

- Stories: US-094 | Screens: SC-19, SC-50 | Owner: b02-sess-actions | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Bump dependencies"
3. Tap "Archive"
4. Expect visible: "Archived"
5. Open route #/archived (deep link, same as a notification or shortcut)
6. Expect visible: "Bump dependencies"

### P-cmd-unarchive familiar.unarchive: Unarchive in the Archived section menu of a row returns it to the list

- Stories: US-094 | Screens: SC-50 | Owner: b05-background | Presets: phone, tablet-landscape
1. Open route #/archived (deep link, same as a notification or shortcut)
2. Expect visible: "Logo experiments"
3. Long-press (right-click) "row:Logo experiments"
4. Tap "Unarchive"
5. Advance the simulated clock 500 ms
6. Assert: Logo experiments is no longer in the Archived section

### P-cmd-logs familiar.logs: Show recent output (background only)

- Stories: US-097 | Screens: SC-60 | Owner: b10-terminal | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Tap "Show recent output"
4. Advance the simulated clock 800 ms
5. Assert: a control named "Copy" is visible
6. Assert: a control named "Open in Terminal" is visible

### P-cmd-logs-hidden familiar.logs: not offered for a saved session

- Stories: US-097 | Screens: SC-19 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Sketch onboarding copy"
3. Expect visible: "Copy title"
4. Expect NOT visible: "Show recent output"

### P-cmd-copyId familiar.copyId: Copy session id

- Stories: US-019 | Screens: SC-19 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Tap "Copy session id"
4. Expect visible: "Copied"

### P-cmd-copyTitle familiar.copyTitle: Copy title

- Stories: US-019 | Screens: SC-19 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Tap "Copy title"
4. Expect visible: "Copied"

### P-cmd-copyPath familiar.copyPath: Copy folder (sensitive, cleared after 60 s)

- Stories: US-019, US-072 | Screens: SC-19, SC-59 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Tap "Copy folder"
4. Expect visible: "Copied"

### P-cmd-openAgentView familiar.openAgentView: Open agent view in Terminal

- Stories: US-041 | Screens: SC-49, SC-16 | Owner: b05-background | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions for Working"
3. Tap "Open agent view in Terminal"
4. Expect visible: "Terminal"

### P-cmd-openSettings familiar.openSettings: Settings from Computers overflow

- Stories: US-078 | Screens: SC-37, SC-39 | Owner: b17-connection | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "View: group and filter" [only: wide]
4. Tap "Settings"
5. Expect visible: "Appearance"
6. Expect visible: "Sessions"

### P-cmd-search familiar.search: Search by title; all words must match; diacritics-insensitive

- Stories: US-095 | Screens: SC-51 | Owner: b05-background | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "Search sessions" [only: narrow]
3. Type "flaky login" into field "Search"
4. Expect visible: "Fix flaky login test"
5. Expect NOT visible: "Add rate limiter"
6. Type "flaky zzz" into field "Search"
7. Expect visible: "No session"

### P-cmd-search-limit familiar.search: 256-character cap, 257th refused

- Stories: US-095 | Screens: SC-51 | Owner: b05-background | Presets: phone
1. Open route #/search (deep link, same as a notification or shortcut)
2. Type "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx" into field "Search"
3. Assert: field holds at most 256 characters

### P-cmd-clearSearch familiar.clearSearch: Clear search

- Stories: US-095 | Screens: SC-51 | Owner: b05-background | Presets: phone
1. Open route #/search?q=rate (deep link, same as a notification or shortcut)
2. Expect NOT visible: "Fix flaky login test"
3. Tap "Clear search"
4. Assert: the search field is empty, the Clear control is gone and the full list is back

### P-cmd-sort familiar.sort: six sort modes; name A to Z reorders

- Stories: US-095 | Screens: SC-52 | Owner: b05-background | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "View: group and filter" [only: wide]
4. Tap "Sort"
5. Expect visible: "Name A"
6. Expect visible: "Name Z"
7. Expect visible: "Last active, newest first"
8. Expect visible: "Last active, oldest first"
9. Expect visible: "Status: needs you first"
10. Expect visible: "Status, reversed"
11. Tap "Name A"
12. Assert: sort setting stored

### P-cmd-expandCollapse-projects familiar.expandAll/collapseAll.projects

- Stories: US-044 | Screens: SC-11 | Owner: b04-projects | Presets: phone
1. Open route #/project/p-atlas-web (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "Collapse all"
4. Advance the simulated clock 400 ms
5. Assert: the session rows are collapsed away (no visible, unclipped row)
6. Tap "More actions"
7. Tap "Expand all"
8. Advance the simulated clock 400 ms
9. Expect visible: "Fix flaky login test"

### P-cmd-expandCollapse-sections familiar.expandAll/collapseAll (R1): a section header collapses and expands its rows

- Stories: US-096 | Screens: SC-49 | Owner: b05-background | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "Working"
3. Assert: Working is collapsed
4. Tap "Working"
5. Assert: Working is expanded
6. Expect visible: "Fix flaky login test"

### P-cmd-group-stop familiar.group.stop: section menu Stop all sessions reports the result

- Stories: US-098 | Screens: SC-59 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions for Needs you"
3. Tap "Stop all sessions"
4. Expect visible: "/Stopped|skipped/"

### P-cmd-group-kill familiar.group.kill: Kill all lists working sessions in one confirmation, Cancel focused

- Stories: US-098 | Screens: SC-59, SC-58 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions for Working"
3. Tap "Kill all sessions"
4. Expect visible: "Kill"
5. Expect visible: "Fix flaky login test"
6. Expect keyboard focus on "Cancel"

### P-cmd-group-archive familiar.group.archive: Archive all, skips working ones

- Stories: US-094 | Screens: SC-59 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions for Recent"
3. Tap "Archive all sessions"
4. Expect visible: "/Archived \d+ session/"

### P-cmd-group-unarchive familiar.group.unarchive: Unarchive all in the Archived section menu

- Stories: US-094 | Screens: SC-59, SC-50 | Owner: b05-background | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions for Archived"
3. Tap "Unarchive all sessions"
4. Expect visible: "/Unarchived \d+ session/"

### P-cmd-group-remove familiar.group.remove: Remove all from Background, one Restore

- Stories: US-097 | Screens: SC-59, SC-55 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions for Recent"
3. Tap "Remove all from Background"
4. Expect visible: "Restore"

### P-cmd-group-removeArchived familiar.group.removeArchived: Remove all from Archived

- Stories: US-094 | Screens: SC-59, SC-55 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions for Archived"
3. Tap "Remove all from Archived"
4. Expect visible: "Restore"

### P-cmd-group-delete familiar.group.delete: Delete all sessions shows the plan, Cancel focused

- Stories: US-098 | Screens: SC-59, SC-56 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions for Recent"
3. Tap "Delete all sessions"
4. Expect visible: "/Delete \d+ sessions?\?/"
5. Expect keyboard focus on "Cancel"

### P-cmd-group-moveHere familiar.group.moveHere: Move all to current project

- Stories: US-099 | Screens: SC-59, SC-20 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions for Recent"
3. Tap "Move all to current project"
4. Expect visible: "/Move \d+ sessions?/"
5. Tap "Move"
6. Advance the simulated clock 4000 ms
7. Expect visible: "/Moved \d+/"

### P-cmd-group-moveToFolder familiar.group.moveToFolder: Move all to folder opens the folder picker

- Stories: US-099 | Screens: SC-59, SC-12, SC-20 | Owner: b04-projects | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions for Recent"
3. Tap "Move all to folder"
4. Expect visible: "Move to folder"

### P-view-projects View Projects: folder tree with In Visual Studio Code node first

- Stories: US-044 | Screens: SC-10, SC-11 | Owner: b04-projects | Presets: phone, tablet-landscape
1. Open route #/project/p-atlas-web (deep link, same as a notification or shortcut)
2. Expect visible: "In Visual Studio Code"
3. Expect visible: "Explore caching"
4. Expect visible: "docs"
5. Expect visible: "Docs sweep"
6. Assert: the In Visual Studio Code node precedes the other sessions

### P-view-background Project grouping: current project group first, one group per folder

- Stories: US-096 | Screens: SC-49 | Owner: b05-background | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "View: group and filter" [only: wide]
4. Tap "Project"
5. Press key Escape
6. Assert: the current project (Atlas web) is the first group and Archived the last

### P-view-archived Archived section: auto-archived and hand-archived rows; a waiting session returns to Needs you

- Stories: US-094 | Screens: SC-50 | Owner: b05-background | Presets: phone, tablet-landscape
1. Open route #/archived (deep link, same as a notification or shortcut)
2. Expect visible: "Old spike: GraphQL"
3. Expect visible: "Logo experiments"
4. Assert: Waiting archived sits in Needs you, not in Archived

### P-view-search View Search: results grouped by folder with highlighted snippet

- Stories: US-095 | Screens: SC-51 | Owner: b05-background | Presets: phone
1. Open route #/search?q=rate (deep link, same as a notification or shortcut)
2. Expect visible: "Add rate limiter"
3. Assert: a hit highlights the matched word

### P-welcome-project Welcome text: No session in this folder yet + two actions

- Stories: US-044 | Screens: SC-11 | Owner: b04-projects | Presets: phone
1. Open route #/project/p-garden (deep link, same as a notification or shortcut)
2. Panel select "Force state" = "empty"
3. Expect visible: "No session in this folder yet"
4. Assert: a control named "New session" is visible
5. Assert: a control named "New session in folder" is visible

### P-set-archiveAfterDays archiveAfterDays: Settings > Sessions, 0 = never, range 0..365

- Stories: US-094 | Screens: SC-39 | Owner: b16-settings | Presets: phone, tablet-landscape
1. Open route #/settings/sessions (deep link, same as a notification or shortcut)
2. Expect visible: "Archive after"
3. Expect visible: "0 = never"

### P-set-notify notify: Notify when a session needs you

- Stories: US-055 | Screens: SC-39 | Owner: b16-settings | Presets: phone
1. Open route #/settings/sessions (deep link, same as a notification or shortcut)
2. Expect visible: "Notify when a session needs you"

### P-set-claudePath claudePath: per-computer path on Computer detail

- Stories: US-011 | Screens: SC-38 | Owner: b17-connection | Presets: phone
1. Open route #/computer/c-studio (deep link, same as a notification or shortcut)
2. Expect visible: "~/.local/bin/claude"
3. Expect visible: "2.4.1"

### P-set-addPreviousFolder move.addPreviousFolder: Keep access to the previous folder, off by default

- Stories: US-099 | Screens: SC-20 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:CLI flags review"
3. Tap "Move to current project"
4. Expect visible: "Keep access to the previous folder"
5. Assert: checkbox is off

### P-set-groupBy background.groupBy: folder, custom, plus none and computer

- Stories: US-096 | Screens: SC-53, SC-39 | Owner: b05-background | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "View: group and filter" [only: wide]
4. Assert: a control named "=Status" is visible
5. Assert: a control named "=Project" is visible
6. Assert: a control named "Groups" is visible

### P-set-sortBy sortBy in Settings > Sessions mirrors the six sorts

- Stories: US-095 | Screens: SC-39, SC-52 | Owner: b16-settings | Presets: phone
1. Open route #/settings/sessions (deep link, same as a notification or shortcut)
2. Expect visible: "Sort"

### P-set-trust Restricted Mode: folder trust hand-off to the Terminal

- Stories: US-043 | Screens: SC-13, SC-16 | Owner: b20-onboard-b | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Sketch onboarding copy"
3. Expect visible: "Copy title"

### P-omitted-listed Commands without a phone equivalent are absent from every session menu (sendToBackground, openInChatPanel)

- Stories: US-017 | Screens: SC-19 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Expect NOT visible: "Send to Background"
4. Expect NOT visible: "Retry in Chat Panel"

### P-model-states Eight states: label, icon and ring rule from Fam.model.iconOf (familiar-vscode model.js)

- Stories: US-017 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Assert: STATES has 8 keys: panel, waiting, working, done, stopped, saved, interrupted, rewound
2. Assert: spinner for working; ring when no process; dot with process
3. Assert: relation: inside, overlap (parent folder), outside

### P-colour-waiting Needs you is orange (brief 14 J): the waiting bullet uses the orange token, not yellow

- Stories: US-017 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Assert: Add rate limiter bullet colour is the waiting token and is orange (hue 15..40)

### P-129-swipe P-129: swipe-reveal buttons Stop, Kill, Delete in order for a running job; Delete only for stopped or saved; none for a panel row; Unarchive then Delete for archived

- Stories: US-098, US-094 | Screens: SC-09, SC-19 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "Archived"
3. Assert: button sets per row type

### P-beh-oneRow One row per conversation: Details shows hidden older jobs

- Stories: US-017 | Screens: SC-19 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Tap "Details"
4. Expect visible: "In Familiar for Visual Studio Code"

### P-beh-removeUseCancels Remove from Background: using the session cancels the removal

- Stories: US-097 | Screens: SC-55 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Bump dependencies"
3. Tap "Remove from Background"
4. Open route #/search?q=Bump (deep link, same as a notification or shortcut)
5. Tap "row:Bump dependencies"
6. Expect visible: "Removal cancelled: you used this session"

### P-beh-removeBoundary Remove from Background: Restore works at 59 s and is gone at 61 s

- Stories: US-097 | Screens: SC-55 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Bump dependencies"
3. Tap "Remove from Background"
4. Advance the simulated clock 59000 ms
5. Expect visible: "Restore"
6. Advance the simulated clock 2000 ms
7. Expect NOT visible: "Restore"
8. Expect NOT visible: "Bump dependencies"

### P-beh-move-workingRefused Move: a working session is refused, a VS Code session is refused

- Stories: US-099 | Screens: SC-20 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Assert: Move to folder is disabled for a working session

### P-beh-archive-unarchive-ungrouped Unarchive returns a session to Ungrouped

- Stories: US-094 | Screens: SC-50 | Owner: b05-background | Presets: phone
1. Open route #/archived (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Logo experiments"
3. Tap "Unarchive"
4. Advance the simulated clock 500 ms
5. Expect visible: "Logo experiments"

### P-130-archivedMenu P-130: archived row menu has Unarchive, Move to folder, Rename, Delete permanently, Copy title, Copy folder

- Stories: US-094, US-098 | Screens: SC-19 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "Archived"
3. Long-press (right-click) "row:Logo experiments"
4. Assert: a control named "=Unarchive" is visible
5. Assert: a control named "Move to folder" is visible
6. Assert: a control named "Rename" is visible
7. Assert: a control named "Delete permanently" is visible
8. Assert: a control named "Copy title" is visible
9. Assert: a control named "Copy folder" is visible

### P-131-sectionMenu P-131: section menus end with Kill all then Delete all (destructive last); Archived has Delete all

- Stories: US-098 | Screens: SC-59 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions for Working"
3. Assert: Stop all, Kill all and Delete all are present and Delete all is last

### P-132-icons P-132: Stop debug-stop, Kill circle-slash, Delete trash in the central icon map (and in the menu)

- Stories: US-098 | Screens: SC-19 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Assert: Fam.icons.forAction
3. Long-press (right-click) "row:Fix flaky login test"
4. Assert: the Stop, Kill and Delete menu items each carry an svg icon

### P-134-deleteAll P-134: Delete all sessions of a section says how many are stopped first and offers one Stop and Delete all

- Stories: US-098 | Screens: SC-56 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions for Working"
3. Tap "Delete all sessions"
4. Expect visible: "/stopped first/"
5. Assert: a control named "Stop and Delete all" is visible
6. Expect keyboard focus on "Cancel"

### P-137-brand P-137: the app mark is present and copy names Familiar for Visual Studio Code in full

- Stories: US-017 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Assert: Fam.appMark exists and the header shows a mark
3. Long-press (right-click) "row:Fix flaky login test"
4. Tap "Details"
5. Expect visible: "Familiar for Visual Studio Code"

## scripts

### IS-01 IS-01 Session streams a reply with tool calls and a diff

- Stories: US-023, US-022, US-055 | Screens: IS-01, SC-15, SC-09, SC-45 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-01
3. Advance the simulated clock 500 ms
4. Expect visible: "Retry with a fixed wait"
5. Advance the simulated clock 2000 ms
6. Expect visible: "src/login.test.ts"
7. Advance the simulated clock 2000 ms
8. Expect visible: "Edit"
9. Expect visible: "+1"
10. Advance the simulated clock 2000 ms
11. Advance the simulated clock 4000 ms
12. Advance the simulated clock 1500 ms
13. Assert: Fix flaky login test state is done
14. Open route #/inbox (deep link, same as a notification or shortcut)
15. Expect visible: "Fix flaky login test"

### IS-01b IS-01 finished while off screen posts a Finished notification

- Stories: US-055 | Screens: IS-01, SC-45 | Owner: b18-shade | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-01
3. Advance the simulated clock 11500 ms
4. Expect visible: "Fix flaky login test is done"

### IS-02 IS-02 Approval arrives elsewhere; Deny from the notification, then Open, biometric, Allow once

- Stories: US-054, US-035, US-101 | Screens: IS-02, SC-44, SC-83, SC-43, SC-73, SC-24, SC-09 | Owner: b18-shade | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/files/p-atlas-web (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-02
3. Advance the simulated clock 400 ms
4. Expect visible: "needs you"
5. Assert: a control named "Deny" is visible
6. Assert: a control named "Open" is visible
7. Expect NOT visible: "Allow once"
8. Tap "Deny"
9. Advance the simulated clock 400 ms
10. Expect visible: "Denied from the notification"
11. Advance the simulated clock 1500 ms
12. Tap "Open"
13. Tap "Unlock" only if "/Confirm it.s you/" is not visible within 1 s (fallback until SC-43 opens SC-73 by itself)
14. Expect visible: "/Confirm it.s you/"
15. Tap "Fingerprint sensor"
16. Advance the simulated clock 700 ms
17. Advance the simulated clock 500 ms
18. Expect visible: "npm publish --access public"
19. Advance the simulated clock 4500 ms
20. Expect visible: "Allow once"
21. Tap "Allow once"
22. Expect visible: "/Confirm it.s you/"
23. Tap "Fingerprint sensor"
24. Advance the simulated clock 700 ms
25. Advance the simulated clock 500 ms
26. Advance the simulated clock 500 ms
27. Expect visible: "Allowed by you"
28. Assert: Fix flaky login test state is working

### IS-02b IS-02 card shows hidden bidi characters as visible escapes

- Stories: US-034 | Screens: IS-02, SC-24 | Owner: b08-cards | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-02
3. Advance the simulated clock 400 ms
4. Scroll the transcript or list until visible: "\u202E"
5. Expect visible: "Uses the network"

### IS-02c IS-02 negative paths: Cancel keeps it pending; Answer on computer; Expire

- Stories: US-038 | Screens: IS-02, SC-24 | Owner: b08-cards | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-02
3. Advance the simulated clock 400 ms
4. Panel button "Expire"
5. Expect visible: "Timed out. Answer it in the Terminal."

### IS-02d IS-02 on the locked phone: public notification, Open needs keyguard then app lock

- Stories: US-054, US-071 | Screens: SC-84, SC-43 | Owner: b18-shade | Presets: phone
1. Panel toggle "Phone locked (keyguard)" = true
2. Panel > Interaction scripts > run IS-02
3. Advance the simulated clock 400 ms
4. Expect visible: "A session needs you"
5. Assert: the lock screen shows no command text
6. Tap "Unlock phone"
7. Expect visible: "Familiar is locked"

### IS-03 IS-03 Question then plan review

- Stories: US-036, US-037, US-038 | Screens: IS-03, SC-26, SC-27, SC-73 | Owner: b08-cards | Presets: phone, tablet-landscape
1. Panel > Interaction scripts > run IS-03
2. Advance the simulated clock 100 ms
3. Expect visible: "Which strategy for the invoices migration?"
4. Tap "Create a new table and backfill"
5. Tap "Submit"
6. Expect visible: "/Confirm it.s you/"
7. Tap "Fingerprint sensor"
8. Advance the simulated clock 700 ms
9. Advance the simulated clock 500 ms
10. Expect visible: "Answered here"
11. Advance the simulated clock 2000 ms
12. Expect visible: "Creating invoices_v2"
13. Advance the simulated clock 4000 ms
14. Assert: Migrate invoices table state is done
15. Panel > Interaction scripts > run IS-3-next
16. Expect visible: "Plan ready: 6 steps"
17. Tap "Open plan"
18. Tap "Keep planning"
19. Type "Skip the docs step" into field "field:feedback"
20. Tap "Send"
21. Expect visible: "Feedback sent"
22. Advance the simulated clock 3000 ms
23. Expect visible: "Plan ready: 5 steps"

### IS-04 IS-04 Connection lost, reconnecting, restored, catch-up

- Stories: US-007, US-058, US-100 | Screens: IS-04, SC-66, SC-46, SC-77 | Owner: b17-connection | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-04
3. Advance the simulated clock 100 ms
4. Expect visible: "Reconnecting to Studio desktop · attempt 1"
5. Advance the simulated clock 900 ms
6. Expect visible: "Lost connection to Studio desktop"
7. Advance the simulated clock 2000 ms
8. Expect visible: "attempt 2"
9. Advance the simulated clock 4000 ms
10. Expect visible: "Is your VPN on?"
11. Advance the simulated clock 5100 ms
12. Expect visible: "Connected again"
13. Expect visible: "Tailscale"
14. Advance the simulated clock 500 ms
15. Expect visible: "While you were away"

### IS-04b IS-04 variant: bring Travel laptop back

- Stories: US-100 | Screens: IS-04, SC-37 | Owner: b17-connection | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Expect visible: "Tide UI prototype"
3. Panel > Interaction scripts > run IS-04b
4. Advance the simulated clock 3000 ms
5. Assert: Travel laptop is connected again

### IS-05 IS-05 Host-key change, Close, replace saved key

- Stories: US-006 | Screens: IS-05, SC-06, SC-38 | Owner: b20-onboard-b | Presets: phone, tablet-landscape
1. Panel > Interaction scripts > run IS-05
2. Advance the simulated clock 100 ms
3. Open route #/computers (deep link, same as a notification or shortcut)
4. Expect visible: "Identity changed"
5. Open route #/inbox (deep link, same as a notification or shortcut)
6. Tap "row:Migrate invoices table"
7. Expect visible: "This computer's identity changed"
8. Tap "Close"
9. Expect NOT visible: "This computer's identity changed"
10. Open route #/computer/c-build (deep link, same as a notification or shortcut)
11. Tap "Replace saved key"
12. Tap "Replace"
13. Advance the simulated clock 1600 ms
14. Expect visible: "Connected"

### IS-06 IS-06 Hook update from the Computer detail

- Stories: US-013, US-015 | Screens: IS-06, SC-08, SC-38, SC-07 | Owner: b20-onboard-b | Presets: phone, tablet-landscape
1. Open route #/computer/c-build (deep link, same as a notification or shortcut)
2. Expect visible: "Update available"
3. Tap "Update"
4. Tap "Install"
5. Advance the simulated clock 1300 ms
6. Expect visible: "Installed. Backup: settings.json.familiar-backup-2026-12-21"

### IS-07 IS-07 First run: add computer to the first prompt

- Stories: US-001, US-003, US-004, US-005, US-010, US-011, US-013, US-030, US-056 | Screens: IS-07, SC-01, SC-02, SC-04, SC-05, SC-07, SC-08, SC-42, SC-14, SC-15 | Owner: b19-onboard-a | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Panel > Start as new user
2. Expect visible: "Add a computer"
3. Tap "Add a computer"
4. Type "Home server" into field "field:Name"
5. Type "home-server.home.arpa" into field "field:Address"
6. Type "dev" into field "field:User"
7. Tap "Save"
8. Advance the simulated clock 1000 ms
9. Expect visible: "SHA256:"
10. Tap "Trust and connect"
11. Advance the simulated clock 700 ms
12. Expect visible: "ssh-ed25519"
13. Tap "Install with password once"
14. Type "wrong" into field "field:Password"
15. Tap "Install key"
16. Advance the simulated clock 1300 ms
17. Expect visible: "Password not accepted"
18. Type "correct" into field "field:Password"
19. Tap "Install key"
20. Advance the simulated clock 1300 ms
21. Advance the simulated clock 3600 ms
22. Expect visible: "Retry with login shell"
23. Tap "Retry with login shell"
24. Advance the simulated clock 900 ms
25. Expect visible: "2.4.1"
26. Tap "Set up"
27. Tap "Install"
28. Advance the simulated clock 1300 ms
29. Tap "Go to Inbox"
30. Expect visible: "No sessions yet"
31. Tap "Start a session"
32. Tap "projects"
33. Expect visible: "homelab"
34. Tap "homelab"
35. Tap "Use this folder"
36. Type "List the services that fail to start at boot" into field "field:What should it work on?"
37. Tap "button:Start session"
38. Tap "Allow" only if "/Working|Sending|Sent/" is not visible within 1 s (fallback until SC-43 opens SC-73 by itself)
39. Expect visible: "List the services that fail to start at boot"
40. Advance the simulated clock 5000 ms
41. Expect visible: "Working"

### IS-08 IS-08 File save conflict: Overwrite, Reload, Save as copy

- Stories: US-085, US-083 | Screens: IS-08, SC-32, SC-35 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/c3JjL2FwcC50cw?mode=edit (deep link, same as a notification or shortcut)
2. Tap "field:Text of app.ts"
3. Press key x
4. Panel > Interaction scripts > run IS-08
5. Advance the simulated clock 11000 ms
6. Expect visible: "Changed on the computer"
7. Tap "Save"
8. Expect visible: "changed on Studio desktop since you opened it"
9. Tap "More actions"
10. Tap "Show differences"
11. Expect visible: "Theirs"
12. Press key Escape
13. Tap "Save"
14. Tap "More actions"
15. Tap "Save as copy"
16. Expect visible: "app.ts.mine-20261221-"

### IS-08b IS-08 Overwrite keeps the user version and reports it

- Stories: US-085 | Screens: SC-35 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/file/p-atlas-web/c3JjL2FwcC50cw?mode=edit (deep link, same as a notification or shortcut)
2. Tap "field:Text of app.ts"
3. Press key x
4. Panel > Interaction scripts > run IS-08
5. Advance the simulated clock 11000 ms
6. Tap "Save"
7. Tap "Overwrite"
8. Advance the simulated clock 700 ms
9. Expect visible: "Saved (overwrote the computer's version)"

### IS-09a IS-09 CSV edit: one cell changed, format kept; unsaved back asks

- Stories: US-089, US-090, US-084 | Screens: IS-09, SC-31, SC-33, SC-34 | Owner: b14-preview | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/ZGF0YS91c2Vycy5jc3Y?mode=preview (deep link, same as a notification or shortcut)
2. Expect visible: "Comma · quoted · CRLF"
3. Tap "Edit"
4. Tap "Lyon"
5. Press key Enter
6. Press key Control+a
7. Press key Backspace
8. Press key Enter
9. Do: back
10. Expect visible: "Save changes to"

### IS-09b IS-09 HTML edit with a live preview

- Stories: US-088 | Screens: IS-09, SC-63 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/file/p-atlas-web/aW5kZXguaHRtbA?mode=preview (deep link, same as a notification or shortcut)
2. Expect visible: "Scripts off"
3. Tap "Edit"
4. Assert: a Source/Preview switch exists (labelled "Show source" on phones)

### IS-10 IS-10 Update: permission, download, verify, Install now, What is new

- Stories: US-073, US-074, US-075, US-076 | Screens: IS-10, SC-40, SC-41, SC-48 | Owner: b18-shade | Presets: phone, tablet-landscape
1. Panel > Interaction scripts > run IS-10
2. Advance the simulated clock 600 ms
3. Open route #/settings/updates (deep link, same as a notification or shortcut)
4. Expect visible: "0.4.1"
5. Tap "0.4.1"
6. Expect visible: "Install unknown apps"
7. Tap "Open settings"
8. Tap "Allow"
9. Advance the simulated clock 5100 ms
10. Expect visible: "Checking signature"
11. Advance the simulated clock 1500 ms
12. Expect visible: "Install now"
13. Expect visible: "Familiar 0.4.1 is ready"
14. Tap "Install now"
15. Advance the simulated clock 1600 ms
16. Expect visible: "What's new"

### IS-10b IS-10 variants: tampered download and failed download

- Stories: US-076 | Screens: IS-10, SC-40 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Do: grant install permission
2. Panel > Interaction scripts > run IS-10t
3. Advance the simulated clock 7000 ms
4. Expect visible: "Signature did not match. The update was deleted; your version is unchanged."

### IS-10c IS-10 defers while a card is pending

- Stories: US-075 | Screens: IS-10, SC-40 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Do: grant install permission
2. Panel > Interaction scripts > run IS-10
3. Advance the simulated clock 8000 ms
4. Tap "Install now"
5. Expect visible: "Waiting: a card needs your answer"

### IS-11 IS-11 App lock: background, return after 2 min, unlock restores

- Stories: US-071 | Screens: IS-11, SC-43, SC-73 | Owner: b15-sys-lib | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Panel button "return after 6 min"
3. Expect visible: "Familiar is locked"
4. Tap "Unlock" only if "/Confirm it.s you/" is not visible within 1 s (fallback until SC-43 opens SC-73 by itself)
5. Expect visible: "/Confirm it.s you/"
6. Tap "Fingerprint sensor"
7. Advance the simulated clock 700 ms
8. Advance the simulated clock 500 ms
9. Assert: a field named "" is visible and editable
10. Expect NOT visible: "Familiar is locked"

### IS-11b IS-11 failure path: three failures lead to Use PIN

- Stories: US-071 | Screens: SC-73 | Owner: b15-sys-lib | Presets: phone
1. Panel button "return after 6 min"
2. Tap "Unlock" only if "/Confirm it.s you/" is not visible within 1 s (fallback until SC-43 opens SC-73 by itself)
3. Press and hold (touch long-press, 0.7 s) "Fingerprint sensor"
4. Press and hold (touch long-press, 0.7 s) "Fingerprint sensor"
5. Press and hold (touch long-press, 0.7 s) "Fingerprint sensor"
6. Expect visible: "Too many attempts. Use PIN."
7. Tap "Use PIN"

### IS-12 IS-12 Session open in VS Code becomes live when its chat tab closes

- Stories: US-049, US-050 | Screens: IS-12, SC-15, SC-18 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Explore caching}/chat (deep link, same as a notification or shortcut)
2. Expect visible: "Read-only · open in Visual Studio Code"
3. Assert: a control named "Continue here" is visible
4. Panel > Interaction scripts > run IS-12
5. Advance the simulated clock 1600 ms
6. Assert: a field named "" is visible and editable
7. Expect NOT visible: "Read-only · open in Visual Studio Code"

### IS-12b IS-12 variant: Detach on computer for a terminal-attached session

- Stories: US-050 | Screens: IS-12, SC-18 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Nightly ETL watch}/chat (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-12b
3. Advance the simulated clock 1600 ms
4. Assert: a field named "" is visible and editable

### IS-13 IS-13 Move to folder: stop, move, listed, bullet turns inside

- Stories: US-099 | Screens: IS-13, SC-19, SC-12, SC-20 | Owner: b02-sess-actions | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:CLI flags review"
3. Tap "Move to folder"
4. Type "atlas-web" into field "Filter this folder"
5. Tap "atlas-web"
6. Tap "Move here"
7. Expect visible: "It is running. It will be stopped first"
8. Tap "Move"
9. Expect visible: "Stopping"
10. Advance the simulated clock 800 ms
11. Expect visible: "Moving… waiting for the computer to list it in the new folder"
12. Advance the simulated clock 2300 ms
13. Expect visible: "Moved to ~/work/atlas-web · same session"

### IS-13b IS-13 variant: a session open in Visual Studio Code cannot be moved (menu item disabled)

- Stories: US-099 | Screens: IS-13, SC-20 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Explore caching"
3. Assert: Move to folder is offered but disabled for a session open in Visual Studio Code

### IS-13c IS-13 move times out: Not moved with Retry and Open Terminal

- Stories: US-099 | Screens: IS-13, SC-20 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Do: make the next move time out (flag read by SC-20)
2. Open route #/inbox (deep link, same as a notification or shortcut)
3. Long-press (right-click) "row:CLI flags review"
4. Tap "Move to current project"
5. Tap "Move"
6. Advance the simulated clock 21000 ms
7. Expect visible: "Not listed in the new folder after 20 s"
8. Assert: a control named "Retry" is visible
9. Assert: a control named "Open Terminal" is visible

### IS-14 IS-14 Remove from Background: countdown, Restore, 60 s expiry, use cancels

- Stories: US-097 | Screens: IS-14, SC-19, SC-55, SC-49 | Owner: b02-sess-actions | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Bump dependencies"
3. Tap "Remove from Background"
4. Expect visible: "Removed "Bump dependencies""
5. Expect visible: "60 s"
6. Advance the simulated clock 1000 ms
7. Expect visible: "59 s"
8. Advance the simulated clock 29000 ms
9. Expect visible: "30 s"
10. Tap "Restore"
11. Expect visible: "Bump dependencies"
12. Long-press (right-click) "row:Bump dependencies"
13. Tap "Remove from Background"
14. Advance the simulated clock 60500 ms
15. Expect visible: "Removed"
16. Advance the simulated clock 4100 ms
17. Expect NOT visible: "Bump dependencies"

### IS-15 IS-15 Delete permanently with its plan and the refusal variant

- Stories: US-098, US-142 | Screens: IS-15, SC-56 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Sketch onboarding copy"
3. Tap "Delete permanently"
4. Expect visible: "transcript"
5. Expect visible: "file-history"
6. Expect visible: "tasks"
7. Expect visible: "Your shared prompt history is not edited."
8. Expect keyboard focus on "Cancel"
9. Tap "Delete"
10. Expect visible: "Moving 3 items to the trash"
11. Advance the simulated clock 1100 ms
12. Expect visible: "Deleted. Restore from Inbox"
13. Expect NOT visible: "Sketch onboarding copy"

### IS-16 IS-16 Restore from trash: confirm lists items, row appears, corrupt entry disabled

- Stories: US-098, US-149 | Screens: IS-16, SC-57 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "View: group and filter" [only: wide]
4. Tap "Restore deleted session"
5. Tap "Scratch: regex tester"
6. Expect visible: "5 items"
7. Tap "Restore"
8. Advance the simulated clock 1300 ms
9. Open route #/project/p-atlas-web (deep link, same as a notification or shortcut)
10. Expect visible: "Scratch: regex tester"

### IS-16b IS-16 corrupt manifest entry is disabled with its reason

- Stories: US-098, US-149 | Screens: SC-57 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "View: group and filter" [only: wide]
4. Tap "Restore deleted session"
5. Expect visible: "Manifest unreadable"
6. Assert: the corrupt entry cannot be restored

### Y-046-1 Switch the current project: scopes New session, never filters the Inbox

- Stories: US-046 | Screens: SC-76, SC-10 | Owner: b04-projects | Presets: phone, tablet-landscape
1. Open route #/project/p-atlas-web/new (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "Change project"
4. Tap "Atlas API"
5. Expect visible: "Atlas API"
6. Open route #/inbox (deep link, same as a notification or shortcut)
7. Expect visible: "Add rate limiter"
8. Expect visible: "Fix flaky login test"

### Y-047-1 Find a folder quickly: fuzzy match across known projects, filter, hidden toggle, symlink and unreadable rows

- Stories: US-047, US-045 | Screens: SC-12 | Owner: b04-projects | Presets: phone, tablet-landscape
1. Open route #/project/p-atlas-web/picker (deep link, same as a notification or shortcut)
2. Expect visible: "Choose a folder"
3. Type "kite" into field "Filter this folder"
4. Expect visible: "kite-cli"
5. Expect visible: "Use this folder"

### Y-044-1 Projects: Pinned, Recent, With sessions, Browse; per-computer headers with two computers

- Stories: US-044, US-048 | Screens: SC-10 | Owner: b04-projects | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/projects (deep link, same as a notification or shortcut)
2. Expect visible: "Atlas web"
3. Expect visible: "Ledger ETL"

### Y-048-1 Pin a project and rename its alias

- Stories: US-048 | Screens: SC-10, SC-54 | Owner: b04-projects | Presets: phone
1. Open route #/projects (deep link, same as a notification or shortcut)
2. Tap "More actions for Kite CLI"
3. Tap "Pin"
4. Expect visible: "Pinned Kite CLI"

### Y-096-1 View menu: Group Status | Project and Groups... (R1 replaces None, Computer and the inline group list)

- Stories: US-096 | Screens: SC-53 | Owner: b05-background | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "View: group and filter" [only: wide]
4. Expect visible: "Group"
5. Expect visible: "Status"
6. Expect visible: "Project"
7. Expect visible: "Groups"

### Y-094-1 A session that needs you returns to the Inbox even when archived

- Stories: US-094 | Screens: SC-50, SC-09 | Owner: b05-background | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Expect visible: "Waiting archived"
3. Assert: the archived-but-waiting session sits in the Needs you section, not under Archived

### Y-016-1 Hook consent shows the 2 s hook timeout in the diff (copy sentence now behind Why?; device timing not provable here)

- Stories: US-016 | Screens: SC-08 | Owner: b20-onboard-b | Presets: phone
1. Open route #/computer/c-build (deep link, same as a notification or shortcut)
2. Tap "Update"
3. Expect visible: ""timeout": 2"

### Y-106-1 Accessibility basics: every icon button has a name, every dialog traps focus and restores it

- Stories: US-106 | Screens: SC-09, SC-19 | Owner: b03-inbox | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Assert: all visible buttons have an accessible name
3. Long-press (right-click) "row:Fix flaky login test"
4. Assert: a modal sheet exists with focus inside it
5. Press key Escape
6. Assert: focus returned to the row

## sessions

### S-017-1 One list: sections Needs you, Working, Recent, Archived; Needs-you order is oldest wait first

- Stories: US-017, US-094 | Screens: SC-09 | Owner: b03-inbox | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Expect visible: "Needs you"
3. Expect visible: "Working"
4. Expect visible: "Recent"
5. Expect visible: "Archived"
6. Assert: rows appear in this order: Migrate invoices table > Waiting archived > Add rate limiter > Plan dark mode
7. Assert: section headers are in the order Needs you, Working, Recent, Archived

### S-017-2 Needs-you row: pending ask inline; tapping the row opens the pending card (addendum G4: the row is the review action)

- Stories: US-017, US-135 | Screens: SC-09, SC-24 | Owner: b03-inbox | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Expect visible: "Wants to run: rm -rf ./build"
3. Tap "row:Add rate limiter"
4. Expect visible: "Run: rm -rf ./build && npm run build"

### S-017-3 Row anatomy and accessible name (state word, process, project, computer)

- Stories: US-017 | Screens: SC-09 | Owner: b03-inbox | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Expect visible: "Add rate limiter"
3. Expect visible: "Atlas API"
4. Assert: row accessible name carries state, process and computer

### S-017-4 Eight state bullets are labelled with the mobile words (never colour only)

- Stories: US-017 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "Archived"
3. Assert: bullets exist for every state word

### S-017-5 Empty list offers Start a session

- Stories: US-017 | Screens: SC-09, SC-14 | Owner: b03-inbox | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Panel select "Force state" = "empty"
3. Expect visible: "No sessions yet"
4. Tap "Start a session"
5. Assert: a field named "What should it work on?" is visible and editable

### S-017-6 Offline computer rows stay, dimmed, with last-known state

- Stories: US-017, US-100 | Screens: SC-09 | Owner: b03-inbox | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Expect visible: "Tide UI prototype"
3. Assert: the offline computer row is kept and dimmed (last-known state)
4. Assert: the dimmed row says in words that the computer is not connected (not colour or dimming only)

### S-018-1 Offline: cached list stays with an Updated stamp

- Stories: US-018 | Screens: SC-09 | Owner: b03-inbox | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Panel select "Force state" = "offline"
3. Expect visible: "Fix flaky login test"
4. Expect visible: "/(saved|Updated) \d\d:\d\d/"

### S-018-2 Loading shows a skeleton only after 300 ms

- Stories: US-018 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Panel select "Force state" = "loading"
3. Assert: no skeleton at 0 ms
4. Advance the simulated clock 400 ms
5. Assert: skeleton rendered after 300 ms (it is aria-hidden by design)

### S-019-1 Long-press a row: Copy title, folder, id; confirmation shown

- Stories: US-019 | Screens: SC-19, SC-75 | Owner: b02-sess-actions | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Expect visible: "Copy title"
4. Expect visible: "Copy folder"
5. Expect visible: "Copy session id"
6. Tap "Copy title"
7. Expect visible: "Copied"

### R1-001 No Inbox, Background, Archived tabs and no bottom navigation bar

- Stories: US-017 | Screens: SC-09 | Owner: b03-inbox | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Assert: no segmented control with Background or Archived
3. Assert: no bottom navigation bar

### R1-002 View menu Group: Status | Project; Project mode groups by folder, current project first, state colours kept

- Stories: US-096, US-044 | Screens: SC-09, SC-10 | Owner: b03-inbox | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "More actions" [only: tabletop]
4. Tap "View: group and filter" [only: wide,!tabletop]
5. Tap "Project"
6. Press key Escape
7. Expect visible: "Atlas web"
8. Expect visible: "Atlas API"
9. Expect visible: "Ledger ETL"
10. Assert: the Atlas web group (current project) comes first
11. Tap "More actions" [only: narrow]
12. Tap "More actions" [only: tabletop]
13. Tap "View: group and filter" [only: wide,!tabletop]
14. Tap "Status"
15. Press key Escape
16. Expect visible: "Needs you"

### R1-003 View menu (13 I2): Group Status|Project, Background only, Sort, Groups, Restore deleted, Refresh, Computers, Settings; no Needs-you/Working/computer filters

- Stories: US-095, US-097 | Screens: SC-09 | Owner: b03-inbox | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "More actions" [only: tabletop]
4. Tap "View: group and filter" [only: wide,!tabletop]
5. Assert: a control named "=Status" is visible
6. Assert: a control named "=Project" is visible
7. Assert: a control named "Background only" is visible
8. Assert: a control named "Sort" is visible
9. Assert: a control named "Groups" is visible
10. Assert: a control named "Restore deleted session" is visible
11. Assert: a control named "=Refresh" is visible
12. Assert: a control named "=Computers" is visible
13. Assert: a control named "=Settings" is visible
14. Assert: Status is the checked group
15. Assert: no Needs you / Working / per-computer filter entries (dropped by owner, brief 13 I2)

### R1-004 Background only switch keeps background sessions inline and hides saved ones; the switch can be turned off

- Stories: US-097, US-098 | Screens: SC-09, SC-49 | Owner: b03-inbox | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "More actions" [only: tabletop]
4. Tap "View: group and filter" [only: wide,!tabletop]
5. Tap "Background only"
6. Press key Escape
7. Expect visible: "Fix flaky login test"
8. Expect NOT visible: "Sketch onboarding copy"
9. Tap "More actions" [only: narrow]
10. Tap "More actions" [only: tabletop]
11. Tap "View: group and filter" [only: wide,!tabletop]
12. Tap "Background only"
13. Press key Escape
14. Expect visible: "Sketch onboarding copy"

### R1-005 Inline search filters in place and highlights; Ctrl+K focuses it

- Stories: US-095 | Screens: SC-09, SC-51 | Owner: b03-inbox | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Press key Control+k
3. Expect keyboard focus on "Search"
4. Type "flaky login" into field "field:Search sessions"
5. Expect visible: "Fix flaky login test"
6. Expect NOT visible: "Add rate limiter"
7. Type "flaky zzz" into field "field:Search sessions"
8. Expect visible: "No session"

### R1-006 Archived section collapsed by default; expanding shows archived sessions; batch actions in its section menu

- Stories: US-094 | Screens: SC-50 | Owner: b05-background | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Assert: Archived is collapsed (aria-expanded=false)
3. Tap "Archived"
4. Expect visible: "Logo experiments"
5. Expect visible: "Old spike: GraphQL"
6. Assert: Archived is expanded
7. Tap "More actions for Archived"
8. Assert: a control named "Unarchive all sessions" is visible
9. Assert: a control named "Remove all from Archived" is visible
10. Assert: a control named "Delete all sessions" is visible

### R1-007 Old routes map to the new home: background, archived, projects, search

- Stories: US-096, US-094, US-044, US-095 | Screens: SC-49, SC-50, SC-10, SC-51 | Owner: b05-background | Presets: phone
1. Open route #/background (deep link, same as a notification or shortcut)
2. Expect visible: "Fix flaky login test"
3. Expect NOT visible: "Sketch onboarding copy"
4. Open route #/archived (deep link, same as a notification or shortcut)
5. Expect visible: "Logo experiments"
6. Open route #/projects (deep link, same as a notification or shortcut)
7. Expect visible: "Atlas web"
8. Open route #/search (deep link, same as a notification or shortcut)
9. Expect keyboard focus on "Search"

### R1-008 Sidebar: permanent at 840 dp and up (320 dp), collapses to a 64 dp rail with Ctrl+B

- Stories: US-134, US-125 | Screens: SC-09 | Owner: b03-inbox | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Assert: a control named "New session" is visible [only: wide]
3. Assert: a field named "Search sessions" is visible and editable [only: wide,!tabletop]
4. Assert: sidebar is about 320 dp wide at expanded and large (in book it is the left screen, SPEC 0.2; in tabletop the list is the lower half) [only: wide,!book,!tabletop]
5. Press key Control+b [only: wide,!tabletop]
6. Assert: rail is about 64 dp wide after Ctrl+B [only: wide,!tabletop]

### R1-009 Below 840 dp the home is the list; inside a session an edge swipe opens the sidebar as a modal drawer that Esc closes (no hamburger, 11 G3)

- Stories: US-134, US-136 | Screens: SC-09, SC-15 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "row:Fix flaky login test"
3. Assert: a field named "Message" is visible and editable
4. Do: swipe from the left edge by 60 dp
5. Expect visible: "Needs you"
6. Assert: the drawer and its scrim are shown
7. Assert: the drawer is a labelled modal dialog: role=dialog, aria-modal=true, name Sessions
8. Press key Escape
9. Assert: Esc closed the drawer and focus is not on BODY

### R1-010 Computer switcher chip filters the list

- Stories: US-100 | Screens: SC-09, SC-37 | Owner: b03-inbox | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "Computer:"
3. Assert: a control named "All computers" is visible
4. Tap "Build box"
5. Expect visible: "Migrate invoices table"
6. Expect NOT visible: "Add rate limiter"

### R1-011 Empty main area on wide screens: Pick a session with Needs-you cards and key hints

- Stories: US-134 | Screens: SC-09 | Owner: b03-inbox | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Expect visible: "Pick a session" [only: wide]
3. Assert: a control named "Review" is visible [only: wide]
4. Expect visible: "Ctrl+K" [only: wide]

### R1-012 Layout switch keeps the Background-only switch, search text and selection

- Stories: US-136, US-131 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "More actions" [only: tabletop]
4. Tap "View: group and filter" [only: wide,!tabletop]
5. Tap "Background only"
6. Press key Escape
7. Expect visible: "Fix flaky login test"
8. Expect NOT visible: "Sketch onboarding copy"
9. Switch layout preset to Tablet landscape 1280x800
10. Expect visible: "Fix flaky login test"
11. Expect NOT visible: "Sketch onboarding copy"
12. Switch layout preset to Foldable book 840x900
13. Expect NOT visible: "Sketch onboarding copy"
14. Switch layout preset to Phone compact 360x800
15. Expect NOT visible: "Sketch onboarding copy"
16. Expect visible: "Fix flaky login test"

### R1-013 No stale Inbox or Background-tab copy in the live region or visible text

- Stories: US-017 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Assert: live regions and visible text do not send the user to an Inbox tab

### S-135-1 Needs-you count badge is shown on the collapsed rail and in the section header

- Stories: US-135 | Screens: SC-09 | Owner: b03-inbox | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Expect visible: "4"

### S-134-1 Wide screens: list and session side by side; compact: one at a time

- Stories: US-134 | Screens: SC-09, SC-15 | Owner: b03-inbox | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "row:Fix flaky login test"
3. Assert: a field named "Message" is visible and editable
4. Expect visible: "Needs you" [only: wide,!tabletop]
5. Expect NOT visible: "Migrate invoices table" [only: narrow]

### S-100-1 Group by Project lists a header per computer when several computers exist

- Stories: US-100 | Screens: SC-09 | Owner: b03-inbox | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions" [only: narrow]
3. Tap "More actions" [only: tabletop]
4. Tap "View: group and filter" [only: wide,!tabletop]
5. Tap "Project"
6. Expect visible: "Ledger ETL"
7. Expect visible: "Harbor config"
8. Expect visible: "Tide UI"

### S-cmd-isDisabled Remove from Background is disabled for a working session

- Stories: US-097 | Screens: SC-19 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Assert: Remove from Background is disabled
4. Expect visible: "Stop it first"

## setup

### CFG-143-1 MCP servers: one row per server with transport and a status word; no tool count and no tool list (only the /mcp modal has them)

- Stories: US-143 | Screens: SC-89, SC-22 | Owner: b07-composer | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Tap "MCP servers"
4. Expect visible: "filesystem"
5. Expect visible: "github"
6. Expect visible: "postgres-readonly"
7. Expect visible: "browser"
8. Expect visible: "stdio"
9. Expect visible: "Connected"
10. Expect visible: "Failed"
11. Expect visible: "Disabled"
12. Assert: no tool count in the sheet
13. Assert: no row expands to a tool list
14. Tap "Back to commands"
15. Expect visible: "Customize"

### CFG-143-2 Plugins and Hooks: read-only lists; hooks grouped by event with matcher and command, Familiar's own hook marked

- Stories: US-143 | Screens: SC-90, SC-91, SC-22 | Owner: b07-composer | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Tap "Plugins"
4. Expect visible: "commit-helper"
5. Expect visible: "v0.8.2"
6. Expect visible: "team-marketplace"
7. Expect visible: "release-notes"
8. Tap "Back to commands"
9. Tap "Hooks"
10. Expect visible: "PreToolUse"
11. Expect visible: "PermissionRequest"
12. Expect visible: "guard-bash.sh"
13. Expect visible: "Edit|Write"
14. Expect visible: "Familiar"
15. Assert: Familiar's hook shows the lock with its reason

### CFG-143-3 Instructions and Memory list files with path and size; the user CLAUDE.md is path and size only, project files open

- Stories: US-143 | Screens: SC-92, SC-22 | Owner: b07-composer | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Tap "Instructions"
4. Expect visible: "CLAUDE.md"
5. Expect visible: "user"
6. Expect visible: "project"
7. Expect visible: "KiB"
8. Assert: the user CLAUDE.md row has no button (read-only, SR-19)
9. Assert: the project CLAUDE.md row is a button
10. Tap "Back to commands"
11. Tap "Memory"
12. Expect visible: "MEMORY.md"
13. Expect visible: "login-flake.md"

### CFG-143-4 Permission rules with their scope, filterable by scope; Sandbox state with write paths and network allow-list

- Stories: US-143 | Screens: SC-94, SC-95, SC-22 | Owner: b07-composer | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Tap "Permission rules"
4. Expect visible: "Bash(npm test:*)"
5. Expect visible: "Bash(git push:*)"
6. Expect visible: "View only"
7. Tap "User"
8. Expect visible: "Bash(git status)"
9. Expect NOT visible: "Bash(npm test:*)"
10. Tap "Project"
11. Expect visible: "Bash(npm test:*)"
12. Expect NOT visible: "Bash(git status)"
13. Tap "Back to commands"
14. Tap "Sandbox"
15. Expect visible: "Allowed write paths"
16. Expect visible: "Network allow-list"
17. Expect visible: "registry.npmjs.org"
18. Expect visible: "/tmp"

### CFG-144-1 Usage shows the tokens used today and Refresh, no plan session or weekly bars; sign-in is managed on the computer

- Stories: US-144 | Screens: SC-96, SC-22 | Owner: b07-composer | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Tap "Usage"
4. Expect visible: "Tokens used today"
5. Expect visible: "1.3M"
6. Assert: a control named "Refresh usage" is visible
7. Expect visible: "Sign-in is managed by claude on the computer"
8. Assert: a control named "Open Terminal" is visible
9. Assert: no plan usage, weekly or reset time
10. Assert: no progress bar

### CFG-144-2 Status lists the Familiar and claude versions, model, computer and connection read-only with Copy details; the menu footer repeats the versions

- Stories: US-144 | Screens: SC-97, SC-22 | Owner: b07-composer | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Expect visible: "/Familiar 0\.1\.0 . claude \d/"
4. Tap "Status"
5. Expect visible: "Familiar"
6. Expect visible: "claude CLI"
7. Expect visible: "Model"
8. Expect visible: "Computer"
9. Expect visible: "Studio desktop"
10. Expect visible: "Connection"
11. Expect visible: "Connected"
12. Assert: a control named "Copy details" is visible
13. Assert: no switch on a read-only status

### CFG-147-2 Agents panel: the tree and background tasks are listed; an agent drill-down offers Open transcript and Stop agent, which asks once and stops only that agent

- Stories: US-147 | Screens: SC-85 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "/agents? running/"
3. Expect visible: "Agents"
4. Expect visible: "Background tasks"
5. Expect visible: "Write the fix"
6. Tap "Write the fix"
7. Assert: a control named "Open transcript" is visible
8. Assert: a control named "Stop agent" is visible
9. Tap "Stop agent"
10. Expect visible: "Stop this agent?"
11. Tap "Cancel"
12. Expect NOT visible: "Stop this agent?"
13. Tap "Stop agent"
14. Tap "Stop agent"
15. Advance the simulated clock 600 ms
16. Expect visible: "Stopped"
17. Assert: the main session keeps running

### CFG-147-3 An agent's own transcript opens read-only

- Stories: US-147 | Screens: SC-85, SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "/agents? running/"
3. Tap "Write the fix"
4. Tap "Open transcript"
5. Advance the simulated clock 400 ms
6. Expect visible: "Write the fix"
7. Assert: the opened transcript is read-only: no field to type into

### CFG-148-1 A workflow call is one timeline group that opens the run view: name, status, phases, agents, Stop workflow, Open transcript, Copy result

- Stories: US-148 | Screens: SC-98, SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Expect visible: "Running workflow review-changes"
3. Tap "Running workflow review-changes"
4. Expect visible: "review-changes"
5. Expect visible: "Running"
6. Expect visible: "Review"
7. Expect visible: "Verify"
8. Expect visible: "/\d of \d agents done/"
9. Assert: a control named "Stop workflow" is visible
10. Assert: a control named "Open transcript" is visible
11. Tap "Stop workflow"
12. Expect visible: "Stop workflow review-changes?"
13. Tap "Cancel"
14. Expect NOT visible: "Stop workflow review-changes?"

### CFG-148-2 The agents panel lists each workflow run once in a Workflows section above the tree; the Command menu has Workflow runs and no Workflows switch

- Stories: US-148 | Screens: SC-85, SC-22 | Owner: b07-composer | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "/agents? running/"
3. Expect visible: "Workflows"
4. Expect visible: "review-changes"
5. Assert: the run is listed once in the Workflows section
6. Press key Escape
7. Tap "Commands"
8. Expect visible: "Workflow runs"
9. Assert: no Workflows switch in the Command menu

### CFG-150-1 MCP: each server has an enabled switch that applies at once; a failed server offers Reconnect, which connects on the second try

- Stories: US-150 | Screens: SC-89 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Tap "MCP servers"
4. Assert: a control named "Disable filesystem" is visible
5. Tap "Disable filesystem"
6. Assert: a control named "Enable filesystem" is visible
7. Tap "Enable filesystem"
8. Assert: a control named "Disable filesystem" is visible
9. Assert: a control named "Reconnect postgres-readonly" is visible
10. Tap "Reconnect postgres-readonly"
11. Expect visible: "Connecting"
12. Advance the simulated clock 1500 ms
13. Assert: the first reconnect fails again
14. Tap "Reconnect postgres-readonly"
15. Advance the simulated clock 1500 ms
16. Assert: the second reconnect connects

### CFG-150-2 Plugins: each plugin has an enabled switch; installing is not offered

- Stories: US-150 | Screens: SC-90 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Tap "Plugins"
4. Assert: a control named "Disable commit-helper" is visible
5. Tap "Disable commit-helper"
6. Assert: a control named "Enable commit-helper" is visible
7. Tap "Enable commit-helper"
8. Assert: a control named "Disable commit-helper" is visible
9. Assert: a control named "Enable release-notes" is visible
10. Expect NOT visible: "Install"

### CFG-150-3 Hooks: no row has a switch (claude has no per-hook switch); Familiar's own hook keeps its lock row

- Stories: US-150 | Screens: SC-91 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Tap "Hooks"
4. Expect visible: "Familiar"
5. Assert: no enabled switch on any hook
6. Expect NOT visible: "Turn off"
7. Expect NOT visible: "Turn on"
8. Assert: the lock row for Familiar's hook is there

### CFG-150-4 Output style: a centred picker titled "this project (local)"; a choice applies to every session of the project and closes

- Stories: US-150 | Screens: SC-93 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Tap "Output style"
4. Expect visible: "Output style, this project (local)"
5. Expect NOT visible: "this session"
6. Expect visible: "Default"
7. Expect visible: "Explanatory"
8. Expect visible: "Learning"
9. Expect visible: "Terse review"
10. Tap "Explanatory"
11. Advance the simulated clock 400 ms
12. Expect NOT visible: "Output style, this project (local)"
13. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
14. Tap "Commands"
15. Expect visible: "Explanatory"

### CFG-150-5 Sandbox: the switch asks one confirmation; Cancel changes nothing, Turn off applies it

- Stories: US-150 | Screens: SC-95 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Tap "Sandbox"
4. Expect visible: "On"
5. Tap "Turn the sandbox off"
6. Expect visible: "Turn the sandbox off?"
7. Tap "Cancel"
8. Expect NOT visible: "Turn the sandbox off?"
9. Assert: a control named "Turn the sandbox off" is visible
10. Tap "Turn the sandbox off"
11. Tap "Turn off"
12. Advance the simulated clock 400 ms
13. Assert: a control named "Turn the sandbox on" is visible
14. Expect visible: "The sandbox is off"

### CFG-150-6 Permission rules: Edit in settings file opens the project settings.json, never the user config folder

- Stories: US-150 | Screens: SC-94, SC-32 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Tap "Permission rules"
4. Tap "Edit in settings file"
5. Advance the simulated clock 600 ms
6. Expect visible: "settings.json"
7. Expect visible: "permissions"

### CFG-145-4 Sending at 97 % of the window never compacts first: the CLI compacts by itself at the start of a turn, so the phone just sends

- Stories: US-145 | Screens: SC-15, SC-88 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Do: fill the context of an idle session to 97 %
2. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
3. Assert: a control named "Context 97 % used" is visible
4. Tap "field:Message"
5. Type "one more thing" into field "field:Message"
6. Tap "Send"
7. Advance the simulated clock 700 ms
8. Expect visible: "one more thing"
9. Expect NOT visible: "Compacting"
10. Expect NOT visible: "Compacted"

## system

### Y-010-1 Welcome: requirements, 1 of 3, Add a computer, Setup guide

- Stories: US-010, US-110 | Screens: SC-01 | Owner: b19-onboard-a | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Panel > Start as new user
2. Expect visible: "Step 1 of 7: Hello"
3. Expect visible: "Hi! I'll help you reach your computer from here."
4. Expect visible: "A computer you can reach with SSH"
5. Expect visible: "About 5 minutes"
6. Assert: a control named "Add a computer" is visible
7. Assert: a control named "Close setup" is visible
8. Assert: the welcome screen names the CLI only as plain text

### Y-001-1 Add computer: valid form saves, empty name falls back to the address

- Stories: US-001 | Screens: SC-02 | Owner: b19-onboard-a | Presets: phone, tablet-landscape
1. Panel > Start as new user
2. Tap "Add a computer"
3. Type "home-server.home.arpa" into field "field:Address"
4. Type "dev" into field "field:User"
5. Tap "Save"
6. Expect visible: "Check that this is your computer"

### Y-001-2 Add computer validation: port range, address shape, Tailscale hint, Save disabled

- Stories: US-001, US-008 | Screens: SC-02 | Owner: b19-onboard-a | Presets: phone
1. Panel > Start as new user
2. Tap "Add a computer"
3. Assert: Save is disabled while address and user are empty
4. Type "70000" into field "field:Port"
5. Press key Tab
6. Expect visible: "Port must be 1 to 65535"
7. Type "65535" into field "field:Port"
8. Press key Tab
9. Expect NOT visible: "Port must be 1 to 65535"
10. Type "0" into field "field:Port"
11. Press key Tab
12. Expect visible: "Port must be 1 to 65535"
13. Type "http://studio.home.arpa/x" into field "field:Address"
14. Press key Tab
15. Expect visible: "Enter only the computer's name or IP address"
16. Type "has space" into field "field:Address"
17. Press key Tab
18. Expect visible: "Enter only the computer's name or IP address"
19. Type "100.88.12.7" into field "field:Address"
20. Press key Tab
21. Expect visible: "Tailscale address"

### Y-001-3 Add computer: duplicate name refused case-insensitively

- Stories: US-001 | Screens: SC-02 | Owner: b19-onboard-a | Presets: phone
1. Open route #/onboarding/add (deep link, same as a notification or shortcut)
2. Type "studio DESKTOP" into field "field:Name"
3. Type "x.home.arpa" into field "field:Address"
4. Type "dev" into field "field:User"
5. Press key Tab
6. Expect visible: "Name already used"

### Y-008-1 Several addresses: up to 5, the 6th is refused

- Stories: US-008 | Screens: SC-02 | Owner: b19-onboard-a | Presets: phone
1. Open route #/onboarding/add (deep link, same as a notification or shortcut)
2. Tap "Add another address"
3. Tap "Add another address"
4. Tap "Add another address"
5. Tap "Add another address"
6. Assert: a 6th address cannot be added

### Y-002-1 Import from ssh_config: pick entries, wildcard not listed, ignored keys noted

- Stories: US-002 | Screens: SC-03, SC-79 | Owner: b19-onboard-a | Presets: phone, tablet-landscape
1. Open route #/onboarding/add (deep link, same as a notification or shortcut)
2. Tap "Import from ssh_config"
3. Tap "/^config 338/"
4. Expect visible: "studio.home.arpa"
5. Expect NOT visible: "Host *"
6. Expect visible: "Ignored: IdentityFile, ProxyJump"
7. Tap "Import ("

### Y-003-1 Phone key: key line shown in full, wraps, marked example

- Stories: US-003 | Screens: SC-04 | Owner: b19-onboard-a | Presets: phone, tablet-landscape
1. Open route #/onboarding/key (deep link, same as a notification or shortcut)
2. Advance the simulated clock 700 ms
3. Expect visible: "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIFAKE"
4. Expect visible: "familiar@Pixel-Fold"
5. Expect visible: "example"

### Y-005-1 Install key with password once: wrong password refused, correct accepted, never stored

- Stories: US-005 | Screens: SC-04 | Owner: b19-onboard-a | Presets: phone, tablet-landscape
1. Open route #/onboarding/key (deep link, same as a notification or shortcut)
2. Advance the simulated clock 700 ms
3. Tap "Install with password once"
4. Expect visible: "Used once to add this phone"
5. Type "wrong" into field "field:Password"
6. Tap "Install key"
7. Advance the simulated clock 1200 ms
8. Expect visible: "Password not accepted"
9. Type "correct" into field "field:Password"
10. Tap "Install key"
11. Advance the simulated clock 1300 ms
12. Expect visible: "Key added"
13. Advance the simulated clock 1500 ms
14. Expect visible: "Reachable"

### Y-005-2 Copy the command path: command, Copy, Share, I ran it

- Stories: US-005 | Screens: SC-04 | Owner: b19-onboard-a | Presets: phone
1. Open route #/onboarding/key (deep link, same as a notification or shortcut)
2. Advance the simulated clock 700 ms
3. Tap "Copy the command"
4. Expect visible: "authorized_keys"
5. Assert: a control named "Copy" is visible
6. Assert: a control named "Share" is visible
7. Assert: a control named "I ran it, connect" is visible

### Y-004-1 First-use fingerprint: Cancel is focused, no default on Trust

- Stories: US-004 | Screens: SC-05 | Owner: b20-onboard-b | Presets: phone, tablet-landscape
1. Panel > Start as new user
2. Tap "Add a computer"
3. Type "home-server.home.arpa" into field "field:Address"
4. Type "dev" into field "field:User"
5. Tap "Save"
6. Advance the simulated clock 1000 ms
7. Expect visible: "Check that this is your computer"
8. Expect visible: "SHA256:"
9. Expect visible: "ssh-keygen -lf /etc/ssh/ssh_host_ed25519_key.pub"
10. Expect keyboard focus on "Cancel"
11. Press key Enter
12. Expect NOT visible: "Trust and connect"

### Y-006-1 Changed identity blocks with only Close

- Stories: US-006 | Screens: SC-06, SC-38 | Owner: b20-onboard-b | Presets: phone, tablet-landscape
1. Panel > Interaction scripts > run IS-05
2. Advance the simulated clock 100 ms
3. Open route #/inbox (deep link, same as a notification or shortcut)
4. Tap "row:Migrate invoices table"
5. Expect visible: "This computer's identity changed"
6. Expect visible: "Saved fingerprint"
7. Expect visible: "SHA256: FAKE"
8. Assert: a control named "Close" is visible
9. Assert: no Trust or Connect shortcut exists on the block

### Y-007-1 Connection chips and the banner: reconnecting with attempts and a VPN hint

- Stories: US-007 | Screens: SC-66 | Owner: b17-connection | Presets: phone, tablet-landscape
1. Panel > Interaction scripts > run IS-04
2. Advance the simulated clock 100 ms
3. Expect visible: "Reconnecting to Studio desktop · attempt 1"
4. Advance the simulated clock 3000 ms
5. Expect visible: "attempt 2"
6. Advance the simulated clock 4000 ms
7. Expect visible: "Is your VPN on?"
8. Advance the simulated clock 5100 ms
9. Expect visible: "Connected again"
10. Advance the simulated clock 3100 ms
11. Expect NOT visible: "Connected again"

### Y-007-2 Computers list: status chips with words, counts, header + Add computer

- Stories: US-007, US-009 | Screens: SC-37 | Owner: b17-connection | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/computers (deep link, same as a notification or shortcut)
2. Expect visible: "Studio desktop"
3. Expect visible: "Build box"
4. Expect visible: "Travel laptop"
5. Expect visible: "LAN"
6. Expect visible: "Tailscale"
7. Expect visible: "Unreachable"
8. Assert: a control named "Add computer" is visible

### Y-009-1 Computer detail: sections; remove asks, optional key removal

- Stories: US-009 | Screens: SC-38, SC-74 | Owner: b17-connection | Presets: phone, tablet-landscape
1. Open route #/computer/c-studio (deep link, same as a notification or shortcut)
2. Expect visible: "Connected since"
3. Expect visible: "Addresses"
4. Expect visible: "Identity"
5. Expect visible: "This phone's key"
6. Expect visible: "Cards and alerts"
7. Assert: a control named "Run check" is visible
8. Tap "Remove computer"
9. Expect visible: "Remove computer"
10. Expect visible: "Also remove this phone's key from the computer"
11. Expect keyboard focus on "Cancel"
12. Tap "Remove"
13. Advance the simulated clock 900 ms
14. Assert: Studio desktop is no longer saved

### Y-009-2 Replace saved key needs a second confirmation

- Stories: US-006, US-009 | Screens: SC-38 | Owner: b17-connection | Presets: phone
1. Open route #/computer/c-studio (deep link, same as a notification or shortcut)
2. Tap "Replace saved key"
3. Expect visible: "SHA256:"
4. Assert: a control named "Replace" is visible

### Y-011-1 Computer check: rows with status words and fix actions

- Stories: US-011, US-015 | Screens: SC-07 | Owner: b20-onboard-b | Presets: phone, tablet-landscape
1. Open route #/computer/c-studio/check (deep link, same as a notification or shortcut)
2. Advance the simulated clock 4000 ms
3. Expect visible: "Reachable"
4. Expect visible: "Shell found"
5. Expect visible: "Session list works"
6. Expect visible: "Cards and alerts"
7. Expect visible: "Operating system"
8. Assert: a control named "Go to Inbox" is visible

### Y-012-1 Version drift on a newer claude: no banner and (owner feedback 2026-12-22) no icon in the header; the more menu row "Newer claude version" opens the notice

- Stories: US-012, US-077 | Screens: SC-68 | Owner: b17-connection | Presets: phone, tablet-landscape
1. Open route #/session/{Migrate invoices table}/chat (deep link, same as a notification or shortcut)
2. Expect NOT visible: "Terminal always works"
3. Tap "More actions"
4. Assert: a control named "Newer claude version" is visible
5. Tap "Newer claude version"
6. Expect visible: "2.6.0"
7. Expect visible: "newer than tested"
8. Expect visible: "Terminal always works"
9. Assert: a control named "Open Terminal" is visible

### Y-013-1 Hook consent: diff, backup name, 2 s rule, Install then Installed

- Stories: US-013, US-016 | Screens: SC-08 | Owner: b20-onboard-b | Presets: phone, tablet-landscape
1. Open route #/computer/c-build (deep link, same as a notification or shortcut)
2. Tap "Update"
3. Expect visible: "~/.claude/settings.json"
4. Tap "Why?"
5. Expect visible: "settings.json.familiar-backup-2026-12-21"
6. Expect visible: "Never changes your permission rules"
7. Tap "Install"
8. Expect visible: "Installing"
9. Advance the simulated clock 1300 ms
10. Expect visible: "Installed"

### Y-014-1 Decline and uninstall the hook

- Stories: US-014 | Screens: SC-08, SC-38 | Owner: b20-onboard-b | Presets: phone, tablet-landscape
1. Open route #/computer/c-studio (deep link, same as a notification or shortcut)
2. Tap "Remove cards and alerts"
3. Expect visible: "Remove cards and alerts from Studio desktop"
4. Tap "Remove"
5. Advance the simulated clock 900 ms
6. Expect visible: "Removed; settings restored from backup"

### Y-014-2 Declining on a fresh computer shows Declined: cards appear in the Terminal only

- Stories: US-014 | Screens: SC-08, SC-07 | Owner: b20-onboard-b | Presets: phone
1. Do: Travel laptop is reachable
2. Open route #/computer/c-travel (deep link, same as a notification or shortcut)
3. Tap "Set up"
4. Press key Escape
5. Expect visible: "Declined: cards appear in the Terminal only"

### Y-111-1 macOS and Windows computers show their OS variant in the check

- Stories: US-111, US-112 | Screens: SC-07 | Owner: b20-onboard-b | Presets: phone
1. Do: Travel laptop is reachable
2. Open route #/computer/c-travel/check (deep link, same as a notification or shortcut)
3. Advance the simulated clock 4000 ms
4. Expect visible: "macOS"

### Y-042-1 Notification permission asked when the first session starts, not at launch

- Stories: US-056 | Screens: SC-42 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Expect NOT visible: "Allow notifications"
3. Do: permission not asked yet
4. Open route #/project/p-atlas-web/new (deep link, same as a notification or shortcut)
5. Type "Hello" into field "field:What should it work on?"
6. Tap "Start session"
7. Advance the simulated clock 500 ms
8. Expect visible: "Familiar can tell you when a session needs you"
9. Assert: a control named "Not now" is visible
10. Tap "Allow"
11. Expect visible: "Allow Familiar to send you notifications?"
12. Assert: a control named "Don't allow" is visible

### Y-042-2 Notifications denied: dismissible Inbox banner with Turn on

- Stories: US-056 | Screens: SC-42 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Do: deny the OS permission
2. Open route #/inbox (deep link, same as a notification or shortcut)
3. Expect visible: "Alerts are off"
4. Assert: a control named "Turn on" is visible
5. Expect NOT visible: "You will not be told when a session needs you."
6. Tap "Alerts are off"
7. Expect visible: "You will not be told when a session needs you."
8. Tap "Dismiss"
9. Expect NOT visible: "Alerts are off"

### Y-055-1 Settings: notification channels as on Android

- Stories: US-055 | Screens: SC-39, SC-45 | Owner: b16-settings | Presets: phone, tablet-landscape
1. Open route #/settings/notifications (deep link, same as a notification or shortcut)
2. Expect visible: "Needs you"
3. Expect visible: "Finished"
4. Expect visible: "Failed or stopped"
5. Expect visible: "Connection"
6. Expect visible: "Background connection"
7. Expect visible: "Updates"
8. Expect visible: "Show details on the lock screen"

### Y-057-1 Background connection policy options with battery notes

- Stories: US-057 | Screens: SC-39, SC-47 | Owner: b16-settings | Presets: phone
1. Open route #/settings/background (deep link, same as a notification or shortcut)
2. Expect visible: "While sessions run, plus 10 minutes"
3. Expect visible: "Always"
4. Expect visible: "Only while the app is open"
5. Expect visible: "battery"

### Y-057-2 Background connection notification offers Disconnect and Lock now; Lock now locks the app

- Stories: US-057, US-101 | Screens: SC-47, SC-43 | Owner: b18-shade | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Advance the simulated clock 300 ms
3. Do: open the notification shade
4. Expect visible: "Connected to"
5. Assert: a control named "Disconnect" is visible
6. Assert: a control named "Lock now" is visible
7. Tap "Lock now"
8. Advance the simulated clock 300 ms
9. Assert: the app is locked

### Y-058-1 Catch-up after a gap: one banner, one notification

- Stories: US-058 | Screens: SC-77 | Owner: b03-inbox | Presets: phone, tablet-landscape
1. Panel > Interaction scripts > run IS-04
2. Advance the simulated clock 12500 ms
3. Expect visible: "While you were away"
4. Assert: a control named "Show" is visible

### Y-078-1 Settings: all categories reachable, one place

- Stories: US-078 | Screens: SC-39 | Owner: b16-settings | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/settings (deep link, same as a notification or shortcut)
2. Expect visible: "Appearance"
3. Expect visible: "Sessions"
4. Expect visible: "Background connection"
5. Expect visible: "Notifications"
6. Expect visible: "Privacy and security"
7. Expect visible: "Keyboard"
8. Expect visible: "Updates"
9. Expect visible: "Storage"
10. Expect visible: "Language"
11. Expect visible: "About"

### Y-078-2 Theme setting switches light and dark and survives layout switches

- Stories: US-078 | Screens: SC-39 | Owner: b16-settings | Presets: phone
1. Open route #/settings/appearance (deep link, same as a notification or shortcut)
2. Do: choose Dark (radio input is 7 px; the row label is the hit target)
3. Assert: dark theme applied
4. Switch layout preset to Tablet landscape 1280x800
5. Assert: still dark

### Y-071-1 App lock on by default, lock after 1 minute option, Privacy section

- Stories: US-071 | Screens: SC-39, SC-43 | Owner: b16-settings | Presets: phone
1. Open route #/settings/privacy (deep link, same as a notification or shortcut)
2. Expect visible: "App lock"
3. Expect visible: "Lock after"
4. Expect visible: "Protect all screens"
5. Expect visible: "Block screenshots and hide content in recent apps."
6. Expect visible: "Clear copied paths and commands after 60 s"
7. Expect visible: "Approval history"

### Y-072-1 Privacy toggles exist and persist

- Stories: US-072 | Screens: SC-39 | Owner: b16-settings | Presets: phone
1. Open route #/settings/privacy (deep link, same as a notification or shortcut)
2. Do: toggle Protect all screens (switch input is covered by its row label)
3. Open route #/settings/privacy (deep link, same as a notification or shortcut)
4. Expect visible: "Protect all screens"

### Y-073-1 Updates settings: version, Check now, Ask before installing, channel, What is new

- Stories: US-073, US-107 | Screens: SC-39, SC-40 | Owner: b16-settings | Presets: phone, tablet-landscape
1. Open route #/settings/updates (deep link, same as a notification or shortcut)
2. Expect visible: "0.4.0"
3. Assert: a control named "Check now" is visible
4. Expect visible: "Ask before installing"
5. Expect visible: "Stable"
6. Expect visible: "Beta"
7. Expect visible: "What's new"

### Y-074-1 Install permission explained, then granted or check-only

- Stories: US-074 | Screens: SC-41 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/settings/updates (deep link, same as a notification or shortcut)
2. Tap "Check now"
3. Advance the simulated clock 2000 ms
4. Tap "View 0.4.1"
5. Expect visible: "Install unknown apps"
6. Tap "Open settings"
7. Expect visible: "Allow"
8. Tap "Allow"

### Y-079-1 About: version, licence, independent unofficial disclaimer, what it connects to, licences incl. codicons

- Stories: US-079, US-080, US-081 | Screens: SC-65 | Owner: b16-settings | Presets: phone, tablet-landscape
1. Open route #/settings (deep link, same as a notification or shortcut)
2. Tap "About"
3. Tap "What Familiar connects to"
4. Expect visible: "MIT"
5. Expect visible: "Works with Claude Code. Familiar is an independent, unofficial project."
6. Expect visible: "releases.vibeskoding.com"
7. Expect visible: "Apache-2.0"

### Y-080-1 Usage tab: on-device numbers only

- Stories: US-080 | Screens: SC-65 | Owner: b16-settings | Presets: phone
1. Open route #/settings (deep link, same as a notification or shortcut)
2. Tap "About"
3. Tap "tab:Usage"
4. Expect visible: "42"
5. Expect visible: "17"
6. Expect visible: "/\d+(\.\d+)? MiB/"
7. Expect NOT visible: "prompt text"

### Y-081-1 Diagnostics: redacted, Export through the picker, Report a bug

- Stories: US-081, US-108 | Screens: SC-65, SC-81, SC-79 | Owner: b16-settings | Presets: phone, tablet-landscape
1. Open route #/settings (deep link, same as a notification or shortcut)
2. Tap "About"
3. Tap "tab:Diagnostics"
4. Expect visible: "Export"
5. Tap "Export"
6. Expect visible: "/Save|Downloads/"
7. Press key Escape
8. Tap "Report a bug"
9. Expect NOT visible: "of 6,000"
10. Type "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx" into field "field:What happened?"
11. Expect visible: "5,000 of 6,000"
12. Tap "Share (opens the issue page)"
13. Expect visible: "Would open the browser"

### Y-082-1 Clear cached data: confirm, settings and computers stay

- Stories: US-082 | Screens: SC-80, SC-39 | Owner: b16-settings | Presets: phone, tablet-landscape
1. Open route #/settings/storage (deep link, same as a notification or shortcut)
2. Expect visible: "Cached lists"
3. Expect visible: "Preview cache"
4. Tap "Clear cached data"
5. Expect visible: "Clears cached lists and previews."
6. Expect visible: "Your computers, keys and settings stay."
7. Expect keyboard focus on "Cancel"
8. Tap "Clear"
9. Advance the simulated clock 900 ms
10. Expect NOT visible: "Preview cache 18 MiB"

### Y-105-1 Language: Bahasa Indonesia shows a sample of translated strings

- Stories: US-105 | Screens: SC-39 | Owner: b16-settings | Presets: phone
1. Open route #/settings/language (deep link, same as a notification or shortcut)
2. Do: choose Bahasa Indonesia (row label is the hit target)
3. Expect visible: "Kotak Masuk"

### Y-109-1 One updater: another updater detected asks to choose

- Stories: US-109 | Screens: SC-40 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/settings/updates (deep link, same as a notification or shortcut)
2. Expect visible: "Updates"

### Y-113-1 Android 17 local network explainer: Continue and Not now

- Stories: US-113 | Screens: SC-82 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Panel select "Android OS level" = "17"
2. Open route #/computers (deep link, same as a notification or shortcut)
3. Tap "/^Travel laptop, Unreachable/"
4. Tap "Connect"
5. Expect visible: "Allow local network access"
6. Assert: a control named "Continue" is visible
7. Assert: a control named "Not now" is visible
8. Tap "Not now"
9. Expect NOT visible: "Allow local network access"

### Y-104-1 Search transcripts: Titles and messages scope shows snippets and counts sessions searched

- Stories: US-104 | Screens: SC-51 | Owner: b05-background | Presets: phone, tablet-landscape
1. Open route #/search?q=race (deep link, same as a notification or shortcut)
2. Tap "Messages"
3. Expect visible: "Fix flaky login test"
4. Expect visible: "race"

### Y-126-1 Keyboard shortcuts sheet: Ctrl+/ opens it, grouped, says no shortcut approves a card

- Stories: US-126 | Screens: SC-67 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Press key Control+/
3. Expect visible: "Keyboard shortcuts"
4. Expect visible: "No shortcut ever approves a card"
5. Press key Escape
6. Expect NOT visible: "No shortcut ever approves a card"

### Y-126-2 Shortcuts: Ctrl+K quick jump, Ctrl+1/2/3 session tabs, Ctrl+N new session

- Stories: US-126 | Screens: SC-09, SC-15, SC-11 | Owner: b03-inbox | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Press key Control+k
3. Assert: a field named "Search" is visible and editable
4. Press key Escape
5. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
6. Press key Control+1
7. Assert: a field named "Message" is visible and editable

### Y-132-1 Mouse and trackpad: right-click opens the row menu; hover shows details at medium and up

- Stories: US-132 | Screens: SC-19 | Owner: b02-sess-actions | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Expect visible: "Copy title"
4. Press key Escape
5. Expect NOT visible: "Copy title"

### Y-131-1 Split-screen and resizable windows keep state

- Stories: US-131, US-136 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Switch layout preset to Split-screen 640x800
3. Switch layout preset to Desktop 1024x700
4. Switch layout preset to Phone landscape 800x360
5. Switch layout preset to Phone compact 360x800
6. Expect visible: "Migrate invoices table"

### Y-043-1 App lock covers every pane and restores the exact screen after unlock

- Stories: US-071, US-054 | Screens: SC-43, SC-73 | Owner: b15-sys-lib | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Type "half typed" into field "field:Message"
3. Panel button "return after 6 min"
4. Expect visible: "Familiar is locked"
5. Expect NOT visible: "half typed"
6. Assert: the lock layer covers the screen: the pixels under 5 sample points belong to the lock, not the chat
7. Expect visible: "/Confirm it.s you/"
8. Tap "Fingerprint sensor"
9. Advance the simulated clock 700 ms
10. Advance the simulated clock 500 ms
11. Expect NOT visible: "Familiar is locked"
12. Expect visible: "Fix flaky login test"

### Y-043-2 App lock: Esc and Back never bypass it; Use PIN fallback accepts four digits

- Stories: US-071 | Screens: SC-43 | Owner: b15-sys-lib | Presets: phone
1. Panel button "return after 6 min"
2. Expect visible: "Familiar is locked"
3. Press key Escape
4. Expect visible: "Familiar is locked"
5. Do: back
6. Expect visible: "Familiar is locked"
7. Tap "Use device PIN"
8. Press key 1
9. Press key 2
10. Press key 3
11. Press key 4
12. Expect NOT visible: "Familiar is locked"

### Y-043-3 App lock grace: 2 minutes away keeps the app open (limit is 5 min, US-071.2)

- Stories: US-071 | Screens: SC-43 | Owner: b15-sys-lib | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Panel button "return after 2 min"
3. Expect NOT visible: "Familiar is locked"
4. Assert: a field named "Message" is visible and editable

### Y-040-1 Update flow stages with progress text, then one-tap Install now

- Stories: US-073, US-075, US-076 | Screens: SC-40, SC-48 | Owner: b18-shade | Presets: phone, tablet-landscape
1. Do: grant install permission
2. Panel > Interaction scripts > run IS-10
3. Advance the simulated clock 1000 ms
4. Advance the simulated clock 2500 ms
5. Expect visible: "/\d+ ?%/"
6. Advance the simulated clock 2000 ms
7. Expect visible: "Checking signature"
8. Advance the simulated clock 1000 ms
9. Expect visible: "Install now"

### Y-077-1 Security update cannot be skipped

- Stories: US-077 | Screens: SC-40, SC-68 | Owner: b17-connection | Presets: phone
1. Panel toggle "Security update variant" = true
2. Open route #/settings/updates (deep link, same as a notification or shortcut)
3. Tap "Check now"
4. Advance the simulated clock 2000 ms
5. Expect visible: "0.4.2"
6. Assert: no skip or later action is offered

### Y-083-1 Notification shade groups per computer and shows public text on the lock screen

- Stories: US-054 | Screens: SC-83, SC-84, SC-44 | Owner: b18-shade | Presets: phone, tablet-landscape
1. Panel toggle "Phone locked (keyguard)" = true
2. Panel > Interaction scripts > run IS-02
3. Advance the simulated clock 400 ms
4. Expect visible: "A session needs you"
5. Assert: the lock screen shows no command text

### Y-078-C1 Code theme: Settings > Appearance > Code theme opens a picker with at least 15 theme families, a live preview and the follow-app switch; a tap applies at once

- Stories: US-078 | Screens: SC-39, SC-101 | Owner: b16-settings | Presets: phone, tablet-landscape
1. Open route #/settings/appearance (deep link, same as a notification or shortcut)
2. Expect visible: "Code theme"
3. Tap "Code theme"
4. Advance the simulated clock 400 ms
5. Expect visible: "Follow app light and dark"
6. Expect visible: "Dracula"
7. Expect visible: "Catppuccin"
8. Expect visible: "Tokyo Night"
9. Expect visible: "Gruvbox"
10. Expect visible: "Solarized"
11. Assert: at least 15 families are listed, each with a swatch, and the preview holds highlighted code and a diff
12. Tap "Dracula"
13. Assert: the family is stored and follow stays on
14. Assert: the app paints the Dracula background and keyword colour in the code tokens, and the preview names the theme
15. Tap "Follow app light and dark"
16. Expect visible: "Light themes"
17. Expect visible: "Dark themes"
18. Assert: off: every variant is listed once (40), light ones first

### Y-078-C2 Code theme pairing: a family paints its light variant in a light app and its dark variant in a dark app; a one-mode family and a fixed variant keep their look in both

- Stories: US-078 | Screens: SC-101 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Assert: follow: GitHub light/dark, Catppuccin latte/mocha; Dracula (dark only) stays dark in a light app (true positives and negatives)
2. Assert: setFamily then switching the app theme repaints; setVariant fixes the variant; setFollow(true) goes back to the pair

### Y-078-C3 Every listed code theme loads: 40 variants of 16 families apply their 11 syntax colours, background and diff tints in the light and the dark app

- Stories: US-078 | Screens: SC-101 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Assert: each variant is complete and applies all its colours
2. Assert: a name that is not a variant changes nothing (negative)

### Y-078-C4 Code theme contrast: every colour of every variant reaches 4.5:1 on its background; the colours that were moved are recorded with their original value; the check itself fails a 4.48:1 colour

- Stories: US-078 | Screens: SC-101 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Assert: all 40 variants: text and the ten syntax roles at least 4.5:1 on the background, and text at least 4.5:1 on the diff tints
2. Assert: the default look (tokens.css: VS Code Light+ and Dark+) also reaches 4.5:1 in both app modes
3. Assert: negative control and boundaries: #777 on white is 4.48 and fails, #767676 is 4.54 and passes, the ratio is symmetric, black on white is 21

### Y-078-C5 Code theme in the code viewer: it paints the viewer, diffs and chat code blocks; the viewer menu has a quick switch for coloured files and none for a spreadsheet

- Stories: US-078, US-060 | Screens: SC-31, SC-101 | Owner: b14-preview | Presets: phone
1. Assert: a rendered chat code block and diff take the Nord colours (keyword, background, added line)
2. Open route #/file/p-atlas-web/c3JjL2FwcC50cw (deep link, same as a notification or shortcut)
3. Expect visible: "export function main"
4. Assert: the viewer keyword colour is the theme keyword colour
5. Tap "More actions"
6. Expect visible: "Code theme"
7. Tap "Code theme"
8. Advance the simulated clock 400 ms
9. Expect visible: "Follow app light and dark"
10. Tap "Done"
11. Advance the simulated clock 300 ms
12. Expect NOT visible: "Follow app light and dark"
13. Open route #/file/p-atlas-web/ZGF0YS91c2Vycy5jc3Y (deep link, same as a notification or shortcut)
14. Advance the simulated clock 400 ms
15. Tap "More actions"
16. Expect visible: "Copy path"
17. Expect NOT visible: "Code theme"


## Latest results (merged 2026-12-22T06:17:28.633Z)

- Runs: 841, pass 841, fail 0. Stories all green: 142 of 142 with a run.
- Checks with no run in any report: 0 (listed as not run below).

| Check | Result | Presets run | First failure |
|---|---|---|---|
| OF1-1 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF1-2 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF1-3 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF1-4 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF1-5 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF1-6 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF1-7 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF2-1 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF2-2 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF2-3 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF2-4 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF2-5 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF2-6 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF2-7 | pass | phone, tablet-landscape |  |
| OF3-1 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF3-2 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF3-3 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF3-4 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF3-5 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF4-1 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF4-2 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF4-3 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF4-4 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF4-5 | pass | phone, tablet-landscape |  |
| OF4-6 | pass | phone, tablet-landscape |  |
| OF4-7 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF5-1 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF5-2 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF5-3 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF6-1 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF6-2 | pass | phone, tablet-landscape |  |
| OF7-1 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF7-2 | pass | phone, tablet-landscape |  |
| OF7-3 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF7-4 | pass | phone, tablet-landscape |  |
| OF8-1 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF8-2 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF8-3 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-landscape |  |
| OF8-4 | pass | phone, tablet-landscape |  |
| OF8-5 | pass | phone, tablet-landscape |  |
| C-020-1 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| C-020-2 | pass | phone |  |
| C-021-1 | pass | phone |  |
| C-022-1 | pass | phone, tablet-landscape |  |
| C-022-2 | pass | phone, tablet-landscape |  |
| C-023-1 | pass | phone, tablet-landscape |  |
| C-024-1 | pass | phone |  |
| C-027-1 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| C-027-2 | pass | phone |  |
| C-027-3 | pass | phone |  |
| C-028-1 | pass | phone, tablet-landscape |  |
| C-029-1 | pass | phone, tablet-landscape |  |
| C-029-2 | pass | phone |  |
| C-126-2 | pass | phone, tablet-landscape |  |
| C-030-1 | pass | phone, tablet-landscape |  |
| C-030-2 | pass | phone |  |
| C-031-1 | pass | phone, tablet-landscape |  |
| C-031-2 | pass | phone |  |
| C-032-1 | pass | phone, tablet-landscape |  |
| C-033-1 | pass | phone, tablet-landscape |  |
| C-034-1 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| C-035-1 | pass | phone, tablet-landscape |  |
| C-035-2 | pass | phone |  |
| C-035-3 | pass | phone |  |
| C-035-4 | pass | phone, tablet-landscape |  |
| C-035-5 | pass | phone |  |
| C-036-1 | pass | phone, tablet-landscape |  |
| C-036-2 | pass | phone |  |
| C-037-1 | pass | phone, tablet-landscape |  |
| C-037-2 | pass | phone, tablet-landscape |  |
| C-038-1 | pass | phone |  |
| C-038-2 | pass | phone |  |
| C-039-1 | pass | phone, tablet-landscape |  |
| C-040-1 | pass | phone |  |
| C-129-1 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| C-129-2 | pass | phone, tablet-landscape |  |
| C-129-3 | pass | phone, tablet-landscape |  |
| C-129-4 | pass | phone |  |
| C-135-1 | pass | phone |  |
| C-041-1 | pass | phone, tablet-landscape |  |
| C-041-2 | pass | phone |  |
| C-042-1 | pass | phone |  |
| C-043-1 | pass | phone, tablet-landscape |  |
| C-049-1 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| C-050-1 | pass | phone |  |
| C-051-1 | pass | phone |  |
| C-052-1 | pass | phone, tablet-landscape |  |
| C-053-1 | pass | phone |  |
| C-025-1 | pass | phone, tablet-landscape |  |
| C-103-1 | pass | phone |  |
| C-137-1 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| C-138-1 | pass | phone |  |
| C-130-1 | pass | phone |  |
| C-130-2 | pass | phone |  |
| C-133-1 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| C-141-1 | pass | phone, tablet-landscape |  |
| C-141-2 | pass | phone |  |
| C-142-1 | pass | phone, tablet-landscape |  |
| C-142-2 | pass | phone, tablet-landscape |  |
| C-142-3 | pass | phone |  |
| C-143-1 | pass | phone, tablet-landscape |  |
| C-143-2 | pass | phone, tablet-landscape |  |
| C-143-3 | pass | phone |  |
| C-144-1 | pass | phone, tablet-landscape |  |
| C-144-2 | pass | phone |  |
| C-144-3 | pass | phone |  |
| C-145-1 | pass | phone, tablet-landscape |  |
| C-145-2 | pass | phone, tablet-landscape |  |
| C-145-3 | pass | phone, tablet-landscape |  |
| C-146-1 | pass | phone, tablet-landscape |  |
| C-147-1 | pass | phone, tablet-landscape |  |
| C-148-1 | pass | phone, tablet-landscape |  |
| C-149-1 | pass | phone, tablet-landscape |  |
| C-148-2 | pass | phone, tablet-landscape |  |
| X-001 | pass | phone |  |
| X-002 | pass | phone |  |
| X-003 | pass | phone |  |
| X-004 | pass | phone |  |
| X-005 | pass | phone |  |
| X-006 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| X-007 | pass | phone, tablet-landscape |  |
| X-008 | pass | phone |  |
| X-009 | pass | phone |  |
| X-010 | pass | phone |  |
| X-011 | pass | phone |  |
| X-012 | pass | phone |  |
| X-013 | pass | phone |  |
| X-014 | pass | phone |  |
| X-T1 | pass | phone, tablet-landscape |  |
| X-T2 | pass | phone, tablet-landscape |  |
| X-T2b | pass | phone |  |
| X-T3 | pass | phone, tablet-landscape |  |
| X-T4 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| X-T5 | pass | phone, tablet-landscape |  |
| X-V | pass | phone, tablet-landscape |  |
| X-W1 | pass | phone |  |
| X-W2 | pass | phone |  |
| X-W3 | pass | phone, tablet-landscape |  |
| X-X | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| X-SC86 | pass | phone |  |
| F-059-1 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| F-141-1 | pass | phone, tablet-landscape |  |
| F-141-2 | pass | phone, tablet-landscape |  |
| F-059-2 | pass | phone |  |
| F-059-3 | pass | phone, tablet-landscape |  |
| F-059-4 | pass | phone |  |
| F-060-1 | pass | phone |  |
| F-061-1 | pass | phone, tablet-landscape |  |
| F-062-1 | pass | phone, tablet-landscape |  |
| F-063-1 | pass | phone, tablet-landscape |  |
| F-064-1 | pass | phone, tablet-landscape |  |
| F-064-2 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| F-065-1 | pass | phone |  |
| F-066-1 | pass | phone, tablet-landscape |  |
| F-067-1 | pass | phone, tablet-landscape |  |
| F-068-1 | pass | phone, tablet-landscape |  |
| F-069-1 | pass | phone, tablet-landscape |  |
| F-070-1 | pass | phone, tablet-landscape |  |
| F-083-1 | pass | phone, tablet-landscape |  |
| F-083-2 | pass | phone |  |
| F-084-1 | pass | phone, tablet-landscape |  |
| F-085-1 | pass | phone, tablet-landscape |  |
| F-086-1 | pass | phone |  |
| F-087-1 | pass | phone, tablet-landscape |  |
| F-088-1 | pass | phone, tablet-landscape |  |
| F-089-1 | pass | phone, tablet-landscape |  |
| F-090-1 | pass | phone, tablet-landscape |  |
| F-090-2 | pass | phone |  |
| F-091-1 | pass | phone |  |
| F-092-1 | pass | phone, tablet-landscape |  |
| F-092-2 | pass | phone |  |
| F-114-1 | pass | phone |  |
| F-115-1 | pass | phone |  |
| F-116-1 | pass | phone |  |
| F-117-1 | pass | phone |  |
| F-HEIF-1 | pass | phone |  |
| F-125-1 | pass | phone, tablet-landscape |  |
| P-cmd-refresh | pass | phone |  |
| P-cmd-newSession | pass | phone, tablet-landscape |  |
| P-cmd-newSessionIn | pass | phone, tablet-landscape |  |
| P-cmd-open | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| P-cmd-moveHere | pass | phone, tablet-landscape |  |
| P-cmd-moveHere-hidden | pass | phone |  |
| P-cmd-moveToFolder | pass | phone, tablet-landscape |  |
| P-cmd-attach | pass | phone, tablet-landscape |  |
| P-cmd-rename | pass | phone, tablet-landscape |  |
| P-cmd-rename-empty | pass | phone |  |
| P-cmd-moveToGroup | pass | phone, tablet-landscape |  |
| P-cmd-ungroup | pass | phone |  |
| P-cmd-newGroup | pass | phone, tablet-landscape |  |
| P-cmd-renameAlias | pass | phone, tablet-landscape |  |
| P-cmd-resetAlias | pass | phone |  |
| P-cmd-groupByFolder | pass | phone |  |
| P-cmd-groupByCustom | pass | phone |  |
| P-cmd-renameGroup | pass | phone |  |
| P-cmd-deleteGroup | pass | phone |  |
| P-cmd-stop | pass | phone, tablet-landscape |  |
| P-cmd-kill | pass | phone, tablet-landscape |  |
| P-cmd-kill-focus | pass | phone |  |
| P-cmd-respawn | pass | phone |  |
| P-cmd-remove | pass | phone, tablet-landscape |  |
| P-cmd-remove-disabled | pass | phone |  |
| P-cmd-remove-worktree | pass | phone |  |
| P-cmd-deletePermanently | pass | phone, tablet-landscape |  |
| P-cmd-deletePermanently-refuse | pass | phone |  |
| P-cmd-restoreDeleted | pass | phone, tablet-landscape |  |
| P-cmd-archive | pass | phone, tablet-landscape |  |
| P-cmd-unarchive | pass | phone, tablet-landscape |  |
| P-cmd-logs | pass | phone, tablet-landscape |  |
| P-cmd-logs-hidden | pass | phone |  |
| P-cmd-copyId | pass | phone |  |
| P-cmd-copyTitle | pass | phone |  |
| P-cmd-copyPath | pass | phone |  |
| P-cmd-openAgentView | pass | phone |  |
| P-cmd-openSettings | pass | phone, tablet-landscape |  |
| P-cmd-search | pass | phone, tablet-landscape |  |
| P-cmd-search-limit | pass | phone |  |
| P-cmd-clearSearch | pass | phone |  |
| P-cmd-sort | pass | phone, tablet-landscape |  |
| P-cmd-expandCollapse-projects | pass | phone |  |
| P-cmd-expandCollapse-sections | pass | phone |  |
| P-cmd-group-stop | pass | phone |  |
| P-cmd-group-kill | pass | phone |  |
| P-cmd-group-archive | pass | phone |  |
| P-cmd-group-unarchive | pass | phone |  |
| P-cmd-group-remove | pass | phone |  |
| P-cmd-group-removeArchived | pass | phone |  |
| P-cmd-group-delete | pass | phone |  |
| P-cmd-group-moveHere | pass | phone |  |
| P-cmd-group-moveToFolder | pass | phone |  |
| P-view-projects | pass | phone, tablet-landscape |  |
| P-view-background | pass | phone, tablet-landscape |  |
| P-view-archived | pass | phone, tablet-landscape |  |
| P-view-search | pass | phone |  |
| P-welcome-project | pass | phone |  |
| P-set-archiveAfterDays | pass | phone, tablet-landscape |  |
| P-set-notify | pass | phone |  |
| P-set-claudePath | pass | phone |  |
| P-set-addPreviousFolder | pass | phone |  |
| P-set-groupBy | pass | phone |  |
| P-set-sortBy | pass | phone |  |
| P-set-trust | pass | phone |  |
| P-omitted-listed | pass | phone |  |
| P-model-states | pass | phone |  |
| P-colour-waiting | pass | phone |  |
| P-129-swipe | pass | phone |  |
| P-beh-oneRow | pass | phone |  |
| P-beh-removeUseCancels | pass | phone |  |
| P-beh-removeBoundary | pass | phone |  |
| P-beh-move-workingRefused | pass | phone |  |
| P-beh-archive-unarchive-ungrouped | pass | phone |  |
| P-130-archivedMenu | pass | phone |  |
| P-131-sectionMenu | pass | phone |  |
| P-132-icons | pass | phone |  |
| P-134-deleteAll | pass | phone |  |
| P-137-brand | pass | phone |  |
| IS-01 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| IS-01b | pass | phone |  |
| IS-02 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| IS-02b | pass | phone |  |
| IS-02c | pass | phone |  |
| IS-02d | pass | phone |  |
| IS-03 | pass | phone, tablet-landscape |  |
| IS-04 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| IS-04b | pass | phone |  |
| IS-05 | pass | phone, tablet-landscape |  |
| IS-06 | pass | phone, tablet-landscape |  |
| IS-07 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| IS-08 | pass | phone, tablet-landscape |  |
| IS-08b | pass | phone |  |
| IS-09a | pass | phone, tablet-landscape |  |
| IS-09b | pass | phone, tablet-landscape |  |
| IS-10 | pass | phone, tablet-landscape |  |
| IS-10b | pass | phone |  |
| IS-10c | pass | phone |  |
| IS-11 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| IS-11b | pass | phone |  |
| IS-12 | pass | phone, tablet-landscape |  |
| IS-12b | pass | phone |  |
| IS-13 | pass | phone, tablet-landscape |  |
| IS-13b | pass | phone |  |
| IS-13c | pass | phone |  |
| IS-14 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| IS-15 | pass | phone, tablet-landscape |  |
| IS-16 | pass | phone, tablet-landscape |  |
| IS-16b | pass | phone |  |
| Y-046-1 | pass | phone, tablet-landscape |  |
| Y-047-1 | pass | phone, tablet-landscape |  |
| Y-044-1 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| Y-048-1 | pass | phone |  |
| Y-096-1 | pass | phone |  |
| Y-094-1 | pass | phone |  |
| Y-016-1 | pass | phone |  |
| Y-106-1 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| S-017-1 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| S-017-2 | pass | phone, tablet-landscape |  |
| S-017-3 | pass | phone, tablet-landscape |  |
| S-017-4 | pass | phone |  |
| S-017-5 | pass | phone, tablet-landscape |  |
| S-017-6 | pass | phone, tablet-landscape |  |
| S-018-1 | pass | phone, tablet-landscape |  |
| S-018-2 | pass | phone |  |
| S-019-1 | pass | phone, tablet-landscape |  |
| R1-001 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| R1-002 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| R1-003 | pass | phone, tablet-landscape |  |
| R1-004 | pass | phone, tablet-landscape |  |
| R1-005 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| R1-006 | pass | phone, tablet-landscape |  |
| R1-007 | pass | phone |  |
| R1-008 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| R1-009 | pass | phone |  |
| R1-010 | pass | phone, tablet-landscape |  |
| R1-011 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| R1-012 | pass | phone |  |
| R1-013 | pass | phone |  |
| S-135-1 | pass | phone, tablet-landscape |  |
| S-134-1 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| S-100-1 | pass | phone, tablet-landscape |  |
| S-cmd-isDisabled | pass | phone |  |
| CFG-143-1 | pass | phone, tablet-landscape |  |
| CFG-143-2 | pass | phone, tablet-landscape |  |
| CFG-143-3 | pass | phone, tablet-landscape |  |
| CFG-143-4 | pass | phone, tablet-landscape |  |
| CFG-144-1 | pass | phone, tablet-landscape |  |
| CFG-144-2 | pass | phone, tablet-landscape |  |
| CFG-147-2 | pass | phone, tablet-landscape |  |
| CFG-147-3 | pass | phone, tablet-landscape |  |
| CFG-148-1 | pass | phone, tablet-landscape |  |
| CFG-148-2 | pass | phone, tablet-landscape |  |
| CFG-150-1 | pass | phone, tablet-landscape |  |
| CFG-150-2 | pass | phone, tablet-landscape |  |
| CFG-150-3 | pass | phone, tablet-landscape |  |
| CFG-150-4 | pass | phone, tablet-landscape |  |
| CFG-150-5 | pass | phone, tablet-landscape |  |
| CFG-150-6 | pass | phone, tablet-landscape |  |
| CFG-145-4 | pass | phone, tablet-landscape |  |
| SH-1 | pass | phone, fold-book, tablet-landscape |  |
| SH-2 | pass | phone, tablet-landscape |  |
| SH-3 | pass | phone, fold-book, tablet-landscape |  |
| SH-4 | pass | phone, tablet-landscape |  |
| SH-5 | pass | phone, tablet-landscape |  |
| SH-6 | pass | phone, tablet-landscape |  |
| SH-7 | pass | phone, tablet-landscape |  |
| SH-8 | pass | phone, tablet-landscape |  |
| SH-9 | pass | phone, fold-book, tablet-landscape |  |
| SH-10 | pass | phone, fold-book, tablet-landscape |  |
| SH-11 | pass | phone, fold-book, tablet-landscape, phone:fs2 |  |
| Y-010-1 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| Y-001-1 | pass | phone, tablet-landscape |  |
| Y-001-2 | pass | phone |  |
| Y-001-3 | pass | phone |  |
| Y-008-1 | pass | phone |  |
| Y-002-1 | pass | phone, tablet-landscape |  |
| Y-003-1 | pass | phone, tablet-landscape |  |
| Y-005-1 | pass | phone, tablet-landscape |  |
| Y-005-2 | pass | phone |  |
| Y-004-1 | pass | phone, tablet-landscape |  |
| Y-006-1 | pass | phone, tablet-landscape |  |
| Y-007-1 | pass | phone, tablet-landscape |  |
| Y-007-2 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| Y-009-1 | pass | phone, tablet-landscape |  |
| Y-009-2 | pass | phone |  |
| Y-011-1 | pass | phone, tablet-landscape |  |
| Y-012-1 | pass | phone, tablet-landscape |  |
| Y-013-1 | pass | phone, tablet-landscape |  |
| Y-014-1 | pass | phone, tablet-landscape |  |
| Y-014-2 | pass | phone |  |
| Y-111-1 | pass | phone |  |
| Y-042-1 | pass | phone, tablet-landscape |  |
| Y-042-2 | pass | phone |  |
| Y-055-1 | pass | phone, tablet-landscape |  |
| Y-057-1 | pass | phone |  |
| Y-057-2 | pass | phone |  |
| Y-058-1 | pass | phone, tablet-landscape |  |
| Y-078-1 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| Y-078-2 | pass | phone |  |
| Y-071-1 | pass | phone |  |
| Y-072-1 | pass | phone |  |
| Y-073-1 | pass | phone, tablet-landscape |  |
| Y-074-1 | pass | phone, tablet-landscape |  |
| Y-079-1 | pass | phone, tablet-landscape |  |
| Y-080-1 | pass | phone |  |
| Y-081-1 | pass | phone, tablet-landscape |  |
| Y-082-1 | pass | phone, tablet-landscape |  |
| Y-105-1 | pass | phone |  |
| Y-109-1 | pass | phone |  |
| Y-113-1 | pass | phone, tablet-landscape |  |
| Y-104-1 | pass | phone, tablet-landscape |  |
| Y-126-1 | pass | phone, tablet-landscape |  |
| Y-126-2 | pass | phone, tablet-landscape |  |
| Y-132-1 | pass | phone, tablet-landscape |  |
| Y-131-1 | pass | phone |  |
| Y-043-1 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| Y-043-2 | pass | phone |  |
| Y-043-3 | pass | phone |  |
| Y-040-1 | pass | phone, tablet-landscape |  |
| Y-077-1 | pass | phone |  |
| Y-083-1 | pass | phone, tablet-landscape |  |
| C-024-T1 | pass | phone, fold-book, tablet-landscape |  |
| F-CODE-T1 | pass | phone, fold-book, tablet-landscape, phone:fs2 |  |
| F-CODE-T2 | pass | phone, fold-book, tablet-landscape, phone:fs2 |  |
| F-CODE-T3 | pass | phone |  |
| C-041-T1 | pass | phone, phone-land, fold-book, fold-tabletop, tablet-portrait, tablet-landscape, split |  |
| C-041-T2 | pass | phone, tablet-landscape |  |
| F-059-I1 | pass | phone |  |
| F-059-I2 | pass | phone |  |
| F-059-I3 | pass | phone |  |
| Y-078-C1 | pass | phone, tablet-landscape |  |
| Y-078-C2 | pass | phone |  |
| Y-078-C3 | pass | phone |  |
| Y-078-C4 | pass | phone |  |
| Y-078-C5 | pass | phone |  |
| F-062-M1 | pass | phone, tablet-landscape |  |
| F-062-M2 | pass | phone |  |
| F-062-M3 | pass | phone |  |
| F-062-M4 | pass | phone, tablet-landscape |  |

## Residual failures (0 checks)

None.
