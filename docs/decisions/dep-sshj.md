# dep-sshj: SSH client library (SPK-03, desk part)

Date: 2026-12-24. Decided by: the backend engineer of the first Android slice; to be ratified by the tech lead. The plan
names the candidates and the tie-break (`docs/plan/06-spikes-raid.md` SPK-03: "tie-break when both pass: sshj"). Versions,
dates and licences were read from the live source on 2026-12-24.

## Candidates

| | **sshj 0.50.0** | ConnectBot sshlib (`org.connectbot.sshlib`; the older line is `org.connectbot:sshlib` 2.2.53) | JSch, maintained fork (`com.github.mwiede:jsch` 2.28.10) |
|---|---|---|---|
| Released | 2026-12-09 | repository pushed 2026-12-24; 2.2.53 on 2026-12-01 | 2026-12-23 |
| Licence | Apache-2.0; one bundled ISC class (allowed since 2026-12-24, see below) | Apache-2.0 and BSD-3-Clause, but it needs KStateMachine: **BSL-1.0, not on the allow list** (OB-05) | Revised BSD, plus bundled ISC code (jBCrypt) |
| Runtime dependencies | Bouncy Castle 1.87 (MIT text), ASN-One 0.8.0 (Apache-2.0), SLF4J API 2.0.17 (MIT) | Tink, jbcrypt, kyber, simplesocks (2.2.53); KStateMachine (new line) | none required; Bouncy Castle for Ed25519 where the platform lacks it |
| Jar sizes | 636,028 B, and 7,337,657 + 1,381,169 + 804,361 B for Bouncy Castle before shrinking | 403,863 B, and 2,976,935 B for Tink | 719,619 B |
| Host key check | The verifier decides alone; the known key type is asked for first (`findExistingAlgorithms`) | Verifier callback (from its README, not tried) | `HostKeyRepository`; the option `StrictHostKeyChecking` can turn the check off |
| Key in the Android Keystore | Through a replaceable signature per algorithm (`HardwareKeyAlgorithm`, 40 lines) | Not tried | `Identity` interface (not tried) |
| Known advisories | 11, all published 2026-12-09, all `<= 0.41.2`, all fixed in **0.50.0** | none listed | none listed |
| Users | 2,679 stars | 24 stars for the new line; the ConnectBot app | 1,078 stars |

## Decision
**sshj 0.50.0**, the plan's tie-break. sshlib would need an owner decision on its licence first (OB-05), and JSch's API has
a switch that turns the host key check off, which this product must not have.

`0.50.0` is a floor, not only a pin: older versions have the 11 advisories. The features most of them concern are not
used or not offered here: certificates, group exchange, SCP, compression and `known_hosts` files.

## How it is used
- `SshCrypto` narrows the algorithms: no SHA-1, CBC, certificates, group exchange or ChaCha20-Poly1305 (the Terrapin mode).
- `PinnedHostKeyVerifier` is the only verifier. It accepts one key, byte for byte, and nothing when no key is pinned.
- Android's own provider named "BC" is a cut-down Bouncy Castle without X25519 and Ed25519. The app replaces it, inside its
  own process, with the full one, last in the provider list.
- Bouncy Castle loads each algorithm by class name, so `app.keep` keeps the families in use. Without those rules the release
  build connects to nothing; with them it was checked on an API 36 emulator against the fake host. Unsigned release APK:
  3,818,591 B.
- Versions are pinned in `gradle/libs.versions.toml` and verified by checksum. Apache MINA SSHD 2.19.0 (Apache-2.0) is the
  server of the JVM tests and does not ship.

## The one ISC class
sshj contains `BCrypt.java` (ISC licence, copyright 2006 Damien Miller), used only to read encrypted private key files. The app
reads no key files, and `KeystoreOnlyConfig` leaves those readers out, so the shrinker drops the class: it is absent from the
release `mapping.txt` of 2026-12-24. The debug build is not shrunk and still contains it.

**Decided 2026-12-24 by the owner: ISC is on the list of licences that may ship** (`CLAUDE.md` section 7). Its obligations are
those of MIT: keep the notice, which ships as `licenses/ISC-bcrypt.txt`. This covers the debug build too. The decision adds ISC only; BSL-1.0 and every other licence
still need the owner. The licence gate records sshj as `Apache-2.0 AND ISC` (`legal/shipped-libraries.tsv`).

Not chosen: shipping only shrunk builds (every distributed build would have to be checked for the class), and removing the class
from the jar at build time (a build step to maintain, and the jar would no longer match its checksum).

## Not covered by this record
The measured half of SPK-03: 30 minutes of 1 PTY, 4 exec and 1 SFTP channel, 100 random cuts, `posix-rename` and `fsync`, and
Ed25519 in the Keystore including the API 33 to 36 alias bug. The phone's key is therefore ECDSA P-256, the plan's fallback.

## Undo
Everything that names sshj is in `feature-computers/.../adapter/ssh`, behind `HostConnector` and `HostTransport` in `shared-host`.

## Sources (read 2026-12-24)
- https://repo1.maven.org/maven2/com/hierynomus/sshj/ (POM, sizes), https://github.com/hierynomus/sshj/security/advisories
- https://github.com/connectbot/cbssh (`gradle/libs.versions.toml`: KStateMachine 0.40.0), https://repo1.maven.org/maven2/org/connectbot/sshlib/
- https://repo1.maven.org/maven2/com/github/mwiede/jsch/ (POM licences)
- https://api.osv.dev/v1/query for each artifact; https://www.bouncycastle.org/about/license/
