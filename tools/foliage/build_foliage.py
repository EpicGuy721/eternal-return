"""Writes the foliage blocks' resources (com.eternalreturn.blocks.Foliage) from the owner's textures in
tools/foliage/textures:

- textures: each block's own (assets/eternalreturn/textures/block/<name>.png), and pink_petals.png as the
  replacement for vanilla's pink petals (its block texture and its item icon; vanilla's stems stay);
- the flowerbeds (cheery, hopeful and fairy wildflowers, clovers): 1 to 4 quarters like pink petals, standing up as
  newer Minecraft's wildflowers do: each flower head (each separate patch of pixels in the owner's texture) a flat
  quad at its stem's height, over two crossed one-pixel stems under its middle (vanilla's pink petals stem texture,
  tinted with the grass colour, so packs apply). The wildflowers and clovers stand on 2 pixel stems; the fairy
  wildflowers have two layers, the bottom texture's flowers on 2 pixel stems and the top's on 3. Each quarter of the
  block (the heads whose middles lie in that quarter of the texture) is its own model; the blockstate turns them with
  the block's facing, as vanilla's pink petals. The item icon is the texture (the fairy's: top over bottom);
- the plants (bush, red shrub, short and tall dry grass, cactus flower): cross models (the bush tinted with the
  grass colour, its texture is grey), blockstates;
- item models (the block texture flat), loot tables (the flowerbeds drop one per quarter, the bush, red shrub and
  cactus flower themselves, the dry grasses only to shears), dye recipes (cactus flower: pink; cheery wildflowers:
  red; hopeful wildflowers: yellow), their names in en_us.json (other lines kept);
- tags: the mod's own eternalreturn:foliage/flowers (blocks and items) and eternalreturn:foliage/inside_step_sound_blocks,
  which tools/woods/build_woods.py links from vanilla's tags of the same names (it writes those files, so run it
  after this script), and vanilla's replaceable and replaceable_by_trees (written here: tools/foliage/generated_tags.txt).

Needs Pillow. Run: python tools/foliage/build_foliage.py, then python tools/woods/build_woods.py
"""
import json
import os
import shutil

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
RES = os.path.join(ROOT, 'src', 'main', 'resources')
TEXTURES = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'textures')
NS = 'eternalreturn'

# Flowerbeds: name, English name, its layers (texture, stem height in pixels).
FLOWERBEDS = {
    'cheery_wildflowers': ('Cheery Wildflowers', [('cheery_wildflowers', 2)]),
    'hopeful_wildflowers': ('Hopeful Wildflowers', [('hopeful_wildflowers', 2)]),
    'fairy_wildflowers': ('Fairy Wildflowers', [('fairy_wildflowers_bottom', 2), ('fairy_wildflowers_top', 3)]),
    'clovers': ('Clovers', [('clovers', 2)]),
}
# Vanilla's flowerbed quarters (texture x and z ranges), in its order: north-west, south-west, south-east, north-east
# of the block facing north.
QUARTERS = [((0, 8), (0, 8)), ((0, 8), (8, 16)), ((8, 16), (8, 16)), ((8, 16), (0, 8))]
STEM = 'minecraft:block/pink_petals_stem'
# Cross plants: name, English name, tinted with the grass colour.
PLANTS = {
    'bush': ('Bush', True),
    'red_shrub': ('Red Shrub', False),
    'short_dry_grass': ('Short Dry Grass', False),
    'tall_dry_grass': ('Tall Dry Grass', False),
    'cactus_flower': ('Cactus Flower', False),
}
DYES = {'cactus_flower': 'pink_dye', 'cheery_wildflowers': 'red_dye', 'hopeful_wildflowers': 'yellow_dye'}
FLOWERS = ['cheery_wildflowers', 'hopeful_wildflowers', 'fairy_wildflowers', 'cactus_flower']
REPLACEABLE = ['short_dry_grass', 'tall_dry_grass']
REPLACEABLE_BY_TREES = ['bush', 'red_shrub', 'short_dry_grass', 'tall_dry_grass', 'cheery_wildflowers', 'hopeful_wildflowers',
                        'fairy_wildflowers', 'clovers']
SHEARS_ONLY = ['short_dry_grass', 'tall_dry_grass']
FACINGS = [('north', 0), ('east', 90), ('south', 180), ('west', 270)]


def write_json(rel, obj):
    path = os.path.join(RES, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def heads(texture):
    """The flower heads in a texture: each separate patch of pixels (touching at sides or corners), as its box
    (x0, z0, x1, z1; the ends one past the last pixel)."""
    image = Image.open(os.path.join(TEXTURES, texture + '.png')).convert('RGBA')
    seen = set()
    boxes = []
    for z in range(16):
        for x in range(16):
            if (x, z) in seen or image.getpixel((x, z))[3] == 0:
                continue
            todo, patch = [(x, z)], []
            seen.add((x, z))
            while todo:
                px, pz = todo.pop()
                patch.append((px, pz))
                for dx in (-1, 0, 1):
                    for dz in (-1, 0, 1):
                        q = (px + dx, pz + dz)
                        if 0 <= q[0] < 16 and 0 <= q[1] < 16 and q not in seen and image.getpixel(q)[3] != 0:
                            seen.add(q)
                            todo.append(q)
            xs, zs = [p[0] for p in patch], [p[1] for p in patch]
            boxes.append((min(xs), min(zs), max(xs) + 1, max(zs) + 1))
    return boxes


def stems(cx, cz, height):
    """Two one-pixel stems crossed in an X under a head's middle: the bottom rows of vanilla's stem texture."""
    face = {'uv': [0, 7 - height, 1, 7], 'texture': '#stem', 'tintindex': 1}
    rotation = {'angle': 45, 'axis': 'y', 'origin': [cx, 0, cz]}
    return [{'from': [cx - 0.5, 0, cz], 'to': [cx + 0.5, height, cz], 'rotation': rotation, 'faces': {'north': face, 'south': face}},
            {'from': [cx, 0, cz - 0.5], 'to': [cx, height, cz + 0.5], 'rotation': rotation, 'faces': {'east': face, 'west': face}}]


def flowerbed_model(layers, quarter):
    (qx0, qx1), (qz0, qz1) = QUARTERS[quarter]
    textures = {'particle': f'{NS}:block/{layers[-1][0]}', 'stem': STEM}
    elements = []
    for layer, (texture, height) in enumerate(layers):
        textures[f'layer{layer}'] = f'{NS}:block/{texture}'
        for x0, z0, x1, z1 in heads(texture):
            cx, cz = (x0 + x1) / 2, (z0 + z1) / 2
            if not (qx0 <= cx < qx1 and qz0 <= cz < qz1):
                continue
            elements.append({'from': [x0, height, z0], 'to': [x1, height, z1], 'faces': {
                'up': {'uv': [x0, z0, x1, z1], 'texture': f'#layer{layer}'},
                'down': {'uv': [x0, z1, x1, z0], 'texture': f'#layer{layer}'}}})
            elements += stems(cx, cz, height)
    return {'ambientocclusion': False, 'textures': textures, 'elements': elements}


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
    for name in [texture for _, layers in FLOWERBEDS.values() for texture, _ in layers] + list(PLANTS):
        shutil.copyfile(os.path.join(TEXTURES, name + '.png'), os.path.join(block_tex, name + '.png'))
    for kind in ('block', 'item'):
        target = os.path.join(RES, 'assets', 'minecraft', 'textures', kind)
        os.makedirs(target, exist_ok=True)
        shutil.copyfile(os.path.join(TEXTURES, 'pink_petals.png'), os.path.join(target, 'pink_petals.png'))
    # Item icons: a flowerbed's texture; one of more layers gets its own, the layers top over bottom.
    item_tex = os.path.join(RES, 'assets', NS, 'textures', 'item')
    icons = {}
    for name, (_, layers) in FLOWERBEDS.items():
        if len(layers) == 1:
            icons[name] = f'{NS}:block/{layers[0][0]}'
            continue
        os.makedirs(item_tex, exist_ok=True)
        icon = Image.new('RGBA', (16, 16))
        for texture, _ in layers:
            icon.alpha_composite(Image.open(os.path.join(TEXTURES, texture + '.png')).convert('RGBA'))
        icon.save(os.path.join(item_tex, name + '.png'))
        icons[name] = f'{NS}:item/{name}'

    lang_lines = {}
    heads_count = 0
    for name, (english, layers) in FLOWERBEDS.items():
        for quarter in range(4):
            model = flowerbed_model(layers, quarter)
            heads_count += sum(1 for element in model['elements'] if 'up' in element['faces'])
            write_json(f'assets/{NS}/models/block/{name}_{quarter + 1}.json', model)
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
        write_json(f'assets/{NS}/models/item/{name}.json', {'parent': 'minecraft:item/generated',
                   'textures': {'layer0': icons.get(name, f'{NS}:block/{name}')}})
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
    print(f'foliage: {len(FLOWERBEDS)} flowerbeds ({heads_count} flower heads on stems), {len(PLANTS)} plants, pink petals retextured')


if __name__ == '__main__':
    main()
