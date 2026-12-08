#!/bin/sh
# SPDX-License-Identifier: GPL-3.0-or-later
# Nickel can inherit VD from the full instance that last restarted it.
VD=$(CDPATH= cd -- "$(dirname "$0")" && pwd) || exit 1
[ -f "$VD/CLARA_BW_MINI" ] || exit 1
unset SYS SYSTEM_IMG W VERADROID_DETACHED
VERADROID_NO_AUTOUPDATE=1
export VD VERADROID_NO_AUTOUPDATE
mkdir -p "$VD/logs" || exit 1
printf '[%s] %s from %s\n' "$(date '+%F %T')" "$(cat "$VD/VERSION")" "$VD" >> "$VD/logs/entry.log"
exec sh "$VD/launch.sh" com.tencent.weread.eink
