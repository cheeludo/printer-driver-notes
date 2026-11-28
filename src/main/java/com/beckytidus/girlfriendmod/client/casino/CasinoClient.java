package com.beckytidus.girlfriendmod.client.casino;

import com.beckytidus.girlfriendmod.block.CasinoBlockEntity;
import com.beckytidus.girlfriendmod.block.CasinoBlocks;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Map;

/** Casino on the client: the screens, the renderer, and when each machine's spin started (so the reels / wheel animate). */
@Environment(EnvType.CLIENT)
public final class CasinoClient {
    private static final Map<BlockPos, long[]> SPINS = new HashMap<>();

    private CasinoClient() {
    }

    public static void register() {
        CasinoBlocks.openScreen = (game, pos) -> Minecraft.getInstance().gui.setScreen(game.equals("slots") ? new SlotScreen(pos) : new RouletteBoardScreen(pos));
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(ItemRegistry.CASINO_BLOCK_ENTITY, ctx -> new CasinoRenderer());
    }

    /**
     * Ticks since this machine's latest spin began (with the partial tick), or a big number if it isn't spinning.
     * A result that was already there when we first saw the machine counts as finished.
     */
    public static float elapsed(CasinoBlockEntity be, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return 1e6f;
        long now = mc.level.getGameTime();
        long[] s = SPINS.get(be.getBlockPos());
        if (s == null) {
            SPINS.put(be.getBlockPos().immutable(), new long[]{be.seq, now - 100000});
            return 1e6f;
        }
        if (s[0] != be.seq) {
            s[0] = be.seq;
            s[1] = now;
        }
        return now - s[1] + pt;
    }
}
