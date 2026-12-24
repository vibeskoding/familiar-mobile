#!/bin/sh
# Entry point of the fake host (runs as root under tini, which is PID 1 and reaps every orphan).
#   FAKEHOST_AUTHORIZED_KEY        the public key of the test user, one line (not a secret); or mount it at
#                                  /etc/fakehost/authorized_keys
#   /etc/fakehost/hostkeys         mount a folder of ssh_host_{ed25519,ecdsa,rsa}_key to keep host keys across containers;
#                                  missing keys are generated at start
#   FAKEHOST_CLAUDE_PATH_MODE      login (default): `claude` is found only through the login shell and the known install folder
#                                  ~/.local/bin, as on a real computer; plain: also on the PATH of a plain ssh command
#   FAKEHOST_PASSWORD_AUTH         1: sshd also takes a password, which the caller sets with chpasswd (the set-up steps of
#                                  the app install a key that way). Only for a container published on 127.0.0.1.
#   FAKEHOST_DEMO                  1: a demo computer of the demo kit (fakehost/demo), which may be seeded and reset
set -eu

USER_NAME=famtest
HOME_DIR=/home/$USER_NAME
KEY_DIR=/etc/fakehost/hostkeys
KEY_MOUNT=/etc/fakehost/authorized_keys
EX_USAGE=64

fail() {
  echo "fakehost: $*" >&2
  exit "$EX_USAGE"
}

if [ -n "${FAKEHOST_AUTHORIZED_KEY:-}" ]; then
  key=$FAKEHOST_AUTHORIZED_KEY
elif [ -r "$KEY_MOUNT" ]; then
  key=$(cat "$KEY_MOUNT")
else
  fail "set FAKEHOST_AUTHORIZED_KEY or mount $KEY_MOUNT (one public key line)"
fi
case "$key" in
  *"
"*) fail "the authorized key must be one line" ;;
  ssh-* | ecdsa-* | sk-*) ;;
  *) fail "the authorized key must be an OpenSSH public key line" ;;
esac

mkdir -p "$KEY_DIR" /run/sshd
chmod 700 "$KEY_DIR"
for type in ed25519 ecdsa rsa; do
  [ -f "$KEY_DIR/ssh_host_${type}_key" ] || ssh-keygen -q -t "$type" -N '' -f "$KEY_DIR/ssh_host_${type}_key"
done

install -d -m 700 -o "$USER_NAME" -g "$USER_NAME" "$HOME_DIR/.ssh"
printf '%s\n' "$key" > "$HOME_DIR/.ssh/authorized_keys"
chown "$USER_NAME:$USER_NAME" "$HOME_DIR/.ssh/authorized_keys"
chmod 600 "$HOME_DIR/.ssh/authorized_keys"

case "${FAKEHOST_CLAUDE_PATH_MODE:-login}" in
  login) ;;
  plain) ln -sf "$HOME_DIR/.local/bin/claude" /usr/local/bin/claude ;;
  *) fail "FAKEHOST_CLAUDE_PATH_MODE must be login or plain" ;;
esac

if [ "${FAKEHOST_DEMO:-}" = 1 ]; then
  install -m 600 -o "$USER_NAME" -g "$USER_NAME" /dev/null "$HOME_DIR/.familiar-demo"
fi

set -- -D -e -f /etc/fakehost/sshd_config
# The first value sshd reads wins, and the command line is read before the file.
if [ "${FAKEHOST_PASSWORD_AUTH:-}" = 1 ]; then set -- -o PasswordAuthentication=yes "$@"; fi
exec /usr/sbin/sshd "$@"
