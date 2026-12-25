#!/usr/bin/env python3
"""
将 gradle.properties 中的 nanxin.versionName / nanxin.versionCode 同步至
iOS (iosApp/Configuration/Config.xcconfig)、HarmonyOS (ohosApp/AppScope/app.json5)
与共享入口默认元数据 (NanxinMultiplatformApp.kt)，实现四端版本号单一真相源。

用法:
  python tools/sync_version.py                # 按 gradle.properties 同步到各端
  python tools/sync_version.py 2.20.0 38      # 一步更新 gradle.properties 并同步到各端
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
GRADLE_PROPS = ROOT / "gradle.properties"
IOS_XCCONFIG = ROOT / "iosApp" / "Configuration" / "Config.xcconfig"
OHOS_APP_JSON = ROOT / "ohosApp" / "AppScope" / "app.json5"
KMP_APP_KT = ROOT / "ui-shared" / "src" / "commonMain" / "kotlin" / "com" / "wild0408" / "nanxinshiguang" / "app" / "NanxinMultiplatformApp.kt"


def read_gradle_version() -> tuple[str, int]:
    text = GRADLE_PROPS.read_text(encoding="utf-8")
    m_name = re.search(r"^nanxin\.versionName=(.+)$", text, re.M)
    m_code = re.search(r"^nanxin\.versionCode=(\d+)$", text, re.M)
    if not m_name or not m_code:
        raise SystemExit("gradle.properties 缺少 nanxin.versionName 或 nanxin.versionCode")
    return m_name.group(1).strip(), int(m_code.group(1).strip())


def update_file(path: Path, replacements: list[tuple[str, str]]) -> bool:
    orig = path.read_text(encoding="utf-8")
    updated = orig
    for pattern, repl in replacements:
        updated = re.sub(pattern, repl, updated, flags=re.M)
    if updated != orig:
        path.write_text(updated, encoding="utf-8")
        return True
    return False


def main() -> int:
    if len(sys.argv) == 3:
        version_name, version_code = sys.argv[1].strip(), int(sys.argv[2].strip())
        update_file(
            GRADLE_PROPS,
            [
                (r"^nanxin\.versionName=.+$", f"nanxin.versionName={version_name}"),
                (r"^nanxin\.versionCode=\d+$", f"nanxin.versionCode={version_code}"),
            ],
        )
    elif len(sys.argv) == 1:
        version_name, version_code = read_gradle_version()
    else:
        raise SystemExit("用法: python tools/sync_version.py [versionName versionCode]")

    targets = [
        (
            IOS_XCCONFIG,
            [
                (r"^APP_VERSION\s*=\s*.+$", f"APP_VERSION = {version_name}"),
                (r"^APP_BUILD\s*=\s*\d+$", f"APP_BUILD = {version_code}"),
            ],
        ),
        (
            OHOS_APP_JSON,
            [
                (r'"versionCode"\s*:\s*\d+', f'"versionCode": {version_code}'),
                (r'"versionName"\s*:\s*"[^"]+"', f'"versionName": "{version_name}"'),
            ],
        ),
        (
            KMP_APP_KT,
            [
                (r'val versionName: String = "[^"]+"', f'val versionName: String = "{version_name}"'),
                (r"val versionCode: Int = \d+", f"val versionCode: Int = {version_code}"),
            ],
        ),
    ]

    for path, repls in targets:
        if path.is_file():
            changed = update_file(path, repls)
            print(f"[{'UPDATED' if changed else 'OK'}] {path.relative_to(ROOT)} -> {version_name} ({version_code})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
