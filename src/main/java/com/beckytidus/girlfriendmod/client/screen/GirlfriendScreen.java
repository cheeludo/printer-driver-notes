package com.beckytidus.girlfriendmod.client.screen;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import net.minecraft.resources.Identifier;
import java.util.ArrayList;
import java.util.List;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import com.beckytidus.girlfriendmod.registry.GirlfriendSkins;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import com.beckytidus.girlfriendmod.util.RelationshipTier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

/** Sneak + right-click menu: cuddles, talk, interactions, inventory, settings, name and look. */
@Environment(EnvType.CLIENT)
public class GirlfriendScreen extends Screen {
    private static final int PANEL_W = 330;
    private static final int PANEL_H = 304;
    /** Shorter layout for small screens (big GUI scale): tighter rows, no empty Hips row, small preview. */
    private boolean compact;
    private int panelH = PANEL_H;
    private int previewBottom;
    private static final int PINK = 0xFFFF7EB6;
    private static final int TEXT = 0xFFEDE3F0;
    private static final int MUTED = 0xFFA99BB0;

    private final GirlFriendEntity girlfriend;
    private EditBox nameBox;
    private EditBox skinBox;
    private Button followButton;
    private Button sitButton;
    private Button friendlyFireButton;
    private Button giftsButton;
    private Button forgiveButton;
    private Button lookButton;
    private Button askYesButton;
    private Button askNoButton;
    private Button gatherButton;
    private Button jobButton;
    private int figureY;
    private List<String> looks = List.of();
    private int left;
    private int top;

    private static final java.util.Set<Integer> ASKED_PROFILE = new java.util.HashSet<>();

    public GirlfriendScreen(GirlFriendEntity girlfriend) {
        super(Component.literal(girlfriend.getDisplayNameForChat()));
        this.girlfriend = girlfriend;
    }

    private void send(String action, String argument) {
        ClientPlayNetworking.send(new GirlfriendActionPayload(girlfriend.getId(), action, argument));
    }

    private void send(String action) {
        send(action, "");
    }

    @Override
    protected void init() {
        findLooks();
        compact = height < PANEL_H + 8;
        int gap = compact ? 22 : 24;
        boolean hips = hasRearParts();
        panelH = compact ? 71 + gap * 6 + (hips ? gap : 0) + gap + 28 : PANEL_H;
        left = (width - PANEL_W) / 2;
        top = Math.max(2, (height - panelH) / 2);
        int x = left + 104;
        int y = top + (compact ? 71 : 76);
        int bw = 52;

        bw = 42;
        addRenderableWidget(Button.builder(Component.literal("Hug"), b -> { send("hug"); onClose(); }).bounds(x, y, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Pat"), b -> { send("headpat"); onClose(); }).bounds(x + 44, y, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Kiss"), b -> { send("kiss"); onClose(); }).bounds(x + 88, y, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Hi-5"), b -> { send("highfive"); onClose(); }).bounds(x + 132, y, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Dance"), b -> { send("dance"); onClose(); }).bounds(x + 176, y, 44, 20).build());

        y += gap;
        followButton = addRenderableWidget(Button.builder(Component.empty(), b -> send("follow")).bounds(x, y, 72, 20).build());
        sitButton = addRenderableWidget(Button.builder(Component.empty(), b -> send("sit")).bounds(x + 74, y, 72, 20).build());
        giftsButton = addRenderableWidget(Button.builder(Component.empty(), b -> send("gifts")).bounds(x + 148, y, 72, 20).build());

        y += gap;
        friendlyFireButton = addRenderableWidget(Button.builder(Component.empty(), b -> send("friendlyfire")).bounds(x, y, 108, 20).build());
        forgiveButton = addRenderableWidget(Button.builder(Component.literal("Say sorry ♥"), b -> send("forgive")).bounds(x + 112, y, 108, 20).build());

        y += compact ? gap : 28;
        nameBox = new EditBox(font, x, y, 160, 18, Component.literal("Name"));
        nameBox.setMaxLength(24);
        nameBox.setValue(girlfriend.getPlayerCustomName());
        addRenderableWidget(nameBox);
        addRenderableWidget(Button.builder(Component.literal("Rename"), b -> send("rename", nameBox.getValue())).bounds(x + 164, y - 1, 56, 20).build());

        y += gap;
        addRenderableWidget(Button.builder(Component.literal("<"), b -> cycleLook(-1)).bounds(x, y, 20, 20).build());
        lookButton = addRenderableWidget(Button.builder(Component.empty(), b -> send("skin_reset")).bounds(x + 22, y, 116, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> cycleLook(1)).bounds(x + 140, y, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Hair ✂"), b -> minecraft.gui.setScreen(new HairScreen(girlfriend, this))).bounds(x + 164, y, 56, 20).build());

        y += gap;
        skinBox = new EditBox(font, x, y, 160, 18, Component.literal("Player skin"));
        skinBox.setMaxLength(16);
        skinBox.setHint(Component.literal("Any Minecraft username"));
        addRenderableWidget(skinBox);
        addRenderableWidget(Button.builder(Component.literal("Use skin"), b -> {
            if (!skinBox.getValue().isBlank()) send("skin_player", skinBox.getValue());
        }).bounds(x + 164, y - 1, 56, 20).build());

        y += gap;

        if (hips) {
            addRenderableWidget(Button.builder(Component.literal("Figure ♥"), b -> minecraft.gui.setScreen(new FigureScreen(girlfriend, this))).bounds(x + 116, y, 104, 20).build());
        }
        figureY = y;
        if (hips || !compact) y += gap;
        gatherButton = addRenderableWidget(Button.builder(Component.empty(), b -> send("gather")).bounds(x, y, 104, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Wardrobe"), b -> minecraft.gui.setScreen(new DressUpScreen(girlfriend, this))).bounds(x + 106, y, 58, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Outfits"), b -> minecraft.gui.setScreen(new OutfitsScreen(girlfriend, this))).bounds(x + 166, y, 54, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(left + 8, top + panelH - 28, 88, 20).build());
        addRenderableWidget(Button.builder(Component.literal("⚙"), b -> minecraft.gui.setScreen(new SettingsScreen(girlfriend, this)))
            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Settings"))).bounds(left + PANEL_W - 24, top + 4, 20, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Pics"), b -> minecraft.gui.setScreen(new com.beckytidus.girlfriendmod.client.photo.PhotoAlbumScreen(this, girlfriend.getId())))
            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Photo album"))).bounds(left + PANEL_W - 56, top + 4, 30, 18).build());
        addRenderableWidget(Button.builder(Component.literal("✈"), b -> minecraft.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.TravelScreen(this)))
            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Travel (K): home, city, casino, airport, your car..."))).bounds(left + PANEL_W - 100, top + 4, 20, 18).build());
        addRenderableWidget(Button.builder(Component.literal("✦"), b -> send("timeline"))
            .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Our memories (timeline)"))).bounds(left + PANEL_W - 78, top + 4, 20, 18).build());
        int by = top + panelH - 28;
        int lg = compact ? 22 : 24; // left column spacing
        previewBottom = by - 6 * lg - 4; // her preview sits above the left buttons, never over them
        addRenderableWidget(Button.builder(Component.literal("Talk"), b -> minecraft.gui.setScreen(new TalkScreen(girlfriend, this))).bounds(x, by, 52, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Interact ♥"), b -> minecraft.gui.setScreen(new InteractionsScreen(girlfriend, this))).bounds(x + 54, by, 80, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Inventory"), b -> {
            send("inventory");
        }).bounds(x + 136, by, 84, 20).build());
        // she asked for something (craving): answer here
        addRenderableWidget(Button.builder(Component.literal("Bag "), b -> send("backpack")).bounds(left + 8, by - lg, 43, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Places"), b -> minecraft.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.PlacesScreen(girlfriend, this))).bounds(left + 53, by - lg, 43, 20).build());
        askYesButton = addRenderableWidget(Button.builder(Component.literal("Yes ♥"), b -> send("ask_yes")).bounds(left + 8, by - lg, 43, 20).build());
        addRenderableWidget(Button.builder(Component.literal("About you ♥"), b -> minecraft.gui.setScreen(new ProfileScreen(girlfriend, this))).bounds(left + 8, by - 2 * lg, 88, 20).build());
        jobButton = addRenderableWidget(Button.builder(Component.empty(), b -> send("zone_job")).bounds(left + 8, by - 3 * lg, 88, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Plan a date ♥"), b -> minecraft.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.DateScreen(girlfriend))).bounds(left + 8, by - 4 * lg, 88, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Her diary"), b -> { send("diary"); }).bounds(left + 8, by - 5 * lg, 88, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Home ⌂"), b -> minecraft.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.HomesScreen(girlfriend, this))).bounds(left + 8, by - 6 * lg, 88, 20).build());
        askNoButton = addRenderableWidget(Button.builder(Component.literal("Later"), b -> send("ask_no")).bounds(left + 53, by - lg, 43, 20).build());
        refreshLabels();
    }

    /** Built-in looks 1-20, then any extra skins found in resource packs (textures/entity/custom/*.png). */
    private void findLooks() {
        List<String> list = new ArrayList<>();
        list.add(GirlfriendSkins.BASE);
        for (int i = 1; i <= GirlfriendSkins.TEXTURE_COUNT; i++) list.add(String.valueOf(i));
        try {
            List<String> custom = new ArrayList<>();
            for (Identifier id : minecraft.getResourceManager().listResources("textures/entity/custom", p -> p.getPath().endsWith(".png")).keySet()) {
                if (!id.getNamespace().equals(GirlfriendMod.MOD_ID)) continue;
                String file = id.getPath().substring("textures/entity/custom/".length());
                String variant = GirlfriendSkins.CUSTOM_PREFIX + file.substring(0, file.length() - 4);
                if (GirlfriendSkins.isValidVariant(variant)) custom.add(variant);
            }
            custom.sort(String::compareTo);
            list.addAll(custom);
        } catch (RuntimeException e) {
            GirlfriendMod.LOGGER.warn("Couldn't list custom girlfriend skins", e);
        }
        looks = list;
    }

    private int currentLook() {
        int i = looks.indexOf(girlfriend.getTextureVariant());
        return i < 0 ? 0 : i;
    }

    private void cycleLook(int direction) {
        if (looks.isEmpty()) return;
        send("skin_variant", looks.get(Math.floorMod(currentLook() + direction, looks.size())));
    }

    private String lookLabel() {
        String v = girlfriend.getTextureVariant();
        String name = v.startsWith(GirlfriendSkins.CUSTOM_PREFIX) ? v.substring(GirlfriendSkins.CUSTOM_PREFIX.length()) : "Look " + v;
        return name + "  (" + (currentLook() + 1) + "/" + looks.size() + ")";
    }

    private void refreshLabels() {
        followButton.setMessage(Component.literal(girlfriend.isFollowingOwner() ? "Following" : "Waiting"));
        sitButton.setMessage(Component.literal(girlfriend.isSitting() ? "Stand up" : "Sit down"));
        friendlyFireButton.setMessage(Component.literal("Your hits: " + (girlfriend.isFriendlyFire() ? "hurt her" : "harmless")));
        giftsButton.setMessage(Component.literal("Gifts: " + (girlfriend.isGiftsEnabled() ? "on" : "off")));
        forgiveButton.active = girlfriend.isSulking();
        boolean playerSkin = !girlfriend.getSkinOwnerName().isEmpty();
        lookButton.setMessage(Component.literal(playerSkin ? "Skin: " + girlfriend.getSkinOwnerName() + " (reset)" : lookLabel()));
        lookButton.active = playerSkin;
        gatherButton.setMessage(Component.literal("Gather: " + girlfriend.getGatherModeName()));
        jobButton.setMessage(Component.literal("Job: " + girlfriend.getZoneJobName()));
        jobButton.active = girlfriend.getZoneSize() > 0;
        boolean asking = !girlfriend.getPendingAsk().isEmpty();
        askYesButton.visible = false; // she asks you face to face now
        askNoButton.visible = false;
    }

    @Override
    public void tick() {
        super.tick();
        // first time you open her menu: she asks to get to know you
        if (!girlfriend.hasProfile() && girlfriend.isOwnedBy(minecraft.player) && ASKED_PROFILE.add(girlfriend.getId())) {
            minecraft.gui.setScreen(new ProfileScreen(girlfriend, this));
            return;
        }
        if (!girlfriend.isAlive() || minecraft.player == null || girlfriend.distanceToSqr(minecraft.player) > 12 * 12) {
            onClose();
            return;
        }
        refreshLabels();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.fill(left - 1, top - 1, left + PANEL_W + 1, top + panelH + 1, PINK);
        graphics.fill(left, top, left + PANEL_W, top + panelH, 0xF0201820);
        graphics.fill(left + 6, top + 6, left + 98, previewBottom + 2, 0xFF2C2230);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        int boxH = previewBottom - (top + 8);
        int scale = Math.max(16, Math.min(42, (int) (boxH / 2.3f)));
        HerPreview.draw(graphics, left + 8, top + 8, left + 96, previewBottom, scale, girlfriend);

        RelationshipTier tier = girlfriend.getRelationshipTier();
        int x = left + 104;
        graphics.text(font, Component.literal(girlfriend.getDisplayNameForChat()).withColor(0xF5A9F2), x, top + 9, PINK, true);
        graphics.text(font, Component.literal(tier.title).withStyle(tier.color), x + font.width(girlfriend.getDisplayNameForChat()) + 6, top + 9, TEXT, true);
        graphics.text(font, GirlfriendText.hearts(girlfriend.getRelationshipLevel(), 100, 10).append(Component.literal("  " + girlfriend.getRelationshipLevel() + "/100").withColor(MUTED)), x, top + 21, TEXT, false);
        int ls = compact ? 9 : 10;
        bar(graphics, x, top + 33, "Mood", girlfriend.getMoodLevel(), 0xFFFFB3D9);
        bar(graphics, x, top + 33 + ls, "Hunger", girlfriend.getHunger(), 0xFFFFD27F);
        bar(graphics, x, top + 33 + 2 * ls, "Health", (int) (100 * girlfriend.getHealth() / girlfriend.getMaxHealth()), 0xFF8EE89A);
        String status;
        InteractionDef asked = GirlfriendContent.interaction(girlfriend.getPendingAsk());
        if (asked != null) status = "♥ She's asking for \"" + asked.name + "\"... yes?";
        else if (girlfriend.isSulking()) status = "She's sulking... maybe a gift or a sorry?";
        else if (girlfriend.getCravingLevel() >= 50) status = "She keeps glancing at you hopefully~";
        else if (!girlfriend.getRoutineStatus().isEmpty()) status = "Right now: " + girlfriend.getRoutineStatus();
        else status = tier.perk;
        graphics.text(font, font.plainSubstrByWidth(status, 220), x, top + (compact ? 60 : 65), MUTED, false);

        if (hasRearParts()) {
            // the Figure button covers it (bust, hips, waist, rear, thighs)
        }
    }

    /** The Hips buttons only show if some body part (parts/*.json) uses size_setting "rear". */
    private static boolean hasRearParts() {
        return com.beckytidus.girlfriendmod.content.GirlfriendContent.parts().values().stream().anyMatch(p -> "rear".equals(p.sizeSetting));
    }

    private void bar(GuiGraphicsExtractor graphics, int x, int y, String label, int value, int color) {
        graphics.text(font, label, x, y, MUTED, false);
        int bx = x + 40;
        graphics.fill(bx, y + 2, bx + 100, y + 7, 0xFF3A2E3E);
        graphics.fill(bx, y + 2, bx + Math.max(0, Math.min(100, value)), y + 7, color);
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
