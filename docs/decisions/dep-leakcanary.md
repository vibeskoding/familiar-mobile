# dep-leakcanary: leak detection in debug builds (TE-120)

Date: 2026-12-21. Decided by: the M0 build agent; to be ratified by the tech lead. Debug variant and instrumented tests
only: **0 B in the release APK** (checked with `./gradlew :androidApp:dependencies --configuration releaseRuntimeClasspath`).

## Candidates

| | LeakCanary 2.14 | LeakCanary 3.0-alpha-9 | StrictMode only (platform) |
|---|---|---|---|
| Fit | Detects leaked Activities, Fragments, ViewModels, Views; `leakcanary-android-instrumentation` fails a test with `assertNoLeaks()` | Same, new Shark/Compose-aware pipeline, alpha | Counts leaked `Closeable`s, SQLite objects, Activities by instance count; no reference path, no per-test assertion of a specific leak |
| Maintenance | Last stable release 2024-04-18; repository pushed 2026-12-18; ~30k stars | Released 2026-06-25 | Platform |
| Licence | Apache-2.0 | Apache-2.0 | n/a |
| Size and RAM | Debug only; adds about 2.3 MB of jars and a heap-dump analysis on a leak (seconds, tens of MB) in debug builds | same | none |

## Decision
**LeakCanary 2.14 plus StrictMode.** StrictMode (platform, no dependency) covers leaked closables and main-thread I/O;
LeakCanary covers leaked objects with a reference trace and gives the instrumented test a failing assertion. The
alpha is rejected for the gate; revisit when 3.0 is stable.

## Sources (read 2026-12-21)
- https://github.com/square/leakcanary, https://repo.maven.apache.org/maven2/com/squareup/leakcanary/leakcanary-android/maven-metadata.xml
- https://developer.android.com/reference/android/os/StrictMode
