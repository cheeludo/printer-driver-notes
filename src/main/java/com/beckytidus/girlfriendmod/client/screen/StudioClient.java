package com.beckytidus.girlfriendmod.client.screen;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.content.StudioImport;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.StudioImportPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/** The in-game side of the Cuddle Animation Studio: paste an export, open the studio page, remove a scene. */
@Environment(EnvType.CLIENT)
public final class StudioClient {
    private StudioClient() {
    }

    /** Splits text into packet-sized pieces without cutting a surrogate pair in half. */
    public static List<String> chunks(String text) {
        List<String> out = new ArrayList<>();
        int i = 0;
        while (i < text.length()) {
            int end = Math.min(text.length(), i + StudioImportPayload.CHUNK);
            if (end < text.length() && Character.isHighSurrogate(text.charAt(end - 1))) end--;
            out.add(text.substring(i, end));
            i = end;
        }
        return out;
    }

    /** Problem to show, or null once the export was sent (the server answers in chat and plays it). */
    public static String checkClipboard(String text) {
        if (text == null || text.isBlank()) return "Your clipboard is empty. In the studio, press \"Export to game\" first.";
        String t = text.trim();
        if (!t.startsWith("{") || !t.contains(StudioImport.FORMAT)) return "That isn't a studio export. In the studio, press \"Export to game\", then try again.";
        if (t.length() > StudioImport.MAX_CHARS) return "That export is too big to send.";
        return null;
    }

    public static String importClipboard(GirlFriendEntity gf) {
        String text = Minecraft.getInstance().keyboardHandler.getClipboard();
        String problem = checkClipboard(text);
        if (problem != null) return problem;
        List<String> parts = chunks(text.trim());
        for (int i = 0; i < parts.size(); i++) ClientPlayNetworking.send(new StudioImportPayload(gf.getId(), i, parts.size(), parts.get(i)));
        return null;
    }

    public static void remove(GirlFriendEntity gf, String id) {
        ClientPlayNetworking.send(new StudioImportPayload(gf.getId(), -1, 0, id));
    }

    /** Where the studio page is copied to, next to the scene files. */
    public static Path studioFile() {
        return FabricLoader.getInstance().getConfigDir().resolve(GirlfriendMod.MOD_ID).resolve("studio").resolve("Cuddle Animation Studio.html");
    }

    /** Copies the studio page out of the mod and opens it in the browser. Returns a problem or null. */
    public static String openStudio() {
        Path file = studioFile();
        try (InputStream in = StudioClient.class.getResourceAsStream("/girlfriend-studio.html")) {
            if (in == null) return "The studio page is missing from this build.";
            Files.createDirectories(file.getParent());
            Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            return "Couldn't copy the studio page: " + e.getMessage();
        }
        try {
            openInBrowser(file);
        } catch (Exception e) {
            Minecraft.getInstance().keyboardHandler.setClipboard(file.toAbsolutePath().toString());
            return "Couldn't open the browser. The file's path is on your clipboard.";
        }
        return null;
    }

    /** Opens a file with the system's default app (the browser for .html), like Minecraft does for links. */
    private static void openInBrowser(Path file) throws java.io.IOException {
        String path = file.toAbsolutePath().toString();
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        String[] cmd = os.contains("win") ? new String[]{"rundll32", "url.dll,FileProtocolHandler", path}
            : os.contains("mac") ? new String[]{"open", path}
            : new String[]{"xdg-open", path};
        new ProcessBuilder(cmd).start();
    }
}
