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
   - every talk topic has words to match and at least two lines, with no repeats.
2. **Logic tests** (`src/test`, JUnit via Fabric Loader JUnit, seconds, every build). Cover:
   - sizes: the 400 m track and the real field sizes;
   - placement: sports targets inside the park and never overlapping, the mall's units and counters lining up;
   - traffic lights never green both ways;
   - chat topics matching, with safety topics always winning.
3. **Startup test** (build workflow): a real dedicated server spawns girlfriends, runs every job, outfit and scene,
   then saves. A second start loads it all back.
4. **Game tests** (`src/gametest`, the scene-screenshots workflow): the real game client under a virtual display.
   - Every feature check logs `GF CHECK <name> ... PASS|FAIL`.
   - A full run is split into 4 parts that run at the same time (`TestPlan`). Any test can also run alone:
     `GF_SCENES=name` pulls in what it needs, e.g. the city for city tests.
   - Real input is used for the main actions (`real_input`):
     - right-click a shop bell;
     - click Buy with the mouse;
     - type in chat;
     - aim and throw balls;
     - walk up an escalator and onto the ice holding W.
   - Pictures wait until the world has finished drawing (`settle`). The game reports how many cars it actually
     drew (`GF SHOT ... carsDrawn=`).
   - `save_reload` saves, quits and reopens the world, then compares districts, girls and emeralds.
5. **Report** (`.github/scripts/test_report.py`): puts the parts together and writes REPORT.md on the
   scene-shots branch. The run fails on:
   - any failed check;
   - a crash;
   - a check with no verdict;
   - an empty picture (mostly sky, or nearly one colour).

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
