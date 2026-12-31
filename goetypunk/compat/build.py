"""Rebuild the client-only JEI fix with JDK 17 and local Forge runtime libraries."""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

HERE = Path(__file__).resolve().parent
MOD = "goetypunk_jei_fix"
VERSION = "1.0.0"
OUTPUT = HERE.parent / "src/overrides/mods" / f"{MOD}-{VERSION}.jar"


def build(libraries, mods):
    classpath = [
        libraries / "net/minecraft/client/1.20.1-20230612.114412/client-1.20.1-20230612.114412-srg.jar",
        libraries / "org/spongepowered/mixin/0.8.5/mixin-0.8.5.jar",
        mods / "jei-1.20.1-forge-15.75.0.244.jar",
    ]
    for path in classpath:
        if not path.is_file():
            raise FileNotFoundError(path)
    javac = Path(os.environ["JAVA_HOME"]) / "bin/javac" if "JAVA_HOME" in os.environ else "javac"
    with tempfile.TemporaryDirectory(dir=HERE) as tmp:
        subprocess.run([javac, "--release", "17", "-proc:none", "-encoding", "UTF-8",
                        "-classpath", os.pathsep.join(map(str, classpath)), "-d", tmp,
                        HERE / "EntityEggSlots.java"], check=True)
        name = "goetypunk/compat/EntityEggSlots.class"
        files = {
            "pack.mcmeta": b'{"pack":{"pack_format":15,"description":"Goetypunk JEI Fix"}}\n',
            "META-INF/MANIFEST.MF": f"Manifest-Version: 1.0\r\nMixinConfigs: {MOD}.mixins.json\r\n\r\n".encode(),
            "META-INF/mods.toml": f'''modLoader="lowcodefml"
loaderVersion="[47,48)"
license="All Rights Reserved"
[[mods]]
modId="{MOD}"
version="{VERSION}"
displayName="Goetypunk JEI Fix"
displayTest="IGNORE_ALL_VERSION"
description="Preserve empty spawn egg positions in JEI for Tinkers' Construct."
'''.encode(),
            f"{MOD}.mixins.json": b'''{
  "required": true,
  "minVersion": "0.8.5",
  "package": "goetypunk.compat",
  "compatibilityLevel": "JAVA_17",
  "client": ["EntityEggSlots"]
}
''',
            name: (Path(tmp) / name).read_bytes(),
        }
        with ZipFile(Path(tmp) / OUTPUT.name, "w") as jar:
            for path, data in files.items():
                jar.writestr(ZipInfo(path), data, compress_type=ZIP_DEFLATED)
        (Path(tmp) / OUTPUT.name).replace(OUTPUT)
    print(OUTPUT)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("libraries", type=Path, help="Minecraft libraries directory")
    parser.add_argument("mods", type=Path, help="Instance mods directory with JEI")
    args = parser.parse_args()
    build(args.libraries, args.mods)
