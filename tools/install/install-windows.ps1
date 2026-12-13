# SPDX-License-Identifier: GPL-3.0-or-later
# One-click installer for VeraDroid Mini (Kobo Clara BW) on Windows (PowerShell).
# Usage:
#   .\install-windows.ps1 [-WeReadApk "C:\path\to\WeRead.apk"] [-KoboDrive "E:"]

param(
    [string]$WeReadApk = "",
    [string]$KoboDrive = ""
)

$ErrorActionPreference = "Stop"
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$SrcAdds = Join-Path $ScriptDir ".adds"

if (-not (Test-Path (Join-Path $SrcAdds "Veradroid-ClaraBW-Mini"))) {
    Write-Error "未在当前目录找到 .adds\Veradroid-ClaraBW-Mini，请先完整解压 Release 压缩包后再运行。"
    exit 1
}

if (-not $KoboDrive) {
    $vol = Get-Volume | Where-Object { $_.FileSystemLabel -eq "KOBOeReader" -and $_.DriveLetter } | Select-Object -First 1
    if ($vol) {
        $KoboDrive = "$($vol.DriveLetter):"
    }
}

if (-not $KoboDrive -or -not (Test-Path (Join-Path $KoboDrive ".kobo"))) {
    Write-Error "未检测到 KOBOeReader 盘符。请先用 USB 连接 Kobo Clara BW 并点击「连接」，或传入 -KoboDrive E: 指定盘符。"
    exit 1
}

$DstAdds = Join-Path $KoboDrive ".adds"
if (-not (Test-Path (Join-Path $DstAdds "nm"))) {
    Write-Warning "未检测到 $DstAdds\nm（NickelMenu），请确认设备已先安装 NickelMenu。"
}

Write-Host "==> 目标设备：$KoboDrive"
New-Item -ItemType Directory -Force -Path (Join-Path $DstAdds "nm"), (Join-Path $DstAdds "Veradroid-ClaraBW-Mini") | Out-Null

Write-Host "==> 正在复制 VeraDroid Clara BW Mini 到 Kobo..."
Copy-Item -Path (Join-Path $SrcAdds "nm\*") -Destination (Join-Path $DstAdds "nm") -Recurse -Force
Copy-Item -Path (Join-Path $SrcAdds "Veradroid-ClaraBW-Mini\*") -Destination (Join-Path $DstAdds "Veradroid-ClaraBW-Mini") -Recurse -Force

$AppsDir = Join-Path $DstAdds "Veradroid-ClaraBW-Mini\apps"
if ($WeReadApk) {
    if (-not (Test-Path $WeReadApk)) {
        Write-Error "指定的微信读书 APK 不存在：$WeReadApk"
        exit 1
    }
    Write-Host "==> 正在放入微信读书官方 APK -> $AppsDir\WeRead.apk"
    New-Item -ItemType Directory -Force -Path $AppsDir | Out-Null
    Copy-Item -Path $WeReadApk -Destination (Join-Path $AppsDir "WeRead.apk") -Force
}

Write-Host ""
Write-Host "安装文件已全部写入完成！" -ForegroundColor Green
if (-not $WeReadApk -and -not (Test-Path (Join-Path $AppsDir "WeRead.apk")) -and -not (Test-Path (Join-Path $AppsDir "WeRead.apk.installed"))) {
    Write-Host "下一步：请把纯官方「微信读书墨水屏版」APK 重命名为 WeRead.apk，放进：$AppsDir\WeRead.apk" -ForegroundColor Yellow
}
Write-Host "完成后请安全弹出 USB，在 Kobo 的 NickelMenu 里点击「Mini - 微信读书」即可首次建盘并启动。"
