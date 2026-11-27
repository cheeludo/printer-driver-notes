package com.beckytidus.girlfriendmod.client.phone;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Your phone's message history and camera roll (saved on your computer). */
@Environment(EnvType.CLIENT)
public final class PhoneData {
    public static final class Entry {
        public String from;
        public String text;
        public boolean mine;
        public String skin = "";
        public String clothes = "";
        public long time;
        /** A real selfie: file name in screenshots/girlfriend ("" = none). */
        public String photo = "";

        public boolean isPhoto() {
            return (skin != null && !skin.isEmpty()) || (photo != null && !photo.isEmpty());
        }
    }

    private static List<Entry> entries;

    /** Social feed posts (hers and her friends'). */
    public static final class Post {
        public String poster;
        public String caption;
        public String skin = "";
        public String clothes = "";
        public int likes;
        public boolean liked;
        public long time;
    }

    private static List<Post> posts;

    private static Path feedFile() {
        return FabricLoader.getInstance().getConfigDir().resolve(GirlfriendMod.MOD_ID).resolve("feed.json");
    }

    public static List<Post> posts() {
        if (posts == null) {
            posts = new ArrayList<>();
            try {
                if (Files.isRegularFile(feedFile())) {
                    List<Post> loaded = new Gson().fromJson(Files.readString(feedFile(), StandardCharsets.UTF_8), new TypeToken<List<Post>>() {
                    }.getType());
                    if (loaded != null) posts.addAll(loaded);
                }
            } catch (Exception e) {
                GirlfriendMod.LOGGER.warn("[girlfriend phone] could not read feed", e);
            }
        }
        return posts;
    }

    public static void addPost(String poster, String caption, String skin, String clothes) {
        Post p = new Post();
        p.poster = poster;
        p.caption = com.beckytidus.girlfriendmod.util.GirlfriendText.clean(caption);
        p.skin = skin == null ? "" : skin;
        p.clothes = clothes == null ? "" : clothes;
        p.likes = 3 + (int) (Math.random() * 40);
        p.time = System.currentTimeMillis();
        posts().add(p);
        while (posts.size() > 60) posts.remove(0);
        saveFeed();
    }

    public static void saveFeed() {
        try {
            Files.createDirectories(feedFile().getParent());
            Files.writeString(feedFile(), new Gson().toJson(posts()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[girlfriend phone] could not save feed", e);
        }
    }
    /** Latest calendar info from her: "met=...;bday=...;engaged=...;date=...;name=...". */
    public static String calendar = "";
    public static boolean waiting;
    public static long waitingSince;
    public static int unread;

    private PhoneData() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve(GirlfriendMod.MOD_ID).resolve("phone.json");
    }

    public static List<Entry> entries() {
        if (entries == null) {
            entries = new ArrayList<>();
            try {
                if (Files.isRegularFile(file())) {
                    List<Entry> loaded = new Gson().fromJson(Files.readString(file(), StandardCharsets.UTF_8), new TypeToken<List<Entry>>() {
                    }.getType());
                    if (loaded != null) entries.addAll(loaded);
                }
            } catch (Exception e) {
                GirlfriendMod.LOGGER.warn("[girlfriend phone] could not read history", e);
            }
        }
        return entries;
    }

    public static void add(String from, String text, boolean mine, String skin, String clothes) {
        Entry e = new Entry();
        e.from = from;
        e.text = com.beckytidus.girlfriendmod.util.GirlfriendText.clean(text);
        e.mine = mine;
        e.skin = skin == null ? "" : skin;
        e.clothes = clothes == null ? "" : clothes;
        e.time = System.currentTimeMillis();
        List<Entry> list = entries();
        list.add(e);
        while (list.size() > 300) list.remove(0);
        if (!mine) {
            waiting = false;
            unread++;
        }
        save();
    }

    /** A real selfie from her. */
    public static void addPhoto(String from, String text, String file) {
        add(from, text, false, "", "");
        List<Entry> list = entries();
        list.get(list.size() - 1).photo = file;
        save();
    }

    public static List<Entry> photos() {
        List<Entry> out = new ArrayList<>();
        for (Entry e : entries()) if (e.isPhoto()) out.add(e);
        return out;
    }

    private static void save() {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), new Gson().toJson(entries), StandardCharsets.UTF_8);
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[girlfriend phone] could not save history", e);
        }
    }
}
