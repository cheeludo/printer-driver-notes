package com.beckytidus.girlfriendmod.client.ride;

import com.beckytidus.girlfriendmod.client.furniture.Quads;
import com.beckytidus.girlfriendmod.ride.Cabin;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws a {@link Cabin} around you while you ride: grouped by texture so a whole cabin is a handful of draw calls,
 * glowing parts at full brightness, glass see-through, the mood lights drifting through their colours and the stars
 * twinkling. The walls between an outside camera and the cabin are left out.
 */
@Environment(EnvType.CLIENT)
public final class CabinRenderer {
    private static final int GLOW = 0xF000F0;
    /** For tests: cabins drawn, and the parts in the last one. */
    public static volatile long drawn;
    public static volatile int lastParts, lastHidden;

    private CabinRenderer() {
    }

    private record Group(Identifier tex, int mode, List<Cabin.Part> parts) {
    }

    private static final Map<Cabin, List<Group>> GROUPS = new IdentityHashMap<>();

    private static Identifier texture(String name) {
        if (name.startsWith("mod:")) return Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/block/" + name.substring(4) + ".png");
        return Identifier.withDefaultNamespace("textures/block/" + name + ".png");
    }

    private static List<Group> groups(Cabin cabin) {
        return GROUPS.computeIfAbsent(cabin, cb -> {
            Map<String, Group> m = new HashMap<>();
            for (Cabin.Part p : cb.parts) {
                int mode = p.mode() == Cabin.SUNROOF ? Cabin.GLASS : p.mode();
                m.computeIfAbsent(p.tex() + "#" + mode, k -> new Group(texture(p.tex()), mode, new ArrayList<>())).parts().add(p);
            }
            List<Group> out = new ArrayList<>(m.values());
            out.sort((a, b) -> Integer.compare(a.mode == Cabin.GLASS ? 1 : 0, b.mode == Cabin.GLASS ? 1 : 0)); // glass last
            return out;
        });
    }

    /** Should the cabin be drawn instead of the outside, for this vehicle? (You're in it, looking from your seat or in a scene.) */
    public static boolean riding(Entity vehicle) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.getVehicle() != vehicle) return false;
        if (forceCabin) return true;
        if (com.beckytidus.girlfriendmod.client.extra.ShotCamera.active) return false; // (a picture from outside: the outside)
        // the jet and the train: always (you're inside them); the limo: from your seat, or during its night
        if (!(vehicle instanceof com.beckytidus.girlfriendmod.entity.CarEntity)) return true;
        return mc.options.getCameraType().isFirstPerson() || com.beckytidus.girlfriendmod.client.interaction.InteractionClient.current(mc) != null;
    }

    /** For pictures: draw the cabin even in third person. */
    public static boolean forceCabin;

    /** The walls to leave out: the camera's position in the vehicle's own space. */
    public static int hidden(Cabin cabin, Vec3 cam, double vx, double vy, double vz, float yaw) {
        if (cam == null) return 0;
        double dx = cam.x - vx, dy = cam.y - vy, dz = cam.z - vz;
        double r = Math.toRadians(yaw);
        double lx = dx * Math.cos(r) + dz * Math.sin(r), lz = -dx * Math.sin(r) + dz * Math.cos(r);
        return cabin.hidden(lx, dy, lz);
    }

    /** Interior lighting: never darker than a softly lit room. */
    public static int interiorLight(int light) {
        int block = (light >> 4) & 0xF, sky = (light >> 20) & 0xF;
        return (sky << 20) | (Math.max(block, 11) << 4);
    }

    /** Draws it. The pose is already turned to face the vehicle's way (+z forward). */
    public static void draw(Cabin cabin, PoseStack pose, SubmitNodeCollector c, int light, float time, int hidden, boolean sunroofOpen) {
        drawn++;
        lastHidden = hidden;
        int inLight = interiorLight(light);
        int count = 0;
        for (Group g : groups(cabin)) {
            List<Cabin.Part> show = new ArrayList<>();
            for (Cabin.Part p : g.parts) if (Cabin.shown(p, hidden, sunroofOpen)) show.add(p);
            if (show.isEmpty()) continue;
            count += show.size();
            var type = g.mode == Cabin.GLASS ? RenderTypes.entityTranslucent(g.tex) : RenderTypes.entityCutout(g.tex);
            c.submitCustomGeometry(pose, type, (pp, vc) -> {
                for (Cabin.Part p : show) {
                    int color = p.color(), l = inLight;
                    switch (g.mode) {
                        case Cabin.GLOW -> l = GLOW;
                        case Cabin.MOOD -> {
                            color = Cabin.moodColor(time, p.color());
                            l = GLOW;
                        }
                        case Cabin.STAR -> {
                            int v = 150 + (int) (105 * (0.5 + 0.5 * Math.sin(time * 0.09 + p.color() * 1.7)));
                            color = 0xFF000000 | (v << 16) | (v << 8) | Math.min(255, v + 20);
                            l = GLOW;
                        }
                        default -> {
                        }
                    }
                    Quads.box(pp, vc, p.x0(), p.y0(), p.z0(), p.x1(), p.y1(), p.z1(), color, l);
                }
            });
        }
        lastParts = count;
    }
}
