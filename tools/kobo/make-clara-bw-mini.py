#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Assemble the Clara BW Mini installation directory on the host computer."""

from __future__ import annotations

import argparse
import json
from pathlib import Path, PurePosixPath
import shutil
import subprocess
import tarfile
import tempfile
from zipfile import BadZipFile, ZipFile

from clara_bw_mini_rootfs import build_mini_rootfs, sha256


TOP = Path(__file__).resolve().parents[2]
PORT = TOP / "ports/clara-bw"
MANIFEST = PORT / "mini-pw6-0.4.50.json"
HOST_FILES = (
    "bin/audio.primary.kindle.so",
    "bin/e2fsck",
    "bin/ethernet-service-wifi.jar",
    "bin/fbdepth",
    "bin/fbink",
    "bin/fbink-img",
    "bin/hwcomposer.kindle.so",
    "bin/kobo-sdcard",
    "bin/mke2fs",
    "bin/pivot_init",
    "bin/resize2fs",
    "bin/umtprd",
    "bin/vdbtkeys",
    "bin/vdlmk",
    "bin/vdloopdio",
    "bin/vdmkswap",
    "bin/vdnocap",
    "bin/vdsign",
    "bin/vdsqueeze",
    "bin/vdwdhold",
    "bin/vdwifiscan",
    "bin/veradroid-input",
    "fonts/LXGWWenKai-Regular.ttf",
    "fonts/OFL.txt",
    "seed/user0.xml",
)


def copy_host_tools(release: Path, target: Path) -> None:
    expected = json.loads(MANIFEST.read_text())["host_tools"]["sha256"]
    if sha256(release) != expected:
        raise ValueError("Host tools ZIP does not match the pinned SHA-256")
    prefix = PurePosixPath(".adds/Veradroid-Libra2")
    with ZipFile(release) as archive:
        for relative in HOST_FILES:
            output = target / relative
            output.parent.mkdir(exist_ok=True)
            with archive.open(str(prefix / relative)) as source, output.open("wb") as stream:
                shutil.copyfileobj(source, stream)
            output.chmod(0o755 if output.parent.name == "bin" else 0o644)


def verify_rootfs(source: Path) -> None:
    with tarfile.open(source, "r:gz") as image:
        for entry in image:
            if entry.name.removeprefix("./") == "system/build.prop" and entry.isfile():
                with image.extractfile(entry) as properties:
                    values = set(properties.read().decode().splitlines())
                if {"ro.product.device=kindle", "ro.build.version.sdk=25"}.issubset(values):
                    return
                break
    raise ValueError("Expected the PW6 Binder 8 Android API 25 rootfs")


def assemble(host_tools: Path, mini_bundle: Path, epd: Path, output: Path,
             seven_zip: str, weread_apk: Path | None) -> None:
    if output.exists() or output.is_symlink():
        raise ValueError("Specify a new output directory")
    bridge = epd.read_bytes()
    if not bridge.startswith(b"\x7fELF\x01\x01") or bridge[18:20] != b"\x28\x00" or b"Clara B&W\0" not in bridge:
        raise ValueError("Expected a Clara BW display bridge built with build-clara-bw-epd.sh")

    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=output.parent) as work:
        device = Path(work) / "install" / ".adds"
        target = device / "Veradroid-ClaraBW-Mini"
        target.mkdir(parents=True)
        copy_host_tools(host_tools, target)
        (target / "bin/veradroid-epd").write_bytes(bridge)
        (target / "bin/veradroid-epd").chmod(0o755)
        shutil.copytree(TOP / "host/kobo/boot", target / "boot")
        shutil.copyfile(TOP / "host/kobo/launch.sh", target / "launch.sh")
        for name in ("LICENSE", "NOTICE", "THIRD_PARTY.md"):
            shutil.copyfile(TOP / name, target / name)

        rootfs = target / "rootfs.tar.gz"
        build = build_mini_rootfs(mini_bundle, MANIFEST, rootfs, seven_zip, weread_apk)
        verify_rootfs(rootfs)
        (target / "CLARA_BW_MINI").touch()
        (target / "CLARA_BW_EXPERIMENTAL").touch()
        (target / "VERSION").write_text(f"0.3.0-clara-bw-mini-{build}\n")
        (target / "apps").mkdir(exist_ok=True)
        quick = PORT / "device/QuickPanel.apk"
        if quick.is_file():
            if sha256(quick) != (target / "boot/QuickPanel.sha256").read_text().strip():
                raise ValueError("Rebuild the panel and its hash together")
            shutil.copyfile(quick, target / "apps/QuickPanel.apk")
        mini_wifi = PORT / "device/MiniWifi.apk"
        if mini_wifi.is_file():
            shutil.copyfile(mini_wifi, target / "apps/MiniWifi.apk")
        if weread_apk is not None:
            shutil.copyfile(weread_apk, target / "apps/WeRead.apk")
        saver_dir = PORT / "device/screensaver"
        if saver_dir.is_dir():
            shutil.copytree(saver_dir, target / "screensaver", dirs_exist_ok=True)

        menu = device / "nm"
        menu.mkdir()
        shutil.copyfile(PORT / "device/mini-menu", menu / "veradroid_clara_bw_mini")
        shutil.copyfile(PORT / "device/mini-entry.sh", target / "mini-entry.sh")
        device.parent.rename(output)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("host_tools_release", type=Path, help="upstream host tools release ZIP")
    parser.add_argument("mini_bundle", type=Path, help="VeraDroid Mini PW6 offline bundle")
    parser.add_argument("output", type=Path, help="new local installation directory")
    parser.add_argument("--epd", required=True, type=Path, help="compiled Clara BW display bridge")
    parser.add_argument("--seven-zip", default="7zz", help="7-Zip executable for SquashFS")
    parser.add_argument("--weread-apk", type=Path, help="optional user-supplied APK for local installation")
    args = parser.parse_args()
    try:
        assemble(args.host_tools_release, args.mini_bundle, args.epd, args.output,
                 args.seven_zip, args.weread_apk)
    except (OSError, ValueError, KeyError, BadZipFile, tarfile.TarError, subprocess.CalledProcessError) as error:
        parser.exit(1, f"{error}\n")


if __name__ == "__main__":
    main()
