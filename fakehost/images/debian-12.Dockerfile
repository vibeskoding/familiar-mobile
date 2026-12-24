# Fake host, variant 2: Debian 12, OpenSSH 9.2p1, glibc, dash as /bin/sh, bash login shell.
# Build from the repository root: docker build -f fakehost/images/debian-12.Dockerfile -t fam-fakehost/debian-12:openssh-9.2p1 .
# Every image is pinned by version and digest (FH-001); packages are pinned by exact version.
FROM node:24.23.0-bookworm-slim@sha256:f3690d9da7fcdea20facb2f14f08cbd0f6e442164d8b4bae44f11e850597b48f AS node

FROM debian:12.14-slim@sha256:60eac759739651111db372c07be67863818726f754804b8707c90979bda511df

ARG OPENSSH_VERSION=1:9.2p1-2+deb12u10
ARG TINI_VERSION=0.19.0-1+b3
ARG GIT_VERSION=1:2.39.5-0+deb12u3
RUN apt-get update \
 && apt-get install --yes --no-install-recommends "openssh-server=${OPENSSH_VERSION}" "tini=${TINI_VERSION}" "git=${GIT_VERSION}" \
 && rm -rf /var/lib/apt/lists/* \
 && ssh -V 2>&1 | grep -F 'OpenSSH_9.2p1' \
 && git --version | grep -F '2.39.5'

COPY --from=node /usr/local/bin/node /usr/bin/node

RUN useradd --create-home --uid 1000 --shell /bin/bash famtest \
 && sed -i 's/^famtest:!:/famtest:*:/' /etc/shadow

COPY fakehost/images/common/sshd_config /etc/fakehost/sshd_config
COPY fakehost/images/common/entrypoint.sh /opt/fakehost/entrypoint.sh
COPY fakehost/stub /opt/familiar/fakehost/stub
COPY fakehost/oracle /opt/familiar/fakehost/oracle
COPY fakehost/lib /opt/familiar/fakehost/lib
COPY fakehost/demo /opt/familiar/fakehost/demo
COPY conformance/reference /opt/familiar/conformance/reference

# `claude` sits in the known install folder and is on the PATH of a login shell only (see entrypoint.sh, FAKEHOST_CLAUDE_PATH_MODE).
RUN mkdir -p /home/famtest/.local/bin \
 && ln -s /opt/familiar/fakehost/stub/bin/claude /home/famtest/.local/bin/claude \
 && ln -s /opt/familiar/fakehost/demo/familiar-demo.js /home/famtest/.local/bin/familiar-demo \
 && chmod 755 /opt/familiar/fakehost/demo/familiar-demo.js \
 && printf 'export PATH="$HOME/.local/bin:$PATH"\n' > /home/famtest/.profile \
 && chown -R famtest:famtest /home/famtest \
 && chmod 755 /opt/fakehost/entrypoint.sh

LABEL org.opencontainers.image.title="familiar fake host" \
      org.opencontainers.image.description="sshd plus the fake claude stub, for tests only" \
      fam.fakehost.variant="debian-12" \
      fam.fakehost.openssh="9.2p1" \
      fam.fakehost.login-shell="/bin/bash"
EXPOSE 22
ENTRYPOINT ["tini", "--", "/opt/fakehost/entrypoint.sh"]
