"""Writes the empty 9x6x9 stone-floored GameTest platform (data/drytwigs/structure/platform.nbt)."""
import gzip, os, struct

def s(x): b = x.encode(); return struct.pack(">H", len(b)) + b
def named(tag, name, payload): return bytes([tag]) + s(name) + payload
def i(v): return struct.pack(">i", v)
def compound(items): return b"".join(items) + b"\x00"
def lst(tag, elems): return bytes([tag]) + i(len(elems)) + b"".join(elems)

W, H, L = 9, 6, 9
palette = [compound([named(8, "Name", s("minecraft:stone"))]), compound([named(8, "Name", s("minecraft:air"))])]
blocks = []
for x in range(W):
    for y in range(H):
        for z in range(L):
            blocks.append(compound([named(9, "pos", lst(3, [i(x), i(y), i(z)])), named(3, "state", i(0 if y == 0 else 1))]))
root = named(10, "", compound([
    named(3, "DataVersion", i(3955)),
    named(9, "size", lst(3, [i(W), i(H), i(L)])),
    named(9, "palette", lst(10, palette)),
    named(9, "blocks", lst(10, blocks)),
    named(9, "entities", lst(0, [])),
]))
out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "data", "drytwigs", "structure", "platform.nbt")
os.makedirs(os.path.dirname(out), exist_ok=True)
with gzip.open(out, "wb") as f: f.write(root)
print("wrote", out)
