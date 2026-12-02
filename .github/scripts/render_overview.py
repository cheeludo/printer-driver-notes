#!/usr/bin/env python3
"""Draws the whole world map as a 3D (isometric) picture from screenshots/map_overview.txt.

Usage: render_overview.py map_overview.txt out.png
"""
import math
import sys

from PIL import Image, ImageDraw, ImageFont

ZONE = {0: (126, 178, 92), 1: (58, 112, 58), 2: (214, 186, 92), 3: (138, 136, 130), 4: (40, 104, 182), 5: (234, 216, 164)}
SHALLOW = (64, 160, 206)
COAST = (70, 150, 196)
SHORE_IDS = ("sunsetshores", "harbor", "isla_azure", "palmcay")
FLAT = (150, 192, 110)


def load(path):
    boxes, hws, rails, stations, grid, rows = [], [], {}, [], None, []
    for line in open(path, encoding="utf-8"):
        p = line.split()
        if not p:
            continue
        if p[0] == "box":
            boxes.append((p[1], int(p[2]), int(p[3]), int(p[4]), int(p[5]), p[6].replace("_", " ")))
        elif p[0] == "hw":
            hws.append(tuple(int(v) for v in p[1:5]))
        elif p[0] == "rail":
            rails[int(p[1])] = [tuple(int(v) for v in q.split(",")) for q in p[2:]]
        elif p[0] == "station":
            stations.append((int(p[1]), int(p[2]), int(p[3])))
        elif p[0] == "grid":
            grid = tuple(int(v) for v in p[1:6])
        elif p[0] == "g":
            rows.append([tuple(int(v) for v in q.split(":")) for q in p[1:]])
    return boxes, hws, rails, stations, grid, rows


def main(src, out):
    boxes, hws, rails, stations, grid, rows = load(src)
    x0, z0, step, cols, nrows = grid
    W, H = 3200, 2200
    span = max(cols, nrows) * step
    s = W / (span * 1.5)                 # blocks to pixels across
    vs = s * 5                           # height (exaggerated so the hills read at this scale)
    cx, cz = x0 + cols * step / 2, z0 + nrows * step / 2
    c30, s30 = math.cos(math.radians(30)), math.sin(math.radians(30))

    def proj(x, z, h=0.0):
        dx, dz = x - cx, z - cz
        return (W / 2 + (dx - dz) * c30 * s, H * 0.52 + (dx + dz) * s30 * s - h * vs)

    img = Image.new("RGB", (W, H), (196, 222, 246))
    d = ImageDraw.Draw(img)
    # the sky fading to the horizon
    for y in range(H):
        t = y / H
        d.line([(0, y), (W, y)], fill=(int(150 + 80 * t), int(190 + 50 * t), int(240 + 10 * t)))
    # the land, back to front
    order = sorted(((r + c, r, c) for r in range(nrows - 1) for c in range(cols - 1)))
    for _, r, c in order:
        hs = [rows[r][c][0], rows[r][c + 1][0], rows[r + 1][c + 1][0], rows[r + 1][c][0]]
        zn = rows[r][c][1]
        x, z = x0 + c * step, z0 + r * step
        pts = [proj(x, z, max(hs[0], 0)), proj(x + step, z, max(hs[1], 0)), proj(x + step, z + step, max(hs[2], 0)), proj(x, z + step, max(hs[3], 0))]
        base = ZONE.get(zn, FLAT)
        h = hs[0]
        if zn == 3 and h > 52:
            base = (236, 240, 244)
        elif zn == 3 and h > 38:
            base = (150, 150, 146)
        if h == 0 and zn not in (4, 5):
            base = FLAT
        if zn == 4 and h >= -1:
            base = SHALLOW
        # light from the north-west: brighter on slopes facing it
        shade = 1.0 + 0.045 * ((hs[3] - hs[0]) + (hs[1] - hs[0]) * -0.5) - 0.03 * (hs[2] - hs[0])
        shade = max(0.6, min(1.35, shade))
        col = tuple(max(0, min(255, int(v * shade))) for v in base)
        d.polygon(pts, fill=col)
    # highways, then the railway
    for a, b, e, f in hws:
        d.line([proj(a, b), proj(e, f)], fill=(52, 52, 58), width=4)
    for l, pts in rails.items():
        colour = (230, 60, 60) if l == 1 else (30, 200, 200)
        d.line([proj(x, z, 4) for x, z in pts] + [proj(*pts[0], 4)], fill=colour, width=3)
    # the places: blocks standing up from the land, the city tallest
    font = None
    for size in (30, 22):
        try:
            font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", size)
            break
        except OSError:
            continue
    small = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 22) if font else None
    labels = []
    for bid, bx0, bz0, bx1, bz1, label in sorted(boxes, key=lambda b: b[1] + b[2] + b[3] + b[4]):
        tall = 40 if bid == "city" else 9 if bid in ("airport", "beach", "club", "garage") else 14
        colour = (90, 96, 120) if bid == "city" else (196, 120, 96) if bid in ("brookfield", "riverton", "estates", "pinehollow", "plains", "sandypoint") else COAST if bid in SHORE_IDS else (128, 112, 168)
        top = [proj(bx0, bz0, tall), proj(bx1, bz0, tall), proj(bx1, bz1, tall), proj(bx0, bz1, tall)]
        right = [proj(bx1, bz0, 0), proj(bx1, bz1, 0), proj(bx1, bz1, tall), proj(bx1, bz0, tall)]
        front = [proj(bx0, bz1, 0), proj(bx1, bz1, 0), proj(bx1, bz1, tall), proj(bx0, bz1, tall)]
        d.polygon(right, fill=tuple(int(v * 0.7) for v in colour))
        d.polygon(front, fill=tuple(int(v * 0.85) for v in colour))
        d.polygon(top, fill=colour, outline=(255, 255, 255))
        if bid not in ("club", "garage", "beach", "airport"):
            labels.append((proj((bx0 + bx1) / 2, (bz0 + bz1) / 2, tall + 6), "City" if bid == "city" else label, bid == "city"))
    for (x, y), text, big in labels:
        f = font if big else small
        w = d.textlength(text, font=f)
        d.rounded_rectangle([x - w / 2 - 6, y - 34, x + w / 2 + 6, y - 6], radius=6, fill=(255, 255, 255))
        d.text((x - w / 2, y - 32), text, fill=(30, 30, 40), font=f)
    # the key
    key = [("Highways", (52, 52, 58)), ("Regional train", (30, 200, 200)), ("High-speed train", (230, 60, 60)), ("Forest", ZONE[1]), ("Fields", ZONE[2]),
           ("Mountains", ZONE[3]), ("Sea & ponds", ZONE[4]), ("Beach", ZONE[5]), ("Countryside towns", (196, 120, 96)), ("Coast & islands", COAST),
           ("Districts & World Tour", (128, 112, 168))]
    kx, ky = 40, 40
    d.rounded_rectangle([kx - 16, ky - 16, kx + 420, ky + len(key) * 40 + 4], radius=12, fill=(255, 255, 255))
    for i, (name, col) in enumerate(key):
        d.rectangle([kx, ky + i * 40 + 6, kx + 36, ky + i * 40 + 30], fill=col)
        d.text((kx + 50, ky + i * 40 + 2), name, fill=(30, 30, 40), font=small)
    img.save(out)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
