# dec-0004: where the Android runtime of Robolectric comes from

Date: 2026-12-24. Decided by: the orchestrator, on the proposal of P9. Tests only; nothing of it ships.

## Context
JVM screen tests need `org.robolectric:android-all-instrumented:16-robolectric-13921718-2-i7` (219,890,011 bytes).
Maven Central answered 429 for that one file on 2026-12-24 with `retry-after: 85530`, about 24 hours; small files
still downloaded. Every feature module waits for it.

## Options
| Option | For | Against |
|---|---|---|
| A. Wait until 2026-12-25 21:23 +07:00 | No change to the build | One day without screen tests; can happen again on a new machine |
| **B. Google's public mirror of Maven Central, for this module only** | Works now | A second download source for one file |

## Decision
B. `settings.gradle.kts` adds `https://maven-central.storage-download.googleapis.com/maven2` with `exclusiveContent`: the
mirror serves this module and nothing else, and no other repository serves this module.

The checksum decides, not the source: `gradle/verification-metadata.xml` holds the SHA-256 that Maven Central publishes
beside the jar (`.jar.sha256`, read 2026-12-24). **Never regenerate this entry from the downloaded file.** When the
Robolectric version changes, read the new value from Maven Central again.

## Undo
Remove the `exclusiveContent` block; the checksum stays valid for Maven Central.
