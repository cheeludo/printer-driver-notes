package com.beckytidus.girlfriendmod.content;

import com.beckytidus.girlfriendmod.anim.Bone;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * An extra shape attached to a bone, from parts/*.json. Cubes use Minecraft's own model
 * coordinates (pixels; +x = her left, +y = DOWN, +z = BACK, like Blockbench "Modded Entity")
 * and take their texture from the character's skin (64x64 layout).
 */
public final class BodyPart {
    public enum Target { GIRLFRIEND, PLAYER, BOTH }

    public final String id;
    public final Target appliesTo;
    public final Bone bone;
    public final float[] pivot;
    public final float[] rotation;
    public final List<Cube> cubes;
    public final boolean defaultVisible;
    /** Optional per-girlfriend slider that scales this part ("bust"). */
    public final String sizeSetting;
    /** Scale at slider 0 and slider 1, per axis, when sizeSetting is set. */
    public final float[] scaleAtMin;
    public final float[] scaleAtMax;

    public record Cube(float[] origin, float[] size, int u, int v, float inflate, boolean mirror) {
    }

    /** A smooth ellipsoid. Its texture is the skin rectangle at uv/uv_size, projected from the front (or back with flip_x). */
    public record Sphere(float[] center, float[] radius, float u, float v, float uw, float vh, boolean flipX, int segments) {
    }

    public final List<Sphere> spheres;
    /** Flattens and spreads to the sides when she presses close to someone (love meter / bust_squish stages). */
    public final boolean squish;

    private BodyPart(String id, JsonObject j) {
        this.id = id;
        String target = j.has("applies_to") ? j.get("applies_to").getAsString().toLowerCase(Locale.ROOT) : "girlfriend";
        this.appliesTo = switch (target) {
            case "player", "you" -> Target.PLAYER;
            case "both", "everyone" -> Target.BOTH;
            default -> Target.GIRLFRIEND;
        };
        Bone b = Bone.parse(j.has("bone") ? j.get("bone").getAsString() : "body");
        if (b == null || b == Bone.ROOT) throw new IllegalArgumentException("\"bone\" must be head, body, right_arm, left_arm, right_leg or left_leg");
        this.bone = b;
        this.pivot = j.has("pivot") ? vec(j.get("pivot")) : new float[3];
        this.rotation = j.has("rotation") ? vec(j.get("rotation")) : new float[3];
        List<Cube> list = new ArrayList<>();
        if (j.has("cubes")) {
            for (JsonElement el : j.getAsJsonArray("cubes")) {
                JsonObject c = el.getAsJsonObject();
                float[] uv = c.has("uv") ? vec2(c.get("uv")) : new float[2];
                list.add(new Cube(vec(c.get("origin")), vec(c.get("size")), (int) uv[0], (int) uv[1],
                    c.has("inflate") ? c.get("inflate").getAsFloat() : 0f, c.has("mirror") && c.get("mirror").getAsBoolean()));
            }
        }
        this.cubes = List.copyOf(list);
        List<Sphere> sph = new ArrayList<>();
        if (j.has("spheres")) {
            for (JsonElement el : j.getAsJsonArray("spheres")) {
                JsonObject c = el.getAsJsonObject();
                float[] uv = c.has("uv") ? vec2(c.get("uv")) : new float[]{20, 20};
                float[] uvs = c.has("uv_size") ? vec2(c.get("uv_size")) : new float[]{4, 4};
                sph.add(new Sphere(vec(c.get("center")), vec(c.get("radius")), uv[0], uv[1], uvs[0], uvs[1],
                    c.has("flip_x") && c.get("flip_x").getAsBoolean(), Math.clamp(c.has("segments") ? c.get("segments").getAsInt() : 12, 4, 32)));
            }
        }
        this.spheres = List.copyOf(sph);
        this.squish = j.has("squish") && j.get("squish").getAsBoolean();
        if (cubes.isEmpty() && spheres.isEmpty()) throw new IllegalArgumentException("needs at least one cube or sphere");
        this.defaultVisible = !j.has("default_visible") || j.get("default_visible").getAsBoolean();
        this.sizeSetting = j.has("size_setting") ? j.get("size_setting").getAsString() : null;
        this.scaleAtMin = j.has("scale_at_min") ? vec(j.get("scale_at_min")) : new float[]{1, 1, 0};
        this.scaleAtMax = j.has("scale_at_max") ? vec(j.get("scale_at_max")) : new float[]{1, 1, 1};
    }

    public static BodyPart parse(String id, JsonObject json) {
        return new BodyPart(id, json);
    }

    public boolean appliesToGirlfriend() {
        return appliesTo != Target.PLAYER;
    }

    public boolean appliesToPlayer() {
        return appliesTo != Target.GIRLFRIEND;
    }

    private static float[] vec(JsonElement el) {
        JsonArray a = el.getAsJsonArray();
        if (a.size() != 3) throw new IllegalArgumentException("expected [x, y, z], got " + a);
        return new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()};
    }

    private static float[] vec2(JsonElement el) {
        JsonArray a = el.getAsJsonArray();
        if (a.size() != 2) throw new IllegalArgumentException("uv needs [u, v], got " + a);
        return new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat()};
    }
}
