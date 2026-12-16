# SPDX-License-Identifier: GPL-3.0-or-later
# The independent panel gets a private, limited command channel. Never share
# the launcher's control FIFO, its directory, or the Android system UID.
quick_snapshot() {
    local val warm radio inv conn=0 ssid= ip= tmp busy=0
    [ -p "$X/quick/cmd" ] || return 1
    read -r val < "$KOBO_BL_BRIGHT" || [ -n "$val" ] || return 1
    read -r warm < "$KOBO_BL_COLOR" || [ -n "$warm" ] || return 1
    case "$val:$warm" in :*|*:|*[!0-9:]*) return 1 ;; esac
    [ "$warm" -le "$KOBO_BL_COLOR_MAX" ] || warm=$KOBO_BL_COLOR_MAX
    warm=$(( ( (KOBO_BL_COLOR_MAX - warm) * 24 + KOBO_BL_COLOR_MAX / 2 ) / KOBO_BL_COLOR_MAX ))
    kobo_battery_read
    radio=$(kobo_wifi_enabled)
    inv=$(sed -n 's/^KFB_INVERT=\([01]\)$/\1/p' "$X/settings" 2>/dev/null | tail -n 1)
    [ "$inv" = 1 ] || inv=0
    { alive "$W/quick.wifi.pid" || alive "$W/sleep.wifi.pid"; } && busy=1
    [ "${1:-}" != done ] || busy=0
    if [ "$radio" = 1 ] && [ "$busy" = 0 ]; then
        ip=$(kobo_wifi_ip 2>/dev/null || true)
        if [ -n "$ip" ]; then
            conn=1
            ssid=$(kobo_wifi_current 2>/dev/null | tr -d '\r\n' || true)
        fi
    fi
    tmp=$(mktemp "$X/quick/.state.XXXXXX") || return 1
    if { printf '%s %s %s %s %s %s %s %s\n' "$val" "$warm" "$_KB_CAP" "$radio" "$busy" "${2:-ok}" "$inv" "$conn"; [ -n "$ssid" ] && printf '%s\n' "$ssid" || true; } > "$tmp" &&
       chmod 0644 "$tmp" && mv -f "$tmp" "$X/quick/status"; then return 0; fi
    rm -f "$tmp"
    return 1
}

quick_wifi() {
    local result=ok
    if kobo_wifi_set "$1"; then
        hostnet_write 2>/dev/null || true
        [ "$1" != 1 ] || dns_apply 2>/dev/null || true
    else
        result=error
    fi
    wifi_ui_status_write 2>/dev/null || true
    quick_snapshot done "$result" || true
}

quick_dispatch() {
    [ ! -f "$W/sleeping" ] || return 0
    case "$1" in
        light|warmth)
            case "$2" in ''|*[!0-9]*|0[0-9]*|????*) return 1 ;; esac
            if [ "$1" = light ]; then
                [ "$2" -le 100 ] && kobo_light_set "$2"
            else
                [ "$2" -le 24 ] && kobo_warmth_set "$2"
            fi ;;
        wifi)
            case "$2" in 0|1) ;; *) return 1 ;; esac
            alive "$W/quick.wifi.pid" && return 0
            quick_wifi "$2" 6>&- </dev/null >>"$LOG" 2>&1 &
            echo $! > "$W/quick.wifi.pid" ;;
        settings)
            if ! alive "$W/quick.wifi.pid"; then
                mini_wifi_open 6>&- </dev/null >>"$LOG" 2>&1 &
            fi ;;
        invert)
            case "$2" in 0|1) ;; *) return 1 ;; esac
            if type settings_conf_set >/dev/null 2>&1; then
                settings_conf_set KFB_INVERT "$2" || true
            fi
            if type settings_load >/dev/null 2>&1; then
                settings_load 2>/dev/null || true
                type settings_publish >/dev/null 2>&1 && settings_publish 2>/dev/null || true
            else
                KFB_INVERT=$2
                printf 'KFB_INVERT=%s\n' "$2" > "$X/settings" 2>/dev/null || true
            fi
            if type epd_send >/dev/null 2>&1; then
                epd_send SET "${KFB_CONTRAST:-1.25}" "${KFB_DITHER:-0}" "${KFB_FLASH:-6}" "$2" \
                    "${KFB_MODE:-1}" "${KFB_SETTLE:-25}" "${KFB_LIGHTF:-0}" "${KFB_DARKEN:-0}"
                epd_send FULL
            fi
            quick_snapshot || true ;;
        exit)
            [ -p "$X/ctl/cmd" ] || return 1
            vd_timeout 2 sh -c 'echo exit > "$1"' sh "$X/ctl/cmd" ;;
        *) return 1 ;;
    esac
}

quick_prepare() {
    local uid dir expected actual op arg
    [ -d "$X/quick" ] && [ ! -L "$X/quick" ] || return 1
    if ! alive "$W/quick.pid"; then
        uid=$(awk '$1=="com.veradroid.clarapanel" {print $2; exit}' "$SYS/data/system/packages.list" 2>/dev/null)
        case "$uid" in ''|*[!0-9]*) return 1 ;; esac
        [ "$uid" -ge 10000 ] || return 1
        dir=$(app_dir com.veradroid.clarapanel) || return 1
        read -r expected < "$VD/boot/QuickPanel.sha256" || return 1
        actual=$(sha256sum "$SYS/data/app/$dir/base.apk" 2>/dev/null) || return 1
        [ "${actual%% *}" = "$expected" ] || { t 'mini: quick panel APK mismatch'; return 1; }
        [ -p "$X/quick/cmd" ] || mkfifo -m 0600 "$X/quick/cmd" || return 1
        chown "0:$uid" "$X/quick" "$X/quick/cmd" && chmod 0750 "$X/quick" &&
            chmod 0620 "$X/quick/cmd" || return 1
        # One blocking read after first use. No status polling while reading.
        exec 6<>"$X/quick/cmd" || return 1
        (
            while read -r op arg <&6; do
                quick_dispatch "$op" "$arg" || true
            done
        ) </dev/null 3>&- >>"$LOG" 2>&1 &
        echo $! > "$W/quick.pid"
        exec 6>&-
    fi
    quick_snapshot
}

quick_open() {
    local result prefix
    [ ! -e "$VD/DISABLE_QUICK_PANEL" ] && quick_prepare || return 1
    prefix=$(vd_in 2>/dev/null) || return 1
    [ -n "$prefix" ] || return 1
    result=$(vd_timeout 5 $prefix /system/bin/service call activity 3 \
        null i32 -1 i32 -1 i32 0 i32 -1 i32 335544320 i32 -1 \
        s16 com.veradroid.clarapanel s16 com.veradroid.clarapanel.QuickPanel \
        i32 0 i32 0 i32 0 i32 0 i32 -2 i32 -1 \
        i32 -1 null i32 -1 i32 -1 i32 0 i32 0 i32 0 2>&1) || return 1
    case "$result" in
        *'Result: Parcel(00000000 0000000'[0-3]*) t 'mini: quick panel launch accepted'; return 0 ;;
        *) t "mini: quick panel unavailable ($result)"; return 1 ;;
    esac
}

