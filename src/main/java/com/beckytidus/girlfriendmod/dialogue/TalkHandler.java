package com.beckytidus.girlfriendmod.dialogue;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server side of the Talk screen. The client walks the conversation itself (it has the
 * same JSON); the server applies the effects of each reply and plays her emotes.
 */
public final class TalkHandler {
    private TalkHandler() {
    }

    public static void onStart(GirlFriendEntity gf, String conversationId) {
        Conversation c = GirlfriendContent.conversation(conversationId);
        if (c == null) return;
        playEmote(gf, c.nodes.get(c.start).emote);
    }

    /** argument = "conversation|node|optionIndex" */
    public static void onChoice(ServerPlayer player, GirlFriendEntity gf, String argument) {
        String[] parts = argument.split("\\|");
        if (parts.length != 3) return;
        Conversation c = GirlfriendContent.conversation(parts[0]);
        if (c == null || !c.availableAt(gf.getRelationshipTier())) return;
        Conversation.Node node = c.nodes.get(parts[1]);
        if (node == null) return;
        int index;
        try {
            index = Integer.parseInt(parts[2]);
        } catch (NumberFormatException e) {
            return;
        }
        if (index < 0 || index >= node.options.size()) return;
        Conversation.Option opt = node.options.get(index);
        gf.addAffection(opt.affection);
        gf.setMoodLevel(gf.getMoodLevel() + opt.mood);
        gf.addRelationship(opt.relationship);
        if (opt.affection > 0 || opt.relationship > 0) gf.spawnHeartParticles();
        if (opt.emote != null) {
            playEmote(gf, opt.emote);
        } else if (opt.next != null) {
            playEmote(gf, c.nodes.get(opt.next).emote);
        }
    }

    private static void playEmote(GirlFriendEntity gf, String name) {
        int emote = Emotes.byName(name);
        if (emote != Emotes.NONE && !gf.isInInteraction()) gf.triggerEmote(emote, 40);
    }
}
