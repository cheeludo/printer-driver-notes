# Notes for Claude

Read TESTING.md before changing anything: every change ships with tests that would catch it breaking, and a full run passes (and the pictures are looked at) before a jar is delivered. Make the tests stricter whenever something slips through, without being asked.

Files for his PC go in one folder on his Desktop called `claude` (the mod jar copy, the world, Valerie's editor and skins, anything else made for him), with a README.txt saying what each thing is. The jar the game loads stays in the installation's mods folder too (the game only loads it from there).

## Dec 4 (his ask "Fix more"; PC offline all morning)
- Fixed: jet riders were suffocating (cockpit 2 blocks ahead of the hitbox poked into the wall: ride.SeatSafety ignores
  in-wall damage for riders of the mod's vehicles; vehicle_jet checks health never drops, run 47315944434 PASS);
  jet/heli control hints ran off the screen in the action bar (now chat; lint: action-bar text <= 80 chars); doubled
  @Test broke CI (lint: every LogicTest method has @Test); the wreck now looks like a wreck (10eff34: charred, belly
  down, no canopy; vehicle_jet checks the client draws it + picture jet_wreck - NOT yet run in CI).
- Full run 47318824700 (ab74560): 265/266 (night_drive: a stray blush on her sleeping face) + pictures: fixed in
  71fc6ca..b371f18 (asleep face kept; jet/heli instruments at the top of the screen, vehicle_jet hud=clear; hole check
  without FOV effects, scene lens pictures redrawn and measured again, report judges the last; someone in your face in
  a first-person picture moved off, report flags it). Targeted run 47331646998 (b371f18): 12/12, pictures looked at.
- A dispatched scenes run cancels another dispatched one (same concurrency group): one at a time.
- Full run 47334316162 (b371f18): 265/266; the one failure was the test itself (city_police put the red-light chance
  back to an old 0.4, so an unseen bump got a star 40% of the time) + one face close-up from inside her head (camera
  picked the wrong girl / came too close): both fixed in 00b3526 (tests only, no mod code), rerun 47345424441: 7/7,
  pictures looked at.
- DELIVERED Dec 4 08:13 PT: jar 00b3526 in installations\Fabric Loader 26.3\mods and Desktop\claude\mod, README.txt
  (Dec 4 section) + password.txt in Desktop\claude. (The Dec 3 2f85d38 jar was never delivered; this one replaces it.)
- Dec 4 his ask "Fix anything else. Do completely random (but possible) actions and look for bugs": the random player
  test (Monkey.java, `monkey`, 4 seeds x 150 steps, checks after every step; TESTING.md). Found/fixed so far: in a
  costume role she answered questions with filler (Roleplay.smallTalk), "a Umbrella" (GirlfriendText.a + lint).
  Monkey runs 47357946312 (0 bugs, 360 steps) and 47363964176 (0 bugs, 600 steps); new chat-answer checks in d181084.
- Monkey seed 44 found a real bug: with you dead nothing kept her chunk loaded, she was UNLOADED_TO_CHUNK at the death
  spot and left behind after respawn. Fixed in 7a6deda (OwnerEvents.tickAfterDeath: her chunk forced until you're
  alive, she rescues your things, then catches up); monkey's afterDeath check (run 47392291759: afterDeath=ok).
  "monkey_<seed>" in the scenes input runs just that seed. Full run 47397948056 (7d906b3): 263/263 + monkey 0 bugs, but
  pictures after the monkey (all *_from_above) came out sky: her rescue in the monkey's afterDeath started a hold
  scene left running (its camera/buttons). Fixed in 045cd9f (monkey stops it, checks leftClean=yes); also hold_6_face
  camera, first life_emote picture, date_day lens holes retaken through the eyes (3cafcf0). Run 47429140720: all clean.
  Full run 47431696614 (045cd9f): 265/268; failures from the test harness: the monkey's afterDeath left you on the
  death screen (killed after its respawn check; the 2nd hit fell in the no-damage moment) so every later part-5
  picture and world_sync broke; qol_travel's K press right after closing a menu was missed. Fixed (Monkey.respawnIfDead,
  12-tick gap; K pressed 3 ticks later). train_from_above / la_from_above half drawn: the known lens view-distance edge.
- More real bugs from the monkey: a scene started in a flying private jet dropped you to your death (SeatSafety.outAt:
  getting out of a private jet / helicopter / fighter jet high up sets you on the ground; bailOut check); after you
  die she now comes even if her rescue started a scene (it ends). Full run 47454357960 (f311311): 264/267, failures all
  from the monkey's own restore (you fell where the last test's floor had been -> death screen for the rest of part 5)
  + gt_race_car (car didn't reach the client in 6.5 s; passed in the two runs before). Fixed in 61f7998; targeted run
  47462888862 (all of part 5 + gt_race_car): 14/14, monkey 0 bugs, leftClean=yes. Pictures from above half drawn
  (lens view-distance edge, as before).
- DELIVERED Dec 4 20:39 PT: jar 61f7998 (9193661 bytes, checked on the PC) in mods + Desktop\claude\mod, README.txt.
- Dec 4 20:38 PT his ask "find more bugs, make no mistakes". His PC runs Sodium 0.9.2 + Iris 1.11.7 (mods folder): CI
  never did. scenes.yml input mods=sodium downloads those into the test game (check his_mods). His logs (latest.log
  Dec 3) showed only old, fixed things (snow globe texture, profile .tmp race) and vanilla noise.
- Found Dec 4 night: his game draws with OpenGL ("Using graphics backend OpenGL", RTX 4070), but EVERY CI run so far
  fell back to Vulkan (Xvfb's software GL has no sRGB window config: "Couldn't find matching GLX visual"; Iris then
  crashed on it). .github/scripts/glxshim.c stands in for libGLX.so.0/libGL.so.1 (LD_LIBRARY_PATH) and drops the
  sRGB/multisample wish: OpenGL is now the default (input backend=vulkan for the old way), check `backend`.
  mods=sodium or sodium+iris. Sodium+Iris+OpenGL pictures match the Vulkan ones (hands_feet, pose, figure screen).
- Real bug found with it: a costume role (Roleplay.restore) put its costume back on over a towel after a reload
  (fixed c0e996c; save_reload now runs in a role). Full sodium+iris run 47494471939 (c0e996c): 269/269, pictures
  looked at: World Tour postcards of an empty square / half a landmark. Fixes 2f50525..adb81d8: Sodium's flawless
  frames switch while a picture camera/selfie is on (FlawlessFrames, entry point frex_flawless_frames; his_mods checks
  it), Sodium's own visible-section count, postcards wait until your game has you two on the spot (spot sent as
  "with:<id>@x,z") and drawable, chunks lit and redrawn round the spot, up to 30 s (MAX_WAIT 600; she's held that long,
  Sightseeing.HOLD_TICKS + logic test), "all chunks in" counts only chunks near the camera. Check
  tour_postcards_finished. STILL OPEN (CI-only so far): a few postcards per city on OpenGL+llvmpipe come out without the
  couple/part of the landmark though every sign says ready (TESTING.md). Not seen on Vulkan.
- Full sodium+iris run 47527823784 (adb81d8): 268/271, pictures looked at; the 3 failures: pose_for_me/gym selfie
  tests waited a fixed 300 ticks for a picture that may now take 600 (fixed 3c37601), city_traffic honk timing and
  eyes_clear outlets (client 48 blocks behind after the monkey) - both passed on rerun. Reruns 47534617966 +
  47536549395 (3c37601): city_traffic, monkey_44, fitness_club, outlet_mall, pose_for_me, new_places, ui_menus all PASS.
- READY TO DELIVER (PC offline at 15:45Z Dec 5): /mnt/user-data/outputs/deliver/ has girlfriend-mod-2.4.0.jar
  (release "latest" = 3c37601, 9203928 bytes), README.txt (Dec 5 section) and password.txt. Put the jar in
  Desktop\claude\mod AND installations\Fabric Loader 26.3\mods (replace), README.txt + password.txt in Desktop\claude;
  check the jar size on the PC. (Dec 8 01:56 PT he asked to cancel the automatic 3-hourly delivery checks: done, none
  scheduled. Deliver only when he's back and asks / the PC is reachable in a session he started.)

## Dec 3 morning/afternoon (after his 09:44-09:56 PT messages)
- His asks: move the real Valerie (New World (4)) here; Valerie in tune with the city world; interactions not working;
  "chunks of buildings missing"; stars too easy; asked for interactions while driving; driving like Forza Horizon 4 /
  then "just like GTA V, no dying"; flying too; crashing = explosion (wanted, GTA-like); she named the plane a horse.
- DONE: real Valerie written into installations\Fabric Loader 26.3\config\girlfriend-mod\her\579ccb41-....dat (soul
  9a407e38..., her NW(4) entity, stamp newer; old one kept as .before-transfer.dat) at 10:02 PT with the game closed.
  Code (pushed, tests): SetUp (temp furniture), Here (city world talk + survival gates + takeout), Asks wait while
  riding, HomeLife.isHorse, ride.Handling (cars), city.WantedRules + Wanted rework (seen/search/flash, minimap ring),
  ride.Flight + JetEntity crash (wreck, no blocks broken, everyone set down safe), snow globe texture, profile save race.
- Missing chunks: the delivered world's data is complete (all 1104 regions match CI; no holes in heightmaps; all full
  chunks lit) - so it's likely streaming/rendering while moving fast. Test city_streaming measures it. If it's still
  seen: ask him for an F2 screenshot (installations\Fabric Loader 26.3\screenshots is reachable).
- Tests: full 7-part run 47274260067 on 7038996: 265/265 checks passed (report "failed" only on pictures: the arrival
  curtain's black ones, now handled by the report, and two old test-camera shots: estates_hill looks past the view
  distance, pool_splash_0 starts underwater). After it: the arrival curtain (black after a 64+ block jump until the
  chunks are in and drawn) - arrival_curtain passes, its pictures looked at; jet crash fixes - vehicle_jet passes
  (takeoff, climb 83, crash into a wall, wreck on the ground, nobody hurt, towed back), pictures looked at.
- READY TO DELIVER (PC was off from ~19:30 PT Dec 3): /mnt/user-data/outputs/deliver/ has girlfriend-mod-2.4.0.jar
  (release "latest", built from 2f85d38), README.txt (Dec 3 section) and password.txt (valerieismine; never in the
  repo). Put the jar in Desktop\claude\mod AND installations\Fabric Loader 26.3\mods (replace), README.txt and
  password.txt in Desktop\claude. The world doesn't need rebuilding for these.
- The "missing chunks": the delivered world's data is complete; CI shows chunks cut off past the view distance and
  places not drawn yet right after a jump (now hidden by the curtain). If he still sees it, ask for an F2 screenshot
  (installations\Fabric Loader 26.3\screenshots) and suggest a higher render distance.

## Delivered to his PC (Dec 3, 08:15 PT)
- Desktop\claude: mod\girlfriend-mod-2.4.0.jar (931b125: full run 261/261 on 10a94f6, then hands_feet passed on every
  later commit; jar also in installations\Fabric Loader 26.3\mods), world\"Girlfriend World part 1..3 of 3.zip"
  (the world-map run 47061172330 world split into three <400 MB zips: the bridge takes 500 MB a file, 1 GB a call;
  device_bash was gone this time), "Put the world in Minecraft.bat" (Expand-Archive of the 3 parts into
  %APPDATA%\.minecraft\saves, renames an existing "Girlfriend World"), README.txt (Dec 2-3 section), map overview.png.
  He has to double-click the .bat himself (Explorer is click-only for computer use). His feet reference (a photo)
  was used for foot shape only, not saved anywhere.

## Delivered before (Dec 2, 07:25)
- Desktop\claude: mod\girlfriend-mod-2.4.0.jar (fb75d47, full run 245/245, no empty pictures), world\girlfriend-world.zip (big
  city, the six countryside towns, countryside land, twin-track railway), README.txt, map overview.png, Valerie Editor.html,
  HOW TO ADD HER VOICE.txt (also on the Desktop). The jar is in installations\Fabric Loader 26.3\mods too.
- Dec 2 evening/night (his asks: "add more things all around, small details, more cities, racecars, an F1 GTR in papaya
  (regular short tail, not longtail)", "golden/metallic clothes that reflect with RTX", "RTX vehicles", "gold widebody
  911s (RWB-style) with trucks that carry them", "a city nearly identical to Los Angeles", "a mall like Ontario Mills",
  "add buildings of whatever you'd like"; his PC is OFF tonight: build and test in CI, deliver when he's back on).
  Done and pushed (all fictional names, no logos): GT race car (kind 7, GtCar.java), LabPBR car paint textures
  (tools/make_car_paint.py; gloss/gold/chrome finishes, Customs "finish"), widebody classic (kind 9) + car hauler
  (kind 8, loads 6 cars off its ramps), metallic + sequins clothing patterns and 9 gold/chrome pieces (make_clothes11),
  Sunrise Outlets (OutletMall), Los Angeles (LosAngeles + LaLandmarks, far ring), Apex Raceway, Dustwater (desert
  town), Altenburg (walled old town), 9 new roadside detail kinds incl. wired power poles. Tests for all in
  SceneShots/LogicTest/TESTING.md. Also: formula car (kind 10), Oakridge college town, LA street furniture,
  scenes split into 7 parts. Run 46949720544 (e0e1861) pictures looked at and fixed (cameras, LA river/observatory on a
  flat world, GT test ground). Build 5f8c493 passed (logic + startup). Full scenes run 46965727732 (5f8c493): 200/202, found a real crash
  (travel menu buttons off the screen with the many new places: scissor 130x0; it was the "GLX" part-2 stop before
  too), fixed in e57d96b with a check. World-map run 46965733641 on 5f8c493 (world content is final there). Full
  scenes run on e57d96b: 258/258, pictures looked at; fixed after it (42095aa..66008c2): travel menu pages (3 columns,
  arrows), GT pictures of a parked car, cameras, and a real bug: on small maps (no spread world) all the newer places
  fell through to the bridge's spot (built on top of each other): each has its own spot now (Districts.nearCity, logic
  test onASmallMapNoPlaceIsBuiltOnTopOfAnother; Coral Bay moved clear of the World Tour grid). Full 7-part scenes run
  on 66008c2: 256/259 (GT parked car drove off with you at the wheel, the jet's short final phase missed between
  looks, the skate walk didn't move once): fixed in 28feab3. World-map run 46965733641 (5f8c493) DIED at its end
  (new boolean[5] indexed by the 14 roadside kinds): fixed in a6223fc + a lint rule. Full scenes run 47011792901 (28feab3):
  258/259 (jet fixed in 029e3a9). His asks at 18:57 and 20:06 PT: "pretty feet and pretty hands", then "individual toes
  and fingers": done (HandsFeet.java: shaped arms/legs as one smooth loft, 4 fingers, thumb, foot with 5 toes, nail
  polish on bare fingers/toes; Figure screen "Hands: Pretty/Blocky" and "Nails"; test hands_feet + logic test), last
  checked in run 47042319426 (513d634), pictures looked at. Full scenes run 47043435683 on 513d634: 259/259, pictures looked
  at (two half-drawn: the test machine's known partial drawing). World-map run 47011788844 (28feab3) built everything
  but FAILED: ships under-counted by a one-height check (they're fine in its pictures) and then a NaN camera (the
  first power pole has no wire end) got the player kicked, so no world zip. Fixed in aed78f4 (camera_finite guard,
  ships by footprint). World-map run 47061172330 on aed78f4: PASSED (world_export, ships
  86-91%, 54 pictures looked at; world zip 1.17 GB in one part girlfriend-world.zip.part00 on the world-map release:
  READY TO DELIVER). Dec 3 morning, his ask "Implement more" (04:43 PT): her jewelry (Figure screen "Jewelry":
  bracelets, anklets, rings; getBodyJewelry/"BodyJewelry", not the old String jewelry), emotes admire_nails and
  show_off_hands, nail polish bottles (10 colours, jewelry shop, give to her), "Paint her nails" menu scene
  (paint_nails.json, action nails:<colour>), lint: no duplicate method signatures. Tests pass in run 47121406346
  (10a94f6). Full scenes run 47123177200 on 10a94f6 going; then deliver the jar from the "latest" release with the
  world (his PC was off at 13:30Z) (GitHub's push events arrive ~20 min late and cancel dispatched builds: after a push,
  wait for the push's own build, or dispatch build.yml by hand). Still to do: check CI, full scenes run + look at every picture, world-map run (the
  world must be rebuilt with all the new places), then deliver jar + world (Desktop\claude, mods, saves) when his PC
  is on. Honest note for him: shader reflections work on the cars (LabPBR maps) with Iris + a LabPBR shader pack; her
  clothes are drawn as one combined picture at runtime so shaders can't give them real reflections (the metal is
  painted in).
- Earlier (Dec 2, 08:40): the ocean update is built (Sunset Shores, West Harbor, Isla Azure, Palm Cay, ships,
  roadside details) and the land is now built INTO the world everywhere (no lazy drawing: he wants it static and fixed;
  he said a multi-GB world is fine). 23 outfits from his pictures (make_clothes8/9) and two-tone hair (Black & orange).
  Desktop\claude refreshed (editor, skins, README, outfit previews; the editor also directly on the Desktop).
  Full scenes run 46927376348 passed 193/193 but part 2 crashed (GLX); its pictures showed blue squares on the beaches
  (waterlogged coral fans), the cruise name mirrored, the Fish Market letters off their board: fixed in 2c24b03 with
  tests. Now: full scenes run 46934190096 and world-map run 46934194196 on 2c24b03 (world zip comes in <2 GB parts;
  the older world-map run 46927382308 on bf2f6b9 still has those faults: don't deliver its world). When both pass:
  deliver the jar (Desktop\claude\mod + installations mods folder), and unzip the world straight into
  .minecraft\saves for him; update this note.
