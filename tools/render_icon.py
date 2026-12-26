#!/usr/bin/env python3
"""Render the Random Sun Gift Box (Gift.glb) into a 128x128 mod icon PNG.

Offline software renderer - no game launch and no screenshots. It replays how
Minecraft draws the item in an inventory slot:

- geometry + texture: parsed from Gift.glb (same quads GiftGlbLoader bakes in game)
- transform: minecraft:block/block display.gui (rotate X 30, Y 225, scale 0.625)
- lighting: Lighting.Entry.ITEMS_3D light vectors + assets/minecraft/shaders/include/light.glsl
  lightAccum = min(1, (max(0, L0.n) + max(0, L1.n)) * 0.6 + 0.4)
- cutout alpha, nearest texture sampling, transparent background, 4x supersampling

Usage: python render_icon.py
Writes: ../<version>/<mod version>/src/main/resources/assets/pazextra/icon.png for all versions
"""
import json
import os
import struct
import sys
import zlib

SIZE = 128          # final icon size in pixels
SS = 4              # supersampling factor
FILL = 0.90         # fraction of the icon filled by the largest projected dimension
SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
SOURCE_ROOT = os.path.dirname(SCRIPT_DIR)
VERSIONS = ["26.1.x", "26.3"]
MOD_VERSION = "1.1"
GLB_PATH = os.path.join(SOURCE_ROOT, "26.1.x", MOD_VERSION, "src", "main", "resources",
                        "assets", "pazextra", "gltf", "gift.glb")

# --- Minecraft GUI item presentation --------------------------------------

# JOML Quaternionf().rotationXYZ(30 deg, 225 deg, 0) applied to the model basis
# vectors, i.e. columns of the GUI rotation matrix (ItemTransform.apply).
R = (
    (-0.707107, -0.353553, 0.612372),   # R * ex
    (0.0, 0.866025, 0.5),               # R * ey
    (-0.707107, 0.353553, -0.612373),   # R * ez
)
GUI_SCALE = 0.625

# Lighting.Entry.ITEMS_3D vectors computed with JOML from Lighting's matrix:
#   Matrix4f().scaling(1,-1,1).rotateYXZ(1.0821041, 3.2375858, 0)
#             .rotateYXZ(-0.3926991, 2.3561945, 0)
#   transformDirection(0.2, 1, -0.7) and transformDirection(-0.2, 1, 0.7)
LIGHT_0 = (-1.154601, -0.324935, -0.302183)
LIGHT_1 = (-0.128111, -1.207996, 0.233095)

DIRS = {
    "DOWN": (0, -1, 0), "UP": (0, 1, 0),
    "NORTH": (0, 0, -1), "SOUTH": (0, 0, 1),
    "WEST": (-1, 0, 0), "EAST": (1, 0, 0),
}
OPPOSITE = {"DOWN": "UP", "UP": "DOWN", "NORTH": "SOUTH", "SOUTH": "NORTH", "WEST": "EAST", "EAST": "WEST"}


def rot(v):
    return tuple(sum(v[i] * R[i][k] for i in range(3)) for k in range(3))


def light_accum(direction):
    """Directional brightness as used by Minecraft's item shader in the GUI.

    The GUI item atlas pose scales the model by (slot, -slot, slot), so the
    normal reaching the shader has its Y flipped.
    """
    n = rot(DIRS[direction])
    n = (n[0], -n[1], n[2])
    d0 = max(0.0, sum(LIGHT_0[i] * n[i] for i in range(3)))
    d1 = max(0.0, sum(LIGHT_1[i] * n[i] for i in range(3)))
    return min(1.0, (d0 + d1) * 0.6 + 0.4)


def nearest_direction(n):
    ax, ay, az = abs(n[0]), abs(n[1]), abs(n[2])
    if ax >= ay and ax >= az:
        return "EAST" if n[0] > 0 else "WEST"
    if ay >= ax and ay >= az:
        return "UP" if n[1] > 0 else "DOWN"
    return "SOUTH" if n[2] > 0 else "NORTH"


# --- GLB parsing (mirrors GiftGlbLoader) ----------------------------------

COMP = {5121: ("B", 1), 5123: ("H", 2), 5125: ("I", 4), 5126: ("f", 4)}
NCOMP = {"SCALAR": 1, "VEC2": 2, "VEC3": 3}


def load_glb(path):
    data = open(path, "rb").read()
    magic, version, length = struct.unpack("<4sII", data[:12])
    assert magic == b"glTF" and version == 2, "not a glTF 2.0 binary"
    off = 12
    gltf = None
    binc = None
    while off < length:
        clen, ctype = struct.unpack("<I4s", data[off:off + 8])
        chunk = data[off + 8:off + 8 + clen]
        if ctype == b"JSON":
            gltf = json.loads(chunk)
        elif ctype == b"BIN\x00":
            binc = chunk
        off += 8 + clen
    return gltf, binc


def read_accessor(gltf, binc, idx):
    acc = gltf["accessors"][idx]
    bv = gltf["bufferViews"][acc["bufferView"]]
    fmt, size = COMP[acc["componentType"]]
    n = NCOMP[acc["type"]]
    stride = bv.get("byteStride", size * n)
    base = bv.get("byteOffset", 0) + acc.get("byteOffset", 0)
    out = []
    for i in range(acc["count"]):
        vals = struct.unpack_from("<" + fmt * n, binc, base + i * stride)
        out.append(vals if n > 1 else vals[0])
    return out


def mat_identity():
    return [[1, 0, 0, 0], [0, 1, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]]


def mat_mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]


def node_local(n):
    t = n.get("translation", [0, 0, 0])
    q = n.get("rotation", [0, 0, 0, 1])
    s = n.get("scale", [1, 1, 1])
    x, y, z, w = q
    r = [
        [1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
        [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
        [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)],
    ]
    m = mat_identity()
    for i in range(3):
        for j in range(3):
            m[i][j] = r[i][j] * s[j]
        m[i][3] = t[i]
    return m


def xform(m, p):
    return tuple(sum(m[i][j] * p[j] for j in range(3)) + m[i][3] for i in range(3))


def xform_dir(m, v):
    return tuple(sum(m[i][j] * v[j] for j in range(3)) for i in range(3))


def png_decode(png):
    assert png[:8] == b"\x89PNG\r\n\x1a\n"
    pos = 8
    idat = b""
    w = h = 0
    while pos < len(png):
        ln, typ = struct.unpack(">I4s", png[pos:pos + 8])
        body = png[pos + 8:pos + 8 + ln]
        if typ == b"IHDR":
            w, h, bd, ct, comp, flt, inter = struct.unpack(">IIBBBBB", body)
            assert bd == 8 and ct == 6 and inter == 0, (bd, ct, inter)
        elif typ == b"IDAT":
            idat += body
        pos += 12 + ln
    raw = zlib.decompress(idat)
    bpp = 4
    stride = w * bpp
    out = bytearray()
    prev = bytearray(stride)
    p = 0
    for _y in range(h):
        f = raw[p]
        p += 1
        line = bytearray(raw[p:p + stride])
        p += stride
        for i in range(stride):
            a = line[i - bpp] if i >= bpp else 0
            b = prev[i]
            c = prev[i - bpp] if i >= bpp else 0
            if f == 1:
                line[i] = (line[i] + a) & 255
            elif f == 2:
                line[i] = (line[i] + b) & 255
            elif f == 3:
                line[i] = (line[i] + ((a + b) >> 1)) & 255
            elif f == 4:
                pa = abs(b - c)
                pb = abs(a - c)
                pc = abs(a + b - 2 * c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 255
        out += line
        prev = line
    return w, h, bytes(out)


def png_encode(w, h, rgba):
    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)

    raw = b"".join(b"\x00" + bytes(rgba[y * w * 4:(y + 1) * w * 4]) for y in range(h))
    return (b"\x89PNG\r\n\x1a\n"
            + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw, 9))
            + chunk(b"IEND", b""))


def load_model():
    gltf, binc = load_glb(GLB_PATH)
    world = {}

    def walk(i, parent):
        n = gltf["nodes"][i]
        m = mat_mul(parent, node_local(n))
        world[i] = m
        for c in n.get("children", []):
            walk(c, m)

    for root in gltf["scenes"][gltf.get("scene", 0)]["nodes"]:
        walk(root, mat_identity())

    quads = []  # (4 world positions, 4 uvs, facing direction)
    for ni, n in enumerate(gltf["nodes"]):
        if "mesh" not in n:
            continue
        m = world[ni]
        for prim in gltf["meshes"][n["mesh"]]["primitives"]:
            pos = read_accessor(gltf, binc, prim["attributes"]["POSITION"])
            nor = read_accessor(gltf, binc, prim["attributes"]["NORMAL"])
            uv = read_accessor(gltf, binc, prim["attributes"]["TEXCOORD_0"])
            idx = read_accessor(gltf, binc, prim["indices"])
            wp = [xform(m, p) for p in pos]
            wn = [xform_dir(m, v) for v in nor]
            tris = [(idx[i], idx[i + 1], idx[i + 2]) for i in range(0, len(idx), 3)]
            used = [False] * len(tris)
            for ti, (a, b, c) in enumerate(tris):
                if used[ti]:
                    continue
                used[ti] = True
                edges = [(a, b), (b, c), (c, a)]
                found = None
                for ei, (u, v) in enumerate(edges):
                    for tj in range(len(tris)):
                        if used[tj]:
                            continue
                        t2 = tris[tj]
                        if (v, u) in ((t2[0], t2[1]), (t2[1], t2[2]), (t2[2], t2[0])):
                            found = (tj, ei)
                            break
                    if found:
                        break
                tj, ei = found
                used[tj] = True
                u, v = edges[ei]
                x = [q for q in (a, b, c) if q not in (u, v)][0]
                y = [q for q in tris[tj] if q not in (u, v)][0]
                vs = (v, x, u, y)
                avg_n = [sum(wn[vi][k] for vi in vs) for k in range(3)]
                quads.append(([wp[vi] for vi in vs], [uv[vi] for vi in vs], nearest_direction(avg_n)))

    img = gltf["images"][0]
    bv = gltf["bufferViews"][img["bufferView"]]
    png = binc[bv.get("byteOffset", 0):bv.get("byteOffset", 0) + bv["byteLength"]]
    tw, th, tex = png_decode(png)
    tex_access = binc  # keep reference
    _ = tex_access
    return quads, (tw, th, tex)


def render(quads, texture):
    tw, th, tex = texture
    canvas = SIZE * SS

    # Model space -> GUI view space, exactly like Minecraft's GUI item atlas:
    # p2 = 0.625 * R * (p - modelCubeCenter). GiftGlbLoader centers the GLB
    # bounding box on (0.5, 0.5, 0.5), so the center cancels against the -0.5.
    xs = [p[0] for q in quads for p in q[0]]
    ys = [p[1] for q in quads for p in q[0]]
    zs = [p[2] for q in quads for p in q[0]]
    cx = (min(xs) + max(xs)) / 2
    cy = (min(ys) + max(ys)) / 2
    cz = (min(zs) + max(zs)) / 2

    projected = []
    for ps, uvs, facing in quads:
        p2 = []
        for p in ps:
            r = rot((p[0] - cx, p[1] - cy, p[2] - cz))
            p2.append((r[0] * GUI_SCALE, r[1] * GUI_SCALE, r[2] * GUI_SCALE))
        projected.append((p2, uvs, facing))

    min_x = min(p[0] for q in projected for p in q[0])
    max_x = max(p[0] for q in projected for p in q[0])
    min_y = min(p[1] for q in projected for p in q[0])
    max_y = max(p[1] for q in projected for p in q[0])
    mx = (min_x + max_x) / 2
    my = (min_y + max_y) / 2
    # In a 16px inventory slot one "slot unit" is 16 px; scale so the model
    # fills FILL of the canvas, centered.
    k = FILL * canvas / max(max_x - min_x, max_y - min_y)

    zbuf = [[-1e30] * canvas for _ in range(canvas)]
    fb = bytearray(canvas * canvas * 4)

    for p2, uvs, facing in projected:
        # Which side of the quad faces the camera (viewer looks along -Z).
        front = rot(DIRS[facing])[2] > 0.0
        la = light_accum(facing if front else OPPOSITE[facing])
        scr = [(canvas / 2 + (p[0] - mx) * k, canvas / 2 - (p[1] - my) * k, p[2]) for p in p2]
        for tri in ((0, 1, 2), (0, 2, 3)):
            a, b, c = scr[tri[0]], scr[tri[1]], scr[tri[2]]
            ua, ub, uc = uvs[tri[0]], uvs[tri[1]], uvs[tri[2]]
            den = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
            if abs(den) < 1e-9:
                continue
            x0 = max(0, int(min(a[0], b[0], c[0])))
            x1 = min(canvas - 1, int(max(a[0], b[0], c[0])) + 1)
            y0 = max(0, int(min(a[1], b[1], c[1])))
            y1 = min(canvas - 1, int(max(a[1], b[1], c[1])) + 1)
            for py in range(y0, y1 + 1):
                fy = py + 0.5
                zrow = zbuf[py]
                row = py * canvas * 4
                for px in range(x0, x1 + 1):
                    fx = px + 0.5
                    w0 = ((b[1] - c[1]) * (fx - c[0]) + (c[0] - b[0]) * (fy - c[1])) / den
                    if w0 < 0:
                        continue
                    w1 = ((c[1] - a[1]) * (fx - c[0]) + (a[0] - c[0]) * (fy - c[1])) / den
                    if w1 < 0:
                        continue
                    w2 = 1 - w0 - w1
                    if w2 < 0:
                        continue
                    z = w0 * a[2] + w1 * b[2] + w2 * c[2]
                    if z <= zrow[px]:
                        continue
                    u = w0 * ua[0] + w1 * ub[0] + w2 * uc[0]
                    v = w0 * ua[1] + w1 * ub[1] + w2 * uc[1]
                    tx = min(tw - 1, max(0, int(u * tw)))
                    ty = min(th - 1, max(0, int(v * th)))
                    o = (ty * tw + tx) * 4
                    if tex[o + 3] / 255.0 < 0.1:   # cutout: discard like item.fsh
                        continue
                    zrow[px] = z
                    q = row + px * 4
                    fb[q] = min(255, int(round(tex[o] * la)))
                    fb[q + 1] = min(255, int(round(tex[o + 1] * la)))
                    fb[q + 2] = min(255, int(round(tex[o + 2] * la)))
                    fb[q + 3] = 255

    # Downsample (box filter, premultiplied alpha) to the final icon size.
    out = bytearray(SIZE * SIZE * 4)
    n = SS * SS
    for y in range(SIZE):
        for x in range(SIZE):
            sr = sg = sb = sa = 0.0
            for dy in range(SS):
                row = (y * SS + dy) * canvas * 4
                for dx in range(SS):
                    q = row + (x * SS + dx) * 4
                    a = fb[q + 3]
                    if a:
                        sr += fb[q] * a
                        sg += fb[q + 1] * a
                        sb += fb[q + 2] * a
                        sa += a
            o = (y * SIZE + x) * 4
            if sa > 0:
                out[o] = int(round(sr / sa))
                out[o + 1] = int(round(sg / sa))
                out[o + 2] = int(round(sb / sa))
                out[o + 3] = int(round(sa / n))
    return out, (max_x - min_x, max_y - min_y)


def main():
    quads, texture = load_model()
    rgba, (w, h) = render(quads, texture)
    png = png_encode(SIZE, SIZE, rgba)
    written = []
    for v in VERSIONS:
        out = os.path.join(SOURCE_ROOT, v, MOD_VERSION, "src", "main", "resources",
                           "assets", "pazextra", "icon.png")
        with open(out, "wb") as f:
            f.write(png)
        written.append(out)
    print("quads:", len(quads))
    print("projected size (slot units, 1.0 = one GUI slot): %.3f x %.3f" % (w, h))
    for name in ("UP", "DOWN", "NORTH", "SOUTH", "EAST", "WEST"):
        print("  light %-5s = %.4f" % (name, light_accum(name)))
    print("wrote %dx%d icon:" % (SIZE, SIZE))
    for p in written:
        print("  ", p)


if __name__ == "__main__":
    main()
