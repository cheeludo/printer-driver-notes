"""Checks the clothes pictures and their definitions (seconds; run with the data check, from the repo root):

    python3 .github/scripts/test_clothes_pictures.py

For every piece:
  - its JSON parses, has a real slot, a texture name the game accepts, flows only if it's a bottom or an outfit, and is
    listed once in index.json (and index.json lists nothing that isn't there);
  - its picture exists and is a square 64, 256 or 512 wide;
  - anything drawn on her head (hats, bows) has "over_hair" (without it the game never draws it);
  - no stray triangle of fabric by her shoulder (make_clothes.briefs once put the left leg's bit of a bottom there).
For the pieces from make_clothes7 (his reference photos, 2026-12-01, made with Gemini; the buckle boots are
make_clothes6's, so their colour spots aren't checked here), as well:
  - revealing, never bare: tops and outfits cover both cups fully; bottoms and outfits cover the front of her hips
    down between her legs, the middle of her seat and the inside top of each leg (the same rule LogicTest holds the
    skimpier clothes to; calibrated here on the pieces it already passes);
  - each lands on the wardrobe shelf it's meant for;
  - the parts meant to keep their own colour (gold trim, denim, laces, leopard print, buckles, zips, the jewel) aren't
    grey, so the game doesn't tint them, and the parts meant to take her colour are grey;
  - the cap stays above her eyes, shoes and stockings cover the soles of her feet.
Exits 1 on any failure.
"""
import glob
import json
import math
import os
import re
import sys
import numpy as np
from PIL import Image, ImageDraw

ROOT = os.getcwd()
TEX = os.path.join(ROOT, 'src/main/resources/assets/girlfriend-mod/textures/clothes')
DEF = os.path.join(ROOT, 'src/main/resources/girlfriend-mod-content/clothes')
SLOTS = ["top", "bottom", "socks", "shoes", "accessory", "outfit", "jewelry"]
NEW = ['delivery_crop_uniform', 'delivery_cap', 'crop_tank_laceup_shorts', 'latex_corset_garter_shorts',
       'lace_top_fishnets', 'buckle_platform_boots', 'latex_corset_leather_leggings', 'latex_zip_catsuit',
       'gothic_lace_choker', 'plunge_ladder_monokini', 'sling_swimsuit', 'leopard_micro_bikini',
       'cutout_trim_micro_bikini', 'lace_trim_bodysuit', 'latex_halter_mini_dress']
# pieces LogicTest already checks for coverage: the check below must pass them, or it isn't the same rule
CALIBRATION_BODY = ['string_bikini', 'micro_string_bikini', 'cutout_monokini', 'tube_top_micro_shorts', 'crop_cami_micro_skirt']
CALIBRATION_TOP = ['tube_top']

failures = []


def check(ok, what):
    if not ok:
        failures.append(what)
    return ok


def rgba512(name):
    im = Image.open(os.path.join(TEX, name + '.png')).convert('RGBA')
    if im.size != (512, 512):
        im = im.resize((512, 512), Image.NEAREST)
    return np.array(im).astype(int)


def is_grey(px):
    r, g, b = px[0], px[1], px[2]
    return abs(r - g) < 4 and abs(g - b) < 4


# ---------------------------------------------------------------- coverage masks (512 pixels)
def ellipse(cx, cy, rx, ry):
    yy, xx = np.mgrid[0:512, 0:512]
    return ((xx + 0.5 - cx) / rx) ** 2 + ((yy + 0.5 - cy) / ry) ** 2 <= 1


def rect(x0, y0, x1, y1):
    m = np.zeros((512, 512), bool)
    m[y0:y1, x0:x1] = True
    return m


# her cups: 11 across and 11.5 high round each centre (any wider takes in the line between them, which the triangle
# bikinis LogicTest already passes leave bare: the calibration below holds this to the same rule)
CUPS = ellipse(178.5, 193, 11.0, 11.5) | ellipse(205.5, 193, 11.0, 11.5)
CROTCH_FRONT = rect(186, 248, 199, 256) | rect(190, 244, 195, 256)   # the front of her hips, down between her legs
SEAT = rect(282, 248, 295, 256)                                      # the middle of her seat (back of her body)
INNER_LEGS = {'right leg': rect(58, 160, 64, 162), 'left leg': rect(160, 416, 166, 418)}


def coverage(a, name, top, bottom):
    opaque = a[:, :, 3] > 0
    if top:
        miss = CUPS & ~opaque
        check(not miss.any(), f'{name}: her cups show ({int(miss.sum())} pixels uncovered)')
    if bottom:
        for what, m in (('the front between her legs', CROTCH_FRONT), ('the middle of her seat', SEAT), *INNER_LEGS.items()):
            miss = m & ~opaque
            check(not miss.any(), f'{name}: {what} shows ({int(miss.sum())} pixels uncovered)')


def stray_triangle(a):
    """make_clothes.briefs' old bug: the left leg's gusset drawn at the top corner of her body's front, on its own."""
    there = all(a[y, x, 3] for x, y in ((161, 160), (166, 160), (161, 163), (163, 161), (160, 165)))
    outside = [(174, 160), (172, 161), (166, 165), (165, 166), (163, 167)]
    return there and not any(a[y, x, 3] for x, y in outside)


# ---------------------------------------------------------------- wardrobe shelves (ClothingDef.autoShelf)
def auto_shelf(slot, tags, s):
    any_ = lambda *w: any(x in s for x in w)
    if slot == 'top':
        if any_("jacket", "coat", "blazer", "parka", "overshirt", "flannel", "cardigan"): return "Jackets & Coats"
        if any_("sweater", "hoodie", "knit", "fleece", "turtleneck"): return "Sweaters & Hoodies"
        if any_("tee", "tshirt", "t-shirt", "tank"): return "T-Shirts & Tanks"
        if any_("crop", "bustier", "corset", "halter", "tube", "bandeau", "camisole", "bralette"): return "Crop Tops"
        if any_("shirt", "blouse", "button"): return "Shirts & Blouses"
        return "Sweaters & Hoodies" if "warm" in tags else "T-Shirts & Tanks"
    if slot == 'bottom':
        return "Shorts" if "short" in s else "Skirts" if "skirt" in s else "Pants & Jeans"
    if slot == 'outfit':
        if "swim" in tags or any_("bikini", "swim", "towel"): return "Swimwear"
        if "sleep" in tags or any_("pajama", "onesie", "nightgown", "babydoll", "lingerie"): return "Sleepwear"
        if any_("parka", "snow", "tracksuit"): return "Winter"
        if any_("costume", "uniform", "maid", "witch", "bunny", "sailor", "chef", "academy", "kimono", "lolita", "adventurer", "cafe"): return "Costumes & Uniforms"
        if "formal" in tags or any_("gown", "evening", "wedding", "suit", "cocktail"): return "Formal"
        return "Dresses & Sets"
    if slot == 'socks':
        return "Tights & Stockings" if any_("tights", "fishnet", "stocking", "thigh") else "Socks"
    if slot == 'shoes':
        if "slipper" in s: return "Slippers"
        if any_("sneaker", "trainer", "hightop"): return "Sneakers"
        if "boot" in s: return "Boots"
        if any_("loafer", "flat", "sandal"): return "Flats & Sandals"
        if any_("stiletto", "heel", "pump", "platform"): return "Heels"
        return "Flats & Sandals"
    if "glasses" in s: return "Glasses"
    if any_("ring", "necklace", "earring", "bracelet", "choker", "pendant", "locket"): return "Jewelry"
    if any_("hat", "cap", "beanie", "bow", "headband", "ears", "tiara", "veil", "headphones", "hair", "crown", "beret"): return "Hats & Hair"
    return "Scarves & More"


def group(slot):
    return {"top": "Tops", "bottom": "Bottoms", "outfit": "Full Body", "socks": "Socks", "shoes": "Shoes"}.get(slot, "Accessories")


def category(id_, d):
    cat = d.get('category', '').strip()
    if '/' in cat:
        return cat
    return group(d['slot']) + '/' + (cat or auto_shelf(d['slot'], d.get('tags', []), (id_ + ' ' + d.get('name', id_)).lower()))


SHELVES = {
    'delivery_crop_uniform': 'Full Body/Costumes & Uniforms', 'delivery_cap': 'Accessories/Hats & Hair',
    'crop_tank_laceup_shorts': 'Full Body/Casual', 'latex_corset_garter_shorts': 'Full Body/Goth',
    'lace_top_fishnets': 'Socks/Tights & Stockings', 'buckle_platform_boots': 'Shoes/Boots',
    'latex_corset_leather_leggings': 'Full Body/Goth', 'latex_zip_catsuit': 'Full Body/Goth',
    'gothic_lace_choker': 'Accessories/Jewelry', 'plunge_ladder_monokini': 'Full Body/Swimwear',
    'sling_swimsuit': 'Full Body/Swimwear', 'leopard_micro_bikini': 'Full Body/Swimwear',
    'cutout_trim_micro_bikini': 'Full Body/Swimwear', 'lace_trim_bodysuit': 'Full Body/Casual',
    'latex_halter_mini_dress': 'Full Body/Evening',
}

# (x, y) points that must keep their own colour, and points that must take her colour (grey)
FIXED = {
    'delivery_crop_uniform': [(178, 164), (149, 240), (155, 250), (21, 160), (192, 202), (211, 186)],
    'delivery_cap': [(352, 72)],
    'crop_tank_laceup_shorts': [(200, 248), (176, 252), (140, 249), (16, 162), (192, 240)],
    'latex_corset_garter_shorts': [(190, 210), (194, 210), (39, 191), (181, 168)],
    'latex_corset_leather_leggings': [(170, 190), (200, 220), (191, 210), (150, 190)],
    'latex_zip_catsuit': [(192, 230), (192, 250), (189, 206)],
    'gothic_lace_choker': [(192, 177), (192, 172)],
    'leopard_micro_bikini': [(178, 193), (205, 193), (192, 250)],
    'cutout_trim_micro_bikini': [(178, 185), (205, 185), (290, 252)],
    'lace_trim_bodysuit': [(48, 199), (176, 455), (112, 199), (240, 455)],
    'latex_halter_mini_dress': [(192, 161), (288, 230), (288, 250)],
}
TINTED = {
    'delivery_crop_uniform': [(168, 200), (215, 200), (200, 245), (290, 245), (365, 166)],
    'delivery_cap': [(352, 50), (290, 70), (480, 70)],
    'crop_tank_laceup_shorts': [(176, 195), (208, 195), (288, 200)],
    'latex_corset_garter_shorts': [(184, 218), (200, 248), (290, 220)],
    'lace_top_fishnets': [(3, 200), (40, 165), (170, 421), (167, 456)],
    'latex_corset_leather_leggings': [(40, 220), (290, 250), (168, 470)],
    'latex_zip_catsuit': [(180, 230), (40, 220), (360, 230), (296, 470), (288, 200)],
    'gothic_lace_choker': [(186, 161)],
    'plunge_ladder_monokini': [(178, 193), (205, 193), (192, 254), (288, 250)],
    'sling_swimsuit': [(178, 193), (205, 193), (192, 254), (288, 250)],
    'leopard_micro_bikini': [(160, 205), (240, 205)],
    'cutout_trim_micro_bikini': [(160, 206), (240, 206)],
    'lace_trim_bodysuit': [(192, 220), (176, 200), (48, 180), (176, 440), (300, 230)],
    'latex_halter_mini_dress': [(184, 200), (200, 230), (60, 190), (300, 225)],
}


def main():
    idx = json.load(open(os.path.join(DEF, 'index.json')))['files']
    check(len(idx) == len(set(idx)), 'index.json lists a piece twice: ' + str(sorted({i for i in idx if idx.count(i) > 1})))
    files = sorted(os.path.basename(f)[:-5] for f in glob.glob(os.path.join(DEF, '*.json')) if not f.endswith('index.json'))
    check(set(idx) == set(files), f'index.json and the files differ: only listed {sorted(set(idx) - set(files))}, '
                                  f'not listed {sorted(set(files) - set(idx))}')
    defs = {}
    for id_ in files:
        try:
            d = json.load(open(os.path.join(DEF, id_ + '.json')))
        except ValueError as e:
            check(False, f'{id_}.json does not parse: {e}')
            continue
        defs[id_] = d
        slot = d.get('slot', 'top').lower()
        check(slot in SLOTS, f'{id_}: slot {slot!r}')
        tex = d.get('texture', id_)
        check(re.fullmatch(r'[a-z0-9_.\-]{1,64}', tex) is not None, f'{id_}: texture name {tex!r}')
        check(not d.get('flow') or slot in ('bottom', 'outfit'), f'{id_}: only bottoms and outfits can flow')
        path = os.path.join(TEX, tex + '.png')
        if not check(os.path.exists(path), f'{id_}: no picture {tex}.png'):
            continue
        im = Image.open(path)
        check(im.size[0] == im.size[1] and im.size[0] in (64, 256, 512), f'{id_}: picture is {im.size}')
        a = rgba512(tex)
        head = (a[:128, :, 3] > 0).any()
        if id_ in NEW:
            check(not head or d.get('over_hair', False), f'{id_}: draws on her head without "over_hair" (the game would skip it)')
        check(not stray_triangle(a), f'{id_}: a stray triangle of fabric by her shoulder (160, 160)')

    # the coverage check is the same rule LogicTest holds the skimpier clothes to
    for name in CALIBRATION_BODY:
        coverage(rgba512(name), f'(calibration) {name}', top=True, bottom=True)
    for name in CALIBRATION_TOP:
        coverage(rgba512(name), f'(calibration) {name}', top=True, bottom=False)

    for id_ in NEW:
        if not check(id_ in defs, f'{id_}: missing'):
            continue
        d = defs[id_]
        check(d.get('texture') == id_, f'{id_}: texture should be its own name')
        a = rgba512(id_)
        check(Image.open(os.path.join(TEX, id_ + '.png')).size == (512, 512), f'{id_}: should be drawn at 512')
        slot = d['slot']
        coverage(a, id_, top=slot in ('top', 'outfit'), bottom=slot in ('bottom', 'outfit'))
        check(category(id_, d) == SHELVES[id_], f'{id_}: on the shelf {category(id_, d)}, meant for {SHELVES[id_]}')
        for x, y in FIXED.get(id_, []):
            px = a[y, x]
            check(px[3] > 0 and not is_grey(px), f'{id_}: ({x}, {y}) should keep its own colour, is {tuple(px)}')
        for x, y in TINTED.get(id_, []):
            px = a[y, x]
            check(px[3] > 0 and is_grey(px), f'{id_}: ({x}, {y}) should take her colour (grey), is {tuple(px)}')
        opaque = a[:, :, 3] > 0
        greys = sum(1 for y, x in zip(*np.nonzero(opaque)) if is_grey(a[y, x]))
        check(greys >= 0.08 * opaque.sum(), f'{id_}: hardly anything takes her colour ({greys} of {int(opaque.sum())})')
        check('default_color' in d, f'{id_}: no default colour')
        if slot in ('shoes', 'socks'):
            for (x0, y0) in ((64, 128), (192, 384)):
                sole = a[y0:y0 + 32, x0:x0 + 32, 3] > 0
                check(sole.any(), f'{id_}: the sole of a foot ({x0}, {y0}) is bare')
        if slot == 'outfit' and 'swim' in d.get('tags', []):
            check('light' in d['tags'], f'{id_}: swimwear should be "light" like the other swimwear')

    # the cap stays above her eyes (her eyes are at v11-14 on her face: y 88+)
    cap = rgba512('delivery_cap')
    check(not (cap[88:128, 320:384, 3] > 0).any(), 'delivery_cap: covers her eyes (hat layer, front)')
    check(not (cap[88:128, 64:128, 3] > 0).any(), 'delivery_cap: covers her eyes (face)')
    check((cap[0:64, 320:384, 3] > 0).all(), 'delivery_cap: the top of the cap has holes')
    check(defs['delivery_cap'].get('over_hair') is True, 'delivery_cap: needs over_hair')
    # the boots reach up to below her knee and the stockings to mid-thigh, on both legs
    boots, nets = rgba512('buckle_platform_boots'), rgba512('lace_top_fishnets')
    for dy in (0, 256):
        check((boots[200 + dy:256 + dy, 32:64, 3] > 0).all() if dy == 0 else (boots[200 + dy:256 + dy, 160:192, 3] > 0).all(),
              f'buckle_platform_boots: the shaft has holes (leg at +{dy})')
        x0 = 0 if dy == 0 else 128
        check((nets[164 + dy:167 + dy, x0:x0 + 128, 3] > 0).all(), f'lace_top_fishnets: the band at the top is broken (leg at +{dy})')
        holes = (nets[180 + dy:256 + dy, x0:x0 + 128, 3] == 0).mean()
        check(0.5 < holes < 0.9, f'lace_top_fishnets: the net should be see-through, {holes:.0%} holes (leg at +{dy})')

    # the bodysuit covers her up: her whole middle, and both legs all the way round to mid-thigh (v25)
    bs = rgba512('lace_trim_bodysuit')
    check((bs[176:256, 160:224, 3] > 0).all(), 'lace_trim_bodysuit: her front is bare somewhere between bust and hips')
    check((bs[166:256, 256:320, 3] > 0).all(), 'lace_trim_bodysuit: her back is bare somewhere')
    check((bs[160:196, 0:128, 3] > 0).all() and (bs[416:452, 128:256, 3] > 0).all(), 'lace_trim_bodysuit: a leg is bare above mid-thigh')

    # the latex mini covers her from the halter collar to mid-thigh at the front, and her back from her waist down
    ld = rgba512('latex_halter_mini_dress')
    check((ld[163:256, 180:204, 3] > 0).all() and (ld[186:256, 160:224, 3] > 0).all(), 'latex_halter_mini_dress: her front is bare somewhere')
    check((ld[200:256, 256:320, 3] > 0).all(), 'latex_halter_mini_dress: her lower back is bare')
    check((ld[160:194, 0:128, 3] > 0).all() and (ld[416:450, 128:256, 3] > 0).all(), 'latex_halter_mini_dress: the skirt is short of mid-thigh')

    if failures:
        print(f'FAIL: {len(failures)} problem(s)')
        for f in failures:
            print('  -', f)
        sys.exit(1)
    print(f'PASS: {len(defs)} pieces checked, {len(NEW)} new ones in detail')


if __name__ == '__main__':
    main()
