# What a build machine needs

For a CI runner or a new workstation (TE-10, TE-71). The workflow files are not written yet; when they are, they install
exactly this. Checked on Ubuntu, 2026-12-24.

| Needed for | Install | Notes |
|---|---|---|
| Every build | JDK 21 (`JAVA_HOME`), Android SDK with platform 37.1 (`ANDROID_HOME`) | Versions: `gradle/libs.versions.toml` |
| `:feature-computers` tests | OpenSSH's `sftp-server` (Debian and Ubuntu: package `openssh-sftp-server`) | The tests of the connection run the real SFTP server of the machine |
| JVM screen tests | Nothing; the first run downloads 220 MB | Source and checksum: `docs/decisions/dec-0004-robolectric-runtime-source.md` |
| `fakehost/` tests | Node 22 or later; Docker for `test:docker` only | No npm packages |
| `tools/security/osv_check.py` | Python 3, access to `api.osv.dev` | Run it before every release |

## Reviewed lists
Each one fails the build when the app changes and the list does not. Extend them in the change that needs it.

| List | Says | Task |
|---|---|---|
| `legal/shipped-libraries.tsv` | Every library of the release APK with its version and licence | `:androidApp:checkShippedLibraries` |
| `config/permissions/allowed.txt` | Every permission of the merged release manifest, with the reason | `:androidApp:checkPermissions` |
| `config/native/allowed.txt` | Every native library of the release APKs. The same task checks 15 MB for each processor type (NFR-R7) and pages of 16 KB | `:androidApp:checkReleaseApks`, which builds the release |
