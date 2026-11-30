package com.beckytidus.girlfriendmod.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** (compile-time probe of the test API; removed after) */
@SuppressWarnings("UnstableApiUsage")
final class ApiProbe {
    static void a(TestSingleplayerContext sp) throws Exception {
        var save = sp.getWorldSave();
        sp.getClientLevel().waitForChunksRender();
    }
}
