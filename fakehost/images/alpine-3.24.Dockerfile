# Fake host, variant 3: Alpine 3.24, OpenSSH 10.3p1 (the newest server: post-quantum key exchange by default, no DSA), musl,
# BusyBox ash as /bin/sh and as the login shell, BusyBox tools (the strictest test of the POSIX host scripts).
# Build from the repository root: docker build -f fakehost/images/alpine-3.24.Dockerfile -t fam-fakehost/alpine-3.24:openssh-10.3p1 .
# Every image is pinned by version and digest (FH-001); packages are pinned by exact version.
FROM node:24.23.0-alpine3.24@sha256:da569d43a16b0fb87cfd57abdbf55e8bf7175a19683ebca4328bbddb68061a4c AS node

FROM alpine:3.24.4@sha256:f59abe656b692d901e184be3445e084786602108599d2a51d229c0f5a48c71bf

ARG OPENSSH_VERSION=10.3_p1-r2
ARG TINI_VERSION=0.19.0-r3
ARG LIBSTDCXX_VERSION=15.2.0-r5
RUN apk add --no-cache "openssh-server=${OPENSSH_VERSION}" "tini=${TINI_VERSION}" "libstdc++=${LIBSTDCXX_VERSION}" \
 && apk info -v | grep -Fx "openssh-server-${OPENSSH_VERSION}"

COPY --from=node /usr/local/bin/node /usr/bin/node

RUN adduser -D -u 1000 -s /bin/ash famtest \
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
      fam.fakehost.variant="alpine-3.24" \
      fam.fakehost.openssh="10.3p1" \
      fam.fakehost.login-shell="/bin/ash"
EXPOSE 22
ENTRYPOINT ["tini", "--", "/opt/fakehost/entrypoint.sh"]
