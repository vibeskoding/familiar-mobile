#!/bin/sh
# Captures what the phone sends over the workstation's hotspot (TE-125, TE-160, demo step 1.14). A person runs it, as
# root, because tcpdump needs it:
#   sudo sh fakehost/capture/hotspot-capture.sh <interface> <file.pcap> [seconds]
# It ends by itself after `seconds` (default 900), or with Ctrl-C, and leaves no process. Read the result with
#   node fakehost/capture/pcap.js <file.pcap> --allow <test host> --allow <update host> --dns <the hotspot's resolver>
set -eu

DEFAULT_SECONDS=900

[ "$#" -ge 2 ] || { echo "usage: hotspot-capture.sh <interface> <file.pcap> [seconds]" >&2; exit 64; }
interface=$1
file=$2
seconds=${3:-$DEFAULT_SECONDS}
case "$seconds" in
  '' | *[!0-9]*) echo "seconds must be a whole number" >&2; exit 64 ;;
esac
[ -e "/sys/class/net/$interface" ] || { echo "no such interface: $interface" >&2; exit 64; }

status=0
timeout --foreground --signal=INT "$seconds" tcpdump -i "$interface" -s 0 -U -w "$file" || status=$?
# 124 is the time running out, which is how a capture normally ends.
[ "$status" -eq 124 ] && status=0
exit "$status"
