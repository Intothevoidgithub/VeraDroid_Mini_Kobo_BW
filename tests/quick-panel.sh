#!/bin/sh
# No device access. Exercise the panel's real FIFO listener against fake sysfs.
set -e
src=$PWD/host/kobo/boot
VD=$(mktemp -d "${TMPDIR:-/tmp}/clara-quick.XXXXXX")
W=$VD/work; SYS=$VD/system; X=$W/kfb; LOG=$VD/events
trap 'if [ -f "$W/quick.pid" ]; then p=$(cat "$W/quick.pid"); kill "$p" 2>/dev/null || :; wait "$p" 2>/dev/null || :; fi; rm -rf "$VD"' EXIT
mkdir -p "$VD/boot" "$SYS/data/system" "$X/quick" "$X/ctl" "$SYS/data/app/com.veradroid.clarapanel-1"
. "$src/lib/kobo.sh"
. "$src/lib/compile.sh"
. "$src/lib/quickpanel.sh"
KOBO_BL_BRIGHT=$VD/light; KOBO_BL_COLOR=$VD/color
echo 45 > "$KOBO_BL_BRIGHT"
echo 6 > "$KOBO_BL_COLOR"
echo 0 > "$VD/wifi"
echo com.veradroid.clarapanel 10012 extra > "$SYS/data/system/packages.list"
cp "$src/QuickPanel.sha256" "$VD/boot/"
apk="$SYS/data/app/com.veradroid.clarapanel-1/base.apk"
chown() { [ "$1" = 0:10012 ]; }
alive() { [ -s "$1" ] && kill -0 "$(cat "$1")" 2>/dev/null; }
kobo_battery_read() { _KB_CAP=97; }
kobo_wifi_enabled() { cat "$VD/wifi"; }
kobo_wifi_set() { echo "$1" > "$VD/wifi"; }
kobo_wifi_ip() { [ "$(cat "$VD/wifi")" = 1 ] && echo 192.168.1.6 || true; }
kobo_wifi_current() { [ "$(cat "$VD/wifi")" = 1 ] && echo 'Test Net' || true; }
vd_timeout() { shift; "$@"; }
mini_wifi_open() { echo picker > "$VD/picker"; }
t() { echo "$*" >> "$LOG"; }
status_write() { touch "$VD/heavy"; }
check() {
    tries=0
    until [ "$(cat "$1" 2>/dev/null)" = "$2" ]; do
        tries=$((tries+1)); [ "$tries" -lt 80 ] || { echo "FAIL: $1 expected $2"; exit 1; }
        sleep 0.025
    done
}
echo wrong > "$apk"
if quick_prepare; then exit 1; fi
[ ! -e "$X/quick/cmd" ]
cp ports/clara-bw/device/QuickPanel.apk "$apk"
quick_prepare
check "$X/quick/status" '45 10 97 0 0 ok 0 0'
printf 'light 68\nwarmth 24\n' > "$X/quick/cmd"
check "$KOBO_BL_BRIGHT" 68; check "$KOBO_BL_COLOR" 0
printf 'light 999\nwarmth 25\nlight -1\nwifi 1\n' > "$X/quick/cmd"
check "$X/quick/status" "$(printf '68 24 97 1 0 ok 0 1\nTest Net')"
printf 'wifi 0\n' > "$X/quick/cmd"
check "$X/quick/status" '68 24 97 0 0 ok 0 0'
printf 'invert 1\n' > "$X/quick/cmd"
check "$X/quick/status" '68 24 97 0 0 ok 1 0'
printf 'invert 0\n' > "$X/quick/cmd"
check "$X/quick/status" '68 24 97 0 0 ok 0 0'
echo settings > "$X/quick/cmd"
check "$VD/picker" picker
touch "$W/sleeping"
quick_dispatch light 99
check "$KOBO_BL_BRIGHT" 68
rm "$W/sleeping"
mkfifo "$X/ctl/cmd"
cat "$X/ctl/cmd" > "$VD/exit" &
echo exit > "$X/quick/cmd"
check "$VD/exit" exit
[ ! -e "$VD/heavy" ]
touch "$VD/DISABLE_QUICK_PANEL"
if quick_open; then exit 1; fi
echo 'PASS: APK hash gate, brightness, warmth, limits, Wi-Fi, picker, sleep, exit, fallback'

