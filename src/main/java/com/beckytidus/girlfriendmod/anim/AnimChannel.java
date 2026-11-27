package com.beckytidus.girlfriendmod.anim;

import com.beckytidus.girlfriendmod.content.GirlfriendContent;

import java.util.Objects;

/**
 * Plays one animation at a time and cross-fades whenever the wanted animation changes,
 * so poses never snap. Lives on the client, one per layer per entity.
 */
public final class AnimChannel {
    /** Result of {@link #sample}: blend {@code from} (null = vanilla pose) toward {@code to} (null = vanilla) by {@code weight}. */
    public static final class Layer {
        public final PoseSample fromSample = new PoseSample();
        public final PoseSample toSample = new PoseSample();
        public boolean hasFrom;
        public boolean hasTo;
        public float weight;

        public boolean isActive() {
            return hasFrom || hasTo;
        }
    }

    private String curId;
    private int curKey;
    private float curStart;
    private String prevId;
    private float prevStart;
    private float fadeStart;
    private float fadeLen;
    private String finishedId;
    private int finishedKey;

    /**
     * @param wantedId animation that should play now, or null for none
     * @param key      bump this to restart the same animation
     * @param now      entity age in ticks including partial tick
     */
    public void update(String wantedId, int key, float now) {
        if (wantedId != null && !GirlfriendContent.hasAnimation(wantedId)) wantedId = null;
        if (finishedId != null) {
            if (Objects.equals(wantedId, finishedId) && key == finishedKey) {
                wantedId = null;
            } else {
                finishedId = null;
            }
        }
        // a played-out, non-holding animation hands back to vanilla
        if (curId != null && Objects.equals(wantedId, curId) && key == curKey) {
            Animation cur = GirlfriendContent.animation(curId);
            if (cur == null || cur.isFinished(now - curStart)) {
                finishedId = curId;
                finishedKey = curKey;
                wantedId = null;
            }
        }
        if (Objects.equals(wantedId, curId) && (wantedId == null || key == curKey)) return;

        Animation next = wantedId != null ? GirlfriendContent.animation(wantedId) : null;
        Animation old = curId != null ? GirlfriendContent.animation(curId) : null;
        fadeLen = next != null ? next.blendIn : old != null ? old.blendOut : 0;
        prevId = curId;
        prevStart = curStart;
        curId = wantedId;
        curKey = key;
        curStart = now;
        fadeStart = now;
    }

    public void sample(float now, Layer out) {
        float w = fadeLen <= 0 ? 1 : Math.clamp((now - fadeStart) / fadeLen, 0f, 1f);
        if (w >= 1) prevId = null;
        Animation prev = prevId != null ? GirlfriendContent.animation(prevId) : null;
        Animation cur = curId != null ? GirlfriendContent.animation(curId) : null;
        out.hasFrom = prev != null;
        out.hasTo = cur != null;
        if (prev != null) prev.sample(now - prevStart, out.fromSample);
        if (cur != null) cur.sample(now - curStart, out.toSample);
        out.weight = w;
    }

    public boolean isIdle() {
        return curId == null && prevId == null;
    }
}
