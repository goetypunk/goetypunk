"""Build one launcher-free Modrinth pack under the PCL ZIP and MRPACK filenames."""

import argparse
from datetime import datetime, timezone
import filecmp
import shutil
import json
import re
import tempfile
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parent
SRC = ROOT / "src"
INDEX = SRC / "modrinth.index.json"
OUT = ROOT.parent / "dist" / "goetypunk"
OVERRIDE_DIRS = ("overrides", "client-overrides", "server-overrides")


def release_version(current, bump):
    if not re.fullmatch(r"(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)", current):
        raise ValueError(f"无效的整合包版本号 {current!r}")
    major, minor, patch = map(int, current.split("."))
    if bump == "minor":
        return f"{major}.{minor + 1}.0"
    if bump == "patch":
        return f"{major}.{minor}.{patch + 1}"
    return current


def prepare_index(bump):
    index = json.loads(INDEX.read_bytes())
    old = index["versionId"]
    new = release_version(old, bump)
    prefix = f"{index['name']} {old} "
    if not index["summary"].startswith(prefix):
        raise ValueError(f"清单摘要应以 {prefix!r} 开头")
    if not bump and index.get("versionNumber") != old:
        raise ValueError("versionNumber 与 versionId 不一致")
    index["summary"] = index["summary"].replace(prefix, f"{index['name']} {new} ", 1)
    index["versionId"] = index["versionNumber"] = new
    data = (json.dumps(index, ensure_ascii=False, indent=2) + "\n").encode("utf-8")
    return new, data


def preserve_previous(files):
    """Keep the original ZIP and MRPACK together when rebuilding a version."""
    pairs = [(p, OUT / p.name) for p in files]
    previous = [(p, old) for p, old in pairs if old.is_file()]
    if not any(not filecmp.cmp(p, old, shallow=False) for p, old in previous):
        return
    history = OUT / "历史版本"
    history.mkdir(exist_ok=True)
    stamp = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%SZ")
    saved = Path(tempfile.mkdtemp(prefix=f"{files[0].stem}-{stamp}-", dir=history))
    for _, old in previous:
        copy = saved / old.name
        shutil.copy2(old, copy)
        if not filecmp.cmp(old, copy, shallow=False):
            raise OSError(f"历史版本备份校验失败，停止发布 {old.name}")
    print(f"同版本旧文件已独立保存至 {saved}")


def verify_direct_pack(archive, index):
    """PCL detects Modrinth packs by the root manifest. Check bundled and downloaded files."""
    names = archive.namelist()
    if INDEX.name not in names or not any(name.startswith("overrides/") for name in names):
        raise ValueError("整合包根目录缺少 modrinth.index.json 或 overrides/")
    if len(set(names)) != len(names) or json.loads(archive.read(INDEX.name)) != index:
        raise ValueError("整合包条目重复或清单与源码不同")
    if not index.get("dependencies", {}).get("minecraft"):
        raise ValueError("整合包清单缺少 Minecraft 版本")
    for name in names:
        if name != INDEX.name and name.partition("/")[0] not in OVERRIDE_DIRS:
            raise ValueError(f"整合包根目录有多余文件 {name}")
    for name in names + [entry["path"] for entry in index["files"]]:
        filename = name.replace("\\", "/").rsplit("/", 1)[-1].casefold()
        if filename.endswith((".exe", ".msi", ".mrpack")) or filename == "modpack.zip":
            raise ValueError(f"整合包不应包含启动器或嵌套整合包，检查 {name}")


def build(bump=None):
    version, manifest = prepare_index(bump)
    if not (SRC / "overrides").is_dir():
        raise ValueError("缺少 overrides 目录")
    OUT.mkdir(parents=True, exist_ok=True)
    stem = f"诡厄朋克-{version}-goetypunk"
    with tempfile.TemporaryDirectory(dir=OUT) as staging:
        pack = Path(staging) / f"{stem}.mrpack"
        bundle = Path(staging) / f"{stem}.zip"
        with ZipFile(pack, "w", ZIP_DEFLATED) as inner:
            # A build with unchanged inputs should not create a new archive solely
            # because the generated manifest was stamped with the current time.
            inner.writestr(ZipInfo(INDEX.name), manifest, compress_type=ZIP_DEFLATED)
            for folder in OVERRIDE_DIRS:
                for path in sorted((SRC / folder).rglob("*")):
                    if path.is_file():
                        inner.write(path, path.relative_to(SRC).as_posix())
        with ZipFile(pack) as archive:
            verify_direct_pack(archive, json.loads(manifest))
            if archive.testzip():
                raise ValueError("整合包压缩校验失败")
        shutil.copyfile(pack, bundle)
        if not filecmp.cmp(pack, bundle, shallow=False):
            raise ValueError("PCL ZIP 与 MRPACK 文件内容不同")
        preserve_previous((pack, bundle))
        for path in (pack, bundle):
            dest = OUT / path.name
            if not dest.is_file() or not filecmp.cmp(path, dest, shallow=False):
                path.replace(dest)
            print(dest)
        if bump:
            staged_index = Path(staging) / INDEX.name
            staged_index.write_bytes(manifest)
            staged_index.replace(INDEX)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="打包诡厄朋克。默认重建当前版本。")
    parser.add_argument("--bump", choices=("minor", "patch"), help="minor 新增内容，patch 修复或优化")
    build(parser.parse_args().bump)
