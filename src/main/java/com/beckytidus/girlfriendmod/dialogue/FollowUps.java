package com.beckytidus.girlfriendmod.dialogue;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;

import java.util.Locale;

/** When she asked you something and you answer "yes" / "no", reply to THAT question instead of guessing. */
public final class FollowUps {
    private FollowUps() {
    }

    public static String answer(GirlFriendEntity gf, String question, boolean yes) {
        String q = question.toLowerCase(Locale.ROOT);
        if (has(q, "water", "drink")) {
            return yes ? gf.pick("Good! Hydrated and cute~", "That's my good baby. Keep it up!")
                : gf.pick("Then go drink some! I'll wait right here~ *taps foot*", "Nope, go get some water. Right now. I'm watching~");
        }
        if (has(q, "eat", "ate", "food", "snack", "hungry", "lunch", "dinner", "breakfast", "meal")) {
            return yes ? gf.pick("Yay! A fed you is a happy you.", "Good! I was worried for a second~")
                : gf.pick("Nope, that's not okay! Eat something, please?", "Then we're getting food. Right now. No arguing~");
        }
        if (has(q, "sleep", "tired", "sleepy", "bed", "rest", "nap")) {
            return yes ? gf.pick("Then let's go to bed~ Two beds side by side and I'll snuggle up next to you.", "Okay, bedtime! I'll be right there.")
                : gf.pick("Okay... but don't stay up too late, alright?", "Hmm, five more minutes of adventure then!");
        }
        if (has(q, "hug", "cuddle", "kiss", "hold", "hand")) {
            if (yes) gf.triggerEmote(Emotes.HUG, 30);
            return yes ? gf.pick("*wraps you up* Hehe~", "Yay! Come here~") : gf.pick("Aww... okay. Later then~", "Hmph. I'll ask again soon~ *pouts a tiny bit*");
        }
        if (has(q, "go ", "go?", "see", "visit", "adventure", "explore", "build", "watch", "picnic", "ocean", "house")) {
            return yes ? gf.pick("Yay! Lead the way~", "Eee! It's a date!") : gf.pick("That's okay, we can just stay here together.", "Maybe another time then~");
        }
        if (has(q, "love", "happy", "like me", "miss", "obvious")) {
            return yes ? gf.pick("Eee! *happy wiggle*", "Hehe, I knew it~") : gf.pick("Hmph! I'll just have to try harder then~", "Liar~ I can see you smiling.");
        }
        if (has(q, "okay", "alright", "you ok", "hurt", "feel")) {
            return yes ? gf.pick("Good. I worry about you, you know.", "Okay~ just checking on you.")
                : gf.pick("Hey... come here. Want to talk about it?", "Then let me take care of you for a bit, okay?");
        }
        return yes ? gf.pick("Hehe, I thought so~", "Yay!", "Good answer~") : gf.pick("Aww, okay~", "Hmm, fair enough!", "Okay, okay~ *giggles*");
    }

    private static boolean has(String q, String... words) {
        for (String w : words) if (q.contains(w)) return true;
        return false;
    }
}
