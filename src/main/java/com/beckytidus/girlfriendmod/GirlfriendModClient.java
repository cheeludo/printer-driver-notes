package com.beckytidus.girlfriendmod;

import com.beckytidus.girlfriendmod.client.hud.GirlfriendHud;
import com.beckytidus.girlfriendmod.client.interaction.InteractionClient;
import com.beckytidus.girlfriendmod.client.render.GirlFriendEntityRenderer;
import com.beckytidus.girlfriendmod.client.screen.GirlfriendScreen;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.interaction.EntityInteractionHandler;
import com.beckytidus.girlfriendmod.network.GirlfriendContentPayload;
import com.beckytidus.girlfriendmod.registry.EntityRegistry;
import com.beckytidus.girlfriendmod.client.parts.BodyPartLayer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public class GirlfriendModClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(EntityRegistry.GIRLFRIEND, GirlFriendEntityRenderer::new);
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(com.beckytidus.girlfriendmod.registry.ItemRegistry.PHOTO_FRAME_BLOCK_ENTITY,
            ctx -> new com.beckytidus.girlfriendmod.client.photo.PhotoFrameRenderer());
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(com.beckytidus.girlfriendmod.registry.ItemRegistry.BIG_SCREEN_BLOCK_ENTITY,
            ctx -> new com.beckytidus.girlfriendmod.client.pc.BigScreenRenderer());
        com.beckytidus.girlfriendmod.block.PhotoFrameBlock.openPicker = pos -> Minecraft.getInstance().gui.setScreen(new com.beckytidus.girlfriendmod.client.photo.PhotoPickerScreen(pos));
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(com.beckytidus.girlfriendmod.registry.ItemRegistry.BLACKJACK_TABLE_BLOCK_ENTITY,
            ctx -> new com.beckytidus.girlfriendmod.client.blackjack.BlackjackRenderer());
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(com.beckytidus.girlfriendmod.registry.ItemRegistry.HAMMOCK_BLOCK_ENTITY,
            ctx -> new com.beckytidus.girlfriendmod.client.furniture.HammockRenderer());
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(com.beckytidus.girlfriendmod.registry.ItemRegistry.POOL_TABLE_BLOCK_ENTITY,
            ctx -> new com.beckytidus.girlfriendmod.client.furniture.PoolTableRenderer());
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(com.beckytidus.girlfriendmod.registry.ItemRegistry.CARVED_INITIALS_BLOCK_ENTITY,
            ctx -> new com.beckytidus.girlfriendmod.client.furniture.CarvedInitialsRenderer());
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(com.beckytidus.girlfriendmod.registry.ItemRegistry.HIFI_OUTPUT_BLOCK_ENTITY,
            ctx -> new com.beckytidus.girlfriendmod.client.furniture.HifiRenderer());
        com.beckytidus.girlfriendmod.block.HifiBlocks.Amp.openScreen = pos -> Minecraft.getInstance().gui.setScreen(new com.beckytidus.girlfriendmod.client.music.HifiScreen(pos));
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.music.HifiPlayer::tick);
        com.beckytidus.girlfriendmod.client.casino.CasinoClient.register();
        com.beckytidus.girlfriendmod.client.car.CarClient.register();
        com.beckytidus.girlfriendmod.client.jet.JetClient.register();
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "jet_hud"), com.beckytidus.girlfriendmod.client.jet.JetClient::extract);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "minimap"), com.beckytidus.girlfriendmod.client.car.Minimap::extract);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "gps"), com.beckytidus.girlfriendmod.client.car.Gps::extract);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "drift"), com.beckytidus.girlfriendmod.client.car.DriftScore::extract);
        com.beckytidus.girlfriendmod.block.MusicBoxBlock.openScreen = pos -> Minecraft.getInstance().gui.setScreen(new com.beckytidus.girlfriendmod.client.music.MusicScreen(pos));
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.music.MusicPlayer::tick);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.extra.StartupLock::tick);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.extra.SkinOverrides::tick);
        try {
            java.nio.file.Files.createDirectories(com.beckytidus.girlfriendmod.client.extra.SkinOverrides.dir());
            java.nio.file.Path readme = com.beckytidus.girlfriendmod.client.extra.SkinOverrides.dir().resolve("README.txt");
            if (!java.nio.file.Files.exists(readme)) java.nio.file.Files.writeString(readme,
                "Put your own edits of the girls' skins here, named like the mod's: girlfriend_base.png (Valerie as she is),\n"
                + "girlfriend_base_bare.png (Valerie under her clothes), friend_1.png ... friend_4.png.\n"
                + "Square, any multiple of 64 wide (hers are 512). They show up in game within a couple of seconds.\n");
        } catch (Exception ignored) {
        }
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.extra.ScenicPhoto::tick);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.extra.ShotCamera::tick);
        com.beckytidus.girlfriendmod.block.BlackjackTableBlock.openScreen = pos -> Minecraft.getInstance().gui.setScreen(new com.beckytidus.girlfriendmod.client.blackjack.BlackjackScreen(pos));
        // in a scene: no mining or placing blocks (client side too, so nothing flickers)
        net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register((player, level, hand, pos, dir) ->
            level.isClientSide() && com.beckytidus.girlfriendmod.client.interaction.InteractionClient.current(Minecraft.getInstance()) != null
                ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) ->
            level.isClientSide() && player.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.BlockItem
                && com.beckytidus.girlfriendmod.client.interaction.InteractionClient.current(Minecraft.getInstance()) != null
                ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
        EntityRendererRegistry.register((net.minecraft.world.entity.EntityType) EntityRegistry.FRIEND, ctx -> new GirlFriendEntityRenderer(ctx));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "bond_card"), GirlfriendHud::extract);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "love_meter"), com.beckytidus.girlfriendmod.client.interaction.LoveMeterHud::extract);
        EntityInteractionHandler.openMenu = gf -> Minecraft.getInstance().gui.setScreen(new GirlfriendScreen(gf));
        ClientPlayNetworking.registerGlobalReceiver(GirlfriendContentPayload.TYPE, (payload, context) -> GirlfriendContent.acceptPart(payload.first(), payload.json()));
        ClientTickEvents.END_CLIENT_TICK.register(InteractionClient::tick);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.level != null) com.beckytidus.girlfriendmod.util.Seasons.update(mc.level);
        });
        com.beckytidus.girlfriendmod.phone.PhoneItem.openScreen = () -> Minecraft.getInstance().gui.setScreen(new com.beckytidus.girlfriendmod.client.phone.PhoneScreen());
        com.beckytidus.girlfriendmod.item.HandheldItem.open = () -> Minecraft.getInstance().gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.HandheldScreen());
        ClientPlayNetworking.registerGlobalReceiver(com.beckytidus.girlfriendmod.phone.PhonePayloads.Message.TYPE, (payload, context) -> {
            if (payload.from().equals("__calendar__")) {
                com.beckytidus.girlfriendmod.client.phone.PhoneData.calendar = payload.clothes();
                return;
            }
            if (payload.from().equals("__shop__")) {
                com.beckytidus.girlfriendmod.client.phone.ShopScreen.accept(payload.clothes());
                return;
            }
            if (payload.from().equals("__theme__")) {
                com.beckytidus.girlfriendmod.client.phone.PhoneData.setTheme(payload.text());
                if (Minecraft.getInstance().player != null) Minecraft.getInstance().player.playSound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 1.4f);
                return;
            }
            if (payload.from().equals("__places__")) {
                com.beckytidus.girlfriendmod.client.extra.PlacesScreen.data = payload.clothes();
                return;
            }
            if (payload.from().equals("__wanted__")) {
                try {
                    com.beckytidus.girlfriendmod.client.car.Gps.wanted = Integer.parseInt(payload.clothes());
                } catch (NumberFormatException ignored) {
                }
                return;
            }
            if (payload.from().equals("__gps__")) {
                com.beckytidus.girlfriendmod.client.car.Gps.set(payload.clothes());
                return;
            }
            if (payload.from().equals("__citymap__")) {
                com.beckytidus.girlfriendmod.client.extra.CityMapScreen.data = payload.clothes();
                return;
            }
            if (payload.from().equals("__ftmap_begin__")) {
                com.beckytidus.girlfriendmod.client.extra.FastTravelScreen.begin(payload.clothes());
                return;
            }
            if (payload.from().equals("__ftmap_place__")) {
                com.beckytidus.girlfriendmod.client.extra.FastTravelScreen.place(payload.clothes());
                return;
            }
            if (payload.from().equals("__ftmap_end__")) {
                net.minecraft.client.Minecraft.getInstance().gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.FastTravelScreen());
                return;
            }
            if (payload.from().equals("__redraw__")) {
                // a build just finished here: draw these chunks again from what the game now has
                String[] b = payload.text().split(" ");
                var mc = net.minecraft.client.Minecraft.getInstance();
                if (b.length == 4 && mc.level != null) {
                    int x0 = Integer.parseInt(b[0]), z0 = Integer.parseInt(b[1]), x1 = Integer.parseInt(b[2]), z1 = Integer.parseInt(b[3]);
                    com.beckytidus.girlfriendmod.client.extra.RenderReady.redraw(mc, x0, z0, x1, z1);
                }
                return;
            }
            if (payload.from().equals("__scenic__")) {
                com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.request(payload.text(), payload.skin(), payload.clothes());
                return;
            }
            if (payload.from().equals("__tour__")) {
                com.beckytidus.girlfriendmod.client.extra.WorldTourScreen.data = payload.clothes();
                return;
            }
            if (payload.from().equals("__travel__")) {
                com.beckytidus.girlfriendmod.client.extra.TravelScreen.data = payload.clothes();
                return;
            }
            if (payload.from().equals("__homes__")) {
                com.beckytidus.girlfriendmod.client.extra.HomesScreen.data = payload.clothes();
                return;
            }
            if (payload.from().startsWith("__post__:")) {
                com.beckytidus.girlfriendmod.client.phone.PhoneData.addPost(payload.from().substring(9), payload.text(), payload.skin(), payload.clothes());
                return;
            }
            if (payload.from().equals("__frame__")) {
                com.beckytidus.girlfriendmod.client.extra.VideoCallHud.frame(payload.text(), payload.skin().equals("sit"));
                return;
            }
            if (payload.from().equals("__video__")) {
                com.beckytidus.girlfriendmod.client.extra.VideoCallHud.update(payload.text(), payload.skin(), payload.clothes());
                return;
            }
            com.beckytidus.girlfriendmod.client.phone.PhoneData.add(payload.from(), payload.text(), false, payload.skin(), payload.clothes());
            if (Minecraft.getInstance().player != null) Minecraft.getInstance().player.playSound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 1.8f);
        });
        ClientPlayNetworking.registerGlobalReceiver(com.beckytidus.girlfriendmod.network.VoicePayload.TYPE,
            (payload, context) -> com.beckytidus.girlfriendmod.client.music.VoicePlayer.play(payload.entity(), payload.moment()));
        ClientPlayNetworking.registerGlobalReceiver(com.beckytidus.girlfriendmod.phone.PhonePayloads.Book.TYPE, (payload, context) -> {
            if (payload.title().startsWith("Timeline:")) {
                Minecraft.getInstance().gui.setScreen(new com.beckytidus.girlfriendmod.client.screen.TimelineScreen(payload.title().substring(9),
                    com.beckytidus.girlfriendmod.client.screen.TimelineScreen.parse(payload.pages())));
                return;
            }
            java.util.List<net.minecraft.network.chat.Component> pages = new java.util.ArrayList<>();
            for (String pg : payload.pages().split("\u0001")) pages.add(net.minecraft.network.chat.Component.literal(com.beckytidus.girlfriendmod.util.GirlfriendText.clean(pg)));
            Minecraft.getInstance().gui.setScreen(new net.minecraft.client.gui.screens.inventory.BookViewScreen(
                new net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess(pages)));
        });
        ClientPlayNetworking.registerGlobalReceiver(com.beckytidus.girlfriendmod.phone.PhonePayloads.Ask.TYPE, (payload, context) -> {
            Minecraft mc = Minecraft.getInstance();
            if (payload.question().equals("__close__")) {
                if (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.AskScreen a && a.seq() == payload.seq()) mc.gui.setScreen(null);
                return;
            }
            if (mc.level != null && mc.level.getEntity(payload.entity()) instanceof com.beckytidus.girlfriendmod.entity.GirlFriendEntity gf) {
                mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.AskScreen(gf, payload.seq(), payload.question()));
                if (mc.player != null) mc.player.playSound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 1.5f);
            }
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "calendar_date"), com.beckytidus.girlfriendmod.client.extra.CalendarHud::extract);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "furniture_hint"), com.beckytidus.girlfriendmod.client.extra.FurnitureHint::extract);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "where_she_is"), com.beckytidus.girlfriendmod.client.extra.WhereHud::extract);
        ClientPlayNetworking.registerGlobalReceiver(com.beckytidus.girlfriendmod.network.WherePayload.TYPE, (payload, context) -> com.beckytidus.girlfriendmod.client.extra.WhereHud.update(payload));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "dream"), com.beckytidus.girlfriendmod.client.extra.DreamHud::extract);
        com.beckytidus.girlfriendmod.item.GuideBookItem.open = () -> Minecraft.getInstance().gui.setScreen(new net.minecraft.client.gui.screens.inventory.BookViewScreen(
            new net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess(com.beckytidus.girlfriendmod.client.extra.GuideBook.pages())));
        com.beckytidus.girlfriendmod.item.CameraItem.capture = com.beckytidus.girlfriendmod.client.extra.CameraClient::capture;
        com.beckytidus.girlfriendmod.interaction.Cooking.openScreen = com.beckytidus.girlfriendmod.client.extra.CookingScreen::open;
        com.beckytidus.girlfriendmod.block.FurnitureBlock.openCheckers = com.beckytidus.girlfriendmod.client.extra.CheckersScreen::open;
        com.beckytidus.girlfriendmod.block.FurnitureBlock.openDance = com.beckytidus.girlfriendmod.client.extra.DanceScreen::open;
        ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.extra.CameraClient::tick);
        ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.extra.DreamHud::tick);
        ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.car.CustomsClient::tick);
        ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.car.Gps::tick);
        ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.car.DriftScore::tick);
        com.beckytidus.girlfriendmod.client.extra.ClipboardShot.register();
        com.beckytidus.girlfriendmod.client.extra.QuickKeys.register();
        com.beckytidus.girlfriendmod.client.screen.SettingsScreen.loadLocal();
        // R in a chest / barrel / shulker box / storage furniture: sort it (Shift + R: put in what it already has, then sort)
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen || screen instanceof net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen
                || screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen)) return;
            net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.afterKeyPress(screen).register((s, event) -> {
                if (event.key() != com.mojang.blaze3d.platform.InputConstants.KEY_R || mc.player == null) return;
                // Shift + R: also put in what this chest already has
                boolean shift = event.hasShiftDown() || com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_LSHIFT)
                    || com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_RSHIFT);
                net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.beckytidus.girlfriendmod.network.SortPayload(mc.player.containerMenu.containerId, shift));
                mc.player.playSound(net.minecraft.sounds.SoundEvents.BUNDLE_INSERT, 0.6f, 1.2f);
            });
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) ->
            mc.execute(() -> {
                // a fresh world: no leftover GPS mark, job timer or wanted stars from the last one
                com.beckytidus.girlfriendmod.client.car.Gps.active = false;
                com.beckytidus.girlfriendmod.client.car.Gps.timerEnd = 0;
                com.beckytidus.girlfriendmod.client.car.Gps.wanted = 0;
                com.beckytidus.girlfriendmod.client.screen.SettingsScreen.maybeShowTips(mc);
            }));
        ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.extra.QuickKeys::tick);
        // furniture tooltips: what it does with her, and how to restyle / turn it
        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            if (!(stack.getItem() instanceof net.minecraft.world.item.BlockItem bi) || !(bi.getBlock() instanceof com.beckytidus.girlfriendmod.block.FurnitureBlock fb)) return;
            int c = 0xFFB0A8B8;
            if (fb.sitId() != null) lines.add(net.minecraft.network.chat.Component.literal("Right-click: do it together with her").withColor(c));
            if (fb.isDyeable()) lines.add(net.minecraft.network.chat.Component.literal("Dye or planks: restyle it").withColor(c));
            lines.add(net.minecraft.network.chat.Component.literal("Sneak + right-click: turn it").withColor(c));
        });
        ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.extra.ClipboardShot::tick);
        ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.extra.SelfieClient::tick);
        ClientPlayNetworking.registerGlobalReceiver(com.beckytidus.girlfriendmod.phone.PhonePayloads.Selfie.TYPE, (payload, context) ->
            com.beckytidus.girlfriendmod.client.extra.SelfieClient.request(payload.entity(), payload.from(), payload.caption(), payload.look(), payload.skin(), payload.clothes()));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "selfie"), com.beckytidus.girlfriendmod.client.extra.SelfieHud::extract);
        ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.extra.VideoCallHud::tick);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "video_call"), com.beckytidus.girlfriendmod.client.extra.VideoCallHud::extract);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "fade"), com.beckytidus.girlfriendmod.client.extra.FadeHud::extract);
        ClientPlayNetworking.registerGlobalReceiver(com.beckytidus.girlfriendmod.network.FadePayload.TYPE, (payload, context) -> com.beckytidus.girlfriendmod.client.extra.FadeHud.start(payload.out(), payload.hold(), payload.in()));
        com.beckytidus.girlfriendmod.block.HouseBlocks.Opens.openScreen = (kind, pos) -> Minecraft.getInstance().gui.setScreen(kind.equals("calendar")
            ? new com.beckytidus.girlfriendmod.client.extra.CalendarScreen() : kind.equals("arcade") ? new com.beckytidus.girlfriendmod.client.extra.ArcadeScreen(pos)
            : new com.beckytidus.girlfriendmod.client.extra.LoveSignScreen(pos));
        ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.extra.PhotoBooth::tick);
        com.beckytidus.girlfriendmod.client.car.CarRadio.register();
        ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.car.CarRadio::tick);
        ClientTickEvents.END_CLIENT_TICK.register(com.beckytidus.girlfriendmod.client.music.Earbuds::tick);
        com.beckytidus.girlfriendmod.block.ClosetBlock.openScreen = gf -> Minecraft.getInstance().gui.setScreen(new com.beckytidus.girlfriendmod.client.screen.DressUpScreen(gf, null));
        com.beckytidus.girlfriendmod.block.MirrorBlock.openScreen = gf -> Minecraft.getInstance().gui.setScreen(new com.beckytidus.girlfriendmod.client.screen.DressUpScreen(gf, null));
        com.beckytidus.girlfriendmod.block.SewingTableBlock.openScreen = () -> Minecraft.getInstance().gui.setScreen(new com.beckytidus.girlfriendmod.client.screen.ClothesDesignerScreen(null));
        ClientTickEvents.START_CLIENT_TICK.register(InteractionClient::startTick);
        // body parts that apply to players (parts/*.json with "applies_to": "player" or "both")
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                @SuppressWarnings("unchecked")
                RenderLayerParent<AvatarRenderState, PlayerModel> parent = (RenderLayerParent<AvatarRenderState, PlayerModel>) (Object) avatar;
                helper.register(new BodyPartLayer(parent, false));
            }
        });
    }
}
