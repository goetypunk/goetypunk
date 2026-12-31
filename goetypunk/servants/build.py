"""Rebuild the gameplay class of the bundled 1.6.0 mod with its Forge SRG compile libraries."""
import argparse
import hashlib
import io
import os
from pathlib import Path
import subprocess
import tempfile
from zipfile import ZipFile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
ORIGINAL = "goetypunk_servants-1.6.0.jar"
OUTPUT = ROOT / "src/overrides/mods/goetypunk_servants-1.6.1.jar"
GAMEPLAY = "com/goetypunk/servants/GoetyPunkGameplay.class"


def build(libs, guava):
    with ZipFile(ROOT / "base/诡厄朋克-0.0.12-goetypunk.zip") as base:
        with ZipFile(io.BytesIO(base.read("modpack.mrpack"))) as pack:
            data = pack.read("overrides/mods/" + ORIGINAL)
    if hashlib.sha256(data).hexdigest() != "434da627dfef8c96ac998536dd2970290ce0a159f48eb6e5bd304a5f28c06533":
        raise ValueError("Unexpected servants base version")
    if not (libs / "mc-srg.jar").is_file() or not guava.is_file():
        raise FileNotFoundError("Pass the servants_lib directory and a Guava JAR")
    compiler = Path(os.environ["JAVA_HOME"]) / "bin/javac" if "JAVA_HOME" in os.environ else "javac"
    with tempfile.TemporaryDirectory(dir=HERE) as tmp:
        subprocess.run([compiler, "-proc:none", "--release", "17", "-encoding", "UTF-8",
                        "-d", tmp, "-classpath", os.pathsep.join(map(str, (libs / "*", guava))),
                        HERE / "GoetyPunkGameplay.java"], check=True)
        path = Path(tmp) / OUTPUT.name
        with ZipFile(io.BytesIO(data)) as original, ZipFile(path, "w") as new:
            for entry in original.infolist():
                item = original.read(entry)
                if entry.filename == GAMEPLAY:
                    item = (Path(tmp) / GAMEPLAY).read_bytes()
                elif entry.filename == "META-INF/MANIFEST.MF":
                    item = item.replace(b"Implementation-Version: 1.6.0", b"Implementation-Version: 1.6.1")
                elif entry.filename == "META-INF/mods.toml":
                    item = item.replace(b'version="1.6.0"', b'version="1.6.1"').replace(
                        b"1.6.0 ", "1.6.1 修复敌对首领初次强化时未满血及重载后属性重复叠加的问题。\n1.6.0 ".encode(), 1)
                new.writestr(entry, item)
        with ZipFile(io.BytesIO(data)) as original, ZipFile(path) as new:
            changed = {n for n in new.namelist() if new.read(n) != original.read(n)}
            if new.testzip() or changed != {GAMEPLAY, "META-INF/MANIFEST.MF", "META-INF/mods.toml"}:
                raise ValueError("Servants output did not match the expected patch")
        path.replace(OUTPUT)
    print(OUTPUT)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("libs", type=Path)
    parser.add_argument("guava", type=Path)
    args = parser.parse_args()
    build(args.libs, args.guava)
