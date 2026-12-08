#!/bin/sh
# SPDX-License-Identifier: GPL-3.0-or-later
set -eu

TOP=$(CDPATH= cd -- "$(dirname "$0")/../.." && pwd -P)
ZIG=${ZIG:-zig}
FBINK_DIR=${FBINK_DIR:?Set FBINK_DIR to a Clara BW-capable FBInk checkout with submodules}
OUT=${1:-$TOP/build/clara-bw-host/veradroid-epd}
mkdir -p "$(dirname "$OUT")"
temp=$(mktemp "$OUT.XXXXXX")
trap 'rm -f "$temp"' 0
trap 'exit 1' HUP INT TERM

"$ZIG" cc -target arm-linux-musleabihf -mcpu=cortex_a53 -static -O2 -s -pthread \
    -DFBINK_FOR_KOBO -DFBINK_MINIMAL -DFBINK_WITH_IMAGE -DFBINK_WITH_DRAW \
    -I "$TOP/display" -I "$FBINK_DIR" -I "$FBINK_DIR/i2c-tools/include" \
    "$TOP/display/legacy/epd.c" "$FBINK_DIR/fbink.c" \
    "$FBINK_DIR/qimagescale/qimagescale.c" "$FBINK_DIR/i2c-tools/lib/smbus.c" \
    -lm -o "$temp"
if ! LC_ALL=C strings "$temp" | grep -qx 'Clara B&W'; then
    echo 'The compiled FBInk lacks Clara BW device recognition.' >&2
    exit 1
fi
chmod 755 "$temp"
mv -f "$temp" "$OUT"
