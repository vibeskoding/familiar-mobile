# Familiar for Mobile prototype: acceptance checklist

- Owner: `v-qa` (independent of the builders). Generated from `tools/acceptance/checks/*.js` by `node tools/acceptance.js --emit-md`; the same tables drive `tools/acceptance.js`, so this list and the run cannot drift.
- Sources: `SPEC.md` §A screens, §C parity, §E scripts IS-01..16, §H story coverage; `docs/plan/05-stories.md` (217 M1-M3 stories); familiar-vscode `package.json` (49 mapped commands, 4 views, settings, colours).
- Size: **730 checks**, **1378 check x layout runs**. Run it: `nice -n 10 node prototype/tools/acceptance.js` (one browser, file://).

## How to read a check

- `Steps` are real interactions: tap, long-press (= right-click), type, key press, panel controls, and the Interaction scripts from the panel. "Open route" is a deep link and is used only to reach the state under test.
- `Expected` lines (`Expect visible`, `Expect NOT visible`, `Assert`) are the pass/fail oracle, taken from SPEC, the story criteria or familiar-vscode, never from what the prototype does.
- `Presets`: P = phone 360x800; N = phone + tablet landscape; CORE = phone, foldable book, tablet landscape, foldable tabletop; ALL = 9 presets + phone dark + phone 200 % font + tablet dark. A step marked `[only: ...]` runs only in that layout class.
- Every run also asserts invariants: no uncaught error, no network request, no brand name in chrome, no content wider than the window, nothing interactive on the hinge (book) or within 24 dp of the fold (tabletop).

## Coverage

| Scope | Items | Covered by a check |
|---|---|---|
| M1 stories | 83 | 83 |
| M2 stories | 114 | 94 |
| M3 stories | 20 | 20 |
| familiar-vscode parity checks (commands, views, settings, colours, behaviours) | 79 | 79 |
| Interaction scripts IS-01..IS-16 | 16 | 16 |

Not provable in a browser (listed in SPEC §H.4, never claimed): device timing and budgets, Keystore and crypto internals, OS flags, real decoders, real fold sensors. The prototype shows their UI states and the checks assert those states only.

## chat

### AP-1 DEC-174: a recognised folder-trust prompt is answered in chat: the real folder, the two choices, nothing before the tap, one key (the number of the tapped label) after the fingerprint (TP)

- Stories: US-205 | Screens: SC-15, SC-73 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Sketch onboarding copy}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Panel > Interaction scripts > run IS-18
4. Expect visible: "Trust this folder?"
5. Expect visible: "/home/dev/work/atlas-web"
6. Assert: the card buttons are exactly: No, exit|Yes, proceed|Open Terminal|Details
7. Advance the simulated clock 60000 ms
8. Assert: no key was sent: a minute passed without a tap
9. Tap "Yes, proceed"
10. Expect visible: "/Confirm it.s you/"
11. Assert: no key was sent: the biometric is still open
12. Tap "Fingerprint sensor"
13. Advance the simulated clock 700 ms
14. Advance the simulated clock 500 ms
15. Assert: exactly the keys 1 were sent to s10
16. Tap "button:Approvals"
17. Expect visible: "Answered here"
18. Assert: the session is no longer waiting

### AP-2 DEC-174: the option is chosen by its label: a new MCP server offers "use this server" and "continue without", never "all future servers"; the server name is verbatim (TP)

- Stories: US-205 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Panel > Interaction scripts > run IS-22
4. Expect visible: "Use a new MCP server?"
5. Expect visible: "postgres-readonly"
6. Expect visible: "Other choices of this prompt are only in the Terminal."
7. Assert: the card buttons are exactly: Continue without using this MCP server|Use this MCP server|Open Terminal
8. Expect NOT visible: "all future"
9. Tap "Use this MCP server"
10. Expect visible: "/Confirm it.s you/"
11. Tap "Fingerprint sensor"
12. Advance the simulated clock 700 ms
13. Advance the simulated clock 500 ms
14. Assert: exactly the keys 2 were sent to s06

### AP-3 DEC-174: a sandbox network prompt shows the real host; "No" is the third option on the screen and the key is 3; "don't ask again" has no button (TP)

- Stories: US-205 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Panel > Interaction scripts > run IS-23
4. Expect visible: "Allow a network connection?"
5. Expect visible: "registry.example.invalid"
6. Assert: the card buttons are exactly: No|Yes|Open Terminal
7. Assert: no button grants for later
8. Tap "No"
9. Expect visible: "/Confirm it.s you/"
10. Tap "Fingerprint sensor"
11. Advance the simulated clock 700 ms
12. Advance the simulated clock 500 ms
13. Assert: exactly the keys 3 were sent to s06

### AP-4 DEC-174: only an exact recorded screen is recognised: unknown version, footer, option, order, casing, wrapped or injected subject, quoted dialog above the input box, a missing or different unresolved call are all refused (TP and TN), and hostile rows stay linear

- Stories: US-205 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Assert: the six kinds are recognised and offer no lasting grant
3. Assert: every near miss is refused
4. Assert: a subject keeps every character but outer spaces
5. Assert: 200,000 hostile characters per row are refused or read within 500 ms

### AP-5 DEC-174: a hostile server name is shown as inert text with control, bidirectional and zero-width characters visible; the warning counts them (TP)

- Stories: US-205 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Do: the computer shows a mcp prompt
4. Expect visible: "Contains 2 hidden characters, shown as escapes"
5. Assert: the escapes are on screen, the markup is text, no image element was made
6. Assert: no key was sent: nothing was tapped

### AP-6 DEC-174 negative: an unrecognised prompt shows "Open Terminal" only; answering it by any call sends nothing; the session needs you and is not Working (TN)

- Stories: US-205, US-206 | Screens: SC-15, SC-28 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Panel > Interaction scripts > run IS-24
4. Expect visible: "A dialog is open on the computer"
5. Expect visible: "Answer in Terminal."
6. Assert: the card buttons are exactly: Open Terminal
7. Do: try to answer it by every route
8. Assert: every route refused
9. Advance the simulated clock 2000 ms
10. Assert: no key was sent: unrecognised
11. Assert: the session is waiting and nothing says Working
12. Tap "Open Terminal"
13. Assert: the terminal view opened and no key was typed for the user

### AP-7 DEC-174 negative: the prompt changes while the fingerprint is asked, and again after it while the answer is on its way: nothing is sent, the card shows the new one and says so; a new tap answers that one (TN, then TP)

- Stories: US-205 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Panel > Interaction scripts > run IS-22
4. Tap "Use this MCP server"
5. Expect visible: "/Confirm it.s you/"
6. Do: the computer now asks about another server
7. Tap "Fingerprint sensor"
8. Advance the simulated clock 700 ms
9. Advance the simulated clock 500 ms
10. Assert: no key was sent: the prompt changed
11. Expect visible: "This prompt changed. Nothing was sent."
12. Expect visible: "filesystem"
13. Tap "Use this MCP server"
14. Expect visible: "/Confirm it.s you/"
15. Tap "Fingerprint sensor"
16. Advance the simulated clock 700 ms
17. Do: the prompt changes while the answer is on its way
18. Advance the simulated clock 500 ms
19. Assert: no key was sent: the last read before the key saw another prompt
20. Expect visible: "This prompt changed. Nothing was sent."
21. Expect visible: "github"
22. Tap "Use this MCP server"
23. Expect visible: "/Confirm it.s you/"
24. Tap "Fingerprint sensor"
25. Advance the simulated clock 700 ms
26. Advance the simulated clock 500 ms
27. Assert: exactly the keys 2 were sent to s06

### AP-8 DEC-174 negative: the prompt leaves while the fingerprint is asked, or while the answer is on its way: nothing is sent (TN)

- Stories: US-205 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Panel > Interaction scripts > run IS-23
4. Tap "Yes"
5. Expect visible: "/Confirm it.s you/"
6. Do: it is answered on the computer
7. Tap "Fingerprint sensor"
8. Advance the simulated clock 700 ms
9. Advance the simulated clock 500 ms
10. Assert: no key was sent: the session no longer waits
11. Tap "button:Approvals"
12. Expect visible: "Answered on Studio desktop"
13. Press key Escape
14. Panel > Interaction scripts > run IS-22
15. Tap "Use this MCP server"
16. Expect visible: "/Confirm it.s you/"
17. Tap "Fingerprint sensor"
18. Advance the simulated clock 700 ms
19. Do: the screen is gone at the last read
20. Advance the simulated clock 500 ms
21. Assert: no key was sent: nothing to answer at the last read
22. Expect visible: "No longer waiting. Nothing was sent."

### AP-9 DEC-174 negative: a wrong finger, a locked sensor and a cancel each send nothing and leave the card to answer (TN)

- Stories: US-205 | Screens: SC-15, SC-73 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Panel > Interaction scripts > run IS-22
4. Do: the sensor does not recognise the finger
5. Tap "Use this MCP server"
6. Advance the simulated clock 500 ms
7. Expect visible: "Not confirmed. Nothing was sent."
8. Assert: no key was sent: wrong finger
9. Do: the sensor is locked out
10. Assert: 0.6 s of real time pass
11. Tap "Use this MCP server"
12. Advance the simulated clock 500 ms
13. Assert: no key was sent: lockout
14. Do: back to the prompt
15. Assert: 0.6 s of real time pass
16. Tap "Use this MCP server"
17. Tap "Cancel"
18. Advance the simulated clock 500 ms
19. Assert: no key was sent: cancelled
20. Assert: the card buttons are exactly: Continue without using this MCP server|Use this MCP server|Open Terminal

### AP-10 DEC-174 negative: without a biometric at all the gate fails closed and nothing is sent (TN)

- Stories: US-205 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Panel > Interaction scripts > run IS-22
4. Do: the biometric helper is absent
5. Tap "Use this MCP server"
6. Advance the simulated clock 1000 ms
7. Expect visible: "Not confirmed. Nothing was sent."
8. Assert: no key was sent: no biometric

### AP-11 DEC-174 negative: no button unless it is the only open request: with a hook card the screen makes no second card; a later request takes the buttons away (TN)

- Stories: US-205 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Do: the computer shows a mcp prompt
4. Expect NOT visible: "Use a new MCP server?"
5. Assert: only the permission card is open
6. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
7. Do: install the approvals probe
8. Panel > Interaction scripts > run IS-22
9. Do: a second request of the session arrives
10. Expect visible: "More than one request is open, so no button answers this one. Answer in Terminal."
11. Do: try to answer the prompt anyway
12. Assert: the prompt card offers no choice and the call refused
13. Assert: no key was sent: two requests open

### AP-12 DEC-174 negative: offline the buttons are off and the call refuses; a key that could not be sent asks for the fingerprint again on Retry (TN, then TP)

- Stories: US-205 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Tide UI prototype}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Panel > Interaction scripts > run IS-18
4. Expect visible: "Connect to Travel laptop to answer."
5. Do: try to answer it anyway
6. Assert: both choices are disabled and the call refused
7. Assert: no key was sent: offline
8. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
9. Do: install the approvals probe
10. Do: the next send fails
11. Panel > Interaction scripts > run IS-22
12. Tap "Use this MCP server"
13. Expect visible: "/Confirm it.s you/"
14. Tap "Fingerprint sensor"
15. Advance the simulated clock 700 ms
16. Advance the simulated clock 500 ms
17. Expect visible: "Not sent"
18. Assert: no key was sent: the send failed
19. Tap "Retry"
20. Expect visible: "/Confirm it.s you/"
21. Assert: no key was sent: Retry asks again first
22. Tap "Fingerprint sensor"
23. Advance the simulated clock 700 ms
24. Advance the simulated clock 500 ms
25. Assert: exactly the keys 2 were sent to s06
26. Do: forget the key log
27. Panel > Interaction scripts > run IS-23
28. Tap "Yes"
29. Expect visible: "/Confirm it.s you/"
30. Tap "Fingerprint sensor"
31. Advance the simulated clock 700 ms
32. Do: the computer drops while the answer is on its way
33. Advance the simulated clock 500 ms
34. Expect visible: "Not sent"
35. Assert: no key was sent: offline at the last moment

### AP-13 DEC-175: answering in chat is on by default; switched off, cards show what waits with "Open Terminal" and no card answers, a prompt card included (TP, then TN)

- Stories: US-205, US-209 | Screens: SC-39, SC-15 | Owner: b16-settings | Presets: phone
1. Open route #/settings/privacy (deep link, same as a notification or shortcut)
2. Expect visible: "Answer approvals and prompts in chat"
3. Assert: the switch is on without being touched
4. Do: switch it off
5. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
6. Do: install the approvals probe
7. Expect visible: "Answering in chat is off. Answer in Terminal."
8. Assert: the card buttons are exactly: Open Terminal
9. Do: try to answer by call, past the biometric
10. Advance the simulated clock 500 ms
11. Assert: nothing answered
12. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
13. Do: install the approvals probe
14. Panel > Interaction scripts > run IS-22
15. Expect visible: "Answering in chat is off. Answer in Terminal."
16. Assert: the card buttons are exactly: Open Terminal
17. Assert: no key was sent: off
18. Do: switch it on
19. Expect visible: "Use this MCP server"

### AP-14 US-206: a dialog the CLI reports as waiting ("dialog open") draws a card instead of Working, and the card goes when the dialog leaves (TP)

- Stories: US-206 | Screens: SC-15, SC-28 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Do: the CLI reports a dialog while the turn runs
4. Expect visible: "A dialog is open on the computer"
5. Assert: no Working line
6. Do: the dialog is answered on the computer
7. Tap "button:Approvals"
8. Expect visible: "Answered on Studio desktop"
9. Assert: no key was sent: the phone sent nothing

### AP-15 US-206: a session whose computer has no hook package says why cards are missing and offers "Set up cards" (TP); with the hook, a waiting permission adds no card of its own and no note shows (TN)

- Stories: US-206 | Screens: SC-15, SC-08 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Panel > Interaction scripts > run IS-25
4. Expect visible: "Permission prompt on the computer"
5. Expect visible: "rm -rf ./dist && npm run build"
6. Expect visible: "Cards are not set up on Studio desktop, so approvals, questions and plans wait in the Terminal."
7. Assert: the card buttons are exactly: Set up cards|No|Yes|Open Terminal
8. Tap "Set up cards"
9. Assert: the consent sheet opened; nothing was installed or sent
10. Press key Escape
11. Do: another session waits on a computer without the hook and no screen is read
12. Open route #/session/{Sketch onboarding copy}/chat (deep link, same as a notification or shortcut)
13. Expect visible: "A dialog is open on the computer"
14. Assert: a control named "Set up cards" is visible
15. Do: the hook is installed and a session waits for a permission it shows on screen
16. Open route #/session/{Weekly notes cleanup}/chat (deep link, same as a notification or shortcut)
17. Advance the simulated clock 500 ms
18. Expect NOT visible: "Set up cards"
19. Assert: no card and no key: the hook card is the route

### AP-16 US-209: a permission card names the sub-agent that asks, verbatim (TP); a card of the main session has no such line (TN)

- Stories: US-209 | Screens: SC-15, SC-24 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Panel > Interaction scripts > run IS-21
4. Expect visible: "From sub-agent Write the fix"
5. Assert: the announcement names it too
6. Do: a hidden character in the name
7. Expect visible: "/From sub-agent a\\u202Eb/"
8. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
9. Expect visible: "Allow once"
10. Assert: its card names no sub-agent

### AP-17 US-209: the Agents panel is one line a row with the state in the name and title, done ones folded behind "9 done", a shell icon instead of the word, and counts that include background tasks and drop when one stops

- Stories: US-209 | Screens: SC-85, SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: the chip counts agents and background tasks
3. Tap "/\d+ agents?, \d+ running/"
4. Expect visible: "14 agents, 3 running, 1 background task"
5. Expect visible: "9 done"
6. Assert: one line a row: no row is taller than 48 dp, and each names its state
7. Assert: done rows are folded, failed and stopped ones show
8. Assert: the task row has the shell icon and does not write "shell"
9. Tap "9 done"
10. Assert: fourteen agent rows
11. Do: the background task stops
12. Assert: a stopped task is not counted

### AP-18 DEC-176: comments on a line (keyboard) and on selected text, plus a general note, are sent after the fingerprint as one deny message in text order (TP)

- Stories: US-207 | Screens: SC-27, SC-73 | Owner: b08-cards | Presets: phone, tablet-landscape
1. Open route #/session/{Plan dark mode}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "Plan ready: 6 steps"
3. Tap "Open plan"
4. Do: focus the third step
5. Press key Enter
6. Type "Use secure storage" into field "field:Your comment"
7. Press key Enter
8. Expect visible: "Comments: 1"
9. Do: select part of the first step
10. Advance the simulated clock 100 ms
11. Tap "Comment"
12. Expect visible: "Add colour tokens"
13. Type "Reuse ours" into field "field:Your comment"
14. Tap "Add comment"
15. Expect visible: "Comments: 2"
16. Type "Keep it small." into field "field:General note"
17. Expect visible: "Message to send"
18. Tap "Send feedback"
19. Expect visible: "/Confirm it.s you/"
20. Assert: nothing is sent before the fingerprint
21. Tap "Fingerprint sensor"
22. Advance the simulated clock 700 ms
23. Advance the simulated clock 500 ms
24. Expect visible: "Feedback sent"
25. Assert: the reason is exactly the message, comments in text order

### AP-19 DEC-176: the message is byte for byte the one familiar-vscode builds, hidden characters are removed from comments, and empty input adds nothing (TP and TN)

- Stories: US-207 | Screens: SC-27 | Owner: b08-cards | Presets: phone
1. Open route #/session/{Plan dark mode}/chat (deep link, same as a notification or shortcut)
2. Assert: the same strings as familiar-vscode
3. Assert: an empty comment or quote is not kept, a hidden character is removed

### AP-20 DEC-176: "Approve, use auto mode" needs the fingerprint and switches the session to auto mode (TP); Enter in the note sends nothing, a plain "Keep planning" needs no fingerprint, and a session without auto mode has no such button (TN)

- Stories: US-207 | Screens: SC-27, SC-73 | Owner: b08-cards | Presets: phone, tablet-landscape
1. Open route #/session/{Plan dark mode}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "Plan ready: 6 steps"
3. Tap "Open plan"
4. Assert: a control named "Approve, ask before edits" is visible
5. Tap "field:General note"
6. Press key Enter
7. Advance the simulated clock 500 ms
8. Assert: still pending
9. Tap "Approve, use auto mode"
10. Expect visible: "/Confirm it.s you/"
11. Tap "Fingerprint sensor"
12. Advance the simulated clock 700 ms
13. Advance the simulated clock 500 ms
14. Expect visible: "plan approved (Auto mode)"
15. Assert: the session is in auto mode
16. Do: a new plan in a session without auto mode
17. Expect NOT visible: "Approve, use auto mode"
18. Tap "Keep planning"
19. Advance the simulated clock 500 ms
20. Expect visible: "Sent back for more planning"

### AP-21 US-208: Explain sends one visible message in familiar-vscode's words and says "Asked"; a second tap sends nothing; Seen turns the check green and the row stays; Undo still works (TP and TN)

- Stories: US-208 | Screens: SC-15, SC-102 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: open the Decisions sheet
3. Assert: the row actions are icons with names
4. Do: tap Seen on decision 12
5. Assert: the row stays in "Decided for you" with a green check
6. Do: tap Explain twice
7. Advance the simulated clock 100 ms
8. Assert: one message, built from the item
9. Assert: the row says Asked and its button is off
10. Do: tap Undo on the seen row
11. Advance the simulated clock 100 ms
12. Assert: the box holds exactly "undo #12"

### AP-22 US-208: the request to explain is the same string familiar-vscode builds for decisions, questions and titles it would not quote (TP and TN)

- Stories: US-208 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Assert: the same strings
3. Assert: a 200,000 character first line is titled and folded within 500 ms

### AP-23 US-208: search covers the number, the text and the reason, ignoring case and accents (TP); a word found nowhere says so (TN)

- Stories: US-208 | Screens: SC-102 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: add a decision with accents and a reason, then open the sheet
3. Type "CAFE RESUME" into field "field:Search decisions"
4. Expect visible: "/\b1 of \d+\b/"
5. Assert: only that row is listed
6. Do: search the number, then the reason
7. Assert: the number and the reason find it; an unknown word finds nothing; an empty box lists all
8. Type "zzzz" into field "field:Search decisions"
9. Expect visible: "No decisions match"
10. Press key Escape
11. Assert: the first Escape cleared the search and kept the sheet

### AP-24 US-208: a long decision ends in an ellipsis with "Show more" in the same paragraph; it opens and closes in place (TP); a short one has no button (TN)

- Stories: US-208 | Screens: SC-102 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: add a long and a short decision
3. Assert: the cut text ends in an ellipsis followed by the button, in one paragraph
4. Do: show more
5. Assert: the whole text and "Show less"

### AP-25 DEC-176: every approval states its mode: "ask before edits" leaves a session that was in auto or accept-edits mode asking again, from the full plan and from the card in the chat (TP)

- Stories: US-207 | Screens: SC-27, SC-15 | Owner: b08-cards | Presets: phone
1. Open route #/session/{Plan dark mode}/chat (deep link, same as a notification or shortcut)
2. Do: the session is in auto mode
3. Scroll the transcript or list until visible: "Plan ready: 6 steps"
4. Tap "Open plan"
5. Tap "Approve, ask before edits"
6. Expect visible: "/Confirm it.s you/"
7. Tap "Fingerprint sensor"
8. Advance the simulated clock 700 ms
9. Advance the simulated clock 500 ms
10. Expect visible: "plan approved (Ask before edits)"
11. Assert: the mode reads default
12. Do: accept-edits mode and a second plan
13. Open route #/session/{Plan dark mode}/chat (deep link, same as a notification or shortcut)
14. Scroll the transcript or list until visible: "Plan ready: 1 step"
15. Tap "Approve"
16. Expect visible: "/Confirm it.s you/"
17. Tap "Fingerprint sensor"
18. Advance the simulated clock 700 ms
19. Advance the simulated clock 500 ms
20. Advance the simulated clock 500 ms
21. Assert: the mode reads default
22. Assert: an approval without a mode is refused
23. Advance the simulated clock 500 ms
24. Assert: nothing was sent

### AP-26 DEC-174(6): a plan prompt without a hook card offers manual edits only, never auto mode, and approving it leaves the session asking before edits (TP and TN)

- Stories: US-205 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Do: the hook package is declined and the session is in auto mode
4. Do: the computer shows a plan prompt
5. Expect visible: "Plan approval on the computer"
6. Assert: the card buttons are exactly: Set up cards|Yes, manually approve edits|Open Terminal
7. Do: ask for auto by call
8. Assert: refused
9. Assert: no key was sent: auto is not offered
10. Tap "Yes, manually approve edits"
11. Expect visible: "/Confirm it.s you/"
12. Tap "Fingerprint sensor"
13. Advance the simulated clock 700 ms
14. Advance the simulated clock 500 ms
15. Assert: exactly the keys 2 were sent to s06
16. Assert: the mode reads default

### AP-27 DEC-174: an identical prompt that took the place of the first one while the fingerprint was asked, or while the answer was on its way, gets no key: a card is bound to one instance of a prompt (TN)

- Stories: US-205 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Panel > Interaction scripts > run IS-23
4. Tap "Yes"
5. Expect visible: "/Confirm it.s you/"
6. Do: the first is answered on the computer and an identical prompt follows
7. Tap "Fingerprint sensor"
8. Advance the simulated clock 700 ms
9. Advance the simulated clock 500 ms
10. Assert: no key was sent: the same text is another prompt
11. Expect visible: "This prompt changed. Nothing was sent."
12. Do: cards declined: a permission prompt
13. Advance the simulated clock 300 ms
14. Panel > Interaction scripts > run IS-25
15. Tap "Yes"
16. Expect visible: "/Confirm it.s you/"
17. Tap "Fingerprint sensor"
18. Advance the simulated clock 700 ms
19. Do: an identical command asks again while the answer is on its way
20. Advance the simulated clock 500 ms
21. Assert: no key was sent: another tool call
22. Expect visible: "This prompt changed. Nothing was sent."

### AP-28 DEC-174: a server or host name with letters outside ASCII, or one that looks like a configured server, gets a warning row; the server's command from the project's configuration is shown, and a server that has none is only refusable (TP and TN)

- Stories: US-205 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Panel > Interaction scripts > run IS-22
4. Expect visible: "npx pg-mcp --readonly"
5. Assert: a plain configured name has no warning
6. Do: the computer shows a mcp prompt
7. Expect visible: "This name uses letters outside plain ASCII that can look like others."
8. Expect visible: "No command for this name in the project’s configuration."
9. Assert: the card buttons are exactly: Continue without using this MCP server|Open Terminal
10. Do: the computer shows a mcp prompt
11. Expect visible: "This name looks like the configured server "postgres-readonly" but is not it."
12. Do: the computer shows a network prompt
13. Expect visible: "This host is written in punycode and may look like another."
14. Do: the computer shows a network prompt
15. Assert: a plain host has no warning
16. Assert: no key was sent: nothing was tapped
17. Panel > Interaction scripts > run IS-22
18. Tap "Use this MCP server"
19. Expect visible: "/Confirm it.s you/"
20. Do: the server's command changes in the project
21. Tap "Fingerprint sensor"
22. Advance the simulated clock 700 ms
23. Advance the simulated clock 500 ms
24. Assert: no key was sent: another command than the one shown

### AP-30 DEC-174 negative: a server set up only for the computer, or only by another project, gives the new server no command: only the refusal and Open Terminal, and no call can use it (TN)

- Stories: US-205 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Do: the project defines no server; the computer has one of that name
4. Panel > Interaction scripts > run IS-22
5. Expect visible: "No command for this name in the project’s configuration."
6. Expect visible: "A server of this name set up for the computer or user is a different one."
7. Expect NOT visible: "npx pg-mcp --readonly"
8. Expect NOT visible: "npx other-project-server"
9. Assert: the card buttons are exactly: Continue without using this MCP server|Open Terminal
10. Do: try to use it anyway
11. Assert: the call refuses
12. Assert: no key was sent: no project definition

### AP-31 DEC-174: the card shows the command of the session's own project, never a same-named one of the computer; a different one elsewhere is flagged, and two definitions in the project offer no use (TP and TN)

- Stories: US-205 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Do: the computer's server of that name runs something else
4. Panel > Interaction scripts > run IS-22
5. Expect visible: "npx pg-mcp --readonly"
6. Expect visible: "A server of the same name is set up for the whole computer or user and runs something else: "npx pg-mcp --write"."
7. Assert: the card buttons are exactly: Continue without using this MCP server|Use this MCP server|Open Terminal
8. Assert: the card is bound to the project and the scope
9. Tap "Use this MCP server"
10. Expect visible: "/Confirm it.s you/"
11. Tap "Fingerprint sensor"
12. Advance the simulated clock 700 ms
13. Advance the simulated clock 500 ms
14. Assert: exactly the keys 2 were sent to s06
15. Do: forget the key log
16. Do: the project now defines the name twice
17. Do: the computer shows a mcp prompt
18. Expect visible: "This project defines this name more than once"
19. Assert: the card buttons are exactly: Continue without using this MCP server|Open Terminal
20. Assert: no key was sent: nothing was tapped

### AP-32 DEC-174 negative: a look-alike server that appears after the card is shown sends nothing and makes a card that warns; a computer server of the same name without a command is not shown as an empty command

- Stories: US-205 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Do: the computer's server of that name has no command
4. Panel > Interaction scripts > run IS-22
5. Expect visible: "npx pg-mcp --readonly"
6. Expect NOT visible: "runs something else"
7. Expect visible: "set up for the whole computer or user, and its command is not known."
8. Tap "Use this MCP server"
9. Expect visible: "/Confirm it.s you/"
10. Do: a look-alike name appears
11. Tap "Fingerprint sensor"
12. Advance the simulated clock 700 ms
13. Advance the simulated clock 500 ms
14. Assert: no key was sent: a warning the user has not seen
15. Expect visible: "This prompt changed. Nothing was sent."
16. Expect visible: "This name looks like the configured server "postgres-read0nly" but is not it."

### AP-33 DEC-174 negative: a computer server of the same name without a command that appears after the card is shown sends nothing; the new card says its command is not known

- Stories: US-205 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Do: no server is set up for the computer
4. Panel > Interaction scripts > run IS-22
5. Expect NOT visible: "its command is not known"
6. Tap "Use this MCP server"
7. Expect visible: "/Confirm it.s you/"
8. Do: the computer gets a server of that name without a command
9. Tap "Fingerprint sensor"
10. Advance the simulated clock 700 ms
11. Advance the simulated clock 500 ms
12. Assert: no key was sent: a server nobody can tell from the project's
13. Expect visible: "This prompt changed. Nothing was sent."
14. Expect visible: "set up for the whole computer or user, and its command is not known."

### AP-29 DEC-174: a key needs the fingerprint itself: the prompt has no PIN, shows the option number and label it will send, and a device-credential result sends nothing (TP and TN)

- Stories: US-205 | Screens: SC-15, SC-73 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
2. Do: install the approvals probe
3. Panel > Interaction scripts > run IS-22
4. Tap "Use this MCP server"
5. Expect visible: "/Confirm it.s you/"
6. Expect visible: "Sends option 2, "Use this MCP server""
7. Assert: no way to a PIN
8. Tap "Cancel"
9. Advance the simulated clock 500 ms
10. Do: a device credential answers instead
11. Tap "Use this MCP server"
12. Advance the simulated clock 1000 ms
13. Assert: no key was sent: a PIN is not a fingerprint
14. Expect visible: "Not confirmed. Nothing was sent."
15. Do: the fingerprint again
16. Assert: 0.6 s of real time pass
17. Tap "Use this MCP server"
18. Expect visible: "/Confirm it.s you/"
19. Tap "Fingerprint sensor"
20. Advance the simulated clock 700 ms
21. Advance the simulated clock 500 ms
22. Assert: exactly the keys 2 were sent to s06
23. Assert: a permission card of the hook still takes the device credential
24. Tap "Allow once"
25. Expect visible: "/Confirm it.s you/"
26. Assert: a control named "Use PIN" is visible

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

### OF2-7 Owner feedback 2026-12-22 #2 and DEC-150: an empty question is refused, a long one (2,001 and 100,000 characters) is accepted; HTML and bidi text is shown as text

- Stories: none | Screens: SC-99 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Assert: empty and blank are refused (TN); 2001 characters are accepted (TP), the old limit is gone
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

### OF4-2 Owner feedback 2026-12-22 #4 as changed by B3: cells wrap first; a table scrolls sideways (alone, never the pane or the page) only when its minimum widths do not fit

- Stories: US-201 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: scroll the transcript to e-tbl-a1 + 0 px
3. Assert: the five-column table fits its pane at every size: no sideways scroll, and the transcript has none either
4. Assert: the long Notes cell wraps (it is several lines tall)
5. Assert: the eight-column table does not fit a narrow pane: it scrolls inside itself, the transcript does not
6. Assert: the wrap can be scrolled sideways and reached by keyboard (tabindex 0, named)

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

### OF7-1 Owner feedback 2026-12-22 #7: the permission card (inline and the detail pane): Deny and Allow once have the same height, font size, weight, line height and radius, neither has an icon, and each is as wide as its label plus padding and at most 3 times its label (no equal width, DEC-163)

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

### OF8-1 Owner feedback 2026-12-22 #8: the more menu has Add directory... (enabled on a live session) and the two Move items; Move to current project only where it applies

- Stories: none | Screens: SC-15, SC-12 | Owner: b09-chat-screen | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Assert: a control named "Add directory…" is visible
4. Assert: a control named "Move to current project" is visible
5. Assert: a control named "Change directory…" is visible
6. Assert: all three are enabled and in the order Move to current project, Change directory, Add directory, with no submenu
7. Press key Escape
8. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
9. Tap "More actions"
10. Assert: a control named "Add directory…" is visible
11. Expect NOT visible: "Move to current project"
12. Assert: a working session: Change directory is disabled with its reason, Add directory is enabled

### OF8-2 Owner feedback 2026-12-22 #8: Add directory is disabled with its reason when the session is not live here (not running, open in VS Code) or the computer is offline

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

### OF8-3 Owner feedback 2026-12-22 #8: Add directory: picker "Add a directory to this session" starts at the session folder (already part: off), a folder inside is added straight away, the transcript records it, Details and the subtitle list it; settings and the session row are untouched

- Stories: none | Screens: SC-12, SC-15 | Owner: b04-projects | Presets: phone, phone-land, fold-book, fold-tabletop, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: remember settings and session row
3. Tap "More actions"
4. Tap "Add directory…"
5. Expect visible: "Add a directory to this session"
6. Expect visible: "Already part of this session"
7. Assert: the button is off for the session folder
8. Tap "assets"
9. Expect visible: "For this session only. Nothing is saved to settings."
10. Tap "Add directory"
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
3. Tap "Add directory…"
4. Tap "work"
5. Assert: the parent folder is selectable
6. Tap "Add directory"
7. Expect visible: "answering the folder prompt with “Yes, for this session”"
8. Advance the simulated clock 1400 ms
9. Expect visible: "Added work for this session"
10. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
11. Tap "More actions"
12. Tap "Add directory…"
13. Tap "bin"
14. Tap "Add directory"
15. Do: the session refuses
16. Advance the simulated clock 1400 ms
17. Expect visible: "The session did not accept this directory. Try again."
18. Assert: only the first folder was recorded
19. Assert: the root and an added folder are refused by the check, another folder is allowed

### OF8-5 Owner feedback 2026-12-22 #8: Change directory... in the more menu opens the same flow as the list (the folder picker in move mode); Move to current project is offered only outside the current project

- Stories: none | Screens: SC-12, SC-20 | Owner: b04-projects | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "Change directory…"
4. Expect visible: "Change directory"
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
4. Do: load earlier items until "Ran an agent" is rendered
5. Expect NOT visible: "Unsupported item"
6. Expect NOT visible: "telemetry_note"
7. Scroll the transcript or list until visible: "Ran an agent"
8. Tap "Ran an agent"
9. Assert: the subagent row shows its name and 7 steps or tools
10. Do: load earlier items until "Compacted ·" is rendered
11. Scroll the transcript or list until visible: "Compacted ·"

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

### C-027-8 DEC-64: "Enter sends" off in Settings reaches the composer: hardware Enter is a newline and Ctrl+Enter sends

- Stories: US-027, US-126 | Screens: SC-39, SC-15 | Owner: b16-settings | Presets: phone
1. Panel toggle "Hardware keyboard attached" = true
2. Open route #/settings/keyboard (deep link, same as a notification or shortcut)
3. Do: switch "Enter sends the message" off
4. Assert: the setting is off
5. Open route #/session/{Sketch onboarding copy}/chat (deep link, same as a notification or shortcut)
6. Tap "field:Message"
7. Press key a
8. Press key Enter
9. Press key b
10. Expect NOT visible: "Sending"
11. Assert: Enter inserted a newline
12. Press key Control+Enter
13. Expect visible: "Sending"

### C-027-3 DEC-150: no message size limit; 102,401 bytes is sent: no counter, no "Message too long", Send enabled (TN: the old refusal is gone)

- Stories: US-027 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Sketch onboarding copy}/chat (deep link, same as a notification or shortcut)
2. Type "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx" into field "field:Message"
3. Expect NOT visible: "Message too long"
4. Expect NOT visible: "/of 102,400 bytes/"
5. Assert: Send is enabled above the old 102,400-byte cap (TP)
6. Tap "Send"
7. Expect visible: "Sending"
8. Advance the simulated clock 1000 ms
9. Expect visible: "Sent"
10. Assert: the whole 102,401-byte message is in the transcript (nothing cut)

### C-027-4 DEC-150, US-027.4: a 1 MiB message is sent in chunks with progress and Cancel; Cancel keeps the text (Not sent, Retry); Retry sends it whole

- Stories: US-027 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Sketch onboarding copy}/chat (deep link, same as a notification or shortcut)
2. Do: fill the composer with 1 MiB
3. Expect NOT visible: "Message too long"
4. Tap "Send"
5. Advance the simulated clock 300 ms
6. Expect visible: "/Sending \d+ %/"
7. Assert: a control named "Cancel" is visible
8. Tap "Cancel"
9. Expect visible: "Not sent"
10. Assert: a control named "Retry" is visible
11. Assert: no Cancel button is left
12. Tap "Retry"
13. Advance the simulated clock 400 ms
14. Expect visible: "/Sending \d+ %/"
15. Advance the simulated clock 2000 ms
16. Expect visible: "Sent"
17. Expect NOT visible: "Not sent"
18. Assert: the whole 1 MiB message was delivered byte-identical (TP) and no Cancel is left

### C-027-5 DEC-150: an unknown slash command is sent as typed (TP); a known one is not changed; nothing is blocked client-side (TN)

- Stories: US-027, US-032 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Sketch onboarding copy}/chat (deep link, same as a notification or shortcut)
2. Type "/frobnicate --now" into field "field:Message"
3. Assert: Send is enabled for an unknown command
4. Tap "Send"
5. Expect visible: "Sending"
6. Expect visible: "/frobnicate --now"
7. Expect NOT visible: "Unknown command"
8. Advance the simulated clock 500 ms
9. Expect visible: "Sent"

### C-027-6 DEC-150, US-175: /exit and /quit in the composer detach: system row, nothing sent or queued (TP); "/exit now" and "say /exit" are sent as typed (TN)

- Stories: US-175, US-027 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Sketch onboarding copy}/chat (deep link, same as a notification or shortcut)
2. Type "/exit" into field "field:Message"
3. Tap "Send"
4. Expect visible: "Detached. The session keeps running."
5. Expect NOT visible: "Sending"
6. Assert: the composer is empty and no user bubble /exit exists
7. Type "/quit" into field "field:Message"
8. Tap "Send"
9. Assert: a second row for /quit
10. Type "/exit now" into field "field:Message"
11. Tap "Send"
12. Expect visible: "Sending"
13. Expect visible: "/exit now"

### C-027-7 DEC-150: /exit detaches also while the agent works: nothing is queued

- Stories: US-175, US-027 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Type "/exit" into field "field:Message"
3. Tap "Send"
4. Expect visible: "Detached. The session keeps running."
5. Expect NOT visible: "Queued"

### C-041-3 DEC-150, US-175: Terminal: an unknown slash command is sent as typed and answered by the program (TP), never "Unknown command" (TN)

- Stories: US-041, US-175 | Screens: SC-16 | Owner: b10-terminal | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/terminal (deep link, same as a notification or shortcut)
2. Advance the simulated clock 1500 ms
3. Expect visible: "esc to interrupt"
4. Do: focus the terminal input
5. Press key /
6. Press key f
7. Press key o
8. Press key o
9. Press key Enter
10. Advance the simulated clock 1500 ms
11. Expect NOT visible: "Unknown command"
12. Expect visible: "/foo"
13. Expect visible: "Noted."

### C-041-4 DEC-150, US-175: Terminal: /exit and Ctrl+D on an empty prompt detach (row, nothing sent); Ctrl+D on a non-empty prompt does nothing

- Stories: US-041, US-175 | Screens: SC-16 | Owner: b10-terminal | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/terminal (deep link, same as a notification or shortcut)
2. Advance the simulated clock 1500 ms
3. Expect visible: "esc to interrupt"
4. Do: focus the terminal input
5. Press key /
6. Press key e
7. Press key x
8. Press key i
9. Press key t
10. Press key Enter
11. Advance the simulated clock 1500 ms
12. Expect visible: "Detached. The session keeps running."
13. Expect NOT visible: "Noted."
14. Press key a
15. Press key Control+d
16. Assert: one row only: a non-empty prompt is not a detach
17. Press key Backspace
18. Press key Control+d
19. Assert: an empty prompt detaches again

### C-041-5 DEC-150: Terminal paste has no cap: 100,000 characters and a 5,000-character line pass whole (TP); control characters are still removed (TN)

- Stories: US-041 | Screens: SC-16 | Owner: b10-terminal | Presets: phone, tablet-landscape
1. Assert: sanitizePaste keeps every character
2. Assert: control characters and ESC are still removed
3. Assert: a bracketed paste of 100,000 characters reaches the program whole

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
3. Tap "End session"
4. Expect visible: "Interrupt only stops the current turn"
5. Expect keyboard focus on "Cancel"
6. Press key Escape
7. Expect NOT visible: "Interrupt only stops the current turn"
8. Assert: Fix flaky login test state is working
9. Assert: the working line is still shown

### C-126-2 Esc in the composer stops a running turn from 840 dp with a hardware keyboard, and never below 840 dp; no "Esc to stop" hint is drawn (US-126.2, H-15)

- Stories: US-126 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Panel toggle "Hardware keyboard attached" = true
2. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
3. Expect NOT visible: "Esc to stop"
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
9. Assert: the slider reads Low at the first step and Extra high at the last, each being applied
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
8. Tap "button:Approvals"
9. Expect visible: "Allowed by you"
10. Assert: Add rate limiter state is working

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
9. Tap "button:Approvals"
10. Expect visible: "Denied by you"
11. Expect visible: "Reason: Do not touch production"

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
9. Tap "button:Approvals"
10. Expect visible: "Answered here"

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
10. Tap "button:Approvals"
11. Expect visible: "Answered here"

### C-037-1 Plan review: summary card, Open plan link, a general note sent as feedback after the fingerprint (US-037.3)

- Stories: US-037 | Screens: SC-27 | Owner: b08-cards | Presets: phone, tablet-landscape
1. Open route #/session/{Plan dark mode}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "Plan ready: 6 steps"
3. Tap "Open plan"
4. Expect visible: "Dark mode for the settings page"
5. Type "Skip the docs step" into field "field:General note"
6. Tap "Send feedback"
7. Expect visible: "/Confirm it.s you/"
8. Tap "Fingerprint sensor"
9. Advance the simulated clock 700 ms
10. Advance the simulated clock 500 ms
11. Expect visible: "Feedback sent"

### C-037-2 Plan review: approve with manual edits or with auto mode, both behind the biometric (DEC-176)

- Stories: US-037 | Screens: SC-27, SC-73 | Owner: b08-cards | Presets: phone, tablet-landscape
1. Open route #/session/{Plan dark mode}/chat (deep link, same as a notification or shortcut)
2. Scroll the transcript or list until visible: "Plan ready: 6 steps"
3. Tap "Open plan"
4. Assert: a control named "Approve, ask before edits" is visible
5. Assert: a control named "Approve, use auto mode" is visible
6. Tap "Approve, ask before edits"
7. Expect visible: "/Confirm it.s you/"
8. Tap "Fingerprint sensor"
9. Advance the simulated clock 700 ms
10. Advance the simulated clock 500 ms
11. Expect visible: "Answered here"

### C-038-1 Card lifecycle: expired, answered on computer

- Stories: US-038 | Screens: SC-24 | Owner: b08-cards | Presets: phone
1. Open route #/session/{Refactor parser}/chat (deep link, same as a notification or shortcut)
2. Tap "button:Approvals"
3. Expect visible: "Timed out. Answer it in the Terminal."
4. Assert: a control named "Open Terminal" is visible
5. Press key Escape
6. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
7. Tap "button:Approvals"
8. Expect visible: "Answered on Studio desktop"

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

### C-049-1 Session open in VS Code is read-only; Continue here asks first, and offline shows the how-to sheet

- Stories: US-049 | Screens: SC-18, SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/session/{Explore caching}/chat (deep link, same as a notification or shortcut)
2. Expect visible: "/Read-only . open in Visual Studio Code on Studio desktop/"
3. Assert: the composer slot is one read-only line: no text field and no Send
4. Tap "Continue here"
5. Expect visible: "The tab on Studio desktop closes."
6. Tap "Cancel"
7. Expect visible: "/Read-only . open in Visual Studio Code/"
8. Do: the computer goes offline
9. Tap "Continue here"
10. Expect visible: "close the chat tab"
11. Tap "Got it"
12. Expect NOT visible: "Got it"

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

### C-103-1 Attach a photo: picker, upload with progress and Cancel, token [Image #N] added to the message with a chip (US-190); DEC-150: no size refusal, a 24 MiB photo is offered and uploaded

- Stories: US-103 | Screens: SC-72 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Add to message"
3. Tap "Attach photo"
4. Expect NOT visible: "too large"
5. Expect NOT visible: "limit 20 MiB"
6. Assert: the 24 MiB photo is enabled (TN: not refused)
7. Tap "whiteboard_scan.png"
8. Advance the simulated clock 500 ms
9. Expect visible: "/Uploading whiteboard_scan.png . \d+ %/"
10. Assert: a control named "Cancel" is visible
11. Tap "Cancel"
12. Expect visible: "IMG_0042.jpg"
13. Assert: Cancel adds nothing to the message
14. Tap "whiteboard_scan.png"
15. Advance the simulated clock 3000 ms
16. Assert: the token of the photo is added to the message (US-190)
17. Expect visible: "[Image #1] whiteboard_scan.png"

### C-103-2 Attach a small photo: the upload ends by itself and the token is added (US-190)

- Stories: US-103 | Screens: SC-72 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Add to message"
3. Tap "Attach photo"
4. Tap "IMG_0042.jpg"
5. Advance the simulated clock 1000 ms
6. Assert: the token of the photo is added to the message (US-190)
7. Expect visible: "[Image #1] IMG_0042.jpg"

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
5. Assert: the composer text itself holds the quote: "> selection" then one line break, no blank line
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
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Tap "Message actions"
3. Tap "Rewind to here"
4. Expect visible: "This message and everything after it leave the conversation"
5. Expect visible: "They stay in the history as rewound"
6. Expect keyboard focus on "Cancel"
7. Tap "Cancel"
8. Expect NOT visible: "This message and everything after it leave the conversation"
9. Assert: Cancel left the composer empty
10. Assert: Cancel marked nothing rewound
11. Tap "Message actions"
12. Tap "Rewind to here"
13. Tap "Rewind"
14. Advance the simulated clock 700 ms
15. Assert: the composer is pre-filled with the rewound message
16. Assert: later entries are marked rewound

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
9. Expect visible: "Compacts when this turn ends."
10. Open route #/session/{Workspace-wide lint}/chat (deep link, same as a notification or shortcut)
11. Assert: a control named "Context 88 % used" is visible
12. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
13. Assert: a control named "Context 31 % used" is visible

### C-145-2 T3: Compact now on an idle session runs at once and shows the working line with the verb "Compacting conversation"

- Stories: US-024, US-145 | Screens: SC-15, SC-88 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Tap "Compact conversation"
4. Assert: the working line verb is "Compacting conversation…" with elapsed time

### C-145-3 T3: when compaction ends the transcript gets "Compacted · N% of 1M context · HH:MM", its tokens under it, and the ring falls

- Stories: US-024, US-145 | Screens: SC-15, SC-88 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Tap "Compact conversation"
4. Advance the simulated clock 8000 ms
5. Expect visible: "/Compacted . \d+% of 1M context . \d\d:\d\d/"
6. Tap "/Compacted . \d+%/"
7. Expect visible: "/\d+k . \d+k tokens/"
8. Assert: the ring dropped below its old 31 %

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

### BC-CH1 US-214: Chat history lists your prompts newest first; a search finds both sides with "You" or "AI" and the words marked; a tap scrolls to the message and tints it (TP)

- Stories: US-214 | Screens: SC-15, SC-104 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: put 3 entries in the transcript of s05
3. Tap "More actions"
4. Tap "Chat history"
5. Assert: your prompts only, newest first
6. Type "BADGE" into field "field:Search this chat"
7. Assert: both sides, newest first, the hit marked, the accents and case aside
8. Type "cafe" into field "field:Search this chat"
9. Expect visible: "1 message"
10. Tap "/Fix the Café badge/"
11. Assert: the sheet closed and the message is tinted and has the focus
12. Advance the simulated clock 1600 ms
13. Assert: the tint is gone
14. Assert: no "null" or "undefined" is shown

### BC-CH2 US-214: no match, no messages and no connection each say so; tool output and thoughts are never searched (TN)

- Stories: US-214 | Screens: SC-104 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: put 3 entries in the transcript of s05
3. Tap "More actions"
4. Tap "Chat history"
5. Type "secretname" into field "field:Search this chat"
6. Expect visible: "No matches."
7. Type "" into field "field:Search this chat"
8. Expect visible: "1 message"
9. Do: put 0 entries in the transcript of s05
10. Expect visible: "No messages yet."
11. Do: the computer goes offline
12. Expect visible: "Needs a connection to Studio desktop."
13. Assert: no "null" or "undefined" is shown

### BC-CH3 US-214: 120 prompts come in pages of 50 with no cap; a hit far up is drawn before the jump (limit)

- Stories: US-214 | Screens: SC-104, SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: put 120 entries in the transcript of s05
3. Tap "More actions"
4. Tap "Chat history"
5. Expect visible: "120 messages"
6. Assert: the first page holds 50
7. Tap "Show more"
8. Tap "Show more"
9. Assert: all 120, and no button left
10. Tap "/^prompt number 1 /"
11. Assert: the first message is on the page and tinted

### BC-CH4 US-214: from 600 dp the app bar has a Chat history button; on a phone it is the first chat item of the menu

- Stories: US-214 | Screens: SC-15, SC-104 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Assert: the button only from 600 dp
3. Tap "More actions"
4. Assert: first chat item

### BC-RC1 US-215: with a hardware keyboard Up walks your prompts newest first, Down returns and the draft comes back; nothing is sent (TP)

- Stories: US-215 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: put 4 entries in the transcript of s05
3. Panel toggle "Hardware keyboard attached" = true
4. Type "my draft" into field "field:Message"
5. Do: put the caret in the message box
6. Do: caret to the start
7. Press key ArrowUp
8. Assert: the message box holds "second prompt"
9. Press key ArrowUp
10. Assert: the message box holds "first prompt"
11. Press key ArrowUp
12. Assert: the message box holds "first prompt"
13. Press key End
14. Press key ArrowDown
15. Assert: the message box holds "second prompt"
16. Press key ArrowDown
17. Assert: the message box holds "my draft"
18. Assert: the stored draft never changed
19. Assert: nothing was sent or held

### BC-RC2 US-215: without a hardware keyboard, on a later or wrapped line, or with a modifier, Up is left to the box (TN)

- Stories: US-215 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: put 1 entries in the transcript of s05
3. Type "" into field "field:Message"
4. Do: put the caret in the message box
5. Press key ArrowUp
6. Assert: the message box holds ""
7. Panel toggle "Hardware keyboard attached" = true
8. Type "line one
line two" into field "field:Message"
9. Do: put the caret in the message box
10. Press key ArrowUp
11. Assert: the message box holds "line one\nline two"
12. Type "a long line that wraps in the box a long line that wraps in the box a long line that wraps in the box a long line that wraps in the box a long line that wraps in the box a long line that wraps in the box " into field "field:Message"
13. Do: put the caret in the message box
14. Press key ArrowUp
15. Assert: the wrapped text stays
16. Type "" into field "field:Message"
17. Do: put the caret in the message box
18. Press key Shift+ArrowUp
19. Assert: the message box holds ""
20. Press key ArrowDown
21. Assert: the message box holds ""
22. Press key ArrowUp
23. Assert: the message box holds "old prompt"

### BC-RC3 US-215: "Previous prompts" in "+" lists them; a tap puts the text in the box, after a draft, and never sends

- Stories: US-215 | Screens: SC-15, SC-104 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: put 2 entries in the transcript of s05
3. Tap "Add to message"
4. Tap "Previous prompts"
5. Expect visible: "Previous prompts"
6. Tap "/run the tests/"
7. Assert: the message box holds "run the tests"
8. Tap "Add to message"
9. Tap "Previous prompts"
10. Tap "/update the readme/"
11. Assert: the message box holds "run the tests\n\nupdate the readme"
12. Assert: nothing was sent or held

### BC-RC4 US-215: a touch long press on the empty box opens the list; with text in the box it does not (TP and TN)

- Stories: US-215 | Screens: SC-15, SC-104 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: put 1 entries in the transcript of s05
3. Do: long press the empty box
4. Expect visible: "Previous prompts"
5. Press key Escape
6. Type "typing" into field "field:Message"
7. Do: long press a box with text
8. Assert: no list

### BC-RC5 US-215: a quote or an answer put in the box while a prompt is recalled goes into the draft, which is never lost

- Stories: US-215 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: put 2 entries in the transcript of s05
3. Panel toggle "Hardware keyboard attached" = true
4. Type "my draft" into field "field:Message"
5. Do: put the caret in the message box
6. Do: caret to the start
7. Press key ArrowUp
8. Assert: the message box holds "old prompt"
9. Triple-click (select the paragraph) "an answer to quote"
10. Tap "Quote selection"
11. Assert: the message box holds "my draft\n> an answer to quote\n"
12. Assert: the stored draft is the box
13. Do: put the caret in the message box
14. Do: caret to the start
15. Press key ArrowUp
16. Assert: the message box holds "old prompt"
17. Do: an answer button puts its text in the box
18. Assert: the message box holds "my draft\n> an answer to quote\n\nO-4: yes"
19. Assert: nothing was sent or held

### BC-SM1 US-216: the chat menu is one flat list with the familiar-vscode labels in order, the destructive item last and red, no submenu

- Stories: US-216 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Assert: labels in order
4. Assert: Delete is the danger item

### BC-SM2 US-216: Manage directory shows the primary, the added and the settings directories, follows changes and points to /permissions

- Stories: US-216 | Screens: SC-106 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "Manage directory"
4. Expect visible: "Primary"
5. Expect visible: "Added in this session"
6. Expect visible: "From settings"
7. Expect visible: "~/work/design-tokens"
8. Expect visible: "None"
9. Do: a directory is added at the computer
10. Expect visible: "/home/dev/work/shared-ui"
11. Expect visible: "To remove a directory, run /permissions in the terminal."
12. Assert: no "null" or "undefined" is shown
13. Tap "Open Terminal"
14. Assert: the terminal view

### BC-SM3 F-119: a directory whose name holds an invisible or control character is refused; ordinary Unicode names are not (TP and TN)

- Stories: US-216 | Screens: SC-12 | Owner: b04-projects | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Assert: refused and accepted names

### BC-SM4 US-216: Add directory is off with its reason for a session that is not running; Manage directory still opens (TN)

- Stories: US-216 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Explore caching}/chat (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Assert: off, with the reason
4. Assert: Manage directory is offered

### BC-CP1 US-218: Compact now during a turn is held ("Compacts when this turn ends."), once, and runs at the turn end: divider with percent and time, no /compact bubble

- Stories: US-218 | Screens: SC-15, SC-88 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Context 62"
3. Expect visible: "Compacts when this turn ends."
4. Tap "Compact now"
5. Expect visible: "Compacts when this turn ends."
6. Tap "Context 62"
7. Assert: a second request is off
8. Press key Escape
9. Assert: one held compaction, only removable
10. Do: the turn ends
11. Advance the simulated clock 600 ms
12. Expect visible: "Compacting conversation"
13. Advance the simulated clock 5000 ms
14. Scroll the transcript or list until visible: "/Compacted · \d+% of 1M context · \d\d:\d\d/"
15. Assert: no /compact bubble and nothing held
16. Assert: no "null" or "undefined" is shown

### BC-CP3 US-218: with a queued message ahead, a held compaction says it waits for the queued messages; once that one is removed it says it runs at the turn end

- Stories: US-218 | Screens: SC-15, SC-88 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Type "first this" into field "field:Message"
3. Tap "Queue message"
4. Tap "Context 62"
5. Expect visible: "Compacts after the queued messages are sent or removed."
6. Expect NOT visible: "Compacts when this turn ends."
7. Tap "Compact now"
8. Expect visible: "Compacts after the queued messages are sent or removed."
9. Expect NOT visible: "Compacts when this turn ends."
10. Do: remove the queued message
11. Advance the simulated clock 300 ms
12. Assert: the held compaction is alone and reads that it runs at the turn end

### BC-CP2 US-218: a "Prompt is too long" row offers Compact now; another error does not (TP and TN); an automatic compaction reads "Auto-compacted"

- Stories: US-218 | Screens: IS-27, SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-27
3. Expect visible: "Prompt is too long."
4. Tap "Compact now"
5. Expect visible: "Compacting conversation"
6. Advance the simulated clock 5000 ms
7. Expect visible: "/Compacted · \d+% of 1M context/"
8. Do: put 4 entries in the transcript of s05
9. Expect visible: "/Auto-compacted · 97% of 1M context · \d\d:\d\d/"
10. Expect NOT visible: "Compact now"
11. Assert: no "null" or "undefined" is shown

### BC-FV1 US-217: Focus view keeps tool calls, diffs and thoughts as one-line headers that a tap opens; off again the view is as before

- Stories: US-217 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: put 5 entries in the transcript of s05
3. Do: turn Focus view on
4. Expect visible: "Ran a command"
5. Expect visible: "Edited a.ts"
6. Expect visible: "Thinking"
7. Expect NOT visible: "private thought"
8. Expect NOT visible: "20 passed"
9. Tap "/Ran a command/"
10. Expect visible: "npm test"
11. Tap "/Edited a.ts/"
12. Expect visible: "src/a.ts"
13. Do: turn it off
14. Expect NOT visible: "Edited a.ts"
15. Expect visible: "src/a.ts"

### BC-TM1 F-114: the time of your message stands above its bubble

- Stories: US-217 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: put 1 entries in the transcript of s05
3. Assert: above

### BC-CC1 US-219: the cache clock is a button; 5 min or 1 hour with the current one marked; a choice saves and holds for the next reply

- Stories: US-219 | Screens: SC-15, SC-105 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: put 2 entries in the transcript of s05
3. Do: press the clock (in the footer or its overflow menu)
4. Expect visible: "Cache lifetime"
5. Assert: 5 min is current
6. Tap "1 hour"
7. Expect visible: "Saving..."
8. Advance the simulated clock 700 ms
9. Expect visible: "Saved"
10. Assert: marked and written
11. Assert: the next reply uses it
12. Assert: no "null" or "undefined" is shown

### BC-CC2 US-219: a failed write says "Could not save." and keeps the old choice; offline the choices are off (TN)

- Stories: US-219 | Screens: SC-105 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: open the popover
3. Do: the computer refuses writes
4. Tap "1 hour"
5. Advance the simulated clock 700 ms
6. Expect visible: "Could not save."
7. Assert: nothing written
8. Do: offline
9. Expect visible: "Needs a connection to Studio desktop."
10. Assert: both off

### BC-LD1 US-220: loading shows nothing under 150 ms, then a bar and one line, after 10 s the slow line (limit)

- Stories: US-220 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: the transcript is being read
3. Advance the simulated clock 100 ms
4. Assert: nothing yet
5. Advance the simulated clock 100 ms
6. Expect visible: "Loading this session..."
7. Expect NOT visible: "This is taking longer than usual."
8. Advance the simulated clock 10000 ms
9. Expect visible: "This is taking longer than usual."
10. Do: it arrives
11. Expect NOT visible: "Loading this session..."

### BC-LD2 US-220: a new session takes messages while it starts and sends them once; a failed start keeps them, says so and Retry sends them

- Stories: US-220 | Screens: IS-28, SC-14, SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-28
3. Type "start here" into field "field:Prompt"
4. Tap "Start session"
5. Tap "Not now" if it is shown within 1 s (optional confirmation)
6. Advance the simulated clock 200 ms
7. Expect visible: "Starting the session..."
8. Type "held one" into field "field:Message"
9. Tap "Queue message"
10. Advance the simulated clock 2000 ms
11. Expect visible: "Could not start the session."
12. Expect visible: "held one"
13. Type "still typing" into field "field:Message"
14. Tap "Retry"
15. Advance the simulated clock 200 ms
16. Expect visible: "Starting the session..."
17. Advance the simulated clock 4000 ms
18. Expect NOT visible: "Could not start the session."
19. Assert: the held message is waiting for the turn or sent once, the typed text stays
20. Assert: no "null" or "undefined" is shown

### BC-CT1 US-221: Continue here asks first; Cancel stays read-only; confirmed, the tab closes and the chat is live

- Stories: US-221 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Explore caching}/chat (deep link, same as a notification or shortcut)
2. Tap "Continue here"
3. Expect visible: "The tab on Studio desktop closes."
4. Expect NOT visible: "stay held"
5. Tap "Cancel"
6. Assert: still read-only
7. Tap "Continue here"
8. Tap "Continue here"
9. Expect visible: "Now running in the background"
10. Assert: writable

### BC-CT2 US-221: where the tab cannot be closed (terminal attach, offline, another window) the steps are shown and nothing changes (TN)

- Stories: US-221 | Screens: SC-15, SC-18 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Explore caching}/chat (deep link, same as a notification or shortcut)
2. Do: the computer changes the session s08
3. Tap "Continue here"
4. Expect visible: "How to continue here"
5. Expect NOT visible: "closes."
6. Press key Escape
7. Do: the computer changes the session s08
8. Do: offline
9. Tap "Continue here"
10. Expect visible: "How to continue here"
11. Assert: unchanged

### BC-CT3 US-221: a takeover sends nothing: a queued message stays held until "Send now", and what is queued after it waits behind it (TP and TN)

- Stories: US-221, US-194 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Explore caching}/chat (deep link, same as a notification or shortcut)
2. Do: a message was queued before the panel took the session
3. Tap "Continue here"
4. Expect visible: "Queued messages stay held until you send them."
5. Tap "Continue here"
6. Advance the simulated clock 3000 ms
7. Expect visible: "Held until you send it"
8. Do: another one is queued
9. Advance the simulated clock 3000 ms
10. Assert: nothing was sent
11. Tap "/Send now queued message: held: deploy now/"
12. Advance the simulated clock 900 ms
13. Assert: the held one is sent once, the later one still waits for the turn
14. Advance the simulated clock 12000 ms
15. Assert: then it goes by itself

### BC-ST1 US-222: a reply appears line by line and the turn ends after its last line; with the setting off it appears whole (TP and TN)

- Stories: US-222 | Screens: SC-15, SC-39 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: a turn with a four line reply
3. Advance the simulated clock 150 ms
4. Assert: the first line, still working
5. Advance the simulated clock 100 ms
6. Expect visible: "line two"
7. Expect NOT visible: "line four"
8. Advance the simulated clock 500 ms
9. Assert: whole, formatted, the turn over
10. Do: setting off
11. Advance the simulated clock 150 ms
12. Assert: whole at once

### BC-ST2 US-222: Stop keeps the lines already written; a reply of 20,000 lines is drawn in at most 40 steps (limit)

- Stories: US-222 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: start a long reply
3. Advance the simulated clock 350 ms
4. Do: stop
5. Advance the simulated clock 5000 ms
6. Assert: partial, not streaming, no more patches
7. Do: let one run out
8. Advance the simulated clock 6000 ms
9. Assert: at most 40 drawings and the end

### BC-DL1 US-223: the delete question names the queued messages; deleting drops them, closes the chat's pane and viewers; a restore opens the chat again

- Stories: US-223 | Screens: SC-56, SC-15, SC-106 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: two held messages
3. Do: ask to delete
4. Expect visible: "2 queued messages will be discarded."
5. Press key Escape
6. Do: one sheet of the chat is open when it is deleted elsewhere
7. Expect visible: "From settings"
8. Do: delete from the list
9. Expect visible: "This session no longer exists"
10. Assert: the sheet closed, nothing held, no menu left
11. Do: restore it
12. Advance the simulated clock 100 ms
13. Assert: the chat is back
14. Assert: no "null" or "undefined" is shown

### BC-DL3 US-223: a delete behind the app lock closes the screens that name the session and never the lock; a lock that was closed comes back (TP and TN)

- Stories: US-223, US-071 | Screens: SC-43, SC-15 | Owner: b15-sys-lib | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: two viewers are open, one of this chat and one of another, then the app locks
3. Do: the session is deleted on the computer
4. Advance the simulated clock 100 ms
5. Assert: the lock stays
6. Assert: only the viewer of the deleted chat is closed
7. Do: something closes every overlay, then the app is asked to lock again
8. Assert: the lock is back
9. Do: return from the background after a long time
10. Assert: the resume locks
11. Do: unlock
12. Assert: SC-43 is closed

### BC-DL4 US-223: a sheet the user cannot dismiss stays when the session it names is deleted (TN)

- Stories: US-223 | Screens: SC-73, SC-15 | Owner: b15-sys-lib | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: the system prompt for this session is open
3. Assert: SC-73 stays
4. Do: the session is deleted on the computer
5. Advance the simulated clock 100 ms
6. Assert: SC-73 stays

### BC-DL2 F-151: "Ungrouped" is named only when a group exists

- Stories: US-223 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Assert: the name follows the groups

### BC-ID1 A session with no state shows the idle icon and the word Idle, never Working (TN)

- Stories: US-195 | Screens: SC-09, SC-15 | Owner: b03-inbox | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: the computer changes the session s05
3. Tap "More actions"
4. Tap "Details"
5. Assert: Details says Idle
6. Press key Escape
7. Assert: the icon, the word, the list details and the composer agree

### DG-1 Owner request 2026-12-22 (via familiar-vscode): a reply with a familiar-digest block shows rows instead of the fence (the text around it stays, the block is never shown as code); a reply with a numbered "Decided for you" list gets a card of decided items tagged "Read from text" and never a question button

- Stories: US-177 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Expect visible: "Which layout for the --help output?"
4. Expect visible: "Use Mermaid for the flag diagrams"
5. Expect visible: "Evidence: CLAUDE.md:42"
6. Assert: the fence is gone: no code block holds the tag or the JSON
7. Assert: the text before and after the block stays
8. Assert: a question row has option buttons; the decided rows have none
9. Open route #/session/{Docs sweep}/chat (deep link, same as a notification or shortcut)
10. Do: install the digest probes
11. Expect visible: "Read from text"
12. Expect visible: "Moved the install steps into README.md"
13. Assert: three decided rows tagged "Read from text" and not one answer button (a question is never read from prose)
14. Assert: the numbered list stays readable in the reply text

### DG-2 DEC-152: a tap on an option sends exactly "{id}: {label}" as a visible user message, built from the visible fields; a tap on Seen or on a decided row sends nothing

- Stories: US-178 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Assert: nothing was sent: no prompt equals "O-4: Yes"
4. Tap "button:Yes, recommended. Sends O-4: Yes"
5. Assert: the last prompt in the transcript is exactly "O-4: Yes"
6. Expect visible: "Answered: Yes"
7. Assert: the message is a plain prompt: no biometric sheet and no card was raised
8. Assert: the row collapsed to one line and the question has no buttons left
9. Do: tap Seen on decision 13
10. Assert: Seen sent nothing (the last prompt is still the answer)

### DG-3 DEC-152: a long press puts the text in the composer as a draft and sends nothing; a press shows the exact string and sliding off the button cancels; a short tap afterwards still sends

- Stories: US-178 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Press and hold (touch long-press, 0.7 s) "button:No. Sends O-4: No"
4. Assert: the composer holds exactly "O-4: No"
5. Assert: nothing was sent: no prompt equals "O-4: No"
6. Assert: focus is in the message box
7. Assert: the row is still open: a draft answers nothing
8. Do: clear the box
9. Tap "button:Yes, recommended. Sends O-4: Yes"
10. Assert: a plain tap after the long press sends

### DG-19 DEC-152: pressing an option shows the exact string above it ("Sends" and the text) after 150 ms; sliding off the button before release cancels: nothing is sent or drafted

- Stories: US-178 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Do: press the "No" button of O-4 and keep it down
4. Assert: the bubble names the route and shows exactly "O-4: No"
5. Do: slide off the button and release
6. Assert: the bubble is gone
7. Assert: nothing was sent: no prompt equals "O-4: No"
8. Assert: nothing was put in the composer

### DG-4 DEC-152: an option with control, bidi or zero-width characters is shown with visible <U+...> chips, is not a button and is never marked Recommended (also when the assistant marked it); the other options and a safe recommended option keep working

- Stories: US-177, US-178 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Expect visible: "<U+200B>"
4. Expect visible: "<U+202E>"
5. Expect visible: "Use "Something else…""
6. Assert: no button carries a hidden-character label; "main" is a button
7. Assert: no option of O-20 is marked Recommended, though the assistant marked the hidden one
8. Assert: the safe recommended option of O-9 is marked and says "Recommended"
9. Assert: the question text shows its hidden character
10. Assert: the send path refuses an unsafe option even when asked directly

### DG-5 DEC-152, US-181: while a card waits for the answer a digest tap is refused (nothing sent, the reason shows once at the top, buttons are aria-disabled); the box still takes a long press; a session that is not waiting still sends

- Stories: US-181 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Do: add a digest reply with one question to the session
4. Assert: the card shows the question
5. Assert: the buttons are aria-disabled and the reason line shows
6. Do: click option "Alpha" of q:O-77
7. Assert: nothing was sent: no prompt equals "O-77: Alpha"
8. Expect visible: "A card is waiting for your answer"
9. Press and hold (touch long-press, 0.7 s) "button:Beta. Sends O-77: Beta"
10. Assert: a long press still puts it in the composer
11. Assert: nothing was sent: no prompt equals "O-77: Beta"
12. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
13. Do: install the digest probes
14. Tap "button:Yes, recommended. Sends O-4: Yes"
15. Assert: in a session that does not wait, the same tap sends

### DG-6 DEC-152: in bypass permissions mode a tap puts the text in the composer as a draft instead of sending (no approval card could stand between a misleading label and an action); in the default mode it sends

- Stories: US-181 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Do: switch the session to bypass permissions
4. Assert: the reason line says the answer goes to the box
5. Tap "button:Yes, recommended"
6. Assert: the composer holds exactly "O-4: Yes"
7. Assert: nothing was sent: no prompt equals "O-4: Yes"
8. Do: clear the box and back to the default mode
9. Tap "button:Yes, recommended"
10. Assert: in the default mode the same tap sends

### DG-7 DEC-152: a tap on an older revision sends nothing, says "This changed. Review it again." and the rows show the newer revision; a tap on the newer row sends exactly once

- Stories: US-178 | Screens: SC-102, SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Do: open the Decisions sheet from the chip
4. Assert: the Decisions sheet is open
5. Do: keep a reference to the old "Yes" button of O-4
6. Do: the assistant asks O-4 again with a different text
7. Expect visible: "1 new. Show"
8. Assert: the old row is replaced in place: "Replaced by a newer version"
9. Do: tap the OLD button
10. Expect visible: "This changed. Review it again."
11. Assert: the stale tap sent nothing
12. Assert: the stale tap refreshed the rows: the bar is gone and the newer text is shown
13. Do: tap the NEW "Yes"
14. Assert: the tap on the current row sent
15. Assert: exactly one prompt was sent

### DG-8 DEC-153: the chip shows the waiting count ("3", name "3 decisions waiting. Open the list"), goes down when one is answered, is quiet with "decided" when only unseen decisions stand, and is hidden at 0 and 0; the Command menu row "Decisions" opens an empty state when nothing exists

- Stories: US-180 | Screens: SC-15, SC-22, SC-102 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Assert: the chip reads 3 and is named
4. Tap "button:Yes, recommended. Sends O-4: Yes"
5. Assert: the count went down to 2
6. Do: answer the other two questions and mark the decisions Seen
7. Assert: only decisions stand: the chip is quiet and says decided
8. Do: mark both decisions Seen
9. Assert: the chip is hidden at 0 and 0
10. Do: open the Command menu
11. Tap "Decisions"
12. Assert: the Decisions sheet is open
13. Expect visible: "Nothing waiting · 0 decided"
14. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
15. Do: install the digest probes
16. Assert: a session without a digest has no chip
17. Do: open the Command menu
18. Tap "Decisions"
19. Assert: the Decisions sheet is open
20. Expect visible: "No decisions yet"
21. Expect visible: "When the agent asks you something or decides for you, it appears here."

### DG-9 DEC-153: while the sheet is open a new item is counted in an "N new. Show" bar and no row moves under the pointer; the bar inserts them; without a new item there is no bar

- Stories: US-180 | Screens: SC-102 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Do: open the Decisions sheet from the chip
4. Assert: the Decisions sheet is open
5. Assert: no new-items bar yet
6. Do: remember the order and place of the rows
7. Do: a new question arrives
8. Assert: the bar says "1 new. Show"
9. Assert: every row is where it was and the new one is not inserted
10. Tap "button:=1 new. Show"
11. Assert: the new row is in and the bar is gone

### DG-10 US-181: offline the option buttons are aria-disabled with the reason, a tap sends nothing and is never held in the offline queue, and a long press still puts the text in the composer; read-only: no box, both routes refuse with the reason

- Stories: US-181 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Do: go offline
4. Advance the simulated clock 400 ms
5. Assert: the buttons are disabled and the reason names the computer
6. Do: click option "Yes" of q:O-4
7. Assert: nothing was sent: no prompt equals "O-4: Yes"
8. Assert: nothing waits in the offline queue
9. Press and hold (touch long-press, 0.7 s) "button:No. Sends O-4: No"
10. Assert: offline, a long press puts it in the composer
11. Do: back online, then the session opens elsewhere (read-only)
12. Advance the simulated clock 400 ms
13. Assert: read-only: the reason shows and no box exists
14. Do: ask for both routes directly
15. Assert: both were refused and nothing was sent or drafted

### DG-11 DEC-153: a digest item is not "Needs you": adding open questions to a session leaves the Needs you count, the sticky bar and the sidebar unchanged (a card that blocks the CLI does count)

- Stories: US-181, US-180 | Screens: SC-09, SC-15 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Do: read the Needs you count
4. Do: add three open questions to a session
5. Assert: the Needs you count is the same and the session is not listed in it
6. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
7. Do: install the digest probes
8. Assert: the session has no sticky "Needs you" bar though three questions wait
9. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
10. Do: install the digest probes
11. Do: add a digest reply with one question to the session
12. Assert: a card that blocks the CLI still counts: the session is waiting and the digest question is a separate thing

### DG-12 DEC-152: Undo is two steps: the tap puts exactly "undo #12" in the composer and sends nothing; Send in the composer sends it and the row reads "Undo requested"; a decision with undoable false has no Undo button

- Stories: US-179 | Screens: SC-15, SC-102 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Do: open the Decisions sheet from the chip
4. Assert: the Decisions sheet is open
5. Assert: decision 12 has Undo and Seen; decision 13 has Seen only and its note
6. Do: tap Undo on decision 12
7. Assert: step one: the composer holds exactly undo #12
8. Assert: step one sent nothing
9. Assert: the sheet closed and focus is in the box
10. Tap "button:Send"
11. Assert: step two: Send sent it
12. Do: open the Decisions sheet from the chip
13. Assert: the Decisions sheet is open
14. Assert: the row reads "Undo requested"

### DG-23 DEC-152: Undo never joins a draft, because the sent text must be ONLY "undo #{n}": with a non-empty composer Undo is refused with "Send or clear your message first, then Undo.", the draft is left exactly as it was and nothing is written or sent; with an empty composer it gives exactly "undo #12"

- Stories: US-179 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Do: type a half-written message
4. Advance the simulated clock 300 ms
5. Do: tap Undo on decision 12
6. Expect visible: "Send or clear your message first, then Undo."
7. Assert: the draft is untouched
8. Assert: nothing was sent: no prompt equals "undo #12"
9. Assert: nothing was sent: no prompt equals "keep me\n\nundo #12"
10. Do: clear the box and wait out the notice
11. Advance the simulated clock 6000 ms
12. Do: tap Undo again
13. Assert: an empty composer gives exactly undo #12
14. Assert: nothing was sent: no prompt equals "undo #12"

### DG-24 DEC-152: a whitespace-only draft counts as empty and is REPLACED, so the composer holds exactly "undo #12" (Undo) or exactly the answer (long press); a draft with text ("x") is still refused by Undo and kept by a long press, which appends after a blank line

- Stories: US-179, US-178 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Do: the box holds only blanks
4. Advance the simulated clock 300 ms
5. Do: tap Undo on decision 12
6. Assert: blanks replaced: the box holds exactly undo #12
7. Do: blanks again, then a long-press answer
8. Advance the simulated clock 6000 ms
9. Press and hold (touch long-press, 0.7 s) "button:No. Sends O-4: No"
10. Assert: the long press also replaces blanks
11. Do: a draft with text, then Undo
12. Advance the simulated clock 6000 ms
13. Do: tap Undo
14. Assert: a draft of x is still refused by Undo and untouched
15. Expect visible: "Send or clear your message first, then Undo."

### DG-14 DEC-152: Seen is local: the row stays with a green check, the decided count goes down, and nothing is sent to the session

- Stories: US-179 | Screens: SC-15, SC-102 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Docs sweep}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Assert: the chip is quiet and says 3 decided
4. Do: tap Seen on decision 1
5. Assert: the row stays, its check is done, and the count is 2
6. Assert: nothing was sent: the transcript holds no new prompt
7. Assert: the Seen mark holds the key and the reply id only, never text

### DG-15 US-182: Settings has "Answer buttons send at once"; switched off, a tap puts the text in the composer and a long press sends it (the gestures swap); the default (on) is covered by DG-2 and DG-3

- Stories: US-182 | Screens: SC-39, SC-15 | Owner: b16-settings | Presets: phone
1. Open route #/settings/sessions (deep link, same as a notification or shortcut)
2. Expect visible: "Answer buttons send at once"
3. Do: switch the setting off
4. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
5. Do: install the digest probes
6. Assert: the one-time hint names the swapped gesture
7. Tap "button:Yes, recommended"
8. Assert: draft mode: a tap puts it in the composer
9. Assert: nothing was sent: no prompt equals "O-4: Yes"
10. Do: clear the box
11. Press and hold (touch long-press, 0.7 s) "button:No"
12. Assert: draft mode: a long press sends
13. Assert: the hint is gone after the first use

### DG-16 DEC-152: in Shell state a tap still sends and leaves the shell draft and the Shell state alone; putting text in the composer (long press, Undo, Something else) is refused with "Leave shell mode to put this in the box."

- Stories: US-181 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Do: enter Shell with a half-typed command
4. Advance the simulated clock 300 ms
5. Press and hold (touch long-press, 0.7 s) "button:Two columns, recommended. Sends O-9: Two columns"
6. Expect visible: "Leave shell mode to put this in the box."
7. Assert: the refused long press left the shell draft alone
8. Tap "button:No. Sends O-4: No"
9. Assert: a tap sends in Shell state
10. Assert: the Shell state and the shell draft are untouched

### DG-17 DEC-152: a label that holds an @ mention, a newline, a leading ! or / or is longer than 200 characters goes only through the draft route, whatever the gesture, and the button says so; a plain label of the same question still sends

- Stories: US-178 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Expect visible: "Opens in the box first"
4. Tap "button:Table, as written in @docs/help-layout.md"
5. Assert: a tap puts the mention in the box
6. Assert: nothing was sent: no prompt equals "O-9: Table, as written in @docs/help-layout.md"
7. Assert: the review rule holds for each trigger (pure)
8. Do: clear the box
9. Tap "button:One column. Sends O-9: One column"
10. Assert: a plain label sends

### DG-18 DEC-153: the footer overflow order is clock, model, ring, mode word, chip, "/": when the chip has moved into the composer menu the menu row reads "Decisions · 3 waiting" and the menu button carries the dot; when it fits, the chip stays

- Stories: US-180 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone:fs2
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Advance the simulated clock 300 ms
4. Assert: the order is respected: a later item is never moved before an earlier one
5. Assert: a chip that moved shows as a menu row and the dot on the menu button; a chip that stayed is visible

### DG-20 DEC-153: the sheet is a bottom sheet on compact and medium windows and a centred modal from 840 dp; it never sits across a hinge; Esc closes it and returns the focus to the chip

- Stories: US-180 | Screens: SC-102 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape, fold-book, fold-tabletop
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Do: focus the chip and open the sheet
4. Assert: the Decisions sheet is open
5. Assert: the presentation follows the size class
6. Assert: a title, a summary and three sections are there
7. Press key Escape
8. Assert: closed, focus back on the chip

### DG-13 DEC-151 and US-176 still hold with the chip and a digest-heavy reply: at the end of the scroll the last line is fully visible above the composer (floating layout rule R3), and no horizontal overflow

- Stories: US-176, US-178 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop, phone:fs2
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Do: a digest-heavy reply: 12 questions of 6 options each, with long labels
4. Do: scroll the transcript to its end and measure the first painted frame
5. Assert: the last line is fully visible above the composer
6. Assert: no horizontal overflow and the chip is there

### DG-22 DEC-152: a double tap sends one message (one flight per item, the second tap within 800 ms is ignored and not reported as stale); an answered item cannot be answered again

- Stories: US-178 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Do: tap the "Yes" button twice in the same moment
4. Assert: exactly one prompt "O-4: Yes" was sent
5. Assert: no "This changed" notice was raised for the second tap
6. Advance the simulated clock 100 ms
7. Do: the same button again after the window (a later tap on a changed row)
8. Assert: still one prompt: an answered item cannot be answered again

### DG-21 DEC-154 (pure rules, a sample of the shared corpus digestParse): a block with v 2 or invalid JSON stays a code block with a note; a ~~~ fence and a longer closing fence are read; a 4-space indented fence and a fence inside another fence are not; the numbered list is read only outside a fence and gives decisions only

- Stories: US-177 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Do: install the digest probes
3. Assert: fence rules
4. Assert: an unreadable block stays a code block with its note in the transcript
5. Expect visible: "This list uses a newer format. Update Familiar to use it"
6. Assert: the code block is still shown

### FL-1 Owner requirement 2026-12-22 (DEC-151) R1, R3: at the bottom of the scroll the last line is fully visible above the composer and no further (a further scroll moves nothing), and the scroll padding equals the dock height

- Stories: US-176 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop, phone:fs2
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: install the floating-layout probe
3. Do: scroll the transcript to its end
4. Assert: the last line is fully visible above the composer
5. Assert: the computed scroll padding equals the height the header and the dock cover (top and bottom, within 1 px)
6. Assert: the view stayed at the end
7. Assert: a further scroll at the end moves nothing, and the slack under the last line is at most 24 px (list padding and fade)

### FL-2 Owner requirement 2026-12-22 (DEC-151) R2, R3: at the top of the scroll the first line is fully below the header and no further, and the scroll padding equals the header height

- Stories: US-176 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop, phone:fs2
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: install the floating-layout probe
3. Do: scroll the transcript to its start
4. Assert: the first line is fully below the header
5. Assert: the computed scroll padding equals the height the header and the dock cover (top and bottom, within 1 px)
6. Assert: the slack above the first line is at most 24 px (list padding and fade), and a further scroll up moves nothing

### FL-3 Owner requirement 2026-12-22 (DEC-151) R1: the last line stays above the dock while the composer grows from 1 to 12 lines and shrinks again, in the first frame of each change, and the view at the end stays at the end

- Stories: US-176 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop, phone:fs2
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: install the floating-layout probe
3. Do: scroll the transcript to its end
4. Assert: the last line is fully visible above the composer
5. Do: the composer holds the given text (it grows or shrinks)
6. Assert: the last line is still fully visible after the composer grew to 12 lines
7. Assert: the computed scroll padding equals the height the header and the dock cover (top and bottom, within 1 px)
8. Assert: the view at the end stayed at the end while the composer grew
9. Assert: the dock really grew (the probe is not vacuous); in tabletop the dock is the fixed lower half and only has to keep its size
10. Do: the composer holds the given text (it grows or shrinks)
11. Assert: the last line is fully visible after the composer shrank to 2 lines
12. Assert: the computed scroll padding equals the height the header and the dock cover (top and bottom, within 1 px)
13. Assert: the view stayed at the end while the composer shrank
14. Do: the composer holds the given text (it grows or shrinks)
15. Assert: the last line is fully visible with one line again
16. Assert: the computed scroll padding equals the height the header and the dock cover (top and bottom, within 1 px)
17. Assert: the view stayed at the end
18. Do: clear the text

### FL-4 Owner requirement 2026-12-22 (DEC-151) R1, R2: the Shell state of the composer (a "!" in the empty box adds its chip row) keeps the last line fully visible, and a banner under the header keeps the first line below the header stack

- Stories: US-176 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop, phone:fs2
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: install the floating-layout probe
3. Do: scroll the transcript to its end
4. Do: remember the dock height
5. Type "!" into field "field:Message"
6. Do: read the first frame after the Shell state
7. Assert: the composer is in Shell state
8. Assert: the last line is fully visible with the Shell row
9. Assert: the computed scroll padding equals the height the header and the dock cover (top and bottom, within 1 px)
10. Do: leave Shell
11. Do: a connection banner appears under the header and the view goes to the start
12. Assert: the banner line is shown
13. Assert: the first line is below the header stack including the banner
14. Assert: the computed scroll padding equals the height the header and the dock cover (top and bottom, within 1 px)
15. Do: back to auto

### FL-5 Owner requirement 2026-12-22 (DEC-151) R1, R2: the "Needs you" bar stacks in the dock without covering the last line, and the pinned prompt of the turn in view sits flush under the header and is not covered by it

- Stories: US-176 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop, phone:fs2
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: install the floating-layout probe
3. Do: a pending permission card of this session that is not in the transcript (so the bar shows)
4. Do: scroll the transcript to its end
5. Assert: the "Needs you" bar shows below 840 dp (from 840 dp the sidebar carries it)
6. Assert: the last line is fully visible with the bar in the dock
7. Assert: the computed scroll padding equals the height the header and the dock cover (top and bottom, within 1 px)
8. Do: scroll into the middle of the transcript
9. Assert: a pinned prompt shows, its top edge is flush with the solid edge of the header stack (within 2 px) and the header does not cover it

### FL-6 Owner requirement 2026-12-22 (DEC-151) R1, R2: with the on-screen keyboard open on the phone the window shrinks, the composer rides above the keyboard and the last line stays fully visible; closing it restores the layout

- Stories: US-176 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone:fs2
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: install the floating-layout probe
3. Do: scroll the transcript to its end
4. Assert: the last line is fully visible above the composer
5. Do: open the on-screen keyboard (the window shrinks by the keyboard height)
6. Assert: the window is shorter by exactly the keyboard height
7. Assert: the dock ends at the bottom of the window, above the keyboard
8. Assert: the last line is fully visible with the keyboard open
9. Assert: the computed scroll padding equals the height the header and the dock cover (top and bottom, within 1 px)
10. Do: scroll to the start with the keyboard open
11. Assert: the first line is fully below the header with the keyboard open
12. Do: close the keyboard
13. Assert: the last line is fully visible after the keyboard closed
14. Assert: the computed scroll padding equals the height the header and the dock cover (top and bottom, within 1 px)

### FL-7 Owner requirement 2026-12-22 (DEC-151) R1, R2, negative probe: a deliberately wrong padding (0) makes the same measurement fail, so FL-1 and FL-2 can fail; the probe is not vacuous

- Stories: US-176 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop, phone:fs2
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: install the floating-layout probe
3. Do: force the bottom padding to 0 and scroll to the end
4. Assert: the probe reports the last line hidden under the composer (skipped where the composer is not over the transcript: tabletop)
5. Do: force the top padding to 0 and scroll to the start
6. Assert: the probe reports the first line hidden under the header
7. Assert: the padding assertion also fails when the padding is wrong

### FL-8 Owner requirement 2026-12-22 (DEC-151) R4: no backdrop-filter anywhere (the measured allowance is none: the bars are opaque with a gradient fade); the bars are positioned over the transcript, not in its flow

- Stories: US-176 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: install the floating-layout probe
3. Assert: no element of the app has a backdrop-filter
4. Assert: the header stack is positioned over the transcript (absolute) and the transcript starts at the top of the screen
5. Assert: the dock is positioned over the transcript (absolute) except in tabletop, where it is the lower half

### FL-9 Owner requirement 2026-12-22 (DEC-151) R5: the bars take the pointer and the fade strips do not; no horizontal overflow; one wrapper element (the screen holds the header stack, the transcript and the dock, nothing more)

- Stories: US-176 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: install the floating-layout probe
3. Do: scroll the transcript to its end
4. Assert: a point on the header bar hits the bar; a point in the header fade strip hits the transcript, not the bar
5. Assert: a point on the composer hits the dock; a point in the dock fade strip hits the transcript (not in tabletop, where the dock is the lower half and has no fade)
6. Assert: no horizontal overflow in the transcript or the app
7. Assert: the screen holds exactly the header stack, the transcript and the dock (one wrapper element, no extra layers)

### NL-02 DEC-150, L-02: while the agent works, 12 messages queue (the old cap was 10); Queue message is never disabled and no "Queue is full" shows

- Stories: US-028, US-027 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Type "later 1" into field "field:Message"
3. Tap "Queue message"
4. Type "later 2" into field "field:Message"
5. Tap "Queue message"
6. Type "later 3" into field "field:Message"
7. Tap "Queue message"
8. Type "later 4" into field "field:Message"
9. Tap "Queue message"
10. Type "later 5" into field "field:Message"
11. Tap "Queue message"
12. Type "later 6" into field "field:Message"
13. Tap "Queue message"
14. Type "later 7" into field "field:Message"
15. Tap "Queue message"
16. Type "later 8" into field "field:Message"
17. Tap "Queue message"
18. Type "later 9" into field "field:Message"
19. Tap "Queue message"
20. Type "later 10" into field "field:Message"
21. Tap "Queue message"
22. Type "later 11" into field "field:Message"
23. Tap "Queue message"
24. Type "later 12" into field "field:Message"
25. Tap "Queue message"
26. Expect NOT visible: "Queue is full"
27. Assert: all 12 are queued
28. Type "later 13" into field "field:Message"
29. Assert: Queue message is enabled

### NL-03 DEC-150, L-03: the new-session prompt has no length limit: 25,000 characters stay whole (TP), an empty prompt is still refused (TN)

- Stories: US-030 | Screens: SC-14 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/project/p-atlas-web/new (deep link, same as a notification or shortcut)
2. Assert: the prompt field has no maxlength and takes 25,000 characters
3. Do: empty the prompt
4. Tap "Start session"
5. Expect visible: "Enter a prompt to start."

### NL-06 DEC-150, L-06: a /btw question has no upper bound: 5,000 characters are asked (TP); an empty one is refused (TN); the SC-99 input has no maxlength

- Stories: US-151 | Screens: SC-99 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Tap "Add to message"
3. Tap "Side question"
4. Assert: the input has no maxlength
5. Assert: an empty question is refused and 5,000 characters are accepted

### NL-08 DEC-150, L-08: computer name up to 100 and user up to 255 characters are valid; 101 and 256 give a message that says why (TP and TN)

- Stories: US-001 | Screens: SC-02 | Owner: b19-onboard-a | Presets: phone
1. Assert: validators: name 100 ok, 101 refused with the reason; user 255 ok, 256 refused with the reason

### NL-12 DEC-150, L-12: bookmarks have no count limit: the 501st and the 600th are saved and the oldest is never dropped (TP); a second toggle still removes one (TN)

- Stories: none | Screens: SC-86 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Assert: 600 bookmarks are all kept, the first one included
2. Assert: toggling the first one removes exactly it

### NL-13 DEC-150, L-13: a 1,500-character deny reason is sent whole and only the history copy is cut to 1,024 with an ellipsis (TP); a 1,024-character reason is kept as typed (TN: no cut at the limit)

- Stories: US-040, US-034 | Screens: SC-24 | Owner: b08-cards | Presets: phone, tablet-landscape
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Assert: sent answer has 1,500 characters, the history 1,024 ending with an ellipsis; an exact 1,024 is not cut

### NL-14 DEC-150, L-14: the folder alias has no length limit: 120 characters are kept whole (TP); a hidden-character-only alias is still cleaned (TN)

- Stories: US-048 | Screens: SC-54 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/project/p-atlas-api (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "Rename alias"
4. Assert: the alias field has no maxlength
5. Do: type a 120-character alias
6. Tap "Save"
7. Advance the simulated clock 1000 ms
8. Assert: the whole alias is stored

### NL-15 DEC-150, L-15: an image or file dragged in from another app is not refused: it opens Attach (TP); a text drag with no file does nothing (TN)

- Stories: US-138, US-103 | Screens: SC-15, SC-72 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: drop a PNG file on the composer box
3. Advance the simulated clock 300 ms
4. Expect visible: "Attach a photo"
5. Expect NOT visible: "later release"
6. Assert: a control named "whiteboard_scan.png" is visible

### PA-01 H-01, DEC-157: a session whose computer has no hook (Travel laptop) shows a warning dot on the ⋮ and Details > Approvals reads "Not watching" with "Set up approvals", which opens the consent sheet (TP)

- Stories: US-183 | Screens: SC-15, SC-08 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Tide UI prototype}/chat (deep link, same as a notification or shortcut)
2. Assert: the ⋮ carries the warning dot and one sentence for a screen reader
3. Tap "More actions"
4. Tap "Details"
5. Expect visible: "Approvals"
6. Expect visible: "Not watching"
7. Tap "Set up approvals"
8. Assert: the consent sheet for cards and alerts opened for that computer

### PA-02 H-01, DEC-157: watching (Studio desktop, hook installed) shows no dot and no "Set up approvals"; a computer not read yet reads "Not checked yet" with no dot (TN)

- Stories: US-183 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: no dot on the ⋮
3. Tap "More actions"
4. Tap "Details"
5. Expect visible: "Watching."
6. Expect NOT visible: "Set up approvals"
7. Press key Escape
8. Do: the first read of the computer has not happened yet
9. Assert: still no dot while unknown
10. Tap "More actions"
11. Tap "Details"
12. Expect visible: "Not checked yet"
13. Expect NOT visible: "Set up approvals"

### PA-03 H-13, DEC-194: in a mode that asks for nothing (Bypass) the Approvals popup reads "No approvals needed in this mode" (TP); it never stands above the message box, with or without a card (TN)

- Stories: US-187 | Screens: SC-15, SC-108 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Workspace-wide lint}/chat (deep link, same as a notification or shortcut)
2. Expect NOT visible: "No approvals needed in this mode"
3. Tap "button:Approvals"
4. Expect visible: "No approvals needed in this mode"
5. Press key Escape
6. Do: a pending approval card of this session appears
7. Expect NOT visible: "No approvals needed in this mode"

### PA-04 H-13, DEC-194: a mode that asks (Ask before edits) has no such line and no Approvals button; switching the session to Auto gives both (TN, TP)

- Stories: US-187 | Screens: SC-15, SC-108 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: no Approvals button
3. Do: the session is set to Auto
4. Tap "button:Approvals"
5. Expect visible: "No approvals needed in this mode"

### PA-05 H-12: the interrupt marker of a stopped turn is one muted row "You stopped this turn." with no action (TP: after Stop and in the seeded Rename env vars session)

- Stories: US-187, US-029 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Stop this turn"
3. Expect visible: "You stopped this turn."
4. Assert: the row is a system row of kind stopped with no button in it
5. Open route #/session/{Rename env vars}/chat (deep link, same as a notification or shortcut)
6. Expect visible: "You stopped this turn."
7. Assert: exactly one such row in the seeded session (TN: not repeated)

### PA-06 H-15, US-023, US-126.2: no "Esc to stop" hint anywhere while a turn works, with a hardware keyboard at 840 dp and wider (TN); Esc still stops the turn (TP)

- Stories: US-126, US-023 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Panel toggle "Hardware keyboard attached" = true
2. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
3. Expect NOT visible: "Esc to stop"
4. Tap "field:Message"
5. Press key Escape
6. Advance the simulated clock 900 ms
7. Assert: the turn stopped at 840 dp and wider, and kept working below

### PA-07 H-06, US-184: a queued message shows "Send now", "Edit" and "Remove", each with a touch area at least 48 dp tall (40 dp with a pointer); Remove drops it (TP)

- Stories: US-184 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Type "Also check the lint config" into field "field:Message"
3. Tap "Queue message"
4. Expect visible: "Queued"
5. Assert: three actions, each with its whole touch area
6. Tap "Remove queued message"
7. Assert: nothing is queued and the box is empty

### PA-08 H-06, US-184: Edit leaves a draft in the box alone; a queued shell command is edited in place and stays a command (TN: nothing typed is lost)

- Stories: US-184 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: a queued shell command and a draft
3. Type "my draft" into field "field:Message"
4. Tap "Edit queued command"
5. Do: change the command
6. Tap "Save"
7. Assert: still a shell command with the new text, the draft unchanged

### PA-09 H-06, US-184: Send now sends the queued message at once while the turn keeps working: a Sent bubble, an empty queue, the session still working and no second turn (TP)

- Stories: US-184 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Type "Use the staging database" into field "field:Message"
3. Tap "Queue message"
4. Tap "Send now"
5. Advance the simulated clock 900 ms
6. Assert: the bubble is sent, the queue is empty, the turn still works

### PA-10 H-06, US-184: with the computer offline Send now is disabled with the reason in words and a tap changes nothing (TN); back online it works again (TP)

- Stories: US-184 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Type "Offline test" into field "field:Message"
3. Tap "Queue message"
4. Do: go offline
5. Advance the simulated clock 400 ms
6. Expect visible: "Not connected to Studio desktop."
7. Assert: Send now is disabled, the message is still queued and the box is empty
8. Do: back online
9. Advance the simulated clock 400 ms
10. Expect NOT visible: "Not connected to Studio desktop."
11. Tap "Send now"
12. Assert: now it went

### PA-11 H-08, US-176, US-195: twelve queued messages are part of the transcript, not of the dock: the dock stays below 40 % and the box stays whole, also with the keyboard open (TP)

- Stories: US-176 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone-land, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the parity-a probe
3. Do: twelve queued messages
4. Advance the simulated clock 100 ms
5. Assert: the dock is small, holds no queue and the box is inside it
6. Do: open the on-screen keyboard
7. Advance the simulated clock 100 ms
8. Assert: the ceiling holds with the keyboard open (the transcript keeps at least 40 %)

### PA-12 H-08, US-176 negative: with the ceiling removed and a tall block forced into the dock the probe reads above 60 %, so it can fail (TN)

- Stories: US-176 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the parity-a probe
3. Advance the simulated clock 100 ms
4. Assert: below 40 % to begin with
5. Do: remove the ceiling and stuff the dock
6. Advance the simulated clock 100 ms
7. Assert: the probe sees the dock above 60 %

### PA-13 H-09, US-140: Send from the phone snaps the transcript to its end at once, also when it was scrolled to the start (TP)

- Stories: US-140 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Long investigation}/chat (deep link, same as a notification or shortcut)
2. Do: install the parity-a probe
3. Do: scroll to the start
4. Advance the simulated clock 100 ms
5. Assert: not at the end now
6. Type "And one more question" into field "field:Message"
7. Tap "Send"
8. Assert: at the end in the same frame, no animation to wait for

### PA-14 H-09, US-140 negative: a reply that arrives while the reader is away from the end does not pull the view (TN)

- Stories: US-140 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Long investigation}/chat (deep link, same as a notification or shortcut)
2. Do: install the parity-a probe
3. Do: scroll to the start
4. Advance the simulated clock 200 ms
5. Do: a block arrives
6. Advance the simulated clock 200 ms
7. Assert: still near the start

### PA-15 H-09, US-140: opening and closing a row keeps it where it was, also at the end of the list (the closing distance is added as space under the list) (TP)

- Stories: US-140 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Long investigation}/chat (deep link, same as a notification or shortcut)
2. Do: install the parity-a probe
3. Do: three tool calls at the end of the list
4. Advance the simulated clock 300 ms
5. Do: remember the group row
6. Do: tap the row
7. Advance the simulated clock 600 ms
8. Assert: opened and in place (within 1 px)
9. Do: go to the very end and remember the row
10. Do: tap the row again (closes it at the end of the list)
11. Advance the simulated clock 600 ms
12. Assert: closed and still in place

### PA-16 H-09, US-140 negative: the same close done by script (no tap, so no hold) at the end of the list moves the row, so the measurement can fail (TN)

- Stories: US-140 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Long investigation}/chat (deep link, same as a notification or shortcut)
2. Do: install the parity-a probe
3. Do: three tool calls, the group opened by a tap, the view at the end
4. Advance the simulated clock 300 ms
5. Do: open it by a tap and go to the end
6. Advance the simulated clock 600 ms
7. Do: at the end, remember the row, hide its body directly
8. Advance the simulated clock 300 ms
9. Assert: the row moved: a close without the hold drifts

### PA-17 H-09, US-140: a block that arrives live fades in over 160 ms (inside 120 to 200 ms); blocks present at the first paint do not; reduced motion shows it at once (TP, TN)

- Stories: US-140 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Long investigation}/chat (deep link, same as a notification or shortcut)
2. Do: install the parity-a probe
3. Assert: nothing present at the first paint fades
4. Do: a block arrives
5. Advance the simulated clock 50 ms
6. Assert: it fades in for 160 ms
7. Do: reduced motion on
8. Advance the simulated clock 50 ms
9. Assert: the same block has no animation now

### PA-18 H-09, US-140: a finished block taller than the visible band is read from its first line: the view stops at its top and Jump to latest shows (TP); a short block follows to the end (TN)

- Stories: US-140 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Long investigation}/chat (deep link, same as a notification or shortcut)
2. Do: install the parity-a probe
3. Do: at the end, a short block arrives
4. Advance the simulated clock 200 ms
5. Assert: the short block is followed to the end
6. Do: a very tall block arrives
7. Advance the simulated clock 200 ms
8. Assert: the first line of the tall block is at the top of the band, not scrolled past
9. Assert: Jump to latest shows

### PA-19 H-10, US-185: the Agents panel and the chip count the sub-agents only: "14 agents, 3 running"; running rows read Running, finished rows read Done and never Finished (TP)

- Stories: US-185 | Screens: SC-15, SC-85 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: the chip says the sentence
3. Tap "14 agents, 3 running"
4. Expect visible: "14 agents, 3 running"
5. Tap "9 done"
6. Assert: running rows read Running, finished rows read Done, none reads Finished or Working

### PA-20 H-10, US-185 negative: when the session no longer works, agents that claimed Running read "No result", the header drops the running count and nothing says Running (TN)

- Stories: US-185 | Screens: SC-15, SC-85 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: the session stopped working without the agents being settled
3. Advance the simulated clock 300 ms
4. Assert: the chip says 0 running
5. Tap "14 agents, 0 running"
6. Expect visible: "14 agents"
7. Assert: the header counts no running agent, and still the background task
8. Assert: three rows read No result and none reads Running

### PA-21 H-11, US-186: selecting text in the transcript shows Copy, Quote and "Ask about this", each at least 44 dp; Copy copies the selection; "Ask about this" opens the side question with the quote in the input (TP)

- Stories: US-186 | Screens: SC-15, SC-99 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: capture the clipboard writes and select a sentence
3. Assert: three actions, each at least 44 dp tall
4. Do: a block arrives while the selection stands
5. Advance the simulated clock 200 ms
6. Assert: the selection and its menu survive the live update
7. Tap "Copy selection"
8. Assert: the clipboard holds the selection
9. Do: select again
10. Tap "Ask about this selection"
11. Expect visible: "Side question"
12. Assert: the input starts with the quote and has the caret at its end

### PA-22 H-11, US-186 negative: with no selection, or a selection inside the message box, there is no selection menu (TN)

- Stories: US-186 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Expect NOT visible: "Ask about this"
3. Type "some typed words" into field "field:Message"
4. Do: select the typed words
5. Advance the simulated clock 100 ms
6. Expect NOT visible: "Ask about this"
7. Expect NOT visible: "Copy selection"

### PA-23 DEC-150, DEC-142: /btw keeps every exchange in memory (25 asked, 25 kept; TP) and the older ones are one tap away: "Show 19 older" reveals all (TP); a question is still never added to the conversation (TN)

- Stories: US-151 | Screens: SC-99 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: ask 25 side questions
3. Assert: all 25 are kept and the transcript has none of them
4. Tap "Add to message"
5. Tap "Side question"
6. Expect visible: "Show 19 older"
7. Assert: five earlier rows show first
8. Tap "Show 19 older"
9. Assert: all 24 earlier rows are reachable and the button is gone

### PA-24 H-02, DEC-156: the working-turn boundary cases of familiar-vscode on the clock function: working with a 1 h TTL and a reply 2 h old = 60 warm; unknown TTL = 5 warm; a 90-minute turn on a 1 h TTL stays 60 warm; the turn ends and counts from the last real reply; a failed or stopped turn the same; no record = hidden; working with no timestamp yet = the default, warm (TP)

- Stories: US-164 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Assert: the eight cases

### PA-25 H-02, DEC-156 negative: nothing to show hides the clock (only error replies, no cache tokens, a compaction after the reply, a sidechain reply); the one-fifth limit is cooling at exactly one fifth and warm just above it; a reply in the future reads elapsed 0 (TN)

- Stories: US-164 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Assert: hidden and limit cases

### PA-26 H-02, US-164: the clock chip in the composer footer counts down from the last real reply with the simulated clock: 5-minute TTL reply 3 min ago = 2m warm, 1 minute later cooling (emphasised), then the cold glyph "Prompt cache: cold" (TP); a 1-hour TTL shows 40m

- Stories: US-164 | Screens: SC-15 | Owner: b09-chat-screen | Presets: tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Assert: the chip reads 2m and is warm
3. Advance the simulated clock 60000 ms
4. Assert: one minute left: cooling
5. Advance the simulated clock 60000 ms
6. Assert: cold: the glyph, no number, named Prompt cache: cold
7. Open route #/session/{Bump dependencies}/chat (deep link, same as a notification or shortcut)
8. Assert: a 1-hour TTL reply 20 minutes ago reads 38m on this page, which advanced the clock by 2 minutes

### PA-27 H-02, DEC-156: while a turn works the chip shows the full lifetime, warm, however long it runs (10 minutes on), and after Stop it counts from the last real reply (here long ago: cold) (TP)

- Stories: US-164 | Screens: SC-15 | Owner: b09-chat-screen | Presets: tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: working: 5m warm
3. Advance the simulated clock 600000 ms
4. Assert: ten minutes later and still working: still 5m, warm, never cooling or cold
5. Tap "Stop this turn"
6. Advance the simulated clock 900 ms
7. Assert: after the stop the countdown starts from the last real reply (about 19 minutes ago): cold

### PA-28 H-02, DEC-156 negative: with nothing to show the chip is hidden: only an error reply (CLI flags review), a compaction after the reply (Weekly notes cleanup), and a session with no cache data (Plan dark mode) (TN)

- Stories: US-164 | Screens: SC-15 | Owner: b09-chat-screen | Presets: tablet-landscape
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Assert: hidden with only an error reply
3. Open route #/session/{Weekly notes cleanup}/chat (deep link, same as a notification or shortcut)
4. Assert: hidden after a compaction
5. Open route #/session/{Plan dark mode}/chat (deep link, same as a notification or shortcut)
6. Assert: hidden with no cache data

### PA-29 Q-1, DEC-155: the counts are the session's own Edit, MultiEdit and Write lines from the transcript, per call: 3 writes and 4 edits give 4 files, +14 −5; an edit later undone still counts; a call that ended in an error is left out; the pill text follows DEC-105 (999, 1.0k, 5.5k) (TP, TN)

- Stories: US-155 | Screens: SC-15, SC-62 | Owner: b09-chat-screen | Presets: phone
1. Assert: counts of the fixture
2. Assert: the pill text: 925, 999, 1.0k and 5.5k

### PA-30 Q-1, DEC-155: from 600 dp the session bar has the text pill "+1 −1" for the one edit of Fix flaky login test; it opens Changes with "Session edits" first and "Git changes" second (the folder is a repository) (TP)

- Stories: US-155, US-092 | Screens: SC-15, SC-62 | Owner: b09-chat-screen | Presets: tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: the pill and its name
3. Tap "1 line added, 1 line removed. Open changes"
4. Expect visible: "Session edits"
5. Expect visible: "Git changes"
6. Expect visible: "login.test.ts"
7. Assert: the session list comes before the git list

### PA-31 Q-1, DEC-155, DEC-166: on a phone the counts are the diff of the line under the title and the Changes row is plain (TP); a session with no edits has no diff (TN)

- Stories: US-155 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: the diff is on the line, not among the bar buttons
3. Tap "More actions"
4. Assert: a control named "=Changes" is visible
5. Press key Escape
6. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
7. Do: no edits in the transcript
8. Assert: no diff without edits

### PA-32 Q-1, DEC-155: in a folder that is not a git repository the session's edits still show and the pill still counts them (TP), and there is no "Git changes" and no "Not a git repository" line (TN); with no edits that line is the state it was (TN)

- Stories: US-155, US-092 | Screens: SC-15, SC-62 | Owner: b09-chat-screen | Presets: tablet-landscape
1. Open route #/session/{Workspace-wide lint}/changes (deep link, same as a notification or shortcut)
2. Expect visible: "Not a git repository"
3. Expect NOT visible: "Session edits"
4. Do: the session edits a file and one call fails
5. Advance the simulated clock 200 ms
6. Expect visible: "Session edits"
7. Expect visible: "good-edit.ts"
8. Assert: the Changes screen lists the good call only and has no git section or git state line
9. Open route #/session/{Workspace-wide lint}/chat (deep link, same as a notification or shortcut)
10. Assert: the pill counts the one good call (+2 −1)

### PA-33 H-10, US-185: the agents chip stays reachable in every state: "14 agents, 3 running" while they run and "14 agents, 0 running" after, each opens the Agents panel (TP); a session that never ran an agent has no chip (TN)

- Stories: US-185 | Screens: SC-15, SC-85 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "/\d+ agents?, \d+ running/"
3. Expect visible: "Agents"
4. Expect visible: "Background tasks"
5. Press key Escape
6. Do: the session stops working
7. Advance the simulated clock 300 ms
8. Tap "14 agents, 0 running"
9. Expect visible: "Agents"
10. Press key Escape
11. Open route #/session/{Plan dark mode}/chat (deep link, same as a notification or shortcut)
12. Assert: no agents chip

### PA-34 H-02, QA: the cold clock chip is the glyph only, named "Prompt cache: cold", with no text node at all (not "null"); the warm chip has exactly its minutes (TP on s17, TN on s05)

- Stories: US-164 | Screens: SC-15 | Owner: b09-chat-screen | Presets: tablet-landscape, desktop
1. Open route #/session/{Old spike: GraphQL}/chat (deep link, same as a notification or shortcut)
2. Assert: cold: no text besides the glyph
3. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
4. Assert: warm: exactly the minutes and never the word null

### PA-35 QA: the quiet decisions chip ("decided") draws no "null" where the waiting dot would be (TP), and the waiting chip still has its dot (TN)

- Stories: US-180 | Screens: SC-15 | Owner: b09-chat-screen | Presets: tablet-landscape, desktop
1. Open route #/session/{CLI flags review}/chat (deep link, same as a notification or shortcut)
2. Assert: waiting: the dot is there and no null
3. Do: every question answered, the decisions still unseen
4. Advance the simulated clock 200 ms
5. Assert: quiet: no dot, no null

### PA-36 QA: no session screen shows the word null or undefined as text (the clock, the chips, the Details dialog) on the demo sessions with cache data (TN)

- Stories: US-164 | Screens: SC-15 | Owner: b09-chat-screen | Presets: tablet-landscape
1. Open route #/session/{Old spike: GraphQL}/chat (deep link, same as a notification or shortcut)
2. Assert: cold
3. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
4. Assert: working
5. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
6. Assert: warm
7. Open route #/session/{Tide UI prototype}/chat (deep link, same as a notification or shortcut)
8. Assert: unwatched

### PA-37 QA, Q-1: an Edit of a subagent (sidechain) is not counted in the pill or the Changes list, like the cache clock ignores sidechain replies (TP); the same edit without the sidechain flag is counted (TN)

- Stories: US-155 | Screens: SC-15, SC-62 | Owner: b09-chat-screen | Presets: phone
1. Assert: sidechain edit left out, main edit counted

### PB-01 H-03, US-188: a user or assistant record that cannot be read is one "Unsupported item" row each, never collapsed; bookkeeping records and an assistant record with no block draw nothing; an assistant record whose first block is an image is unsupported (TP)

- Stories: US-188 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Explore caching}/chat (deep link, same as a notification or shortcut)
2. Assert: seven Unsupported item rows (six unreadable records and one unknown first block), each a muted system row with no button, and no "items not shown" row
3. Expect visible: "The hybrid option keeps a small memory cache and spills to disk."
4. Expect visible: "A tool-use block first is known: the record is drawn."
5. Expect NOT visible: "No block at all."
6. Expect NOT visible: "This record starts with a block the app does not know."
7. Expect NOT visible: "queue-operation"
8. Expect NOT visible: "file-history-snapshot"

### PB-02 H-03, US-188 negative: bookkeeping never gets a row, a sidechain and an error are handled, the first block decides, and a long session with an unknown record shows no "Unsupported item" (TN); the pure rule is exact

- Stories: US-188 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: no Unsupported item in an ordinary session
3. Assert: the pure rule: one row per unreadable record, skipped records between them change nothing, a sidechain, an error that is kept, unknown types, empty and null input
4. Assert: the first block decides: the six known types draw, any other type is unsupported, no block is skipped, a known first block with an unknown second one draws, no `blocks` field is already parsed
5. Open route #/session/{Long investigation}/chat (deep link, same as a notification or shortcut)
6. Do: install the parity-b probe
7. Assert: no "Unsupported item" for the unknown record of the long session

### PB-03 H-03, US-189: injected text is never raw: a reminder is cut from the prompt, a slash command and its output and a task notification are one compact system line each (TP)

- Stories: US-189 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Explore caching}/chat (deep link, same as a notification or shortcut)
2. Expect visible: "Use the hybrid option, and keep the disk part small."
3. Expect visible: "Ran /model opus"
4. Expect visible: "Set model to opus …"
5. Expect visible: "Background task: Background command "npm run bench" completed (exit code 0)"
6. Expect NOT visible: "Plan mode is still active"
7. Expect NOT visible: "Todo list is empty"
8. Expect NOT visible: "<system-reminder>"
9. Expect NOT visible: "<command-name>"
10. Expect NOT visible: "<task-notification>"
11. Expect NOT visible: "<local-command-stdout>"
12. Assert: the three system lines have kind note, and the prompt that held only a reminder drew nothing

### PB-04 H-03, US-189 negative: text that only mentions a tag, an unclosed tag and an ordinary prompt stay as the user typed them (TN); the cleaner is exact on its cases

- Stories: US-189 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Explore caching}/chat (deep link, same as a notification or shortcut)
2. Assert: cleanPrompt keeps what is not a closed block, cuts what is, and returns one note per command

### PB-05 H-03, US-189: a hidden-tag block of a tool result is never deleted: it leaves the output and stays reachable, collapsed, as "System note" under the row (TP); a result without one has no such row (TN)

- Stories: US-189 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Explore caching}/chat (deep link, same as a notification or shortcut)
2. Tap "Read a file"
3. Tap "Read, docs/cache.md"
4. Expect visible: "Cache design notes"
5. Expect NOT visible: "consider whether it is malware"
6. Expect visible: "System note"
7. Tap "System note"
8. Expect visible: "consider whether it is malware"
9. Assert: the block is shown whole, tags included, as inert text
10. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
11. Assert: an ordinary session has no System note
12. Assert: splitHidden leaves a result without a block untouched and returns every block

### PB-06 H-04, US-190: one user record with its pictures shows a 56 dp tile and the file name for each known picture, drops the trailing @path lines and the pasted-content wrapper lines, and a tap opens the viewer (TP)

- Stories: US-190 | Screens: SC-15, SC-69 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Refactor parser}/chat (deep link, same as a notification or shortcut)
2. Assert: two tiles of 56 dp thumbnails with their names, in order, at least 48 dp tall
3. Expect visible: "Ignore [Image #3]."
4. Expect visible: "expected: 3 modules"
5. Assert: no trailing @path line, no wrapper and no meta text in the page
6. Assert: the transcript itself is unchanged: the stored text still holds the lines and the wrapper, and the meta record is stored
7. Tap "Open image IMG_0042.jpg, [Image #2]"
8. Assert: the viewer shows that picture
9. Press key Escape

### PB-07 H-04, US-190 negative: a missing picture draws no tile and its token stays; a meta [Image: source: ...] record is not drawn but a message that only quotes it is (TN, TP); the bubble rules are exact

- Stories: US-190 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Refactor parser}/chat (deep link, same as a notification or shortcut)
2. Assert: no tile for old mockup.png, and the meta record has no bubble
3. Do: the file is back (the record gets a new object)
4. Advance the simulated clock 200 ms
5. Assert: now three tiles
6. Do: a user message that only mentions the meta form
7. Advance the simulated clock 200 ms
8. Expect visible: "What does [Image: source: x.png] mean?"
9. Assert: parse: trailing image lines only, quoted path, non-image line kept, wrapper lines dropped, blocks first, no token shows every picture, repeated token one tile
10. Assert: isImageSourceMeta is exact

### PB-08 H-04, US-190: Attach photo puts [Image #N] in the box with a thumbnail chip, the chip x removes the token; on send the text ends with one @path line per picture, renumbered from 1, the bubble shows the tile and no @path line (TP)

- Stories: US-190 | Screens: SC-15, SC-72 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Tap "Add to message"
3. Tap "Attach photo"
4. Tap "IMG_0042.jpg"
5. Advance the simulated clock 4200 ms
6. Assert: the box holds the token and one chip with a 32 dp thumbnail
7. Tap "Remove [Image #1]"
8. Assert: the token and the chip are gone
9. Tap "Add to message"
10. Tap "Attach photo"
11. Tap "IMG_0042.jpg"
12. Advance the simulated clock 4200 ms
13. Assert: inside one draft a number is never reused: the next image is number 2
14. Type "[Image #2] what is wrong here?" into field "field:Message"
15. Tap "Send"
16. Advance the simulated clock 900 ms
17. Assert: the stored record: tokens renumbered from 1 and one trailing @path line; the bubble shows one tile and no @path line; the chip row is empty

### PB-09 H-04, US-190 negative: deleting the token by hand drops its chip; compose renumbers by first appearance, quotes a path with a space and leaves an unattached token alone; there is no cap on the number or the size of images (TN, DEC-150)

- Stories: US-190 | Screens: SC-15, SC-72 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: attach twelve images, the largest 24 MiB
3. Advance the simulated clock 100 ms
4. Assert: all twelve are pending
5. Do: a token is deleted by hand
6. Assert: eleven remain and #3 is not among them
7. Assert: compose: renumbered by first appearance, one line per picture (space quoted), a token with no image stays, the draft list is emptied

### PB-10 H-05, US-191: when the computer runs /clear the open screen stays, shows one muted row "Moved to the new session", gets a new CLI session id, and the draft in the box is kept (TP)

- Stories: US-191 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the parity-b probe
3. Type "a draft I am typing" into field "field:Message"
4. Do: remember the ids
5. Panel > Interaction scripts > run IS-19
6. Expect visible: "Moved to the new session"
7. Assert: same route, a new session id with the old one kept, one row, draft kept

### PB-11 H-05, US-191 negative: with the computer offline nothing moves and no row appears; when the connection is back the change is applied once (TN, TP)

- Stories: US-191 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the parity-b probe
3. Do: the computer cannot be reached
4. Advance the simulated clock 300 ms
5. Panel > Interaction scripts > run IS-19
6. Panel > Interaction scripts > run IS-19
7. Expect NOT visible: "Moved to the new session"
8. Assert: one change is waiting (the second replaced the first)
9. Do: back online
10. Advance the simulated clock 600 ms
11. Assert: applied exactly once

### PB-12 H-05, US-191: when the computer runs /cd the open screen shows one muted row "Now in atlas-api", the subtitle and Details follow, and the sidebar row changes group (TP)

- Stories: US-191 | Screens: SC-15, SC-09 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-20
3. Expect visible: "Now in atlas-api"
4. Tap "More actions"
5. Tap "Details"
6. Expect visible: "/home/dev/work/atlas-api"
7. Press key Escape
8. Assert: the session record follows and nothing else about it changed (id, title, still working)

### PB-13 H-05, US-191 negative: a folder no project has is added as a project; a second /cd to the same folder adds a second row only because the folder was asked for again (TN: no crash, no "undefined")

- Stories: US-191 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: cd to a new folder, then to one with a trailing slash
3. Advance the simulated clock 200 ms
4. Expect visible: "Now in new-idea"
5. Expect visible: "Now in atlas-web"
6. Expect NOT visible: "undefined"
7. Expect NOT visible: "null"
8. Assert: a project exists for the new folder

### PB-14 H-07, US-192: a workspace-trust gate is a needs-terminal card named for the step with Open Terminal and Details only; Details lists step, folder and that nothing is sent (TP)

- Stories: US-192 | Screens: SC-15, SC-28 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Tide UI prototype}/chat (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-18u
3. Expect visible: "Workspace trust is waiting on the computer"
4. Expect visible: "The computer asks whether you trust /Users/dev/sketches/tide-ui."
5. Assert: the card has exactly two buttons, Open Terminal and Details, and no button that answers or sends anything
6. Tap "Details"
7. Expect visible: "Workspace trust"
8. Expect visible: "Nothing is sent from this phone for this step."
9. Expect visible: "/Users/dev/sketches/tide-ui"
10. Press key Escape
11. Tap "Open Terminal"
12. Assert: the terminal view opened for that session and no key was typed into it

### PB-15 H-07, US-192: first run, custom API key and sign-in each get their own title and sentence; the API-key and sign-in copy never shows or asks for a secret (TP)

- Stories: US-192 | Screens: SC-15, SC-28 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Tide UI prototype}/chat (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-18f
3. Expect visible: "First-run setup is waiting on the computer"
4. Panel > Interaction scripts > run IS-18k
5. Expect visible: "The API key question is waiting on the computer"
6. Expect visible: "Familiar never reads or shows the key."
7. Panel > Interaction scripts > run IS-18l
8. Expect visible: "Sign-in is waiting on the computer"
9. Expect visible: "Familiar never handles sign-in."
10. Assert: three gate cards, each with Open Terminal and Details, and no text field in any of them

### PB-16 H-07, US-192: an interactive TUI page is a read-only copy: plain text in a scrollable box, Open Terminal and Details, no Close and no key (TP); an ordinary needs-terminal card keeps its single sentence and no Details (TN)

- Stories: US-192 | Screens: SC-15, SC-28 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Tide UI prototype}/chat (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-18p
3. Expect visible: "The Config page is open on the computer"
4. Assert: the mirror is a pre with the lines, focusable, labelled read-only; the card has no Close
5. Assert: a page line with markup stays inert text
6. Open route #/session/{Seed staging data}/chat (deep link, same as a notification or shortcut)
7. Expect NOT visible: "Details"
8. Assert: the ordinary card is unchanged

### PB-17 H-14, US-193, DEC-166: Details shows "Branch" for a repository project and the line under the title shows it at every width (TP); a project that is not a repository, or whose branch is unknown, shows none (TN)

- Stories: US-193 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Tap "More actions"
3. Tap "Details"
4. Expect visible: "Branch"
5. Expect visible: "feat/rate-limit"
6. Press key Escape
7. Assert: the line under the title carries the branch, the subtitle does not
8. Do: the project is not a repository
9. Tap "More actions"
10. Tap "Details"
11. Expect NOT visible: "Branch"
12. Expect NOT visible: "null"
13. Expect NOT visible: "undefined"

### PB-18 H-16, US-031.2: a path with a space is inserted as @"path", a path with a double quote as the plain absolute path; the bubble draws @"a b" as one path (TP, TN)

- Stories: US-031 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: mentionToken cases
3. Do: a message with a quoted mention arrives
4. Advance the simulated clock 300 ms
5. Assert: two path buttons, the first with the whole name

### PB-19 Buttons fit their text (DEC-163): in the cards (Deny / Allow once, Skip / Submit, Keep planning / Approve, Open Terminal / Show details) every button is its label plus padding, at most 3 times its label, none is cut below its label, the pair keeps the same height, font, weight and radius and has no icon, the hit area is 48 dp (TP)

- Stories: none | Screens: SC-24, SC-26, SC-27, SC-28, SC-15 | Owner: b08-cards | Presets: phone, fold-book, phone:fs2, fold-book:fs2
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Do: install the fit probe
3. Assert: the permission pair fits its text, no icons, one look, 48 dp hit area
4. Assert: the two widths differ (no equal width): the labels differ in length
5. Assert: one gap of 8 dp between the two (or a second row when it wraps)
6. Open route #/session/{Migrate invoices table}/chat (deep link, same as a notification or shortcut)
7. Do: install the fit probe
8. Assert: Skip / Submit fit
9. Open route #/session/{Plan dark mode}/chat (deep link, same as a notification or shortcut)
10. Do: install the fit probe
11. Assert: Keep planning / Approve and Open plan fit
12. Open route #/session/{Refactor parser}/chat (deep link, same as a notification or shortcut)
13. Tap "button:Approvals"
14. Do: install the fit probe
15. Assert: Open Terminal / Show details fit
16. Press key Escape
17. Open route #/session/{Tide UI prototype}/chat (deep link, same as a notification or shortcut)
18. Do: install the fit probe
19. Panel > Interaction scripts > run IS-18
20. Assert: the setup card buttons fit

### PB-20 Buttons fit their text (DEC-163) negative: the probe can fail: stretching the same buttons to the row makes it list them, and the pair still wraps instead of shrinking below a label (TN)

- Stories: none | Screens: SC-24, SC-15 | Owner: b08-cards | Presets: phone, fold-book, phone:fs2, fold-book:fs2
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Do: install the fit probe
3. Assert: clean first
4. Do: stretch every button (the old equal-width form)
5. Advance the simulated clock 100 ms
6. Assert: the probe now lists the stretched buttons
7. Do: restore
8. Advance the simulated clock 100 ms
9. Assert: clean again and no button is shrunk below its label
10. Assert: the pair never overflows its card sideways (it wraps)

### PB-21 Buttons fit their text (DEC-163): dialogs, sheets, empty states and settings: Cancel / Delete / Save are their label plus padding; a list row (session row, digest option) stays full width because it is the tap target (TP, exception)

- Stories: none | Screens: SC-15, SC-09 | Owner: b09-chat-screen | Presets: phone, fold-book, phone:fs2, fold-book:fs2
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the fit probe
3. Do: open a dialog and a sheet with two buttons each
4. Advance the simulated clock 300 ms
5. Assert: the dialog buttons fit
6. Press key Escape
7. Advance the simulated clock 300 ms
8. Do: open a sheet
9. Advance the simulated clock 300 ms
10. Assert: the sheet buttons fit
11. Press key Escape
12. Advance the simulated clock 300 ms
13. Do: the inbox in its empty state
14. Open route #/inbox (deep link, same as a notification or shortcut)
15. Advance the simulated clock 300 ms
16. Assert: the empty state action fits
17. Do: back to normal
18. Open route #/settings (deep link, same as a notification or shortcut)
19. Advance the simulated clock 300 ms
20. Assert: no settings button is stretched
21. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
22. Advance the simulated clock 200 ms
23. Assert: the exception: the sidebar group header (a row that is itself the tap target) is NOT counted as a button and stays wide

### PB-22 Buttons fit their text (DEC-163): the queue actions Send now / Edit / Remove, a banner action, the digest buttons and the setup card are label plus padding with a 48 dp touch area; the floating layout still holds: the dock stays within 60 % of the window with a wrapping pair at 200 % font (TP)

- Stories: US-184, US-176 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, phone:fs2, fold-book:fs2
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the fit probe
3. Do: one queued message
4. Advance the simulated clock 200 ms
5. Assert: Send now, Edit and Remove fit and have their whole touch area
6. Open route #/session/{Tide UI prototype}/chat (deep link, same as a notification or shortcut)
7. Do: install the fit probe
8. Assert: the connection banner action fits
9. Open route #/session/{Docs sweep}/chat (deep link, same as a notification or shortcut)
10. Do: install the fit probe
11. Advance the simulated clock 300 ms
12. Assert: the digest buttons, where the session has them, fit
13. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
14. Do: install the fit probe
15. Assert: the dock stays within 60 % of the window and the card pair stays inside it

### PC-01 DEC-190: no transcript text shows through the floating header or the dock: both bars are fully opaque up to their fade (TP), and the fade still ends transparent (TN)

- Stories: US-176 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone:dark, fold-book
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Assert: the solid part of both bars has alpha 1 and the free edge alpha 0

### PC-02 DEC-190: the pinned prompt sits against the solid edge of the header, so no strip of transcript shows between them, and no third line shows under its two (TP); at the top nothing is pinned and the fade is back (TN)

- Stories: US-140, US-176 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone:dark, fold-book
1. Open route #/session/{Try new router (fork)}/chat (deep link, same as a notification or shortcut)
2. Do: scroll into the middle of a turn
3. Advance the simulated clock 100 ms
4. Assert: the prompt starts where the solid header ends, and every point between them is the header or the prompt
5. Assert: the words are cut to whole lines
6. Do: scroll to the start
7. Advance the simulated clock 100 ms
8. Assert: nothing pinned, the header fades again

### PC-03 DEC-190: a held message is its bubble and one line of 32 dp under it (state, Send now, Edit, Remove), each with a 48 dp touch area; a held /compact is "Compacts when this turn ends." with Remove on the same line

- Stories: US-184, US-194 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: one held message
3. Advance the simulated clock 200 ms
4. Assert: its footer is one line
5. Assert: the state and the buttons stand on one line
6. Assert: a touch 20 dp above or below the middle of Edit still presses it
7. Do: a held compaction instead
8. Advance the simulated clock 200 ms
9. Assert: it says when it runs, with Remove on the same line

### PC-04 DEC-190: a session that does not start says so once, with Retry; the message under it says when it goes (TP)

- Stories: US-220, US-194 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: the session could not start and one message is held
3. Advance the simulated clock 300 ms
4. Assert: the sentence is on the screen once
5. Expect visible: "Sends when the session starts."
6. Assert: a control named "Retry" is visible

### PC-05 DEC-190: the branch, worktree and pull request of the header are plain facts (no edge, no fill, not a button); the changed lines are two coloured figures without an edge that still open Changes (TP, TN)

- Stories: US-196 | Screens: SC-15, SC-62 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Do: a pull request and a worktree too
3. Advance the simulated clock 100 ms
4. Assert: no tag has a border or a background, none is a button
5. Assert: the figures: a button with no edge, one colour each
6. Do: tap the figures
7. Assert: Changes opened

### PC-06 DEC-190: a group, workflow or working line shows at most one ellipsis: what does not fit whole leaves the line, and its accessible name keeps it

- Stories: US-022, US-023 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Advance the simulated clock 200 ms
3. Assert: no line cuts two of its parts, and none of them is half visible
4. Assert: the workflow row keeps its facts in its name

### PC-07 DEC-190: Chat history opens on touch with no row marked (TP); with a keyboard, Down marks the first row (TN)

- Stories: US-214 | Screens: SC-104 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: open Chat history
3. Advance the simulated clock 200 ms
4. Assert: no row has the focus
5. Press key Escape
6. Panel toggle "Hardware keyboard attached" = true
7. Do: open it again
8. Press key ArrowDown
9. Assert: the first row has the focus

### PC-08 US-197: the context popover says how full it is in words from 80 % and from 95 %, in the one colour of the pie; 79 % says nothing (TP, TN)

- Stories: US-197, US-145 | Screens: SC-88, SC-15 | Owner: b09-chat-screen | Presets: phone, phone:dark
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: open the popover
3. Assert: the words and the bar at 79, 80, 94, 95 and 100 %
4. Assert: the title is not cut by the edge of the popover

### PC-09 DEC-191: a block of 5,000 lines (over 200,000 characters) is whole in the page from the start with no "Show more", is drawn within 250 ms, and is coloured wherever the reader scrolls, right after an open comment too

- Stories: US-198, US-200 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: draw it and take the time
3. Assert: every line, no button to see more, in time
4. Do: scroll near its end
5. Assert: what is on screen is coloured, and the text is still the source
6. Do: scroll into the comment
7. Assert: its lines read as a comment though it opened pieces above

### PC-10 DEC-191: code read in pieces has the colours of code read at once, wherever it is cut, in every language; a text of 1,000,000 characters has no limit and takes linear time

- Stories: US-198, US-200 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: pieces and whole agree at every cut
3. Assert: a million characters are coloured, in time that grows with the length

### PC-11 US-199: inside a code block an existing path and a web address are links with the same menu as in prose (TP); a missing path is not (TN)

- Stories: US-199, US-198 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: put 1 entries in the transcript of s01
3. Assert: one web link, one path link, the text unchanged
4. Do: tap the address
5. Expect visible: "Open in browser?"
6. Expect visible: "example.test"

### PC-29 Security: the input of a tool call is never read as terminal output: every control, bidi, tag and carriage return character of a command or an argument is seen, in the tool row as in the approval card, and nothing is hidden or restyled (TP); the output of a program keeps its colours, with a mark where another code was dropped (TN)

- Stories: US-022, US-035 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: a command, an unknown tool and a search that try to hide a part of themselves
3. Advance the simulated clock 100 ms
4. Assert: the command shows every character, the same as the card would
5. Assert: nothing of an input is drawn as terminal colour, and no raw control character is left in it
6. Assert: the closed row of the call and its label hide nothing either
7. Assert: the one-line form of a call (Agents panel, working line) hides nothing either
8. Assert: the outputs: red stays red, and a mark stands for each run of dropped codes
9. Do: the same characters in a path, a written file, an edit, a tool name and a sub-agent
10. Advance the simulated clock 100 ms
11. Assert: nothing hides: not in a text, a label or a tooltip of the group
12. Assert: the written file is two lines, its hidden characters where they stand
13. Assert: the terminal question, the card and the one-line forms escape the tool, the title, the subject and every option
14. Assert: a second line is counted, never dropped in silence; one line and a closing line feed have no mark (TN)

### PC-30 Security: a reply fence that names a language shows escape codes as text, also in its copy and after its first screen (TP); an `ansi` fence and one with no language that starts with colours are drawn as program output (TN)

- Stories: US-198, US-204 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: put 5 entries in the transcript of s01
3. Assert: sh is text, the other two are coloured
4. Do: copy the first block
5. Assert: the copy holds what is shown
6. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
7. Do: put 2 entries in the transcript of s05
8. Advance the simulated clock 100 ms
9. Assert: lone carriage returns, separators, fillers, tags and stray selectors are seen in a fence, inline code, a blocked link and a table; an emoji keeps its parts (TN)
10. Assert: what is copied hides nothing either: the reply, the table, the block
11. Assert: an export names the tool in full, and its hidden characters
12. Do: copy a message the person wrote
13. Advance the simulated clock 50 ms
14. Assert: it is copied as it was written (TN)

### PC-32 DEC-191: one very long line of terminal output takes linear time: 1,400,000 characters of colours and dropped codes are drawn within 3 s (they took 9.9 s), whole, in a fence and in a tool row (TP); a selection over it copies the line without added line feeds, and a short line is not cut (TN)

- Stories: US-198, US-022 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: draw them
3. Assert: all are whole and quick

### PC-33 Text: the zero-width joiner and non-joiner that spell a Persian, Hindi, Bengali, Malayalam or Sinhala word stay in prose, in code, and in what is copied (TN); anywhere else, two in a row, and always in a tool input and an approval card, they are seen (TP)

- Stories: US-198, US-022, US-035 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: a reply, its code, its table, a tool call and the copies
3. Advance the simulated clock 100 ms
4. Assert: the prose, the code, the output and the table read as they were written; the stray ones are seen
5. Assert: the command of the call shows it, as an approval card does
6. Assert: the reply, the block, a table and a diagram source are copied as they are shown
7. Assert: the rules hold at their edges, and a million joiners or marks take linear time
8. Do: the same word in a plan and in a risk of a permission card
9. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
10. Assert: the risk is escaped
11. Open route #/session/{Plan dark mode}/chat (deep link, same as a notification or shortcut)
12. Assert: the plan is escaped

### PC-34 Security: the title and each option of a question in the terminal are one line: a line feed in them is written out, and a long option goes on indented under itself, so no text draws an option that is not there (TP); `pwd` escapes the path (TP); a plain question is drawn as it is (TN)

- Stories: US-041, US-035 | Screens: SC-16 | Owner: b10-terminal | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: draw questions in a small terminal
3. Assert: as many lines start as an option as there are options
4. Assert: `pwd` shows the hidden characters of the path

### PC-36 Security: no text of a question in the terminal draws an option that is not there: an input with line feeds, an input padded to the width of the terminal and a long wrapped title give no line that starts like an option (TP); a plain input is one line behind the bar (TN)

- Stories: US-041, US-035 | Screens: SC-16 | Owner: b10-terminal | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: draw permission questions and long titles at two widths, with each padding
3. Assert: only the two options start like one
4. Assert: a plain question is drawn as it is

### PC-13 US-201: with no alignment written, headers are centred, numbers and amounts right, short values (an id, a state, a date) centred and whole, names, paths and sentences left; a written alignment holds for the header too (TN)

- Stories: US-201 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: put 1 entries in the transcript of s01
3. Assert: the columns of the first table
4. Assert: a date and an amount stay on one line
5. Assert: the second table keeps what was written
6. Assert: the rule itself: edge cases

### PC-14 US-226: a bare command with a view on the phone opens it and is not sent: /permissions, /mcp, /hooks, /memory, /status, /usage, /export, /resume, /model, /context, /rewind; /diff opens Changes (TP)

- Stories: US-226 | Screens: SC-15, SC-89, SC-91, SC-94 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Type "/permissions" into field "field:Message"
3. Tap "Send"
4. Assert: the dialog is SC-94, with no "Back to commands"
5. Assert: nothing was sent or held, and the box is empty
6. Press key Escape
7. Advance the simulated clock 200 ms
8. Type "/mcp" into field "field:Message"
9. Tap "Send"
10. Assert: the dialog is SC-89, with no "Back to commands"
11. Assert: nothing was sent or held, and the box is empty
12. Press key Escape
13. Advance the simulated clock 200 ms
14. Type "/hooks" into field "field:Message"
15. Tap "Send"
16. Assert: the dialog is SC-91, with no "Back to commands"
17. Assert: nothing was sent or held, and the box is empty
18. Press key Escape
19. Advance the simulated clock 200 ms
20. Type "/memory" into field "field:Message"
21. Tap "Send"
22. Assert: the dialog is SC-92, with no "Back to commands"
23. Assert: nothing was sent or held, and the box is empty
24. Press key Escape
25. Advance the simulated clock 200 ms
26. Type "/status" into field "field:Message"
27. Tap "Send"
28. Assert: the dialog is SC-97, with no "Back to commands"
29. Assert: nothing was sent or held, and the box is empty
30. Press key Escape
31. Advance the simulated clock 200 ms
32. Type "/usage" into field "field:Message"
33. Tap "Send"
34. Assert: the dialog is SC-96, with no "Back to commands"
35. Assert: nothing was sent or held, and the box is empty
36. Press key Escape
37. Advance the simulated clock 200 ms
38. Type "/export" into field "field:Message"
39. Tap "Send"
40. Assert: the dialog is SC-87, with no "Back to commands"
41. Assert: nothing was sent or held, and the box is empty
42. Press key Escape
43. Advance the simulated clock 200 ms
44. Type "/resume" into field "field:Message"
45. Tap "Send"
46. Assert: the dialog is SC-104, with no "Back to commands"
47. Assert: nothing was sent or held, and the box is empty
48. Press key Escape
49. Advance the simulated clock 200 ms
50. Type "/model" into field "field:Message"
51. Tap "Send"
52. Assert: the dialog is SC-23, with no "Back to commands"
53. Assert: nothing was sent or held, and the box is empty
54. Press key Escape
55. Advance the simulated clock 200 ms
56. Type "/context" into field "field:Message"
57. Tap "Send"
58. Assert: the dialog is SC-88, with no "Back to commands"
59. Assert: nothing was sent or held, and the box is empty
60. Press key Escape
61. Advance the simulated clock 200 ms
62. Type "/rewind" into field "field:Message"
63. Tap "Send"
64. Assert: the dialog is SC-22, with no "Back to commands"
65. Assert: nothing was sent or held, and the box is empty
66. Press key Escape
67. Advance the simulated clock 200 ms
68. Type "/diff" into field "field:Message"
69. Tap "Send"
70. Assert: Changes opened
71. Assert: nothing was sent or held, and the box is empty

### PC-15 US-226: /config shows each settings file read only: names and plain values, "Set, not shown" for one that can hold a secret, and never its text (TP, TN); a file that cannot be read says so; no files says so

- Stories: US-226 | Screens: SC-107 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Type "/config" into field "field:Message"
3. Tap "Send"
4. Assert: the dialog is SC-107, with no "Back to commands"
5. Assert: titled /config, read only
6. Expect visible: "User settings"
7. Expect visible: "Project settings"
8. Expect visible: "effortLevel"
9. Assert: env and apiKeyHelper are named and not shown
10. Press key Escape
11. Do: one file cannot be read
12. Type "/settings" into field "field:Message"
13. Tap "Send"
14. Assert: it says the file cannot be read
15. Press key Escape
16. Do: there are no files
17. Type "/config" into field "field:Message"
18. Tap "Send"
19. Assert: it says there are none

### PC-16 US-226: /autocompact shows the window and saves a tapped size through "Saving..." to "Saved" (TP); a failed write says "Could not save." and keeps the old one, and offline the sizes are off with the reason (TN)

- Stories: US-226 | Screens: SC-107 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Type "/autocompact" into field "field:Message"
3. Tap "Send"
4. Assert: the dialog is SC-107, with no "Back to commands"
5. Expect visible: "310k of 1M tokens"
6. Assert: Auto is the current one
7. Tap "200k"
8. Expect visible: "Saving..."
9. Advance the simulated clock 700 ms
10. Expect visible: "Saved"
11. Assert: 200k is marked, alone, and stored
12. Do: the next write fails
13. Tap "1M"
14. Advance the simulated clock 700 ms
15. Expect visible: "Could not save."
16. Assert: still 200k
17. Do: the computer is not connected
18. Advance the simulated clock 100 ms
19. Expect visible: "Needs a connection to Studio desktop."
20. Assert: every size is off
21. Assert: nothing was sent or held, and the box is empty

### PC-17 US-226: a command that only the terminal has says why, then opens it on "Open Terminal" (TP); /copy says where the copy buttons are; nothing offers a sign-in

- Stories: US-226, US-041 | Screens: SC-107, SC-16 | Owner: b10-terminal | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Type "/copy" into field "field:Message"
3. Tap "Send"
4. Assert: the copy buttons
5. Press key Escape
6. Type "/login" into field "field:Message"
7. Tap "Send"
8. Assert: why
9. Expect NOT visible: "Sign in"
10. Expect NOT visible: "Log in"
11. Press key Escape
12. Type "/theme" into field "field:Message"
13. Tap "Send"
14. Assert: why
15. Assert: nothing was sent or held, and the box is empty
16. Tap "Open Terminal"
17. Advance the simulated clock 300 ms
18. Assert: the terminal is open and the dialog is gone

### PC-18 US-226: what is sent as before: an argument, a command the table does not know, a skill or project command, text around it, a file attached (TN); a new chat that has not started says so

- Stories: US-226, US-027 | Screens: SC-15, SC-107 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Assert: the table
3. Type "/autocompact 200k" into field "field:Message"
4. Tap "Send"
5. Advance the simulated clock 900 ms
6. Assert: it was sent as typed
7. Do: the turn ends; a file is attached
8. Advance the simulated clock 300 ms
9. Type "/config" into field "field:Message"
10. Tap "Send"
11. Advance the simulated clock 900 ms
12. Assert: with the file it is a message
13. Do: the turn ends; the session starts again
14. Advance the simulated clock 300 ms
15. Do: open /export while it starts
16. Assert: it says the chat has not started

### PC-19 US-226: the "/" list marks what opens here and what belongs to the terminal; a tap on one opens it over the menu, and Back returns to the menu

- Stories: US-226, US-032 | Screens: SC-22, SC-107 | Owner: b07-composer | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Tap "Commands"
3. Type "/" into field "field:Search commands"
4. Assert: the marks
5. Type "/config" into field "field:Search commands"
6. Tap "/^\/config/"
7. Assert: the view opened
8. Tap "Back to commands"
9. Assert: a control named "field:Search commands" is visible
10. Assert: nothing was sent or held, and the box is empty

### PC-20 US-139, DEC-191: the Rewind list holds every message: 120 come 50 at a time, a search looks through all of them, and picking the oldest asks about it

- Stories: US-139, US-160 | Screens: SC-22 | Owner: b07-composer | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: put 120 entries in the transcript of s05
3. Type "/rewind" into field "field:Message"
4. Tap "Send"
5. Assert: 50 messages, newest first, and the button for more
6. Tap "Show 50 more"
7. Assert: 100, and the first new one has the focus
8. Tap "Show 20 more"
9. Expect NOT visible: "/Show \d+ more/"
10. Tap "Back to commands"
11. Type "rewind" into field "field:Search commands"
12. Tap "/^Rewind/"
13. Expect visible: "Show 50 more"
14. Type "number 100" into field "field:Search commands"
15. Tap "prompt number 100"
16. Assert: the question names it and what goes with it

### PC-21 US-160: the rewind question asks what to restore, "Conversation only" first; with no file changed the two code choices are off with the reason (TN)

- Stories: US-160, US-139 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: put 4 entries in the transcript of s05
3. Do: ask about the first message
4. Expect keyboard focus on "Cancel"
5. Expect visible: "What to restore"
6. Expect visible: "No file was changed from this message on."
7. Expect visible: "one later message of yours among them"
8. Assert: one choice is on, and chosen
9. Tap "Rewind"
10. Expect visible: "Rewinding..."
11. Advance the simulated clock 700 ms
12. Expect NOT visible: "What to restore"
13. Assert: both turns are rewound and the message is back

### PC-22 US-160: with a changed file "Code and conversation" restores both, "Code only" leaves the conversation and the box alone; the note says what is not undone (TP)

- Stories: US-160 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: a turn that edited a file
3. Expect visible: "Changes made by shell commands are not undone"
4. Do: choose code
5. Tap "Rewind"
6. Advance the simulated clock 700 ms
7. Expect visible: "The files are as they were before "change it". The conversation is unchanged."
8. Assert: nothing rewound, nothing in the box
9. Do: ask again
10. Do: choose both
11. Tap "Rewind"
12. Advance the simulated clock 700 ms
13. Expect visible: "The files are as they were before it."
14. Assert: rewound, and the message is back

### PC-23 US-160: no rewind while a turn runs, a card waits, the computer is away or the start fails: the reason and "Open Terminal", nothing changed (TN); the message menu says "Stop the turn first"

- Stories: US-160 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Tap "Message actions"
3. Assert: Rewind and Edit are off with the reason, Fork and Copy on
4. Press key Escape
5. Do: ask from /rewind instead
6. Assert: busy
7. Expect NOT visible: "What to restore"
8. Tap "Close"
9. Do: a card waits
10. Assert: waiting
11. Tap "Close"
12. Do: the computer is away
13. Assert: offline
14. Tap "Close"
15. Do: the start fails
16. Tap "Rewind"
17. Advance the simulated clock 700 ms
18. Assert: failed
19. Assert: a control named "Open Terminal" is visible
20. Tap "Close"
21. Assert: no transcript changed

### PC-24 DEC-193: the call of an open card is a row "Waiting for permission" with the needs-you mark, open and not running; allowed, it reads as done (TP); a running call of a working session never says so (TN)

- Stories: US-022, US-206 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Expect NOT visible: "Waiting for permission"
3. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
4. Panel > Interaction scripts > run IS-29
5. Expect visible: "Waiting to run 1 call"
6. Expect visible: "Waiting for permission"
7. Assert: the row, its name and its mark
8. Do: the card is allowed
9. Advance the simulated clock 3000 ms
10. Expect NOT visible: "Waiting for permission"
11. Assert: the call is done

### PC-25 DEC-193: two calls, one done and one waiting: the header sums up the done one and says "1 waiting"; a question reads "Waiting for your answer"; Focus view keeps the group closed (TP, TN)

- Stories: US-022, US-217 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Do: a read and an open question
3. Expect visible: "Read a file"
4. Expect visible: "1 waiting"
5. Expect visible: "Waiting for your answer"
6. Do: Focus view on
7. Expect NOT visible: "Waiting for your answer"
8. Expect visible: "1 waiting"

### PC-26 DEC-193: a side question in a folder that is not trusted yet asks nothing: the reason, the question kept in the box, "Open Terminal" to the computer's own question; once trusted it can be asked (TP); another folder is not affected (TN)

- Stories: US-151 | Screens: SC-99, SC-13 | Owner: b20-onboard-b | Presets: phone, tablet-landscape
1. Open route #/session/{Refactor parser}/chat (deep link, same as a notification or shortcut)
2. Type "/btw which file?" into field "field:Message"
3. Tap "Send"
4. Expect visible: "Side questions need a trusted folder."
5. Advance the simulated clock 2000 ms
6. Assert: nothing was asked, the question is in the box, Ask is off
7. Assert: a direct ask is refused too
8. Tap "Open Terminal"
9. Expect visible: "Trust this folder"
10. Tap "Open Terminal"
11. Do: the computer reports the answer
12. Advance the simulated clock 300 ms
13. Assert: the dialog is back with the question
14. Tap "Ask"
15. Advance the simulated clock 2000 ms
16. Expect visible: "Not saved in it."
17. Press key Escape
18. Assert: a folder that needs no question is open to ask
19. Assert: only a folder known to be trusted is: an empty, unknown, nested or differently written path is not (TP); the known one with a slash more is (TN); a folder only added, picked or listed as a project is not (TP)

### PC-27 DEC-193: a reply or a message with nothing to show draws nothing (the corpus case a-blank-reply-text-draws-nothing) (TP); a reply being written, a message with a picture and a reply after a blank one are drawn (TN)

- Stories: US-188 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: put 6 entries in the transcript of s05
3. Assert: two items, and the response row is on the last one that is drawn
4. Do: a reply being written, and a message that is only a picture
5. Assert: both are drawn

### PD-01 US-038: an answered request leaves the chat for the Approvals popup, newest first, and its call stays in the chat as a row (TP); nothing but a card to answer stands above the message box (TN)

- Stories: US-038 | Screens: SC-15, SC-108 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Assert: no Approvals button
3. Do: a second request of the session arrives
4. Scroll the transcript or list until visible: "Allow once"
5. Do: the first request is answered on the computer
6. Advance the simulated clock 100 ms
7. Assert: the chat holds the open card only, and the call of the other one as a row
8. Assert: the outcome is said once to a screen reader
9. Assert: the button counts one new request
10. Advance the simulated clock 1000 ms
11. Do: the second request times out later
12. Advance the simulated clock 100 ms
13. Tap "button:Approvals"
14. Expect visible: "Answered on Studio desktop"
15. Expect visible: "Timed out. Answer it in the Terminal."
16. Assert: the newest is on top, each on its own row, and nothing runs past the popup
17. Press key Escape
18. Assert: after a look nothing is new

### PD-02 US-038: the sentence of a mode that asks for nothing is in the popup, not above the message box (TP); a mode that asks has neither the sentence nor the button (TN)

- Stories: US-038, US-187 | Screens: SC-15, SC-108 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Workspace-wide lint}/chat (deep link, same as a notification or shortcut)
2. Expect NOT visible: "No approvals needed in this mode"
3. Tap "button:Approvals"
4. Expect visible: "No approvals needed in this mode"
5. Expect visible: "No answered requests yet"
6. Press key Escape
7. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
8. Assert: no Approvals button

### PD-03 US-038: a request seen in the popup opens to what was asked, with every hidden character shown; one answered before stays there after the chat is reopened

- Stories: US-038, US-034 | Screens: SC-108 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Do: a request with a hidden character is answered on the computer
3. Advance the simulated clock 100 ms
4. Tap "button:Approvals"
5. Tap "Show details"
6. Assert: the whole command, the override written out
7. Press key Escape
8. Assert: Escape closes the popup, the focus stayed in it
9. Open route #/inbox (deep link, same as a notification or shortcut)
10. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
11. Tap "button:Approvals"
12. Expect visible: "Answered on Studio desktop"

### PD-04 US-035: after an answer the focus is in the message box, not on the next card (TP), and the phone keyboard stays closed until the box is tapped

- Stories: US-035 | Screens: SC-15, SC-24 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Do: a second request of the session arrives
3. Scroll the transcript or list until visible: "Allow once"
4. Do: Allow once of the first card
5. Expect visible: "/Confirm it.s you/"
6. Tap "Fingerprint sensor"
7. Advance the simulated clock 700 ms
8. Advance the simulated clock 500 ms
9. Advance the simulated clock 100 ms
10. Assert: the message box has the focus
11. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending"}
12. Assert: on touch the box asks for no keyboard yet; a tap on it does

### PD-05 US-035: a held key and the second tap of a double tap answer nothing, neither the same card nor the next one (TP); two taps with a look at the card in between each work (TN); a held Enter in the message box sends nothing (TP)

- Stories: US-035 | Screens: SC-15, SC-24 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Do: a second request of the session arrives
3. Scroll the transcript or list until visible: "Allow once"
4. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
5. Do: repeated Enter, Space and 1 on both cards, and double clicks
6. Advance the simulated clock 800 ms
7. Assert: every repeated key was dropped, a first press was not
8. Assert: no request was answered by the double taps
9. Tap "Deny"
10. Advance the simulated clock 800 ms
11. Tap "Deny"
12. Advance the simulated clock 800 ms
13. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"answeredHere"}
14. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
15. Type "typed before the answer" into field "field:Message"
16. Do: a held Enter in the message box
17. Assert: the draft stays
18. Press key Control+Enter
19. Assert: one press sends it

### PD-14 US-035: presses in one place after Deny answer no other card, with the mouse and by touch, at 350, 410, 450, 490 and 600 ms and five in a row 350 ms apart, while the answered card shrinks and the next one moves under the finger (TP); a press on another card 1,000 ms later answers it (TN)

- Stories: US-035 | Screens: SC-15, SC-24 | Owner: b09-chat-screen | Presets: fold-tabletop, fold-book, tablet-portrait, phone-land
1. Do: start again, on a clock that runs
2. Open route #/inbox (deep link, same as a notification or shortcut)
3. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
4. Do: a second request
5. Do: a third
6. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
7. With the real mouse, touch or keyboard, at real speed: Deny of the first card pressed at 0, 350 ms (mouse)
8. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending","k-pd-3":"pending"}
9. Do: start again, on a clock that runs
10. Open route #/inbox (deep link, same as a notification or shortcut)
11. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
12. Do: a second request
13. Do: a third
14. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
15. With the real mouse, touch or keyboard, at real speed: Deny of the first card pressed at 0, 410 ms (mouse)
16. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending","k-pd-3":"pending"}
17. Do: start again, on a clock that runs
18. Open route #/inbox (deep link, same as a notification or shortcut)
19. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
20. Do: a second request
21. Do: a third
22. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
23. With the real mouse, touch or keyboard, at real speed: Deny of the first card pressed at 0, 450 ms (mouse)
24. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending","k-pd-3":"pending"}
25. Do: start again, on a clock that runs
26. Open route #/inbox (deep link, same as a notification or shortcut)
27. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
28. Do: a second request
29. Do: a third
30. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
31. With the real mouse, touch or keyboard, at real speed: Deny of the first card pressed at 0, 490 ms (mouse)
32. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending","k-pd-3":"pending"}
33. Do: start again, on a clock that runs
34. Open route #/inbox (deep link, same as a notification or shortcut)
35. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
36. Do: a second request
37. Do: a third
38. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
39. With the real mouse, touch or keyboard, at real speed: Deny of the first card pressed at 0, 600 ms (mouse)
40. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending","k-pd-3":"pending"}
41. Do: start again, on a clock that runs
42. Open route #/inbox (deep link, same as a notification or shortcut)
43. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
44. Do: a second request
45. Do: a third
46. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
47. With the real mouse, touch or keyboard, at real speed: Deny of the first card pressed at 0, 350, 700, 1050, 1400 ms (mouse)
48. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending","k-pd-3":"pending"}
49. Do: start again, on a clock that runs
50. Open route #/inbox (deep link, same as a notification or shortcut)
51. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
52. Do: a second request
53. Do: a third
54. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
55. With the real mouse, touch or keyboard, at real speed: Deny of the first card, and 1,000 ms later Deny of the next (mouse)
56. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"answeredHere","k-pd-3":"pending"}
57. Do: start again, on a clock that runs
58. Open route #/inbox (deep link, same as a notification or shortcut)
59. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
60. Do: a second request
61. Do: a third
62. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
63. With the real mouse, touch or keyboard, at real speed: Deny of the first card pressed at 0, 350 ms (touch)
64. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending","k-pd-3":"pending"}
65. Do: start again, on a clock that runs
66. Open route #/inbox (deep link, same as a notification or shortcut)
67. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
68. Do: a second request
69. Do: a third
70. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
71. With the real mouse, touch or keyboard, at real speed: Deny of the first card pressed at 0, 410 ms (touch)
72. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending","k-pd-3":"pending"}
73. Do: start again, on a clock that runs
74. Open route #/inbox (deep link, same as a notification or shortcut)
75. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
76. Do: a second request
77. Do: a third
78. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
79. With the real mouse, touch or keyboard, at real speed: Deny of the first card pressed at 0, 450 ms (touch)
80. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending","k-pd-3":"pending"}
81. Do: start again, on a clock that runs
82. Open route #/inbox (deep link, same as a notification or shortcut)
83. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
84. Do: a second request
85. Do: a third
86. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
87. With the real mouse, touch or keyboard, at real speed: Deny of the first card pressed at 0, 490 ms (touch)
88. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending","k-pd-3":"pending"}
89. Do: start again, on a clock that runs
90. Open route #/inbox (deep link, same as a notification or shortcut)
91. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
92. Do: a second request
93. Do: a third
94. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
95. With the real mouse, touch or keyboard, at real speed: Deny of the first card pressed at 0, 600 ms (touch)
96. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending","k-pd-3":"pending"}
97. Do: start again, on a clock that runs
98. Open route #/inbox (deep link, same as a notification or shortcut)
99. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
100. Do: a second request
101. Do: a third
102. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
103. With the real mouse, touch or keyboard, at real speed: Deny of the first card pressed at 0, 350, 700, 1050, 1400 ms (touch)
104. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending","k-pd-3":"pending"}
105. Do: start again, on a clock that runs
106. Open route #/inbox (deep link, same as a notification or shortcut)
107. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
108. Do: a second request
109. Do: a third
110. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
111. With the real mouse, touch or keyboard, at real speed: Deny of the first card, and 1,000 ms later Deny of the next (touch)
112. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"answeredHere","k-pd-3":"pending"}

### PD-15 US-035: a press 60 ms after a request arrived answers nothing, whatever stands under the finger (TP), and the same press half a second later does (TN); an option pressed right after its question arrived is not chosen (TP); an option and then Submit 350 ms later ask for the fingerprint (TN)

- Stories: US-035, US-036 | Screens: SC-15, SC-26 | Owner: b09-chat-screen | Presets: phone, fold-tabletop
1. Do: start again, on a clock that runs
2. Open route #/inbox (deep link, same as a notification or shortcut)
3. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
4. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
5. With the real mouse, touch or keyboard, at real speed: a second request arrives 60 ms before the press on Deny (mouse)
6. Assert: the requests of the session are {"k-perm-1":"pending","k-pd-2":"pending"}
7. With the real mouse, touch or keyboard, at real speed: the press again
8. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending"}
9. Open route #/session/{Migrate invoices table}/chat (deep link, same as a notification or shortcut)
10. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
11. With the real mouse, touch or keyboard, at real speed: the question arrives 60 ms before the press on an option (mouse)
12. Assert: no option is chosen
13. With the real mouse, touch or keyboard, at real speed: after a look: the option, and 350 ms later Submit
14. Expect visible: "/Confirm it.s you/"
15. Tap "Cancel"
16. Do: start again, on a clock that runs
17. Open route #/inbox (deep link, same as a notification or shortcut)
18. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
19. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
20. With the real mouse, touch or keyboard, at real speed: a second request arrives 60 ms before the press on Deny (touch)
21. Assert: the requests of the session are {"k-perm-1":"pending","k-pd-2":"pending"}
22. With the real mouse, touch or keyboard, at real speed: the press again
23. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending"}
24. Open route #/session/{Migrate invoices table}/chat (deep link, same as a notification or shortcut)
25. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
26. With the real mouse, touch or keyboard, at real speed: the question arrives 60 ms before the press on an option (touch)
27. Assert: no option is chosen
28. With the real mouse, touch or keyboard, at real speed: after a look: the option, and 350 ms later Submit
29. Expect visible: "/Confirm it.s you/"
30. Tap "Cancel"

### PD-22 US-035: a slow double tap on a waiting row of the inbox opens its chat and does not answer the card that opens under the finger (TP); a press 1,000 ms later does (TN)

- Stories: US-035, US-135 | Screens: SC-15, SC-24 | Owner: b09-chat-screen | Presets: phone, phone-land
1. Do: start again, on a clock that runs, with a request in every session
2. Open route #/session/s13/card/u-s13 (deep link, same as a notification or shortcut)
3. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
4. With the real mouse, touch or keyboard, at real speed: a row under the place of Deny, tapped twice 420 ms apart (mouse)
5. Assert: Deny of the request that opened stands under the finger, and it waits still
6. With the real mouse, touch or keyboard, at real speed: the press again, 1,000 ms later
7. Assert: it is answered
8. Do: start again, on a clock that runs, with a request in every session
9. Open route #/session/s13/card/u-s13 (deep link, same as a notification or shortcut)
10. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
11. With the real mouse, touch or keyboard, at real speed: a row under the place of Deny, tapped twice 420 ms apart (touch)
12. Assert: Deny of the request that opened stands under the finger, and it waits still
13. With the real mouse, touch or keyboard, at real speed: the press again, 1,000 ms later
14. Assert: it is answered

### PD-25 US-035: a dropped press on an answer says so in one line, seen and heard, that covers no answer, stays one line for steady tapping and goes after 4 s (TP); a press that counts says nothing (TN)

- Stories: US-035 | Screens: SC-15, SC-24 | Owner: b09-chat-screen | Presets: phone, split, fold-book, fold-tabletop
1. Do: start again, on a clock that runs
2. Open route #/inbox (deep link, same as a notification or shortcut)
3. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
4. Do: a second request
5. Do: a third
6. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
7. With the real mouse, touch or keyboard, at real speed: a request arrives 60 ms before three presses on Deny (mouse)
8. Assert: the requests of the session are {"k-perm-1":"pending","k-pd-2":"pending","k-pd-3":"pending"}
9. Assert: the dropped press is said once, seen and heard
10. Assert: it covers no answer
11. Advance the simulated clock 4000 ms
12. Assert: the line is gone
13. Do: start again, on a clock that runs
14. Open route #/inbox (deep link, same as a notification or shortcut)
15. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
16. Do: a second request
17. Do: a third
18. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
19. With the real mouse, touch or keyboard, at real speed: one press on Deny after a look
20. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending","k-pd-3":"pending"}
21. Assert: nothing is said
22. Do: start again, on a clock that runs
23. Open route #/inbox (deep link, same as a notification or shortcut)
24. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
25. Do: a second request
26. Do: a third
27. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
28. With the real mouse, touch or keyboard, at real speed: a request arrives 60 ms before three presses on Deny (touch)
29. Assert: the requests of the session are {"k-perm-1":"pending","k-pd-2":"pending","k-pd-3":"pending"}
30. Assert: the dropped press is said once, seen and heard
31. Assert: it covers no answer
32. Advance the simulated clock 4000 ms
33. Assert: the line is gone
34. Do: start again, on a clock that runs
35. Open route #/inbox (deep link, same as a notification or shortcut)
36. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
37. Do: a second request
38. Do: a third
39. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
40. With the real mouse, touch or keyboard, at real speed: one press on Deny after a look
41. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending","k-pd-3":"pending"}
42. Assert: nothing is said

### PD-16 US-035: Enter held on Deny types nothing into the message box, and a second Enter right after it neither sends nor queues the draft there (TP); a key pressed in the box repeats, and Enter works again after half a second (TN)

- Stories: US-035 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, desktop
1. Do: start again, on a clock that runs
2. Open route #/inbox (deep link, same as a notification or shortcut)
3. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
4. Do: a second request
5. Do: a third
6. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
7. Do: the focus on Deny of the first card
8. With the real mouse, touch or keyboard, at real speed: Enter held for half a second
9. Assert: the message box has the focus
10. Assert: the box is empty
11. Assert: the requests of the session are {"k-perm-1":"answeredHere","k-pd-2":"pending","k-pd-3":"pending"}
12. With the real mouse, touch or keyboard, at real speed: a key pressed in the box and held
13. Assert: it repeats
14. Do: a hardware keyboard; the focus on Deny of the second card
15. With the real mouse, touch or keyboard, at real speed: Enter twice, 120 ms apart
16. Assert: the draft is still there, nothing is queued or sent
17. With the real mouse, touch or keyboard, at real speed: the cards stand still for half a second
18. Press key Control+Enter
19. Assert: one Enter later the draft goes

### PD-17 US-038: a refused request reads "Denied a command", never "Ran a command", and its row says Denied (TP); one answered on the computer or in the terminal claims no outcome (TP); an allowed one reads "Ran a command" (TN)

- Stories: US-038, US-022 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Tap "Deny"
3. Advance the simulated clock 500 ms
4. Expect visible: "Denied a command"
5. Expect NOT visible: "Ran a command"
6. Tap "/Denied a command/"
7. Assert: the row says Denied, in words and to a screen reader, and shows the command
8. Do: the request again, then answerOnComputer
9. Advance the simulated clock 100 ms
10. Expect visible: "Asked to run a command"
11. Expect NOT visible: "Denied a command"
12. Expect NOT visible: "Ran a command"
13. Assert: the row says "No result" and is no success
14. Do: the request again, then expire
15. Advance the simulated clock 100 ms
16. Expect visible: "Asked to run a command"
17. Expect NOT visible: "Denied a command"
18. Expect NOT visible: "Ran a command"
19. Assert: the row says "Timed out" and is no success
20. Do: the request again, then supersede
21. Advance the simulated clock 100 ms
22. Expect visible: "Asked to run a command"
23. Expect NOT visible: "Denied a command"
24. Expect NOT visible: "Ran a command"
25. Assert: the row says "Not needed" and is no success
26. Do: the request again, answered No in the terminal
27. Advance the simulated clock 100 ms
28. Expect visible: "Asked to run a command"
29. Expect NOT visible: "Ran a command"
30. Do: the request again, and the terminal says that the answer refused it
31. Advance the simulated clock 100 ms
32. Expect visible: "Denied a command"
33. Do: the request again
34. Tap "Allow once"
35. Expect visible: "/Confirm it.s you/"
36. Tap "Fingerprint sensor"
37. Advance the simulated clock 700 ms
38. Advance the simulated clock 500 ms
39. Expect visible: "Ran a command"
40. Expect NOT visible: "Asked to run"
41. Expect NOT visible: "Denied a command"

### PD-06 US-033: a chosen effort level stays and reads "applying" until the CLI took it; during a turn the chat says that the running turn keeps the old level (TP); a session that waits on a card queues it and applies it after the answer (TP)

- Stories: US-033 | Screens: SC-23, SC-15, SC-22 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: choose High
3. Do: move the slider to High
4. Assert: the picker and the composer say that it is being applied
5. Do: an unrelated update of the session arrives
6. Assert: the choice stays
7. Advance the simulated clock 1000 ms
8. Assert: confirmed
9. Press key Escape
10. Expect visible: "Effort set to High. It applies from your next message; the running turn keeps the old level."
11. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
12. Do: choose Low while a card waits
13. Advance the simulated clock 3000 ms
14. Assert: it is queued, not lost and not applied
15. Do: the card is answered on the computer
16. Advance the simulated clock 1000 ms
17. Assert: then it is applied

### PD-18 US-033: with no process a chosen effort level is queued, never applying (TP), and is applied once a message has started the session; a running session applies it at once (TN)

- Stories: US-033, US-051 | Screens: SC-15, SC-23 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Old spike: GraphQL}/chat (deep link, same as a notification or shortcut)
2. Do: choose Low
3. Assert: queued
4. Advance the simulated clock 3000 ms
5. Assert: still queued, and nothing says it was set
6. Type "go on" into field "field:Message"
7. Tap "Send"
8. Advance the simulated clock 500 ms
9. Advance the simulated clock 900 ms
10. Assert: applied after the start
11. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
12. Do: choose Low in a session that runs
13. Assert: applying

### PD-07 US-023: the token count of the working line moves twice a second while the turn thinks (TP), and holds its last figure while the reply is written (TN); it goes with the turn

- Stories: US-023 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Type "what is in the readme" into field "field:Message"
3. Tap "Send"
4. Advance the simulated clock 500 ms
5. Do: read the count at every half second
6. Advance the simulated clock 500 ms
7. Do: read
8. Advance the simulated clock 500 ms
9. Do: read
10. Assert: the figure is in view on the phone
11. Assert: each is higher than the one before
12. Do: the reply is being written
13. Advance the simulated clock 500 ms
14. Do: read
15. Advance the simulated clock 500 ms
16. Assert: the figure holds
17. Advance the simulated clock 9000 ms
18. Assert: the line is gone after the turn
19. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
20. Do: run through the verbs of a turn with agents
21. Assert: the count is in view beside every verb

### PD-08 US-145: the context share follows the records of the running turn within half a second, in the ring and in the open popover (TP); with no record it stays (TN)

- Stories: US-145 | Screens: SC-15, SC-88 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: note the share
3. Advance the simulated clock 3000 ms
4. Assert: nothing moved without a record
5. Do: a message is sent
6. Advance the simulated clock 400 ms
7. Advance the simulated clock 1500 ms
8. Advance the simulated clock 500 ms
9. Assert: the call is in the transcript, and both figures went up

### PD-09 US-051: a stopped session with a background job is continued with no flag, under its own id and with no new session (TP); a saved session without a job gets its name (TN)

- Stories: US-051 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Do: count the sessions
2. Open route #/session/{Old spike: GraphQL}/chat (deep link, same as a notification or shortcut)
3. Type "go on" into field "field:Message"
4. Tap "Send"
5. Advance the simulated clock 500 ms
6. Expect visible: "Attached from this phone"
7. Open route #/session/{Long investigation}/chat (deep link, same as a notification or shortcut)
8. Type "--name=x "and more"" into field "field:Message"
9. Tap "Send"
10. Advance the simulated clock 500 ms
11. Assert: the two commands

### PD-10 US-051: when the CLI makes a copy all the same, the empty copy is removed, the message stays as "Not sent" with the reason, and Retry starts nothing more

- Stories: US-051 | Screens: SC-15, IS-30 | Owner: b09-chat-screen | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-30
3. Advance the simulated clock 500 ms
4. Type "go on" into field "field:Message"
5. Tap "Send"
6. Advance the simulated clock 1000 ms
7. Expect visible: "Not sent"
8. Expect visible: "started an empty copy instead of continuing this chat, so Familiar removed the copy and sent nothing"
9. Do: the CLI would continue now
10. Tap "Retry"
11. Advance the simulated clock 1000 ms
12. Expect visible: "Not sent"
13. Assert: no command ran and the session did not start

### PD-19 US-051: two quick messages to a stopped session start it once, and the second goes to the process that runs then, in order (TP); when the first is cancelled the second starts it

- Stories: US-051, US-027 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Old spike: GraphQL}/chat (deep link, same as a notification or shortcut)
2. Do: write down every launch
3. Type "one" into field "field:Message"
4. Tap "Send"
5. Advance the simulated clock 100 ms
6. Type "two" into field "field:Message"
7. Tap "Send"
8. Advance the simulated clock 100 ms
9. Assert: 1 launch(es) so far
10. Advance the simulated clock 900 ms
11. Assert: both are sent, in order, with one reply under way
12. Assert: 1 launch(es) so far
13. Do: a long message to a saved session, a short one after it, and the long one is cancelled
14. Advance the simulated clock 900 ms
15. Assert: the short one was launched after it

### PD-23 US-051: a message sent after a failed start was retried, before its process is known, starts nothing more and arrives once (TP): two messages 1.7 s after Retry, the turn stopped, a third

- Stories: US-051, US-027 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Do: the next start fails
2. Open route #/session/{Old spike: GraphQL}/chat (deep link, same as a notification or shortcut)
3. Advance the simulated clock 1800 ms
4. Do: write down every launch
5. Do: write down each time a message is sent
6. Tap "Retry"
7. Advance the simulated clock 1650 ms
8. Type "M1" into field "field:Message"
9. Tap "Send"
10. Advance the simulated clock 150 ms
11. Type "M2" into field "field:Message"
12. Tap "Send"
13. Advance the simulated clock 2500 ms
14. Do: the turn is stopped
15. Advance the simulated clock 300 ms
16. Type "M3" into field "field:Message"
17. Tap "Send"
18. Advance the simulated clock 2000 ms
19. Assert: each message was sent once, in order
20. Assert: 0 launch(es) so far

### PD-24 US-051: "/compact" sent while a stopped session is being started is never handed over as a message: it is held and compacts after the turn, typed (TP), from the menu (TP), written offline (TP) and when the launch is cancelled (TP); a message in its place goes to the process (TN)

- Stories: US-051, US-027 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Old spike: GraphQL}/chat (deep link, same as a notification or shortcut)
2. Do: write down every launch
3. Type "one" into field "field:Message"
4. Tap "Send"
5. Advance the simulated clock 100 ms
6. Type "/compact" into field "field:Message"
7. Tap "Send"
8. Advance the simulated clock 100 ms
9. Assert: s17: 1 held, 0 compaction(s), no "/compact" message
10. Advance the simulated clock 900 ms
11. Assert: s17: 1 held, 0 compaction(s), no "/compact" message
12. Assert: 1 launch(es) so far
13. Advance the simulated clock 20000 ms
14. Assert: s17: 0 held, 1 compaction(s), no "/compact" message
15. Do: a saved session: a message, then Compact from the menu
16. Assert: s23: 1 held, 1 compaction(s), no "/compact" message
17. Advance the simulated clock 20000 ms
18. Assert: s23: 0 held, 2 compaction(s), no "/compact" message
19. Do: start again, a message and the command offline, then connected
20. Assert: s17: 1 held, 0 compaction(s), no "/compact" message
21. Assert: its words are kept
22. Advance the simulated clock 20000 ms
23. Assert: s17: 0 held, 1 compaction(s), no "/compact" message
24. Do: a long message, the command after it, and the long one is cancelled
25. Assert: the command was held
26. Advance the simulated clock 20000 ms
27. Assert: s23: 0 held, 2 compaction(s), no "/compact" message

### PD-20 US-051: a message written offline starts nothing on the computer and claims nothing about it (TP); once connected the session is continued, once for two messages (TN)

- Stories: US-051, US-028 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Old spike: GraphQL}/chat (deep link, same as a notification or shortcut)
2. Do: write down every launch
3. Do: the CLI would make a copy; two messages offline
4. Advance the simulated clock 1000 ms
5. Expect NOT visible: "started an empty copy"
6. Expect NOT visible: "Attached from this phone"
7. Expect visible: "Will send when connected"
8. Assert: 0 launch(es) so far
9. Do: connected again, and the CLI continues the session
10. Advance the simulated clock 100 ms
11. Assert: 1 launch(es) so far
12. Advance the simulated clock 900 ms
13. Expect visible: "Attached from this phone"
14. Expect NOT visible: "Will send when connected"
15. Assert: 1 launch(es) so far

### PD-11 US-031: `@` lists the session folder only, each with its icon, its name and its folder (TP); no parent folder, no file beside it, nothing on the deny list or in a build folder (TN); files opened on this phone come first

- Stories: US-031 | Screens: SC-21, SC-15 | Owner: b07-composer | Presets: phone, tablet-landscape
1. Assert: the list of a session that works in docs/
2. Assert: the list of a session at the top of the project
3. Assert: a worktree has the files of its project, and no session means no list
4. Do: two files are opened on this phone, app.ts last
5. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
6. Type "@" into field "field:Message"
7. Advance the simulated clock 700 ms
8. Assert: each row has an icon, a name and at most its folder; the opened files lead
9. Tap "app.ts"
10. Assert: the relative path is in the box
11. Do: atlas-api is added to the session
12. Assert: its files are offered under its own name and written with their full path

### PD-21 US-031: a link in the session folder is listed, with its own icon, and never entered: nothing that lies behind it is offered (TP); a folder that is no link is entered (TN)

- Stories: US-031 | Screens: SC-21 | Owner: b07-composer | Presets: phone
1. Do: the computer also reports what lies behind two links
2. Assert: the links are in the list, what is behind them is not

### PD-13 US-041: every row of a question title in the terminal stands behind the bar, the first one too, so a title that reads like an option cannot pass for one (TP); the options keep their own rows (TN)

- Stories: US-041, US-035 | Screens: SC-16 | Owner: b10-terminal | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: draw titles that begin like an option
3. Assert: no row before the options starts without the bar, and two rows start like an option

### RD-01 B3 code blocks: a header with the file name (a link, the file exists) or the language, Copy, Wrap and Open; Copy takes the source; Wrap switches soft wrap

- Stories: US-198 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: add the assistant record rd01
3. Assert: the header names the file as a link, the second block names its language, three buttons with names
4. Assert: wrap is on: the long line stays inside the block; off: the block scrolls sideways; the page never does
5. Do: stub the clipboard and press Copy
6. Assert: the clipboard holds the source only

### RD-02 B3 code blocks, DEC-191: every line shows, 21 and 130 lines as 20, with no "Show more"; the header stays in view while the block scrolls; code is never bold or larger than the text

- Stories: US-198 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: add the assistant record rd02a
3. Do: add the assistant record rd02b
4. Assert: all lines are there and nothing folds
5. Do: add the assistant record rd02c
6. Do: scroll into the middle of it
7. Assert: the header is still inside the visible band, above the lines, and the block is not
8. Assert: monospace is weight 400 and no larger than the text everywhere, heading and bold included

### RD-03 B3 code blocks: Open shows the block in the code viewer; HTML, JavaScript, Go, Python, Bash and text are source only: no picture, no preview box, nothing runs

- Stories: US-198 | Screens: SC-15, SC-103 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: watch for scripts and remote requests
3. Do: add the assistant record rd03
4. Assert: five source blocks, no preview box, no image element
5. Assert: no script of the reply ran, nothing remote was loaded, and no live element of it can load or run
6. Do: open the first block in the viewer
7. Expect visible: "onerror"
8. Assert: the viewer is the code viewer with the source as text; nothing of it became an element
9. Tap "Close"
10. Assert: the viewer is gone

### RD-04 B3 links: an existing path (inline code, plain text, inside code, a link target) is a link; a missing one and words like and/or or v1.2.3 are not; nothing opens on render; the three looks differ

- Stories: US-199 | Screens: SC-15, SC-31 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: add the assistant record rd04
3. Assert: exactly the existing paths are links
4. Assert: the missing ones stay code or text; the link to a missing file reads as blocked
5. Assert: nothing opened on render: the chat is still the route and no dialog is up
6. Assert: inline code: own colour on a tint, no underline; path: dotted underline; web: solid underline and an arrow; none bold
7. Tap "Open docs/architecture.md"
8. Expect visible: "Architecture"

### RD-05 B3 links: a tap checks again: a file removed after the reply was drawn says "File not found on Studio desktop." and does not open

- Stories: US-199 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: add the assistant record rd05
3. Do: the file is removed on the computer after the reply was drawn
4. Do: tap the link
5. Expect visible: "File not found on"
6. Assert: no viewer opened

### RD-06 B3 web links: a tap shows a sheet with the real host and "Open in browser"; a user name before the host and an IDN are named; hidden characters are shown; blocked schemes are text

- Stories: US-199 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: add the assistant record rd06
3. Assert: the four blocked schemes are struck-through text, not links
4. Do: tap the link whose label pretends to be another host
5. Expect visible: "Open in browser?"
6. Assert: the sheet names the real host and warns about the user name; no toast, no navigation
7. Tap "Cancel"
8. Assert: closed without opening
9. Do: tap the IDN link
10. Expect visible: "Internationalised domain name"
11. Tap "Cancel"
12. Do: tap the link with a right-to-left override
13. Assert: the override is visible as text and encoded in the address
14. Tap "Open in browser"
15. Expect visible: "It would open example.test"

### RD-07 B3 links: a long press (or right click) on a path offers Open, Copy and Show in folder; on a web address Open and Copy; Show in folder opens Files

- Stories: US-199 | Screens: SC-15, SC-29 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: add the assistant record rd07
3. Do: long-press the path
4. Assert: Open, Copy, Show in folder
5. Press key Escape
6. Do: long-press the address
7. Assert: Open and Copy only
8. Press key Escape
9. Do: long-press the path again
10. Tap "Show in folder"
11. Expect visible: "architecture.md"
12. Assert: Files is open on the folder

### RD-08 B3 large items: "Open" shows the item in the phone viewer, paged; no "on the computer" notice

- Stories: US-200 | Screens: SC-15, SC-103 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: add a 1.2 MB item
3. Tap "Open"
4. Expect visible: "first lines of a very large output"
5. Expect NOT visible: "on the computer"
6. Assert: the viewer pages it: few rows in the page, many lines behind
7. Tap "Close"

### RD-09 B3 tables, DEC-191: cells wrap instead of scrolling; without the Markdown saying so numbers and amounts align right, dates and versions are centred and text is left; Copy as Markdown stays

- Stories: US-201 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: add the assistant record rd09
3. Assert: Price and Total are right, the dates and versions centred, names and notes left; every header is centred
4. Assert: every column is at least 6 characters wide, so short words stay whole
5. Assert: the three-column table wraps to the phone: it scrolls sideways only if three 6-character columns are wider than the pane (200 % text)
6. Do: open the copy menu of the first table
7. Expect visible: "Copy as Markdown"

### RD-10 B3 CSV and TSV fences are tables (quotes, line breaks, Unicode), cells are plain text; a broken file shows its source; huge input is paged

- Stories: US-201 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: watch for scripts and remote requests
3. Do: add the assistant record rd10
4. Assert: every box of the reply finished: drawn, or showing its source
5. Assert: the CSV table has 3 rows with the quoted comma, the two lines, plain markup and a right-aligned price
6. Assert: the TSV is a table, the unclosed quote shows the source with a table error
7. Assert: no script of the reply ran, nothing remote was loaded, and no live element of it can load or run
8. Do: add a CSV of 100,000 rows
9. Assert: the first 50 rows are drawn and the next come 500 at a time
10. Assert: a 2,000 by 2,000 CSV (a wide header over one-cell rows) is drawn in under 100 ms
11. Assert: only one page of it is in the page: 50 rows of 50 columns and the two buttons
12. Do: ask for more columns, then copy the table as Markdown
13. Tap "Copy as Markdown"
14. Assert: a hundred columns are shown and the copy holds every column and every row

### RD-11 B3 draw.io and Excalidraw fences draw offline in the Preview | Source box, open full screen, and redraw in dark; a file of another format shows its source

- Stories: US-202 | Screens: SC-15, SC-100 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: watch for scripts and remote requests
3. Do: add the assistant record rd11
4. Assert: every box of the reply finished: drawn, or showing its source
5. Assert: four drawn boxes, each a data: picture; plain xml and json stay code
6. Do: note the first picture, choose page Two, switch the second box to Source
7. Assert: page Two is another picture
8. Do: open the first diagram full screen
9. Assert: a control named "Fit to screen" is visible
10. Assert: the viewer drew the picture, visibly, in a box that fills the screen
11. Tap "Close"
12. Do: switch the app to the other theme
13. Assert: the drawing was made again for that theme
14. Assert: no script of the reply ran, nothing remote was loaded, and no live element of it can load or run

### RD-12 B3 diagrams from a hostile reply: script, event handlers, javascript:, remote images, foreignObject and themeCSS imports do nothing, in draw.io, Excalidraw, SVG and Mermaid

- Stories: US-202 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: watch for scripts and remote requests
3. Do: add the assistant record rd12
4. Assert: every box of the reply finished: drawn, or showing its source
5. Advance the simulated clock 1000 ms
6. Assert: the one with settings of its own waits for a tap
7. Do: draw it
8. Assert: it is drawn
9. Advance the simulated clock 1000 ms
10. Assert: no script of the reply ran, nothing remote was loaded, and no live element of it can load or run
11. Assert: no live svg keeps a remote url() or @import

### RD-13 B3 huge input: a compressed draw.io page that inflates past the limit and an Excalidraw scene past the drawing budget show their source with a reason; the page stays responsive

- Stories: US-202 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: add a deflate bomb page and a two-million-line text
3. Assert: both boxes show "too large to draw" and their source

### RD-14 B3 math: $, $$ and ```math are drawn as MathML; money, code and escaped dollars are not; bad TeX shows its source; \href and macro bombs do nothing

- Stories: US-203 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: watch for scripts and remote requests
3. Do: add the assistant record rd14
4. Do: add the assistant record rd14n
5. Do: add the assistant record rd14h
6. Assert: every box of the reply finished: drawn, or showing its source
7. Assert: four formulas drawn: two inline, one display, one in the box
8. Assert: the negatives stay text: no formula, the dollars as written
9. Assert: no link from a formula, errors keep the source, the huge rule is capped, the page answers
10. Assert: no script of the reply ran, nothing remote was loaded, and no live element of it can load or run

### RD-15 B3 ANSI: terminal colours in output and ansi fences; bold is a bright colour, never weight; every colour reads at 4.5:1 on every code theme

- Stories: US-204 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: add the assistant record rd15
3. Assert: spans carry the colours, one mark stands for the cursor codes, nothing is bold
4. Assert: all 16 colours of every theme variant are at least 4.5:1 on that theme's code background; inline code too on the app surfaces

### RD-16 B3 colours of the three looks: inline code, path and web link read at 4.5:1 on the chat and bubble surfaces, light and dark

- Stories: US-199 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone:dark
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Assert: the three tokens pass on the page background and the second surface

### RD-17 B3 alert blocks show an icon and a word; a marker alone, escaped or later in the quote stays a quote; very deep quoting does not break the chat

- Stories: US-204 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: add the assistant record rd17
3. Do: add the assistant record rd17n
4. Assert: five alerts with their word, each a note landmark
5. Assert: no alert from the negatives, four plain quotes
6. Do: add 20,000 nested quote marks and 20,000 unclosed math openers
7. Assert: the reply is drawn, quoting stops at 32 levels, the reply is paged

### RD-18 B3 the user's own message: lines that start with ">" are quote blocks without blank lines around them; Copy keeps ">"; quoting leaves no blank line

- Stories: US-204 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: add the user record rd18
3. Assert: two quote blocks (one nested), the answer between them, no empty line
4. Assert: the message keeps its ">" lines; quoting text adds the marks and one line break, no blank line

### RD-20 B3 hostile input, 200 KB each: the Markdown parser, quotes, alerts, math and code highlighting stay linear

- Stories: US-200 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: time the renderers on 200 KB hostile inputs: emphasis, brackets, links, backticks, autolinkParens, hardBreak, heading, tableRule, fence, list, mathDollar, mathBlocks, mathBrackets, quotes, alerts, userQuotes, html, shell
3. Assert: each is answered within 2000 ms

### RD-21 B3 hostile input, 200 KB each: terminal colours, path detection, CSV, TSV, formulas, draw.io, Excalidraw, SVG, the SVG cleaner and the Mermaid checks stay linear

- Stories: US-201, US-202 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: time the renderers on 200 KB hostile inputs: ansi, ansiOpen, paths, pathsDeep, pathsDistinct, csv, csvWide, tsv, formula, braces, drawioLabel, drawioBroken, excalidraw, svg, cleanCss, cleanImport, mermaid
3. Assert: each is answered within 2000 ms

### RD-22 B3 trailing punctuation: 200,000 closing brackets after an address are trimmed in under 50 ms; balanced brackets stay, extra ones go (true and false)

- Stories: US-199 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Assert: the link finder and the parser answer in under 50 ms each and end the address before the brackets
3. Assert: balanced brackets belong to the address, unbalanced ones and punctuation do not
4. Assert: a table rule, a heading with closing marks and a hard break still parse (negatives of the new rules)

### RD-23 B3 hostile input, 64,000 repeats: unclosed brackets, images, emphasis, link targets and the two digest patterns are parsed within 150 ms each

- Stories: US-200 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Assert: each parse is linear, and real links, emphasis and code spans still parse (true and false)

### RD-24 B3 hostile replies of up to 64,000 characters: matrices, macros, formulas, digest lines, hidden characters, mentions, diffs, task lists, pictures, a long code line and quotes are on screen within 0.6 s as one page

- Stories: US-200, US-203 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: draw each hostile record alone in the chat: matrix, macros, formulas, longFormula, numberedFence, openFence, hidden
3. Assert: each is on screen within 600 ms and as at most 10,000 elements
4. Do: draw each hostile record alone in the chat: mentions, diff, tasks, pictures, codeLine, quotes
5. Assert: each is on screen within 600 ms and as at most 10,000 elements

### RD-25 B3 paging keeps everything: numbered lists, long paragraphs, alerts, headings, wide tables, digest cards, mentions and code lines show all their content, page by page or as source (limit, limit + 1)

- Stories: US-200, US-201 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: 200 paragraphs
3. Assert: 200 blocks are one page
4. Do: 201 paragraphs
5. Assert: the 201st waits behind "Show all"
6. Do: a list of 3,000 numbered items
7. Do: press "Show more" until nothing is left
8. Assert: every item is there once, with its own number
9. Do: an alert of 3,000 paragraphs, one paragraph of 9,000 words and a heading of 2,000 links
10. Do: press "Show more" until nothing is left
11. Assert: one alert title, one heading, and no word or link lost
12. Do: a table of 1,000 columns over 200 short rows
13. Do: press "Show more" until nothing is left
14. Assert: all 1,000 columns and 200 rows are a table
15. Do: a table of 1,000 columns over 2,000 short rows
16. Do: press "Show more" until nothing is left
17. Assert: past a million positions the table shows its source, with every row
18. Do: a digest of 300 questions, the first with 100 answers
19. Assert: the card starts with 20 rows and 20 answers
20. Do: press "Show more" until nothing is left
21. Assert: every question and every answer can be reached
22. Do: a message naming 1,000 files
23. Assert: 200 are chips, the rest stay as text
24. Do: one code line of 30,000 characters
25. Assert: the whole line is there as plain text

### RD-26 B3 formula budget: 2,000 table cells, 8,000 characters and ordinary macros are typeset; a row past 2,000 cells, 8,001 characters and a macro that runs away show their source (TP and TN, limit and limit + 1)

- Stories: US-203 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: typeset the limits and ordinary formulas
3. Assert: each is typeset or refused as expected, within the time
4. Do: add the assistant record rd26
5. Assert: a refused formula shows its source and says why

### RD-27 B3 formula budget, evasions: padded rows hidden behind groups, comments and brackets, CD diagrams, and commands or macros that copy their argument are stopped where they are produced (TN)

- Stories: US-203 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: typeset every evasion
3. Assert: each is typeset or refused as expected, within the time
4. Do: draw each hostile record alone in the chat: nestedRows, leftRows, macroCopies, doubling
5. Assert: each is on screen within 600 ms and as at most 10,000 elements

### RD-31 B3 the three bypasses of a source scan (a bracket after \quad, CD arrows, \cancelto three times over) draw as source, in time

- Stories: US-203 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: draw each hostile record alone in the chat: quadBracket, cdArrows, tripled
3. Assert: each is on screen within 600 ms and as at most 10,000 elements
4. Assert: each shows its source, not a formula

### RD-32 B3 one budget for the formulas of one page: many that are each allowed stop together, the later ones as source (limit)

- Stories: US-203 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: forty formulas of 243 fractions each
3. Assert: some are typeset, the rest show their source, and the page stays within one budget
4. Do: the same formulas, each between two digest blocks that cannot be read
5. Assert: the segments of one reply share the budget

### RD-33 B3 nesting fuzz (seeded, 300 formulas of random groups, environments, copying commands and macros): each is typeset or refused within 0.7 s and 30,000 elements

- Stories: US-203 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: draw 300 random formulas
3. Assert: none froze or ran past the budget, and both outcomes occurred

### RD-28 B3 tables with formulas in their cells: the page weighs them, and header and rows share one budget, past which cells show their source

- Stories: US-200, US-201 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: draw each hostile record alone in the chat: tableFormulas
3. Assert: each is on screen within 600 ms and as at most 10,000 elements
4. Assert: one page holds at most one budget of formulas, and more follow on request
5. Do: a table whose header spends the budget
6. Assert: the body cell after it shows its source

### RD-29 B3 a long code block, DEC-191: 30,000 lines are drawn within 250 ms as pieces of their own; colouring the ones that come into view leaves the earlier lines alone, and every line is there

- Stories: US-198, US-200 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: 30,000 code lines, timed
3. Assert: in time, in pieces, whole
4. Do: scroll to the end
5. Assert: the last piece is coloured, the first line is the same element, few pieces were touched

### RD-19 B3 safety net: the page policy blocks a remote image, style, request and an inline event handler even when markup reaches the page; a data: picture still loads (negative)

- Stories: US-202 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Do: watch for scripts and remote requests
3. Do: put hostile markup straight into the page
4. Assert: nothing ran; the image, the style sheet and the request were refused; the data: picture loaded

### SQ-01 While the turn works Send goes out at once (one bubble, nothing held, same turn); Queue holds and sends nothing

- Stories: US-194, US-195 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the send-queue probe
3. Type "steer now" into field "field:Message"
4. Tap "Send"
5. Advance the simulated clock 900 ms
6. Assert: one sent bubble, nothing held, the turn still works, the box is empty
7. Type "hold this" into field "field:Message"
8. Tap "Queue message"
9. Assert: held, not sent

### SQ-02 DEC-64: hardware Enter sends at once while working and never queues; Shift+Enter is a newline; the on-screen keyboard Enter sends nothing

- Stories: US-194, US-195 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the send-queue probe
3. Type "soft enter" into field "field:Message"
4. Press key Enter
5. Advance the simulated clock 500 ms
6. Assert: without a hardware keyboard Enter sends and holds nothing
7. Panel toggle "Hardware keyboard attached" = true
8. Type "two lines" into field "field:Message"
9. Press key Shift+Enter
10. Advance the simulated clock 500 ms
11. Assert: Shift+Enter sent nothing
12. Type "hw enter" into field "field:Message"
13. Press key Enter
14. Press key Enter
15. Advance the simulated clock 900 ms
16. Assert: two presses of Enter send one bubble and queue nothing

### SQ-03 Held messages are the last blocks of the transcript (not in the dock), oldest first, numbered for a screen reader; more than 6 lines fold, 6 do not

- Stories: US-194, US-195 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the send-queue probe
3. Type "1
2
3
4
5
6" into field "field:Message"
4. Tap "Queue message"
5. Type "1
2
3
4
5
6
7" into field "field:Message"
6. Tap "Queue message"
7. Advance the simulated clock 300 ms
8. Assert: in the scroller after the transcript, none in the dock
9. Assert: numbered 1 of 2 and 2 of 2
10. Assert: only the 7-line one offers Show more
11. Tap "Show more"
12. Assert: unfolded, the button reads Show less

### SQ-04 The queue sends by itself, one per turn: the block becomes the bubble without a fade, leaves the queue, and the next one waits for the next turn

- Stories: US-194, US-195 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the send-queue probe
3. Type "first held" into field "field:Message"
4. Tap "Queue message"
5. Type "second held" into field "field:Message"
6. Tap "Queue message"
7. Advance the simulated clock 2000 ms
8. Assert: nothing leaves while the turn works
9. Do: the turn ends
10. Advance the simulated clock 700 ms
11. Assert: the head is one bubble without a fade, the second is still held
12. Advance the simulated clock 12000 ms
13. Advance the simulated clock 1500 ms
14. Assert: after that turn the second went once and the queue is empty

### SQ-05 Edit queued message: empty text cannot be saved, Cancel keeps the old text, Save replaces it; Remove drops it

- Stories: US-194, US-195 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the send-queue probe
3. Type "draft one" into field "field:Message"
4. Tap "Queue message"
5. Tap "Edit queued message"
6. Expect visible: "Edit queued message"
7. Do: type in the edit dialog
8. Assert: Save is disabled for blank text
9. Do: type in the edit dialog
10. Tap "Cancel"
11. Assert: Cancel kept the text
12. Tap "Edit queued message"
13. Do: type in the edit dialog
14. Tap "Save"
15. Assert: saved
16. Tap "Remove queued message"
17. Assert: gone, never sent

### SQ-06 A message sent while its edit dialog is open says so, cannot be saved and stays copyable

- Stories: US-194, US-195 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the send-queue probe
3. Type "goes first" into field "field:Message"
4. Tap "Queue message"
5. Tap "Edit queued message"
6. Do: the turn ends
7. Advance the simulated clock 700 ms
8. Expect visible: "This message was already sent."
9. Assert: the text is there, read-only, no Save

### SQ-07 A card waits: Send is replaced by Queue, Enter holds, nothing is written; only Send now is off ("Answer the card first."), Edit and Remove work; answered, the edited text goes once

- Stories: US-194, US-195 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the send-queue probe
3. Do: a card waits
4. Panel toggle "Hardware keyboard attached" = true
5. Type "after the card" into field "field:Message"
6. Assert: no Send, a Queue button
7. Press key Enter
8. Expect visible: "Answer the card first."
9. Advance the simulated clock 2000 ms
10. Assert: held and not written; Send now off, Edit and Remove on
11. Tap "Edit queued message"
12. Do: type in the edit dialog
13. Tap "Save"
14. Type "to be removed" into field "field:Message"
15. Tap "Queue message"
16. Tap "Remove queued message: to be removed"
17. Assert: edited and removed while the card waits
18. Do: the turn ends
19. Advance the simulated clock 700 ms
20. Assert: sent once

### SQ-08 Offline the block reads "Will send when connected"; Send now is off, Edit and Remove work; back online with the turn over it goes once

- Stories: US-194, US-195 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the send-queue probe
3. Type "offline one" into field "field:Message"
4. Tap "Queue message"
5. Do: go offline
6. Advance the simulated clock 300 ms
7. Do: the turn ends
8. Advance the simulated clock 2000 ms
9. Expect visible: "Will send when connected"
10. Assert: still held, Send now off, Edit on
11. Do: back online
12. Advance the simulated clock 900 ms
13. Assert: sent once

### SQ-09 A starting session holds the message and sends it once when started; a compacting one holds it and releases it when compaction stops

- Stories: US-194, US-195 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the send-queue probe
3. Do: the turn ends
4. Do: the session is starting
5. Type "early words" into field "field:Message"
6. Tap "Queue message"
7. Advance the simulated clock 1500 ms
8. Expect visible: "Starting the session..."
9. Assert: held while starting
10. Do: started
11. Advance the simulated clock 900 ms
12. Assert: sent once
13. Advance the simulated clock 12000 ms
14. Do: compact
15. Advance the simulated clock 600 ms
16. Type "after compaction" into field "field:Message"
17. Tap "Queue message"
18. Expect visible: "Compacting the conversation."
19. Do: compaction stops without finishing
20. Advance the simulated clock 900 ms
21. Assert: released once

### SQ-10 The Queue button stays in the footer (never behind the ⋮) and the footer does not overflow; with an empty box there is Stop only

- Stories: US-194, US-195 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the send-queue probe
3. Assert: empty box while working: Stop, no Send, no Queue
4. Type "text" into field "field:Message"
5. Advance the simulated clock 100 ms
6. Assert: Stop, Queue and Send fit

### SQ-11 A compaction that ends normally releases the queue once

- Stories: US-194, US-195 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the send-queue probe
3. Do: the turn ends
4. Do: compact
5. Advance the simulated clock 600 ms
6. Type "held over compaction" into field "field:Message"
7. Tap "Queue message"
8. Assert: held while compacting
9. Advance the simulated clock 6000 ms
10. Assert: sent once, queue empty

### SQ-12 Long held messages: the snap to the end counts "Show more", so the last one is whole above the composer

- Stories: US-194, US-195 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-portrait
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the send-queue probe
3. Type "1
2
3
4
5
6
7" into field "field:Message"
4. Tap "Queue message"
5. Type "1
2
3
4
5
6
7
8" into field "field:Message"
6. Tap "Queue message"
7. Type "1
2
3
4
5
6
7
8
9" into field "field:Message"
8. Tap "Queue message"
9. Advance the simulated clock 500 ms
10. Assert: at the end, the last block above the dock

### SQ-13 With a draft in a working turn the footer never overflows, at 100 % and 200 % font: the agents sentence shortens first

- Stories: US-194, US-195 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, fold-book, tablet-landscape, split
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the send-queue probe
3. Type "draft" into field "field:Message"
4. Advance the simulated clock 300 ms
5. Assert: no overflow at 100 %
6. Do: 200 % font
7. Advance the simulated clock 500 ms
8. Assert: no overflow at 200 %

### SQ-14 A starting session holds a shell command too, and a digest tap would be held

- Stories: US-194, US-195 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the send-queue probe
3. Do: the turn ends
4. Do: the session is starting
5. Panel toggle "Hardware keyboard attached" = true
6. Type "!" into field "field:Message"
7. Type "ls" into field "field:Message"
8. Press key Enter
9. Advance the simulated clock 1500 ms
10. Assert: the command is held and did not run
11. Assert: the digest gate queues
12. Do: started
13. Advance the simulated clock 900 ms
14. Assert: ran once

### SQ-15 Held messages go out while another screen is shown

- Stories: US-194, US-195 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: install the send-queue probe
3. Type "sent while away" into field "field:Message"
4. Tap "Queue message"
5. Open route #/inbox (deep link, same as a notification or shortcut)
6. Advance the simulated clock 300 ms
7. Do: the turn ends
8. Advance the simulated clock 900 ms
9. Assert: sent once without returning to the chat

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
25. Do: type one byte above the old cap
26. Assert: DEC-150: no limit: one byte above the old 102,400 cap, Send stays on and no limit message shows
27. Do: back to the old cap
28. Assert: Send is on at exactly the old cap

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

### ST-1 DEC-165: all 36 cells of the matrix (6 places and forks x 6 states) have their name, their status colour and a text label naming state, place and fork; running is one arc for every place (TP); light and dark

- Stories: US-195 | Screens: SC-09 | Owner: b03-inbox | Presets: phone, phone:dark
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Do: install the colour probe
3. Do: draw every cell of the matrix in the pane
4. Assert: every cell has the matrix name and 31 names differ (one arc for running)
5. Assert: each cell is painted with the token of its status, and the six tokens are the matrix values of this theme
6. Assert: every cell has role img and a label with the state word, the place and "forked" only for a fork
7. Assert: the running cells all draw the same arc, whatever the place and the fork

### ST-2 DEC-165: the shapes are the matrix shapes: disc, ring with its lower left half, hollow ring; a fork has a diagonal gap or two breaks (hit-tested on the SVG, TP and TN points)

- Stories: US-195 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Do: draw every cell of the matrix in the pane
3. Assert: each shape fills and strokes the right points and leaves the others empty

### ST-3 DEC-165: every status colour is at least 3:1 against every surface it sits on, light and dark, and none is blue (TP); the oracle fails on a yellow on white and reads a blue as blue (TN)

- Stories: US-195 | Screens: SC-09 | Owner: b03-inbox | Presets: phone, phone:dark
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Do: install the colour probe
3. Assert: six colours against background, sidebar, surface, raised surface and the selected row tint: 3:1 at least, the two text colours 4.5:1
4. Assert: every drawn icon is at least 3:1 against what is really behind it
5. Assert: no status colour is blue (hue 190 to 260): needs input is yellow
6. Assert: negative control: yellow on white is under 3:1 and the old working blue reads as blue

### ST-4 DEC-165: the seeded sessions draw their cell in the list: place against the current project (root, inside, outside and a parent folder), a fork, a rewound original, an archived one and a waiting archived one

- Stories: US-195 | Screens: SC-09 | Owner: b03-inbox | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "Archived"
3. Assert: each row has the expected icon and its accessible name carries what the icon says
4. Assert: a chat panel session shows what its process does and says both, and no icon or name reads null or undefined (TN)
5. Do: archive the waiting session
6. Assert: its icon turns archived grey, its name still says Needs you, and it stays listed under Needs you

### ST-5 DEC-165: the status rules exactly: idle, running, needs you, done, stopped, archived; fork and place boundaries (TP and TN)

- Stories: US-195 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Assert: statusOf, isForked and locationOf over a truth table

### ST-6 DEC-165: the same icon in every place a session status appears: header, Agents panel (main row and agents), Needs you section, waiting card; the arc stands still under reduced motion (TP) and turns otherwise (TN)

- Stories: US-195 | Screens: SC-15, SC-85, SC-09 | Owner: b09-chat-screen | Presets: tablet-landscape
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Do: install the colour probe
3. Assert: header icon, Needs you section icon and the waiting card icon are the needs-you yellow
4. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
5. Assert: the header arc turns
6. Tap "/\d+ agents?, \d+ running/"
7. Assert: the main row carries the session icon and every agent dot is a status icon with its own word
8. Press key Escape
9. Do: reduced motion on
10. Assert: the arc stands still

### ST-7 DEC-165: an agent dot draws the place and fork of its session and carries the full name (status, the agent word, place, forked) (TP)

- Stories: US-195 | Screens: SC-85 | Owner: proto-shell (no builder assigned) | Presets: tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: the session is a fork outside the current project
3. Tap "/\d+ agents?, \d+ running/"
4. Assert: every agent dot is outside and forked, and its name says so

### ST-8 DEC-165: with no current project the project screen draws the same outside shape as the list and the header, not a root one (TN)

- Stories: US-195 | Screens: SC-11, SC-09 | Owner: b04-projects | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Do: the computer has no current project
3. Open route #/project/p-atlas-api (deep link, same as a notification or shortcut)
4. Assert: the project screen row is outside

### HD-1 DEC-166: the line under the title has folder, "wtree", branch, the diff and the pull request in this order, each with a text name; Details lists worktree, branch and pull request (TP)

- Stories: US-196 | Screens: SC-15 | Owner: b09-chat-screen | Presets: tablet-landscape
1. Open route #/session/{Split auth module}/chat (deep link, same as a notification or shortcut)
2. Do: the session edits one file
3. Advance the simulated clock 300 ms
4. Assert: five tags in order with their names
5. Expect visible: "split-auth"
6. Expect visible: "wtree"
7. Expect visible: "feat/split-auth"
8. Expect visible: "#51"
9. Assert: the diff opens Changes
10. Advance the simulated clock 400 ms
11. Expect visible: "Session edits"
12. Tap "More actions"
13. Tap "Details"
14. Expect visible: "Worktree"
15. Expect visible: "Pull request"
16. Expect visible: "#51 · draft"

### HD-2 DEC-166: each of the seven pull request statuses has its own glyph, colour token and words, 3:1 against the bar, light and dark (TP); an unknown status or a bad number draws no tag (TN)

- Stories: US-196 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone:dark
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Do: install the colour probe
3. Assert: seven statuses: seven glyphs, the token colour, the words, contrast
4. Assert: the folder, worktree and branch glyph colours are 3:1 too
5. Assert: an unknown status, a zero, a text number and no pull request draw no tag and no "null"

### HD-3 DEC-166 negative: a folder that is not a repository, or has no known branch, shows the folder and the diff only, even with a pull request on record (TN); branch names with hidden characters are made visible

- Stories: US-196 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
2. Do: not a repository
3. Assert: folder only, besides the diff
4. Do: a repository with no branch
5. Assert: still the folder only
6. Do: a branch with a bidi override
7. Assert: the override is visible text

### HD-4 DEC-166: the narrow line drops the pull request first, then "wtree", then the branch keeps its glyph; the folder is cut and the diff always stays; the bar stays 48 dp (TP and TN)

- Stories: US-196 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone-land
1. Open route #/session/{Split auth module}/chat (deep link, same as a notification or shortcut)
2. Do: the session edits one file
3. Advance the simulated clock 300 ms
4. Assert: from 460 px down to 90 px: a monotonic drop order and the diff in every state
5. Assert: the line fits the bar, the diff is inside it and the bar is not taller

### HD-7 DEC-166: the hit area of the diff is not overflow: at 130 % text a line that fits keeps every tag (TP); narrowing still drops them (TN)

- Stories: US-196 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Switch font scale to 1.3
2. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
3. Advance the simulated clock 300 ms
4. Assert: folder, branch and diff fit, so the branch keeps its name
5. Assert: a line too narrow for them still gives up the branch name

### HD-5 DEC-166: the right group sits in the bar and its ⋮ menu (Decisions, Bookmarks, Approval history, New session here) within the icon budget; no context figure in the header (TN)

- Stories: US-196 | Screens: SC-15, SC-102, SC-14 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: two icon buttons on compact, four from 600 dp (Chat history, US-214), no pill among them and no percent in the bar
3. Tap "More actions"
4. Expect visible: "Decisions"
5. Expect visible: "Bookmarks"
6. Expect visible: "Approval history"
7. Expect visible: "New session here"
8. Tap "Decisions"
9. Expect visible: "No decisions yet"
10. Press key Escape
11. Tap "More actions"
12. Tap "New session here"
13. Assert: the new session screen opens for this project

### HD-6 DEC-166: at 200 % text the line is hidden like the subtitle; the Changes row carries the counts and Details the branch (TP); the terminal view draws the diff as text, not a button (icon budget)

- Stories: US-196 | Screens: SC-15, SC-16 | Owner: b09-chat-screen | Presets: phone:fs2
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Assert: the line is not shown
3. Tap "More actions"
4. Expect visible: "Changes +1 −1"
5. Tap "Details"
6. Expect visible: "Branch"
7. Expect visible: "main"
8. Press key Escape
9. Switch layout preset to Phone compact 360x800
10. Open route #/session/{Fix flaky login test}/terminal (deep link, same as a notification or shortcut)
11. Advance the simulated clock 1500 ms
12. Assert: the diff is text in the terminal view, with its words for a screen reader

### CR-1 DEC-167, DEC-190: the pie at 0, 1, 79, 80, 94, 95 and 100 %: shown at every level, wedge 4 to 96 % between empty and full, purple at every level with the fullness in its name from 80 and from 95, 2 px ring, wedge at 40 %, 3:1 against the composer; light and dark (TP, TN)

- Stories: US-197 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone, phone:dark
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Do: install the colour probe
3. Assert: the boundary table
4. Assert: between the whole percents the wedge still tells empty and full apart

### C-024-T1 Decision cards: the Deny / Allow once and Keep planning / Approve pairs have the same height and at least a 48 dp touch target, on the card screens and in the chat

- Stories: US-035, US-036 | Screens: SC-24, SC-27 | Owner: b08-cards | Presets: phone, fold-book, tablet-landscape
1. Do: define the measurer: visual size and hit area (the ::after extension) of every decision button on screen
2. Do: open the permission card (SC-24)
3. Advance the simulated clock 800 ms
4. Assert: SC-24: a pair of two buttons, the same height (each as wide as its own label, DEC-163), each with a 48 dp or larger hit area and a visual height of at least 30 dp
5. Do: open the plan review card (SC-27)
6. Advance the simulated clock 800 ms
7. Assert: SC-27: a pair of two buttons, the same height (each as wide as its own label, DEC-163), each with a 48 dp or larger hit area and a visual height of at least 30 dp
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

### X-T2b T2 Context ring: a session at 88 % and one at 96 % name their share and say how full that is

- Stories: US-023, US-145 | Screens: SC-88 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/session/{Workspace-wide lint}/chat (deep link, same as a notification or shortcut)
2. Assert: ring for 88 % exists
3. Open route #/session/{Add rate limiter}/chat (deep link, same as a notification or shortcut)
4. Assert: ring for 96 % exists

### X-T3 T3 Compacting (idle session): working line verb, then a divider "Compacted · N% of 1M context · HH:MM" with the tokens under it, ring drops

- Stories: US-024, US-023, US-145 | Screens: SC-88, SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Update README badges}/chat (deep link, same as a notification or shortcut)
2. Tap "Context 31"
3. Tap "Compact now"
4. Expect visible: "Compacting conversation"
5. Advance the simulated clock 8000 ms
6. Scroll the transcript or list until visible: "/Compacted . \d+% of 1M context/"
7. Tap "/Compacted . \d+%/"
8. Expect visible: "→"
9. Assert: the ring now reads a lower share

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

### PC-12 DEC-191: a diagram is never refused for its size: 600 links and 60,000 characters (past Mermaid's own limits of 500 and 50,000) ask for a tap and then draw (TP); a small one draws without a tap, and a broken one says why (TN)

- Stories: US-154 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: mount two large diagrams, a broken one and a small one
3. Assert: 600 links and the long text ask first, the small one is drawn, the broken one is an error
4. Do: press Show preview where it is asked
5. Assert: both are drawn

### PC-28 DEC-191: only a small, plain diagram of a measured kind draws without a tap: an ordinary one of each of the 13 kinds, and one at each limit, draw within 2.5 s (TN); one past a limit, with settings, data or a text size of its own, or of any other kind asks (TP); a source of no known kind is an error

- Stories: US-154 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: check each of them, and draw what needs no tap
3. Assert: each is what it should be, and nothing that needs no tap takes 2.5 s
4. Do: a sequence past the limit in a chat
5. Expect visible: "Large diagram (52 lines)"
6. Tap "Show preview"
7. Assert: after the tap it draws, named by its kind
8. Do: a packet diagram
9. Expect visible: "does not say how large it is"
10. Tap "Show preview"
11. Assert: it draws too

### PC-31 DEC-191: a YAML alias in a diagram is refused where Mermaid reads it, in the front matter and in `@{...}` data, however the source hides it: after the tap the error and the source show within 1 s, where 25 aliases of aliases froze the page (TP); the source is never rewritten, so an anchor, an "&" and a "*" stay what they are (TN)

- Stories: US-154 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: draw them as after a tap
3. Assert: each is refused at once, and nothing else changed
4. Do: one of them in a chat
5. Expect visible: "has settings, data or text sizes of its own"
6. Tap "Show preview"
7. Assert: the error is one line, and the source is shown as it was written

### PC-35 DEC-191: a formula (four "$", also when a removed tag joins them) and a dash that is not a whole number of 1 or more wait for a tap (TP); three "$" and whole dashes draw (TN)

- Stories: US-154 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: check formulas and dashes, and draw what needs no tap
3. Assert: each is what it should be
4. Do: a whole and a tiny dash in a chat
5. Assert: the whole one is drawn, the tiny one waits

### PD-12 US-154: a diagram of any kind with more than 400 words waits for a tap, whether spaces or punctuation separate them (TP); 400 words of it draw (TN)

- Stories: US-154 | Screens: SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Do: check each kind at 400 and 401 words
3. Assert: only the ones past the limit wait

### RD-30 B3 file viewer: hostile Markdown is drawn and the file type is read within 500 ms each; links, code spans, emphasis, headings and ragged tables still read as written (TP and TN)

- Stories: none | Screens: SC-31 | Owner: b14-preview | Presets: phone
1. Open route #/session/s01/chat (deep link, same as a notification or shortcut)
2. Assert: each pattern is linear
3. Assert: the same text still reads the same way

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

### F-062-M3 Mermaid asks before a long drawing: more than 50 lines, or a source that took more than 500 ms before, shows "Show preview" and draws nothing until it is pressed; 50 lines are not gated

- Stories: US-062 | Screens: SC-31 | Owner: b14-preview | Presets: phone
1. Do: mount a 51-line, a 50-line and a known-slow block
2. Assert: 51 lines and the slow source are gated with a Show preview button and no svg; the 50-line block is not gated (boundary)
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
12. Do: note the light fill of a node, then switch the app to dark
13. Assert: the preview was drawn again for dark: the node boxes are no longer the light fill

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
3. Tap "Change directory"
4. Expect visible: "Change directory"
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
3. Tap "Restart"
4. Expect visible: "Restarted on version 2.4.1"

### P-cmd-remove familiar.remove: Remove from Background with a Restore snackbar

- Stories: US-097 | Screens: SC-55 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Bump dependencies"
3. Tap "Dismiss background"
4. Expect visible: "Removed "Bump dependencies""
5. Expect visible: "Restore"
6. Tap "Restore"
7. Expect visible: "Bump dependencies"

### P-cmd-remove-disabled familiar.remove: disabled with a reason for working and worktree sessions

- Stories: US-097 | Screens: SC-19, SC-55 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Assert: Dismiss background is disabled for a working session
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
3. Tap "Delete session"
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
3. Tap "Delete session"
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
3. Tap "Copy session ID"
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
3. Tap "Copy directory"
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

### P-cmd-search-limit familiar.search: no length limit (DEC-150), a 300-character query is kept whole

- Stories: US-095 | Screens: SC-51 | Owner: b05-background | Presets: phone
1. Open route #/search (deep link, same as a notification or shortcut)
2. Type "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx" into field "Search"
3. Assert: field holds all 300 characters (TP) and none is cut at 256 (TN)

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
3. Tap "Dismiss all background"
4. Expect visible: "Restore"

### P-cmd-group-removeArchived familiar.group.removeArchived: Remove all from Archived

- Stories: US-094 | Screens: SC-59, SC-55 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Tap "More actions for Archived"
3. Tap "Dismiss all archived"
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
3. Tap "Change directory of all"
4. Expect visible: "Change directory"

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

### P-model-states Eight states and the status icon matrix from Fam.model.iconOf (familiar-vscode model.js)

- Stories: US-017 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Assert: STATES has 8 keys: panel, waiting, working, done, stopped, saved, interrupted, rewound
2. Assert: the icon says state (colour) and place (shape), not the process: a running one is the arc, the others are named by place and state
3. Assert: relation: inside, overlap (parent folder), outside

### P-colour-waiting Needs you is yellow (DEC-165, the familiar-vscode matrix, superseding the orange of DEC-77): the waiting icon uses the input token

- Stories: US-017 | Screens: SC-09 | Owner: b03-inbox | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Assert: Add rate limiter icon colour is yellow (hue 40..60)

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
3. Tap "Dismiss background"
4. Open route #/search?q=Bump (deep link, same as a notification or shortcut)
5. Tap "row:Bump dependencies"
6. Expect visible: "Removal cancelled: you used this session"

### P-beh-removeBoundary Remove from Background: Restore works at 59 s and is gone at 61 s

- Stories: US-097 | Screens: SC-55 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Bump dependencies"
3. Tap "Dismiss background"
4. Advance the simulated clock 59000 ms
5. Expect visible: "Restore"
6. Advance the simulated clock 2000 ms
7. Expect NOT visible: "Restore"
8. Expect NOT visible: "Bump dependencies"

### P-beh-move-workingRefused Move: a working session is refused, a VS Code session is refused

- Stories: US-099 | Screens: SC-20 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Assert: Change directory is disabled for a working session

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
5. Assert: a control named "Change directory" is visible
6. Assert: a control named "Rename session" is visible
7. Assert: a control named "Delete session" is visible
8. Assert: a control named "Copy title" is visible
9. Assert: a control named "Copy directory" is visible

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
5. Advance the simulated clock 100 ms
6. Tap "button:Approvals"
7. Expect visible: "Timed out. Answer it in the Terminal."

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
10. Tap "button:Approvals"
11. Expect visible: "Answered here"
12. Press key Escape
13. Advance the simulated clock 2000 ms
14. Expect visible: "Creating invoices_v2"
15. Advance the simulated clock 4000 ms
16. Assert: Migrate invoices table state is done
17. Panel > Interaction scripts > run IS-3-next
18. Expect visible: "Plan ready: 6 steps"
19. Tap "Open plan"
20. Type "Skip the docs step" into field "field:General note"
21. Tap "Send feedback"
22. Expect visible: "/Confirm it.s you/"
23. Tap "Fingerprint sensor"
24. Advance the simulated clock 700 ms
25. Advance the simulated clock 500 ms
26. Expect visible: "Feedback sent"
27. Advance the simulated clock 3000 ms
28. Expect visible: "Plan ready: 5 steps"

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
3. Tap "Change directory"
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
3. Assert: Change directory is offered but disabled for a session open in Visual Studio Code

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
3. Tap "Dismiss background"
4. Expect visible: "Removed "Bump dependencies""
5. Expect visible: "60 s"
6. Advance the simulated clock 1000 ms
7. Expect visible: "59 s"
8. Advance the simulated clock 29000 ms
9. Expect visible: "30 s"
10. Tap "Restore"
11. Expect visible: "Bump dependencies"
12. Long-press (right-click) "row:Bump dependencies"
13. Tap "Dismiss background"
14. Advance the simulated clock 60500 ms
15. Expect visible: "Removed"
16. Advance the simulated clock 4100 ms
17. Expect NOT visible: "Bump dependencies"

### IS-15 IS-15 Delete permanently with its plan and the refusal variant

- Stories: US-098, US-142 | Screens: IS-15, SC-56 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Sketch onboarding copy"
3. Tap "Delete session"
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
4. Expect visible: "Copy directory"
5. Expect visible: "Copy session ID"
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
9. Assert: a control named "Dismiss all archived" is visible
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

### S-cmd-isDisabled Dismiss background is disabled for a working session

- Stories: US-097 | Screens: SC-19 | Owner: b02-sess-actions | Presets: phone
1. Open route #/inbox (deep link, same as a notification or shortcut)
2. Long-press (right-click) "row:Fix flaky login test"
3. Assert: Dismiss background is disabled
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
2. Tap "/[0-9]+ agents?, [0-9]+ running/"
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
2. Tap "/[0-9]+ agents?, [0-9]+ running/"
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
2. Tap "/[0-9]+ agents?, [0-9]+ running/"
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

### RP-1 Settings entry, nothing recorded: public notice, optional note, confirmation before the page opens

- Stories: US-108, US-211 | Screens: SC-81, SC-39 | Owner: b16-settings | Presets: phone, tablet-landscape
1. Open route #/settings (deep link, same as a notification or shortcut)
2. Tap "Report a problem"
3. Expect visible: "Issues are public. Anyone can read what you submit."
4. Expect visible: "Nothing is sent from the app."
5. Expect visible: "No problem recorded yet. You can still describe one."
6. Assert: Open issue page is disabled
7. Do: tick "I checked the preview and the images"
8. Assert: Open issue page is enabled
9. Tap "Open issue page"
10. Expect visible: "Would open the browser"
11. Expect visible: "On the issue page"
12. Expect visible: "Text you add on the GitHub page is not hidden automatically."
13. Assert: the link is the fixed repository page with the fixed layout

### RP-2 A failed send: Report on the row preselects it; values are hidden as chips and the rest stays

- Stories: US-108, US-210, US-212 | Screens: SC-81, SC-15 | Owner: b09-chat-screen | Presets: phone, tablet-landscape
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-26
3. Advance the simulated clock 600 ms
4. Expect visible: "Not sent"
5. Tap "Report a problem"
6. Expect visible: "Send clicked while the session was working → The message was not delivered"
7. Type "Send failed twice on Studio desktop, version 2.5.3 at 12:04:59. ssh dev@studio.home.arpa /home/dev/work/atlas-web token=abc123" into field "field:What happened?"
8. Tap "/^Preview/" [only: !wide]
9. Assert: secrets, names, host and path are chips; version, time and words stay
10. Expect visible: "/items hidden: /"
11. Type "twice" into field "field:Text to hide"
12. Tap "Hide"
13. Assert: a text the user names is hidden too
14. Tap "Show the last hidden text again"
15. Assert: and comes back on request

### RP-3 Any change takes the confirmation back

- Stories: US-212 | Screens: SC-81 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-26
3. Advance the simulated clock 600 ms
4. Expect visible: "Not sent"
5. Tap "Report a problem"
6. Do: tick "I checked the preview and the images"
7. Assert: Open issue page is enabled
8. Type "it stalled" into field "field:What happened?"
9. Assert: Open issue page is disabled
10. Do: tick "I checked the preview and the images"
11. Assert: Open issue page is enabled
12. Do: choose None of these (radio covered by its row label)
13. Assert: Open issue page is disabled
14. Expect visible: "Feature"
15. Do: tick "I checked the preview and the images"
16. Assert: Open issue page is enabled
17. Tap "/^Preview/" [only: !wide]
18. Type "stalled" into field "field:Text to hide"
19. Tap "Hide"
20. Assert: Open issue page is disabled

### RP-4 A long note is never cut: the whole report goes to the clipboard and the link asks to paste it

- Stories: US-108 | Screens: SC-81 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Do: stub the clipboard
2. Open route #/settings (deep link, same as a notification or shortcut)
3. Tap "Report a problem"
4. Type "漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. 漢字 and words that go on. THE-LAST-WORDS" into field "field:What happened?"
5. Do: tick "I checked the preview and the images"
6. Tap "Open issue page"
7. Expect visible: "The report is too long for a link."
8. Assert: clipboard holds the whole report; the link holds only the summary and the paste request

### RP-5 Problem reports off: record deleted, nothing recorded, no entry anywhere; on starts empty

- Stories: US-211 | Screens: SC-39, SC-22, SC-65, SC-15 | Owner: b16-settings | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-26
3. Advance the simulated clock 600 ms
4. Expect visible: "Not sent"
5. Assert: a control named "Report a problem" is visible
6. Assert: one problem recorded
7. Open route #/settings/privacy (deep link, same as a notification or shortcut)
8. Do: toggle Problem reports
9. Assert: the record is deleted and stays deleted
10. Expect NOT visible: "Report a problem"
11. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
12. Expect visible: "Not sent"
13. Expect NOT visible: "Report"
14. Tap "Commands"
15. Expect NOT visible: "Report a problem"
16. Press key Escape
17. Open route #/settings (deep link, same as a notification or shortcut)
18. Expect NOT visible: "Report a problem"
19. Tap "About"
20. Tap "tab:Diagnostics"
21. Expect visible: "Export"
22. Expect NOT visible: "Report a problem"
23. Open route #/settings/privacy (deep link, same as a notification or shortcut)
24. Do: toggle Problem reports
25. Assert: on again with an empty record
26. Open route #/settings (deep link, same as a notification or shortcut)
27. Expect visible: "Report a problem"

### RP-6 A screenshot goes through the blackout editor, is re-encoded and is listed as not hidden automatically

- Stories: US-213 | Screens: SC-81 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/settings (deep link, same as a notification or shortcut)
2. Tap "Report a problem"
3. Expect visible: "Screenshots are not hidden automatically. Black out anything private."
4. Do: pick a picture file
5. Expect visible: "Black out"
6. Tap "Cancel"
7. Expect NOT visible: "screenshot-1.png"
8. Do: pick a picture file
9. Press key Enter
10. Press key Shift+ArrowRight
11. Tap "Done"
12. Expect visible: "screenshot-1.png"
13. Expect visible: "Check before attaching"
14. Do: read the attached picture
15. Assert: PNG without the metadata marker, the box burned into the pixels
16. Do: tick "I checked the preview and the images"
17. Assert: Open issue page is enabled
18. Tap "Remove screenshot-1.png"
19. Expect NOT visible: "screenshot-1.png"
20. Assert: Open issue page is disabled
21. Do: pick a broken file
22. Expect visible: "That file is not a picture Familiar can read."

### RP-7 Offline saves the report; no browser offers the link

- Stories: US-108 | Screens: SC-81, SC-79 | Owner: b14-preview | Presets: phone
1. Do: stub the clipboard
2. Do: go offline
3. Open route #/settings (deep link, same as a notification or shortcut)
4. Tap "Report a problem"
5. Expect visible: "You are offline. Save the report and open the issue page when you are back online."
6. Tap "Save report"
7. Expect visible: "Save to phone"
8. Assert: the picker names the report file
9. Press key Escape
10. Do: the browser is missing
11. Do: tick "I checked the preview and the images"
12. Tap "Open issue page"
13. Expect visible: "No browser found. Copy the link instead."
14. Tap "Copy link"
15. Assert: the copied link is the issue page

### RP-8 Start, transcript and card failures and a lost connection are recorded and offer Report

- Stories: US-210 | Screens: SC-14, SC-15, SC-81 | Owner: b09-chat-screen | Presets: phone
1. Do: force the error state
2. Open route #/project/p-atlas-web/new (deep link, same as a notification or shortcut)
3. Expect visible: "Could not start"
4. Tap "Report a problem"
5. Expect visible: "A new chat was started → The session did not start"
6. Press key Escape
7. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
8. Expect visible: "Could not read this session"
9. Tap "Report a problem"
10. Expect visible: "The transcript was read → It could not be shown"
11. Press key Escape
12. Do: back to normal
13. Do: lose the connection to the studio computer
14. Assert: the log holds codes only, newest first

### RP-9 A prompt never reaches the record or the report; a pasted chat line is hidden

- Stories: US-210, US-212 | Screens: SC-81, SC-15 | Owner: b09-chat-screen | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Type "CANARY-PROMPT rotate the billing keys of the Acme account" into field "field:Message"
3. Tap "/^Send/"
4. Advance the simulated clock 500 ms
5. Panel > Interaction scripts > run IS-26
6. Advance the simulated clock 600 ms
7. Open route #/settings (deep link, same as a notification or shortcut)
8. Tap "Report a problem"
9. Assert: neither the record nor the report holds it
10. Type "I sent:
CANARY-PROMPT rotate the billing keys of the Acme account
and it failed" into field "field:What happened?"
11. Tap "/^Preview/" [only: !wide]
12. Assert: the pasted line is a chip

### RP-10 Every layout: notice, note, preview and footer are reachable; two panes from 840 dp when flat

- Stories: US-108 | Screens: SC-81 | Owner: proto-shell (no builder assigned) | Presets: phone, fold-book, tablet-landscape, fold-tabletop
1. Open route #/settings (deep link, same as a notification or shortcut)
2. Tap "Report a problem"
3. Expect visible: "Issues are public"
4. Assert: a control named "Copy report" is visible
5. Assert: a control named "Open issue page" is visible
6. Assert: a control named "Add a screenshot" is visible
7. Assert: two panes exactly when the window is flat and 840 dp or wider

### RP-11 Keyboard: focus order follows the reading order, Escape closes and returns focus

- Stories: US-108 | Screens: SC-81 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/session/{Fix flaky login test}/chat (deep link, same as a notification or shortcut)
2. Panel > Interaction scripts > run IS-26
3. Advance the simulated clock 600 ms
4. Expect visible: "Not sent"
5. Tap "Report a problem"
6. Assert: order: problem, note, preview, attachments, confirmation, copy, open
7. Press key Escape
8. Expect NOT visible: "Issues are public"
9. Assert: focus is back on the row's Report

### RP-13 Typed words are never stored; after the page opens the form is gone and the words are forgotten; off applies at once

- Stories: US-211, US-212 | Screens: SC-81 | Owner: proto-shell (no builder assigned) | Presets: phone, tablet-landscape
1. Open route #/settings (deep link, same as a notification or shortcut)
2. Tap "Report a problem"
3. Type "password=CANARY-TYPED-NOTE and more words" into field "field:What happened?"
4. Tap "/^Preview/" [only: !wide]
5. Type "CANARY-TYPED-HIDE" into field "field:Text to hide"
6. Tap "Hide"
7. Assert: neither the note nor the hidden text is in the store
8. Press key Escape
9. Tap "Report a problem"
10. Assert: a closed sheet keeps the words in memory
11. Do: tick "I checked the preview and the images"
12. Tap "Open issue page"
13. Expect visible: "On the issue page"
14. Assert: a control named "Save diagnostics again" is visible
15. Expect NOT visible: "What happened? (optional)"
16. Expect NOT visible: "Copy report"
17. Assert: the words are forgotten
18. Tap "Close"
19. Tap "Report a problem"
20. Assert: a new report starts empty

### RP-12 A hostile 200,000 character note stays responsive and whole

- Stories: US-212 | Screens: SC-81 | Owner: proto-shell (no builder assigned) | Presets: phone
1. Open route #/settings (deep link, same as a notification or shortcut)
2. Tap "Report a problem"
3. Tap "/^Preview/" [only: !wide]
4. Do: type 200k characters and time the next preview
5. Assert: the preview repaints in under 3 s with the last words in it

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

### Y-008-1 Several addresses, no limit (DEC-150): the 6th and the 8th address can be added and Add another address stays offered

- Stories: US-008 | Screens: SC-02 | Owner: b19-onboard-a | Presets: phone
1. Open route #/onboarding/add (deep link, same as a notification or shortcut)
2. Tap "Add another address"
3. Tap "Add another address"
4. Tap "Add another address"
5. Tap "Add another address"
6. Assert: the 6th address can still be added (TN: no limit message, button enabled)
7. Tap "Add another address"
8. Tap "Add another address"
9. Tap "Add another address"
10. Assert: eight address fields exist (TP)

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

### Y-004-2 First-use fingerprint: dismissing it for a computer whose key is already trusted leaves the connection and starts no timer

- Stories: US-004 | Screens: SC-05 | Owner: b20-onboard-b | Presets: phone
1. Do: open the sheet for a trusted computer
2. Expect visible: "Check that this is your computer"
3. Tap "Cancel"
4. Advance the simulated clock 0 ms
5. Assert: still connected, no new timer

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

### Y-081-1 Diagnostics: redacted, Export through the picker, Report a problem

- Stories: US-081, US-108 | Screens: SC-65, SC-81, SC-79 | Owner: b16-settings | Presets: phone, tablet-landscape
1. Open route #/settings (deep link, same as a notification or shortcut)
2. Tap "About"
3. Tap "tab:Diagnostics"
4. Expect visible: "Export"
5. Tap "Export"
6. Expect visible: "/Save|Downloads/"
7. Press key Escape
8. Tap "Report a problem"
9. Expect visible: "Issues are public"
10. Expect visible: "What happened? (optional)"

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


## Latest results (merged 2026-12-24T15:29:48.131Z)

- Runs: 1378, pass 1378, fail 0. Stories all green: 197 of 197 with a run.
- Checks with no run in any report: 0 (listed as not run below).

| Check | Result | Presets run | First failure |
|---|---|---|---|
| AP-1 | pass | phone, tablet-landscape |  |
| AP-2 | pass | phone |  |
| AP-3 | pass | phone |  |
| AP-4 | pass | phone |  |
| AP-5 | pass | phone |  |
| AP-6 | pass | phone, tablet-landscape |  |
| AP-7 | pass | phone |  |
| AP-8 | pass | phone |  |
| AP-9 | pass | phone |  |
| AP-10 | pass | phone |  |
| AP-11 | pass | phone |  |
| AP-12 | pass | phone |  |
| AP-13 | pass | phone |  |
| AP-14 | pass | phone, tablet-landscape |  |
| AP-15 | pass | phone |  |
| AP-16 | pass | phone, tablet-landscape |  |
| AP-17 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| AP-18 | pass | phone, tablet-landscape |  |
| AP-19 | pass | phone |  |
| AP-20 | pass | phone, tablet-landscape |  |
| AP-21 | pass | phone |  |
| AP-22 | pass | phone |  |
| AP-23 | pass | phone |  |
| AP-24 | pass | phone |  |
| AP-25 | pass | phone |  |
| AP-26 | pass | phone |  |
| AP-27 | pass | phone |  |
| AP-28 | pass | phone |  |
| AP-30 | pass | phone |  |
| AP-31 | pass | phone |  |
| AP-32 | pass | phone |  |
| AP-33 | pass | phone |  |
| AP-29 | pass | phone |  |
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
| C-027-8 | pass | phone |  |
| C-027-3 | pass | phone |  |
| C-027-4 | pass | phone |  |
| C-027-5 | pass | phone |  |
| C-027-6 | pass | phone |  |
| C-027-7 | pass | phone, tablet-landscape |  |
| C-041-3 | pass | phone, tablet-landscape |  |
| C-041-4 | pass | phone, tablet-landscape |  |
| C-041-5 | pass | phone, tablet-landscape |  |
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
| C-103-2 | pass | phone |  |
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
| BC-CH1 | pass | phone, tablet-landscape |  |
| BC-CH2 | pass | phone |  |
| BC-CH3 | pass | phone |  |
| BC-CH4 | pass | phone, tablet-landscape |  |
| BC-RC1 | pass | phone, tablet-landscape |  |
| BC-RC2 | pass | phone |  |
| BC-RC3 | pass | phone, tablet-landscape |  |
| BC-RC4 | pass | phone |  |
| BC-RC5 | pass | phone |  |
| BC-SM1 | pass | phone, tablet-landscape |  |
| BC-SM2 | pass | phone, tablet-landscape |  |
| BC-SM3 | pass | phone |  |
| BC-SM4 | pass | phone |  |
| BC-CP1 | pass | phone, tablet-landscape |  |
| BC-CP3 | pass | phone, tablet-landscape |  |
| BC-CP2 | pass | phone, tablet-landscape |  |
| BC-FV1 | pass | phone, tablet-landscape |  |
| BC-TM1 | pass | phone |  |
| BC-CC1 | pass | phone, tablet-landscape |  |
| BC-CC2 | pass | phone |  |
| BC-LD1 | pass | phone |  |
| BC-LD2 | pass | phone |  |
| BC-CT1 | pass | phone, tablet-landscape |  |
| BC-CT2 | pass | phone |  |
| BC-CT3 | pass | phone, tablet-landscape |  |
| BC-ST1 | pass | phone |  |
| BC-ST2 | pass | phone |  |
| BC-DL1 | pass | phone, tablet-landscape |  |
| BC-DL3 | pass | phone, tablet-landscape |  |
| BC-DL4 | pass | phone |  |
| BC-DL2 | pass | phone |  |
| BC-ID1 | pass | phone, tablet-landscape |  |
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
| DG-1 | pass | phone, fold-book, tablet-landscape |  |
| DG-2 | pass | phone, fold-book, tablet-landscape |  |
| DG-3 | pass | phone |  |
| DG-19 | pass | phone |  |
| DG-4 | pass | phone, fold-book, tablet-landscape |  |
| DG-5 | pass | phone |  |
| DG-6 | pass | phone |  |
| DG-7 | pass | phone |  |
| DG-8 | pass | phone, fold-book, tablet-landscape |  |
| DG-9 | pass | phone |  |
| DG-10 | pass | phone |  |
| DG-11 | pass | phone |  |
| DG-12 | pass | phone |  |
| DG-23 | pass | phone |  |
| DG-24 | pass | phone |  |
| DG-14 | pass | phone |  |
| DG-15 | pass | phone |  |
| DG-16 | pass | phone |  |
| DG-17 | pass | phone |  |
| DG-18 | pass | phone, phone:fs2 |  |
| DG-20 | pass | phone, tablet-landscape, fold-book, fold-tabletop |  |
| DG-13 | pass | phone, fold-book, tablet-landscape, fold-tabletop, phone:fs2 |  |
| DG-22 | pass | phone |  |
| DG-21 | pass | phone |  |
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
| FL-1 | pass | phone, fold-book, tablet-landscape, fold-tabletop, phone:fs2 |  |
| FL-2 | pass | phone, fold-book, tablet-landscape, fold-tabletop, phone:fs2 |  |
| FL-3 | pass | phone, fold-book, tablet-landscape, fold-tabletop, phone:fs2 |  |
| FL-4 | pass | phone, fold-book, tablet-landscape, fold-tabletop, phone:fs2 |  |
| FL-5 | pass | phone, fold-book, tablet-landscape, fold-tabletop, phone:fs2 |  |
| FL-6 | pass | phone, phone:fs2 |  |
| FL-7 | pass | phone, fold-book, tablet-landscape, fold-tabletop, phone:fs2 |  |
| FL-8 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| FL-9 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| NL-02 | pass | phone, tablet-landscape |  |
| NL-03 | pass | phone, tablet-landscape |  |
| NL-06 | pass | phone, tablet-landscape |  |
| NL-08 | pass | phone |  |
| NL-12 | pass | phone, tablet-landscape |  |
| NL-13 | pass | phone, tablet-landscape |  |
| NL-14 | pass | phone, tablet-landscape |  |
| NL-15 | pass | phone |  |
| PA-01 | pass | phone, tablet-landscape |  |
| PA-02 | pass | phone, tablet-landscape |  |
| PA-03 | pass | phone, tablet-landscape |  |
| PA-04 | pass | phone, tablet-landscape |  |
| PA-05 | pass | phone, tablet-landscape |  |
| PA-06 | pass | phone, tablet-landscape |  |
| PA-07 | pass | phone, tablet-landscape |  |
| PA-08 | pass | phone, tablet-landscape |  |
| PA-09 | pass | phone, tablet-landscape |  |
| PA-10 | pass | phone, tablet-landscape |  |
| PA-11 | pass | phone, phone-land, tablet-landscape |  |
| PA-12 | pass | phone, tablet-landscape |  |
| PA-13 | pass | phone, tablet-landscape |  |
| PA-14 | pass | phone, tablet-landscape |  |
| PA-15 | pass | phone, tablet-landscape |  |
| PA-16 | pass | phone, tablet-landscape |  |
| PA-17 | pass | phone, tablet-landscape |  |
| PA-18 | pass | phone, tablet-landscape |  |
| PA-19 | pass | phone, tablet-landscape |  |
| PA-20 | pass | phone, tablet-landscape |  |
| PA-21 | pass | phone, tablet-landscape |  |
| PA-22 | pass | phone, tablet-landscape |  |
| PA-23 | pass | phone, tablet-landscape |  |
| PA-24 | pass | phone |  |
| PA-25 | pass | phone |  |
| PA-26 | pass | tablet-landscape |  |
| PA-27 | pass | tablet-landscape |  |
| PA-28 | pass | tablet-landscape |  |
| PA-29 | pass | phone |  |
| PA-30 | pass | tablet-landscape |  |
| PA-31 | pass | phone |  |
| PA-32 | pass | tablet-landscape |  |
| PA-33 | pass | phone, tablet-landscape |  |
| PA-34 | pass | tablet-landscape, desktop |  |
| PA-35 | pass | tablet-landscape, desktop |  |
| PA-36 | pass | tablet-landscape |  |
| PA-37 | pass | phone |  |
| PB-01 | pass | phone, tablet-landscape |  |
| PB-02 | pass | phone, tablet-landscape |  |
| PB-03 | pass | phone, tablet-landscape |  |
| PB-04 | pass | phone, tablet-landscape |  |
| PB-05 | pass | phone, tablet-landscape |  |
| PB-06 | pass | phone, tablet-landscape |  |
| PB-07 | pass | phone, tablet-landscape |  |
| PB-08 | pass | phone, tablet-landscape |  |
| PB-09 | pass | phone, tablet-landscape |  |
| PB-10 | pass | phone, tablet-landscape |  |
| PB-11 | pass | phone, tablet-landscape |  |
| PB-12 | pass | phone, tablet-landscape |  |
| PB-13 | pass | phone, tablet-landscape |  |
| PB-14 | pass | phone, tablet-landscape |  |
| PB-15 | pass | phone, tablet-landscape |  |
| PB-16 | pass | phone, tablet-landscape |  |
| PB-17 | pass | phone, tablet-landscape |  |
| PB-18 | pass | phone, tablet-landscape |  |
| PB-19 | pass | phone, fold-book, phone:fs2, fold-book:fs2 |  |
| PB-20 | pass | phone, fold-book, phone:fs2, fold-book:fs2 |  |
| PB-21 | pass | phone, fold-book, phone:fs2, fold-book:fs2 |  |
| PB-22 | pass | phone, fold-book, phone:fs2, fold-book:fs2 |  |
| PC-01 | pass | phone, phone:dark, fold-book |  |
| PC-02 | pass | phone, phone:dark, fold-book |  |
| PC-03 | pass | phone |  |
| PC-04 | pass | phone, tablet-landscape |  |
| PC-05 | pass | phone, tablet-landscape |  |
| PC-06 | pass | phone, fold-book, tablet-landscape |  |
| PC-07 | pass | phone |  |
| PC-08 | pass | phone, phone:dark |  |
| PC-09 | pass | phone |  |
| PC-10 | pass | phone |  |
| PC-11 | pass | phone |  |
| PC-12 | pass | phone |  |
| PC-28 | pass | phone |  |
| PC-29 | pass | phone, tablet-landscape |  |
| PC-30 | pass | phone |  |
| PC-31 | pass | phone |  |
| PC-32 | pass | phone |  |
| PC-33 | pass | phone |  |
| PC-34 | pass | phone |  |
| PC-35 | pass | phone |  |
| PC-36 | pass | phone |  |
| PC-13 | pass | phone, tablet-landscape |  |
| PC-14 | pass | phone, tablet-landscape |  |
| PC-15 | pass | phone, tablet-landscape |  |
| PC-16 | pass | phone, tablet-landscape |  |
| PC-17 | pass | phone, tablet-landscape |  |
| PC-18 | pass | phone, tablet-landscape |  |
| PC-19 | pass | phone, tablet-landscape |  |
| PC-20 | pass | phone, tablet-landscape |  |
| PC-21 | pass | phone, tablet-landscape |  |
| PC-22 | pass | phone |  |
| PC-23 | pass | phone, tablet-landscape |  |
| PC-24 | pass | phone, tablet-landscape |  |
| PC-25 | pass | phone |  |
| PC-26 | pass | phone, tablet-landscape |  |
| PC-27 | pass | phone |  |
| PD-01 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| PD-02 | pass | phone, tablet-landscape |  |
| PD-03 | pass | phone |  |
| PD-04 | pass | phone, tablet-landscape |  |
| PD-05 | pass | phone |  |
| PD-14 | pass | fold-tabletop, fold-book, tablet-portrait, phone-land |  |
| PD-15 | pass | phone, fold-tabletop |  |
| PD-22 | pass | phone, phone-land |  |
| PD-25 | pass | phone, split, fold-book, fold-tabletop |  |
| PD-16 | pass | phone, desktop |  |
| PD-17 | pass | phone, tablet-landscape |  |
| PD-06 | pass | phone, tablet-landscape |  |
| PD-18 | pass | phone |  |
| PD-07 | pass | phone |  |
| PD-08 | pass | phone |  |
| PD-09 | pass | phone |  |
| PD-10 | pass | phone |  |
| PD-19 | pass | phone |  |
| PD-23 | pass | phone |  |
| PD-24 | pass | phone |  |
| PD-20 | pass | phone |  |
| PD-11 | pass | phone, tablet-landscape |  |
| PD-21 | pass | phone |  |
| PD-12 | pass | phone |  |
| PD-13 | pass | phone |  |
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
| RD-01 | pass | phone, tablet-landscape |  |
| RD-02 | pass | phone, tablet-landscape |  |
| RD-03 | pass | phone, tablet-landscape |  |
| RD-04 | pass | phone, tablet-landscape |  |
| RD-05 | pass | phone, tablet-landscape |  |
| RD-06 | pass | phone, tablet-landscape |  |
| RD-07 | pass | phone, tablet-landscape |  |
| RD-08 | pass | phone, tablet-landscape |  |
| RD-09 | pass | phone |  |
| RD-10 | pass | phone, tablet-landscape |  |
| RD-11 | pass | phone, tablet-landscape |  |
| RD-12 | pass | phone, tablet-landscape |  |
| RD-13 | pass | phone |  |
| RD-14 | pass | phone, tablet-landscape |  |
| RD-15 | pass | phone |  |
| RD-16 | pass | phone, phone:dark |  |
| RD-17 | pass | phone, tablet-landscape |  |
| RD-18 | pass | phone, tablet-landscape |  |
| RD-20 | pass | phone |  |
| RD-21 | pass | phone |  |
| RD-22 | pass | phone |  |
| RD-23 | pass | phone |  |
| RD-24 | pass | phone |  |
| RD-25 | pass | phone |  |
| RD-26 | pass | phone |  |
| RD-27 | pass | phone |  |
| RD-31 | pass | phone |  |
| RD-32 | pass | phone |  |
| RD-33 | pass | phone |  |
| RD-28 | pass | phone |  |
| RD-29 | pass | phone |  |
| RD-30 | pass | phone |  |
| RD-19 | pass | phone |  |
| RP-1 | pass | phone, tablet-landscape |  |
| RP-2 | pass | phone, tablet-landscape |  |
| RP-3 | pass | phone |  |
| RP-4 | pass | phone |  |
| RP-5 | pass | phone |  |
| RP-6 | pass | phone |  |
| RP-7 | pass | phone |  |
| RP-8 | pass | phone |  |
| RP-9 | pass | phone |  |
| RP-10 | pass | phone, fold-book, tablet-landscape, fold-tabletop |  |
| RP-11 | pass | phone |  |
| RP-13 | pass | phone, tablet-landscape |  |
| RP-12 | pass | phone |  |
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
| SQ-01 | pass | phone, tablet-landscape |  |
| SQ-02 | pass | phone, tablet-landscape |  |
| SQ-03 | pass | phone, tablet-landscape |  |
| SQ-04 | pass | phone, tablet-landscape |  |
| SQ-05 | pass | phone, tablet-landscape |  |
| SQ-06 | pass | phone, tablet-landscape |  |
| SQ-07 | pass | phone, tablet-landscape |  |
| SQ-08 | pass | phone, tablet-landscape |  |
| SQ-09 | pass | phone, tablet-landscape |  |
| SQ-10 | pass | phone, tablet-landscape |  |
| SQ-11 | pass | phone, tablet-landscape |  |
| SQ-12 | pass | phone, tablet-portrait |  |
| SQ-13 | pass | phone, fold-book, tablet-landscape, split |  |
| SQ-14 | pass | phone, tablet-landscape |  |
| SQ-15 | pass | phone, tablet-landscape |  |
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
| ST-1 | pass | phone, phone:dark |  |
| ST-2 | pass | phone |  |
| ST-3 | pass | phone, phone:dark |  |
| ST-4 | pass | phone, tablet-landscape |  |
| ST-5 | pass | phone |  |
| ST-6 | pass | tablet-landscape |  |
| ST-7 | pass | tablet-landscape |  |
| ST-8 | pass | phone |  |
| HD-1 | pass | tablet-landscape |  |
| HD-2 | pass | phone, phone:dark |  |
| HD-3 | pass | phone, tablet-landscape |  |
| HD-4 | pass | phone, phone-land |  |
| HD-7 | pass | phone |  |
| HD-5 | pass | phone, tablet-landscape |  |
| HD-6 | pass | phone:fs2 |  |
| CR-1 | pass | phone, phone:dark |  |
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
| Y-004-2 | pass | phone |  |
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
