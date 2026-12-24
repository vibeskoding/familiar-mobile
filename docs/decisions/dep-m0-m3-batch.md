# dep-m0-m3-batch: libraries for the parallel M0-M3 build

Date: 2026-12-24. Decided by: tech lead, so that no builder edits a shared build file. Versions and licences read from
the artifact metadata on Maven Central and Google Maven, activity from the GitHub API, on 2026-12-24.

| Use | Chosen | Licence | Last activity | Compared with | Why |
|---|---|---|---|---|---|
| SSH, SFTP (slice 1 decides; its record `dep-sshj.md` is the final one) | `com.hierynomus:sshj` 0.50.0 with `org.bouncycastle:bcprov-jdk18on` 1.87 | Apache-2.0; Bouncy Castle Licence (MIT text) | 2026-12-15 | `org.connectbot:sshlib` 2.2.53 (BSD-3) | One library for exec, PTY and SFTP; slice 1 works with the same versions |
| Terminal view | `org.connectbot:termlib` 0.4.0 | Apache-2.0 | 2026-12-22 | Termux `terminal-view` (Apache-2.0 part of a GPL-3.0 repository, View-based) | A Compose view, published on Maven Central and named in SPK-14; no part of it comes from a GPL repository. AAR is 4.6 MB with native code for every ABI: P9 checks 16 KB alignment and the size per ABI (NFR-R7) |
| Markdown parser | `org.commonmark:commonmark` 0.33.0 and its tables, strikethrough and task-list extensions | BSD-2 | 2026-12-21 | `com.mikepenz:multiplatform-markdown-renderer` 0.46.0 (Apache-2.0) | A parser only: our own components draw it, so raw HTML and remote pictures cannot slip in (SR-23) |
| Code colours | `dev.snipme:highlights` 1.2.0 | Apache-2.0 | 2026-11-03 | Own tokenizers | Small, no engine. Language coverage and cost are SPK-23: P5 keeps it behind `CodeText` and may drop it |
| Folds | `androidx.window:window` 1.5.0 (as slice 1) | Apache-2.0 | stable | Platform `WindowMetrics` (no hinge) | Named in TE-156 |
| Screen state | `androidx.lifecycle` compose artifacts 2.11.1 | Apache-2.0 | stable | Own holders | Official pattern (standard 2) |
| Update check | `androidx.work:work-runtime` 2.12.0 | Apache-2.0 | stable | `JobScheduler` | Named in `02-architecture.md` §10.3 |
| Tests only | `org.apache.sshd:sshd-core` 2.19.0 (Apache-2.0, slice 1's SSH test server), `robolectric` 4.18.1 (MIT), `junit` 4.13.2 with the vintage engine, Compose UI test | MIT, EPL-1.0/2.0 (not shipped) | 2026-12-24 | Emulator tests for every state | Nine builders cannot share two emulators; screens are tested on the JVM |

No library, on purpose: biometric prompt, Ed25519, PDF, pictures, media and archives use the platform (minSdk 33);
navigation is a small back stack in `androidApp`; injection is manual.

Known vulnerabilities, checked by P9 on 2026-12-24 with `tools/security/osv_check.py` (source: osv.dev): the 158
libraries of the release class path have **0 advisories**. The whole build, tools and tests included (799 components of
`gradle/verification-metadata.xml`), has 20, all on older versions that other tools bring along and that do not ship:
bcprov and bcpkix 1.80.2, guava 33.3.1-jre and 33.4.0-jre, jose4j 0.9.5, jdom2 2.0.6, lz4-java 1.7.1, okio 2.2.2,
commons-lang3 3.16.0, httpclient 4.5.6, opentelemetry-api 1.41.0. Run the check again before every release.

Not checked here: R8 size and memory. P9 checks them with the APK size gate (TE-74) and adds the artifacts of this table
to `NOTICE.md` and `legal/licenses/` (slice 1 brings the texts for sshj, Bouncy Castle and slf4j; the BSD-2 text of
commonmark is missing).
