# Third-party notices: Familiar for Mobile

Familiar for Mobile is MIT-licensed, copyright Vibeskoding. The app contains, or was built with, the third-party
material below. Licences were checked on 2026-12-21. Not legal advice.

## Licence texts

The full texts ship inside the app (assets `licenses/`, copied from `legal/licenses/` and this file at build time) and are
shown by the About screen: `APACHE-2.0.txt`, `MIT-material-icon-theme.txt`, `MIT-vscode-colour-registry.txt`,
`MIT-bouncy-castle.txt`, `MIT-slf4j.txt`, `BSD-2-Clause-commonmark.txt`, `ISC-bcrypt.txt`, `NOTICE-sshj.txt` and
`NOTICE.md`. The complete list of shipped libraries with versions is `legal/shipped-libraries.tsv`; the build checks it.

## Shipped in the app

### Libraries (Apache License 2.0, `APACHE-2.0.txt`)
Resolved from the release runtime classpath of `androidApp` on 2026-12-21.

| Artifacts | Owner |
|---|---|
| AndroidX: activity, annotation, arch.core, autofill, collection, compose (animation, foundation, runtime, ui and their `-android`, geometry, graphics, text, unit, util), concurrent, core, customview, emoji2, graphics, interpolator, lifecycle, navigationevent, profileinstaller, savedstate, sqlite, sqlite-framework, startup, tracing, versionedparcelable, window | Google LLC / The Android Open Source Project |
| Kotlin standard library (`org.jetbrains.kotlin:kotlin-stdlib`), `org.jetbrains:annotations` | JetBrains s.r.o. |
| kotlinx-coroutines (core, android) | JetBrains s.r.o. and contributors |
| SQLDelight (`app.cash.sqldelight:runtime`, `android-driver`) 2.4.1, added 2026-12-22 | Square, Inc. and contributors |
| sshj (`com.hierynomus:sshj`) 0.50.0, added 2026-12-24; its NOTICE is `NOTICE-sshj.txt` | sshj contributors |
| ASN-One (`com.hierynomus:asn-one`) 0.8.0, added 2026-12-24 | Jeroen van Erp and contributors |
| termlib (`org.connectbot:termlib`) 0.4.0, added 2026-12-24 | ConnectBot contributors |
| Highlights (`dev.snipme:highlights`) 1.2.0, added 2026-12-24 | Highlights contributors |
| Material Components, Error Prone annotations | Google LLC |
| `org.jspecify:jspecify` | JSpecify authors |
| `com.google.guava:listenablefuture` | Google LLC |

### Libraries (MIT)
| Artifacts | Licence text |
|---|---|
| Bouncy Castle (`org.bouncycastle:bcprov-jdk18on`) 1.87, added 2026-12-24; the Bouncy Castle Licence is the MIT text | `MIT-bouncy-castle.txt` |
| SLF4J API (`org.slf4j:slf4j-api`) 2.0.20, added 2026-12-24 | `MIT-slf4j.txt` |

### Libraries (BSD 2-Clause)
| Artifacts | Licence text |
|---|---|
| commonmark-java (`org.commonmark:commonmark` and its tables, strikethrough and task-list extensions) 0.33.0, added 2026-12-24 | `BSD-2-Clause-commonmark.txt` |

### Copied code inside a library (ISC)
| Code | Licence text |
|---|---|
| The class `BCrypt` inside sshj, copyright 2006 Damien Miller | `ISC-bcrypt.txt` |

### Material Symbols (UI icons)
- Source: `@material-symbols/svg-400` 0.51.0, Outlined style, weight 400 (https://github.com/marella/material-symbols;
  artwork: https://fonts.google.com/icons). Author: Google LLC.
- Licence: Apache License 2.0 (https://www.apache.org/licenses/LICENSE-2.0).
- Changes: 93 icons are vendored as Android vector drawables (`ui-system/src/main/res/drawable/ic_*.xml`); the path data is
  unchanged, wrapped in one `group` that moves the Material coordinate origin. The icon list is
  `ui-system/icons/ui-icons.txt`; the converter is `tools/icons/vendor_icons.py`.
- The licence grants no right to Google names or logos; none are used. Spark and star shapes are not vendored (brand guard).

Attribution text for the About screen:

> Icons: Material Symbols by Google, https://fonts.google.com/icons, licensed under the Apache License 2.0
> (https://www.apache.org/licenses/LICENSE-2.0). A subset is embedded as vector drawables; no other changes.

### Material Icon Theme (file and folder icons)
- Source: `material-icon-theme` 5.41.0 (https://github.com/material-extensions/vscode-material-icon-theme).
  Copyright (c) Material Extensions.
- Licence: MIT. Permission is granted, free of charge, to use, copy, modify and distribute the software, provided the
  copyright notice and the permission notice are included in all copies or substantial portions of it. The software is
  provided "as is", without warranty of any kind.
- Changes: 15 icons are vendored as Android vector drawables (`ui-system/src/main/res/drawable/ic_file_*.xml`); colours
  unchanged. The list is `ui-system/icons/file-icons.txt`.

### Colour values from the Visual Studio Code colour registry
The code palette (`Themes.kt`) uses the default colours of VS Code Light+ and Dark+, and the state colours reuse VS Code
theme colours (`charts.blue`, `charts.green`, `terminal.ansi*` and others). Source: https://github.com/microsoft/vscode,
MIT licence, Copyright (c) 2015 - present Microsoft Corporation. Values are facts of a colour table; no code is copied.

## Build tools (not shipped)
detekt (Apache-2.0), PMD CPD (BSD-style), Konsist (Apache-2.0), kotlin-test and the JUnit Platform (Apache-2.0 / EPL-2.0), the SQLDelight Gradle plugin and JDBC driver with `sqlite-jdbc` (Apache-2.0; bundles SQLite, public domain; tests only),
Apache MINA SSHD (Apache-2.0; the SSH server of the JVM tests), LeakCanary in the debug variant only (Apache-2.0). Comparisons: `docs/decisions/dep-*.md`.
