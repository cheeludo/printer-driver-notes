# Girlfriend Mod: making your own animations, interactions and conversations

Everything is plain JSON. Put your files in your Minecraft folder under:

```
config/girlfriend-mod/
  animations/      <- poses and movement (yours override built-ins with the same file name)
  interactions/    <- things you do together (show up under "Interact ♥" in her menu)
  conversations/   <- Talk button chats with reply choices
  parts/           <- extra body shapes (e.g. her figure)
  builds/          <- your Saved Builds (.nbt), shared by every world
  examples/        <- copies of every built-in file, for reference (not loaded)
```

The file name is the id: `interactions/cuddle.json` has the id `cuddle`.
After editing, run **`/girlfriend reload`** in game (needs cheats/op). It reloads everything,
sends it to every player, and tells you about any mistakes (also in `logs/latest.log`).
On a server only the server needs the files; players get them automatically.

Times are in **ticks**: 20 ticks = 1 second.

---

## 1. Animations

```json
{
  "length": 40,
  "loop": false,
  "loop_start": 0,
  "hold": true,
  "blend_in": 4,
  "blend_out": 5,
  "speed": 1.0,
  "root_pivot": [0, 0, 0],
  "bones": {
    "right_arm": {
      "rotation": {
        "0":  [0, 0, 0],
        "8":  { "value": [-80, -30, 0], "ease": "out_back" },
        "40": [-80, -30, 0]
      }
    },
    "head": { "additive": true, "rotation": { "0": [0,0,0], "10": [15, 0, 0] } },
    "root": { "position": { "0": [0,0,0], "10": [0, 2, 0] } }
  }
}
```

| field | meaning |
|---|---|
| `length` | ticks. Defaults to the last keyframe. |
| `loop` | repeat forever (until whatever started it ends). |
| `loop_start` | with `loop`: play 0→length once, then repeat only `loop_start`→`length` (an intro, then a loop). |
| `hold` | non-looping: keep the last frame until it ends (`true`), or blend back to normal right away (`false`). |
| `blend_in` / `blend_out` | ticks to smoothly blend from / back to the normal pose. |
| `speed` | 2.0 = twice as fast. |
| `root_pivot` | point the whole body rotates around, in pixels from the feet `[left, up, forward]`. `[0,0,0]` = feet, `[0,12,0]` = hips. |

**Bones:** `head`, `body`, `right_arm`, `left_arm`, `right_leg`, `left_leg`, and `root` (the whole body).
Each bone can have `rotation` and/or `position` keyframes. Bones you don't list keep their normal
movement (walking, looking around), so a wave can just move the right arm.

**Rotation** `[x, y, z]` in degrees (Minecraft's own model angles):
- Arms: `x` negative raises the arm forward (`-90` = straight ahead, `-180` = straight up). `x` positive swings it back.
  `y` turns it in/out: **right arm negative = toward the chest**, left arm positive = toward the chest.
  `z` lifts it sideways: **right arm positive = out**, left arm negative = out.
- Legs: like arms (`x` negative = kick forward).
- Head: `x` positive = look down, `y` positive = turn to her right, `z` positive = tilt toward her left shoulder.
- Root: same directions for the whole body. `x` positive leans forward, `y` spins (360 = full turn).
- Tip: to mirror a right-arm pose onto the left arm, keep `x` and flip the signs of `y` and `z`.

**Position** `[x, y, z]` in pixels (1/16 of a block): `+x` = toward her left, `+y` = up, `+z` = forward.
Root position moves the whole body (sitting on the ground is about `[0, -9.6, 0]`).

**`additive: true`** adds the rotation on top of the normal one instead of replacing it
(nice for heads, so she still looks at you while nodding).

**Easing** (how a keyframe is reached from the previous one): `linear`, `step` (jump), `in_sine`, `out_sine`,
`in_out_sine` (default), `in_quad`, `out_quad`, `in_out_quad`, `in_cubic`, `out_cubic`, `in_out_cubic`,
`in_back`, `out_back` (overshoots a bit, very cute for arms), `in_out_back`, `out_elastic`, `out_bounce`.

### Built-in animations you can restyle
Make a file with the same name to replace one:
- Her actions: `emote_hug`, `emote_kiss`, `emote_headpat` (being patted), `emote_dance`, `emote_wave`, `emote_highfive`,
  `emote_pout`, `emote_crouch` (picking flowers), `emote_nod`, `emote_eat`, `emote_happy` (gifts, things you give her),
  `emote_follow`, `emote_stay`, `emote_spin` (new look), `emote_offer` (giving you a present), `emote_cheer` (level up),
  `emote_beg` (asking for something), `emote_shy`, `emote_stand_up`
- Poses she holds: `state_sit`, `state_sulk`
- Menu buttons (you and her together): `pair_hug_gf` / `pair_hug_player`, `pair_kiss_*`, `pair_headpat_player`,
  `pair_highfive_*`, `pair_dance_*`

---

## 2. Interactions

Things you do together. Both of you get animated, she's placed exactly where you want, the camera
can switch to third person, and you can give the player choices between stages.

```json
{
  "name": "Slow dance",
  "description": "Shown when you hover the button.",
  "show_in_menu": true,
  "menu_order": 10,
  "requires": { "tier": "CRUSH", "min_mood": 20, "min_affection": 0, "allow_while_sulking": false },
  "cooldown": 200,
  "position": { "distance": 0.45, "side": 0, "height": 0, "face_each_other": true,
                "girlfriend_yaw_offset": 0, "player_yaw_offset": 0 },
  "camera": "third_person_back",
  "lock_movement": true,
  "cancel_on_sneak": true,
  "stages": [ ... ],
  "rewards": { "affection": 4, "relationship": 2, "mood": 10 },
  "finish_lines": ["Thank you for the dance, {player}~"],
  "craving": { ... }
}
```

- **tiers:** `JUST_MET`, `CRUSH`, `DATING`, `PARTNER`, `SOULMATE`, `FOREVER`.
- **position:** measured from where you stand and look when it starts. `distance` = blocks in front of you
  (negative = behind you), `side` = blocks to your right. With `face_each_other` she turns to face you; set it to
  `false` and she faces the same way you do (e.g. a back hug: `"distance": -0.4, "face_each_other": false`).
  You always face where you were looking.
- **anchor** (optional, furniture): use a nearby bed or chair instead of where you stand. Both of you get placed on it.
  ```json
  "anchor": { "block": "#minecraft:beds", "range": 6,
              "player":     { "offset": [-0.22, 0.5625, 1.45], "yaw": 0 },
              "girlfriend": { "offset": [0.27, 0.5625, 1.45], "yaw": 0 } }
  ```
  `block`: a block id, a `#tag`, or the shortcuts `bed`, `chair`/`stairs`, `slab`. Offsets are blocks in the furniture's own frame
  `[right, up, forward]`, where forward is the way you face when using it (away from a chair's back, toward a bed's foot) and the
  origin is the center of the block's bottom (for a bed: the pillow block). `yaw` turns that person (90 = to the right).
  Built-ins: `bed_cuddle`, `lap_sit`.
- **camera:** `third_person_back`, `third_person_front`, `first_person`, or `keep`. It goes back to your old view afterwards.
- **lock_movement:** stops you walking/jumping. Walking more than ~1.75 blocks away always ends it.
- **cancel_on_sneak:** sneak to stop.
- `{player}` and `{name}` in any line become your name and hers.

### Stages
They play in order unless one says otherwise.

```json
{
  "id": "sway",
  "girlfriend_animation": "slowdance_sway_gf",
  "player_animation": "slowdance_sway_player",
  "duration": 60,
  "next": "outro",
  "choice_prompt": "She rests her head on your shoulder...",
  "choices": [
    { "label": "Spin her", "next": "spin" },
    { "label": "Finish", "next": "outro", "say": "Already? Okay~" }
  ],
  "choice_timeout": 0,
  "timeout_next": "outro",
  "events": [
    { "t": 20, "say": ["This is nice...", "I could stay like this forever."], "mood": 2 },
    { "t": 20, "particle": "heart", "count": 5 },
    { "t": 30, "sound": "minecraft:block.note_block.chime", "volume": 0.7, "pitch": 1.2 }
  ]
}
```

- `duration`: ticks; leave it out to use the animation's length (looping animations default to 100).
- `next`: a stage id, `"end"` (finish with rewards), or `"stop"` (finish without). Leave it out to go to the next stage in the list.
- `choices` (up to 6): a small popup appears with these buttons at the top of the screen (Esc stops). The stage keeps playing until you pick.
  `choice_timeout` (ticks after `duration`, 0 = wait forever) and `timeout_next` choose what happens if nobody picks.
- `show_parts` / `hide_parts`: lists of body part ids (from `parts/`) shown or hidden on both of you during this stage.
- **Love meter** (`"love_meter": true`): a pink ♥ Love bar appears above your hotbar. While you **hold Shift** it fills and
  `love_animation_girlfriend` / `love_animation_player` play on top of the stage (additive and looping, see the built-in
  `love_squeeze_*` ones), so she stays pressed in close until you let go. In these stages Shift doesn't stop the interaction; Space or Esc does.
  When it's full she gets extra affection and hearts; `love_full_next` (a stage id) jumps there, otherwise the meter starts over.
  `love_lines` / `love_full_lines` replace her built-in lines while filling / when full.
- `eye`: `[right, up, forward]` in blocks from your feet: where your first-person camera goes during this stage
  (sitting ≈ `[0, 1.0, 0]`, lying in bed ≈ `[0, 0.4, -1.5]`). Press F5 to first person during an interaction to use it.
- `outfit_context`: what she wears during this stage: `"sleep"` (her pajamas), `"swim"`, `"cold"`, or `"none"` (no clothes).
- `bust_squish` (0–1): how flattened and spread to the sides her squishable parts are during this stage (pressed against you).
  Love-meter squeezes squish them extra.
- **events** at tick `t` of the stage: `say` (one line or a list to pick from), `narrate` (*action text*),
  `sound` (any sound id), `particle` (`heart`, `happy`, `note`, `crit`, `totem`, `angry`) with `count`,
  `affection` and `mood` changes.

Leaving out `stages` is allowed for one-stage interactions: put `girlfriend_animation`, `player_animation`,
`duration` and `events` at the top level.

### Craving ("she wants that again")
```json
"craving": {
  "enabled": true,
  "attachment_gain": 15,
  "content_minutes": 5,
  "build_minutes": 15,
  "ask_every_minutes": 3,
  "max_gifts_per_ask": 4,
  "gift_items": ["minecraft:diamond", "minecraft:cake"],
  "ask_lines": ["Can we do that again? I brought you something~"],
  "yes_lines": ["Yay!!"],
  "no_lines": ["Okay~ later then!"],
  "after_lines": ["I want that feeling all the time now, hehe."]
}
```
Every time you finish it she gets more attached (`attachment_gain`, up to 100). She's content for `content_minutes`,
then the craving builds back up. It fills faster the more attached she is (`build_minutes` is the time at full attachment).
Once it's high she comes over, hands you presents (more the more attached she is and the more times you've said
"later"), and asks. Answer **yes / no in chat**, or with the **Yes ♥ / Later** buttons in her menu. Saying yes starts it
right away (ignoring the cooldown). `gift_items` empty = her usual presents for your relationship level.

---

## 3. Conversations (Talk button)

```json
{
  "requires": { "tier": "CRUSH", "max_tier": "FOREVER" },
  "weight": 1,
  "start": "start",
  "nodes": {
    "start": {
      "say": ["Can I ask you something?", "Okay, important question."],
      "emote": "nod",
      "options": [
        { "text": "Of course!", "next": "q", "mood": 1 },
        { "text": "Is it about food?", "next": "guess", "affection": 1, "emote": "happy" }
      ]
    },
    "q": { "say": "What's your favorite food?", "options": [ { "text": "Cake!", "affection": 1 } ] },
    "guess": { "say": "...How did you know?!" }
  }
}
```
- `say`: one line or a list (one is picked). `{player}` / `{name}` work here too.
- An option without `next` (or `"next": "end"`) ends the chat. A node without options shows a ♥ button to close.
  Don't name a node `end`.
- Options can change `affection`, `mood`, `relationship`, and play an `emote` (any emote name from the list above,
  without `emote_`). A node's `emote` plays when she says it.
- `"context": "building"` makes a chat that only comes up while she's building one of your Saved Builds.
- `weight`: how often this one is picked compared to others. The last few are skipped so she doesn't repeat herself.

---

## 4. Body parts

Extra shapes attached to a bone, textured from the character's skin: boxes (`cubes`) and smooth round
shapes (`spheres`, like the Jenny mod). The built-in `bust.json` is two spheres.

```json
"spheres": [
  { "center": [-2.0, 3.0, 0.3], "radius": [2.3, 2.2, 2.1], "uv": [20, 21], "uv_size": [4, 4], "flip_x": false, "segments": 12 }
],
"squish": true
```
- `center`/`radius` in pixels (radius per axis, so it can be an egg/ellipsoid). The skin rectangle at `uv` (size `uv_size`)
  is projected onto it from the front (`flip_x` mirrors it, handy for things on the back). `segments` = smoothness (4–32).
- `squish: true` lets the part flatten toward the body and spread outward when she presses close (instead of clipping into you).

```json
{
  "applies_to": "girlfriend",
  "bone": "body",
  "pivot": [0, 1.5, -2],
  "rotation": [0, 0, 0],
  "cubes": [ { "origin": [-4, 0, -3], "size": [8, 4, 3], "uv": [17, 18], "inflate": 0, "mirror": false } ],
  "default_visible": true,
  "size_setting": "bust",
  "scale_at_min": [0.95, 0.85, 0.0],
  "scale_at_max": [1.0, 1.05, 1.1]
}
```
- `applies_to`: `girlfriend`, `player` or `both`. `bone`: head, body, right_arm, left_arm, right_leg, left_leg.
- Coordinates are Minecraft model pixels relative to the bone's pivot: **+x = her left, +y = DOWN, +z = BACK** (the same as
  Blockbench's "Modded Entity" format). `pivot`/`rotation` place the part; cubes are relative to the pivot.
- `uv` is the top-left of the cube's texture on the 64×64 skin, laid out like any Minecraft box (top/bottom on the first row,
  then right, front, left, back).
- `default_visible: false` + an interaction stage's `show_parts` = a part that only appears during that stage.
- `size_setting: "bust"` (or `"rear"`) ties the part to the **Bust / Hips − / +** buttons (Hips only shows up once a part uses "rear") (0–200%) in her menu (0% hides it); the scale goes from
  `scale_at_min` to `scale_at_max` (x, y, z) as the slider goes up.

## 5. Extra skins

Put slim (Alex-style) 64×64 skin PNGs in a resource pack at
`assets/girlfriend-mod/textures/entity/custom/<name>.png` (lowercase letters, numbers, `_ - .` only),
enable the pack, and they appear after the 20 built-in looks in her menu's ◀ ▶ look buttons.
There's a ready-made template pack in the download (`girlfriend-extra-skins-template.zip`).

You can also type any Minecraft username in her menu to use that player's skin.

## 6. Clothes

Make clothes at the **Sewing Table** (crafting: string + wool on top, two planks below). Pick a piece, a color, a
pattern (solid, stripes, dots, plaid, hearts) and a pattern color; it costs a little wool (free in creative).
Right-click her with a piece to put it on (the old one goes into her pockets), or use **Wardrobe ♥** in her menu:

`Top · Bottom · Socks · Shoes · Accessory · Outfit · Pajamas · Cold weather · Swimwear`

Pajamas and swimwear you hand her go straight to their own slots (she'll say she's saving them). The first six are what she wears. An Outfit (dress, pajamas…) replaces Top and Bottom. The last three are worn
only when they fit: **Pajamas** in bed with you, **Cold weather** in snowy/cold places, **Swimwear** when one of you is in water.

Clothes are painted onto a copy of her skin, so the bust picks them up too. **Her hair is never covered**: anything on
the skin's outer layer (where her hair strands are) and her head stay on top, unless a piece has `"over_hair": true`.
(Clothes show on built-in and resource-pack skins; a username skin can't be dressed.)

**Outfits** (in her menu): save what she's wearing in one of 4 slots, then change her back into it with one click
(she takes the pieces from her wardrobe and pockets). She also remembers which outfit you cuddle her in most~

**Underwear vs. bare:** a skin can have a second version named `<skin>_bare.png` next to it. Wherever a top, bottom or
outfit covers her, that version is used underneath (so the underwear only shows when nothing covers it).

### Designing in-game
At the Sewing Table press **Design your own ✎**: paint on her skin layout (hover shows which part you're on),
use "fill face" for big areas, start from any existing piece with **Load**, pick the slot and kind (everyday,
pajamas, swimwear, warm), then **Save**. It appears at the Sewing Table right away (single player).
The three grey brushes are fabric (they take the color you pick when sewing); other colors stay as painted.

### Your own pieces
`config/girlfriend-mod/clothes/<id>.json` plus a 64×64 PNG (normal slim skin layout) at
`config/girlfriend-mod/clothes/<texture>.png` (or `assets/girlfriend-mod/textures/clothes/` in a resource pack):

```json
{ "name": "Cozy Sweater", "slot": "top", "texture": "sweater", "cost": 4, "tags": ["warm"], "default_color": "#C9A0E8" }
```
- `slot`: top, bottom, socks, shoes, accessory, outfit. `tags`: anything you like (`warm`, `sleep`, `swim`…).
- In the PNG, **grey pixels are fabric** (multiplied by the chosen color; lighter grey = lighter, use darker greys for
  folds and seams). Colored pixels (buttons, soles, lace) are drawn as they are.
- Your pieces get a generic icon for their slot; the built-in ones have their own.
- The built-in templates are copied to `config/girlfriend-mod/examples/clothes/` to start from.

## 7. Heart Locket (take her to another world)

Craft it from a string, gold nuggets and a gold ingot. Right-click her with it and she goes into the locket with
everything about her: memories, bond, looks, clothes, outfits and pockets. Use the locket anywhere, in any world,
to let her out. Then it's an empty locket again, ready for next time.

## 8. Furniture

- **Couch** (crafted from wool and planks): pieces join up when placed side by side. Two pieces: **Couch cuddles**.
  One piece: **Couch lap sit**.
- **Rocking Chair**: she sits on your lap and you rock together.
- **Picnic Blanket**: lay them 2 wide and 2 long for **Stargazing**.
- **Bathtub** (quartz + a water bucket): two pieces side by side make a tub for **Bath together** (she wears her swimwear).
- **Right-click** a couch (two pieces), rocking chair, blankets or tub to sit down there together. On the couch she sits
  beside you and then scoots in. **Head in her lap** is in the Interact menu.
- **Double Bed** (6 wool + 3 planks, makes 2): a real bed (right-click with dye to recolor the blanket). Two placed side by side join into one big bed (all the bed
  scenes, sleeping together and the good-morning scene work on it).
- **Hot Spring Stone** (stone around a magma block): put it at the bottom of a pool and fill it with water. It steams;
  right-click it (or use the Interact menu) to soak together.
- Right-click a couch or rocking chair with any **dye** to recolor it (the whole couch changes).
- Sleeping together through the night now ends with a **Good morning** scene: you stay in bed while she wakes you up.

Place furniture facing away from you (like stairs): you sit facing the way you placed it from. Any of your own
interactions can use these blocks as an `anchor` (`girlfriend-mod:couch`, `girlfriend-mod:rocking_chair`,
`girlfriend-mod:picnic_blanket`; `"double": true` for two side by side).

## 9. Her area and jobs

Draw an area for her, then tell her to **Wait**: she stays inside it and does her **Job** (button in her menu):
Lounge (relaxes, sits about), Farm (harvests ripe crops, replants, puts the harvest in a chest in the area),
Tidy up (picks up dropped items and puts them in chests in the area), Protect (fights monsters that come in),
Cook (takes raw food and fuel from chests in the area, cooks it in a furnace/smoker there, puts the food back),
Sort chests (moves each kind of item into the chest that already holds the most of it).

- **Heart Post**: place it and the circle around it becomes part of her area.
- **Area Brush**: right-click (or hold) on the ground to paint, sneak to erase.
- **Area Ruler**: right-click two corners to fill a rectangle (sneak to erase one).
- **Heart Compass**: hold it to see her area outlined in pink. Right-click for info, sneak + right-click to clear it.

## 10. Gaming setup and TV

All of these are in the Functional Blocks creative tab (or craft them, shapeless):

| Block | Recipe |
| --- | --- |
| Gaming Chair (black faux-leather recliner with cupholders) | 2 leather, 2 black wool, iron ingot |
| Gaming Desk (×2, pieces join, legs only on the ends, glowing keyboard) | 2 black concrete, iron ingot |
| Gaming Monitor (put it on top of the desk; the middle one shows the game, the side ones show code) | glass pane, black concrete, redstone, glowstone dust |
| Gaming PC (purple RGB glass tower, gives off light) | glass, 2 iron, 2 redstone, amethyst shard |
| TV (two blocks wide) | 2 black concrete, 2 glass panes, redstone, glowstone dust |

* **Gaming chair:** place it like stairs (stand behind it, looking away from the desk). Right-click it: you recline,
  she curls up sideways in your lap with an arm around your neck. Pick **Turn on the massage** to make the chair hum.
  Hold Shift for the love meter as usual.
* **TV:** right-click to turn it on or off: the blueberry puppy. When you're more than 32 blocks away and she's set to
  stay (not following), she finds a TV within 10 blocks, turns it on, and watches it. When you come home she turns it
  off and runs to you. She might text you about it, too.

## 11. Home life

Everything below is in the Functional Blocks tab (dyeable ones change colour with any dye). Recipes are shapeless.

| Block | What it does | Recipe |
| --- | --- | --- |
| Fridge | 27-slot storage. When she cooks, the food goes here | 3 iron, 2 white concrete, ice |
| Stove | With one in her area, the **Cook** job uses it (no fuel needed): sizzles, lights up | 2 iron, white concrete, furnace |
| Dinner Table (joins) + Dining Chairs | Right-click → **Dinner together**: sit across, eat (fills your hunger), she may feed you | 3 planks + wool / 2 planks + wool (×2) |
| Fireplace | Flint & steel lights it (sneak + right-click puts it out). She lights it herself at night. Right-click → cuddle under a blanket in front of it | 3 bricks, campfire |
| Porch Swing (joins, needs 2 side by side) | Swing together | 3 planks, wool, iron chain |
| Hammock | Lie in it together and sway | 3 wool, 2 string |
| Standing Mirror | Right-click: she twirls and you pick her outfit. She checks herself in it sometimes | 2 glass panes, gold ingot |
| Vanity / Teddy Bear Plushie / Fairy Lights | Her bedroom. When she's staying home she does her makeup, hugs the teddy, fixes her hair | see recipe book |
| Christmas Tree | Twinkles. In December she leaves wrapped presents under it (3 on Christmas day) | spruce sapling, glowstone, gold nugget, red dye |
| Present | Right-click with an item to wrap it. Empty hand to unwrap. She opens the ones you wrap for her | 2 paper, string |
| Love Letter Drawer | She leaves love letters in it every couple of days. Put a book (book & quill) in it and she'll read it and write back | 3 planks, chest, pink dye |

* **Co-op gaming:** put two gaming chairs side by side and right-click one: you both play. Sneak + right-click for lap mode.
* **Movie night:** in her Interact menu, with two couch pieces and a TV nearby. She turns the TV on... and falls asleep on you.

## 12. Camera, dates, gifts, diary

* **Camera** (2 iron, glass pane, redstone): right-click to take a photo of what you see. If she's nearby she poses first.
  You get a **Photo** (a map), so hang it in an **item frame** or glow item frame as a picture.
* **Plan a date ♥** (her menu): a map of the area around you. Click a spot, pick Picnic / Stargazing / Walk / Swim and press
  "Let's go". She changes into one of your saved outfits and follows you; when you both get there, the date scene starts. Afterwards she rates it out of 10.
* **Gold jewelry** (crafted): Gold Heart Necklace, Gold Bracelet, Gold Earrings, Gold Promise Ring, **Diamond Engagement Ring**.
  Hand it to her (right-click) or wrap it in a Present. She wears it (you can see it on her). The diamond ring... is a proposal 💍
* **She makes you gifts too:** now and then (flower crown, hand-knit sweater, fuzzy socks, cookies, a love coupon...).
* **Her diary** (her menu): she writes about your days: firsts, dates, gifts, fights, making up, letters.
* **Arguments:** ignore lots of her texts, leave her alone for a really long time, or keep flirting with villagers and she'll be upset.
  Make up with a gift, a hug, saying sorry (chat, text, or the button), or a letter in the drawer.
* **Phone:** new **Calendar** tab (the day you met, monthly anniversaries, your birthday, holidays, planned dates)
  and **📹 video call**: a little window in the corner shows her at home doing whatever she's doing. Press 📹 again to hang up.
* **Christmas:** sew her a **Santa Lingerie** set or a **Santa Hat** at the Sewing Table.
* **Animal care job:** set her area's job to Animal care: she shears sheep, milks cows (leave empty buckets in a chest),
  breeds animals up to 16 of each kind with food from the chests, and collects the eggs and wool.
* **Area tools:** holding the Heart Compass, Area Brush, Area Ruler or a Heart Post now highlights her area's blocks in pink glass instead of particles.

## 13. A whole house (and changing the wood)

**Any wooden furniture: right-click it with planks of any wood to change its wood** (joined pieces change together).
Dye still changes the fabric/colour parts. All of these are in the Functional Blocks tab (recipes are shapeless; check the recipe book).

* **Living room:** Coffee Table (joins), Bookcase, Floor Lamp, Ceiling Fan, Beanbag Chair (cuddle on it), Rug (joins), Wall Clock, Potted Plant, Curtains (join), Cat Tree.
* **Kitchen:** Kitchen Counter (joins), Kitchen Sink (right-click with a bucket: endless water), Wall Cabinet (storage), Coffee Maker
  (right-click: Speed + Haste for 3 minutes), Microwave, Toaster, Bar Stool. **Cook together** at the stove.
* **Bedroom:** Nightstand with lamp (storage), Dresser (storage).
* **Bathroom:** Toilet, Bathroom Sink (bucket refill), Towel Rack, Shower (she showers in the evening).
* **Outdoor:** Hot Tub (two side by side; soak together), Patio Table & Umbrella, Garden Arch, Mailbox (storage), BBQ Grill (right-click to light), Fire Pit (light it; sit together).
* **Fun:** Piano (right-click to play — where you click picks the note), Karaoke Mic (she sings), Arcade Cabinet, Pool Table, Telescope (she shows you the stars),
  Game Table (**board game** across the table).
* **Special:** **Sunroof Glass** and **Grow Light**: plants under them grow **5× faster**. Change it in `config/girlfriend-mod/settings.json`
  (`sunroof_growth_multiplier`, reloads by itself within a minute). Calendar, Love Sign, Wedding Arch, Easel, Piggy Bank.

## 14. Homes, her wishlist, and your house level

* **Love Sign:** place it, right-click, name the place (e.g. "Our Home", "Beach House") and pick **Main Home** (only one), **Vacation Home** or **Work Place**.
  The name floats above the sign. Draw the area with the brush/ruler **near the sign**. Each sign keeps its own area and job.
* **Her menu → Home ⌂:** your house level (Empty House → Cozy Nest → Love Nest → Dream Home → Palace, counted from the different furniture in your Main Home),
  her mood today, her wishlist, and buttons to send her to any home (she travels there and stays).
* **Wishlist (slow on purpose):** she starts with one wish and adds at most one every 3 days (max 3). She asks you face to face; say No and she drops it.
  Place what she wished for in the Main Home and she'll notice. No penalty for ignoring wishes.
* **Level perks:** more gifts, friends visiting (level 1+, more at 3+), and more.
* **Piggy Bank:** while she works her job she earns emeralds into it (~1 every 10 minutes of work). When there are 12, she may buy you something rare.

## 15. Daily life

* **She asks you face to face:** when she wants something she walks up, your view turns to her, and **Yes / No** buttons appear (mouse free). Esc = No.
* **Real hugs and kisses:** she starts actual hug/kiss/hold scenes on her own (shy and asks first at low levels, bold later).
* **Date on screen:** the in-game date is shown top-left (turn off with `show_date_hud` in settings.json). Calendar block = month view + what's coming up.
  The in-game year: 12 months × 8 days. Holidays: New Year, Valentine's (Feb 4), April Fools', Halloween (Oct 8), Cozy Feast (Nov 7), Christmas (Dec 6).
* **Morning:** breakfast when you wake up; she kisses you goodbye when you head out.
* **Evening:** she showers or takes a bath (in a towel after), invites you by the fire, to movie night, to cook, play board games, or a pillow fight.
* **Dancing:** play a jukebox — she dances, then asks you to slow dance.
* **Riding:** get on a horse, minecart, pig, boat or camel and she hops on behind you.
* **Fishing dates:** fish for a bit and she joins with her own rod — it's a competition.
* **Souvenirs:** first time in a new biome together, she keeps a keepsake and puts it on a (vanilla) **shelf** at home.
* **Paintings:** with an **Easel** at home she paints once a day and gives you the painting (hang it in an item frame).
* **Moods:** happy, cozy (sweaters at home), playful (games!), clingy (more cuddles), sleepy.
* **Inside jokes:** she remembers how you died... and teases you about it.
* **Pet names:** tell her what to call you in "About you" (comma separated).
* **Her compass:** right-click her with a plain compass → "<Her name>'s Compass ♥", always points to her.
* **Phone:** good-morning / goodnight texts when you're apart, a **Feed** tab (she and her friends post; ♥ to like... careful whose posts you like).
* **Friends:** her friends visit sometimes and gossip with her. Chat them up too much and she gets jealous.
* **Wedding:** once engaged, use the Wedding Arch. She wears a wedding dress and veil.
* **Gifts:** common ones come often, rare ones (golden apples, diamonds, a totem...) are rare, and legendary ones (elytra!) are *really* rare.
* **Surprise:** if you die, she runs to where you fell, gathers up everything you dropped, and brings it back to you.
* New outfits at the Sewing Table: towel, wedding dress, veil, witch costume.

## 16. Weather, weekends and family

* **Rain:** she pulls out her **umbrella** and holds it over you while you walk (craft one too: stick + 3 wool).
* **Thunder:** she trembles and jumps at the booms, and asks to **hide under a blanket** with you until it passes.
* **Snow:** in snowy places she may challenge you to a **snowball fight** (she hands you snowballs; hits are scored).
* **Lazy Sunday:** the week has 7 days (shown in the corner). On Sunday mornings she asks you to stay in bed longer.
* **Night talks:** cuddled up at night (bed, hammock, stargazing, by the fire...) she whispers questions; answer Yes/No.
* **Seasonal decorating:** each season she decorates the Main Home herself: spring/summer flowers, fall pumpkins, winter lanterns and a Christmas tree.
  She takes the old ones down (only the ones she put up).
* **To-do list:** now and then she asks for something (10 pumpkins, 16 wheat, 12 flowers...). Hand the items to her (right-click her holding them).
  Rewards match: pumpkin pies, fresh bread, a flower crown, a knit sweater... and a real kiss or hug. Shown in her Home ⌂ screen.
* **Pets:** tame **bunnies** yourself: feed a wild rabbit carrots/dandelions (1 in 3) or a golden carrot (always). Your bunny follows you;
  sneak + right-click it to make it stay. She'll also ask to adopt a bunny, kitten or puppy with you (she loves it... but you're still #1).
* **Road trips:** much more chatter on horses, boats and minecarts: she names your horse, reacts to new biomes, plays I-spy and 20 questions, hands out snacks.
* **Scrapbook** (book + paper + pink dye): our story, every photo, the highlights, and stats. **Selfies:** sneak + use the Camera; she jumps in next to you.
* She posts about your big moments (diamonds, big fish) on her Feed.

## 17. Her being useful

* **Girlfriend Guide** (book + pink dye; she also gives you one when you meet): this whole guide as an in-game book.
* **Ore sense:** underground, she sometimes feels something shiny nearby (diamonds, ancient debris, emeralds) and tells you which way.
* **Mining helper:** in dark caves she places torches (keep torches in her pockets, or coal + sticks and she'll make them),
  picks up drops you left behind, and when your inventory is nearly full she carries your cobblestone/dirt/gravel and drops it in the chests at home.
* **Potions:** with a brewing stand in her area and chests holding glass bottles + nether wart + an ingredient (glistering melon = healing,
  magma cream = fire resistance, ghast tear = regeneration, golden carrot = night vision, sugar = swiftness, pufferfish = water breathing) she brews 3 at a time.
  She keeps a healing / fire resistance potion on her and uses it on you when you're low on health or on fire, and gives you one in the Nether.
* **Revive:** at Soulmate she still saves you once a day — now she rushes in and catches you in her arms.
* **Pack mule:** give her an **Adventurer's Backpack** (3 leather, string, chest): 27 more slots (her menu → Bag 🎒), and she wears it.
  New outfits: **Adventurer Outfit** and **Cargo Shorts**.
* **Remembering places:** villages, temples, ancient cities, portals, fortresses... she remembers where you found them.
  Her menu → **Places** for distance and direction (click one to get a compass pointing there), or text her "where's the village?".
* **Base chores** (when she's staying in her area): refuels furnaces and puts the results away, labels chests with item frames,
  repairs damaged tools/armor in the chests (and yours while you sleep) at an anvil using materials from the chests,
  brews potions, trades piggy-bank emeralds with villagers once a day, saves up experience as Bottles o' Enchanting for you,
  and replants a sapling when you chop down a tree near her.
* **Farm job:** when the farm is full, she tills a bit more next to it (near water) and plants it.
* **New job "Paths & holes":** grass in her area becomes path and little holes get filled — draw the area where you want the paths.

## 18. Watching out for you (and more fun)

* **Danger warnings:** she shouts when a creeper is near you (louder if it's behind you), warns you near lava,
  hands you food from her pockets when your health is low, and tells you when the sun's setting and you're more than 150 blocks from your Main Home.
* **Night watch:** when you sleep without her she keeps watch, fights monsters that get close, and wakes you if one gets right next to your bed.
* **Spawn-proofing:** in her area she puts torches on pitch-dark spots, one at a time. Keep torches in her pockets.
* **Item finder:** text her or say "where's my iron?" and she checks her pockets and every chest around her, then tells you which chest and sparkles it.
* **Morning report:** each morning she tells you (or texts you) what she did yesterday: crops harvested, meals cooked, sheep sheared, torches, flowers...
* **Storm warning:** she texts you when a thunderstorm starts while you're away.
* **"You forgot your pickaxe!":** when you walk out of your Main Home without a pickaxe, food or a weapon, she stops you (and packs you a snack if she has one).
* **Horse care:** she heals hurt horses, donkeys, mules, camels and llamas near her. Apples, golden carrots, hay or carrots in her pockets make it faster.
* **Spa day:** in her menu (or she asks you). Face masks, then a back massage. You come out with Regeneration, Absorption, Speed and Haste.
* **Sick days:** sometimes she catches a cold in the rain or winter. She sneezes and asks for soup. Give her mushroom stew, rabbit stew or beetroot soup to cure her.
* **Matching outfits:** wear a dyed leather chestplate and she changes her top to the same color while she's near you.
* **Treasure hunts:** about once a week at the Main Home she buries a chest and leaves a riddle with directions from your Love Sign in the Love Letter Drawer. Bring a shovel.
* **Milestones:** one week together, 10/50/100 kisses, hugs, dates and more. Each one comes with a matching gift. Check them in the Scrapbook.
* **Nether and End dates:** she's nervous but brave, with her own lines for each place.
* **Her garden:** on nice days at the Main Home she plants a flower on the grass (one a day).
* **Our playlist:** she has a favorite music disc. Play it in a jukebox and she freaks out. Hand her discs to add them to the playlist (she'll hint which one is her favorite).
* **Sleepovers:** once your house is level 2+, her friends sometimes sleep over in pajamas. Girls' night. You get the couch.

## 19. Home helpers, romance and seasons

**Useful**
* **Fridge:** when she's staying in her area, she moves ready-to-eat food from the chests and her pockets into the Fridge, and tells you when it's running low.
* **Enchanting helper:** with an enchanting table in her area, she places bookshelves around it (up to 15). She uses bookshelves from the chests, or makes them from 6 planks + 3 books.
  When you stand at the table, she hands you the lapis she's saved.
* **Building Chalk** (white dye + clay ball): right-click two blocks to mark the corners. Sneak + right-click the air to switch between
  Floor, Wall (3 or 5 high), Room walls and Fence line. Then right-click her with the chalk. She builds with the blocks in her pockets
  (sneak + right-click her with a stack to give them). Floors replace dirt/grass/sand. Walls go on top of the corners. Max 600 blocks.
  Right-click her with the chalk again to stop.
* **Tree farm job:** she chops grown trees in her area (only real trees with leaves, never your log cabin), replants saplings,
  picks up saplings and apples, plants new saplings with space around them, and puts the logs in a chest.
* **Mining trips:** say or text "go mining" (or she asks). She needs a pickaxe in her pockets. She's gone for half a day, texts you from the caves,
  and comes back with ores (better pickaxe = better finds) and a story. She might come back with a small scrape, but she never gets badly hurt.
* **Lava:** she crouches and tiptoes when she's next to lava.

**Romance**
* **Anniversary trips:** on your monthly anniversary she asks to go back to a place you discovered together, gives you a compass, and has a picnic date when you get there.
* **Date-night dress-up:** Friday and Saturday evenings near a Mirror or Vanity she gets dressed up and asks how she looks. Say no and she tries another outfit.
* **Breakfast in bed:** some mornings when you wake up she brings you pancakes, bacon & eggs and juice.
* **Photo wall:** photos you take with the Camera near her get copied, and she hangs them in frames on the walls of your Main Home.
* **Love language:** she notices whether you show love by touch, gifts, time together or sweet words, tells you, and reacts extra sweetly to it.
* **Moving in together:** every few days she brings in some of her things (a plushie, flower pots, candles, carpets).
* **Goodbye kisses:** the first time each day you leave the Main Home she kisses you goodbye and slips a little note into your pocket.
* **Reasons I love you:** she writes one new reason every day. Read them in the Scrapbook.
* **Campfire nights:** at night next to a lit campfire she asks to sit with you: s'mores, then lie back and stargaze (also in her menu).
* **Beach day:** on a beach in the daytime she asks for sunbathing and sandcastles. She really builds a little castle.
* **Sunsets and rain dances:** she asks you to watch the sunset, and sometimes to dance with her in the rain.
* **Bad days:** sometimes she's quiet and sad. Notice it: hug her, give her something, or ask "are you okay?" and she opens up.

**Seasons**
* December through the middle of January it snows wherever it would normally rain, and snow builds up. Rivers and oceans don't freeze.
  After winter the snow melts in places that are normally warm. She bundles up outside and brings you hot cocoa.
* Summer middays are hot. Being out in the sun makes you a little hungrier (unless you're in water), and she hands out lemonade.
* Both can be turned off in `config/girlfriend-mod/settings.json` (`winter_snow`, `summer_heat`).

