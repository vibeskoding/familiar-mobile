# Fake host, variant 1: Ubuntu 22.04, OpenSSH 8.9p1 (the oldest server still common), glibc, dash as /bin/sh, bash login shell.
# Build from the repository root: docker build -f fakehost/images/ubuntu-22.04.Dockerfile -t fam-fakehost/ubuntu-22.04:openssh-8.9p1 .
# Every image is pinned by version and digest (FH-001); packages are pinned by exact version, so a build fails when the archive
# has moved on, and the pins are bumped on purpose, with the version check below.
FROM node:24.23.0-bookworm-slim@sha256:f3690d9da7fcdea20facb2f14f08cbd0f6e442164d8b4bae44f11e850597b48f AS node

FROM ubuntu:jammy-20261110@sha256:9abcaffc92a5279fff3a6a41635c0800ea33e528425fb389658806476e7defde

ARG OPENSSH_VERSION=1:8.9p1-3ubuntu0.18
ARG TINI_VERSION=0.19.0-1
RUN apt-get update \
 && apt-get install --yes --no-install-recommends "openssh-server=${OPENSSH_VERSION}" "tini=${TINI_VERSION}" \
 && rm -rf /var/lib/apt/lists/* \
 && ssh -V 2>&1 | grep -F 'OpenSSH_8.9p1'

COPY --from=node /usr/local/bin/node /usr/bin/node

RUN useradd --create-home --uid 1000 --shell /bin/bash famtest \
 && sed -i 's/^famtest:!:/famtest:*:/' /etc/shadow

COPY fakehost/images/common/sshd_config /etc/fakehost/sshd_config
COPY fakehost/images/common/entrypoint.sh /opt/fakehost/entrypoint.sh
COPY fakehost/stub /opt/familiar/fakehost/stub
COPY fakehost/oracle /opt/familiar/fakehost/oracle
COPY fakehost/lib /opt/familiar/fakehost/lib
COPY conformance/reference /opt/familiar/conformance/reference

# `claude` sits in the known install folder and is on the PATH of a login shell only (see entrypoint.sh, FAKEHOST_CLAUDE_PATH_MODE).
RUN mkdir -p /home/famtest/.local/bin \
 && ln -s /opt/familiar/fakehost/stub/bin/claude /home/famtest/.local/bin/claude \
 && printf 'export PATH="$HOME/.local/bin:$PATH"\n' > /home/famtest/.profile \
 && chown -R famtest:famtest /home/famtest \
 && chmod 755 /opt/fakehost/entrypoint.sh

LABEL org.opencontainers.image.title="familiar fake host" \
      org.opencontainers.image.description="sshd plus the fake claude stub, for tests only" \
      fam.fakehost.variant="ubuntu-22.04" \
      fam.fakehost.openssh="8.9p1" \
      fam.fakehost.login-shell="/bin/bash"
EXPOSE 22
ENTRYPOINT ["tini", "--", "/opt/fakehost/entrypoint.sh"]
