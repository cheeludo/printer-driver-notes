#!/usr/bin/env python3
"""Puts a test run together: every "GF CHECK" line from every part of the run, every picture looked at.

Usage: test_report.py <folder>   (each part's files in a subfolder: shots.log and its .png pictures)
Writes <folder>/REPORT.md and prints it. Exit code 1 if any check failed, never reported, or crashed, or if a
picture came out empty (mostly sky, or nearly one colour).
"""
import os, re, sys, glob

root = sys.argv[1] if len(sys.argv) > 1 else "."
checks, failed, unjudged, crashes, shots_bad, pictures_bad, pictures_dark = {}, [], [], [], [], [], []
parts = sorted({os.path.dirname(p) for p in glob.glob(os.path.join(root, "**", "shots.log"), recursive=True)})


def png_stats(path, stretch=False):
    """(share of sky-coloured pixels, number of distinct colours) from a sample of the picture (needs Pillow).
    stretch: judge it with its contrast stretched first (a picture the game dims on purpose)."""
    try:
        from PIL import Image, ImageOps
    except ImportError:
        return None
    im = Image.open(path).convert("RGB")
    if stretch:
        im = ImageOps.autocontrast(im)
    im = im.resize((im.width // 6, im.height // 6))
    px = list(im.get_flattened_data()) if hasattr(im, 'get_flattened_data') else list(im.getdata())
    sky = sum(1 for r, g, b in px if b > 200 and b > r + 25 and g > 120 and r > 90)
    colours = {(r >> 4, g >> 4, b >> 4) for r, g, b in px}
    bright = sum(r + g + b for r, g, b in px) / (3 * max(1, len(px)))
    # detail: how often neighbouring pixels differ clearly (at 480 wide). A camera inside a wall, a tree trunk or
    # her head sees a few huge texels: almost no detail at all.
    g = (ImageOps.autocontrast(Image.open(path).convert("RGB")) if stretch else Image.open(path)).convert("L").resize((480, 270))
    gp = list(g.get_flattened_data()) if hasattr(g, 'get_flattened_data') else list(g.getdata())
    edges = sum(1 for i in range(len(gp) - 1) if (i + 1) % 480 and abs(gp[i] - gp[i + 1]) > 12)
    return (sky / max(1, len(px)), len(colours), bright, edges / len(gp))


# pictures that are meant to be mostly sky (something up in it): not counted as empty
SKY_ON_PURPOSE = ("heli_flying", "jet_takeoff", "jet_flying", "plane_banner_overhead", "sky_planes", "fireworks", "stars", "jet_side", "plane_landed",
                  # (built on the floating test stage, with nothing but sky round it in the test world)
                  "beach_house_", "toy_dreamhouse_6_back_yard",
                  # (a wind turbine seen from below, against the sky)
                  "farm_wind")
# pictures the game dims on purpose (asleep: the whole screen fades): judged with their contrast stretched
DIM_ON_PURPOSE = ("dream_together_",)
# pictures that are meant to be a plain close view (a video feed of a wall, a sign up close)
FLAT_ON_PURPOSE = ("video_cam",)
cams_bad = {}

for part in parts:
    name = os.path.relpath(part, root)
    log = open(os.path.join(part, "shots.log"), encoding="utf-8", errors="replace").read()
    for line in log.splitlines():
        m = re.search(r"GF CHECK ([a-z_0-9]+)(.*)$", line)
        if m:
            cid, rest = m.group(1), m.group(2).strip()
            if rest.endswith("PASS"):
                checks.setdefault(cid, []).append("PASS")
            elif rest.endswith("FAIL"):
                checks.setdefault(cid, []).append("FAIL")
                failed.append(f"[{name}] {cid}: {rest[:600]}")
            continue
        c = re.search(r"GF CAM ([a-z_0-9]+) blocked free=([0-9.]+)", line)
        if c and float(c.group(2)) < 1.0:
            cams_bad[(name, c.group(1))] = line.split("GF CAM ", 1)[1][:200]
        s = re.search(r"GF SHOT ([a-z_0-9]+) (.*)$", line)
        # (the chunk count is only how many the server sent; whether they're all drawn is what counts)
        if s and "allDrawn=false" in s.group(2):
            shots_bad.append(f"[{name}] {s.group(1)}: the world hadn't finished drawing ({s.group(2)})")
        if s and "aim=miss" in s.group(2) and not any(k in s.group(1) for k in SKY_ON_PURPOSE):
            pictures_bad.append(f"[{name}] {s.group(1)}: the middle of the picture looks at nothing (camera aimed at the sky or away)")
    # a first-person picture with somebody standing right in your face (the last look at it counts: one that wandered up is
    # moved off and the picture taken again)
    last_cam = {}
    for c in re.finditer(r"GF CAM ([a-z_0-9]+) (.*)", log):
        last_cam[c.group(1)] = c.group(2)
    for cam, what in last_cam.items():
        if what.startswith("in your face"):
            pictures_bad.append(f"[{name}] {cam}: {what[:120]}")
    # pictures with parts of the world missing: rays through the picture hit something there, the picture shows sky
    # (a picture redrawn and taken again is measured again under the same name: only its last measurement counts)
    last_holes = {}
    for m in re.finditer(r"GF HOLES ([a-z_0-9]+) holes=(\d+)/(\d+)(.*)", log):
        last_holes[m.group(1)] = m
    for m in last_holes.values():
        miss, exp = int(m.group(2)), int(m.group(3))
        # (judged: pictures through your eyes, and lens pictures that weren't retaken through your eyes)
        retook = re.search(r"GF RETAKE " + re.escape(m.group(1)) + r" \(holes from the picture lens\)", log) is not None
        if exp >= 8 and miss * 100 > 15 * exp and not retook and not m.group(1).endswith(("_you_turned_away", "_lens")):
            pictures_bad.append(f"[{name}] {m.group(1)}: parts of the world missing ({miss} of {exp} spots where something stands show sky;{m.group(4)[:80]})")
    for m in re.finditer(r"GF CHECK ([a-z_0-9]+)", log):
        if m.group(1) not in checks:
            unjudged.append(m.group(1))
    if "BUILD FAILED" in log or "Exception in thread" in log:
        crashes.append(f"[{name}] the run stopped early: " + (re.findall(r"(?m)^.*(?:Exception|error:).*$", log) or ["(see shots.log)"])[0][:300])
    # a picture that came out empty is retaken under the same name (GF RETAKE): only its last take is judged
    retaken = set(re.findall(r"GF RETAKE ([a-z_0-9]+) \(", log))
    pngs = sorted(glob.glob(os.path.join(part, "*.png")))
    last_take = {}
    for png in pngs:
        stem0 = re.sub(r"^\d+_", "", os.path.basename(png)[:-4])
        if stem0 in retaken:
            last_take[stem0] = png
    for png in pngs:
        stem0 = re.sub(r"^\d+_", "", os.path.basename(png)[:-4])
        if stem0 in last_take and last_take[stem0] != png:
            continue
        st = png_stats(png, stretch=any(k in os.path.basename(png) for k in DIM_ON_PURPOSE))
        if st is None:
            continue
        skyshare, ncol, bright, detail = st
        base = os.path.basename(png)
        stem = re.sub(r"^\d+_", "", base[:-4])
        if "curtain_up" in base:
            # lifted: the place is drawn (the ground in the lower half of the picture, not sky)
            try:
                from PIL import Image
                im = Image.open(png).convert("RGB")
                im = im.crop((0, int(im.height * 0.55), im.width, int(im.height * 0.8))).resize((80, 20))
                px = list(im.getdata())
                low_sky = sum(1 for r, g, b in px if b > 200 and b > r + 25 and g > 120 and r > 90) / len(px)
                if low_sky > 0.5:
                    pictures_bad.append(f"[{name}] {base}: the curtain lifted before the ground was drawn (sky {low_sky:.0%} in the lower half)")
            except ImportError:
                pass
        if "curtain_down" in base:
            # the arrival curtain: these are meant to be black (and must be: a picture showing the place half there
            # is exactly what it's for)
            if bright > 12 or ncol > 3:
                pictures_bad.append(f"[{name}] {base}: the arrival curtain should be black here (brightness {bright:.0f}, {ncol} colours)")
            continue
        if (name, stem) in cams_bad:
            pictures_bad.append(f"[{name}] {base}: the camera is up against something ({cams_bad[(name, stem)]})")
            continue
        if any(k in base for k in SKY_ON_PURPOSE) and ncol >= 6:
            continue
        if skyshare > 0.8 or (ncol < 6 and bright > 40) or (ncol < 12 and detail < 0.01):
            pictures_bad.append(f"[{name}] {base}: {'mostly sky' if skyshare > 0.8 else 'nearly one colour'} (sky {skyshare:.0%}, {ncol} colours)")
        elif detail < 0.005 and bright > 40 and skyshare < 0.5 and not any(k in base for k in FLAT_ON_PURPOSE):
            pictures_bad.append(f"[{name}] {base}: almost no detail (camera inside a wall, a tree or someone, or right up against it; detail {detail:.4f})")
        elif bright <= 40:
            pictures_dark.append(f"[{name}] {base}: very dark (night or indoors without light?)")

unjudged = sorted(set(unjudged))
n_pass = sum(1 for v in checks.values() if "FAIL" not in v)
out = [f"# Test report", "", f"Parts: {len(parts)}. Checks: {len(checks)} ({n_pass} passed, {len(checks) - n_pass} failed).", ""]
for title, items in (("Failed", failed), ("Stopped early", crashes), ("Checks with no verdict", unjudged),
                     ("Pictures taken before the world finished drawing", shots_bad), ("Pictures that look empty", pictures_bad), ("Very dark pictures (to look at)", pictures_dark)):
    out.append(f"## {title}: {len(items)}")
    out += [f"- {x}" for x in items[:200]]
    out.append("")
text = "\n".join(out)
open(os.path.join(root, "REPORT.md"), "w").write(text)
print(text)
sys.exit(1 if failed or crashes or unjudged or pictures_bad or shots_bad or not checks else 0)
