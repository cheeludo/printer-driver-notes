package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.client.clothes.ClothesTextures;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.phone.PhonePayloads;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** A little video-call window in the corner: her at home, doing whatever she's doing, talking to you. */
@Environment(EnvType.CLIENT)
public final class VideoCallHud {
    public static boolean active;
    private static String activity = "home", skin = "", clothes = "", name = "Her";
    private static int ticks, lineTicks;
    private static String line = "";
    /** The live picture of her room (VideoCam.W x VideoCam.H), or null; and whether she's sitting in it. */
    private static int[] frame;
    private static boolean sitting;

    public static void frame(String data, boolean sit) {
        frame = com.beckytidus.girlfriendmod.phone.VideoCam.decode(data);
        sitting = sit;
    }

    private VideoCallHud() {
    }

    public static void start(String herName) {
        active = true;
        name = herName == null || herName.isEmpty() ? "Her" : herName;
        ticks = 0;
        lineTicks = 0;
        frame = null;
        line = "Hiii~! *waves at the camera* I missed your face!";
        ClientPlayNetworking.send(new PhonePayloads.Text("__video__"));
        toChat(Minecraft.getInstance());
    }

    public static void hangUp() {
        if (!active) return;
        active = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), 0.6f, 0.7f);
    }

    public static void update(String act, String sk, String cl) {
        activity = act;
        skin = sk;
        clothes = cl;
    }

    public static void tick(Minecraft mc) {
        if (!active || mc.player == null || mc.level == null) return;
        ticks++;
        if (ticks % 60 == 0) ClientPlayNetworking.send(new PhonePayloads.Text("__video__"));
        for (GirlFriendEntity g : mc.level.getEntitiesOfClass(GirlFriendEntity.class, mc.player.getBoundingBox().inflate(12))) {
            if (g.isOwnedBy(mc.player)) {
                mc.player.sendSystemMessage(net.minecraft.network.chat.Component.literal("" + name + ": I'm right here, silly~ *hangs up and hugs you*").withColor(0xFF9FD0));
                hangUp();
                return;
            }
        }
        if (++lineTicks >= 140) {
            lineTicks = 0;
            line = pick(lines());
            toChat(mc);
        }
    }

    /** Each thing she says on the call also goes in chat, so nothing gets lost. */
    private static void toChat(Minecraft mc) {
        if (mc.player != null) mc.player.sendSystemMessage(net.minecraft.network.chat.Component.literal("[Call] " + name + ": " + com.beckytidus.girlfriendmod.util.GirlfriendText.clean(line)).withColor(0xFF9FD0));
    }

    private static String[] lines() {
        return switch (activity) {
            case "tv" -> new String[]{"*points the camera at the TV* Look, the blueberry puppy!", "It's so cute... come watch with me?", "*munches popcorn* I saved you some~"};
            case "cook" -> new String[]{"*stirs a pot* Dinner's almost ready~", "Taste test! *nom* ...mmm, perfect.", "Don't be late, it'll get cold!"};
            case "farm" -> new String[]{"*holds up a carrot* Look how big this one is!", "The crops are growing so fast~", "I'm all muddy, hehe. Worth it."};
            case "tidy" -> new String[]{"*sweeping* Who leaves socks on the floor? ...you.", "The house is sparkly clean for you~", "*organizing chests* So satisfying."};
            case "animals" -> new String[]{"*holds the phone up to a sheep* Say hi! ...it said baa.", "The cows miss you. I miss you more.", "Look, babies! *squeals*"};
            case "protect" -> new String[]{"*on patrol* All clear here, captain~", "Nothing's getting into our house!", "*looks around* I heard a zombie... it's gone now."};
            case "sleepy" -> new String[]{"*yawns* It's late... are you coming to bed?", "*sleepy smile* I'll wait up for you.", "Mmm... talk to me until I fall asleep?"};
            case "upset" -> new String[]{"...hmph.", "*looks away from the camera*", "You know what you did."};
            case "busy" -> new String[]{"I'm a little busy~ one sec!", "*giggles* Hold on!"};
            case "out" -> new String[]{"I'm out with you, silly~ turn around!", "*waves*"};
            default -> new String[]{"*lies on the couch* Just thinking about you~", "What are you doing right now? Show me!", "*blows a kiss at the camera* ♥", "Come home soon, okay?"};
        };
    }

    private static String pick(String[] a) {
        return a[(int) (Math.random() * a.length)];
    }

    private static int background() {
        return switch (activity) {
            case "tv" -> 0xFF26314F;
            case "cook" -> 0xFF6B4A33;
            case "farm", "animals", "out" -> 0xFF5D8F4E;
            case "sleepy" -> 0xFF1C1F3A;
            case "upset" -> 0xFF4A4550;
            default -> 0xFFE7B6C9;
        };
    }

    public static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        int sw = mc.getWindow().getGuiScaledWidth();
        java.util.List<String> wrapped = com.beckytidus.girlfriendmod.client.screen.ScreenTextAccess.wrap(mc.font, com.beckytidus.girlfriendmod.util.GirlfriendText.clean(line), 104);
        int capH = 14 + 9 * Math.max(1, wrapped.size());
        int w = 112, h = 114 + capH, x = sw - w - 8, y = 8;
        graphics.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0xFF1A1418);
        graphics.fill(x, y, x + w, y + h - capH, background());
        int[] live = frame;
        int camW = com.beckytidus.girlfriendmod.phone.VideoCam.W, camH = com.beckytidus.girlfriendmod.phone.VideoCam.H;
        if (live != null && live.length == camW * camH) {
            // the real room she's in, two screen pixels per camera pixel
            int ox = x + (w - camW * 2) / 2, oy = y + 8;
            for (int py = 0; py < camH; py++) {
                int row = py * camW;
                for (int px = 0; px < camW; px++) graphics.fill(ox + px * 2, oy + py * 2, ox + px * 2 + 2, oy + py * 2 + 2, 0xFF000000 | live[row + px]);
            }
        } else switch (activity) { // no live picture: a few props so it feels like a room
            case "tv" -> graphics.fill(x + 6, y + 10, x + 30, y + 26, 0xFF8FC4FF);
            case "cook" -> graphics.fill(x + w - 28, y + 70, x + w - 4, y + h - capH, 0xFF2A2A2E);
            case "farm", "animals", "out" -> graphics.fill(x, y, x + w, y + 30, 0xFF9ED7FF);
            case "sleepy" -> graphics.text(mc.font, "☾", x + w - 16, y + 8, 0xFFFFF2A8, false);
            default -> graphics.fill(x + w - 26, y + 16, x + w - 8, y + 34, 0xFFFFF6E0);
        }
        Identifier skinId = Identifier.tryParse(skin);
        if (skinId != null && !skin.isEmpty()) {
            int face = 0;
            boolean blink = (ticks % 70) < 4 || activity.equals("sleepy") && (ticks % 40) < 20;
            if (blink) face |= ClothesTextures.EYES_CLOSED;
            if (activity.equals("tv") || activity.equals("home")) face |= ClothesTextures.BLUSH;
            Identifier tex = ClothesTextures.clothed(skinId, clothes, face);
            boolean liveView = live != null;
            int s = liveView ? 2 : 3, bob = (int) Math.round(Math.sin(ticks / 12.0) * 1.5);
            int mx = x + w / 2 - 8 * s, my = y + (liveView ? (sitting ? 36 : 22) : 12) + bob;
            int[][] front = {
                {8, 8, 8, 8, 4, 0}, {40, 8, 8, 8, 4, 0}, {20, 20, 8, 12, 4, 8}, {20, 36, 8, 12, 4, 8},
                {44, 20, 3, 12, 1, 8}, {44, 36, 3, 12, 1, 8}, {36, 52, 3, 12, 12, 8}, {52, 52, 3, 12, 12, 8},
                {4, 20, 4, 12, 4, 20}, {4, 36, 4, 12, 4, 20}, {20, 52, 4, 12, 8, 20}, {4, 52, 4, 12, 8, 20},
            };
            int bottom = y + h - capH;
            if (liveView && sitting) bottom = Math.min(bottom, my + 20 * s); // sitting: the couch hides her legs
            for (int[] f : front) {
                int x0 = mx + f[4] * s, y0 = my + f[5] * s;
                int hh = Math.min(f[3] * s, bottom - y0);
                if (hh <= 0) continue;
                float v1 = (f[1] + (float) hh / s) / 64f;
                graphics.blit(tex, x0, y0, x0 + f[2] * s, y0 + hh, f[0] / 64f, (f[0] + f[2]) / 64f, f[1] / 64f, v1);
            }
        }
        graphics.fill(x, y + h - capH, x + w, y + h, 0xFF201820);
        int secs = ticks / 20;
        graphics.text(mc.font, "● " + name + "  " + secs / 60 + ":" + String.format("%02d", secs % 60), x + 4, y + h - capH + 2, 0xFFFF6B8A, false);
        int ly = y + h - capH + 13;
        for (String l : wrapped) {
            graphics.text(mc.font, l, x + 4, ly, 0xFFF3E8F5, false);
            ly += 9;
        }
    }
}
