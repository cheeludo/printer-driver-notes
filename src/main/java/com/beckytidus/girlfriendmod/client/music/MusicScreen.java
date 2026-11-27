package com.beckytidus.girlfriendmod.client.music;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.List;

/** The jukebox: your songs from config/girlfriend-mod/music, play / stop / skip / shuffle. */
@Environment(EnvType.CLIENT)
public class MusicScreen extends Screen {
    private static final int W = 300, H = 210, PINK = 0xFFF5A9F2, TEXT = 0xFFF3E8F5, MUTED = 0xFFB8A9BE;
    private final BlockPos at;
    private int left, top, page;
    private List<Path> songs = List.of();
    private boolean copied;

    public MusicScreen(BlockPos at) {
        super(Component.literal("Jukebox"));
        this.at = at;
    }

    @Override
    protected void init() {
        // top-right corner, no blur: the room and the chat stay in view
        left = width - W - 6;
        top = 6;
        songs = MusicPlayer.songs();
        int rows = 8, perPage = rows;
        int pages = Math.max(1, (songs.size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < perPage; i++) {
            int n = page * perPage + i;
            if (n >= songs.size()) break;
            String t = MusicPlayer.title(songs.get(n));
            boolean now = MusicPlayer.isPlaying() && t.equals(MusicPlayer.nowPlaying());
            addRenderableWidget(Button.builder(Component.literal((now ? "♪ " : "") + font.plainSubstrByWidth(t, W - 40)), b -> {
                MusicPlayer.play(at, n);
                rebuildWidgets();
            }).bounds(left + 10, top + 34 + i * 16, W - 20, 15).build());
        }
        int y = top + H - 48;
        Button prev = addRenderableWidget(Button.builder(Component.literal("<"), b -> { page--; rebuildWidgets(); }).bounds(left + 10, y, 20, 16).build());
        prev.active = page > 0;
        Button nextPage = addRenderableWidget(Button.builder(Component.literal(">"), b -> { page++; rebuildWidgets(); }).bounds(left + 34, y, 20, 16).build());
        nextPage.active = page < pages - 1;
        y = top + H - 26;
        addRenderableWidget(Button.builder(Component.literal("⏮"), b -> { MusicPlayer.previous(); rebuildWidgets(); }).bounds(left + 10, y, 26, 18).build());
        addRenderableWidget(Button.builder(Component.literal(MusicPlayer.isPlaying() ? "⏹ Stop" : "▶ Play"), b -> {
            if (MusicPlayer.isPlaying()) MusicPlayer.stop();
            else MusicPlayer.play(at, 0);
            rebuildWidgets();
        }).bounds(left + 38, y, 56, 18).build());
        addRenderableWidget(Button.builder(Component.literal("⏭"), b -> { MusicPlayer.next(); rebuildWidgets(); }).bounds(left + 96, y, 26, 18).build());
        addRenderableWidget(Button.builder(Component.literal(MusicPlayer.shuffle ? "Shuffle: on" : "Shuffle: off"), b -> {
            MusicPlayer.shuffle = !MusicPlayer.shuffle;
            rebuildWidgets();
        }).bounds(left + 124, y, 74, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Folder"), b -> {
            // copy the music folder's path, to paste into your file explorer
            minecraft.keyboardHandler.setClipboard(MusicPlayer.folder().toAbsolutePath().toString());
            copied = true;
        }).bounds(left + 200, y, 46, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(left + 248, y, 42, 18).build());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(left - 1, top - 1, left + W + 1, top + H + 1, 0xFFB07CC0);
        g.fill(left, top, left + W, top + H, 0xE8181420);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.text(font, "♪ Our Jukebox", left + 10, top + 8, PINK, true);
        String now = copied ? "Folder path copied! Paste it in your file explorer~" : MusicPlayer.isPlaying() ? "Now playing: " + MusicPlayer.nowPlaying() : "Pick a song~";
        g.text(font, font.plainSubstrByWidth(now, W - 20), left + 10, top + 20, TEXT, false);
        if (songs.isEmpty()) {
            g.text(font, "No songs yet! Put MP3, OGG or WAV files in:", left + 10, top + 40, MUTED, false);
            g.text(font, "config/girlfriend-mod/music", left + 10, top + 52, PINK, false);
            g.text(font, "then open the jukebox again (\"Folder\" copies its path).", left + 10, top + 64, MUTED, false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
