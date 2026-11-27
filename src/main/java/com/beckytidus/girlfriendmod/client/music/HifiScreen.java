package com.beckytidus.girlfriendmod.client.music;

import com.beckytidus.girlfriendmod.block.HifiBlockEntity;
import com.beckytidus.girlfriendmod.block.HifiBlocks;
import com.beckytidus.girlfriendmod.network.HifiPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.List;

/**
 * The amp: your songs, play / stop / skip / shuffle, volume and bass, and the wiring (link the speakers around it,
 * or unplug them all). A small panel in the top-right corner, so the room and the chat stay in view.
 */
@Environment(EnvType.CLIENT)
public class HifiScreen extends Screen {
    private static final int W = 232, ROWS = 5, PINK = 0xFFF5A9F2, TEXT = 0xFFF3E8F5, MUTED = 0xFFB8A9BE, BG = 0xE8181420, EDGE = 0xFFB07CC0;
    private final BlockPos at;
    private int left, top, h, page;
    private List<Path> songs = List.of();
    private int volume = 80, bass = 60;
    private long lastSent;

    public HifiScreen(BlockPos at) {
        super(Component.literal("Hi-Fi"));
        this.at = at;
    }

    private HifiBlockEntity be() {
        return minecraft == null ? null : HifiBlockEntity.at(minecraft.level, at);
    }

    @Override
    protected void init() {
        HifiBlockEntity be = be();
        if (be != null) {
            volume = be.volume;
            bass = be.bass;
        }
        h = 126 + ROWS * 16;
        left = width - W - 6;
        top = 6;
        songs = MusicPlayer.songs();
        int pages = Math.max(1, (songs.size() + ROWS - 1) / ROWS);
        page = Math.min(page, pages - 1);
        int y = top + 40;
        for (int i = 0; i < ROWS; i++) {
            int n = page * ROWS + i;
            if (n >= songs.size()) break;
            String t = MusicPlayer.title(songs.get(n));
            boolean now = HifiPlayer.isPlaying() && at.equals(HifiPlayer.amp()) && t.equals(HifiPlayer.nowPlaying());
            addRenderableWidget(Button.builder(Component.literal((now ? "♪ " : "") + font.plainSubstrByWidth(t, W - 60)), b -> {
                HifiPlayer.play(at, n);
                rebuildWidgets();
            }).bounds(left + 8, y + i * 16, W - 16, 15).build());
        }
        y += ROWS * 16 + 2;
        Button prev = addRenderableWidget(Button.builder(Component.literal("‹"), b -> { page--; rebuildWidgets(); }).bounds(left + 8, y, 16, 14).build());
        prev.active = page > 0;
        Button nextPage = addRenderableWidget(Button.builder(Component.literal("›"), b -> { page++; rebuildWidgets(); }).bounds(left + 26, y, 16, 14).build());
        nextPage.active = page < pages - 1;
        y += 18;
        boolean mine = HifiPlayer.isPlaying() && at.equals(HifiPlayer.amp());
        addRenderableWidget(Button.builder(Component.literal("⏮"), b -> { HifiPlayer.previous(); rebuildWidgets(); }).bounds(left + 8, y, 24, 18).build()).active = mine;
        addRenderableWidget(Button.builder(Component.literal(mine ? "⏹ Stop" : "▶ Play"), b -> {
            if (mine) HifiPlayer.stop();
            else HifiPlayer.play(at, 0);
            rebuildWidgets();
        }).bounds(left + 34, y, 58, 18).build()).active = mine || !songs.isEmpty();
        addRenderableWidget(Button.builder(Component.literal("⏭"), b -> { HifiPlayer.next(); rebuildWidgets(); }).bounds(left + 94, y, 24, 18).build()).active = mine;
        addRenderableWidget(Button.builder(Component.literal(HifiPlayer.shuffle ? "Shuffle ✔" : "Shuffle"), b -> {
            HifiPlayer.shuffle = !HifiPlayer.shuffle;
            rebuildWidgets();
        }).bounds(left + 120, y, 60, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Folder"), b -> minecraft.keyboardHandler.setClipboard(MusicPlayer.folder().toAbsolutePath().toString()))
            .tooltip(Tooltip.create(Component.literal("Copies the music folder's path: put MP3 / OGG / WAV files there"))).bounds(left + 182, y, 42, 18).build());
        y += 22;
        addRenderableWidget(new Knob(left + 8, y, (W - 20) / 2, true));
        addRenderableWidget(new Knob(left + 12 + (W - 20) / 2, y, (W - 20) / 2, false));
        y += 22;
        addRenderableWidget(Button.builder(Component.literal("Link nearby"), b -> ClientPlayNetworking.send(new HifiPayload(at, "nearby", 0, 0)))
            .tooltip(Tooltip.create(Component.literal("Wires in the speakers, subwoofers and TVs within 16 blocks (up to 8)"))).bounds(left + 8, y, 78, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Unplug all"), b -> {
            if (HifiPlayer.isPlaying() && at.equals(HifiPlayer.amp())) HifiPlayer.stop();
            ClientPlayNetworking.send(new HifiPayload(at, "clear", 0, 0));
        }).bounds(left + 88, y, 70, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(left + W - 64, y, 56, 16).build());
    }

    /** The volume and bass knobs. */
    private final class Knob extends AbstractSliderButton {
        private final boolean vol;

        Knob(int x, int y, int w, boolean vol) {
            super(x, y, w, 18, Component.empty(), (vol ? volume : bass) / 100.0);
            this.vol = vol;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal((vol ? "Volume " : "Bass ") + Math.round(value * 100) + "%"));
        }

        @Override
        protected void applyValue() {
            int v = (int) Math.round(value * 100);
            if (vol) volume = v;
            else bass = v;
            if (HifiPlayer.isPlaying() && at.equals(HifiPlayer.amp())) HifiPlayer.retune(volume / 100f, bass / 100f);
            long now = System.currentTimeMillis();
            if (now - lastSent > 250) {
                lastSent = now;
                ClientPlayNetworking.send(new HifiPayload(at, "set", volume, bass));
            }
        }

        @Override
        public void onRelease(net.minecraft.client.input.MouseButtonEvent event) {
            super.onRelease(event);
            ClientPlayNetworking.send(new HifiPayload(at, "set", volume, bass));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (minecraft != null && minecraft.player != null && minecraft.player.distanceToSqr(at.getX() + 0.5, at.getY(), at.getZ() + 0.5) > 10 * 10) onClose();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        // no blur, no dimming: you still see the room
        g.fill(left - 1, top - 1, left + W + 1, top + h + 1, EDGE);
        g.fill(left, top, left + W, top + h, BG);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.text(font, "♪ Hi-Fi", left + 8, top + 6, PINK, true);
        g.text(font, wiring(), left + W - 8 - font.width(wiring()), top + 6, MUTED, false);
        boolean mine = HifiPlayer.isPlaying() && at.equals(HifiPlayer.amp());
        String now = mine ? HifiPlayer.nowPlaying() + "  " + time(HifiPlayer.seconds()) : songs.isEmpty() ? "No songs yet: tap Folder for the path" : "Pick a song~";
        g.text(font, font.plainSubstrByWidth(now, W - 16), left + 8, top + 18, TEXT, false);
        // the level meter
        int mx = left + 8, my = top + 30, mw = W - 16;
        g.fill(mx, my, mx + mw, my + 4, 0xFF2A2230);
        float lv = mine ? HifiPlayer.level() : 0;
        int fill = Math.round(mw * Math.min(1, lv * 1.3f));
        for (int x = 0; x < fill; x += 3) {
            float t = x / (float) mw;
            int col = t < 0.6f ? 0xFF8FE3A8 : t < 0.85f ? 0xFFF5D76E : 0xFFF58A8A;
            g.fill(mx + x, my, mx + Math.min(fill, x + 2), my + 4, col);
        }
    }

    private String wiring() {
        HifiBlockEntity be = be();
        if (be == null || minecraft == null || minecraft.level == null) return "";
        int sp = 0, sub = 0, tv = 0;
        for (BlockPos p : be.links) {
            var st = minecraft.level.getBlockState(p);
            if (st.getBlock() instanceof HifiBlocks.WallTv) tv++;
            else if (st.getBlock() instanceof HifiBlocks.Subwoofer) sub++;
            else if (st.getBlock() instanceof HifiBlocks.Output) sp++;
        }
        if (sp + sub + tv == 0) return "nothing wired";
        StringBuilder sb = new StringBuilder();
        if (sp > 0) sb.append(sp).append(sp == 1 ? " speaker" : " speakers");
        if (sub > 0) sb.append(sb.isEmpty() ? "" : " · ").append(sub).append(" sub");
        if (tv > 0) sb.append(sb.isEmpty() ? "" : " · ").append(tv).append(" TV");
        return sb.toString();
    }

    private static String time(float s) {
        int t = (int) s;
        return t / 60 + ":" + String.format("%02d", t % 60);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
