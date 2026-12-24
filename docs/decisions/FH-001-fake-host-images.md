# FH-001 Fake host: three OpenSSH images from three distributions, pinned by version and digest

Status: Accepted, 2026-12-21. Decider: devops-platform-engineer (delegated by the owner's "decide with evidence"). Related: TE-07, DEC-15 (compatibility floor), SPK-03, SPK-11, `CLAUDE.md` (images pinned to version plus digest).

## Context
TE-07 needs an OpenSSH server in three pinned versions so the SSH library and the host scripts are exercised against servers that
differ in key exchange, host keys, shells and BusyBox versus GNU tools. Every image reference must carry `@sha256:`.

## Options
| Option | Trade-off | Cost |
|---|---|---|
| A. Three distribution images (Ubuntu 22.04, Debian 12, Alpine 3.24), OpenSSH from the distribution at an exact package version | Real server builds with their distribution patches and defaults; the host environment varies (glibc and musl, dash, bash and ash, GNU and BusyBox tools); package pins break loudly when the archive moves on | Low |
| B. One base, OpenSSH compiled from upstream tags (8.9p1, 9.x, 10.x) | Exact upstream versions; but not what users run, adds a compiler toolchain and source downloads that need their own pins | Medium |
| C. One image with three `sshd` binaries on three ports | One container; no host variation, and a mixed library set | Medium |

**Recommendation: A.** The hosts of real users are distribution packages, and the variation in shell and tools is as valuable to
the host scripts as the variation in OpenSSH.

## Decision
| Variant | Base (version and digest) | OpenSSH | Packages pinned |
|---|---|---|---|
| `ubuntu-22.04` | `ubuntu:jammy-20261110@sha256:9abcaffc92a5279fff3a6a41635c0800ea33e528425fb389658806476e7defde` | 8.9p1 (`1:8.9p1-3ubuntu0.18`) | tini `0.19.0-1` |
| `debian-12` | `debian:12.14-slim@sha256:60eac759739651111db372c07be67863818726f754804b8707c90979bda511df` | 9.2p1 (`1:9.2p1-2+deb12u10`) | tini `0.19.0-1+b3` |
| `alpine-3.24` | `alpine:3.24.4@sha256:f59abe656b692d901e184be3445e084786602108599d2a51d229c0f5a48c71bf` | 10.3p1 (`10.3_p1-r2`) | tini `0.19.0-r3`, libstdc++ `15.2.0-r5` |
| node, glibc images | `node:24.23.0-bookworm-slim@sha256:f3690d9da7fcdea20facb2f14f08cbd0f6e442164d8b4bae44f11e850597b48f` | | the `node` binary is copied |
| node, Alpine image | `node:24.23.0-alpine3.24@sha256:da569d43a16b0fb87cfd57abdbf55e8bf7175a19683ebca4328bbddb68061a4c` | | the `node` binary is copied |

- Digests are the manifest-list digests from Docker Hub, checked on 2026-12-21 (`hub.docker.com/v2/repositories/library/<name>/tags/<tag>`), and
  every image was pulled by digest. A build also fails if the installed version differs from the pin (`ssh -V`, or `apk info -v` on Alpine,
  which has no ssh client in the server package); the server banner seen by the ssh client is checked at test time.
- Age rule (prefer releases at least two weeks old): `debian:12.14-slim` (pushed 2026-06-24) is used instead of `12.15-slim` (2026-12-19);
  `alpine:3.24.4` (2026-11-08) instead of 3.25.x (3.25.0 on 2026-12-04); node 24.23.0 is 17 to 20 days old. The versions of OpenSSH are the same
  on the newer bases, so nothing is lost.
- The three differ on purpose: 8.9p1 is the oldest server still common; 9.2p1 is the Debian stable server; 10.3p1 has post-quantum key exchange by default, no DSA, and
  a banner without the `p1` suffix. Alpine adds musl, BusyBox `ash` as `/bin/sh` and as the login shell, and BusyBox `setsid`, `ps`, `find`, `tail`
  (the strictest test of the POSIX host scripts). The Ubuntu and Debian images use dash as `/bin/sh` and bash as the login shell.
- sshd: keys only, one user (`famtest`, uid 1000), no forwarding, `AcceptEnv FAMILIAR_*` (the run marker of TE-20 and TE-132),
  `ClientAliveInterval 5` x 2 (a cut connection ends its session within 15 s), `internal-sftp`.
- PID 1 is `tini`, which reaps every orphan, so a zombie in a test is a real parent that does not wait.
- `claude` lives in `~/.local/bin` and is on the PATH of a login shell only, as on a real computer (SPK-11); `FAKEHOST_CLAUDE_PATH_MODE=plain` also
  links it into `/usr/local/bin`.
- The container runs with all capabilities dropped except those sshd needs (AUDIT_WRITE, CHOWN, DAC_OVERRIDE, FOWNER, SETUID, SETGID, SYS_CHROOT, KILL,
  NET_BIND_SERVICE), `no-new-privileges`, 256 PIDs, 256 MB, and its port published on `127.0.0.1` only.

## Consequences
- Bumping a pin is a deliberate change: update the Dockerfile `ARG` and the digest together, rerun `fakehost/test/images.static.test.js` and the docker test.
- Image size is 208 to 316 MB because of the 100 MB `node` binary; the image is built locally and never pushed.
- Host keys are generated at container start; mount `/etc/fakehost/hostkeys` to keep them (host key change tests).
- Not covered: zsh, fish and tcsh login shells (TE-129 fuzz), macOS, Windows. Recommendation for TE-129: add a build argument that installs those shells
  into the Debian variant instead of a fourth image.
