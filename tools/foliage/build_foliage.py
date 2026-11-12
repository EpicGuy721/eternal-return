"""Writes the foliage blocks' resources (com.eternalreturn.blocks.Foliage) from the owner's textures in
tools/foliage/textures:

- textures: each block's own (assets/eternalreturn/textures/block/<name>.png), and pink_petals.png as the
  replacement for vanilla's pink petals (its block texture and its item icon; vanilla's stems stay);
- the flowerbeds (cheery wildflowers, hopeful wildflowers, clovers): 1 to 4 quarters lying flat like pink petals,
  each quarter its own model (the texture's matching quarter, a little above the ground: the wildflowers up to 2
  pixels, the clovers just off it) and a blockstate turning them with the block's facing, as vanilla's pink petals;
- the plants (bush, red shrub, short and tall dry grass, cactus flower): cross models (the bush tinted with the
  grass colour, its texture is grey), blockstates;
- item models (the block texture flat), loot tables (the flowerbeds drop one per quarter, the bush, red shrub and
  cactus flower themselves, the dry grasses only to shears), dye recipes (cactus flower: pink; cheery wildflowers:
  red; hopeful wildflowers: yellow), their names in en_us.json (other lines kept);
- tags: the mod's own eternalreturn:foliage/flowers (blocks and items) and eternalreturn:foliage/inside_step_sound_blocks,
  which tools/woods/build_woods.py links from vanilla's tags of the same names (it writes those files, so run it
  after this script), and vanilla's replaceable and replaceable_by_trees (written here: tools/foliage/generated_tags.txt).

Run: python tools/foliage/build_foliage.py, then python tools/woods/build_woods.py
"""
import json
import os
import shutil

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
RES = os.path.join(ROOT, 'src', 'main', 'resources')
TEXTURES = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'textures')
NS = 'eternalreturn'

# Flowerbeds: name, English name, each quarter's height in pixels (quarters in vanilla's order: north-west,
# south-west, south-east, north-east of the block facing north).
FLOWERBEDS = {
    'cheery_wildflowers': ('Cheery Wildflowers', [2.0, 1.0, 1.5, 1.25]),
    'hopeful_wildflowers': ('Hopeful Wildflowers', [2.0, 1.0, 1.5, 1.25]),
    'clovers': ('Clovers', [0.5, 0.25, 0.5, 0.25]),
}
# Vanilla's flowerbed quarters: from, to (x, z) and uv.
QUARTERS = [
    ((0, 0), (8, 8), [0, 0, 8, 8]),
    ((0, 8), (8, 16), [0, 8, 8, 16]),
    ((8, 8), (16, 16), [8, 8, 16, 16]),
    ((8, 0), (16, 8), [8, 0, 16, 8]),
]
# Cross plants: name, English name, tinted with the grass colour.
PLANTS = {
    'bush': ('Bush', True),
    'red_shrub': ('Red Shrub', False),
    'short_dry_grass': ('Short Dry Grass', False),
    'tall_dry_grass': ('Tall Dry Grass', False),
    'cactus_flower': ('Cactus Flower', False),
}
DYES = {'cactus_flower': 'pink_dye', 'cheery_wildflowers': 'red_dye', 'hopeful_wildflowers': 'yellow_dye'}
FLOWERS = ['cheery_wildflowers', 'hopeful_wildflowers', 'cactus_flower']
REPLACEABLE = ['short_dry_grass', 'tall_dry_grass']
REPLACEABLE_BY_TREES = ['bush', 'red_shrub', 'short_dry_grass', 'tall_dry_grass', 'cheery_wildflowers', 'hopeful_wildflowers', 'clovers']
SHEARS_ONLY = ['short_dry_grass', 'tall_dry_grass']
FACINGS = [('north', 0), ('east', 90), ('south', 180), ('west', 270)]


def write_json(rel, obj):
    path = os.path.join(RES, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def flowerbed_model(name, quarter, height):
    (x0, z0), (x1, z1), uv = QUARTERS[quarter]
    flipped = [uv[0], uv[3], uv[2], uv[1]]
    return {'ambientocclusion': False,
            'textures': {'particle': f'{NS}:block/{name}', 'flowerbed': f'{NS}:block/{name}'},
            'elements': [{'from': [x0, height, z0], 'to': [x1, height, z1], 'faces': {
                'up': {'uv': uv, 'texture': '#flowerbed'},
                'down': {'uv': flipped, 'texture': '#flowerbed'}}}]}


def flowerbed_blockstate(name):
    parts = []
    for quarter in range(4):
        amounts = '|'.join(str(n) for n in range(quarter + 1, 5))
        for facing, y in FACINGS:
            apply = {'model': f'{NS}:block/{name}_{quarter + 1}'}
            if y:
                apply['y'] = y
            parts.append({'apply': apply, 'when': {'facing': facing, 'flower_amount': amounts}})
    return {'multipart': parts}


def drops_self(name):
    return {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'bonus_rolls': 0, 'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{name}'}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}]}], 'random_sequence': f'{NS}:blocks/{name}'}


def drops_to_shears(name):
    return {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'bonus_rolls': 0, 'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{name}'}],
            'conditions': [{'condition': 'minecraft:match_tool', 'predicate': {'items': 'minecraft:shears'}}]}],
            'random_sequence': f'{NS}:blocks/{name}'}


def drops_per_quarter(name):
    functions = [{'function': 'minecraft:set_count', 'add': False, 'count': n,
                  'conditions': [{'condition': 'minecraft:block_state_property', 'block': f'{NS}:{name}', 'properties': {'flower_amount': str(n)}}]}
                 for n in range(1, 5)]
    functions.append({'function': 'minecraft:explosion_decay'})
    return {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'bonus_rolls': 0, 'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{name}', 'functions': functions}]}],
            'random_sequence': f'{NS}:blocks/{name}'}


def main():
    block_tex = os.path.join(RES, 'assets', NS, 'textures', 'block')
    os.makedirs(block_tex, exist_ok=True)
    for name in list(FLOWERBEDS) + list(PLANTS):
        shutil.copyfile(os.path.join(TEXTURES, name + '.png'), os.path.join(block_tex, name + '.png'))
    for kind in ('block', 'item'):
        target = os.path.join(RES, 'assets', 'minecraft', 'textures', kind)
        os.makedirs(target, exist_ok=True)
        shutil.copyfile(os.path.join(TEXTURES, 'pink_petals.png'), os.path.join(target, 'pink_petals.png'))

    lang_lines = {}
    for name, (english, heights) in FLOWERBEDS.items():
        for quarter in range(4):
            write_json(f'assets/{NS}/models/block/{name}_{quarter + 1}.json', flowerbed_model(name, quarter, heights[quarter]))
        write_json(f'assets/{NS}/blockstates/{name}.json', flowerbed_blockstate(name))
        write_json(f'data/{NS}/loot_table/blocks/{name}.json', drops_per_quarter(name))
        lang_lines[name] = english
    for name, (english, tinted) in PLANTS.items():
        parent = 'minecraft:block/tinted_cross' if tinted else 'minecraft:block/cross'
        write_json(f'assets/{NS}/models/block/{name}.json', {'parent': parent, 'textures': {'cross': f'{NS}:block/{name}'}})
        write_json(f'assets/{NS}/blockstates/{name}.json', {'variants': {'': {'model': f'{NS}:block/{name}'}}})
        write_json(f'data/{NS}/loot_table/blocks/{name}.json', drops_to_shears(name) if name in SHEARS_ONLY else drops_self(name))
        lang_lines[name] = english
    for name in lang_lines:
        write_json(f'assets/{NS}/models/item/{name}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:block/{name}'}})
    for name, dye in DYES.items():
        write_json(f'data/{NS}/recipe/{dye}_from_{name}.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc', 'group': dye,
                   'ingredients': [{'item': f'{NS}:{name}'}], 'result': {'count': 1, 'id': f'minecraft:{dye}'}})

    write_json(f'data/{NS}/tags/block/foliage/flowers.json', {'values': [f'{NS}:{name}' for name in FLOWERS]})
    write_json(f'data/{NS}/tags/item/foliage/flowers.json', {'values': [f'{NS}:{name}' for name in FLOWERS]})
    write_json(f'data/{NS}/tags/block/foliage/inside_step_sound_blocks.json', {'values': [f'{NS}:{name}' for name in FLOWERBEDS]})
    own_file = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'generated_tags.txt')
    own = set(open(own_file).read().split()) if os.path.exists(own_file) else set()
    vanilla = {'replaceable': REPLACEABLE, 'replaceable_by_trees': REPLACEABLE_BY_TREES}
    for tag, names in vanilla.items():
        rel = f'data/minecraft/tags/block/{tag}.json'
        # Never overwrite a tag file another tool (or a hand) wrote: those would need merging by hand.
        if os.path.exists(os.path.join(RES, rel)) and rel not in own:
            raise SystemExit(f'{rel} already exists and was not written by this script; merge it by hand first')
        write_json(rel, {'replace': False, 'values': [f'{NS}:{name}' for name in names]})
    with open(own_file, 'w', newline='\n') as f:
        f.write('\n'.join(sorted(f'data/minecraft/tags/block/{tag}.json' for tag in vanilla)) + '\n')

    lang_file = os.path.join(RES, 'assets', NS, 'lang', 'en_us.json')
    lang = json.load(open(lang_file, encoding='utf-8'))
    for name, english in lang_lines.items():
        lang[f'block.{NS}.{name}'] = english
    with open(lang_file, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(lang, f, indent='\t', ensure_ascii=False)
        f.write('\n')
    print(f'foliage: {len(FLOWERBEDS)} flowerbeds, {len(PLANTS)} plants, pink petals retextured')


if __name__ == '__main__':
    main()
