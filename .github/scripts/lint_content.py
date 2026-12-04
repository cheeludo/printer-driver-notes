#!/usr/bin/env python3
"""Checks the mod's data files without starting the game (seconds, on every build).

Every JSON file parses; every animation and interaction index lists files that exist (and every file is listed);
every animation an interaction uses exists; every item has a model, a texture and a name; every sound file
named in sounds.json exists; every talk topic has words to match and lines to say, with no repeats.
Exit code 1 (and a list) if anything is wrong.
"""
import json, os, re, sys, glob

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources")
C = os.path.join(ROOT, "girlfriend-mod-content")
A = os.path.join(ROOT, "assets", "girlfriend-mod")
problems = []


def bad(msg):
    problems.append(msg)


def load(path):
    try:
        with open(path, encoding="utf-8") as f:
            return json.load(f)
    except Exception as e:
        bad(f"{os.path.relpath(path, ROOT)}: does not parse ({e})")
        return None


# every JSON parses
for path in glob.glob(os.path.join(ROOT, "**", "*.json"), recursive=True):
    load(path)


def index_check(folder):
    idx = load(os.path.join(C, folder, "index.json")) or {}
    listed = idx.get("files", [])
    present = {os.path.splitext(f)[0] for f in os.listdir(os.path.join(C, folder)) if f.endswith(".json") and f != "index.json"}
    for f in listed:
        if f not in present:
            bad(f"{folder}/index.json lists '{f}' but there's no {f}.json")
    for f in sorted(present - set(listed)):
        bad(f"{folder}/{f}.json is not in {folder}/index.json (it will never load)")
    if len(listed) != len(set(listed)):
        bad(f"{folder}/index.json lists something twice")
    return set(listed)


anims = index_check("animations")
inters = index_check("interactions")

# interactions only use animations that exist
for name in inters:
    d = load(os.path.join(C, "interactions", name + ".json")) or {}
    for st in d.get("stages", []):
        for key in ("girlfriend_animation", "player_animation"):
            a = st.get(key)
            if a and a not in anims:
                bad(f"interactions/{name}.json stage '{st.get('id')}' uses animation '{a}', which doesn't exist")
        for ch in st.get("choices", []) or []:
            nxt = ch.get("next")
            if nxt and nxt not in {s.get("id") for s in d.get("stages", [])} and nxt not in ("end", "stop"):
                bad(f"interactions/{name}.json choice '{ch.get('label')}' goes to stage '{nxt}', which doesn't exist")

# animations: a length, and keyframes inside it
for name in anims:
    d = load(os.path.join(C, "animations", name + ".json")) or {}
    length = d.get("length")
    if not isinstance(length, (int, float)) or length <= 0:
        bad(f"animations/{name}.json has no length")
        continue
    for bone, chans in (d.get("bones") or {}).items():
        if not isinstance(chans, dict):
            continue
        for ch, frames in chans.items():
            if not isinstance(frames, dict):
                continue
            vals = [v.get("value") if isinstance(v, dict) else v for v in frames.values()]
            if all(v == vals[0] for v in vals):
                continue  # a held pose: the same all the way through, so the times don't matter
            for t in frames:
                if re.fullmatch(r"-?[0-9.]+", str(t)) and float(t) > length:
                    bad(f"animations/{name}.json {bone}.{ch} has a keyframe at {t}, after the end ({length})")

# items: model, texture, name
lang = load(os.path.join(A, "lang", "en_us.json")) or {}
for f in sorted(os.listdir(os.path.join(A, "items"))):
    item = f[:-5]
    d = load(os.path.join(A, "items", f)) or {}
    s = json.dumps(d)
    for model in set(re.findall(r'"girlfriend-mod:(item/[a-z0-9_/]+)"', s)):
        mpath = os.path.join(A, "models", model + ".json")
        if not os.path.exists(mpath):
            bad(f"items/{f} points at model {model}, which doesn't exist")
            continue
        m = load(mpath) or {}
        for tex in set(re.findall(r'"girlfriend-mod:([a-z0-9_/]+)"', json.dumps(m.get("textures", {})))):
            if not os.path.exists(os.path.join(A, "textures", tex + ".png")):
                bad(f"models/{model}.json uses texture {tex}, which doesn't exist")
    if f"item.girlfriend-mod.{item}" not in lang and f"block.girlfriend-mod.{item}" not in lang:
        bad(f"item {item} has no name in en_us.json")

# sounds
snd = load(os.path.join(A, "sounds.json")) or {}
for ev, d in snd.items():
    for s in d.get("sounds", []):
        name = s if isinstance(s, str) else s.get("name")
        if name and name.startswith("girlfriend-mod:") and not (isinstance(s, dict) and s.get("type") == "event"):
            p = os.path.join(A, "sounds", name.split(":", 1)[1] + ".ogg")
            if not os.path.exists(p):
                bad(f"sounds.json {ev}: {name}.ogg doesn't exist")

# talk topics: words, lines, no repeats
topics = {}
for path in glob.glob(os.path.join(C, "talk", "topics_*.txt")):
    key = None
    for n, line in enumerate(open(path, encoding="utf-8"), 1):
        t = line.strip()
        if not t or t.startswith("#"):
            continue
        if t.startswith("[") and t.endswith("]"):
            key = t[1:-1]
            topics.setdefault(key, {"words": 0, "lines": []})
        elif key and t.startswith("@"):
            topics[key]["words"] += len([w for w in t[1:].split("|") if w.strip()])
        elif key:
            topics[key]["lines"].append((os.path.basename(path), n, t))
for key, d in topics.items():
    if not key.startswith("topic."):
        continue
    if d["words"] == 0 and not key.endswith(".high"):  # (".high" sections are extra lines for a topic, not topics)
        bad(f"{key} has no words to match (no @ line)")
    if len(d["lines"]) < 2 and not key.endswith(".high"):
        bad(f"{key} has only {len(d['lines'])} line(s)")
    seen = {}
    for f, n, t in d["lines"]:
        if t in seen:
            bad(f"{f}:{n} repeats a line in {key}")
        seen[t] = 1
        if len(t) > 260:
            bad(f"{f}:{n} is too long for chat ({len(t)} characters)")

# builders: an array picked with "% n" of a world position goes negative west or north of 0 (or below y 0) and
# crashes the build there; Math.floorMod(...) never does
import glob as _glob
for jf in _glob.glob("src/main/java/**/*.java", recursive=True):
    for n, line in enumerate(open(jf, encoding="utf-8"), 1):
        for m in re.finditer(r"\[([^\[\]]*(?:\[[^\]]*\][^\[\]]*)*)\]", line):
            inner = m.group(1)
            if "%" in inner and "floorMod" not in inner and re.search(r"\b(x|y|z|wx|wz|bx|bz|cx|cz|ax|az|tx|tz)\b", inner):
                bad(f"{jf}:{n} picks from an array with % of a position (use Math.floorMod): {inner.strip()[:80]}")

# builders: corals and coral fans are waterlogged unless told otherwise, so one put on a beach shows as a block of water
for jf in _glob.glob("src/main/java/**/*.java", recursive=True):
    for n, line in enumerate(open(jf, encoding="utf-8"), 1):
        for m in re.finditer(r'"((?:dead_)?\w*coral(?:_fan|_wall_fan)?)(\[[^\]"]*\])?"', line):
            if m.group(1).endswith("coral_block"):
                continue
            if "waterlogged" not in (m.group(2) or ""):
                bad(f"{jf}:{n} puts {m.group(1)} down without saying waterlogged=false/true (it defaults to waterlogged)")

# no two methods of a class with the same name and parameter types (a second getJewelry() with another return type
# once got as far as CI: the quick local check only reads the code, it doesn't compile it)
_sig = re.compile(r"^    (?! )(?:(?:public|private|protected|static|final|synchronized|abstract)\s+)*(?:<[^>]+>\s+)?[\w<>\[\],.? ]+?\s+(\w+)\(([^)]*)\)\s*(?:throws [\w., ]+)?\{\s*$")
for jf in _glob.glob("src/**/*.java", recursive=True):
    seen = {}
    for n, line in enumerate(open(jf, encoding="utf-8").read().split("\n")):
        if re.match(r"^\s*(?:(?:public|private|protected|static|final|abstract|sealed)\s+)*(?:class|record|interface|enum)\s", line):
            seen = {}  # (a new type: its own methods)
        m = _sig.match(line)
        if not m or m.group(1) in ("if", "for", "while", "switch", "catch", "return", "new"):
            continue
        params = ",".join(re.sub(r"\s+\w+$", "", p.strip().replace("final ", "")) for p in m.group(2).split(",") if p.strip())
        key = (m.group(1), re.sub(r"\s+", "", params))
        if key in seen:
            bad(f"{jf}:{n + 1} {m.group(1)}({params}) is already in this class (line {seen[key]})")
        seen[key] = n + 1

# an array indexed by a kind (`got[d.kind()]`) is sized from the list of kinds, never by a number: the world-map run
# (4 hours) once died at its very end on `new boolean[5]` after the roadside gained more kinds
for jf in _glob.glob("src/**/*.java", recursive=True):
    lines = open(jf, encoding="utf-8").read().split("\n")
    for n, line in enumerate(lines):
        for m in re.finditer(r"\b(\w+)\[\s*\w+\.kind\(\)\s*\]", line):
            arr = m.group(1)
            for k in range(max(0, n - 12), n + 1):
                d = re.search(r"\b" + arr + r"\s*=\s*new\s+\w+\[\s*(\d+)\s*\]", lines[k])
                if d:
                    bad(f"{jf}:{k + 1} sizes {arr} by the number {d.group(1)} but indexes it by a kind (size it from the list of kinds)")

# vanilla textures that don't exist under the block's own name (the game shows them as missing: purple and black)
NOT_VANILLA_TEXTURES = {"snow_block": "snow", "grass_block": "grass_block_top", "hay_block": "hay_block_side", "bone_block": "bone_block_side",
                        "quartz_block": "quartz_block_side", "smooth_stone_slab": "smooth_stone", "magma_block": "magma", "dried_kelp_block": "dried_kelp_side",
                        "honey_block": "honey_block_side", "slime_block": "slime_block", "crafting_table": "crafting_table_top", "furnace": "furnace_front"}
for root, _, files in os.walk(os.path.join(A, "models")):
    for f in files:
        if not f.endswith(".json"):
            continue
        m = load(os.path.join(root, f)) or {}
        for tex in set(re.findall(r'"minecraft:block/([a-z0-9_/]+)"', json.dumps(m.get("textures", {})))):
            if tex in NOT_VANILLA_TEXTURES and NOT_VANILLA_TEXTURES[tex] != tex:
                bad(f"models/{os.path.relpath(os.path.join(root, f), os.path.join(A, 'models'))} uses minecraft:block/{tex}, which isn't a texture (use {NOT_VANILLA_TEXTURES[tex]})")

# the car textures: every one has its LabPBR material map (_s) so shader packs make it shine
_car = os.path.join(A, "textures", "entity", "car")
if os.path.isdir(_car):
    for f in os.listdir(_car):
        if f.endswith(".png") and not f.endswith("_s.png") and not os.path.exists(os.path.join(_car, f[:-4] + "_s.png")):
            bad(f"textures/entity/car/{f} has no LabPBR map ({f[:-4]}_s.png)")
else:
    bad("textures/entity/car is missing")

# messages over the hotbar (the action bar) don't wrap: a long one runs off both sides of the screen (the jet's controls
# did). Over 80 characters goes to chat instead.
for _root, _, _fs in os.walk(os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))), "src", "main", "java")):
    for _f in _fs:
        if not _f.endswith(".java"):
            continue
        _s = open(os.path.join(_root, _f), encoding="utf-8").read()
        for _m in re.finditer(r'(?:sendSystemMessage|displayClientMessage)\(Component\.literal\("((?:[^"\\]|\\.)*)"\)[^;]*?,\s*true\)', _s):
            if len(_m.group(1)) > 80:
                bad(f"{_f}: action-bar message over 80 characters (runs off the screen; send it to chat): {_m.group(1)[:60]}...")

# "a" before a name she says comes from GirlfriendText.a ("Ooh, a Umbrella!" once): no string ending in "a " + something
for _root, _, _fs in os.walk(os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))), "src", "main", "java")):
    for _f in _fs:
        if not _f.endswith(".java"):
            continue
        for _n, _l in enumerate(open(os.path.join(_root, _f), encoding="utf-8").read().split("\n"), 1):
            for _m in re.finditer(r'"(?:[^"\\]|\\.)*\b[Aa] " \+ ([A-Za-z_][A-Za-z0-9_.]*)', _l):
                if _m.group(1).split(".")[-1].isupper() or _m.group(1).startswith(("CarEntity.FINISHES", "LEVEL_NAMES")):
                    continue  # (fixed words: a table of names that all take "a")
                bad(f"{_f}:{_n} \"a \" + {_m.group(1)}: use GirlfriendText.a(...) for the right article (an Umbrella)")

# the logic tests: every no-argument void method in LogicTest is a test (one without @Test silently never runs), and no
# annotation twice in a row (javac stops there: "not a repeatable annotation")
_lt = os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))), "src", "test", "java", "com", "beckytidus", "girlfriendmod", "LogicTest.java")
if os.path.exists(_lt):
    _lines = open(_lt, encoding="utf-8").read().split("\n")
    for _i, _l in enumerate(_lines):
        if re.match(r"\s*void \w+\(\) \{", _l) and _lines[_i - 1].strip() != "@Test":
            bad(f"LogicTest.java:{_i + 1} {_l.strip()} has no @Test right above it (it would never run)")
        if _l.strip().startswith("@") and _i + 1 < len(_lines) and _lines[_i + 1].strip() == _l.strip():
            bad(f"LogicTest.java:{_i + 1} {_l.strip()} twice in a row")
else:
    bad("src/test/java/.../LogicTest.java is missing")

print(f"lint: {len(anims)} animations, {len(inters)} interactions, {len(os.listdir(os.path.join(A, 'items')))} items, {len(topics)} talk sections checked")
if problems:
    print(f"{len(problems)} problem(s):")
    for p in problems:
        print("  - " + p)
    sys.exit(1)
print("lint: no problems")
