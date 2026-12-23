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


HOOK = hexc("#3a2414")
HOOK_TIP = hexc("#1f1209")


def thorn_hook_texture():
    """Two 3x3 hook sprites for the perpendicular thorn planes (transparent elsewhere).

    Sprite A (u 0-3): for planes containing the outward (z) axis horizontally: stem runs left->right
    (base -> tip) along the middle row and the tip curls up.
    Sprite B (u 4-7): the same hook with the outward axis running top->bottom and the tip curling right.
    """
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    # A: row 1 is the stem, (2,0) the curled tip
    for x in range(3):
        px[x, 1] = HOOK
    px[2, 1] = HOOK_TIP
    px[2, 0] = HOOK_TIP
    # B: column 1 is the stem, (2,2) the curled tip
    for y in range(3):
        px[5, y] = HOOK
    px[5, 2] = HOOK_TIP
    px[6, 2] = HOOK_TIP
    return img


def thorn_shard_texture():
    """8x4 side view of a flying shard; tip at the right (+x in the renderer)."""
    img = Image.new("RGBA", (8, 4), (0, 0, 0, 0))
    px = img.load()
    for x in range(1, 6):
        px[x, 2] = hexc("#5e4229")
    px[0, 1] = hexc("#7d5b39")
    px[0, 3] = hexc("#7d5b39")
    px[6, 2] = HOOK
    px[7, 1] = HOOK_TIP
    px[6, 1] = HOOK_TIP
    return img


def thorns_model(hooks, rnd):
    """Main lichen-style plane plus, per thorn, two crossed flat planes standing out from it."""
    elements = [{
        "from": [0, 0, 0.1], "to": [16, 16, 0.1], "shade": False,
        "faces": {
            "north": {"uv": [16, 0, 0, 16], "texture": "#thorns"},
            "south": {"uv": [0, 0, 16, 16], "texture": "#thorns"},
        },
    }]
    for (u, v) in hooks:
        x0, y0 = u, 15 - v  # texture pixel (u, v) -> model coords on the south-facing side
        depth = 3.1
        flip = rnd.random() < 0.5  # vary which way each hook curls
        # Vertical plane (YZ), at the middle of the thorn's pixel column. West sees base->tip left->right.
        a_w = [0, 0, 3, 3] if not flip else [0, 3, 3, 0]
        a_e = [3, 0, 0, 3] if not flip else [3, 3, 0, 0]
        elements.append({
            "from": [x0 + 0.5, y0 - 1, 0.1], "to": [x0 + 0.5, y0 + 2, depth],
            "faces": {"west": {"uv": a_w, "texture": "#hook"}, "east": {"uv": a_e, "texture": "#hook"}},
        })
        # Horizontal plane (XZ), crossing the first. Up sees rows along +z (base at the top);
        # down's v runs the other way, so its uv is flipped vertically to stay physically consistent.
        b_up = [4, 0, 7, 3] if not flip else [7, 0, 4, 3]
        b_dn = [4, 3, 7, 0] if not flip else [7, 3, 4, 0]
        elements.append({
            "from": [x0 - 1, y0 + 0.5, 0.1], "to": [x0 + 2, y0 + 0.5, depth],
            "faces": {"up": {"uv": b_up, "texture": "#hook"}, "down": {"uv": b_dn, "texture": "#hook"}},
        })
    return {
        "parent": "minecraft:block/block",
        "ambientocclusion": False,
        "render_type": "minecraft:cutout",
        "textures": {"particle": "drytwigs:block/thorns", "thorns": "drytwigs:block/thorns", "hook": "drytwigs:block/thorn_hook"},
        "elements": elements,
    }


# Crackle flower: a papery, rose-like bulb stained yellow, on a knotty woody stem.
CRACKLE_PALETTE = {
    "o": "#7d5a2c",  # underside, deepest fold
    "f": "#b18c4d",  # fold between petals
    "s": "#d2b980",  # shaded paper
    "b": "#ebdeb4",  # paper
    "h": "#fcf6e1",  # paper catching the light
    "l": "#f7dc78",  # light stain
    "y": "#ecb934",  # stain
    "Y": "#cc8c1c",  # heavy stain
    "D": "#3e2b19",  # bark shadow
    "B": "#5f4227",  # bark
    "L": "#83603a",  # bark highlight
}
CRACKLE_FLOWER = [
    "......shhs......",
    "....shfyYfhs....",
    "...hhfyYfyfhb...",
    "..hbflfyyflfbh..",
    "..hbhfllflfhbs..",
    "..shhbhffhhsls..",
    "..fybhhhhhfbyf..",
    "...fybbhsfbYf...",
    "....fYsfylYf....",
    ".....offffo.....",
    "......oDDo......",
    ".......LD.......",
    ".......BD..L....",
    "....L..LDBB.....",
    ".....BBBD.......",
    ".......LD.......",
]


def sprite(rows, palette):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y, row in enumerate(rows):
        assert len(row) == 16, (y, row)
        for x, c in enumerate(row):
            if c != ".":
                px[x, y] = hexc(palette[c])
    return img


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
    sprite(CRACKLE_FLOWER, CRACKLE_PALETTE).save(os.path.join(TEX, "crackle_flower.png"))
    os.makedirs(os.path.join(ROOT, "textures", "entity"), exist_ok=True)
    thorn_shard_texture().save(os.path.join(ROOT, "textures", "entity", "thorn_shard.png"))
    with open(os.path.join(MODELS, "thorns.json"), "w") as f:
        json.dump(thorns_model(hooks, rnd), f, indent=2)
    print("hooks:", hooks)


if __name__ == "__main__":
    main()
