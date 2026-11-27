package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client side: which player is currently in an interaction with which girlfriend, so the
 * player renderer can find the animation to play. Filled from the girlfriend's client tick.
 */
public final class ClientInteractions {
    /** player entity id -> girlfriend entity id */
    private static final Map<Integer, Integer> PARTNERS = new ConcurrentHashMap<>();

    private ClientInteractions() {
    }

    public static void track(GirlFriendEntity gf) {
        int partner = gf.getInteractionPartner();
        if (gf.isInInteraction() && partner >= 0 && gf.isAlive()) {
            PARTNERS.put(partner, gf.getId());
        } else {
            PARTNERS.values().removeIf(id -> id == gf.getId());
        }
    }

    /** Girlfriend entity id the player is interacting with, or -1. */
    public static int girlfriendFor(int playerId) {
        Integer id = PARTNERS.get(playerId);
        return id == null ? -1 : id;
    }

    public static void forget(int playerId) {
        PARTNERS.remove(playerId);
    }

    public static void clear() {
        PARTNERS.clear();
    }
}
