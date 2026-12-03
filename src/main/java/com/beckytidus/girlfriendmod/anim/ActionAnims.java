package com.beckytidus.girlfriendmod.anim;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Turns a typed *action* ("*giggles*", "*hides her face*", "*crosses her arms*") into the emote she plays instead,
 * plus a face (blush or wink) where it fits. Checked in order: the first rule that matches wins.
 */
public final class ActionAnims {
    /** What to do for an action: an emote (or NONE), how long, and a face: 0 none, 1 blush, 2 wink. */
    public record Act(int emote, int ticks, int face) {
    }

    private record Rule(Pattern p, int emote, int ticks, int face) {
    }

    private static final List<Rule> RULES = new ArrayList<>();

    private static void r(String regex, int emote, int ticks, int face) {
        RULES.add(new Rule(Pattern.compile("\\b(" + regex + ")"), emote, ticks, face));
    }

    private static void r(String regex, int emote, int ticks) {
        r(regex, emote, ticks, 0);
    }

    static {
        // faces first when they're the whole point
        r("winks?", Emotes.TILT, 24, 2);
        r("hides? (her|my)? ?face|covers (her|my)? ?face|buries (her|my)? ?face|face in (her|my) hands|hides behind (her|my) hands", Emotes.HIDE_FACE, 40, 1);
        r("blush|turns (bright |completely )?(red|pink)|goes (bright |completely )?(red|pink)|flustered|squeaks", Emotes.SHY, 36, 1);
        r("blows? (you )?a kiss|blows? kisses", Emotes.BLOW_KISS, 30, 0);
        // everyday life (checked before the general rules below)
        r("sips?|takes a sip|blows on (her|my) (tea|coffee|cocoa|mug)", Emotes.SIP, 56);
        r("checks? (her|my) phone|scrolls|texts? (back|someone|her)|types on (her|my) phone|looks at (her|my) phone", Emotes.PHONE_CHECK, 60);
        r("on the phone|answers (her|my|the) phone|holds (her|my|the) phone to", Emotes.PHONE_CALL, 70);
        r("waters? the (plants|flowers|garden)|watering", Emotes.WATER_PLANTS, 60);
        r("reads? (her|my|a|the) book|turns a page|opens (her|my|a) book|flips (a|the) page", Emotes.READ_BOOK, 80);
        r("sweeps?|dusts? (the|off the)", Emotes.SWEEP, 48);
        r("yoga|tree pose|balances on one", Emotes.YOGA, 70);
        r("jumping jacks", Emotes.JUMPING_JACKS, 48);
        r("air guitar|shreds", Emotes.AIR_GUITAR, 48);
        r("heart with (her|my) hands|heart hands|makes a heart", Emotes.HEART_HANDS, 50);
        r("thumbs? up", Emotes.THUMBS_UP, 30);
        r("facepalms?|palm to (her|my) face", Emotes.FACEPALM, 40);
        r("shivers?|teeth chatter|rubs (her|my) arms", Emotes.SHIVER, 40);
        r("sneezes?|achoo|ah-choo", Emotes.SNEEZE, 34);
        r("bobs (her|my) head|vibes|nods along|head bob", Emotes.HEAD_BOB, 50);
        r("rubs (her|my) eyes", Emotes.RUB_EYES, 40);
        r("checks? the time|checks? (her|my) watch|looks at (her|my) wrist", Emotes.CHECK_WATCH, 40);
        r("looks up at the (sky|stars|moon|clouds)|stargaz|gazes up", Emotes.LOOK_UP, 60);
        r("hands on (her|my) hips|puts (her|my) hands on (her|my) hips", Emotes.HANDS_HIPS, 40);
        r("tiptoes?", Emotes.TIPTOE, 30);
        r("bows?|takes a bow", Emotes.BOW, 34);
        r("knocks?", Emotes.KNOCK, 30);
        r("counts on (her|my) fingers|counts? (them )?off", Emotes.COUNT_FINGERS, 44);
        r("kicks (a|at the) (pebble|rock|stone|ground)|scuffs (her|my) (shoe|foot)", Emotes.KICK_PEBBLE, 26);
        r("shuffle dance|does a little shuffle|happy shuffle", Emotes.SHUFFLE, 48);
        r("hugs (her|my)self|wraps (her|my)self", Emotes.HUG_SELF, 40);
        r("pats (her|my) (tummy|belly|stomach)|rubs (her|my) (tummy|belly|stomach)", Emotes.PAT_BELLY, 40);
        r("waves both arms|waves with both|waves (her|my) arms", Emotes.WAVE_BOTH, 30);
        r("brush(es)? (her|my) hair|combs? (her|my) hair", Emotes.BRUSH_HAIR, 48);
        r("stirs?|stirring", Emotes.STIR, 40);
        r("(admires|looks at|checks|inspects) (her|my) (nails|manicure|polish)|blows on (her|my) nails", Emotes.ADMIRE_NAILS, 60);
        r("shows off (her|my) (hands|rings|nails|manicure|bracelet)|holds up (her|my) hands", Emotes.SHOW_OFF_HANDS, 60);
        // body language
        r("giggl|laugh|snicker|snort|chuckl|hehe", Emotes.GIGGLE, 30);
        r("hums?|humming|whistl", Emotes.HUM, 60);
        r("sings?|singing", Emotes.SING, 50);
        r("yawn", Emotes.YAWN, 40);
        r("stretch", Emotes.STRETCH, 40);
        r("cross(es)? ((her|my) )?arms|arms crossed|huffs?|narrows (her|my) eyes|glares?|cracks (her|my) knuckles", Emotes.CROSS_ARMS, 40);
        r("pouts?|pouting|sulks?|frowns?|puppy eyes|whines?", Emotes.POUT, 40);
        r("stomps?", Emotes.STOMP, 24);
        r("shrugs?", Emotes.SHRUG, 26);
        r("gasps?|jaw drops|stares in shock|eyes go wide", Emotes.GASP, 30);
        r("swoons?|faints?", Emotes.SWOON, 36);
        r("fans? (her|my)self|fans? (her|my) face", Emotes.FAN, 36, 1);
        r("sighs?|slumps?|sinks?|deflates?|flops?", Emotes.SIGH, 36);
        r("cr(y|ies)|sniffl|sniffs?|tears? up|wipes? (her|my) (eyes|tears)|teary|sob", Emotes.CRY, 40);
        r("trembl|shiver|flinch|jumps at|shudders?|shaking", Emotes.TREMBLE, 30);
        r("curts(y|ies)|bows?", Emotes.CURTSY, 34);
        r("salutes?", Emotes.SALUTE, 26);
        r("claps?|applau|dusts (off )?(her|my) hands", Emotes.CLAP, 30);
        r("strikes? a pose|poses?|dabs?|flexes?|flips (her|my) hair|tosses (her|my) hair", Emotes.POSE, 36);
        r("twirls? (a lock|her hair|my hair|a strand)|plays with (her|my) hair|tucks? (her|my|a) (hair|strand)|fixes (her|my) hair|fluffs (her|my) hair|brush(es)? (her|my) hair|adjusts (her|my) (hair|cap|ears|tiara|headset)", Emotes.HAIR_TWIRL, 40);
        r("twirls?|spins?|sparkles?|transform", Emotes.SPIN, 24);
        r("dances?|dancing|sways?|grooves?", Emotes.DANCE, 50);
        r("wiggl|swings? (her|my) legs|swishes|happy dance|purrs?", Emotes.WIGGLE, 36);
        r("bounc|jumps?|hops?|squeal|screams?|shrieks?|tackles?|lands", Emotes.BOUNCE, 30);
        r("cheers?|victory|pumps? (her|my) fist|fist pump", Emotes.CHEER, 30);
        r("waves?", Emotes.WAVE, 26);
        r("nods?", Emotes.NOD, 20);
        r("shakes (her|my) head", Emotes.HEAD_SHAKE, 20);
        r("high[- ]?fives?", Emotes.HIGHFIVE, 24);
        r("pats? (your|his) head|ruffles? (your|his) hair|headpat", Emotes.HEADPAT, 30);
        r("pokes?|boops?|flicks?|pinches?|steals", Emotes.POKE, 20);
        r("points?", Emotes.POINT, 30);
        r("salut", Emotes.SALUTE, 26);
        r("thinks?|taps (her|my) chin|ponders?|hmm+|counts on (her|my) fingers|checks? (her|my)", Emotes.THINK, 40);
        r("tilts? (her|my) head|blinks?|listens?|stares?|looks at you|gazes?|studies", Emotes.TILT, 26);
        r("looks (around|left and right)|scans|glances? around", Emotes.LOOK_AROUND, 40);
        r("peeks?|sneaks? a (look|glance|peek)|glances?|side-eyes?", Emotes.PEEK, 34);
        r("fidget|shuffles? (her|my) feet|nervous|shyly|tugs? (at )?(her|my)|plays with (her|my) fingers|traces", Emotes.FIDGET, 40, 1);
        r("writes?|reads?|scribbles?|doodles?|stirs?|checks (her|my) (notes|list|slip)", Emotes.WRITE, 40);
        r("eats?|munch|nom|bites? into|sips?|drinks?|chews?", Emotes.EAT, 30);
        r("tugs? (your|at your)|begs?|clasps (her|my) hands", Emotes.BEG, 30);
        r("hands? you|gives? you|holds? (it )?out|offers?|presses .* into your hands|puts .* in your hand|shows? you|holds up|opens (her|my) arms|spreads (her|my) arms", Emotes.OFFER, 30);
        r("sits?|plops?|settles? (down|in)|curls up", Emotes.SIT_DOWN, 30);
        r("stands? up|gets up|hops off", Emotes.STAND_UP, 20);
        r("crouch|kneels?|picks? (up|a)|bends down", Emotes.CROUCH, 24);
        r("throws?|tosses?", Emotes.THROW, 20);
        r("smiles?|grins?|beams?|lights up|perks up|happy|brightens", Emotes.HAPPY, 26);
        r("leans?|rests? (her|my) (head|chin)|snuggles?|nuzzl|cuddles? (up|closer)|scoots? closer|melts?|clings?|grabs? your (arm|hand|sleeve)|holds? your (hand|arm)|bumps? your|whispers?|presses (her|my) ear|hugs? your arm|laces (her|my) fingers|squeezes? your hand", Emotes.LEAN, 40);
        r("turns away|looks away|hides behind you|steps back", Emotes.SHY, 30);
        r("runs|skips|rushes|hurries|walks|steps", Emotes.HAPPY, 20);
        // the rest: hands-on things, closeness, little sounds
        r("kiss|smooch|mwah|peck|nibbles", Emotes.KISS, 30, 1);
        r("hugs?|wraps (her|both|an) arms?|holds you|holding you|catches you|squeezes", Emotes.HUG, 34);
        r("arms? around your|grabs? you|grabs? your face|cups your face|holds your (face|sides|hands)|holding your hands|takes your hands|grips your|guides your|pulls you|climbs (into|on)|settles on your lap|crawls into|squishes her cheek|rests her (cheek|hands)|stays very close|stands in front of you|shuffles closer|follows you|finds your hand|hides in your arms|hooks her pinky|swings your hand|holds on|holds the back of your shirt|pulls a blanket|pulls the (blanket|covers)|nudges|kicks your foot|paws at|squirms|cold hands on your face|hides her cold hands|checks your forehead|feels your forehead", Emotes.LEAN, 40);
        r("strokes your hair|plays with your hair|pats? (your|its|the)|pets? |gentle pats|kneads|rubs your back|fusses|cleans your|brushes (dirt|it)|places a flower crown", Emotes.HEADPAT, 30);
        r("feeds you|pops a sweet|tips a|holds it (up|over|to)|holds up|holds the|places|sets (down|up)|puts (it|on|some)|carries|dumps|stocks|hangs up|labels|sticks|pulls (pies|them|her hair)|takes (off|the|a mental)|spreads out|lights|opens (her|mouth|arms)|closes her umbrella|shoves|panics", Emotes.OFFER, 30);
        r("catches a|trails her hand|plays with the bubbles|splash|draws|paints|plants|picks|digs|organizing|sweeping|rummages|stacks|shuffles a|roasts|toasts|mashes|snip|sizzle|bubble|clang|taste|slurps|takes a bite|smells|sneaks a taste", Emotes.WRITE, 36);
        r("changes|slips into|comes out in|towel on|bundles up|puts on|tries (a new|it)|ties, twists|tightens|rolls up her sleeves|floats|glows", Emotes.SPIN, 24);
        r("cross(es)? arms|narrows eyes|scoffs|smirks|raises an eyebrow|grumbles|mumbles|puffs cheeks|makes a face|rage quits|storms off|hisses", Emotes.CROSS_ARMS, 36);
        r("fixes (her |my )?hair|tucks one|shakes (her|sand)|hair blowing|pulls her hair", Emotes.HAIR_TWIRL, 36);
        r("high kick|kicks (one|her|off)|pom-poms|peace sign|shakes her pom", Emotes.CHEER, 30);
        r("knock knock|ba dum|boom|smack|hint hint|text", Emotes.POINT, 24);
        r("taps|shields her eyes|looks (at the sky|out|behind|down|up)|squints|keeps watch|on patrol|holds the torch", Emotes.LOOK_AROUND, 34);
        r("lies (back|down|on)|sleepy|dozing|closes (her )?eyes|calmer|quiet|soft|small voice|out of breath|pants|rubs her eyes|daydreams", Emotes.SIGH, 36);
        r("achoo|cough|chokes|gets hit", Emotes.GASP, 24);
        r("heart eyes|bright red|pink to the ears|cheeks pink|bites her lip|touches her lips|puts on lip gloss|biggest eyes", Emotes.SHY, 34, 1);
        r("eyes watery|eyes shining", Emotes.CRY, 30);
        r("shakes you|pushes your shoulder|hits you with", Emotes.POKE, 20);
        r("rings her|her tiara|clutches", Emotes.POSE, 30);
        r("swings|practices a little swing", Emotes.THROW, 20);
        r("stands on her tiptoes|scurries|slides off|appears|tells her everything", Emotes.BOUNCE, 24);
        r("avoids|looks away", Emotes.SHY, 30);
    }

    private ActionAnims() {
    }

    /** The emote for one action's text (without the asterisks); a gentle head tilt if nothing fits. */
    public static Act of(String action) {
        String a = action.toLowerCase(Locale.ROOT);
        for (Rule rule : RULES) if (rule.p().matcher(a).find()) return new Act(rule.emote(), rule.ticks(), rule.face());
        return new Act(Emotes.TILT, 24, 0);
    }
}
