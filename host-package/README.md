# Host package

What Familiar for Mobile puts on a computer after the person agreed (US-013). `bundle/` is what gets installed; `test/`
runs it only in scratch folders of the ignored cache folder. Run the tests with `npm test` (Node 22 or newer, no
dependencies); they run the hook under every shell of `dash`, `bash --posix` and `busybox sh` that is present, and sign
with the real `ssh-keygen`.

## The hook

`familiar-hook` runs for the events of the settings entries, in exec form and with an empty environment:

    /usr/bin/env -i /bin/sh <familiar folder>/hooks/current/familiar-hook <event> <spool> <state> <familiar folder> <host id> <seconds>

| Folder | Holds |
|---|---|
| `<spool>` (in the runtime folder, 0700) | `lease`; `payload/<id>`, `decision/<id>`, `cancel/<id>`, `signature/<id>` (each folder 0700) |
| `<state>` (0700) | `events.jsonl` |
| `<familiar folder>` (in the CLI's config folder) | `hooks/<sha256>/`, the `hooks/current` link, `allowed_signers` |

The hook never creates a folder. Without a fresh `lease` (epoch seconds, at most 120 s ahead) it reads its input and
ends.

### Events

One JSON line each, never with tool input or text: `v` (1), `t` (epoch seconds), `id`, `what`, `event`, `session`.

| `what` | More fields |
|---|---|
| `request` | `tool`, `mode`, `agent`, `input` (SHA-256 of the tool input as written), `hash` (SHA-256 of the whole request), `until` |
| `large` | As `request`, without `hash` and `until`: over 262,144 bytes, to be answered in the terminal |
| `state` | `tool`, `mode`, `agent`, `input`; `id` is `-` |
| `end` | `reason`: `decided`, `refused`, `cancelled`, `timeout`, `stopped`, `removed`, `orphaned` |

`id` is 16 random bytes in hex. It is also the nonce: one hook process waits for one id, reads one decision and ends.

### Decision file

Six lines, then the output without a line break at its end: `v1`; the namespace; the token; SHA-256 of the changed
input or `-`; the expiry in epoch seconds (at most 120 s ahead); the SSH signature as one line of base64.

Signed text, one value per line, each line ended by a line break:

| Namespace | Lines |
|---|---|
| `familiar-decision` | `v1`, request hash, id, host id, token, changed input hash, SHA-256 of the output, expiry |
| `familiar-deny` | `v1`, request hash, id, host id, `deny`, expiry |

The hook builds this text from what it knows itself (the hash of its own input, its id, its host id), so a file can only
match its request. The output must also have the one form of its token:

| Token | Output |
|---|---|
| `allow` | The fixed allow; not for a question or a plan |
| `always` | The fixed allow with `updatedPermissions` equal to the request's own `permission_suggestions`, byte for byte, when that proposal is offerable (below) |
| `answer` | Allow with `updatedInput`, only for a question or a plan, and no other key |
| `deny` | Deny with a message and no other key; under `familiar-deny` the output is ignored and a fixed denial is printed |

Everything else ends the wait with no output, and the dialog on the computer applies.

### Offerable proposals

The phone offers "Always allow" only for a proposal that does nothing but allow, and the hook checks the same again by
itself: a list of `addRules` with the behaviour `allow` and of `addDirectories` with absolute paths, at least one
`addRules`, the destinations `session`, `localSettings`, `projectSettings` and `userSettings`, only documented keys, each
once and written without escapes, no space between the parts, at most 50 rules and folders and 16,384 bytes. One entry
that does not fit (a mode change, a deny or ask rule, a replaced or removed rule, an unknown type) refuses the whole
proposal; a part is never offered.
