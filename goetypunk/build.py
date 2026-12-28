"""Build the editable mrpack and wrap it with the original PCL files."""

import argparse
import hashlib
import json
import re
import tempfile
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile

ROOT = Path(__file__).resolve().parent
BASE = ROOT / "base" / "诡厄朋克-0.0.12-goetypunk.zip"
BASE_SHA256 = "721079e7d926747bb248fcdb8fe316605b4c024f786221c755abe28e7f99d4c0"
SRC = ROOT / "src"
INDEX = SRC / "modrinth.index.json"
OUT = ROOT.parent / "dist" / "goetypunk"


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


def build(bump=None):
    version, manifest = prepare_index(bump)
    if hashlib.sha256(BASE.read_bytes()).hexdigest() != BASE_SHA256:
        raise ValueError("原始 ZIP 与 0.0.12 基线不一致")
    if not (SRC / "overrides").is_dir():
        raise ValueError("缺少 overrides 目录")
    OUT.mkdir(parents=True, exist_ok=True)
    stem = f"诡厄朋克-{version}-goetypunk"
    with tempfile.TemporaryDirectory(dir=OUT) as staging:
        pack = Path(staging) / f"{stem}.mrpack"
        bundle = Path(staging) / f"{stem}.zip"
        with ZipFile(pack, "w", ZIP_DEFLATED) as inner:
            inner.writestr(INDEX.name, manifest)
            for folder in ("overrides", "client-overrides", "server-overrides"):
                for path in sorted((SRC / folder).rglob("*")):
                    if path.is_file():
                        inner.write(path, path.relative_to(SRC).as_posix())
        with ZipFile(BASE) as original, ZipFile(bundle, "w", ZIP_DEFLATED) as outer:
            outer.write(pack, "modpack.mrpack")
            for name in ("Plain Craft Launcher.exe", "PCL/Setup.ini"):
                outer.writestr(original.getinfo(name), original.read(name))
        with ZipFile(pack) as inner, ZipFile(bundle) as outer:
            if inner.testzip() or outer.testzip() or outer.read("modpack.mrpack") != pack.read_bytes():
                raise ValueError("压缩包校验失败")
        for path in (pack, bundle):
            print(path.replace(OUT / path.name))
        if bump:
            staged_index = Path(staging) / INDEX.name
            staged_index.write_bytes(manifest)
            staged_index.replace(INDEX)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="打包诡厄朋克。默认重建当前版本。")
    parser.add_argument("--bump", choices=("minor", "patch"), help="minor 新增内容，patch 修复或优化")
    build(parser.parse_args().bump)
