"""Writes the autumn leaves' resources (AutumnLeaves): golden birch leaves and red oak leaves.

Each is drawn with vanilla's own leaf texture (minecraft:block/birch_leaves, minecraft:block/oak_leaves), tinted gold or
red in game, so a resource pack that retextures vanilla's leaves (the owner's Golden Days) retextures these too. Writes:
blockstates, block and item models, loot tables (vanilla's birch and oak leaves' tables with the block swapped: birch
and oak saplings, sticks, an oak's apples), the tags eternalreturn:autumn_leaves/* (linked from vanilla's leaves,
mineable/hoe and sword_efficient tags by tools/woods/build_woods.py; run this first) and their names in en_us.json.

Run: python tools/autumn/build_autumn_leaves.py
"""
import glob
import json
import os
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
RES = os.path.join(ROOT, 'src/main/resources')
NS = 'eternalreturn'
LOOM = os.path.join(ROOT, '.gradle', 'loom-cache', 'minecraftMaven', 'net', 'minecraft')
COMMON = [j for j in glob.glob(os.path.join(LOOM, 'minecraft-common-*', '*', '*.jar')) if not j.endswith('-sources.jar')]
if not COMMON:
    raise SystemExit('Minecraft jars not found in the Loom cache; run ./gradlew build first')
JAR = zipfile.ZipFile(COMMON[0])

# leaves -> (vanilla leaves it is drawn and dropped like, English name)
LEAVES = {
    'golden_birch_leaves': ('birch_leaves', 'Golden Birch Leaves'),
    'red_oak_leaves': ('oak_leaves', 'Red Oak Leaves'),
}
# Vanilla tags that list each leaves block (as they list cherry leaves): kind -> tag names.
TAGS = {'block': ['leaves', 'mineable/hoe', 'sword_efficient'], 'item': ['leaves']}


def write_json(rel, obj):
    path = os.path.join(RES, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def main():
    for name, (vanilla, _) in LEAVES.items():
        write_json(f'assets/{NS}/blockstates/{name}.json', {'variants': {'': {'model': f'{NS}:block/{name}'}}})
        write_json(f'assets/{NS}/models/block/{name}.json',
                   {'parent': 'minecraft:block/leaves', 'textures': {'all': f'minecraft:block/{vanilla}'}})
        write_json(f'assets/{NS}/models/item/{name}.json', {'parent': f'{NS}:block/{name}'})
        loot = JAR.read(f'data/minecraft/loot_table/blocks/{vanilla}.json').decode('utf-8')
        loot = loot.replace(f'"minecraft:{vanilla}"', f'"{NS}:{name}"').replace(f'minecraft:blocks/{vanilla}', f'{NS}:blocks/{name}')
        write_json(f'data/{NS}/loot_table/blocks/{name}.json', json.loads(loot))
    for kind, names in TAGS.items():
        for tag in names:
            write_json(f'data/{NS}/tags/{kind}/autumn_leaves/{tag}.json', {'values': [f'{NS}:{n}' for n in LEAVES]})
    lang_path = os.path.join(RES, 'assets', NS, 'lang', 'en_us.json')
    with open(lang_path, encoding='utf-8') as f:
        lang = json.load(f)
    for name, (_, english) in LEAVES.items():
        lang[f'block.{NS}.{name}'] = english
    with open(lang_path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(lang, f, indent=chr(9), ensure_ascii=False)
        f.write('\n')
    print(f'{len(LEAVES)} autumn leaves')


if __name__ == '__main__':
    main()
