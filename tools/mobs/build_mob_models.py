"""Writes the box-UV models of the Bleeper, the Valkyrie, the Angel's wings and the Robot from the tables below.

Each model is written twice from the same table, so the two never drift apart:
- tools/models/<name>.bbmodel, a Blockbench "Modded Entity" project (box UV) to open, look at and paint over;
- src/client/java/com/eternalreturn/client/GeneratedMobModels.java, one static method per model returning its
  TexturedModelData (the hand-written model classes take their parts from it by name and animate them).

Coordinates are Minecraft's model space: y grows downward, the ground is at y 24, the mob faces -z, x is the mob's
left. A part has a pivot (relative to its parent's), a rotation in degrees and cubes (texture offset, corner relative
to the pivot, size, mirror, inflate). Change the tables and rerun:
    python tools/mobs/build_mob_models.py
"""
import json
import math
import os
import uuid

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def cube(u, v, x, y, z, w, h, d, mirror=False, inflate=0.0, name=None):
    return dict(uv=(u, v), at=(x, y, z), size=(w, h, d), mirror=mirror, inflate=inflate, name=name)


def part(name, pivot=(0, 0, 0), rot=(0, 0, 0), cubes=(), children=()):
    return dict(name=name, pivot=pivot, rot=rot, cubes=list(cubes), children=list(children))


# The Bleeper: a creeper drawn tall, an 18-pixel body on 9-pixel legs (2.2 blocks to the top of its head). 64x64.
BLEEPER = dict(texture=(64, 64), png='bleeper/bleeper.png', parts=[
    part('head', (0, -3, 0), cubes=[cube(0, 0, -4, -8, -4, 8, 8, 8)]),
    part('body', (0, -3, 0), cubes=[cube(16, 16, -4, 0, -2, 8, 18, 4)]),
    part('right_hind_leg', (-2, 15, 4), cubes=[cube(0, 16, -2, 0, -2, 4, 9, 4)]),
    part('left_hind_leg', (2, 15, 4), cubes=[cube(0, 16, -2, 0, -2, 4, 9, 4)]),
    part('right_front_leg', (-2, 15, -4), cubes=[cube(0, 16, -2, 0, -2, 4, 9, 4)]),
    part('left_front_leg', (2, 15, -4), cubes=[cube(0, 16, -2, 0, -2, 4, 9, 4)]),
])

# The Valkyrie: a small winged angel in a robe (no legs, as a vex), a winged helm over her hair, both hands on her
# mace. 1.6 blocks tall. 64x64.
VALKYRIE = dict(texture=(64, 64), png='valkyrie/valkyrie.png', parts=[
    part('head', (0, 6, 0), cubes=[cube(0, 0, -4, -8, -4, 8, 8, 8, name='head'), cube(32, 0, -4, -8, -4, 8, 8, 8, inflate=0.5, name='helm')]),
    part('body', (0, 6, 0), cubes=[cube(16, 16, -4, 0, -2, 8, 10, 4)]),
    part('skirt', (0, 16, 0), cubes=[cube(0, 32, -5, 0, -3, 10, 8, 6)]),
    part('right_arm', (-5.5, 7.5, 0), cubes=[cube(40, 16, -1.5, -1.5, -1.5, 3, 10, 3)]),
    part('left_arm', (5.5, 7.5, 0), cubes=[cube(40, 16, -1.5, -1.5, -1.5, 3, 10, 3, mirror=True)]),
    part('right_wing', (-2, 8, 2), (0, -40, 0), cubes=[cube(32, 32, -0.5, -3, 0, 1, 14, 12)]),
    part('left_wing', (2, 8, 2), (0, 40, 0), cubes=[cube(32, 32, -0.5, -3, 0, 1, 14, 12, mirror=True)]),
])

# The Angel's wings and halo, drawn over the player model the Angel uses (its own 64x32 texture): the wings hinge at
# the back of the body (positions relative to the body's pivot), the halo floats over the head (relative to the head's).
ANGEL_WINGS = dict(texture=(64, 32), png='angel/angel_wings.png', parts=[
    part('right_wing', (-2, 2, 2), (10, -35, 0), cubes=[cube(0, 0, -0.5, -4, 0, 1, 18, 14)]),
    part('left_wing', (2, 2, 2), (10, 35, 0), cubes=[cube(0, 0, -0.5, -4, 0, 1, 18, 14, mirror=True)]),
    part('halo', (0, 0, 0), cubes=[cube(32, 0, -5, -11, -5, 10, 1, 1, name='halo_front'), cube(32, 0, -5, -11, 4, 10, 1, 1, name='halo_back'),
                                   cube(32, 4, -5, -11, -4, 1, 1, 8, name='halo_right'), cube(32, 4, 4, -11, -4, 1, 1, 8, name='halo_left')]),
])

# The Robot: a boxy head with an antenna, a chest of steel plate, jointed arms (the blaster in the right hand) and
# legs. 1.9 blocks tall. 64x64.
ROBOT = dict(texture=(64, 64), png='robot/robot.png', parts=[
    part('head', (0, 0, 0), cubes=[cube(0, 0, -4, -8, -4, 8, 8, 8, name='head'), cube(32, 0, -0.5, -11, -0.5, 1, 3, 1, name='antenna')]),
    part('body', (0, 0, 0), cubes=[cube(0, 16, -5, 0, -3, 10, 12, 6)]),
    part('right_arm', (-6.5, 1.5, 0), cubes=[cube(32, 16, -1.5, -1.5, -2, 3, 12, 4)]),
    part('left_arm', (6.5, 1.5, 0), cubes=[cube(32, 16, -1.5, -1.5, -2, 3, 12, 4, mirror=True)]),
    part('right_leg', (-2.5, 12, 0), cubes=[cube(0, 34, -2, 0, -2, 4, 12, 4)]),
    part('left_leg', (2.5, 12, 0), cubes=[cube(0, 34, -2, 0, -2, 4, 12, 4, mirror=True)]),
])

MODELS = {'bleeper': BLEEPER, 'valkyrie': VALKYRIE, 'angel_wings': ANGEL_WINGS, 'robot': ROBOT}


def java_float(f):
    s = repr(float(f))
    return s + 'F'


def java_part(lines, p, parent, var, indent):
    builder = 'ModelPartBuilder.create()'
    for c in p['cubes']:
        u, v = c['uv']
        x, y, z = c['at']
        w, h, d = c['size']
        builder += '\n' + indent + '\t\t'
        if c['name']:
            builder += '// ' + c['name'] + '\n' + indent + '\t\t'
        builder += '.uv(%d, %d)' % (u, v)
        builder += '.mirrored()' if c['mirror'] else ''
        dil = 'new Dilation(inflate + %s)' % java_float(c['inflate']) if c['inflate'] else 'new Dilation(inflate)'
        builder += '.cuboid(%s, %s, %s, %s, %s, %s, %s)' % (java_float(x), java_float(y), java_float(z), java_float(w), java_float(h), java_float(d), dil)
        builder += '.mirrored(false)' if c['mirror'] else ''
    px, py, pz = p['pivot']
    rx, ry, rz = (math.radians(a) for a in p['rot'])
    if any(p['rot']):
        transform = 'ModelTransform.of(%s, %s, %s, %s, %s, %s)' % tuple(java_float(round(n, 5)) for n in (px, py, pz, rx, ry, rz))
    else:
        transform = 'ModelTransform.pivot(%s, %s, %s)' % (java_float(px), java_float(py), java_float(pz))
    child_var = var if p['children'] else None
    prefix = 'ModelPartData %s = ' % child_var if child_var else ''
    lines.append('%s%s%s.addChild("%s", %s,\n%s\t\t%s);' % (indent, prefix, parent, p['name'], builder, indent, transform))
    for i, ch in enumerate(p['children']):
        java_part(lines, ch, child_var, var + '_' + str(i), indent)


def write_java():
    out = ['package com.eternalreturn.client;', '',
           'import net.minecraft.client.model.Dilation;', 'import net.minecraft.client.model.ModelData;',
           'import net.minecraft.client.model.ModelPartBuilder;', 'import net.minecraft.client.model.ModelPartData;',
           'import net.minecraft.client.model.ModelTransform;', 'import net.minecraft.client.model.TexturedModelData;', '',
           '/**', ' * Generated by tools/mobs/build_mob_models.py (with tools/models/<name>.bbmodel) from its tables: do not edit.',
           ' * Each method gives a model\'s parts, every cube grown by inflate (0 for the mob itself, more for an overlay).', ' */',
           '@SuppressWarnings("unused")',
           'public final class GeneratedMobModels {', '\tprivate GeneratedMobModels() {', '\t}']
    for name, m in MODELS.items():
        out.append('')
        out.append('\tpublic static TexturedModelData %s(float inflate) {' % camel(name))
        out.append('\t\tModelData data = new ModelData();')
        out.append('\t\tModelPartData root = data.getRoot();')
        lines = []
        for i, p in enumerate(m['parts']):
            java_part(lines, p, 'root', 'p' + str(i), '\t\t')
        out.extend(lines)
        out.append('\t\treturn TexturedModelData.of(data, %d, %d);' % m['texture'])
        out.append('\t}')
    out.append('}')
    path = os.path.join(ROOT, 'src/client/java/com/eternalreturn/client/GeneratedMobModels.java')
    with open(path, 'w', newline='\n') as f:
        f.write('\n'.join(out) + '\n')


def camel(name):
    head, *rest = name.split('_')
    return head + ''.join(r.capitalize() for r in rest)


def stable_uuid(*keys):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, 'eternalreturn:' + '/'.join(keys)))


def write_bbmodel(name, m):
    elements, groups = [], []

    def walk(p, parent_abs, path):
        pivot = tuple(parent_abs[i] + p['pivot'][i] for i in range(3))
        bb_origin = [-pivot[0], 24 - pivot[1], pivot[2]]
        rot = [-p['rot'][0], -p['rot'][1], p['rot'][2]]
        gid = stable_uuid(name, *path)
        children = []
        for i, c in enumerate(p['cubes']):
            x, y, z = (pivot[k] + c['at'][k] for k in range(3))
            w, h, d = c['size']
            eid = stable_uuid(name, *path, 'cube', str(i))
            elements.append({
                'name': c['name'] or (p['name'] + ('' if i == 0 else '_' + str(i + 1))), 'box_uv': True, 'render_order': 'default',
                'locked': False, 'export': True, 'scope': 0, 'allow_mirror_modeling': True,
                'from': [-(x + w), 24 - (y + h), z], 'to': [-x, 24 - y, z + d], 'autouv': 0, 'color': len(elements) % 8,
                'origin': bb_origin, 'uv_offset': list(c['uv']), 'mirror_uv': c['mirror'], 'inflate': c['inflate'],
                'faces': {f: {'uv': [0, 0, 0, 0], 'texture': 0} for f in ('north', 'east', 'south', 'west', 'up', 'down')},
                'type': 'cube', 'uuid': eid})
            children.append(eid)
        for ch in p['children']:
            children.append(walk(ch, pivot, path + [ch['name']]))
        groups.append({'name': p['name'], 'origin': bb_origin, 'color': 0, 'rotation': rot, 'uuid': gid, 'export': True,
                       'mirror_uv': False, 'isOpen': True, 'locked': False, 'visibility': True, 'autouv': 0, 'selected': False})
        return {'uuid': gid, 'isOpen': True, 'children': children}

    outliner = [walk(p, (0, 0, 0), [p['name']]) for p in m['parts']]
    tw, th = m['texture']
    rel = os.path.relpath(os.path.join(ROOT, 'src/main/resources/assets/eternalreturn/textures/entity', m['png']),
                          os.path.join(ROOT, 'tools/models')).replace(os.sep, '/')
    project = {
        'meta': {'format_version': '5.0', 'model_format': 'modded_entity', 'box_uv': True},
        'name': name, 'model_identifier': name, 'modded_entity_entity_class': '', 'modded_entity_version': '1.17',
        'modded_entity_flip_y': True, 'visible_box': [1, 1, 0], 'variable_placeholders': '', 'variable_placeholder_buttons': [],
        'timeline_setups': [], 'unhandled_root_fields': {}, 'resolution': {'width': tw, 'height': th},
        'elements': elements, 'groups': groups, 'outliner': outliner,
        'textures': [{'name': os.path.basename(m['png']), 'relative_path': rel, 'folder': '', 'namespace': '', 'id': '0', 'group': '',
                      'scope': 0, 'width': tw, 'height': th, 'uv_width': tw, 'uv_height': th, 'particle': False,
                      'use_as_default': False, 'render_mode': 'default', 'render_sides': 'auto', 'frame_time': 1,
                      'frame_order_type': 'loop', 'frame_order': '', 'frame_interpolate': False, 'visible': True,
                      'internal': False, 'saved': True, 'uuid': stable_uuid(name, 'texture')}],
    }
    with open(os.path.join(ROOT, 'tools/models', name + '.bbmodel'), 'w', newline='\n') as f:
        json.dump(project, f, indent='\t')
        f.write('\n')


if __name__ == '__main__':
    for n, mdl in MODELS.items():
        write_bbmodel(n, mdl)
    write_java()
    print('wrote', ', '.join(MODELS))
