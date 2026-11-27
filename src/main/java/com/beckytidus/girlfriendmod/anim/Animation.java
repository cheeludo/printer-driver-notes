package com.beckytidus.girlfriendmod.anim;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A keyframe animation loaded from JSON. Times are in ticks (20 ticks = 1 second).
 *
 * <pre>
 * {
 *   "length": 40, "loop": false, "loop_start": 0, "hold": true,
 *   "blend_in": 4, "blend_out": 6, "speed": 1.0, "root_pivot": [0, 0, 0],
 *   "bones": {
 *     "right_arm": {
 *       "additive": false,
 *       "rotation": { "0": [0, 0, 0], "8": { "value": [-80, -30, 0], "ease": "out_back" } },
 *       "position": { "0": [0, 0, 0] }
 *     }
 *   }
 * }
 * </pre>
 */
public final class Animation {
    public final String id;
    public final float length;
    public final boolean loop;
    public final float loopStart;
    public final boolean hold;
    public final float blendIn;
    public final float blendOut;
    public final float speed;
    public final float[] rootPivot;
    private final Track[] rotation = new Track[Bone.COUNT];
    private final Track[] position = new Track[Bone.COUNT];
    private final boolean[] additive = new boolean[Bone.COUNT];

    private Animation(String id, JsonObject json) {
        this.id = id;
        this.speed = Math.max(0.01f, getFloat(json, "speed", 1f));
        this.loop = getBool(json, "loop", false);
        this.hold = getBool(json, "hold", true);
        this.blendIn = Math.max(0, getFloat(json, "blend_in", 4f));
        this.blendOut = Math.max(0, getFloat(json, "blend_out", 5f));
        this.rootPivot = json.has("root_pivot") ? vec(json.get("root_pivot")) : new float[3];

        float maxKey = 0;
        if (json.has("bones")) {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("bones").entrySet()) {
                Bone bone = Bone.parse(e.getKey());
                if (bone == null) throw new IllegalArgumentException("unknown bone \"" + e.getKey() + "\" (use head, body, right_arm, left_arm, right_leg, left_leg or root)");
                JsonObject b = e.getValue().getAsJsonObject();
                additive[bone.ordinal()] = getBool(b, "additive", false);
                if (b.has("rotation")) rotation[bone.ordinal()] = Track.parse(b.get("rotation"));
                if (b.has("position")) position[bone.ordinal()] = Track.parse(b.get("position"));
                for (Track t : new Track[]{rotation[bone.ordinal()], position[bone.ordinal()]}) {
                    if (t != null) maxKey = Math.max(maxKey, t.lastTime());
                }
            }
        }
        this.length = Math.max(1f, getFloat(json, "length", maxKey));
        this.loopStart = Math.clamp(getFloat(json, "loop_start", 0f), 0f, Math.max(0f, length - 1f));
    }

    public static Animation parse(String id, JsonObject json) {
        return new Animation(id, json);
    }

    /** Real ticks this animation takes to play once (before looping). */
    public float durationTicks() {
        return length / speed;
    }

    /** True once a non-looping, non-holding animation has played to the end. */
    public boolean isFinished(float elapsedTicks) {
        return !loop && !hold && elapsedTicks * speed >= length;
    }

    public void sample(float elapsedTicks, PoseSample out) {
        out.clear();
        out.rootPivot = rootPivot;
        float t = elapsedTicks * speed;
        if (loop && t > length) {
            float span = Math.max(1e-3f, length - loopStart);
            t = loopStart + ((t - loopStart) % span);
        } else if (t > length) {
            t = length;
        }
        for (int i = 0; i < Bone.COUNT; i++) {
            out.additive[i] = additive[i];
            if (rotation[i] != null) {
                rotation[i].sample(t, out.rot[i]);
                out.hasRot[i] = true;
            }
            if (position[i] != null) {
                position[i].sample(t, out.pos[i]);
                out.hasPos[i] = true;
            }
        }
    }

    // ------------------------------------------------------------------ keyframe tracks

    private static final class Track {
        final float[] times;
        final float[][] values;
        final Easing[] easing;

        Track(float[] times, float[][] values, Easing[] easing) {
            this.times = times;
            this.values = values;
            this.easing = easing;
        }

        float lastTime() {
            return times[times.length - 1];
        }

        void sample(float t, float[] out) {
            int n = times.length;
            if (n == 1 || t <= times[0]) {
                copy(values[0], out);
                return;
            }
            if (t >= times[n - 1]) {
                copy(values[n - 1], out);
                return;
            }
            int i = 1;
            while (i < n && times[i] < t) i++;
            float t0 = times[i - 1], t1 = times[i];
            float x = t1 <= t0 ? 1 : (t - t0) / (t1 - t0);
            float w = easing[i].apply(x);
            for (int k = 0; k < 3; k++) out[k] = values[i - 1][k] + (values[i][k] - values[i - 1][k]) * w;
        }

        private static void copy(float[] src, float[] dst) {
            dst[0] = src[0];
            dst[1] = src[1];
            dst[2] = src[2];
        }

        /** Accepts {"0": [x,y,z], "10": {"value": [...], "ease": "..."}} or a list of {"t": 0, "value": [...]} or a single [x,y,z]. */
        static Track parse(JsonElement el) {
            record Key(float t, float[] v, Easing e) {
            }
            List<Key> keys = new ArrayList<>();
            if (el.isJsonArray() && el.getAsJsonArray().size() == 3 && el.getAsJsonArray().get(0).isJsonPrimitive()) {
                keys.add(new Key(0, vec(el), Easing.LINEAR));
            } else if (el.isJsonArray()) {
                for (JsonElement k : el.getAsJsonArray()) {
                    JsonObject o = k.getAsJsonObject();
                    float t = o.has("t") ? o.get("t").getAsFloat() : getFloat(o, "time", 0);
                    keys.add(new Key(t, vec(o.has("value") ? o.get("value") : o.get("v")), Easing.parse(o.has("ease") ? o.get("ease").getAsString() : null)));
                }
            } else {
                for (Map.Entry<String, JsonElement> e : el.getAsJsonObject().entrySet()) {
                    float t = Float.parseFloat(e.getKey().trim());
                    JsonElement v = e.getValue();
                    if (v.isJsonObject()) {
                        JsonObject o = v.getAsJsonObject();
                        keys.add(new Key(t, vec(o.has("value") ? o.get("value") : o.get("v")), Easing.parse(o.has("ease") ? o.get("ease").getAsString() : null)));
                    } else {
                        keys.add(new Key(t, vec(v), Easing.DEFAULT));
                    }
                }
            }
            if (keys.isEmpty()) throw new IllegalArgumentException("a track has no keyframes");
            keys.sort((a, b) -> Float.compare(a.t, b.t));
            float[] times = new float[keys.size()];
            float[][] values = new float[keys.size()][];
            Easing[] eases = new Easing[keys.size()];
            for (int i = 0; i < keys.size(); i++) {
                times[i] = keys.get(i).t;
                values[i] = keys.get(i).v;
                eases[i] = keys.get(i).e;
            }
            return new Track(times, values, eases);
        }
    }

    // ------------------------------------------------------------------ json helpers

    public static float[] vecOf(JsonElement el) {
        return vec(el);
    }

    static float[] vec(JsonElement el) {
        if (el == null) throw new IllegalArgumentException("missing value");
        if (el.isJsonPrimitive()) {
            float f = el.getAsFloat();
            return new float[]{f, f, f};
        }
        JsonArray a = el.getAsJsonArray();
        if (a.size() != 3) throw new IllegalArgumentException("values need 3 numbers [x, y, z], got " + a);
        return new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()};
    }

    static float getFloat(JsonObject o, String key, float def) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsFloat() : def;
    }

    static boolean getBool(JsonObject o, String key, boolean def) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsBoolean() : def;
    }
}
