"""Generates Dry Twigs' pixel-art textures and the thorns block model.

Run from the repository root:  python tools/gen_assets.py
Deterministic (fixed seeds), so re-running reproduces the committed assets.
"""
import json
import math
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "drytwigs")
TEX = os.path.join(ROOT, "textures", "block")
MODELS = os.path.join(ROOT, "models", "block")


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


# Dry, sun-bleached stick palette (light -> dark)
STICK = [hexc("#c2a074"), hexc("#a8865a"), hexc("#8f6e45"), hexc("#7a5b37")]
BARK_SHADOW = hexc("#3e2b19")
GAP = [hexc("#2b1d11"), hexc("#33231a"), hexc("#271a0f")]


def line_pixels(x0, y0, angle, length):
    pts = []
    dx, dy = math.cos(angle), math.sin(angle)
    seen = set()
    for i in range(int(length * 2) + 1):
        t = i / 2.0
        p = (int(round(x0 + dx * t)) % 16, int(round(y0 + dy * t)) % 16)
        if p not in seen:
            seen.add(p)
            pts.append(p)
    return pts


def stick_mess(seed, count, min_len, max_len, angle_fn, dull=0):
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = rnd.choice(GAP)
    for _ in range(count):
        x0, y0 = rnd.uniform(0, 16), rnd.uniform(0, 16)
        ang = angle_fn(rnd)
        length = rnd.uniform(min_len, max_len)
        body = STICK[min(len(STICK) - 1, rnd.randrange(len(STICK)) + dull)]
        pts = line_pixels(x0, y0, ang, length)
        # drop shadow one pixel "below" (screen-down) every stick pixel
        for (x, y) in pts:
            sx, sy = x, (y + 1) % 16
            if (sx, sy) not in pts:
                px[sx, sy] = BARK_SHADOW
        for i, (x, y) in enumerate(pts):
            c = body
            # lighter tip on one end, darker knot now and then
            if i == 0:
                c = STICK[max(0, STICK.index(body) - 1)]
            elif rnd.random() < 0.12:
                c = STICK[min(len(STICK) - 1, STICK.index(body) + 1)]
            px[x, y] = c
    return img


def any_angle(rnd):
    return rnd.uniform(0, math.pi)


def thatch_angle(rnd):
    # mostly horizontal layering with a few strays
    if rnd.random() < 0.8:
        return rnd.uniform(-0.45, 0.45)
    return rnd.uniform(0.6, math.pi - 0.6)


def thorns(seed):
    """Dry brown tendrils on a transparent face, small dark spikes, and hook sites on the strands."""
    rnd = random.Random(seed)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    vine = hexc("#6b4a2c")
    vine_hi = hexc("#8c6641")
    vine_lo = hexc("#4a3320")
    spike = hexc("#2a190c")
    strand_pixels = []
    for start_x in (1, 6, 10, 14):
        x = start_x
        pts = []
        for y in range(16):
            if y > 0 and rnd.random() < 0.35:
                nx = max(0, min(15, x + rnd.choice((-1, 1))))
                if nx != x:
                    px[x, y] = vine_lo  # diagonal step: keep the strand connected
                    x = nx
            px[x, y] = vine_hi if rnd.random() < 0.3 else vine
            pts.append((x, y))
        strand_pixels.extend(pts)
        # small 2D spikes jutting diagonally from the stem (what the item icon shows)
        for (x, y) in pts[1::3]:
            d = rnd.choice((-1, 1))
            sx, sy = x + d, y - 1
            if 0 <= sx < 16 and 0 <= sy < 16 and px[sx, sy][3] == 0:
                px[sx, sy] = spike
    hooks = []
    candidates = [p for p in strand_pixels if 1 <= p[0] <= 14 and 2 <= p[1] <= 14]
    rnd.shuffle(candidates)
    for p in candidates:
        if all(abs(p[0] - q[0]) + abs(p[1] - q[1]) >= 5 for q in hooks):
            hooks.append(p)
        if len(hooks) == 8:
            break
    for (x, y) in hooks:
        px[x, y] = vine_lo  # darker base where the 3D thorn meets the stem
    return img, hooks, rnd


def thorn_hook_texture():
    img = Image.new("RGBA", (16, 16), hexc("#3a2414"))
    px = img.load()
    for y in range(16):
        for x in range(8, 16):
            px[x, y] = hexc("#24160b")  # darker hooked tip
    return img


def thorns_model(hooks, rnd):
    hook_faces_base = {f: {"uv": [0, 0, 1, 1], "texture": "#hook"} for f in ("east", "west", "up", "down", "south")}
    hook_faces_tip = {f: {"uv": [8, 0, 9, 1], "texture": "#hook"} for f in ("north", "east", "west", "up", "down", "south")}
    elements = [{
        "from": [0, 0, 0.1], "to": [16, 16, 0.1], "shade": False,
        "faces": {
            "north": {"uv": [16, 0, 0, 16], "texture": "#thorns"},
            "south": {"uv": [0, 0, 16, 16], "texture": "#thorns"},
        },
    }]
    for (u, v) in hooks:
        x0, y0 = u, 15 - v  # texture pixel (u, v) -> model coords on the south-facing side
        depth = rnd.choice((2, 2, 3))
        # stem: 1x1 px pointing straight out of the surface
        elements.append({"from": [x0, y0, 0.1], "to": [x0 + 1, y0 + 1, depth], "faces": hook_faces_base})
        # hooked tip: one pixel bent sideways at the end of the stem
        dx, dy = rnd.choice(((0, 1), (0, -1), (1, 0), (-1, 0)))
        tx, ty = x0 + dx, y0 + dy
        if not (0 <= tx <= 15 and 0 <= ty <= 15):
            tx, ty = x0 - dx, y0 - dy
        elements.append({"from": [tx, ty, depth - 1], "to": [tx + 1, ty + 1, depth], "faces": hook_faces_tip})
    return {
        "parent": "minecraft:block/block",
        "ambientocclusion": False,
        "render_type": "minecraft:cutout",
        "textures": {"particle": "drytwigs:block/thorns", "thorns": "drytwigs:block/thorns", "hook": "drytwigs:block/thorn_hook"},
        "elements": elements,
    }


def main():
    os.makedirs(TEX, exist_ok=True)
    os.makedirs(MODELS, exist_ok=True)
    stick_mess(101, 16, 6, 12, any_angle).save(os.path.join(TEX, "twig_bundle_top.png"))
    stick_mess(202, 15, 7, 13, thatch_angle).save(os.path.join(TEX, "twig_bundle_side.png"))
    stick_mess(303, 26, 2, 4, any_angle, dull=1).save(os.path.join(TEX, "twig_bundle_crunched.png"))
    stick_mess(404, 18, 6, 13, any_angle).save(os.path.join(TEX, "brush_pile_top.png"))
    stick_mess(505, 18, 7, 14, thatch_angle).save(os.path.join(TEX, "brush_pile_side.png"))
    img, hooks, rnd = thorns(606)
    img.save(os.path.join(TEX, "thorns.png"))
    thorn_hook_texture().save(os.path.join(TEX, "thorn_hook.png"))
    with open(os.path.join(MODELS, "thorns.json"), "w") as f:
        json.dump(thorns_model(hooks, rnd), f, indent=2)
    print("hooks:", hooks)


if __name__ == "__main__":
    main()
