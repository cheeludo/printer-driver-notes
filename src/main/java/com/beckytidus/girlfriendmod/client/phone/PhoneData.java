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

    // ---------------------------------------------------------------- the theme you bought at Pixel Point

    private static String theme;
    private static final java.util.Set<String> OWNED = new java.util.LinkedHashSet<>();

    private static Path themeFile() {
        return FabricLoader.getInstance().getConfigDir().resolve(GirlfriendMod.MOD_ID).resolve("phone_theme.txt");
    }

    /** The theme in use; the file holds it on line 1 and the themes you own on line 2. */
    public static String theme() {
        if (theme == null) {
            theme = "Rose";
            OWNED.add("Rose");
            OWNED.add("Classic");
            try {
                if (Files.isRegularFile(themeFile())) {
                    List<String> l = Files.readAllLines(themeFile(), StandardCharsets.UTF_8);
                    if (!l.isEmpty() && !l.get(0).isBlank()) theme = l.get(0).strip();
                    if (l.size() > 1) for (String t : l.get(1).split(",")) if (!t.isBlank()) OWNED.add(t.strip());
                }
            } catch (Exception ignored) {
            }
            OWNED.add(theme);
        }
        return theme;
    }

    public static boolean ownsTheme(String name) {
        theme();
        return OWNED.contains(name);
    }

    /** Puts a theme on (and keeps it: bought themes stay yours). */
    public static void setTheme(String name) {
        theme();
        theme = name;
        OWNED.add(name);
        try {
            Files.createDirectories(themeFile().getParent());
            Files.writeString(themeFile(), name + "\n" + String.join(",", OWNED), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    /** The accent colour for the current theme. */
    public static int accent() {
        for (String[] t : com.beckytidus.girlfriendmod.shop.Shop.THEMES) if (t[0].equals(theme())) return 0xFF000000 | Integer.parseInt(t[1], 16);
        return 0xFFF5A9F2;
    }

    /** The phone's frame: a dark shade of the accent. */
    public static int frame() {
        int a = accent();
        int r = (a >> 16 & 255) / 5, g = (a >> 8 & 255) / 5, b = (a & 255) / 5;
        return 0xFF000000 | (r + 20) << 16 | (g + 16) << 8 | (b + 22);
    }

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
