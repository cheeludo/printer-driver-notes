package com.beckytidus.girlfriendmod.network;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Server -> client: she just said something of this kind ("greeting", "giggle", "goodnight"...). If you've put voice
 * clips in config/girlfriend-mod/voice/&lt;kind&gt;/, one of them plays from her. The clips stay on your computer only.
 */
public record VoicePayload(int entity, String moment) implements CustomPacketPayload {
    public static final Type<VoicePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "voice"));
    public static final StreamCodec<RegistryFriendlyByteBuf, VoicePayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, VoicePayload::entity,
        ByteBufCodecs.stringUtf8(32), VoicePayload::moment,
        VoicePayload::new);

    @Override
    public Type<VoicePayload> type() {
        return TYPE;
    }

    /** The folders, in the order they're checked (first match wins). */
    public static final String[] MOMENTS = {"goodnight", "good_morning", "love_you", "miss_you", "kiss", "giggle", "hug", "greeting", "goodbye",
        "sad", "surprised", "excited", "flirty", "hmm", "yes", "talk"};
    private static final Pattern[] WHEN = {
        p("good ?night|night night|sweet dreams|sleep well|bedtime|go to sleep"),
        p("good morning|morning,|morning~|morning!|rise and shine|sleepyhead"),
        p("love you|i love|love u"),
        p("miss(ed)? you|come back soon|lonely"),
        p("\\*[^*]*(kiss|smooch|peck)[^*]*\\*|mwah"),
        p("\\*[^*]*(giggl|laugh)[^*]*\\*|hehe|haha|teehee"),
        p("\\*[^*]*(hug|cuddl|snuggl|nuzzl)[^*]*\\*"),
        p("^(hi|hey|hello|heyy+|welcome back|there you are|you're back)\\b"),
        p("\\b(bye|be safe|see you|take care)\\b"),
        p("\\*[^*]*(pout|sniff|sigh|cries|tear)[^*]*\\*|\\b(aww+|hmph|sad|sorry)\\b"),
        p("\\*[^*]*(gasp|squeal|jumps)[^*]*\\*|\\b(oh my gosh|eek|whoa|wow)\\b"),
        p("\\b(yay+|woohoo|yes!|let's go|so fun|best)\\b|!!"),
        p("good boy|handsome|cutie|\\bcute\\b|\\*[^*]*(wink|blush|bites her lip)[^*]*\\*"),
        p("\\bhmm+|\\*[^*]*(hums|thinks)[^*]*\\*"),
        p("^(okay|ok|sure|of course|mhm)\\b"),
        p(".")};

    private static Pattern p(String re) {
        return Pattern.compile(re, Pattern.CASE_INSENSITIVE);
    }

    /** What kind of line this is. */
    public static String moment(String line) {
        String l = line.toLowerCase(Locale.ROOT).strip();
        for (int i = 0; i < WHEN.length; i++) if (WHEN[i].matcher(l).find()) return MOMENTS[i];
        return "talk";
    }
}
