#!/bin/sh
# Run from the repository root. No device access.
set -e
root=$PWD/host/kobo/boot
VD=$(mktemp -d "${TMPDIR:-/tmp}/mini-host.XXXXXX")
trap 'rm -rf "$VD"' EXIT
W=$VD/work; SYS=$VD/sys; X=$W/kfb; LOG=$VD/test.log
mkdir -p "$X" "$SYS" "$VD/logs"
. "$root/lib/settings.sh"
. "$root/lib/sleep.sh"
. "$root/lib/afterboot.sh"
kobo_is_clara_bw() { return 0; }
kobo_is_clara_mini() { return 0; }
settings_defaults
[ "$SLEEP_TIMEOUT" = 900 ] && [ "$HALL_COVER" = 1 ] || exit 1
[ "$HEAP_START/$HEAP_MAXFREE/$VM_SWAPPINESS" = 12m/12m/60 ]
[ "$G_EB_M:$G_BACK_EXCLUDE" = back:none ]
[ "$KFB_HZ" = 20 ]
MINI_UPTIME_FILE=$W/clock
t() { echo "$*" >> "$LOG"; }
mini_standby_log() { t "$*"; }
sleeps=0
kobo_enter_sleep() { sleeps=$((sleeps+1)); }
set_clock() { printf '%s.00 0.00\n' "$1" > "$MINI_UPTIME_FILE"; }
set_input() { printf 'active=%s ms=%s\n' "$1" "$2" > "$W/input.state"; }
set_clock 340000
mini_idle_reset
echo 340080.00 > "$W/mini.launch.ready"
set_input 0 340000000
set_clock 340979
mini_idle_check 900
[ "$sleeps:$mini_idle_wait" = 0:1 ]
set_input 1 340979000
set_clock 341982
mini_idle_check 900
[ "$sleeps" = 0 ]
set_input 0 341982000
set_clock 342881
mini_idle_check 900
[ "$sleeps:$mini_idle_wait" = 0:1 ]
# A background poke must not restart the hardware timer.
touch "$W/lastinput" "$X/lasttouch"
set_clock 342882
mini_idle_check 900
[ "$sleeps" = 1 ]
set_clock 352882
mini_idle_reset
mini_idle_check 900
[ "$sleeps" = 1 ]
set_clock 353782
mini_idle_check 0
[ "$sleeps" = 1 ]
mini_idle_check 900
[ "$sleeps" = 2 ]
set_input 0 5000000000
set_clock 5000900
mini_idle_check 900
[ "$sleeps" = 3 ]
set_input 0 corrupted
mini_idle_check 900
[ "$sleeps" = 3 ]
alive() { [ -e "$1" ]; }
audio_active() { return 1; }
mkdir "$W/weread.prof.lock"
if sleep_freeze_busy; then exit 1; fi
touch "$W/installing"
sleep_freeze_busy
echo 'PASS: idle boundary, hold, wake, long uptime, invalid state, stale lock, live transfer'
odex_filter() { echo speed-profile; }
touch "$VD/COMPILE_WEREAD_ONCE"
mini_compile_weread_once
[ ! -f "$VD/COMPILE_WEREAD_ONCE" ]
[ ! -e "$W/mini.compiling" ]
echo 'PASS: no repeated compilation'
# Point only the launch clock at a fixture on non-Linux hosts.
sed 's|/proc/uptime|"$MINI_UPTIME_FILE"|g' "$root/lib/afterboot.sh" > "$W/test-launch.sh"
. "$W/test-launch.sh"
echo "$VD" > "$W/instance"
touch "$W/pid"
pkg_installed() { return 0; }
compile_keep_cleanup() { :; }
input_launch_uncap() { :; }
vd_in() { echo mock; }
vd_timeout() {
    echo binder >> "$W/launch"
    case "$*" in *'i32 268435456 i32 -1 s16 com.tencent.weread.eink s16 com.tencent.weread.LauncherActivity '*) ;; *) return 1 ;; esac
    [ "$mode" != failed ] || return 1
    echo 'Result: Parcel(00000000 00000002 )'
}
busybox() { echo am >> "$W/launch"; }
pidof() { [ "$mode" = existing ]; }
sleep() { tick=$((tick+1)); set_clock "$tick"; }
mini_weread_ready() { result=$1; }
mini_weread_focused() { [ "$tick" -ge "$focus" ]; }
launch_test() {
    mode=$1; focus=$2; tick=0; result=
    set_clock "$tick"; : > "$W/launch"
    mini_open_weread
    [ "$result" = "$3" ]
    [ "$(paste -sd ',' "$W/launch")" = "$4" ]
}
launch_test existing 0 already-focused ''
launch_test existing 2 window-focused ''
launch_test new 1 window-focused binder
launch_test failed 2 window-focused binder,am
launch_test delayed 14 window-focused binder,am
echo 'PASS: existing window, pending launch, Binder, immediate and delayed fallback'

