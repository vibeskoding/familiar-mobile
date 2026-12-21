# dep-kotlinx-serialization-json: JSON reader for host output (TE-08, parseAgents; E-07 later)

Date: 2026-12-22. Decided by: the backend-engineer on the orchestrator's instruction (option A of the open item "parseAgents needs
JSON"); to be ratified by the tech lead. Scope: `adapter-claudecode` `commonMain`, runtime (shipped).

## Need
`parseAgents` reads the stdout of the agent list command (`--json`), which is **untrusted host output**: it must tell "not
JSON" from "JSON but not an array", keep every field of each object entry, and run in `commonMain` (no `java.*`; the iOS
targets keep that honest). The plan already names kotlinx serialization for `shared-core` (`docs/plan/02-architecture.md:65`),
and E-07 (transcripts) needs JSON too.

Must have: Kotlin Multiplatform (`commonMain`, JVM and iOS); a tree reader (unknown fields kept, no model classes); strict
grammar (no comments or trailing commas); no reflection and no type chosen by the input; compatible with Kotlin 2.5.0; licence
Apache-2.0, MIT or BSD. Should have: small, few transitive dependencies, maintained by a large organisation.

## Candidates

| | kotlinx-serialization-json 1.13.0 | Moshi 1.15.2 | In-house reader |
|---|---|---|---|
| Multiplatform | Yes: common, JVM, iOS, JS, Wasm artifacts | **No**: one JVM jar on `okio-jvm`; cannot be used in `commonMain` | Yes |
| Tree API | `Json.parseToJsonElement(String): JsonElement`; throws `SerializationException` on invalid JSON | `JsonReader.readJsonValue()` (JVM) | Written and tested by us |
| Strict grammar, no polymorphism | Strict for comments and trailing commas only, and looser than RFC 8259 elsewhere (see Risk); the tree API instantiates no class | Reflection or codegen adapters; the tree API too | Ours to get right |
| Maintenance | Release 2026-11-11; 1.12.0 2026-10-19; JetBrains; Scorecard Maintained 10/10, Code-Review 9/10 | Last release **2024-12-05** (12.5 months); Scorecard Maintained 1/10 | Ours |
| Licence | Apache-2.0 | Apache-2.0 | MIT (ours) |
| Footprint | 2 jars (json-jvm 301 KB, core-jvm 416 KB, before shrinking) on kotlin-stdlib only | `moshi` plus `okio-jvm` and kotlin-stdlib | about 150 lines to write, with escapes, surrogate pairs, numbers and nesting depth to get right |
| Vulnerabilities (OSV, 2026-12-22) | none for 1.13.0 | none for 1.15.2 | not applicable |
| Risk | Built with Kotlin 2.4.10, used here with 2.5.0 (forward use of a klib; checked by our build); Scorecard Security-Policy 0, Signed-Releases n/a (Maven Central `.asc` files exist). **Observed 2026-12-22 on 1.13.0 (jshell-style probe): the default tree reader is looser than RFC 8259**: bare words (`NaN`, `abc`, `01`, `0x10`, `[1.]`) read as primitives and raw control characters are accepted in strings; it has its own nesting limit (300 levels parse, 500 fail with `JsonDecodingException`, no stack overflow) | Fails the multiplatform must-have | A hand-written parser on untrusted input is the code most likely to have a defect |

## Decision
**kotlinx-serialization-json 1.13.0**, tree API only. Moshi is rejected: JVM-only and not released for 12 months. The in-house
reader is rejected for production: parsing untrusted input is not worth owning when a maintained, multiplatform, Apache-2.0
reader exists and E-07 will need it; the corpus loader keeps its own small test-only reader on purpose, so the code under
test does not parse its own expectations.

## Conditions
- Use `Json.parseToJsonElement` and the `JsonElement` types only: no `@Serializable` classes, no `polymorphic`/`classDiscriminator`
  features, no compiler plugin (`org.jetbrains.kotlin.plugin.serialization` is not applied).
- Declared `implementation` in `adapter-claudecode`; `JsonObject` is not part of any public signature (`parseAgents` is `internal`).
- Input is size-capped before parsing (`MAX_AGENTS_OUTPUT_CHARS`, 1 MiB). The library's looser grammar is closed before it runs: `StrictJsonScanner` (one O(n) pass, no recursion) refuses any text that is not RFC 8259 JSON, so a bare word, `01`, `0x10` or a raw control character never reaches the library (review delta D1). `ParseAgentsTest` and the corpus cases cover both that and the nesting limit. A value read from a parsed entry is still validated by type where it is used (E-07 row mapping).
- Pinned at 1.13.0 in `gradle/libs.versions.toml`; checksums in `gradle/verification-metadata.xml` (sha256; the two JVM jars were
  re-checked against the Maven Central `.sha1` files). Review date: with the next Kotlin upgrade, or 2027-06-22.

## Undo
Replace the call in `ParseAgents.kt` and remove the catalog entry and the 81 lines of verification metadata; nothing else
depends on the library. `StrictJsonScanner` does not use it and stays whichever reader is chosen.

## Sources (read 2026-12-22)
- https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-serialization-json/maven-metadata.xml (latest 1.13.0, 2026-11-11) and the `.pom` (Apache-2.0)
- https://api.deps.dev/v3/systems/maven/packages/org.jetbrains.kotlinx%3Akotlinx-serialization-json (publish dates, none deprecated)
- https://github.com/Kotlin/kotlinx.serialization/releases/tag/v1.13.0 ("based on Kotlin 2.4.10")
- https://kotlinlang.org/api/kotlinx.serialization/kotlinx-serialization-json/kotlinx.serialization.json/-json/parse-to-json-element.html (common API, `SerializationException`)
- https://api.scorecard.dev/projects/github.com/Kotlin/kotlinx.serialization and `.../square/moshi`
- https://api.osv.dev/v1/query (both packages, no findings); https://repo1.maven.org/maven2/com/squareup/moshi/moshi/1.15.2/ (JVM jar only)
