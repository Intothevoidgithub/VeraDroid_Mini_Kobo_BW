# SPDX-License-Identifier: GPL-3.0-or-later
"""Turn the upstream Mini ramdisk and SquashFS into the Kobo ext4 installer input."""

import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import stat
import struct
import subprocess
import tarfile
import tempfile
from zipfile import ZipFile


def sha256(source: Path) -> str:
    digest = hashlib.sha256()
    with source.open("rb") as data:
        for block in iter(lambda: data.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def archive_path(name: str) -> PurePosixPath:
    path = PurePosixPath(name)
    if path.is_absolute() or ".." in path.parts or any(ord(char) < 32 for char in name):
        raise ValueError(f"Unsafe path in the Mini archive: {name!r}")
    return path


def unpack_system(seven_zip: str, image: Path, destination: Path):
    listing = subprocess.run(
        [seven_zip, "l", "-ba", "-slt", str(image)], check=True, capture_output=True, text=True
    ).stdout
    entries = {}
    for record in listing.strip().split("\n\n"):
        fields = dict(line.split(" = ", 1) for line in record.splitlines() if " = " in line)
        path = archive_path(fields["Path"])
        mode = fields["Mode"]
        if not path.parts or path in entries or not mode or mode[0] not in "d-l":
            raise ValueError(f"Unexpected SquashFS entry: {path}")
        entries[path] = fields
    for path in entries:
        for parent in path.parents:
            if parent in entries and not entries[parent]["Mode"].startswith("d"):
                raise ValueError(f"Non-directory ancestor in the Mini SquashFS: {parent}")
    subprocess.run(
        [seven_zip, "x", "-y", "-snl", f"-o{destination}", str(image)], check=True, stdout=subprocess.DEVNULL
    )
    return entries


def write_system(tar: tarfile.TarFile, source: Path, entries) -> None:
    extraction_prefix = f"{source}/"
    for path, fields in entries.items():
        file = source.joinpath(*path.parts)
        metadata = file.lstat()
        entry = tarfile.TarInfo(f"./system/{path}")
        entry.uid = int(fields["User ID"])
        entry.gid = int(fields["Group ID"])
        entry.mode = stat.S_IMODE(metadata.st_mode)
        entry.mtime = int(metadata.st_mtime)
        kind = fields["Mode"][0]
        if kind == "d" and stat.S_ISDIR(metadata.st_mode):
            entry.type = tarfile.DIRTYPE
            tar.addfile(entry)
        elif kind == "l" and stat.S_ISLNK(metadata.st_mode):
            entry.type = tarfile.SYMTYPE
            entry.linkname = os.readlink(file)
            # 7-Zip anchors absolute links inside the extraction root on the host.
            if entry.linkname.startswith(extraction_prefix):
                entry.linkname = entry.linkname[len(extraction_prefix) - 1:]
            tar.addfile(entry)
        elif kind == "-" and stat.S_ISREG(metadata.st_mode) and metadata.st_size == int(fields["Size"]):
            entry.size = metadata.st_size
            with file.open("rb") as data:
                tar.addfile(entry, data)
        else:
            raise ValueError(f"Wrong file type or size after extracting Mini: {path}")


def profile_matches_apk(profile: Path, apk: Path) -> bool:
    data = profile.read_bytes()
    if data[:8] != b"pro\0" + b"001\0" or len(data) < 10:
        return False
    # Nougat profiles use a ZIP CRC for each profiled DEX, including split DEX files.
    count, = struct.unpack_from("<H", data, 8)
    offset = 10
    with ZipFile(apk) as archive:
        for _ in range(count):
            if offset + 10 > len(data):
                return False
            key_size, methods, classes, crc = struct.unpack_from("<HHHI", data, offset)
            offset += 10
            key = data[offset:offset + key_size]
            offset += key_size + 2 * (methods + classes)
            if key == b"base.apk":
                dex = "classes.dex"
            elif re.fullmatch(rb"base\.apk:classes\d+\.dex", key):
                dex = key.split(b":", 1)[1].decode("ascii")
            else:
                return False
            if dex not in archive.namelist() or archive.getinfo(dex).CRC != crc:
                return False
    return count > 0 and offset == len(data)


def build_mini_rootfs(source: Path, manifest: Path, target: Path, seven_zip: str,
                      weread_apk=None) -> str:
    release = json.loads(manifest.read_text())
    build = release["build"]
    if not isinstance(build, str) or not re.fullmatch(r"\d+\.\d+\.\d+", build):
        raise ValueError("Invalid Mini build number in the release manifest")
    if sha256(source) != release["families"]["pw6"]["sha256"]:
        raise ValueError("Mini bundle does not match the PW6 checksum in the release manifest")

    with tempfile.TemporaryDirectory(dir=target.parent) as directory:
        work = Path(directory)
        ramdisk = work / "ramdisk.tar.gz"
        system = work / "system.sqsh"
        with tarfile.open(source, "r:gz") as bundle:
            for name, output in (("veradroid-mini-rootfs.tar.gz", ramdisk), ("system.sqsh", system)):
                member = bundle.getmember(f"veradroid-mini/{name}")
                if not member.isfile():
                    raise ValueError(f"Mini bundle member must be a regular file: {name}")
                with bundle.extractfile(member) as stream, output.open("wb") as out:
                    shutil.copyfileobj(stream, out)
        contents = (work / "system").resolve()
        entries = unpack_system(seven_zip, system, contents)
        profile = contents / "etc/veradroid/profiles/com.tencent.weread.eink/primary.prof"
        if weread_apk is not None and profile.is_file() and profile_matches_apk(profile, weread_apk):
            (target.parent / "MINI_PROFILE_APK_SHA256").write_text(sha256(weread_apk) + "\n")
        with tarfile.open(ramdisk, "r:gz") as skeleton, tarfile.open(target, "w:gz", compresslevel=3) as rootfs:
            for entry in skeleton:
                path = archive_path(entry.name)
                if path.parts[:1] == ("system",) and path.parts != ("system",):
                    raise ValueError("The Mini ramdisk already contains Android system files")
                if entry.isfile():
                    with skeleton.extractfile(entry) as data:
                        rootfs.addfile(entry, data)
                else:
                    rootfs.addfile(entry)
            write_system(rootfs, contents, entries)
    return build
