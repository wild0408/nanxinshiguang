"""Reject duplicate app types across DEX files, including Kotlin file facades."""
from argparse import ArgumentParser
from pathlib import Path
from struct import unpack_from
from zipfile import ZipFile


def descriptors(data: bytes):
    if not data.startswith(b"dex\n"):
        raise ValueError("Expected standard Android DEX")
    # Offsets into the string_ids, type_ids and class_defs tables.
    def uint(offset):
        return unpack_from("<I", data, offset)[0]

    strings, types = uint(60), uint(68)
    count, classes = uint(96), uint(100)
    for index in range(count):
        type_id = uint(classes + 32 * index)
        string_id = uint(types + 4 * type_id)
        start = uint(strings + 4 * string_id)
        # Skip the ULEB128 UTF-16 length prefix before the MUTF-8 descriptor.
        while data[start] & 0x80:
            start += 1
        start += 1
        yield data[start:data.index(b"\x00", start)]


def verify(path: Path):
    owners = {}
    errors = []
    with ZipFile(path) as apk:
        for name in apk.namelist():
            if not (name.startswith("classes") and name.endswith(".dex")):
                continue
            for desc in descriptors(apk.read(name)):
                if not desc.startswith(b"Lcom/wild0408/nanxinshiguang/"):
                    continue
                if desc in owners:
                    errors.append(f"{desc!r} in {owners[desc]} and {name}")
                owners[desc] = name
    if not owners:
        raise SystemExit(f"{path}: no app classes found, use a debug APK")
    if errors:
        raise SystemExit("\n".join(errors))
    print(f"{path}: verified {len(owners)} unique app classes")


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    verify(parser.parse_args().apk)
