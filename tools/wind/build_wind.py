"""Writes the wind vane's and windmill's resources and the wind's sounds (docs/weather.md, Wind).

- block models: each block's still part (block/wind_vane: a stone base with a tongue showing which way it faces and a
  dark iron pole; block/windmill: a post, a plank housing and the axle 12 pixels up, facing north) and its turning part, drawn by the
  client's WindBlockRenderer (block/wind_vane_arrow, pointing east; block/windmill_sails, four arms with wool sails on
  the north side, spun about the axle, never reaching below the block); all with vanilla textures, so resource packs apply;
- item models (the still and turning parts together), blockstates (turned by facing), loot tables (each drops itself),
  recipes, and the names and subtitles in en_us.json (other lines kept);
- the wind's sounds, made here from shaped noise (numpy, soundfile): ambient/wind/breeze (a seamless loop),
  ambient/wind/howl (a seamless loop) and ambient/wind/gust1-3, and their events in sounds.json (other events kept;
  tools/ice/build_ice.py writes the icicle's and ice crystal's).

The windmill joins minecraft:mineable/axe through tools/troughs/build_troughs.py, the vane mineable/pickaxe (hand-kept).

Run: python tools/wind/build_wind.py   (needs numpy and soundfile: pip install numpy soundfile)
"""
import json
import os

import numpy as np
import soundfile

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
RES = os.path.join(ROOT, 'src', 'main', 'resources')
NS = 'eternalreturn'
RATE = 22050


def write_json(rel, obj, indent=2):
    path = os.path.join(RES, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(obj, f, indent=indent, ensure_ascii=False)
        f.write('\n')


def box(start, end, texture, faces='all'):
    """A model element with every face's UV fitted inside its texture (big elements are stretched, not tiled)."""
    (x1, y1, z1), (x2, y2, z2) = start, end
    sizes = {'north': (x2 - x1, y2 - y1), 'south': (x2 - x1, y2 - y1), 'east': (z2 - z1, y2 - y1), 'west': (z2 - z1, y2 - y1),
             'up': (x2 - x1, z2 - z1), 'down': (x2 - x1, z2 - z1)}
    out = {}
    for face, (w, h) in sizes.items():
        if faces != 'all' and face not in faces:
            continue
        u = min(w, 16)
        v = min(h, 16)
        out[face] = {'uv': [round(8 - u / 2, 3), round(8 - v / 2, 3), round(8 + u / 2, 3), round(8 + v / 2, 3)], 'texture': texture}
    return {'from': list(start), 'to': list(end), 'faces': out}


IRON = 'minecraft:block/anvil'
STONE = 'minecraft:block/smooth_stone'
PLANKS = 'minecraft:block/oak_planks'
LOG = 'minecraft:block/stripped_oak_log'
WOOL = 'minecraft:block/white_wool'

VANE = [
    box((3, 0, 3), (13, 2, 13), '#base'),
    box((7, 1, 0.5), (9, 2, 3), '#iron'),  # the tongue: the way the vane faces (north, before the blockstate's turn)
    box((7.25, 2, 7.25), (8.75, 12, 8.75), '#iron'),
]
ARROW = [
    box((7, 12, 7), (9, 13, 9), '#iron'),
    box((2, 13, 7.5), (13, 14, 8.5), '#iron'),
    box((12, 12, 7.5), (13, 15, 8.5), '#iron'),
    box((13, 12.5, 7.5), (14, 14.5, 8.5), '#iron'),
    box((14, 13, 7.5), (15, 14, 8.5), '#iron'),
    box((1, 12, 7.75), (5, 16, 8.25), '#iron'),
]
# The windmill: its axle 12 pixels up, so the sails (11.5 pixels long) clear the ground it stands on.
HUB_X, HUB_Y = 8, 12
WINDMILL = [
    box((7, 0, 7), (9, 9, 9), '#log'),
    box((5, 9, 3), (11, 15, 13), '#planks'),
    box((7, 11, 1.5), (9, 13, 3), '#log'),
]


def sail_boxes():
    """Four arms through the hub and a wool sail on the trailing side of each, turning about (HUB_X, HUB_Y)."""
    cx, cy = HUB_X, HUB_Y
    reach, inner, width = 11.5, 2.5, 4.0
    out = [box((cx - 1.5, cy - 1.5, 0), (cx + 1.5, cy + 1.5, 1.5), '#log'),
           box((cx - 0.5, cy - reach - 0.5, 0.5), (cx + 0.5, cy + reach + 0.5, 1.5), '#log'),
           box((cx - reach - 0.5, cy - 0.5, 0.5), (cx + reach + 0.5, cy + 0.5, 1.5), '#log')]
    for (x1, y1, x2, y2) in [(cx + 0.5, cy + inner, cx + 0.5 + width, cy + reach),     # up
                             (cx - 0.5 - width, cy - reach, cx - 0.5, cy - inner),     # down
                             (cx + inner, cy - 0.5 - width, cx + reach, cy - 0.5),     # right
                             (cx - reach, cy + 0.5, cx - inner, cy + 0.5 + width)]:    # left
        out.append(box((x1, y1, 0.75), (x2, y2, 1.25), '#wool'))
    return out


SAILS = sail_boxes()
TURNS = {'north': 0, 'east': 90, 'south': 180, 'west': 270}


def models():
    m = f'assets/{NS}/models'
    vane_tex = {'base': STONE, 'iron': IRON, 'particle': IRON}
    mill_tex = {'planks': PLANKS, 'log': LOG, 'wool': WOOL, 'particle': PLANKS}
    write_json(f'{m}/block/wind_vane.json', {'textures': vane_tex, 'elements': VANE})
    write_json(f'{m}/block/wind_vane_arrow.json', {'textures': vane_tex, 'elements': ARROW})
    write_json(f'{m}/block/windmill.json', {'textures': mill_tex, 'elements': WINDMILL})
    write_json(f'{m}/block/windmill_sails.json', {'textures': mill_tex, 'elements': SAILS})
    write_json(f'{m}/item/wind_vane.json', {'parent': 'minecraft:block/block', 'textures': vane_tex, 'elements': VANE + ARROW})
    small = {'gui': {'rotation': [30, 225, 0], 'translation': [0, -2, 0], 'scale': [0.5, 0.5, 0.5]},
             'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.3, 0.3, 0.3]},
             'fixed': {'rotation': [0, 180, 0], 'translation': [0, -2, 0], 'scale': [0.5, 0.5, 0.5]},
             'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.2, 0.2, 0.2]},
             'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 0, 0], 'scale': [0.25, 0.25, 0.25]},
             'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, 0, 0], 'scale': [0.25, 0.25, 0.25]}}
    write_json(f'{m}/item/windmill.json', {'parent': 'minecraft:block/block', 'textures': mill_tex, 'elements': WINDMILL + SAILS, 'display': small})
    for name in ('wind_vane', 'windmill'):
        write_json(f'assets/{NS}/blockstates/{name}.json', {'variants': {
            f'facing={face}': ({'model': f'{NS}:block/{name}', 'y': turn} if turn else {'model': f'{NS}:block/{name}'}) for face, turn in TURNS.items()}})
        write_json(f'data/{NS}/loot_table/blocks/{name}.json', {'type': 'minecraft:block', 'pools': [{
            'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{name}'}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}],
            'random_sequence': f'{NS}:blocks/{name}'})
    recipes = f'data/{NS}/recipe'
    write_json(f'{recipes}/wind_vane.json', {'type': 'minecraft:crafting_shaped', 'category': 'redstone', 'pattern': [' I ', 'III', ' S '],
                                            'key': {'I': {'item': 'minecraft:iron_ingot'}, 'S': {'item': 'minecraft:smooth_stone_slab'}},
                                            'result': {'id': f'{NS}:wind_vane', 'count': 1}})
    write_json(f'{recipes}/windmill.json', {'type': 'minecraft:crafting_shaped', 'category': 'redstone', 'pattern': ['WSW', 'SPS', 'WSW'],
                                           'key': {'W': {'tag': 'minecraft:wool'}, 'S': {'item': 'minecraft:stick'}, 'P': {'tag': 'minecraft:planks'}},
                                           'result': {'id': f'{NS}:windmill', 'count': 1}})


# --- Sounds -------------------------------------------------------------------------------------------------------

def shaped_noise(rng, seconds, shape):
    """Noise that loops seamlessly (made in the frequency domain), its spectrum shaped by shape(frequencies)."""
    n = int(RATE * seconds)
    freqs = np.fft.rfftfreq(n, 1 / RATE)
    spectrum = (rng.normal(size=freqs.size) + 1j * rng.normal(size=freqs.size)) * shape(freqs)
    spectrum[0] = 0
    out = np.fft.irfft(spectrum, n)
    return out / np.max(np.abs(out))


def band(f, low, high, slope=1.0):
    """A soft band-pass: rolls off below low and above high."""
    f = np.maximum(f, 1.0)
    return 1 / (1 + (low / f) ** (2 * slope)) / (1 + (f / high) ** (2 * slope))


def periodic(t, period, cycles, phase=0.0):
    return np.sin(2 * np.pi * cycles * t / period + phase)


def finish(signal, peak=0.7):
    signal = signal - np.mean(signal)
    return signal / np.max(np.abs(signal)) * peak


def breeze(rng):
    seconds = 12.0
    t = np.arange(int(RATE * seconds)) / RATE
    low = shaped_noise(rng, seconds, lambda f: band(f, 60, 500) / np.maximum(f, 20) ** 0.3)
    high = shaped_noise(rng, seconds, lambda f: band(f, 300, 2500) / np.maximum(f, 20) ** 0.5)
    swell = 0.65 + 0.2 * periodic(t, seconds, 2, 0.4) + 0.15 * periodic(t, seconds, 5, 1.7)
    rush = np.clip(0.35 + 0.35 * periodic(t, seconds, 3, 2.1) + 0.2 * periodic(t, seconds, 7, 0.3), 0, 1)
    return finish(swell * (low + 0.45 * rush * high), 0.6)


def howl(rng):
    seconds = 10.0
    t = np.arange(int(RATE * seconds)) / RATE
    # Whistling tones: narrow bands that fade in and out in turn, so the pitch seems to rise and fall.
    tones = np.zeros_like(t)
    for i, (center, cycles) in enumerate([(380, 2), (470, 3), (560, 2), (690, 4), (820, 3)]):
        narrow = shaped_noise(rng, seconds, lambda f, c=center: np.exp(-((f - c) / 12.0) ** 2))
        fade = np.clip(0.5 + 0.7 * periodic(t, seconds, cycles, i * 1.3), 0, 1) ** 2
        tones += narrow * fade
    rumble = shaped_noise(rng, seconds, lambda f: band(f, 40, 300))
    hiss = shaped_noise(rng, seconds, lambda f: band(f, 800, 4000))
    swell = 0.7 + 0.3 * periodic(t, seconds, 3, 0.8)
    return finish(swell * (0.55 * tones / np.max(np.abs(tones)) + 0.6 * rumble + 0.12 * hiss), 0.65)


def gust(rng, seconds):
    n = int(RATE * seconds)
    t = np.arange(n) / RATE
    rise = seconds * rng.uniform(0.3, 0.45)
    env = np.where(t < rise, (t / rise) ** 1.5, np.exp(-3.0 * (t - rise) / (seconds - rise)))
    env *= np.clip((seconds - t) / 0.3, 0, 1)
    low = shaped_noise(rng, seconds, lambda f: band(f, 70, 600))
    high = shaped_noise(rng, seconds, lambda f: band(f, 500, 3500) / np.maximum(f, 20) ** 0.3)
    # The rush of air is brightest at the gust's peak.
    bright = np.exp(-((t - rise) / (0.35 * seconds)) ** 2)
    return finish(env * (low + 0.7 * bright * high), 0.75)


def sounds():
    rng = np.random.default_rng(20261112)
    out = os.path.join(RES, 'assets', NS, 'sounds', 'ambient', 'wind')
    os.makedirs(out, exist_ok=True)
    clips = {'breeze': breeze(rng), 'howl': howl(rng)}
    for i, seconds in enumerate((2.6, 3.2, 2.2), 1):
        clips[f'gust{i}'] = gust(rng, seconds)
    for name, signal in clips.items():
        soundfile.write(os.path.join(out, name + '.ogg'), signal.astype(np.float32), RATE, format='OGG', subtype='VORBIS')

    sounds_file = os.path.join(RES, 'assets', NS, 'sounds.json')
    events = json.load(open(sounds_file, encoding='utf-8')) if os.path.exists(sounds_file) else {}
    events = {k: v for k, v in events.items() if not k.startswith('ambient.wind.')}
    events['ambient.wind.breeze'] = {'sounds': [f'{NS}:ambient/wind/breeze']}
    events['ambient.wind.howl'] = {'subtitle': f'subtitles.{NS}.ambient.wind.howl', 'sounds': [f'{NS}:ambient/wind/howl']}
    events['ambient.wind.gust'] = {'subtitle': f'subtitles.{NS}.ambient.wind.gust', 'sounds': [f'{NS}:ambient/wind/gust{i}' for i in (1, 2, 3)]}
    write_json(f'assets/{NS}/sounds.json', events)
    return len(clips)


def lang():
    lang_file = os.path.join(RES, 'assets', NS, 'lang', 'en_us.json')
    entries = json.load(open(lang_file, encoding='utf-8'))
    entries[f'block.{NS}.wind_vane'] = 'Wind Vane'
    entries[f'block.{NS}.windmill'] = 'Windmill'
    entries[f'subtitles.{NS}.ambient.wind.howl'] = 'Wind howls'
    entries[f'subtitles.{NS}.ambient.wind.gust'] = 'Wind gusts'
    with open(lang_file, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(entries, f, indent='\t', ensure_ascii=False)
        f.write('\n')


def main():
    models()
    count = sounds()
    lang()
    print(f'wind vane, windmill, {count} wind sounds')


if __name__ == '__main__':
    main()
