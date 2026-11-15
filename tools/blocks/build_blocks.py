"""Generates the resources for wool and concrete stairs and slabs, and for layered carpets.

Run from anywhere: python tools/blocks/build_blocks.py

Writes (all under src/main/resources):
- stairs and slabs of each of the 16 colors of wool and concrete (blocks registered by
  com.eternalreturn.blocks.CutBlocks): blockstates, block and item models, loot tables, recipes
  (crafting, and the stonecutter for concrete) and tags;
- walls of the stone-like families that have stairs and a slab but no wall, and stairs of the three
  that have a slab but no stairs (both registered by CutBlocks: STONE_WALLS, MORE_STAIRS, whose tables
  must match these): blockstates, block and item models, loot tables, recipes (crafting and the
  stonecutter), tags and their English names in en_us.json (other lines kept);
- ice brick stairs, slabs and walls (registered by com.eternalreturn.blocks.IceBlocks; the ice bricks themselves come
  from tools/ice/build_ice.py): the same resources, crafted from ice bricks or stonecut from packed ice, polished ice
  or ice bricks;
- terracotta bricks and terracotta tiles in plain terracotta's colour and the 16 dyed ones (the owner's textures in
  tools/blocks/textures/, copied over), and stairs, slabs and walls of terracotta, terracotta bricks and terracotta
  tiles in every colour (all registered by com.eternalreturn.blocks.TerracottaBlocks, whose colour list must match
  TERRACOTTA_COLORS): blockstates, models, loot tables, recipes (crafting and the stonecutter), tags and names;
- bookshelves and ladders of every other wood (com.eternalreturn.blocks.WoodVariants; WOODS must match its list): their
  textures (the owner's, from tools/blocks/textures/), blockstates, models, loot tables, recipes and tags (the axe's
  through tools/troughs/build_troughs.py), and vanilla's bookshelf and ladder recipes made from oak planks alone (a
  ladder is six sticks round a plank of its wood, making 16);
- layered carpets (com.eternalreturn.blocks.CarpetLayers, CarpetBlockMixin): vanilla's carpet
  blockstates with a variant per layer count, a model per carpet and layer count (2 to 16; one layer
  keeps vanilla's model), and vanilla's carpet loot tables dropping one carpet per layer.

Do not hand-edit the generated files; change this script and rerun it.
"""
import json
import os
import shutil

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources')
NS = 'eternalreturn'
COLORS = ['white', 'light_gray', 'gray', 'black', 'brown', 'red', 'orange', 'yellow', 'lime', 'green', 'cyan', 'light_blue', 'blue',
          'purple', 'magenta', 'pink']
MATERIALS = ['wool', 'concrete']
MAX_LAYERS = 16


def write_json(path, data):
    full = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(data, f, indent=2)
        f.write('\n')


# ---------------------------------------------------------------- stairs and slabs

def stairs_blockstate(model):
    """Vanilla's stairs blockstate: the same rotations its data generator writes."""
    base_y = {'east': 0, 'south': 90, 'west': 180, 'north': 270}
    variants = {}
    for facing in ['east', 'north', 'south', 'west']:
        for half in ['bottom', 'top']:
            for shape in ['inner_left', 'inner_right', 'outer_left', 'outer_right', 'straight']:
                kind = 'inner' if shape.startswith('inner') else 'outer' if shape.startswith('outer') else 'straight'
                y = base_y[facing]
                left = shape.endswith('_left')
                right = shape.endswith('_right')
                if half == 'bottom' and left:
                    y -= 90
                if half == 'top' and right:
                    y += 90
                y %= 360
                variant = {'model': model + {'inner': '_inner', 'outer': '_outer', 'straight': ''}[kind]}
                if half == 'top':
                    variant['x'] = 180
                if y:
                    variant['y'] = y
                if half == 'top' or y:
                    variant['uvlock'] = True
                variants[f'facing={facing},half={half},shape={shape}'] = variant
    return {'variants': variants}


def simple_loot(block_id):
    return {
        'type': 'minecraft:block',
        'pools': [{'rolls': 1.0, 'bonus_rolls': 0.0, 'entries': [{'type': 'minecraft:item', 'name': block_id}],
                   'conditions': [{'condition': 'minecraft:survives_explosion'}]}],
        'random_sequence': block_id.replace(':', ':blocks/'),
    }


def slab_loot(block_id):
    return {
        'type': 'minecraft:block',
        'pools': [{'rolls': 1.0, 'bonus_rolls': 0.0, 'entries': [{
            'type': 'minecraft:item', 'name': block_id,
            'functions': [
                {'function': 'minecraft:set_count', 'count': 2.0, 'add': False,
                 'conditions': [{'condition': 'minecraft:block_state_property', 'block': block_id, 'properties': {'type': 'double'}}]},
                {'function': 'minecraft:explosion_decay'},
            ]}]}],
        'random_sequence': block_id.replace(':', ':blocks/'),
    }


cut = {'wool': {'stairs': [], 'slab': []}, 'concrete': {'stairs': [], 'slab': []}}
for color in COLORS:
    for material in MATERIALS:
        base = f'{color}_{material}'
        texture = f'minecraft:block/{base}'
        stairs = f'{base}_stairs'
        slab = f'{base}_slab'
        cut[material]['stairs'].append(f'{NS}:{stairs}')
        cut[material]['slab'].append(f'{NS}:{slab}')
        sides = {'bottom': texture, 'top': texture, 'side': texture}
        for suffix, parent in [('', 'stairs'), ('_inner', 'inner_stairs'), ('_outer', 'outer_stairs')]:
            write_json(f'assets/{NS}/models/block/{stairs}{suffix}.json', {'parent': f'minecraft:block/{parent}', 'textures': sides})
        write_json(f'assets/{NS}/models/block/{slab}.json', {'parent': 'minecraft:block/slab', 'textures': sides})
        write_json(f'assets/{NS}/models/block/{slab}_top.json', {'parent': 'minecraft:block/slab_top', 'textures': sides})
        write_json(f'assets/{NS}/blockstates/{stairs}.json', stairs_blockstate(f'{NS}:block/{stairs}'))
        write_json(f'assets/{NS}/blockstates/{slab}.json', {'variants': {
            'type=bottom': {'model': f'{NS}:block/{slab}'},
            'type=double': {'model': f'minecraft:block/{base}'},
            'type=top': {'model': f'{NS}:block/{slab}_top'},
        }})
        write_json(f'assets/{NS}/models/item/{stairs}.json', {'parent': f'{NS}:block/{stairs}'})
        write_json(f'assets/{NS}/models/item/{slab}.json', {'parent': f'{NS}:block/{slab}'})
        write_json(f'data/{NS}/loot_table/blocks/{stairs}.json', simple_loot(f'{NS}:{stairs}'))
        write_json(f'data/{NS}/loot_table/blocks/{slab}.json', slab_loot(f'{NS}:{slab}'))
        ingredient = {'item': f'minecraft:{base}'}
        write_json(f'data/{NS}/recipe/{stairs}.json', {
            'type': 'minecraft:crafting_shaped', 'category': 'building', 'group': f'{material}_stairs',
            'key': {'#': ingredient}, 'pattern': ['#  ', '## ', '###'], 'result': {'count': 4, 'id': f'{NS}:{stairs}'}})
        write_json(f'data/{NS}/recipe/{slab}.json', {
            'type': 'minecraft:crafting_shaped', 'category': 'building', 'group': f'{material}_slab',
            'key': {'#': ingredient}, 'pattern': ['###'], 'result': {'count': 6, 'id': f'{NS}:{slab}'}})
        if material == 'concrete':
            write_json(f'data/{NS}/recipe/{stairs}_from_{base}_stonecutting.json', {
                'type': 'minecraft:stonecutting', 'ingredient': ingredient, 'result': {'count': 1, 'id': f'{NS}:{stairs}'}})
            write_json(f'data/{NS}/recipe/{slab}_from_{base}_stonecutting.json', {
                'type': 'minecraft:stonecutting', 'ingredient': ingredient, 'result': {'count': 2, 'id': f'{NS}:{slab}'}})

for material in MATERIALS:
    write_json(f'data/{NS}/tags/block/{material}_cut_blocks.json', {'values': cut[material]['stairs'] + cut[material]['slab']})
all_stairs = cut['wool']['stairs'] + cut['concrete']['stairs']
all_slabs = cut['wool']['slab'] + cut['concrete']['slab']
for kind in ['block', 'item']:
    write_json(f'data/minecraft/tags/{kind}/stairs.json', {'replace': False, 'values': all_stairs})
    write_json(f'data/minecraft/tags/{kind}/slabs.json', {'replace': False, 'values': all_slabs})
# Wool stairs and slabs are wool to shears (quick to cut) and to sculk (they muffle vibrations).
write_json('data/minecraft/tags/block/wool.json', {'replace': False, 'values': [f'#{NS}:wool_cut_blocks']})

# ---------------------------------------------------------------- stone walls and the missing stairs

# Wall id -> (vanilla block it's cut from, its texture, English name). Must match CutBlocks.STONE_WALL_TABLE.
STONE_WALLS = {
    'stone_wall': ('stone', 'stone', 'Stone Wall'),
    'smooth_stone_wall': ('smooth_stone', 'smooth_stone', 'Smooth Stone Wall'),
    'polished_granite_wall': ('polished_granite', 'polished_granite', 'Polished Granite Wall'),
    'polished_diorite_wall': ('polished_diorite', 'polished_diorite', 'Polished Diorite Wall'),
    'polished_andesite_wall': ('polished_andesite', 'polished_andesite', 'Polished Andesite Wall'),
    'cut_sandstone_wall': ('cut_sandstone', 'cut_sandstone', 'Cut Sandstone Wall'),
    'smooth_sandstone_wall': ('smooth_sandstone', 'sandstone_top', 'Smooth Sandstone Wall'),
    'cut_red_sandstone_wall': ('cut_red_sandstone', 'cut_red_sandstone', 'Cut Red Sandstone Wall'),
    'smooth_red_sandstone_wall': ('smooth_red_sandstone', 'red_sandstone_top', 'Smooth Red Sandstone Wall'),
    'quartz_wall': ('quartz_block', 'quartz_block_side', 'Quartz Wall'),
    'smooth_quartz_wall': ('smooth_quartz', 'quartz_block_bottom', 'Smooth Quartz Wall'),
    'purpur_wall': ('purpur_block', 'purpur_block', 'Purpur Wall'),
    'prismarine_brick_wall': ('prismarine_bricks', 'prismarine_bricks', 'Prismarine Brick Wall'),
    'dark_prismarine_wall': ('dark_prismarine', 'dark_prismarine', 'Dark Prismarine Wall'),
}
# Stairs id -> (vanilla block, side, top and bottom textures as its slab has them, English name). Must match
# CutBlocks.MORE_STAIRS_TABLE.
MORE_STAIRS = {
    'smooth_stone_stairs': ('smooth_stone', 'smooth_stone', 'smooth_stone', 'Smooth Stone Stairs'),
    'cut_sandstone_stairs': ('cut_sandstone', 'cut_sandstone', 'sandstone_top', 'Cut Sandstone Stairs'),
    'cut_red_sandstone_stairs': ('cut_red_sandstone', 'cut_red_sandstone', 'red_sandstone_top', 'Cut Red Sandstone Stairs'),
}


def wall_blockstate(model):
    """Vanilla's wall blockstate: a post when up, a low or tall side toward each neighbour."""
    parts = [{'when': {'up': 'true'}, 'apply': {'model': model + '_post'}}]
    for height, suffix in [('low', '_side'), ('tall', '_side_tall')]:
        for side, y in [('north', 0), ('east', 90), ('south', 180), ('west', 270)]:
            apply = {'model': model + suffix, 'uvlock': True}
            if y:
                apply['y'] = y
            parts.append({'when': {side: height}, 'apply': apply})
    return {'multipart': parts}


stone_cut = []
names = {}
for wall, (base, texture, name) in STONE_WALLS.items():
    stone_cut.append(f'{NS}:{wall}')
    names[f'block.{NS}.{wall}'] = name
    textures = {'wall': f'minecraft:block/{texture}'}
    for suffix, parent in [('_post', 'template_wall_post'), ('_side', 'template_wall_side'), ('_side_tall', 'template_wall_side_tall'),
                           ('_inventory', 'wall_inventory')]:
        write_json(f'assets/{NS}/models/block/{wall}{suffix}.json', {'parent': f'minecraft:block/{parent}', 'textures': textures})
    write_json(f'assets/{NS}/blockstates/{wall}.json', wall_blockstate(f'{NS}:block/{wall}'))
    write_json(f'assets/{NS}/models/item/{wall}.json', {'parent': f'{NS}:block/{wall}_inventory'})
    write_json(f'data/{NS}/loot_table/blocks/{wall}.json', simple_loot(f'{NS}:{wall}'))
    ingredient = {'item': f'minecraft:{base}'}
    write_json(f'data/{NS}/recipe/{wall}.json', {
        'type': 'minecraft:crafting_shaped', 'category': 'misc', 'key': {'#': ingredient}, 'pattern': ['###', '###'],
        'result': {'count': 6, 'id': f'{NS}:{wall}'}})
    write_json(f'data/{NS}/recipe/{wall}_from_{base}_stonecutting.json', {
        'type': 'minecraft:stonecutting', 'ingredient': ingredient, 'result': {'count': 1, 'id': f'{NS}:{wall}'}})

more_stairs = []
for stairs, (base, side, end, name) in MORE_STAIRS.items():
    stone_cut.append(f'{NS}:{stairs}')
    more_stairs.append(f'{NS}:{stairs}')
    names[f'block.{NS}.{stairs}'] = name
    sides = {'bottom': f'minecraft:block/{end}', 'top': f'minecraft:block/{end}', 'side': f'minecraft:block/{side}'}
    for suffix, parent in [('', 'stairs'), ('_inner', 'inner_stairs'), ('_outer', 'outer_stairs')]:
        write_json(f'assets/{NS}/models/block/{stairs}{suffix}.json', {'parent': f'minecraft:block/{parent}', 'textures': sides})
    write_json(f'assets/{NS}/blockstates/{stairs}.json', stairs_blockstate(f'{NS}:block/{stairs}'))
    write_json(f'assets/{NS}/models/item/{stairs}.json', {'parent': f'{NS}:block/{stairs}'})
    write_json(f'data/{NS}/loot_table/blocks/{stairs}.json', simple_loot(f'{NS}:{stairs}'))
    ingredient = {'item': f'minecraft:{base}'}
    write_json(f'data/{NS}/recipe/{stairs}.json', {
        'type': 'minecraft:crafting_shaped', 'category': 'building', 'key': {'#': ingredient}, 'pattern': ['#  ', '## ', '###'],
        'result': {'count': 4, 'id': f'{NS}:{stairs}'}})
    write_json(f'data/{NS}/recipe/{stairs}_from_{base}_stonecutting.json', {
        'type': 'minecraft:stonecutting', 'ingredient': ingredient, 'result': {'count': 1, 'id': f'{NS}:{stairs}'}})

# Ice brick stairs, slab and wall (IceBlocks), from eternalreturn:ice_bricks.
ICE = f'{NS}:block/ice_bricks'
ice_cut = {'stairs': f'{NS}:ice_brick_stairs', 'slab': f'{NS}:ice_brick_slab', 'wall': f'{NS}:ice_brick_wall'}
names.update({f'block.{NS}.ice_brick_stairs': 'Ice Brick Stairs', f'block.{NS}.ice_brick_slab': 'Ice Brick Slab',
              f'block.{NS}.ice_brick_wall': 'Ice Brick Wall'})
sides = {'bottom': ICE, 'top': ICE, 'side': ICE}
for suffix, parent in [('', 'stairs'), ('_inner', 'inner_stairs'), ('_outer', 'outer_stairs')]:
    write_json(f'assets/{NS}/models/block/ice_brick_stairs{suffix}.json', {'parent': f'minecraft:block/{parent}', 'textures': sides})
write_json(f'assets/{NS}/blockstates/ice_brick_stairs.json', stairs_blockstate(f'{NS}:block/ice_brick_stairs'))
write_json(f'assets/{NS}/models/block/ice_brick_slab.json', {'parent': 'minecraft:block/slab', 'textures': sides})
write_json(f'assets/{NS}/models/block/ice_brick_slab_top.json', {'parent': 'minecraft:block/slab_top', 'textures': sides})
write_json(f'assets/{NS}/blockstates/ice_brick_slab.json', {'variants': {
    'type=bottom': {'model': f'{NS}:block/ice_brick_slab'},
    'type=double': {'model': f'{NS}:block/ice_bricks'},
    'type=top': {'model': f'{NS}:block/ice_brick_slab_top'},
}})
for suffix, parent in [('_post', 'template_wall_post'), ('_side', 'template_wall_side'), ('_side_tall', 'template_wall_side_tall'),
                       ('_inventory', 'wall_inventory')]:
    write_json(f'assets/{NS}/models/block/ice_brick_wall{suffix}.json', {'parent': f'minecraft:block/{parent}', 'textures': {'wall': ICE}})
write_json(f'assets/{NS}/blockstates/ice_brick_wall.json', wall_blockstate(f'{NS}:block/ice_brick_wall'))
write_json(f'assets/{NS}/models/item/ice_brick_stairs.json', {'parent': f'{NS}:block/ice_brick_stairs'})
write_json(f'assets/{NS}/models/item/ice_brick_slab.json', {'parent': f'{NS}:block/ice_brick_slab'})
write_json(f'assets/{NS}/models/item/ice_brick_wall.json', {'parent': f'{NS}:block/ice_brick_wall_inventory'})
write_json(f'data/{NS}/loot_table/blocks/ice_brick_stairs.json', simple_loot(ice_cut['stairs']))
write_json(f'data/{NS}/loot_table/blocks/ice_brick_slab.json', slab_loot(ice_cut['slab']))
write_json(f'data/{NS}/loot_table/blocks/ice_brick_wall.json', simple_loot(ice_cut['wall']))
ice_bricks = {'item': f'{NS}:ice_bricks'}
for kind, category, pattern, count in [('stairs', 'building', ['#  ', '## ', '###'], 4), ('slab', 'building', ['###'], 6),
                                       ('wall', 'misc', ['###', '###'], 6)]:
    write_json(f'data/{NS}/recipe/ice_brick_{kind}.json', {
        'type': 'minecraft:crafting_shaped', 'category': category, 'key': {'#': ice_bricks}, 'pattern': pattern,
        'result': {'count': count, 'id': ice_cut[kind]}})
    for source in ['minecraft:packed_ice', f'{NS}:polished_ice', f'{NS}:ice_bricks']:
        write_json(f'data/{NS}/recipe/ice_brick_{kind}_from_{source.split(":")[1]}_stonecutting.json', {
            'type': 'minecraft:stonecutting', 'ingredient': {'item': source},
            'result': {'count': 2 if kind == 'slab' else 1, 'id': ice_cut[kind]}})
stone_cut.extend(ice_cut.values())
more_stairs.append(ice_cut['stairs'])

# ---------------------------------------------------------------- terracotta

TEXTURES = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'textures')
# '' is plain terracotta. Must match TerracottaBlocks.COLORS.
TERRACOTTA_COLORS = [''] + COLORS


def copy_texture(name):
    shutil.copyfile(os.path.join(TEXTURES, name + '.png'), os.path.join(ROOT, 'assets', NS, 'textures', 'block', name + '.png'))


def title(words):
    return ' '.join(w.capitalize() for w in words.split('_'))


def cut_block_resources(prefix, base_id, texture, name, family, stonecut_from):
    """Stairs, slab and wall of a block (base_id, drawn with texture): ids {prefix}_stairs, _slab, _wall."""
    made = {}
    sides = {'bottom': texture, 'top': texture, 'side': texture}
    for kind in ['stairs', 'slab', 'wall']:
        made[kind] = f'{NS}:{prefix}_{kind}'
        names[f'block.{NS}.{prefix}_{kind}'] = f'{name} {kind.capitalize()}'
    stairs, slab, wall = f'{prefix}_stairs', f'{prefix}_slab', f'{prefix}_wall'
    for suffix, parent in [('', 'stairs'), ('_inner', 'inner_stairs'), ('_outer', 'outer_stairs')]:
        write_json(f'assets/{NS}/models/block/{stairs}{suffix}.json', {'parent': f'minecraft:block/{parent}', 'textures': sides})
    write_json(f'assets/{NS}/blockstates/{stairs}.json', stairs_blockstate(f'{NS}:block/{stairs}'))
    write_json(f'assets/{NS}/models/block/{slab}.json', {'parent': 'minecraft:block/slab', 'textures': sides})
    write_json(f'assets/{NS}/models/block/{slab}_top.json', {'parent': 'minecraft:block/slab_top', 'textures': sides})
    namespace, path = base_id.split(':')
    write_json(f'assets/{NS}/blockstates/{slab}.json', {'variants': {
        'type=bottom': {'model': f'{NS}:block/{slab}'},
        'type=double': {'model': f'{namespace}:block/{path}'},
        'type=top': {'model': f'{NS}:block/{slab}_top'},
    }})
    for suffix, parent in [('_post', 'template_wall_post'), ('_side', 'template_wall_side'), ('_side_tall', 'template_wall_side_tall'),
                           ('_inventory', 'wall_inventory')]:
        write_json(f'assets/{NS}/models/block/{wall}{suffix}.json', {'parent': f'minecraft:block/{parent}', 'textures': {'wall': texture}})
    write_json(f'assets/{NS}/blockstates/{wall}.json', wall_blockstate(f'{NS}:block/{wall}'))
    write_json(f'assets/{NS}/models/item/{stairs}.json', {'parent': f'{NS}:block/{stairs}'})
    write_json(f'assets/{NS}/models/item/{slab}.json', {'parent': f'{NS}:block/{slab}'})
    write_json(f'assets/{NS}/models/item/{wall}.json', {'parent': f'{NS}:block/{wall}_inventory'})
    write_json(f'data/{NS}/loot_table/blocks/{stairs}.json', simple_loot(made['stairs']))
    write_json(f'data/{NS}/loot_table/blocks/{slab}.json', slab_loot(made['slab']))
    write_json(f'data/{NS}/loot_table/blocks/{wall}.json', simple_loot(made['wall']))
    for kind, category, pattern, count in [('stairs', 'building', ['#  ', '## ', '###'], 4), ('slab', 'building', ['###'], 6),
                                           ('wall', 'misc', ['###', '###'], 6)]:
        write_json(f'data/{NS}/recipe/{prefix}_{kind}.json', {
            'type': 'minecraft:crafting_shaped', 'category': category, 'group': f'{family}_{kind}', 'key': {'#': {'item': base_id}},
            'pattern': pattern, 'result': {'count': count, 'id': made[kind]}})
        for source in stonecut_from:
            write_json(f'data/{NS}/recipe/{prefix}_{kind}_from_{source.split(":")[1]}_stonecutting.json', {
                'type': 'minecraft:stonecutting', 'ingredient': {'item': source},
                'result': {'count': 2 if kind == 'slab' else 1, 'id': made[kind]}})
    return made


terracotta_blocks = []
terracotta_cut = {'stairs': [], 'slab': [], 'wall': []}
for color in TERRACOTTA_COLORS:
    lead = f'{color}_' if color else ''
    terracotta = f'minecraft:{lead}terracotta'
    bricks = f'{lead}terracotta_bricks'
    tiles = f'{lead}terracotta_tiles'
    colour_name = title(color) + ' ' if color else ''
    for block, kind in [(bricks, 'Bricks'), (tiles, 'Tiles')]:
        copy_texture(block)
        terracotta_blocks.append(f'{NS}:{block}')
        names[f'block.{NS}.{block}'] = f'{colour_name}Terracotta {kind}'
        write_json(f'assets/{NS}/models/block/{block}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'{NS}:block/{block}'}})
        write_json(f'assets/{NS}/blockstates/{block}.json', {'variants': {'': {'model': f'{NS}:block/{block}'}}})
        write_json(f'assets/{NS}/models/item/{block}.json', {'parent': f'{NS}:block/{block}'})
        write_json(f'data/{NS}/loot_table/blocks/{block}.json', simple_loot(f'{NS}:{block}'))
    # Four terracotta make four bricks, four bricks four tiles; the stonecutter makes either from terracotta, tiles from bricks.
    for block, source, group in [(bricks, terracotta, 'terracotta_bricks'), (tiles, f'{NS}:{bricks}', 'terracotta_tiles')]:
        write_json(f'data/{NS}/recipe/{block}.json', {
            'type': 'minecraft:crafting_shaped', 'category': 'building', 'group': group, 'key': {'#': {'item': source}},
            'pattern': ['##', '##'], 'result': {'count': 4, 'id': f'{NS}:{block}'}})
    write_json(f'data/{NS}/recipe/{bricks}_from_{lead}terracotta_stonecutting.json', {
        'type': 'minecraft:stonecutting', 'ingredient': {'item': terracotta}, 'result': {'count': 1, 'id': f'{NS}:{bricks}'}})
    for source in [terracotta, f'{NS}:{bricks}']:
        write_json(f'data/{NS}/recipe/{tiles}_from_{source.split(":")[1]}_stonecutting.json', {
            'type': 'minecraft:stonecutting', 'ingredient': {'item': source}, 'result': {'count': 1, 'id': f'{NS}:{tiles}'}})
    for made in [
        cut_block_resources(f'{lead}terracotta', terracotta, f'minecraft:block/{lead}terracotta', f'{colour_name}Terracotta', 'terracotta',
                            [terracotta]),
        cut_block_resources(f'{lead}terracotta_brick', f'{NS}:{bricks}', f'{NS}:block/{bricks}', f'{colour_name}Terracotta Brick',
                            'terracotta_brick', [terracotta, f'{NS}:{bricks}']),
        cut_block_resources(f'{lead}terracotta_tile', f'{NS}:{tiles}', f'{NS}:block/{tiles}', f'{colour_name}Terracotta Tile',
                            'terracotta_tile', [terracotta, f'{NS}:{bricks}', f'{NS}:{tiles}']),
    ]:
        for kind, block in made.items():
            terracotta_cut[kind].append(block)
            terracotta_blocks.append(block)
# Pickaxe blocks (data/minecraft/tags/block/mineable/pickaxe.json lists this tag), and vanilla's terracotta tag.
write_json(f'data/{NS}/tags/block/terracotta_blocks.json', {'values': terracotta_blocks})
more_stairs += terracotta_cut['stairs']

# ---------------------------------------------------------------- bookshelves and ladders

# Wood -> its planks. Must match WoodVariants.WOODS.
WOODS = {wood: f'minecraft:{wood}_planks' for wood in ['spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'mangrove', 'cherry', 'crimson', 'warped']}
WOODS.update({wood: f'{NS}:{wood}_planks' for wood in ['maple', 'pale_oak', 'azalea']})
NETHER_WOODS = ['crimson', 'warped']
bookshelves, ladders = [], []
for wood, planks in WOODS.items():
    shelf, ladder = f'{wood}_bookshelf', f'{wood}_ladder'
    bookshelves.append(f'{NS}:{shelf}')
    ladders.append(f'{NS}:{ladder}')
    names[f'block.{NS}.{shelf}'] = f'{title(wood)} Bookshelf'
    names[f'block.{NS}.{ladder}'] = f'{title(wood)} Ladder'
    copy_texture(shelf)
    copy_texture(ladder)
    planks_texture = planks.replace(':', ':block/')
    write_json(f'assets/{NS}/models/block/{shelf}.json', {'parent': 'minecraft:block/cube_column',
                                                          'textures': {'end': planks_texture, 'side': f'{NS}:block/{shelf}'}})
    write_json(f'assets/{NS}/blockstates/{shelf}.json', {'variants': {'': {'model': f'{NS}:block/{shelf}'}}})
    write_json(f'assets/{NS}/models/item/{shelf}.json', {'parent': f'{NS}:block/{shelf}'})
    write_json(f'assets/{NS}/models/block/{ladder}.json', {'parent': 'minecraft:block/ladder',
                                                           'textures': {'particle': f'{NS}:block/{ladder}', 'texture': f'{NS}:block/{ladder}'}})
    write_json(f'assets/{NS}/blockstates/{ladder}.json', {'variants': {
        f'facing={facing}': dict({'model': f'{NS}:block/{ladder}'}, **({'y': y} if y else {}))
        for facing, y in [('east', 90), ('north', 0), ('south', 180), ('west', 270)]}})
    write_json(f'assets/{NS}/models/item/{ladder}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:block/{ladder}'}})
    # As vanilla's bookshelf: three books, or itself with Silk Touch.
    write_json(f'data/{NS}/loot_table/blocks/{shelf}.json', {
        'type': 'minecraft:block',
        'pools': [{'rolls': 1.0, 'bonus_rolls': 0.0, 'entries': [{'type': 'minecraft:alternatives', 'children': [
            {'type': 'minecraft:item', 'name': f'{NS}:{shelf}', 'conditions': [{'condition': 'minecraft:match_tool', 'predicate': {
                'predicates': {'minecraft:enchantments': [{'enchantments': 'minecraft:silk_touch', 'levels': {'min': 1}}]}}}]},
            {'type': 'minecraft:item', 'name': 'minecraft:book', 'functions': [
                {'function': 'minecraft:set_count', 'count': 3.0, 'add': False}, {'function': 'minecraft:explosion_decay'}]}]}]}],
        'random_sequence': f'{NS}:blocks/{shelf}'})
    write_json(f'data/{NS}/loot_table/blocks/{ladder}.json', simple_loot(f'{NS}:{ladder}'))
    write_json(f'data/{NS}/recipe/{shelf}.json', {
        'type': 'minecraft:crafting_shaped', 'category': 'building', 'group': 'bookshelf',
        'key': {'#': {'item': planks}, 'X': {'item': 'minecraft:book'}}, 'pattern': ['###', 'XXX', '###'],
        'result': {'count': 1, 'id': f'{NS}:{shelf}'}})
    write_json(f'data/{NS}/recipe/{ladder}.json', {
        'type': 'minecraft:crafting_shaped', 'category': 'misc', 'group': 'ladder',
        'key': {'#': {'item': 'minecraft:stick'}, 'P': {'item': planks}}, 'pattern': ['# #', '#P#', '# #'],
        'result': {'count': 16, 'id': f'{NS}:{ladder}'}})
write_json('data/minecraft/recipe/bookshelf.json', {
    'type': 'minecraft:crafting_shaped', 'category': 'building', 'group': 'bookshelf',
    'key': {'#': {'item': 'minecraft:oak_planks'}, 'X': {'item': 'minecraft:book'}}, 'pattern': ['###', 'XXX', '###'],
    'result': {'count': 1, 'id': 'minecraft:bookshelf'}})
write_json('data/minecraft/recipe/ladder.json', {
    'type': 'minecraft:crafting_shaped', 'category': 'misc', 'group': 'ladder',
    'key': {'#': {'item': 'minecraft:stick'}, 'P': {'item': 'minecraft:oak_planks'}}, 'pattern': ['# #', '#P#', '# #'],
    'result': {'count': 16, 'id': 'minecraft:ladder'}})
for kind in ['block', 'item']:
    write_json(f'data/{NS}/tags/{kind}/bookshelves.json', {'values': bookshelves})
    write_json(f'data/{NS}/tags/{kind}/ladders.json', {'values': ladders})
for tag, values in [('enchantment_power_provider', [f'#{NS}:bookshelves']), ('climbable', [f'#{NS}:ladders']),
                    ('terracotta', [f'#{NS}:terracotta_blocks'])]:
    write_json(f'data/minecraft/tags/block/{tag}.json', {'replace': False, 'values': values})
# Crimson and warped don't burn (vanilla's non_flammable_wood item tag keeps them out of furnaces).
write_json('data/minecraft/tags/item/non_flammable_wood.json', {'replace': False, 'values': [
    f'{NS}:{wood}_{kind}' for wood in NETHER_WOODS for kind in ['bookshelf', 'ladder']]})

# Pickaxe blocks (data/minecraft/tags/block/mineable/pickaxe.json lists this tag).
write_json(f'data/{NS}/tags/block/stone_cut_blocks.json', {'values': stone_cut})
stone_walls = [f'{NS}:{wall}' for wall in STONE_WALLS] + [ice_cut['wall']] + terracotta_cut['wall']
for kind in ['block', 'item']:
    write_json(f'data/minecraft/tags/{kind}/stairs.json', {'replace': False, 'values': all_stairs + more_stairs})
    write_json(f'data/minecraft/tags/{kind}/walls.json', {'replace': False, 'values': stone_walls})
    write_json(f'data/minecraft/tags/{kind}/slabs.json', {'replace': False, 'values': all_slabs + [ice_cut['slab']] + terracotta_cut['slab']})

lang_file = os.path.join(ROOT, 'assets', NS, 'lang', 'en_us.json')
with open(lang_file, encoding='utf-8') as f:
    lang = json.load(f)
lang.update(names)
with open(lang_file, 'w', encoding='utf-8', newline='\n') as f:
    json.dump(lang, f, indent='\t', ensure_ascii=False)
    f.write('\n')

# ---------------------------------------------------------------- layered carpets

CARPETS = [(f'{color}_carpet', f'minecraft:block/{color}_wool') for color in COLORS] + [('moss_carpet', 'minecraft:block/moss_block')]

for layers in range(2, MAX_LAYERS + 1):
    full = layers == MAX_LAYERS
    side = {'uv': [0, 16 - layers, 16, 16], 'texture': '#wool'}
    write_json(f'assets/{NS}/models/block/carpet_layers_{layers}.json', {
        'parent': 'minecraft:block/block',
        'textures': {'particle': '#wool'},
        'elements': [{
            'from': [0, 0, 0], 'to': [16, layers, 16],
            'faces': {
                'down': {'uv': [0, 0, 16, 16], 'texture': '#wool', 'cullface': 'down'},
                'up': dict({'uv': [0, 0, 16, 16], 'texture': '#wool'}, **({'cullface': 'up'} if full else {})),
                'north': dict(side, cullface='north'),
                'south': dict(side, cullface='south'),
                'west': dict(side, cullface='west'),
                'east': dict(side, cullface='east'),
            },
        }],
    })

for carpet, texture in CARPETS:
    variants = {'layers=1': {'model': f'minecraft:block/{carpet}'}}
    for layers in range(2, MAX_LAYERS + 1):
        model = f'{NS}:block/carpet/{carpet}_{layers}'
        write_json(f'assets/{NS}/models/block/carpet/{carpet}_{layers}.json', {'parent': f'{NS}:block/carpet_layers_{layers}', 'textures': {'wool': texture}})
        variants[f'layers={layers}'] = {'model': model}
    write_json(f'assets/minecraft/blockstates/{carpet}.json', {'variants': variants})
    block_id = f'minecraft:{carpet}'
    write_json(f'data/minecraft/loot_table/blocks/{carpet}.json', {
        'type': 'minecraft:block',
        'pools': [{'rolls': 1.0, 'bonus_rolls': 0.0, 'entries': [{
            'type': 'minecraft:item', 'name': block_id,
            'functions': [{'function': 'minecraft:set_count', 'count': float(layers), 'add': False,
                           'conditions': [{'condition': 'minecraft:block_state_property', 'block': block_id, 'properties': {'layers': str(layers)}}]}
                          for layers in range(2, MAX_LAYERS + 1)]}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}]}],
        'random_sequence': f'minecraft:blocks/{carpet}',
    })

print(f'wrote {len(COLORS) * len(MATERIALS)} stairs and slabs, {len(STONE_WALLS)} stone walls, {len(MORE_STAIRS)} more stairs '
      f', {len(TERRACOTTA_COLORS)} colours of terracotta blocks, {len(WOODS)} bookshelves and ladders and {len(CARPETS)} layered carpets')
