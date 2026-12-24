#!/bin/sh
# The demo account of Part A of the milestone demos (TE-160): a separate Unix user of this Linux computer whose `claude`
# is the stub of the fake host. It changes the computer, so a person runs it, as root, once:
#   sudo sh fakehost/demo/provision.sh             make or refresh the account
#   sudo sh fakehost/demo/provision.sh --remove    delete the account, its home folder and the installed files
# It sets no password and no key: add the phone's key from the app, or set a password with `passwd familiar-demo` for the
# first step of the demo and remove it afterwards with `passwd --lock familiar-demo`.
set -eu

ACCOUNT=familiar-demo
INSTALL=/opt/familiar-demo
NODE_MIN=22

[ "$(id -u)" -eq 0 ] || { echo "provision: run as root" >&2; exit 64; }

if [ "${1:-}" = --remove ]; then
  if id "$ACCOUNT" >/dev/null 2>&1; then userdel --remove "$ACCOUNT"; fi
  rm -rf "$INSTALL"
  echo "removed $ACCOUNT"
  exit 0
fi
[ -z "${1:-}" ] || { echo "usage: provision.sh [--remove]" >&2; exit 64; }

major=$(node -p 'process.versions.node.split(".")[0]' 2>/dev/null || echo 0)
[ "$major" -ge "$NODE_MIN" ] || { echo "provision: node $NODE_MIN or newer must be installed for every user" >&2; exit 69; }

source=$(cd -- "$(dirname -- "$0")/../.." && pwd)
id "$ACCOUNT" >/dev/null 2>&1 || useradd --create-home --shell /bin/bash "$ACCOUNT"
home=$(getent passwd "$ACCOUNT" | cut -d: -f6)

rm -rf "$INSTALL"
for part in fakehost/stub fakehost/demo fakehost/oracle fakehost/lib conformance/reference; do
  mkdir -p "$INSTALL/$(dirname "$part")"
  cp -R "$source/$part" "$INSTALL/$part"
done
chmod -R a+rX,go-w "$INSTALL"
chmod 755 "$INSTALL/fakehost/stub/bin/claude" "$INSTALL/fakehost/demo/familiar-demo.js"

# Written as the account itself, so that nothing in its home folder can point root at another file.
runuser -u "$ACCOUNT" -- sh -eu -c '
  mkdir -p "$1/.local/bin"
  ln -sfn "$2/fakehost/stub/bin/claude" "$1/.local/bin/claude"
  ln -sfn "$2/fakehost/demo/familiar-demo.js" "$1/.local/bin/familiar-demo"
  grep -qs ".local/bin" "$1/.profile" || printf "%s\n" "export PATH=\"\$HOME/.local/bin:\$PATH\"" >> "$1/.profile"
  : > "$1/.familiar-demo"
' sh "$home" "$INSTALL"

echo "$ACCOUNT is ready. As that user: familiar-demo seed states"
