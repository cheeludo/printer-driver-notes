# How this mod is tested

Every change is tested before a jar is handed over. Testing keeps getting stricter by default: when a bug gets
past the tests, a test that would have caught it is added in the same change.

## Layers (fastest first)

1. **Data check** (`.github/scripts/lint_content.py`, seconds, every build). Checks that:
   - every JSON file parses;
   - the animation and interaction indexes match the files;
   - interactions only use animations that exist;
   - keyframes sit inside their animation's length;
   - every item has a model, a texture and a name;
   - sound files exist;
   - every talk topic has words to match and at least two lines, with no repeats;
   - no builder picks from an array with `%` of a position (it goes negative west or north of 0 and crashes).
   - no message over the hotbar (the action bar) is longer than 80 characters: it doesn't wrap, and the jet's controls
     ran off both sides of the screen (`jet_cockpit_ground`); long ones go to chat;
   - no string ends in "a " joined to a name (`"Ooh, a " + item` said "a Umbrella"): `GirlfriendText.a(...)` picks a/an
     (logic test `sheSaysAnBeforeAVowel`: an Umbrella, a Unicorn, an Hourglass, an 8, a 10);
   - every no-argument method in LogicTest has `@Test` right above it (one without never runs) and no annotation is
     written twice in a row (CI stopped on a doubled `@Test` once: the quick local check only parses).
2. **Logic tests** (`src/test`, JUnit via Fabric Loader JUnit, seconds, every build). Cover:
   - sizes: the 400 m track and the real field sizes;
   - placement: sports targets inside the park and never overlapping, the mall's units and counters lining up;
   - traffic lights never green both ways;
   - chat topics matching, with safety topics always winning;
   - the World Tour layout: at least 100 photo spots, each square, tripod and landmark inside its city, the camera
     on the far side from the landmark, no two spots on top of each other, and the cities' grid never overlapping
     each other or the far-east districts;
   - the world map's roads: every place gets a road out, and no road runs through another place;
   - the spread-out world: every district and World Tour city at least 150 from every other and far from the city,
     the furthest more than 5500 out;
   - the flowing skirt: a soft A-line at rest, flared out all round in a twirl (never past its cap), settled again
     after, blown out on the side the wind blows toward and pressed in on the other, trailing behind when she walks,
     and steady with big or uneven time steps; the Twirl Skirt flows and sits on the wardrobe's Special tab, and only
     bottoms and dresses can flow; in the game, the three skirts measure 10, 6 and 4 down her legs and the shorts don't
     flow, all four are on the Special tab, and no wardrobe tab name is cut short;
   - Flutter Val: a careful player gets through every gap for a minute at 30, 60 and 144 fps (12 different
     levels), not fluttering ends it within 2.5 s, a tap right after doesn't skip the game-over screen, a later one
     starts again from 0, and running into a pillar ends it;
   - the highways: every place reached, more links than a bare tree (loops, at least 10 extra links), at least one
     bridge, the city with 4 or more highways out, no main run through a place, flat at the ends, never steeper than
     0.15, slip roads never crossed, and every crossing a bridge (the later highway up at full height, the one under it
     on the ground).
3. **Startup test** (build workflow): a real dedicated server spawns girlfriends, runs every job, outfit and scene,
   then saves. A second start loads it all back.
4. **Game tests** (`src/gametest`, the scene-screenshots workflow): the real game client under a virtual display.
   - Every feature check logs `GF CHECK <name> ... PASS|FAIL`.
   - Her questions (`ask_waits`): one that comes while you're in another screen (her figure menu) waits, and opens
     when you close it (one once closed the cooking game on you).
   - Every interaction is acted out on the picture stage. A scene she says no to fails `stage_scenes` (only the limo,
     jet and train nights, which need the ride and are started by their own tests, may). Each staged scene starts with her
     calm: a fight that started on its own between scenes once left her pouting and refusing 20 scenes unnoticed.
   - A full run is split into 7 parts that run at the same time (`TestPlan`); the World Tour has the fifth to itself, the places added on 2 December the sixth, Los Angeles the seventh. Any test can also run alone:
     `GF_SCENES=name` pulls in what it needs, e.g. the city for city tests.
   - Real input is used for the main actions (`real_input`):
     - right-click a shop bell;
     - click Buy with the mouse;
     - type in chat;
     - aim and throw balls;
     - walk up an escalator and onto the ice holding W (she takes your hand to skate; she has the first five seconds on
       the ice to do it, so being busy at the very moment you step on doesn't mean no skating). She starts seven blocks
       behind you, further than she can reach your hand from: she has to skate over to you (the five seconds wait for
       her while she's on her way; a full run once failed because she'd fallen behind and the moment passed).
   - Pictures wait until the world has finished drawing (`settle`). The game reports how many cars it actually
     drew (`GF SHOT ... carsDrawn=`).
   - `save_reload` saves, quits and reopens the world, then compares districts, girls (incl. a towel she's wearing for now:
     a temporary outfit used to come off on reload; worn while she's in a costume role, whose costume used to go back
     on over it after the reload) and emeralds. The towel and the role must really be on before; on a mismatch
     `GF NOTE save_reload` lists all she wore before and after. `reload_drawn` may see no places in a chosen run that
     builds none (a full run must see them).
   - `world_tour` builds every mini city and checks each photo spot (square, bell, room to stand, something at the
     landmark), takes every spot's postcard (the first by right-clicking the bell) with her in it and nothing
     between the lens and you two (a block in the way fails it; an animal or bird that happened to cross the view is
     named and looked for again half a second later, and fails it only if it's still there), checks every block name a landmark uses is real, and copies every postcard
     into the pictures so the report looks at them too.
   - Every picture logs what the camera had in its way (`GF CAM`), and city pictures log what the middle of the
     picture is looking at (`aim=block@distance`, or `aim=miss`). The scene cameras move round walls, trees,
     water and her, like the game's own third-person camera.
   - Every part checks that every block name a builder asked for exists (`blocks_real_part<k>`).
   - The travel map (`fast_travel`): it opens, payphones stand at every place (as many standing as listed), every
     place has its miniature, the drawing takes under 0.4 s, and a payphone takes you to it.
   - The travel menu (`qol_travel`, K): no button is laid off the screen (one there crashed the game), and with
     more places than fit it turns pages of three columns (`travel_pages`): every place is on some page, no column
     narrower than 110 so the names stay readable. Pictures: `travel_menu`, `travel_menu_page2`.
   - The limo (`limo`, CITY): the card brings a hired limo (kind 6), she gets in across from you, the driver
     cruises the streets (it has to move), first person draws the cabin (90+ parts) and not the outside, the limo
     night goes toast > talk > tipsy > sunroof (open) > beside her (sunroof shut) > kiss > cuddle > end with flutes
     in both your hands that are taken back after, she offers the champagne by herself (even when she was in the middle of another question
     of hers when it was due: then as soon as it's answered), an empty limo leaves, and one
     called far from the city drives you downtown. Pictures: outside, inside (across, the bar, the stars), every step
     of the night. Logic tests: every stage of the night can be reached, the seats fit inside the cabin with head
     room, the cabin opens on the camera's side, the mood lights change colour; and for every scene, every
     animation and action it names exists.
   - The private jet (`private_jet`, CITY): called beside you, she boards, it takes off, climbs over 60 blocks,
     goes through every phase to the landing (the jet keeps a note of every phase it was in: the short final approach once fell between two looks) and lands within 12 blocks of the spot, on the ground; the lounge is
     drawn from your seat; the jet night goes view > you > beside > kiss > cuddle > end with flutes; an empty jet
     leaves. Logic tests: the night can all be reached and stays PG, every seat has a cushion under it and room
     above, there are windows at eye height.
   - The limo's trip downtown (in `limo`) also logs `move=`: "ok" only if the car, you and her all made it there and
     back in; the downtown chunk is held loaded while you arrive (a car moved into an unloaded chunk was put away).
   - The train (`train`, CITY): the main line laid between four places: two tracks side by side (the Regional and the
     High-Speed, the high-speed faster), level all the way on legs, going round the places (never nearer than 30 to
     one), a platform at every station on both tracks (eight), and every station's name board readable from the track
     and from behind (the same white letters on both sides) and no wider than the platform (one once stood on the roof
     like a black wall); a train standing at a station takes you and her into its dining car, pulls away (four carriages,
     evenly spaced), the dining car is drawn round you, dinner on the train goes wine > talk > dinner > feeding her >
     tipsy > beside > kiss > cuddle > end, and you get off onto the walkway with her. Pictures: at the station, inside
     (the table, the window, the bar), the night, the train passing, from above. Logic tests: one line through every
     place and Central Station on both tracks (two stations at every place), the tightest curve anywhere at least 300
     round (measured over every 20 blocks too: never under 280), the tracks side by side all the way, the line never
     coming back near itself (so it never crosses itself), never through a place, every station within 160 of its
     place, the railway's gap north of the city left free of places, the high-speed train faster and never past its
     top speed, trains keeping a smooth timetable that stops at every station, the dining car's table for two, station
     names that fit their boards (whole words dropped before any word is cut). (The old loops climbed over the city's
     skyscrapers on tall thin legs and turned sharply into it: that's what the tightest-curve and never-through-a-place
     tests are for.)
   - The countryside towns (`new_places`, DISTRICTS): Brookfield (32 houses, 4 shops, the square's fountain, the
     library's shelves, tables, 4 lecterns, its dome and open doors), Riverton (water in the river, road on its 4
     bridges with nothing standing on them, 14+ towers, the glass library's shelves and lecterns), Crestview Estates
     (6 mansions, pools, cars, grass on each terrace, the stone walls, the drive), Pine Hollow (9 cabins and docks, 300+
     pines, canoes, the lake), Golden Plains (100,000+ crops, 3 farmsteads, animals, 4 tractors, the orchard, dirt
     roads), Sandy Point (umbrellas, 2 lifeguard towers, buoys, shells; dry sand, wet sand at the water, water 1 deep
     on sand at the edge and deeper further out, rocks at the far end); no unknown block names. Pictures of each.
   - The countryside (`countryside`, DISTRICTS): the land for a patch far out with a road through it and a pillar
     already standing, built the way the world map builds it: the 256 chunks have hills (8+ blocks of rise), trees, few
     steps over 3 blocks, every column by the road left flat, the pillar and the ground beside it untouched; and a
     chunk loaded later (walking into it) is left exactly as it was: nothing is ever drawn while you play. Logic tests: flat in and by places and roads, real hills and ponds away from them, the same land every
     time (and looking only at what's near changes nothing), hardly any cliffs outside the mountains, every kind of
     country (meadow, forest, fields, mountains), trees one per grid square and never in ponds or by roads,
     farmsteads and cabins each on level ground.
   - Her hands and feet (`hands_feet`, with the 2 December places; logic test `herHandsAndFeetAreShapedAndTheNailsSitOnThem`):
     the Figure screen's "Hands & feet: Pretty" (the default) draws her arms shaped (slim wrist, a flatter palm,
     four separate fingers (the middle one longest), a thumb pointing forward on the inner edge) and a foot (slim
     ankle, heel, the ball of the foot 1 forward, then five separate toes, the big toe on the inside); "Paint her nails" from her menu (`paint_nails`): you pick red, she paints them red, it goes on to
     showing them off and ends when you say they're beautiful; a bottle of nail polish (ten colours, in the jewelry shop) handed to her paints her nails that colour and
     is used up (`hands_feet_polish_given`); with her nails done (or jewelry on) she now and then looks at them idly, not
     without (her idle pool); jewelry (Figure screen "Jewelry": gold, silver, rose gold, pearl) puts a bracelet on each wrist, an
     anklet on each ankle and a ring on each ring finger (drawn with Pretty hands only; logic: each goes round what
     it's on, close to it); her two new emotes admire_nails (she looks at her nails, also when you pick a polish) and
     show_off_hands (also when you pick jewelry) are in the life_emotes pictures and here;
     nail polish shows on bare fingers and toes only: barefoot in a bikini both get nails, in
     sneakers the toes don't, and the foot has no separate toes (they looked like toe shoes) (her fingers still do); "Blocky" draws the plain arms and no nails; the screen's two
     buttons switch them, nothing on it is off the screen and no button's label is cut off. Pictures: whole, hands front and side, feet front and
     side, red/gold/French nails, sneakers, heart hands, holding a flower, sitting, blocky, the Figure screen. Logic:
     the shaped leg is one smooth surface (no edge jumps over half a pixel from row to row, the toes
     in front of the knee), five toes on each foot side by side (none overlapping) past the ball of the foot and standing on
     the ground, the big toe inside, widest and longest; four fingers within the hand, apart, the middle longest, the
     little finger shortest, the index by the thumb; slim round fingers (none over 0.6 wide, about as deep as wide), a thin narrow hand, on her toes (the
     sole's back well in front of the ankle's), the ankle under 2.5 and the foot under 2.8 wide, the ankle is slimmer than the calf and the foot, the ball of the foot reaches 0.9-1.1, no side pulls in past 0.85, the wrist is
     slimmer than the forearm, the palm wider and flatter than the wrist, the fingertips taper (not to needles), no
     corner cuts past the middle, the thumb sits on the inner front edge of both hands, a colour for every polish.
   - The GT race car (`gt_race_car`): kind 7, papaya orange by default, called a "race car", you and her both
     seated; foot down for 2 s reaches over 0.95 blocks a tick; it's really drawn by its own model (20+ frames);
     braking leaves it on the floor (on the ground, short of the end); the pictures are of a parked one with her in
     it that mustn't move under 0.3 blocks (a driven one crept out of the frame): front, side, back, above into the
     cabin, and in the gold and chrome finishes;
     punched into keys it keeps its colour and finish (a black gold-finish car gives black keys with Finish 1). Pink
     Customs (`car_customs`) also sets the gold finish. The drift park has 6 cars (one GT); the Luxe's podium car is
     the GT. The car paint, chrome, glass, rubber and carbon textures (`tools/make_car_paint.py`) each come with a
     LabPBR `_s` map; the data check refuses one without it.
   - The widebody classic and the car hauler (`car_hauler`): the hauler is kind 8 and the widebody kind 9, yellow
     with the gold finish by default; six cars put down one after another at the foot of the parked hauler's ramps all
     load themselves, three on the lower deck and three on the upper (by their height on it); driven off, it goes 8+
     blocks with all six still aboard and none further than 8 from it; rolling one off leaves five and puts it 9+
     behind; the widebody does over 0.9 a tick after 2 s; both models really drawn (20+ frames each). Pictures: the
     loaded hauler parked (ramps down) and from the front, driving, and the gold widebody's front, side and back.
   - Gold and metallic (logic test `metallicAndSequinsShine`; pictures in `gym_outfits`): the metallic finish shows
     a sky high up that is over twice as bright as the horizon line across the middle, lighter ground below, the hard
     highlight the brightest of all, and gold stays gold everywhere (red, then green, then blue); sequins catch the light
     40+ different ways with a few flashing and darker rims; both keep her colour. The nine gold and metallic pieces
     (`tools/make_clothes11.py`) pass the coverage check and are worn in `gym_outfits`, with the metallic and sequin
     finishes on a plain top and skirt.
   - Small maps (a city without the spread-out world): every place has its own spot round the city, none on top of
     another or on the city, for cities of 256, 384 and 512 (logic test `onASmallMapNoPlaceIsBuiltOnTopOfAnother`;
     the newer places once all fell through to the bridge's spot).
   - Sunrise Outlets (`outlet_mall`, DISTRICTS; logic test `theOutletMallsLoopIsOneShape`): 100+ shops, 40+ shop
     names, 6 entrances, 4 anchors (cinema, sports, home, arcade), 40+ food court tables and its 8 counters, 150+
     cinema seats, 30+ arcade machines, 40+ car park lamps, 20+ kiosks, 40+ parked cars; the concourse's floor (on a
     straight and on a round end), the skylight over it, open air down it, glass shop fronts on both sides, the food
     court's fountain and floor; no unknown block names. The loop's geometry round-trips (every spot's place along the
     loop gives the spot back), the anchors and entrances never overlap, everything fits the mall's square, and the
     food court sits behind the inner shops. Pictures: from above, an entrance arch, the concourse, the food court,
     the cinema and the arcade.
   - Los Angeles (`los_angeles`, DISTRICTS): 40+ towers (the tallest 220+ high), 300+ palms, 300+ stars on the walk
     of fame, 10+ mansions, 20+ canal houses, 100+ bungalows, 5+ billboards, 3+ movie palaces, 30+ shops, 30+
     apartment buildings, 30,000+ blocks of freeway, 50+ parked cars, 200+ street lamps, 150+ hydrants, 150+ bus benches, and every landmark (the observatory, the record
     tower, Echo Park, the ballpark, the viaduct, downtown's towers, City Hall, the concert hall, the arena, Union
     Station); the river's water, the observatory's copper dome, a star, the freeway's deck, the lake, home plate, a
     canal; no unknown block names. Pictures: the skyline, from above, Hollywood Boulevard, the observatory, the
     freeway stack, the shopping street, the canals, Echo Park, the ballpark, the viaduct, the concert hall, City Hall.
   - Apex Raceway (`raceway`, DISTRICTS): a track of 3,000+ points round 22 corners, 12 garages with a race car each
     and 6 more on the grid (17+ GT cars), 2,000+ seats, 200+ tyres and 5,000+ gravel in the run-off, 8+ marshal
     posts, the 5 start lights, 4 haulers, 2,000+ kerb blocks; the straight's tarmac, the start line, the pit lane, a
     start light, the winner's step; no unknown block names. Pictures: from above, the grid, the garages, the
     hairpin, the grandstand, the paddock.
   - Dustwater and Altenburg (`new_towns`, DISTRICTS): Dustwater has 15+ adobe houses, 60+ cacti, 5 buttes, 14 motel
     rooms, 50+ drive-in speaker posts, 5 businesses; its road, the motel pool, the drive-in screen, the water tank and
     a butte are there. Altenburg has 80+ houses, 20+ towers, 10 market stalls, 150+ flower boxes; its wall, an open
     gate, the fountain, the river, the castle's keep and a cobbled lane. Oakridge has 6 halls, 3+ dorms, 8+ shops,
     8+ oaks on the quad, 24+ bike racks, 40+ columns; the clock tower's gold top, a red end zone, a brick path. No
     unknown block names. Pictures of both from
     above and their main sights.
   - The small roadside things (`roadside_small`; logic test `theRoadsideDetailsLineTheHighwaysAndNeverLandOnAnything`):
     along the whole map's highways 15+ bus stops, 10+ picnic spots, 800+ power poles (70%+ wired to the one before,
     no wire longer than the gap), 8+ homesteads, 5+ hay fields, 3+ campsites, 2+ chapels, 6+ old wrecks and 2+ wind
     turbines, none on a road, the railway, a place, the beach or each other; in the game one of each is built (the bus
     shelter's glass and bench, a pole, 300+ blocks of wire between five poles; no unknown block names) and pictured.
   - The formula car (`formula_car`): kind 10, red, one seat (just you aboard), over 1.0 a tick after 2 s, really
     drawn (20+ frames); pictures from the front, the side and the back. Four wait at the back of the raceway's grid.
     She only hops into a car with a free seat (the hauler's cars don't count as people).
   - The coast (`coast`, DISTRICTS): Sunset Shores built with its own stretch of coast (6 beachfront mansions, 20+
     umbrellas, 3 lifeguard towers, 8 stalls and food stands, the lighthouse's lamp, 4+ sailboats, 60+ palms; a
     shoreline that wanders, water on the sea side, sand on the beach, Ocean Avenue's surface, the pier's deck over the
     sea with air under it, the platform, the Ferris wheel's hub, the carousel's pole, 400+ blocks of coaster track),
     West Harbor (12+ fishing boats at 2 docks, the Fish Market's ice counters and The Catch's stalls, the dredged
     basin, the stone quay, the cruise ship at the terminal: 15,000+ blocks and 38+ high, the gangway; 2 harbour
     lights, beaches either side), Isla Azure (80+ houses, 10+ blue domes, 3 windmills, the church's dome, the fountain,
     paved lanes) and Palm Cay (80+ houses, 20+ palms, the resort); the FISH MARKET letters all on their board (60+,
     none hanging off the ends); the cruise ship's name reading the right way round from outside on both sides in all
     four ways it can lie (27 columns, starting with S's first column, ending with E's last); nothing waterlogged left
     dry anywhere in Sunset Shores or West Harbor; no unknown block names. Pictures of each. The lint also refuses a
     coral or coral fan put down without saying whether it is waterlogged (it defaults to waterlogged: a block of water
     on the sand).
   - The ocean (`ocean`, DISTRICTS): the land with its coastline running through a patch far out, built: water two deep past the
     shore, a beach (sand, wet sand or rocks) at it, land inland; a yacht, a mega yacht and a cruise ship found off the
     coast and drawn, each its real size (300+ blocks and 9+ high; 3,000+ and 18+; 30,000+ and 38+). Pictures of the
     shoreline and each ship. Logic tests: the coastline swings 700+ blocks in and out with 40+ coves and points and no
     jumps; every inland place, the railway and the inland highways 300+ from the sea, the shore places' highways on
     land the whole way; the shore places astride the coast (the north one north, the harbour west), their coast the
     land's own (and the same if built anywhere else), the water two fifths across and wandering; the islands well out
     to sea with their towns on dry land and no road or railway to them; ships only out at sea, never in front of a
     shore place, in their own squares, lying along the coast, each kind its real size and cruise ships the rarest;
     the sea, its depth, the beach and the land in every direction; every chunk of the land and of the sea out to the
     band's edge built once (round the islands too, nothing further out), each stretch all in one place, the same
     every time. Roadside details (logic test): 2,000+ trees, 20+ billboards, 5+ rest stops, 5+ farm stands, 3+ farms
     along the highways, none in a place, on a highway, under the railway, on the beach or on top of another; the
     same every time.
   - The fitness club (`fitness_club`, DISTRICTS): 20 treadmills (belt and screen), 4 benches and squat racks, the
     dumbbell racks and mirror wall, 20+ yoga mats on the studio's wooden floor, 40+ lockers, 8+ smoothie stools, the
     reception bell, an open door and the name over it; pictures of the front, cardio, weights, studio, changing room and
     smoothie bar. Then a workout date there: she's in her gym set right after it starts, the path goes warmup > squats >
     plank > floor stretch > smoothie > mirror selfie > end (pictures of each; the selfie is saved as a postcard), and
     she's out of the gym set again after. Then a gym day: back at home she asks to go to the gym, you say yes, and
     you're both at the club with the workout started. Logic test: gym days come about every other day, never more
     than 11 days apart.
   - The fashion show (`fashion_show`): she tries on four looks in a row (each a different one, each really worn;
     pictures of all four, from her front-left, and nobody stands between the camera and her), you keep the fourth: it's in her wardrobe's outfit slot, in her everyday look after the show (and what you see
     on her, unless the weather there has her in her coat), and not a temporary outfit any more (picture from behind). A second show sent back to her own clothes leaves her everyday look exactly as
     it was, nothing left on from the show (the weather may still put her coat on). Logic test: every look in the line-up is a real wardrobe outfit with real shoes and a picture, none twice,
     no swimwear/pyjamas/costumes, and the show has try-on, keep and every way out.
   - Every interaction (logic test): every stage can be reached from the first, every choice and "next" names a real
     stage (a misspelt one would quietly end the scene), and every one can end (the blackjack seats end when you get
     up).
   - Pose for me (`pose_for_me`; not the older camera `photoshoot` scene): three poses (hand on hip, a blown kiss, a twirl), a picture of her taken for each
     and saved with the postcards (three different pictures, copied into the shots as pose_for_me_*.png to look at),
     then she looks through them and it ends. Logic test: every pose takes a picture, every pose can be reached and
     can finish, and you stand back far enough to be behind the camera.
   - Karaoke night (`karaoke`): something upbeat, a duet, the score, done; pictures of her singing from an angle where
     you're not in front of her.
   - Date days (`date_days`, DISTRICTS): for each of the fifteen city dates (Coral Bay beach yoga, the Luxe Mall fashion
     show, Snowpeak snow angels, a Neon City slow dance, a theme park twirl, a picnic in the hills, a museum walk, a
     Vegas dance, stretches at the sports park, a sunset in the suburbs, a pose-for-me shoot downtown, karaoke in New York, the farm's flower field, a sway on the bridge at night, earbuds at the drift
     park, and a trip to Mini Paris for a pose-for-me shoot) she asks at home, you say yes, and
     you're both at that place's arrival spot (the bridge's: out in the middle of the deck, not on the ramp, where
     one of you once stood in the slope), she's dressed for it, neither of you is in a wall, her diary
     names the place, and the date has started even though her mood was 0 (a picture of each). Logic test: date days take exactly the days that aren't
     gym days, every city comes up, only built places are picked, each place is a real saved district with a real
     date that starts anywhere (no furniture, ride or water to find), sensible hours (nights out at night, the beach
     in the morning) and real clothes; ten or more places, none twice. Trips: with the World Tour built, a trip is one more choice
     among the home dates (never crowding them out), every one of the 17 cities gets one over time, each a pose-for-me shoot
     in a look of hers that exists, and the words read right (no emoji in the bar, no "the the").
   - Coral Bay (`coral_bay`, DISTRICTS): eight overwater bungalows (glass floors over the water), 40+ umbrellas,
     the pastel shops, a lagoon two deep that doesn't spill out, the beach, the pier, the lighthouse lamp, the Ferris
     wheel's hub; pictures from above, the pier, the bungalows, the beach and the wheel at sunset.
   - Snowpeak Village (`snowpeak`, DISTRICTS): the mountain 60+ high with snow on the peak, 11+ chalets, 12+ chairs
     on the chairlift, the plaza tree's star, the ice rink, the hot springs; pictures of the village, the tree, the
     chairlift, the springs and the village at night.
   - The night and evening clothes (satin pajamas, a lace babydoll, a silk kimono robe, a cozy knit lounge set, a
     midnight slip dress, a sequin mini, a cut-out bodycon, a lace bodysuit) each have a `look_wear_` picture.
   - Her shapes (`figure_shapes`): five bust shapes (Natural, Round, Teardrop, Perky, Full & forward: out the furthest
     at the front, logic test) each pictured from the side; the Figure menu's bust and rear pickers change her shapes and not her sliders,
     the painted bust changes with the shape (and not without it), with the round figure on clothes wrap over her
     bust (a shell for each shape), `/girlfriend figure shape` sets them and they're exported for the editor.
     Pictures: the menu, every rear shape from behind, every bust shape from the side. Logic tests: every shape is
     different, round and perky sits higher than the heart, every rear shape at every size stays inside her hips and
     never comes out of her front.
   - The world map (`.github/workflows/world-map.yml`, by hand): builds everything into one superflat world with the
     real game, checks every place, every street, a lane of every highway every 300 blocks (at its height), the room
     under every bridge and how far out it all reaches, takes pictures from the air, of the bridges, a skyway and a
     highway sign, and publishes girlfriend-world.zip. It also checks the railway: track laid at 97% of the points
     every 250 blocks round every loop, a station for every place and Central Station, and takes pictures of a
     station on each line and the viaduct. Then the roadside details along every highway, and last the land between,
     built into the world everywhere (every chunk inside the coast and the sea out to the band's edge: kept flat round
     every place, street, highway, detail and the railway); checked against its plan at 200+ spots all over the map
     (97%+ as planned, a tenth or more raised into hills, trees), and writes map_overview.txt (every
     place, highway, the railway and the land on a 40-block grid), from which the 3D overview picture is drawn
     (`.github/scripts/render_overview.py`). Logic test for the highways: every place has at least two. The coast:
     sea and a beach (or rocks) on the open shore east and south, land on both islands round their towns, a yacht, a
     mega yacht and a cruise ship at anchor (at least half of each one's footprint has ship in it, from just under
     the water up: one height alone read a hollow hull as half a ship); pictures of the coast places from the air, the open
     shore, the islands' beaches, each ship, and a billboard, a rest stop, a farm stand and a farm. The world goes up
     in parts under 2 GB (a release file can't be bigger). The coast's places have no station (a highway, or the travel menu and boats for the islands).
     Air pictures of the newer places too (the outlets, the raceway, Dustwater, Altenburg, Oakridge, Los Angeles), and
     one of each roadside detail kind. No camera with NaN or infinity in it is used (`camera_finite`: the first power
     pole has no wire end to stand at, and a NaN teleport got the player kicked and lost the whole 5-hour run). The data lint also refuses two methods of one class with the same name and parameters (a second getJewelry()
     reached CI once: the quick local check doesn't compile). The data lint refuses an array indexed by a kind but sized by a number (one sized
     5 crashed the 4-hour run at its very end once the roadside had 14 kinds).
5. **Report** (`.github/scripts/test_report.py`): puts the parts together and writes REPORT.md on the
   scene-shots branch. The run fails on:
   - any failed check;
   - a crash;
   - a check with no verdict;
   - an empty picture (mostly sky, or nearly one colour, or under 12 colours with almost no detail: a night picture
     of nothing). The tests look at each scene picture as it's taken and, if it came out empty, redraw the world
     and take it again (`GF RETAKE` in the log); a picture camera inside a block backs out of it first
     (`camUnstuck=` in `GF SHOT`).
   - a camera up against something (from `GF CAM`), or a picture with almost no detail (inside a wall, a tree or
     someone);
   - a city picture whose middle looks at nothing;
   - a picture taken before the world finished drawing;
   - a picture taken with your eyes inside a block in your game (`eyes_clear`: the game paints that block over the
     whole screen). While a picture is taken you hover (no falling; your game and the server once put you two
     blocks apart, inside the floor), stood at the lowest dry spot with room for your feet and eyes. (Not as a
     spectator: switching to spectator and back for pictures left the next test's shops unlit.) Flying is put back after. An empty picture is retaken after your game is sent
     the world round the camera again as the server has it, and that area is drawn again.

   Pictures the game dims on purpose (asleep in `dream_together`) are judged with their contrast stretched, so an
   empty one still fails.

   Very dark pictures are listed for a person to look at.

## Known limits of the test machine

- The test window never has focus. So the game won't capture the mouse by itself (the tests mark it captured), and
  a raw mouse click on a standard button doesn't register. A right-click in the world goes through the game's
  "use" key, and buttons are pressed with Tab + Enter. Screens with their own mouse handling, like the roulette
  felt, are clicked with the mouse.
- With no city, every district used to be built on the same spot. Now each is placed next to the ones already
  built, and the real-input test checks the mall is still standing after the sports park goes up.

## Rules

- A new feature comes with a `GF CHECK` that ends in PASS or FAIL, and is added to `TestPlan` (CITY or DISTRICTS
  when it builds on them).
- Check what the player would experience: use real input where possible, look at the pictures, and confirm things
  are reachable (doors, gates and stairs walked through, not teleported past).
- A check has to fail when the feature is broken. Don't loosen a check to make it pass; fix the cause.
- Before a jar is delivered: the data check, the logic tests and a full game-test run all pass, and the pictures of
  anything new have been looked at.

Waiting for the server (light spreading through a big build, her answer in chat): count server ticks or poll for
the result, not the game's own ticks. A busy server runs fewer ticks per second than the game draws, and a check
that waited a fixed time once failed only because of that.

The builder (`build_light`): a closed, lit room built far from you must be lit inside everywhere, and the chunks
the builder held loaded for it are let go once their light is done. (Built far from anyone, a chunk was put away
before its light was worked out: a quarter of the car showroom stayed dark.) `real_input` checks the same in the
mall's shops and showroom. Held chunks tick, so at most 256 are held for the full time: past that the oldest go
after 40 ticks (a world build holding thousands took three times as long).

The Valerie editor (built with tools/build_editor.py; tools/test_editor.py run on it before it's delivered): it loads
in headless Chrome without errors, lists the belly choices, and its smooth waist has no corners (the same measure as
the logic test). Importing a picture (a red disc with an outline on a noisy off-white background, and a blue dot):
the window opens; Remove background (the real button) takes off every corner and edge, keeps the disc, its outline
and the dot, and leaves about the disc's and dot's area; undo brings it back; Click to remove (a real click) takes off
just the dot. Placed on her body's front it's fitted to exactly that face, a real mouse drag moves it, Put it on
changes pixels there and nowhere else (Keep inside the part) with red in the middle, and Ctrl+Z takes it all off
again. (The placing bar sits over the sheet: its buttons once never got their clicks.) A 64-wide square picture
becomes her whole skin.

Latex (`latex_finish`, and a logic test): the finish is glossy (on the front of a black piece in even light, mostly dark with
one broad soft highlight; brightest on her front, fainter on her back, least on her sides; deeper shadows than plain tinting; a red piece's shine stays red) and skin-tight (every bit of
the layer out from her has its spot on her body; a latex skirt leaves nothing on that layer and puts more on her than
the plain one; a latex catsuit differs from the plain one by thousands of pixels). Pictured on her: black and red
catsuits and a skirt in latex (`gym_outfits`). No clothes picture leaves a stray line on that outer layer's first row
(22 pieces once did: a thin line on her; the generators' save() now drops it).

Leopard print (logic test): mostly tan ground with dark rosettes and spots and warmer middles, every middle ringed;
choosing Leopard in the dress-up screen starts from tan and brown (a recoloured leopard piece keeps its colours).

The clothes pictures (`.github/scripts/test_clothes_pictures.py`, in the build with the data check; made with Gemini): every
piece's JSON parses with a real slot and texture name, index.json lists each once and nothing else, every picture
is square 64, 256 or 512, nothing on her head lacks over_hair, no stray triangle by her shoulder; for the pieces made
with Gemini (make_clothes7), coverage, their shelves, fixed colours that stay untinted and tinted ones that are grey,
the cap above her eyes, and boots and stockings covering her soles.

The skimpier clothes (logic test): the string bikini, micro string bikini, leopard string bikini (fixed colours,
nothing the game would tint), the alt and glam set (courier crop uniform, crop tank & lace-up shorts, vinyl corset
set, corset & vinyl leggings, latex catsuit and plunge monokini: their plunges are cut row by row to stay off her
cups; the striped off-shoulder crop, moto jacket and turtleneck crop cover her cups; the bike and grommet shorts her
hips and seat), and the ones made with Gemini (sling swimsuit, leopard and cut-out-trim micro bikinis, plunge ladder
monokini, latex zip catsuit, latex halter mini dress, lace-trim bodysuit, the two latex corset sets, crop tank & lace-up
shorts, delivery crop uniform), cut-out monokini, tube top & micro shorts
and cami & micro skirt, and the six from his pictures of 2 December (side-tie triangle bikini, halter crop & biker
shorts, lace-up slit gown, floral pajama romper, fitted top & skinny jeans, crop tee lounge set; the four fuller ones
also cover her whole rear), and the seventeen from his second set (bow corset with garters and stockings, high-neck
bodysuits long-sleeved and sleeveless, scoop high-cut bodysuit, tie-front crop & band briefs, zip-front top & leggings
(its rear covered too), collared crop tee & pleated mini, pastel print, striped micro, tricolour flag and metallic
triangle bikinis, banded bralette & briefs, heather bralette & band briefs, rosebud underwire set & leg warmers,
sparkle plunge sling suit, coral lace garter set, O-ring halter lace set: no brand names or logos, the superhero suits
plain bodysuits in one colour) cover both cups fully (the tube top on its own too), the front of her hips down between her legs, the middle of her seat, and the inside top of
each leg. No clothes picture has the stray triangle of fabric by her shoulder (a helper once put the left leg's bit
of a bottom there: seven pieces had it). In the game they're pictured on her front, side and back with the gym sets
(`gym_outfits`), the Seaweed tie-front set (its knot real 3D cloth: `seaweed_knot` checks the game draws it, close-up pictures at a natural and a full bust, front and side;
logic test: right under her painted or round bust at every size and shape, all of it in front of her body and within
her width, flaps up and out, ends down, mirrored, SEAWEED written round the band, the knot's fabric swatch plain), the six from 2 December with her hair two-tone (black roots into orange ends: the "Black & orange"
look in her Hair menu; logic test: the roots on top of her head, the ends on her long strands, a smooth blend down
the sides that never steps back, and the look's colour read as one colour, two, or none).

### 3 December: driving, police, flying, interactions anywhere, Valerie in the city

The handling (logic test `carsDriveGrippyAndWeightyNotOnIce`, `ride.Handling`): for every sliding car, top speed is
the spec's within 2% and takes 3 to 6 seconds, 20 blocks a second in 0.8 to 3 s, braking from top speed in 1 to 2 s,
5 seconds coasting from 20 b/s leaves 12 to 18 b/s, the wheel takes 5 to 7 ticks to full lock and 3 to 5 back, full
lock at a steady 0.3/0.7/1.0/1.4 b/t never slides (slip < 0.01), never pulls more than the tyres' grip, and turns
wider the faster it goes (6 to 60 blocks), A turns left, a handbrake slide (slip >= 0.25) is caught in 4 to 30 ticks
keeping some speed, left mirrors right, reverse is slow (to -0.35) and swings the nose the other way, the formula car
beats the GT beats the convertible off the line, the muscle car's power oversteer is a little slide (0.002 to 0.2),
never a spin (under 30 degrees), and only the sliding car kinds use it.

The police rules (logic test `starsAreHardToGetAndLostByHiding`, `city.WantedRules`): small stuff is nothing unless a
police car sees it, then one star however often; three bumps in a minute with nobody around get it called in (one
star, never more); rams on the police give 2 stars, 3 at 4, 4 at 8, 5 at 14, never down; a stolen police car is 2;
sight range, search radius (100 at one star, 260 at five), time to lose them (12 s to 28 s) all grow with the stars;
the clock is stopped while seen, full speed outside the search ring and a quarter inside; at most 5 police cars; and
Wanted.java really uses these rules (no star straight from a bump, no traffic cameras, line of sight). In the game
(`city_police`): a bump with no police car near is counted but gives no star, and when you're out of their sight the
server says they can't see you, the last place they saw you is the old one (over 100 blocks back), you still have
your star, and the stars flash on your screen; then you lose them.

The jet (logic test `theJetFliesWithWeightAndCrashesSafely`, `ride.Flight`): crash rules (a wall at speed, the ground
nose-down or over 2 b/t; a scrape at a crawl and a gentle landing aren't), a long full-throttle climb bleeds over
0.5 b/t, a dive builds past full throttle, it rolls in at its roll rate and has barely turned after three ticks,
reaches the heading without overshooting, never turns faster than its limit, levels its wings once there, left mirrors
right, the pitch rate builds up, a stall sinks and drops the nose, the rudder yaws it, and the jet's code calls the
model, ejects everyone with resistance on a crash and never calls explode().
In the game (`vehicle_jet`): flown into a stone wall at speed it crashes once, you and she are out, his health is
full after AND never dropped on the way in (checked every 2 ticks: the cockpit sits 2 blocks ahead of the jet's
hitbox, so with the nose on the wall his head was in the stone and he was suffocating; logic test
`nobodySuffocatesInTheirSeat`, `ride.SeatSafety`: in-wall damage is ignored for riders of the mod's vehicles only),
the wreck is on the ground and your screen draws it as one (charred, on its belly, canopy gone: picture `jet_wreck`;
it used to look like a parked jet), and it's towed back.
The jet's instruments are drawn at the top of the screen (below the date and "where" lines, well above the chat):
down by the hotbar they covered the chat and the dismount hint (`hud=clear`, picture `jet_cockpit_ground`).

Interactions anywhere (`set_up`, pictures `set_up_*`; logic test `everySceneThatNeedsFurnitureCanSetItUpAnywhere`):
on a bare stone floor each of twelve furniture scenes (couch, lap on the couch, double bed, single bed, the long
dinner table, the 2x2 picnic blankets, the hammock, a chair, the blackjack table, the bath, the hot tub, the wedding
arch) starts with furniture she set up, and after it ends every block she put down is gone; real furniture nearby is
used and nothing is set up; the hot spring (it needs water) still says no and puts nothing down; a set-up saved with
her and loaded back is taken away. Logic: every anchored scene has a block to set up (only the pool edge and the hot
spring can't), the right number of pieces in the right shape.

Close-ups of her face (`*_6_face`): the camera picks your own girl (not a friend standing by) and never comes closer
than 0.85 to her face (a picture once came out as one flat skin colour from inside her head). The police test puts
the red-light chance back to what it was (0: an old 0.4 left behind gave an unseen bump a star now and then).

His rendering mods: `mods=sodium` (Sodium 0.9.2) or `mods=sodium+iris` (and Iris 1.11.7; the versions in his mods
folder) in the scenes run (workflow input) puts them into the test game; check `his_mods` proves they're loaded. Run
the rendering-heavy tests with it (his "chunks missing" was seen with these mods, which plain-game runs never had).

Drawing backend: his PC draws with OpenGL (his latest.log: "Using graphics backend OpenGL"). The test display (Xvfb,
Mesa software GL) has no sRGB/multisample window configs, so until Dec 4 the game quietly fell back to Vulkan in every
CI run. `.github/scripts/glxshim.c` (built by scenes.yml and found by the game as libGLX.so.0 and libGL.so.1 through LD_LIBRARY_PATH; it passes
everything else on to the real ones, copied under other names) leaves those wishes out so the OpenGL window opens; check `backend` (GF_BACKEND) reads the game's own log and fails unless the asked
backend is the one used. Input `backend=vulkan` runs the old way.

Pictures with Sodium: Sodium draws what's in view a little at a time from its own list, so the game's own "all drawn"
signs said ready too early and World Tour postcards came out as an empty square (no landmark, no couple). The mod now
takes Sodium's "flawless frames" switch (`FlawlessFrames`, entry point `frex_flawless_frames`) and turns it on while a
picture camera or selfie is in charge; `RenderReady` counts Sodium's own sections in view. Checks: `his_mods` needs
the switch handed over, `tour_postcards_finished` needs every postcard snapped with it on.

Postcards of an empty square (with or without Sodium, Dec 5): the server puts you two on the photo spot, but your game
hears of it later (much later on the busy test machine, 15 s behind), and the picture was snapped at its fixed time.
The spot now goes with the request ("with:<id>@x,z") and the picture waits until your game has you and her there
(`ScenicPhoto.inPlace`, up to 20 s; then it counts its frames again), and both are among what your game draws
(`entitiesForRendering`: right after a build's ground is sent again, it knows where she is but leaves her out). Still
empty squares after that: a finished build sends its chunks again, and your game doesn't draw a chunk (nor anyone in
it) until its light is worked out, a queue that takes seconds after 200 chunks. `RenderReady.ready` now also waits for
that queue (`lightDone`); the snap records `light=done|waiting` and the check fails a postcard snapped with it waiting. Then
still: ground drawn but the landmark half there and nobody on the spot, with everything "compiled": the chunks there
were drawn from before the build and nothing was waiting to be redrawn. Once you're on the spot the postcard now has
the chunks round it drawn again (`RenderReady.redraw` round the spot, `redrawn=true` at the snap) and waits for them. Even
so, on the software-drawn test machine with Sodium the view took longer than the 10 s the picture waited: it now
waits up to 30 s (`MAX_WAIT` 600; never reached on a real PC), the snap records why it was (or wasn't) ready
(`why=...`, logged; "inView changing" came from counting every chunk your game had, which never settles while it
takes in and drops far chunks: now only those within 6 of the camera), and she's held on the spot as long as that (`Sightseeing.HOLD_TICKS`, logic test
sheStaysOnThePhotoSpotAsLongAsThePictureMayWait) or until you walk off. Still open (Dec 5): on the test machine with
OpenGL (software drawn, 15 s behind), a few postcards per city show the square without the two of you and part of the
landmark, though every sign says the view is ready (in place, drawable, lit, redrawn, built). Not seen with Vulkan; on
his PC the camera moves only a few blocks to the tripod, so it's unlikely there. Look at the tour pictures each run. Tests that wait for a picture (photoshoot, gym selfie) wait
`ScenicPhoto.MAX_WAIT + 60` ticks (they waited a fixed 300 and missed pictures that took longer on the slow machine). `tour_postcards_finished` also fails any postcard
snapped with `inPlace=false`.

The random player (`monkey`, `Monkey.java`, pictures `monkey_<seed>_<step>`): four fixed seeds (11, 22, 33, 44; or
GF_MONKEY_SEEDS), 150 random steps each, out on open ground: her menu buttons (the same packets her menu sends, with
random but possible arguments), interactions started, answered, loved and stopped at random or left running, every
item used on her, in the air and on the ground, things said to her (long, nonsense, emoji, other languages), /girlfriend
commands, every vehicle got into (sometimes with her), driven or flown with random keys and left, walking off, day,
night and weather, hitting her, a zombie turning up, her figure sliders, vanilla things (food, flowers, a name tag, a
lead, water, lava and fire at her feet, eggs and snowballs, a bed, a sword), the same button pressed again and again
as fast as possible, a trip far away (her part of the world unloads; sometimes she was told to wait) and back (she
must be there), dying (her rescue first, then for real; respawn: she's still yours), just waiting. After every step: no new error, exception or
"An unexpected error occurred" in the game log (the log reader proves itself first with an error it writes on purpose),
you're alive, not stuck in a block and not riding something gone; she's there, alive, not stuck in a block (twice
running), not lost (following but 120+ away), no interaction running for 90 steps, her relationship, affection and mood
in 0..100, under 400 things round you, no furniture she set up for a scene left standing three steps after it ended. After the seeds (found by seed 44: with you dead nothing kept her part
of the world loaded, so she was put away with it and left behind where you died): you die out there (her daily rescue
used up first) with diamonds on you and respawn ~2000 blocks off; within 30 seconds she's within 24 of you again
(`afterDeath=ok`, `OwnerEvents.tickAfterDeath`: her chunk kept loaded until you're back on your feet, she picks up your
things first, then catches up; picture `monkey_after_death`). Getting out high up (`bailOut=ok`, found by seed 44: a scene started in a private jet in flight
and you fell to your death): out of a private jet, a helicopter and the fighter jet 60 blocks up you're set down on the
ground below at full health (`SeatSafety.outAt`). After you die she also comes even if her rescue had started a scene
with you (it ends). It leaves the game as it found it (`leftClean=yes`: settings, where you were, no scene running
- her rescue as you went down once left a hold scene up and every later picture from above came out as sky -, no
screen open, your own eyes). What she answers fits (from the random player's chat): "where are we" names the place or
the land and roughly where (`whereWeAre`, logic test `sheKnowsWhereAreWe`), "take a selfie" takes one of you two
(logic test `askingForASelfieTakesOne`), "I'm leaving" isn't answered with a costume role's filler, her diary isn't
read out about you as "him" (`GirlfriendText.toYou`, logic test `herDiaryIsAboutYouWhenSheSaysItToYou`), and words
that go on from an action keep it ("*sings your name...* ...that's the whole song"; `GirlfriendText.spoken`, logic
test `wordsThatGoOnFromAnActionKeepIt`). Telling her to wait/follow when she already is gets a yes, not a random line. A request, greeting or goodbye right after one of her
questions isn't taken as the answer ("let's go on a date" became the name of "our song"; logic test
`aRequestIsntAnAnswerToHerQuestion`).
Talking: when she's close (16), free and not sulking she answers
within 7 seconds, and "wait here" / "follow me" do what they say. Logic test `inARoleSheStillAnswersRealQuestions`: in a
costume role her filler line ("Hmm? Tell me more, nya~") only answers small talk (the random player found "where are
we" and "tell me a joke" answered with it). Every problem is a "GF MONKEY BUG" line with its seed, step and what was done;
it passes only with none.

A night drive (`night_drive`, picture `night_drive_asleep`): on an empty city street at night she dozes off once in
the passenger seat with her sleepy face, and the face stays sleepy when something else tries to make her blush (a
stray blush once showed on her sleeping face: nothing but waking changes it now); a honk wakes her once.

Valerie in the city (`city_life`; logic test `inTheCityWorldSheLivesInTheCity`): in a city world, 400 idle lines
have no torches, little houses, "bring some" or mining, and at least 40 are about this world's places; she doesn't
harvest; dinner with an empty fridge is ordered in (a plate is served); outside a city world she never talks about
places. Logic: her place lines are for real places, nothing survival in them, and each survival chore checks for the
city world.

Streaming (`city_streaming`, pictures `streaming_*`): driving (1.8 b/t) and flying (3.6 b/t) 700 blocks across the
city, every chunk within 64 blocks of you is on your screen every half second.

Questions while driving wait until you're out (Asks.riding); she only names real horses (HomeLife.isHorse).
