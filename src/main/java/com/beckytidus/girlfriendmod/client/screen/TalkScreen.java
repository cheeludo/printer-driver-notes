package com.beckytidus.girlfriendmod.client.screen;

import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.dialogue.Conversation;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/** A branching chat with her: she says something, you pick a reply. Conversations come from conversations/*.json. */
@Environment(EnvType.CLIENT)
public class TalkScreen extends Screen {
    private static final int PANEL_W = 330;
    private static final int PANEL_H = 200;
    private static final int PINK = 0xFFFF7EB6;
    private static final int TEXT = 0xFFEDE3F0;
    private static final int MUTED = 0xFFA99BB0;
    private static final Deque<String> RECENT = new ArrayDeque<>();
    private static final Random RANDOM = new Random();

    private final GirlFriendEntity girlfriend;
    private final Screen parent;
    private Conversation conversation;
    private Conversation.Node node;
    private String line = "";
    private int left;
    private int top;

    public TalkScreen(GirlFriendEntity girlfriend, Screen parent) {
        super(Component.literal("Talk"));
        this.girlfriend = girlfriend;
        this.parent = parent;
        this.conversation = pickConversation();
        if (conversation != null) {
            ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "talk_start", conversation.id));
            enter(conversation.nodes.get(conversation.start));
        }
    }

    private Conversation pickConversation() {
        List<Conversation> options = new ArrayList<>();
        int total = 0;
        for (Conversation c : GirlfriendContent.conversations().values()) {
            if (!c.availableAt(girlfriend.getRelationshipTier()) || c.weight <= 0) continue;
            if (c.context != null) continue;
            if (RECENT.contains(c.id) && GirlfriendContent.conversations().size() > RECENT.size() + 1) continue;
            options.add(c);
            total += c.weight;
        }
        if (options.isEmpty()) return null;
        int roll = RANDOM.nextInt(total);
        for (Conversation c : options) {
            roll -= c.weight;
            if (roll < 0) {
                RECENT.addLast(c.id);
                while (RECENT.size() > 5) RECENT.removeFirst();
                return c;
            }
        }
        return options.getFirst();
    }

    private void enter(Conversation.Node next) {
        node = next;
        line = next.say.get(RANDOM.nextInt(next.say.size()))
            .replace("{name}", girlfriend.getDisplayNameForChat())
            .replace("{player}", girlfriend.callName(minecraft != null ? minecraft.player : null));
    }

    @Override
    protected void init() {
        left = (width - PANEL_W) / 2;
        top = (height - PANEL_H) / 2;
        if (node != null) line = line.replace("{player}", girlfriend.callName(minecraft.player));
        int x = left + 104;
        int y = top + PANEL_H - 28;
        List<Conversation.Option> options = node == null ? List.of() : node.options;
        for (int i = options.size() - 1; i >= 0; i--) {
            int index = i;
            addRenderableWidget(Button.builder(Component.literal(options.get(i).text), b -> pick(index)).bounds(x, y, 218, 20).build());
            y -= 22;
        }
        if (options.isEmpty()) {
            String label = conversation == null ? "Back" : "♥";
            addRenderableWidget(Button.builder(Component.literal(label), b -> minecraft.gui.setScreen(parent)).bounds(x, y, 218, 20).build());
        }
    }

    private void pick(int index) {
        Conversation.Option opt = node.options.get(index);
        ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "talk", conversation.id + "|" + node.id + "|" + index));
        if (opt.next == null) {
            minecraft.gui.setScreen(parent);
            return;
        }
        enter(conversation.nodes.get(opt.next));
        rebuildWidgets();
    }

    @Override
    public void tick() {
        super.tick();
        if (!girlfriend.isAlive() || minecraft.player == null || girlfriend.distanceToSqr(minecraft.player) > 12 * 12) onClose();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.fill(left - 1, top - 1, left + PANEL_W + 1, top + PANEL_H + 1, PINK);
        graphics.fill(left, top, left + PANEL_W, top + PANEL_H, 0xF0201820);
        graphics.fill(left + 6, top + 6, left + 98, top + PANEL_H - 6, 0xFF2C2230);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        HerPreview.draw(graphics, left + 8, top + 8, left + 96, top + PANEL_H - 8, 42, girlfriend);
        int x = left + 104;
        graphics.text(font, girlfriend.getDisplayNameForChat(), x, top + 9, PINK, true);
        String text = conversation == null ? "Hmm... I can't think of anything right now. Ask me again later?" : line;
        int y = top + 24;
        for (String l : ScreenText.wrap(font, "\"" + text + "\"", 216)) {
            graphics.text(font, l, x, y, TEXT, false);
            y += 11;
        }
        if (conversation == null) graphics.text(font, "(Add conversations in config/girlfriend-mod/conversations)", x, y + 6, MUTED, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        return HerPreview.clicked(event);
    }

    @Override
    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        if (HerPreview.dragged(event, dx)) return true;
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        HerPreview.released();
        return super.mouseReleased(event);
    }
}
