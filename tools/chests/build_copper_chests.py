"""Writes the old-style copper chest textures and models used when Nostalgic Tweaks draws chests as full blocks.

With Vanilla Backport (optional) its copper chests are drawn by a block entity; Nostalgic Tweaks' "old mod chests" list
(the owner's config) turns that off for them, and Eternal Return then draws them as full blocks the way Nostalgic Tweaks
draws its own old chests (client/OldCopperChests.java). The faces are Nostalgic Tweaks' beta chest faces recoloured into
one hue per weathering stage (shading kept in that hue, the iron latch left grey), the top and bottom the stage's copper
block. The textures sit at the vanilla paths Golden Days uses for its own full-block copper chests
(minecraft:block/<stage>copper_chest_front and so on), so Golden Days replaces them when it is on.

Writes:
  src/main/resources/assets/minecraft/textures/block/<stage>copper_chest_{front,front_left,front_right,back_left,back_right,side}.png
  src/main/resources/assets/eternalreturn/models/block/old_copper_chest/<stage>[_left|_right].json

Needs Pillow and Nostalgic Tweaks' jar in the Gradle cache (./gradlew runClientCompat downloads it).
Run: python tools/chests/build_copper_chests.py
"""
import colorsys
import glob
import io
import json
import os
import pathlib
import zipfile

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2]
TEXTURES = ROOT / "src/main/resources/assets/minecraft/textures/block"
MODELS = ROOT / "src/main/resources/assets/eternalreturn/models/block/old_copper_chest"

# Stage prefix, the copper block on top and bottom, hue (degrees), saturation and brightness scale.
STAGES = [
	("", "copper_block", 18, 0.85, 1.05),
	("exposed_", "exposed_copper", 14, 0.5, 1.0),
	("weathered_", "weathered_copper", 100, 0.42, 0.95),
	("oxidized_", "oxidized_copper", 165, 0.55, 1.0),
]
# Our face name and Nostalgic Tweaks' texture it is made from.
FACES = {
	"front": "chest_front_single",
	"front_left": "chest_front_left",
	"front_right": "chest_front_right",
	"back_left": "chest_back_left",
	"back_right": "chest_back_right",
	"side": "chest_side",
}


def nostalgic_jar():
	cache = os.path.expanduser("~/.gradle/caches/modules-2/files-2.1/maven.modrinth/nostalgic-tweaks")
	jars = sorted(glob.glob(os.path.join(cache, "**", "nostalgic-tweaks-*.jar"), recursive=True))
	jars = [j for j in jars if not j.endswith("-sources.jar")]
	if not jars:
		raise SystemExit("Nostalgic Tweaks' jar isn't in the Gradle cache; run ./gradlew runClientCompat once")
	return jars[-1]


def recolour(image, hue, sat_scale, value_scale):
	out = Image.new("RGBA", image.size)
	for y in range(image.height):
		for x in range(image.width):
			r, g, b, a = image.getpixel((x, y))
			h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
			if a and s >= 0.1:
				s = min(1.0, s * sat_scale)
				v = min(1.0, v * value_scale)
				r, g, b = (round(c * 255) for c in colorsys.hsv_to_rgb(hue / 360, s, v))
			out.putpixel((x, y), (r, g, b, a))
	return out


def write_json(path, data):
	path.parent.mkdir(parents=True, exist_ok=True)
	path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")


def main():
	with zipfile.ZipFile(nostalgic_jar()) as jar:
		sources = {name: Image.open(io.BytesIO(jar.read(f"assets/nostalgic_tweaks/textures/block/{name}.png"))).convert("RGBA")
				for name in FACES.values()}
	TEXTURES.mkdir(parents=True, exist_ok=True)
	for prefix, top, hue, sat, value in STAGES:
		for face, source in FACES.items():
			recolour(sources[source], hue, sat, value).save(TEXTURES / f"{prefix}copper_chest_{face}.png")
		tex = lambda face: f"minecraft:block/{prefix}copper_chest_{face}"
		base = {"parent": "minecraft:block/cube", "textures": {
			"particle": f"minecraft:block/{top}", "down": f"minecraft:block/{top}", "up": f"minecraft:block/{top}",
			"north": tex("front"), "south": tex("side"), "east": tex("side"), "west": tex("side")}}
		name = prefix.rstrip("_") or "copper"
		write_json(MODELS / f"{name}.json", base)
		for side in ("left", "right"):
			model = json.loads(json.dumps(base))
			model["textures"]["north"] = tex(f"front_{side}")
			model["textures"]["south"] = tex(f"back_{side}")
			write_json(MODELS / f"{name}_{side}.json", model)
	print("copper chest textures and models written")


if __name__ == "__main__":
	main()
