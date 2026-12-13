#!/bin/sh
# SPDX-License-Identifier: GPL-3.0-or-later
# One-click installer for VeraDroid Mini (Kobo Clara BW) on macOS / Linux.
# Usage:
#   sh install-macos.sh [WeRead.apk] [KOBO_MOUNT_PATH]

set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname "$0")" && pwd)
SRC_ADDS="$SCRIPT_DIR/.adds"
if [ ! -d "$SRC_ADDS/Veradroid-ClaraBW-Mini" ]; then
    echo "错误：未在当前目录找到 .adds/Veradroid-ClaraBW-Mini，请先完整解压 Release 压缩包后再运行。" >&2
    exit 1
fi

WEREAD_APK=${1:-}
KOBO_VOL=${2:-}

if [ -z "$KOBO_VOL" ]; then
    for cand in /Volumes/KOBOeReader "/media/$USER/KOBOeReader" "/run/media/$USER/KOBOeReader"; do
        if [ -d "$cand/.kobo" ]; then
            KOBO_VOL=$cand
            break
        fi
    done
fi

if [ -z "$KOBO_VOL" ] || [ ! -d "$KOBO_VOL/.kobo" ]; then
    echo "错误：未检测到 Kobo USB 磁盘（默认查找 /Volumes/KOBOeReader）。" >&2
    echo "请先用 USB 连接 Kobo Clara BW 并在设备上点击「连接」，或手动指定路径：" >&2
    echo "  sh install-macos.sh /path/to/WeRead.apk /Volumes/KOBOeReader" >&2
    exit 1
fi

if [ ! -d "$KOBO_VOL/.adds/nm" ]; then
    echo "提示：未检测到 $KOBO_VOL/.adds/nm（NickelMenu）。"
    echo "请确认设备已先安装 NickelMenu，否则重启后不会出现「Mini - 微信读书」菜单入口。"
fi

echo "==> 目标设备：$KOBO_VOL"
mkdir -p "$KOBO_VOL/.adds/nm" "$KOBO_VOL/.adds/Veradroid-ClaraBW-Mini"

echo "==> 正在写入 VeraDroid Clara BW Mini（自动过滤 macOS ._ 隐藏文件）..."
export COPYFILE_DISABLE=1
rsync -a --exclude='._*' --exclude='.DS_Store' "$SRC_ADDS/nm/" "$KOBO_VOL/.adds/nm/"
rsync -a --exclude='._*' --exclude='.DS_Store' "$SRC_ADDS/Veradroid-ClaraBW-Mini/" "$KOBO_VOL/.adds/Veradroid-ClaraBW-Mini/"

if [ -n "$WEREAD_APK" ]; then
    if [ ! -f "$WEREAD_APK" ]; then
        echo "错误：指定的微信读书 APK 不存在：$WEREAD_APK" >&2
        exit 1
    fi
    echo "==> 正在放入微信读书官方 APK -> .adds/Veradroid-ClaraBW-Mini/apps/WeRead.apk"
    mkdir -p "$KOBO_VOL/.adds/Veradroid-ClaraBW-Mini/apps"
    cp -f "$WEREAD_APK" "$KOBO_VOL/.adds/Veradroid-ClaraBW-Mini/apps/WeRead.apk"
fi

# Clean any stray AppleDouble dotfiles inside target directory
find "$KOBO_VOL/.adds/Veradroid-ClaraBW-Mini" "$KOBO_VOL/.adds/nm" \( -name '._*' -o -name '.DS_Store' \) -delete 2>/dev/null || true
sync

echo ""
echo "✅ 安装文件已全部写入并同步！"
if [ -z "$WEREAD_APK" ] && [ ! -f "$KOBO_VOL/.adds/Veradroid-ClaraBW-Mini/apps/WeRead.apk" ] && [ ! -f "$KOBO_VOL/.adds/Veradroid-ClaraBW-Mini/apps/WeRead.apk.installed" ]; then
    echo "⚠️  下一步：请把纯官方「微信读书墨水屏版」APK 重命名为 WeRead.apk，放进："
    echo "    $KOBO_VOL/.adds/Veradroid-ClaraBW-Mini/apps/WeRead.apk"
fi
echo "👉 完成后请安全弹出 USB，在 Kobo 的 NickelMenu 里点击「Mini - 微信读书」即可首次建盘并启动。"
