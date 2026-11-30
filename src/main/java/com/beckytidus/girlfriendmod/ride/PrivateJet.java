package com.beckytidus.girlfriendmod.ride;

import net.minecraft.server.level.ServerPlayer;

/** The private jet (being built). */
public final class PrivateJet {
    private PrivateJet() {
    }

    public static String call(ServerPlayer p) {
        return "The private jet is on its way soon~";
    }
}
