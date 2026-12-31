"""Generate a small, version-specific mapping companion for Forge 1.20.1.
Use JDK 17. Pass the original 2.5.1 jar as the only argument.
The generated jar contains no third party classes.
"""
from pathlib import Path
import hashlib, json, os, subprocess, sys, tempfile, zipfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
MOD = 'goetypunk_irons_mapping'
OUTPUT = ROOT / f'goetypunk/src/overrides/mods/{MOD}-1.0.0.jar'
PROJECT = 'io/redspace/ironslib/internal/mixin/'
HASH = '6b81d41a48bcf8bbfbc6b0af4b4a4a2a433837c05d2f119b3288c16a4c0e39952597591ba75fe3a446955a3da32d367dfaeb5dcea8c7b206c0df5e0f0f1ecd9c'
TOML = f'''modLoader="lowcodefml"
loaderVersion="[47,48)"
license="All Rights Reserved"
[[mods]]
modId="{MOD}"
version="1.0.0"
displayName="Goetypunk · Iron's Lib mappings"
description="Forge 1.20.1 name mappings for Iron's Lib 2.5.1. Remove this companion when replacing that release."
[[dependencies.{MOD}]]
modId="irons_lib"
mandatory=true
versionRange="[1.20.1-2.5.1]"
ordering="AFTER"
side="BOTH"
'''

def mappings(jar):
    assert hashlib.sha512(jar.read_bytes()).hexdigest() == HASH
    table = {}
    for line in (ROOT/'.gpcheck/mappings.tsrg').read_text('utf8').splitlines()[1:]:
        if not line.startswith('\t'):
            owner = line.split()[0]
        elif not line.startswith('\t\t'):
            parts = line.split()
            if len(parts) >= 2:
                table[owner,parts[-1]] = parts
    out = {}
    with zipfile.ZipFile(jar) as source:
        assert 'irons_lib.refmap.json' not in source.namelist()
        for cls, entries in json.loads((HERE/'targets.json').read_text('utf8')).items():
            data = source.read(PROJECT+cls+'.class')
            dest = out[PROJECT+cls] = {}
            for name,(owner,srg,field) in entries.items():
                assert name.encode() in data
                # The two calls through ServerPlayer are inherited.
                declared = {'m_36378_':'net/minecraft/world/entity/player/Player',
                            'm_289603_':'net/minecraft/world/entity/Entity'}.get(srg,owner)
                row = table[declared,srg]
                assert row[0] in name, (cls,name,row)
                prefix = '' if cls in ('PlayerAccessor','ArmorStandAccessor','HumanoidArmorLayerInvoker') else f'L{owner};'
                dest[name] = prefix+srg+(':'+field if field else row[1])
    return {'mappings':out, 'data':{'searge':out}}

def build(jar):
    refs = mappings(jar)
    deps = ROOT/'.gradle-home/caches/modules-2/files-2.1'
    libraries = [next(deps.rglob(n)) for n in ('mixin-0.8.5.jar','asm-tree-9.7.jar','asm-9.7.jar')]
    javac = Path(os.environ['JAVA_HOME'])/'bin/javac.exe'
    with tempfile.TemporaryDirectory(dir=HERE) as tmp:
        subprocess.run([javac,'--release','17','-proc:none','-encoding','UTF-8','-d',tmp,'-cp',
                        os.pathsep.join(map(str,libraries)),HERE/'ForgeNames.java'],check=True)
        clazz = 'goetypunk/irons/ForgeNames.class'
        conf = {'required':True,'minVersion':'0.8.5','package':'goetypunk.irons.hooks',
                'plugin':'goetypunk.irons.ForgeNames','compatibilityLevel':'JAVA_17','mixins':[]}
        files = {
            'META-INF/MANIFEST.MF':f'Manifest-Version: 1.0\r\nMixinConfigs: {MOD}.mixins.json\r\n\r\n',
            'META-INF/mods.toml':TOML,
            'pack.mcmeta':'{"pack":{"pack_format":15,"description":"Forge mappings for Iron\'s Lib 2.5.1"}}',
            f'{MOD}.mixins.json':json.dumps(conf),
            'irons_lib.refmap.json':json.dumps(refs),
            clazz:(Path(tmp)/clazz).read_bytes(),
        }
        temp = Path(tmp)/OUTPUT.name
        with zipfile.ZipFile(temp,'w') as archive:
            for name, data in files.items():
                archive.writestr(zipfile.ZipInfo(name),data,compress_type=zipfile.ZIP_DEFLATED)
        temp.replace(OUTPUT)
    print(OUTPUT)

if __name__ == '__main__':
    build(Path(sys.argv[1]))
