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


def png_stats(path):
    """(share of sky-coloured pixels, number of distinct colours) from a sample of the picture (needs Pillow)."""
    try:
        from PIL import Image
    except ImportError:
        return None
    im = Image.open(path).convert("RGB")
    im = im.resize((im.width // 6, im.height // 6))
    px = list(im.get_flattened_data()) if hasattr(im, 'get_flattened_data') else list(im.getdata())
    sky = sum(1 for r, g, b in px if b > 200 and b > r + 25 and g > 120 and r > 90)
    colours = {(r >> 4, g >> 4, b >> 4) for r, g, b in px}
    bright = sum(r + g + b for r, g, b in px) / (3 * max(1, len(px)))
    return (sky / max(1, len(px)), len(colours), bright)


# pictures that are meant to be mostly sky (something up in it): not counted as empty
SKY_ON_PURPOSE = ("heli_flying", "plane_banner_overhead", "sky_planes", "fireworks", "stars")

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
        s = re.search(r"GF SHOT ([a-z_0-9]+) (.*)$", line)
        cm = re.search(r"chunks=(\d+)/(\d+)", s.group(2)) if s else None
        if s and ("allDrawn=false" in s.group(2) or (cm and int(cm.group(1)) * 10 < int(cm.group(2)) * 7)):
            shots_bad.append(f"[{name}] {s.group(1)}: the world hadn't finished drawing ({s.group(2)})")
    for m in re.finditer(r"GF CHECK ([a-z_0-9]+)", log):
        if m.group(1) not in checks:
            unjudged.append(m.group(1))
    if "BUILD FAILED" in log or "Exception in thread" in log:
        crashes.append(f"[{name}] the run stopped early: " + (re.findall(r"(?m)^.*(?:Exception|error:).*$", log) or ["(see shots.log)"])[0][:300])
    for png in sorted(glob.glob(os.path.join(part, "*.png"))):
        st = png_stats(png)
        if st is None:
            continue
        skyshare, ncol, bright = st
        base = os.path.basename(png)
        if any(k in base for k in SKY_ON_PURPOSE) and ncol >= 6:
            continue
        if skyshare > 0.8 or (ncol < 6 and bright > 40):
            pictures_bad.append(f"[{name}] {base}: {'mostly sky' if skyshare > 0.8 else 'nearly one colour'} (sky {skyshare:.0%}, {ncol} colours)")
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
