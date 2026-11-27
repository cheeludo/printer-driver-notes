package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.block.FurnitureBlock;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Name a Love Sign home and pick what kind it is: our Main Home, a Vacation home, or a Work place. */
@Environment(EnvType.CLIENT)
public class LoveSignScreen extends Screen {
    private static final String[] KINDS = {"main", "vacation", "work"};
    private static final String[] LABELS = {"⌂ Main Home (only one)", "☀ Vacation Home", "⚒ Work Place"};
    private final BlockPos pos;
    private EditBox name;
    private int kind;
    private Button kindButton;
    private int left, top;

    public LoveSignScreen(BlockPos pos) {
        super(Component.literal("Love Sign"));
        this.pos = pos;
    }

    @Override
    protected void init() {
        left = (width - 240) / 2;
        top = (height - 120) / 2;
        name = addRenderableWidget(new EditBox(font, left + 10, top + 30, 220, 18, Component.literal("Name")));
        name.setMaxLength(32);
        name.setHint(Component.literal("Our Home, Beach House, The Farm..."));
        kindButton = addRenderableWidget(Button.builder(Component.literal(LABELS[kind]), b -> {
            kind = (kind + 1) % KINDS.length;
            b.setMessage(Component.literal(LABELS[kind]));
        }).bounds(left + 10, top + 54, 220, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Save ♥"), b -> save()).bounds(left + 130, top + 88, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose()).bounds(left + 10, top + 88, 100, 20).build());
        setInitialFocus(name);
    }

    private void save() {
        GirlFriendEntity gf = minecraft.player == null ? null : FurnitureBlock.nearestGirlfriend(minecraft.level, minecraft.player, 64);
        String n = name.getValue().replace('|', '/').trim();
        if (gf == null) {
            minecraft.player.sendSystemMessage(Component.literal("Bring her close to the sign first~").withColor(0xFF9FD0));
        } else if (!n.isEmpty()) {
            ClientPlayNetworking.send(new GirlfriendActionPayload(gf.getId(), "sign_set", pos.getX() + "," + pos.getY() + "," + pos.getZ() + "|" + n + "|" + KINDS[kind]));
        }
        onClose();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.fill(left - 1, top - 1, left + 241, top + 121, 0xFFFF7EB6);
        graphics.fill(left, top, left + 240, top + 120, 0xF0201820);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.text(font, "♥ Name this place", left + 10, top + 10, 0xFFFF7EB6, true);
        graphics.text(font, "Its area is what you draw with the brush near this sign.", left + 10, top + 76, 0xFFA99BB0, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
