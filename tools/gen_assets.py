"""Generates Dry Twigs' pixel-art textures and the thorns block model.

Run from the repository root:  python tools/gen_assets.py
Deterministic, so re-running reproduces the committed assets.
"""
import json
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "drytwigs")
TEX = os.path.join(ROOT, "textures", "block")
MODELS = os.path.join(ROOT, "models", "block")


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


# ---------- twigs ----------
# Colours of vanilla's oak log and planks, dark to light: gap, underside, shade, bark, lit bark, bright bark, broken end.
WOOD = [hexc(h) for h in ("#382b18", "#4c3d26", "#5f4a2b", "#745a36", "#917142", "#a9854f", "#c29d62")]

# Every twig has its place: "x0,y0,x1,y1" from end to end, over the edge means on from the other side. The light comes
# from the upper left. The first line of a layout is the lowest layer, half in the dark; the third lies on top.
CROSSED = (
    "8,4,20,8 0,5,11,9 15,6,15,18 2,5,12,2 2,12,10,4 1,15,9,12 11,13,21,18 6,12,17,8",
    "5,15,14,19 9,13,20,19 0,14,9,17 3,5,14,9 15,2,19,11",
    "4,2,12,5 1,10,9,7 11,8,8,14")  # clear of the corners: with a twig from corner to corner a large heap shows a net
HEAPED = (
    "5,11,16,15 6,2,17,-4 12,13,22,16 5,4,15,7 2,4,12,-1 9,8,15,20 2,15,14,3 8,10,18,7",
    "11,13,18,15 1,11,10,15 8,2,15,2 1,8,11,11 14,5,25,-6",
    "15,6,24,15 13,2,23,7 3,1,14,-5 0,10,9,7")
LAID = (
    "6,0,19,6 15,0,26,2 7,6,20,12 6,3,19,9 1,6,9,9 10,15,18,15 5,14,18,10 5,8,16,12",
    "7,2,19,2 1,10,11,8 6,0,14,4 14,6,24,4 8,14,16,11",
    "14,13,22,13 6,0,17,-2 15,3,25,0")
LAID_TOO = (
    "13,4,26,-9 3,11,13,13 11,8,24,8 9,6,20,10 13,3,26,0 7,0,20,3 4,3,14,1 6,2,19,-11",
    "0,13,11,2 12,14,21,11 10,15,17,14 14,15,24,20 10,9,22,13",
    "11,3,23,9 7,5,15,3 15,8,25,5")
BROKEN = (
    "5,2,10,7 15,13,20,11 0,14,5,16 1,10,3,13 11,9,12,7 3,5,5,4 4,5,4,10 11,14,14,14",
    "15,8,17,3 8,9,8,12 13,9,18,14 14,6,19,6 6,14,9,15 6,2,8,5 14,9,18,11",
    "0,15,2,20 5,12,9,14 7,6,13,0 13,13,13,19")


def numbers(text):
    return [tuple(int(n) for n in item.split(",")) for item in text.split()]


def twigs(layout):
    """Shades (indices of WOOD) of a face covered in twigs, two pixels thick each: the lit side and the one below it."""
    face = [[1] * 16 for _ in range(16)]

    def put(x, y, shade):
        face[y % 16][x % 16] = shade

    for layer, line in enumerate(layout):
        lit = 3 + layer
        for x0, y0, x1, y1 in numbers(line):
            pts = bresenham(x0, y0, x1, y1)
            dx, dy = (1, 0) if abs(y1 - y0) > abs(x1 - x0) else (0, 1)
            body = set(pts) | {(x + dx, y + dy) for x, y in pts}
            for x, y in pts:  # its shadow
                if (x + 2 * dx, y + 2 * dy) not in body:
                    put(x + 2 * dx, y + 2 * dy, 0)
            for x, y in pts:
                put(x + dx, y + dy, lit - 2)
            for x, y in pts:
                put(x, y, lit)
            for x, y in pts[:1] * (layer > 0) + pts[-1:] * (layer > 1):  # where it broke off
                put(x, y, lit + 1)
    return face


def bresenham(x0, y0, x1, y1):
    dx, dy = abs(x1 - x0), abs(y1 - y0)
    sx, sy = 1 if x1 > x0 else -1, 1 if y1 > y0 else -1
    err, pts = dx - dy, [(x0, y0)]
    while (x0, y0) != (x1, y1):
        e = 2 * err
        if e > -dy:
            err -= dy
            x0 += sx
        if e < dx:
            err += dx
            y0 += sy
        pts.append((x0, y0))
    return pts


def paint(face):
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = WOOD[face[y][x]]
    return img


def twig_textures():
    """The faces of the twig bundle and the brush pile by name."""
    return {"twig_bundle_top": paint(twigs(CROSSED)), "twig_bundle_side": paint(twigs(LAID)),
            "twig_bundle_end": paint(twigs(LAID_TOO)), "twig_bundle_crunched": paint(twigs(BROKEN)),
            "brush_pile_top": paint(twigs(HEAPED)), "brush_pile_side": paint(twigs(LAID_TOO))}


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
    for name, img in twig_textures().items():
        img.save(os.path.join(TEX, name + ".png"))
    img, hooks, rnd = thorns(606)
    img.save(os.path.join(TEX, "thorns.png"))
    thorn_hook_texture().save(os.path.join(TEX, "thorn_hook.png"))
    sprite(CRACKLE_FLOWER, CRACKLE_PALETTE).save(os.path.join(TEX, "crackle_flower.png"))
    os.makedirs(os.path.join(ROOT, "textures", "entity"), exist_ok=True)
    thorn_shard_texture().save(os.path.join(ROOT, "textures", "entity", "thorn_shard.png"))
    with open(os.path.join(MODELS, "thorns.json"), "w", newline="\n") as f:
        json.dump(thorns_model(hooks, rnd), f, indent=2)
    print("hooks:", hooks)


if __name__ == "__main__":
    main()
