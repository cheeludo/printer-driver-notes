package com.beckytidus.girlfriendmod.client.screen;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** "Can I get to know you?" She asks a few questions and remembers the answers. */
@Environment(EnvType.CLIENT)
public class ProfileScreen extends Screen {
    private static final int PINK = 0xFFF5A9F2, TEXT = 0xFFF3E8F5, MUTED = 0xFFB8A9BE;
    private static final int W = 300, H = 236;
    private static final String[] HOBBIES = {"Building", "Exploring", "Mining", "Adventuring", "Farming", "Fishing", "Decorating", "Redstone"};
    private static final String[] LOVES = {"Hugs", "Sweet words", "Gifts", "Time together", "Being taken care of"};

    private final GirlFriendEntity girlfriend;
    private final Screen parent;
    private EditBox nick, color, food, birthday, pets;
    private int hobby, love;
    private Button hobbyButton, loveButton;
    private int left, top;

    public ProfileScreen(GirlFriendEntity girlfriend, Screen parent) {
        super(Component.literal("About you"));
        this.girlfriend = girlfriend;
        this.parent = parent;
        hobby = Math.max(0, java.util.Arrays.asList(HOBBIES).indexOf(girlfriend.getProfile("hobby")));
        love = Math.max(0, java.util.Arrays.asList(LOVES).indexOf(girlfriend.getProfile("love")));
    }

    private EditBox box(int y, String value, String hint) {
        EditBox b = new EditBox(font, left + 150, y, W - 158, 16, Component.literal(hint));
        b.setMaxLength(40);
        b.setValue(value);
        b.setHint(Component.literal(hint));
        return addRenderableWidget(b);
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(4, (height - H) / 2);
        int y = top + 40;
        nick = box(y, girlfriend.getProfile("nick"), minecraft != null && minecraft.player != null ? minecraft.player.getName().getString() : "");
        color = box(y + 24, girlfriend.getProfile("color"), "pink, blue...");
        food = box(y + 48, girlfriend.getProfile("food"), "cake, steak...");
        String b = girlfriend.getProfile("birthday");
        birthday = box(y + 72, b.isEmpty() ? "" : b.replace('-', '/'), "MM/DD");
        hobbyButton = addRenderableWidget(Button.builder(Component.empty(), btn -> {
            hobby = (hobby + 1) % HOBBIES.length;
            refresh();
        }).bounds(left + 150, y + 96, W - 158, 18).build());
        loveButton = addRenderableWidget(Button.builder(Component.empty(), btn -> {
            love = (love + 1) % LOVES.length;
            refresh();
        }).bounds(left + 150, y + 120, W - 158, 18).build());
        pets = box(y + 144, girlfriend.getProfile("pets"), "babe, cutie, my hero...");
        pets.setMaxLength(80);
        addRenderableWidget(Button.builder(Component.literal("Later"), btn -> onClose()).bounds(left + W - 168, top + H - 26, 76, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Tell her ♥"), btn -> save()).bounds(left + W - 88, top + H - 26, 80, 20).build());
        refresh();
    }

    private void refresh() {
        hobbyButton.setMessage(Component.literal(HOBBIES[hobby]));
        loveButton.setMessage(Component.literal(LOVES[love]));
    }

    private static String clean(String s) {
        return s.replace("|", "/").trim();
    }

    private void save() {
        String arg = String.join("|", clean(nick.getValue()), clean(color.getValue()), clean(food.getValue()), clean(birthday.getValue()), HOBBIES[hobby], LOVES[love], clean(pets.getValue()));
        ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), "profile", arg.length() > 400 ? arg.substring(0, 400) : arg));
        if (minecraft != null) minecraft.gui.setScreen(null);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.fill(left - 1, top - 1, left + W + 1, top + H + 1, PINK);
        graphics.fill(left, top, left + W, top + H, 0xF0201820);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.text(font, "♥ " + girlfriend.getDisplayNameForChat() + " wants to know you", left + 8, top + 8, PINK, true);
        graphics.text(font, "\"Can I ask you a few things? I'll remember~\"", left + 8, top + 22, MUTED, false);
        String[] q = {"What should I call you?", "Favorite color?", "Favorite food?", "When's your birthday?", "What do you love doing?", "What makes you feel loved?", "Pet names for you?"};
        int y = top + 44;
        for (int i = 0; i < q.length; i++) graphics.text(font, q[i], left + 8, y + i * 24, TEXT, false);
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
