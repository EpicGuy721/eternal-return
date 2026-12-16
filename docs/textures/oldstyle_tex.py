#!/usr/bin/env python3
"""Old-style (pre-1.14) texture helper for Eternal Return.

Subcommands
  check   <png> [<png> ...] [--kind mob|block|item]
                    Report style metrics and flag modern-looking textures. Kind defaults to a guess
                    from the path (textures/entity -> mob, textures/block -> block, textures/item -> item).
  dither  <in.png> <out.png> [--shades 5] [--step 10] [--seed 1] [--mask mask.png] [--tile]
                    Scatter a few discrete shades of each base color (small palette, no clumps).
  noise   <in.png> <out.png> [--amp 10] [--seed 1] [--mask mask.png] [--tile]
                    Notch-style continuous brightness noise (many fine shades).
  preview <png> [<png> ...] -o sheet.png [--scale 8] [--tiled]
                    Nearest-neighbour upscaled contact sheet. --tiled shows blocks as 3x3 tiles.

Thresholds were calibrated on vanilla 1.12.2/1.13.2 versus 1.21.5 textures; see README.md.
Requires Pillow.
"""
import argparse
import colorsys
import math
import random
import sys
from collections import Counter

from PIL import Image, ImageDraw


def lum(p):
    return 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]


def load(path):
    im = Image.open(path).convert("RGBA")
    if im.height > im.width and im.height % im.width == 0:  # animated strip: first frame
        im = im.crop((0, 0, im.width, im.width))
    return im


def guess_kind(path):
    p = path.replace("\\", "/")
    if "/entity/" in p:
        return "mob"
    if "/block/" in p or "/blocks/" in p:
        return "block"
    if "/item/" in p or "/items/" in p:
        return "item"
    return "mob"


def metrics(path):
    im = load(path)
    w, h = im.size
    a = im.load()
    op = lambda x, y: 0 <= x < w and 0 <= y < h and a[x, y][3] > 0
    opaque = [a[x, y] for y in range(h) for x in range(w) if a[x, y][3] > 0]
    semi = sum(1 for p in opaque if p[3] < 255)

    same = total = subtle = steps = iso = 0
    for y in range(h):
        for x in range(w):
            if not op(x, y):
                continue
            c = a[x, y][:3]
            if all(not op(x + dx, y + dy) or a[x + dx, y + dy][:3] != c
                   for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                iso += 1
            for dx, dy in ((1, 0), (0, 1)):
                if op(x + dx, y + dy):
                    n = a[x + dx, y + dy][:3]
                    total += 1
                    if n == c:
                        same += 1
                    else:
                        d = abs(lum(c) - lum(n))
                        if d > 0.5:
                            steps += 1
                            subtle += d < 6
    counts = Counter(p[:3] for p in opaque)
    covered = cov = 0
    for _, n in counts.most_common():
        cov += 1
        covered += n
        if covered >= 0.9 * len(opaque):
            break

    # Hue shift: hue difference between the darkest and lightest quarter of the main color family.
    hue_shift = 0.0
    fam = []
    for p in opaque:
        hh, s, v = colorsys.rgb_to_hsv(*(x / 255 for x in p[:3]))
        L = lum(p)
        if s > 0.15 and 15 < L < 245:
            fam.append((hh * 360, L))
    if len(fam) >= 12:
        sx = sum(math.cos(math.radians(x)) for x, _ in fam)
        sy = sum(math.sin(math.radians(x)) for x, _ in fam)
        dom = math.degrees(math.atan2(sy, sx)) % 360
        fam = [(((x - dom + 180) % 360) - 180, L) for x, L in fam]
        fam = [f for f in fam if abs(f[0]) < 45]
        if len(fam) >= 12:
            fam.sort(key=lambda f: f[1])
            q = max(1, len(fam) // 4)
            lo = sum(f[0] for f in fam[:q]) / q
            hi = sum(f[0] for f in fam[-q:]) / q
            hue_shift = abs(lo - hi)

    # Seam check for tiling blocks: edge-to-edge contrast versus typical neighbour contrast.
    seam = None
    if len(opaque) == w * h:
        inner = [abs(lum(a[x, y]) - lum(a[x + 1, y])) for y in range(h) for x in range(w - 1)]
        edge = [abs(lum(a[w - 1, y]) - lum(a[0, y])) for y in range(h)] + \
               [abs(lum(a[x, h - 1]) - lum(a[x, 0])) for x in range(w)]
        mi = sum(inner) / len(inner)
        seam = (sum(edge) / len(edge)) / mi if mi else 0

    return dict(size=(w, h), colors=len(counts), cov90=cov,
                same=same / total if total else 0, iso=iso / len(opaque) if opaque else 0,
                subtle=subtle / steps if steps else 0, hue_shift=hue_shift, semi=semi, seam=seam)


def judge(m, kind):
    """Returns (fail_reasons_votes, warnings, notes). Vanilla medians shown as old / modern."""
    votes, warns, notes = [], [], []
    if kind == "mob":
        if m["same"] > 0.40:
            votes.append(f"identical-neighbour share {m['same']:.2f} > 0.40 (old 0.30 / modern 0.47): flat areas or clumps")
        if m["iso"] < 0.25:
            votes.append(f"isolated-pixel share {m['iso']:.2f} < 0.25 (old 0.40 / modern 0.17): not enough scatter")
        if m["cov90"] < 14 and m["subtle"] < 0.12:
            notes.append(f"small palette ({m['cov90']} colors cover 90%): fine if scattered like the references")
    elif kind == "block":
        if m["colors"] < 12:
            votes.append(f"only {m['colors']} colors (old median 24 / modern 7): posterized")
        if m["iso"] < 0.35:
            votes.append(f"isolated-pixel share {m['iso']:.2f} < 0.35 (old 0.48 / modern 0.29): clumped")
        if m["subtle"] < 0.05:
            votes.append(f"subtle shade changes {m['subtle']:.2f} < 0.05 (old 0.16 / modern 0.01): no fine in-between shades")
        if m["size"][0] != 16:
            warns.append(f"block texture is {m['size'][0]} wide; vanilla-scale blocks are 16x16")
        if m["seam"] is not None and m["seam"] > 1.8:
            warns.append(f"tile seam contrast {m['seam']:.1f}x the texture's own neighbour contrast: check tiling")
    elif kind == "item":
        if m["size"] != (16, 16):
            warns.append(f"item is {m['size'][0]}x{m['size'][1]}; vanilla items are 16x16")
    if kind in ("block", "item") and m["hue_shift"] > 6:
        warns.append(f"hue shift {m['hue_shift']:.0f} deg between shadows and highlights (old median ~1 / modern items ~7-9): keep shading in one hue")
    if m["semi"] and kind != "block":
        votes.append(f"{m['semi']} semi-transparent pixels: should be fully opaque or fully clear")
    return votes, warns, notes


def cmd_check(args):
    bad = False
    for path in args.files:
        kind = args.kind or guess_kind(path)
        m = metrics(path)
        votes, warns, notes = judge(m, kind)
        fail = len(votes) >= 2 or any("semi-transparent" in v for v in votes)
        status = "FAIL" if fail else ("WARN" if votes or warns else "OK")
        bad |= fail
        seam = f" seam={m['seam']:.1f}" if m["seam"] is not None and kind == "block" else ""
        print(f"[{status}] ({kind}) {path}  size={m['size'][0]}x{m['size'][1]} colors={m['colors']} cov90={m['cov90']} "
              f"same={m['same']:.2f} iso={m['iso']:.2f} subtle={m['subtle']:.2f} hue_shift={m['hue_shift']:.1f}{seam}")
        for v in votes + warns:
            print("    -", v)
        for n in notes:
            print("    note:", n)
    sys.exit(1 if bad else 0)


def _surface(args, pick):
    rnd = random.Random(args.seed)
    im = Image.open(args.inp).convert("RGBA")
    mask = Image.open(args.mask).convert("L") if args.mask else None
    a = im.load()
    m = mask.load() if mask else None
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, al = a[x, y]
            if not al or (m and m[x, y] < 128):
                continue
            d = pick(rnd)
            a[x, y] = (max(0, min(255, r + d)), max(0, min(255, g + d)), max(0, min(255, b + d)), al)
    im.save(args.out)
    print(f"wrote {args.out}")


def cmd_dither(args):
    k = args.shades // 2
    offsets = [i * args.step for i in range(-k, k + 1)]
    weights = [1.0 / (1 + abs(i)) for i in range(-k, k + 1)]
    _surface(args, lambda rnd: rnd.choices(offsets, weights)[0])


def cmd_noise(args):
    _surface(args, lambda rnd: rnd.randint(-args.amp, args.amp))


def cmd_preview(args):
    ims = []
    for f in args.files:
        im = load(f)
        if args.tiled and im.size == (16, 16):
            t = Image.new("RGBA", (48, 48))
            for i in range(3):
                for j in range(3):
                    t.paste(im, (i * 16, j * 16))
            im = t
        ims.append(im)
    s = args.scale
    cw = max(i.width for i in ims) * s + 10
    ch = max(i.height for i in ims) * s + 20
    cols = min(args.cols, len(ims))
    rows = (len(ims) + cols - 1) // cols
    sheet = Image.new("RGBA", (cw * cols, ch * rows), (60, 60, 60, 255))
    d = ImageDraw.Draw(sheet)
    for i, (f, im) in enumerate(zip(args.files, ims)):
        x, y = (i % cols) * cw, (i // cols) * ch
        big = im.resize((im.width * s, im.height * s), Image.NEAREST)
        sheet.paste(big, (x, y + 15), big)
        d.text((x + 2, y + 2), f.replace("\\", "/").split("/")[-1], fill="white")
    sheet.save(args.out)
    print(f"wrote {args.out}")


def main():
    p = argparse.ArgumentParser()
    sub = p.add_subparsers(dest="cmd", required=True)
    c = sub.add_parser("check"); c.add_argument("files", nargs="+")
    c.add_argument("--kind", choices=["mob", "block", "item"]); c.set_defaults(fn=cmd_check)
    for name, fn in (("dither", cmd_dither), ("noise", cmd_noise)):
        q = sub.add_parser(name); q.add_argument("inp"); q.add_argument("out")
        q.add_argument("--seed", type=int, default=1); q.add_argument("--mask")
        if name == "dither":
            q.add_argument("--shades", type=int, default=5); q.add_argument("--step", type=int, default=10)
        else:
            q.add_argument("--amp", type=int, default=10)
        q.set_defaults(fn=fn)
    v = sub.add_parser("preview"); v.add_argument("files", nargs="+"); v.add_argument("-o", dest="out", required=True)
    v.add_argument("--scale", type=int, default=8); v.add_argument("--cols", type=int, default=4)
    v.add_argument("--tiled", action="store_true"); v.set_defaults(fn=cmd_preview)
    args = p.parse_args()
    args.fn(args)


if __name__ == "__main__":
    main()
