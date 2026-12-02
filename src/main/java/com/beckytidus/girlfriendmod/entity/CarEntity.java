package com.beckytidus.girlfriendmod.entity;

import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Your cars: the little pink convertible, a low fast sports car, and a van with a big cargo hold (more rows with
 * Van Storage Upgrades; sneak-right-click the van to open it). Every one takes dye, and every one is lost if it
 * sinks too deep in water (it sputters for a few seconds first, so you can drive out).
 *
 * The convertible: a little two-seat convertible. Right-click to get in (you drive, she hops into the passenger seat),
 * W/S to go and brake, A/D to steer, Shift to get out. Right-click it with a dye to repaint it; punch it to put
 * it back in your pocket as car keys. It climbs one-block steps.
 */
public class CarEntity extends Mob {
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.INT);
    /** The paint's finish over its colour: {@link #GLOSS}, {@link #GOLD} (metallic gold, whatever the colour) or {@link #CHROME}. */
    private static final EntityDataAccessor<Integer> FINISH = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.INT);
    public static final int GLOSS = 0, GOLD = 1, CHROME = 2;
    public static final String[] FINISHES = {"Gloss", "Gold", "Chrome"};
    /** Neon underglow colour (a dye id), or -1 for none; and which horn it has (see {@link #HORNS}). */
    private static final EntityDataAccessor<Integer> UNDERGLOW = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HORN = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.INT);
    public static final String[] HORNS = {"Classic", "Bell", "Big rig", "Love tune"};
    /** Parked in front of a TV that's on: a drive-in movie (she snuggles over to your seat). */
    private static final EntityDataAccessor<Boolean> DRIVE_IN = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.BOOLEAN);
    /** She's driving (you're in the passenger seat): nobody's controls move it, the city driver does. */
    private static final EntityDataAccessor<Boolean> CHAUFFEUR = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.BOOLEAN);
    /** A police car (white, light bar, sirens: see {@link com.beckytidus.girlfriendmod.city.Wanted}). */
    private static final EntityDataAccessor<Boolean> POLICE = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.BOOLEAN);
    /** The limo: she's sitting beside you (not across), and the sunroof is open. */
    private static final EntityDataAccessor<Boolean> BESIDE = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SUNROOF = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.BOOLEAN);
    /** A hired limo (see {@link com.beckytidus.girlfriendmod.ride.Limo}): its driver drives, it can't be taken, it leaves when you're done. */
    private static final EntityDataAccessor<Boolean> RENTAL = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int LIMO = 6;
    /** The GT race car: a 90s endurance racer, the driver in the middle, a passenger seat set back on the right. */
    public static final int GT = 7;
    /**
     * The car hauler: the semi with an open two-deck trailer that carries six cars. Park it, drive a car up to the foot of
     * its ramps and get out: it's loaded (the lower deck first). Sneak and right-click the hauler to roll the last one off.
     */
    public static final int HAULER = 8;
    /** The widebody classic: an 80s rear-engined coupe on a bolt-on widebody kit, gold by default. */
    public static final int WIDEBODY = 9;
    /** The formula car: a single-seat open-wheel racer (just you: she watches from the side). */
    public static final int FORMULA = 10;
    /** The hauler's layout (the truck faces +z): the trailer's back, its decks' heights, the ramps' foot, the car slots. */
    public static final float HAULER_BACK = -7.4f, HAULER_LOW = 1.1f, HAULER_HIGH = 2.66f, HAULER_RAMP = -9.8f;
    public static final float[] HAULER_SLOTS = {-5.6f, -2.3f, 1.0f};
    /** For tests: cars loaded and unloaded. */
    public static int hauled, unhauled;
    /** For the limo: ticks it's stood empty, ticks you've been riding, and who hired it. */
    public int limoIdle, limoRide;
    /** The champagne's been offered this ride (it waits for her if she was busy asking something else). */
    public boolean limoOffered;
    public long limoParkedAt;
    public java.util.UUID hiredBy;
    /** 0 = convertible, 1 = sports car, 2 = van, 3 muscle, 4 semi, 5 tractor, 6 limo (from the entity type). */
    public final int kind;
    private final double maxSpeed, reverse, accel;
    /** The van's cargo (up to 6 rows; how many are usable is {@link #rows}). */
    public final net.minecraft.world.SimpleContainer cargo = new net.minecraft.world.SimpleContainer(54);
    private int rows = 3;
    /** Ticks spent too deep in water (it's lost at {@link #SINK_TICKS}). */
    private int soaked;
    public static final int SINK_TICKS = 60;
    /** Current speed along the way it faces (blocks / tick); negative = reversing. */
    private double speed;
    /** Client: how far the wheels have rolled, and the steering angle, for the renderer. */
    public float wheelSpin, wheelSpinO, steer, steerO;

    public CarEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        kind = type == com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN ? 2 : type == com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR ? 1
            : type == com.beckytidus.girlfriendmod.registry.EntityRegistry.MUSCLE_CAR ? 3 : type == com.beckytidus.girlfriendmod.registry.EntityRegistry.SEMI ? 4
            : type == com.beckytidus.girlfriendmod.registry.EntityRegistry.TRACTOR ? 5 : type == com.beckytidus.girlfriendmod.registry.EntityRegistry.LIMO ? LIMO
            : type == com.beckytidus.girlfriendmod.registry.EntityRegistry.GT_CAR ? GT
            : type == com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR_HAULER ? HAULER
            : type == com.beckytidus.girlfriendmod.registry.EntityRegistry.WIDEBODY ? WIDEBODY
            : type == com.beckytidus.girlfriendmod.registry.EntityRegistry.FORMULA ? FORMULA : 0;
        maxSpeed = kind == FORMULA ? 1.0 : kind == GT ? 0.95 : kind == WIDEBODY ? 0.9 : kind == HAULER ? 0.62 : kind == LIMO ? 0.5 : kind == 3 ? 1.55 : kind == 1 ? 0.85 : kind == 2 ? 0.42 : kind == 4 ? 0.7 : kind == 5 ? 0.3 : 0.55;
        reverse = kind == 2 ? 0.14 : kind == 4 || kind == HAULER ? 0.1 : kind == 5 ? 0.12 : 0.18;
        accel = kind == 1 || kind == GT || kind == WIDEBODY || kind == FORMULA ? 0.04 : kind == 2 ? 0.018 : kind == 4 || kind == HAULER ? 0.011 : kind == 5 ? 0.014 : 0.025;
        if (kind == 4) entityData.set(COLOR, DyeColor.RED.getId());
        if (kind == 5) entityData.set(COLOR, DyeColor.GREEN.getId());
        if (kind == LIMO) entityData.set(COLOR, DyeColor.BLACK.getId());
        if (kind == GT) entityData.set(COLOR, DyeColor.ORANGE.getId()); // (papaya orange)
        if (kind == HAULER) entityData.set(COLOR, DyeColor.BLACK.getId());
        if (kind == FORMULA) entityData.set(COLOR, DyeColor.RED.getId());
        if (kind == WIDEBODY) {
            entityData.set(COLOR, DyeColor.YELLOW.getId());
            entityData.set(FINISH, GOLD);
        }
    }

    public String kindName() {
        return kind == FORMULA ? "formula car" : kind == GT ? "race car" : kind == HAULER ? "car hauler" : kind == WIDEBODY ? "widebody classic" : kind == LIMO ? "limo" : kind == 3 ? "muscle car" : kind == 1 ? "sports car" : kind == 2 ? "van" : kind == 4 ? "semi truck" : kind == 5 ? "tractor" : "car";
    }

    public int cargoRows() {
        return rows;
    }

    public static AttributeSupplier.Builder createCarAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40.0).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 1.05)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COLOR, getType() == com.beckytidus.girlfriendmod.registry.EntityRegistry.MUSCLE_CAR ? DyeColor.BLACK.getId() : DyeColor.PINK.getId());
        builder.define(FINISH, GLOSS);
        builder.define(DRIVE_IN, false);
        builder.define(UNDERGLOW, -1);
        builder.define(CHAUFFEUR, false);
        builder.define(HORN, 0);
        builder.define(POLICE, false);
        builder.define(BESIDE, false);
        builder.define(SUNROOF, false);
        builder.define(RENTAL, false);
    }

    public boolean isLimo() {
        return kind == LIMO;
    }

    public boolean herBeside() {
        return entityData.get(BESIDE);
    }

    public void setHerBeside(boolean b) {
        entityData.set(BESIDE, b);
    }

    public boolean sunroofOpen() {
        return entityData.get(SUNROOF);
    }

    public void setSunroof(boolean open) {
        entityData.set(SUNROOF, open);
    }

    public boolean isRental() {
        return entityData.get(RENTAL);
    }

    public void setRental(boolean r) {
        entityData.set(RENTAL, r);
        if (r) entityData.set(CHAUFFEUR, true);
    }

    public int getUnderglow() {
        return entityData.get(UNDERGLOW);
    }

    public void setUnderglow(int dyeId) {
        entityData.set(UNDERGLOW, dyeId);
    }

    public boolean isPolice() {
        return entityData.get(POLICE);
    }

    public void setPolice(boolean on) {
        entityData.set(POLICE, on);
    }

    public int getHorn() {
        return entityData.get(HORN);
    }

    public void setHorn(int h) {
        entityData.set(HORN, Math.floorMod(h, HORNS.length));
    }

    /** Beep beep (whichever horn it has). */
    public void honk() {
        if (level().isClientSide()) return;
        var hornSound = switch (getHorn()) {
            case 1 -> SoundEvents.NOTE_BLOCK_BELL.value();
            case 2 -> SoundEvents.NOTE_BLOCK_BASS.value();
            case 3 -> SoundEvents.NOTE_BLOCK_PLING.value();
            default -> SoundEvents.NOTE_BLOCK_DIDGERIDOO.value();
        };
        float pitch = switch (getHorn()) {
            case 1 -> 1.2f;
            case 2 -> 0.5f;
            case 3 -> 1.0f;
            default -> 1.6f;
        };
        level().playSound(null, getX(), getY(), getZ(), hornSound, SoundSource.NEUTRAL, 1.2f, pitch);
        RideTalk.honked(this);
        if (getHorn() == 3) { // a little three-note tune
            float[] notes = {1.26f, 1.5f, 2.0f};
            for (int i = 0; i < notes.length; i++) {
                float n = notes[i];
                com.beckytidus.girlfriendmod.util.Later.run(4 * (i + 1), () -> level().playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.NEUTRAL, 1.2f, n));
            }
        }
        honks++;
    }

    /** For tests. */
    public static int honks;

    public boolean isDriveIn() {
        return entityData.get(DRIVE_IN);
    }

    public void setDriveIn(boolean on) {
        entityData.set(DRIVE_IN, on);
    }

    /** A spot on the hood, in world space: side = + to the car's left (driver side), forward = blocks toward the nose. */
    public Vec3 hoodSpot(double side, double forward) {
        if (kind == 2) return position().add(new Vec3(side, 2.05, forward - 1.2).yRot(-getYRot() * ((float) Math.PI / 180F))); // up on the van's roof
        return position().add(new Vec3(side, kind == 1 || kind == GT ? 0.55 : 0.7, forward).yRot(-getYRot() * ((float) Math.PI / 180F)));
    }

    public DyeColor getColor() {
        return DyeColor.byId(entityData.get(COLOR));
    }

    public void setColor(DyeColor c) {
        entityData.set(COLOR, c.getId());
    }

    /** Stops it dead where it is (for the tests' pictures, and a tow). */
    public void halt() {
        speed = 0;
        vx = vz = 0;
        setDeltaMovement(Vec3.ZERO);
    }

    public int getFinish() {
        return entityData.get(FINISH);
    }

    public void setFinish(int f) {
        entityData.set(FINISH, Math.floorMod(f, FINISHES.length));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("CarColor", entityData.get(COLOR));
        output.putInt("CarFinish", getFinish());
        output.putInt("Underglow", getUnderglow());
        output.putInt("Horn", getHorn());
        if (isPolice()) output.putBoolean("Police", true);
        if (isRental()) output.putBoolean("Rental", true);
        if (hiredBy != null) output.putString("HiredBy", hiredBy.toString());
        if (kind == 2) {
            output.putInt("CargoRows", rows);
            net.minecraft.core.NonNullList<ItemStack> items = net.minecraft.core.NonNullList.withSize(54, ItemStack.EMPTY);
            for (int i = 0; i < 54; i++) items.set(i, cargo.getItem(i));
            net.minecraft.world.ContainerHelper.saveAllItems(output, items);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setFinish(input.getIntOr("CarFinish", kind == WIDEBODY ? GOLD : GLOSS));
        entityData.set(COLOR, input.getIntOr("CarColor", kind == GT ? DyeColor.ORANGE.getId() : kind == FORMULA ? DyeColor.RED.getId() : kind == WIDEBODY ? DyeColor.YELLOW.getId() : kind == 3 || kind == HAULER ? DyeColor.BLACK.getId() : kind == 4 ? DyeColor.RED.getId() : kind == 5 ? DyeColor.GREEN.getId() : DyeColor.PINK.getId()));
        setUnderglow(input.getIntOr("Underglow", -1));
        setHorn(input.getIntOr("Horn", 0));
        setPolice(input.getBooleanOr("Police", false)); // (a police car you took stays one)
        setRental(input.getBooleanOr("Rental", false));
        String hb = input.getStringOr("HiredBy", "");
        hiredBy = hb.isEmpty() ? null : java.util.UUID.fromString(hb);
        if (kind == 2) {
            rows = Math.clamp(input.getIntOr("CargoRows", 3), 3, 6);
            net.minecraft.core.NonNullList<ItemStack> items = net.minecraft.core.NonNullList.withSize(54, ItemStack.EMPTY);
            net.minecraft.world.ContainerHelper.loadAllItems(input, items);
            for (int i = 0; i < 54; i++) cargo.setItem(i, items.get(i));
        }
    }

    // ---------------------------------------------------------------- the van's cargo

    /** Opens the cargo hold (as many rows as it has upgrades for). */
    public void openCargo(net.minecraft.server.level.ServerPlayer player) {
        net.minecraft.world.inventory.MenuType<?> type = switch (rows) {
            case 4 -> net.minecraft.world.inventory.MenuType.GENERIC_9x4;
            case 5 -> net.minecraft.world.inventory.MenuType.GENERIC_9x5;
            case 6 -> net.minecraft.world.inventory.MenuType.GENERIC_9x6;
            default -> net.minecraft.world.inventory.MenuType.GENERIC_9x3;
        };
        int r = rows;
        player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, p) -> new net.minecraft.world.inventory.ChestMenu(type, id, inv, cargo, r),
            net.minecraft.network.chat.Component.literal(getCustomName() != null ? getCustomName().getString() + "'s cargo" : "Van cargo (" + r * 9 + " slots)")));
        playSound(SoundEvents.BARREL_OPEN, 0.8f, 1.1f);
    }

    /** A Van Storage Upgrade: one more row (up to 6). Returns false when it's already full size. */
    public boolean upgradeCargo() {
        if (kind != 2 || rows >= 6) return false;
        rows++;
        return true;
    }

    /** Drops everything in the cargo hold on the ground. */
    private void dropCargo(ServerLevel level) {
        for (int i = 0; i < cargo.getContainerSize(); i++) {
            ItemStack st = cargo.removeItemNoUpdate(i);
            if (!st.isEmpty()) spawnAtLocation(level, st);
        }
    }

    // ---------------------------------------------------------------- getting in

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (isRental()) { // a hired limo: no paint jobs, no keys, just climb in the back
            if (player.isSecondaryUseActive()) {
                honk();
                return InteractionResult.SUCCESS;
            }
            if (getPassengers().size() >= 2) return InteractionResult.PASS;
            if (!level().isClientSide()) player.startRiding(this);
            return InteractionResult.SUCCESS;
        }
        String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (path.endsWith("_dye")) {
            DyeColor c = DyeColor.byName(path.substring(0, path.length() - 4), null);
            if (c != null) {
                if (!level().isClientSide()) {
                    setColor(c);
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                    playSound(SoundEvents.DYE_USE, 1f, 1f);
                }
                return InteractionResult.SUCCESS;
            }
        }
        if (kind == 2 && stack.is(ItemRegistry.VAN_UPGRADE)) {
            if (!level().isClientSide()) {
                if (upgradeCargo()) {
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                    playSound(SoundEvents.SMITHING_TABLE_USE, 1f, 1.2f);
                    player.sendSystemMessage(net.minecraft.network.chat.Component.literal("🚐 Cargo hold: " + rows + " rows (" + rows * 9 + " slots)").withColor(0xFF9FD0));
                } else player.sendSystemMessage(net.minecraft.network.chat.Component.literal("🚐 The cargo hold is already as big as it gets (6 rows).").withColor(0xB9A9C0));
            }
            return InteractionResult.SUCCESS;
        }
        if (kind == 2 && player.isSecondaryUseActive()) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) openCargo(sp);
            return InteractionResult.SUCCESS;
        }
        if (kind == HAULER && player.isSecondaryUseActive() && carsAboard() > 0) {
            if (!level().isClientSide()) unloadOne();
            return InteractionResult.SUCCESS;
        }
        if (player.isSecondaryUseActive()) {
            // honk!
            honk();
            return InteractionResult.SUCCESS;
        }
        if (people() >= seats()) return InteractionResult.PASS;
        if (!level().isClientSide()) player.startRiding(this);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        if (kind == HAULER && passenger instanceof CarEntity) return carsAboard() < 2 * HAULER_SLOTS.length;
        return people() < seats();
    }

    /** How many people it seats (the formula car just one). */
    public int seats() {
        return kind == FORMULA ? 1 : 2;
    }

    /** People aboard (the hauler's cars don't count). */
    public int people() {
        int n = 0;
        for (Entity e : getPassengers()) if (!(e instanceof CarEntity)) n++;
        return n;
    }

    /** Cars on the hauler's decks. */
    public int carsAboard() {
        int n = 0;
        for (Entity e : getPassengers()) if (e instanceof CarEntity) n++;
        return n;
    }

    /** Can this car go on a hauler? (Cars, not the van, the trucks, the tractor or the limo.) */
    public boolean haulable() {
        return kind == 0 || kind == 1 || kind == 3 || kind == GT || kind == WIDEBODY || kind == FORMULA;
    }

    /** The hauler, parked: load an empty car waiting at the foot of its ramps. */
    private void loadFromRamp() {
        if (carsAboard() >= 2 * HAULER_SLOTS.length || getControllingPassenger() != null) return;
        Vec3 foot = position().add(new Vec3(0, 0, HAULER_RAMP + 0.4).yRot(-getYRot() * ((float) Math.PI / 180F)));
        for (CarEntity c : level().getEntitiesOfClass(CarEntity.class, new net.minecraft.world.phys.AABB(foot, foot).inflate(2.6, 1.5, 2.6))) {
            if (c == this || !c.haulable() || c.isVehicle() || c.isPassenger() || c.traffic != null || c.isRental()) continue;
            if (c.startRiding(this, true, true)) {
                hauled++;
                playSound(SoundEvents.PISTON_EXTEND, 1f, 0.8f);
                return;
            }
        }
    }

    /** The hauler: roll the last car off, down the ramps and out behind. Returns false if there's none. */
    public boolean unloadOne() {
        CarEntity last = null;
        for (Entity e : getPassengers()) if (e instanceof CarEntity c) last = c;
        if (last == null) return false;
        last.stopRiding();
        Vec3 at = position().add(new Vec3(0, 0, HAULER_RAMP - 2.2).yRot(-getYRot() * ((float) Math.PI / 180F)));
        last.snapTo(at.x, getY(), at.z, getYRot() + 180, 0);
        unloadCooldown = 60;
        unhauled++;
        playSound(SoundEvents.IRON_TRAPDOOR_OPEN, 1f, 0.9f);
        return true;
    }

    /** Ticks after an unload before the ramps take a car again (so it isn't loaded straight back). */
    private int unloadCooldown;

    /** The driver is whoever got in first (if it's a player). */
    @Override
    public LivingEntity getControllingPassenger() {
        if (entityData.get(CHAUFFEUR) || isRental()) return null;
        for (Entity e : getPassengers()) if (e instanceof Player p) return p; // (on the hauler, a loaded car can come first)
        return null;
    }

    /** Driver on the left, passenger on the right, both low in the seats. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        int i = getPassengers().indexOf(passenger);
        if (kind == HAULER) {
            // the cars on the decks (the lower deck first, back to front); people count among themselves
            int car = 0, person = 0;
            for (Entity e : getPassengers()) {
                if (e == passenger) break;
                if (e instanceof CarEntity) car++;
                else person++;
            }
            if (passenger instanceof CarEntity) {
                int slot = Math.min(car, 2 * HAULER_SLOTS.length - 1);
                return new Vec3(0, slot < HAULER_SLOTS.length ? HAULER_LOW : HAULER_HIGH, HAULER_SLOTS[slot % HAULER_SLOTS.length]).yRot(-getYRot() * ((float) Math.PI / 180F));
            }
            i = person;
        }
        if (kind == LIMO) {
            // you on the back seat; her across from you (facing you) or beside you on your right
            boolean you = passenger instanceof Player;
            float x = you ? com.beckytidus.girlfriendmod.ride.Cabin.LIMO_YOU_X : herBeside() ? com.beckytidus.girlfriendmod.ride.Cabin.LIMO_BESIDE_X : com.beckytidus.girlfriendmod.ride.Cabin.LIMO_HER_X;
            float z = you || herBeside() ? com.beckytidus.girlfriendmod.ride.Cabin.LIMO_YOU_Z : com.beckytidus.girlfriendmod.ride.Cabin.LIMO_HER_Z;
            return new Vec3(x, com.beckytidus.girlfriendmod.ride.Cabin.LIMO_SEAT_Y, z).yRot(-getYRot() * ((float) Math.PI / 180F));
        }
        if (entityData.get(CHAUFFEUR) && getPassengers().size() > 1) i = 1 - Math.min(1, i); // she's at the wheel: swap seats
        if (kind == 5) // the tractor: you in the seat, her perched on the left fender
            return new Vec3(i <= 0 ? 0 : 0.82, i <= 0 ? 1.2 : 1.62, i <= 0 ? -0.35 : -0.55).yRot(-getYRot() * ((float) Math.PI / 180F));
        if (kind == FORMULA) return new Vec3(0, 0.12, -0.05).yRot(-getYRot() * ((float) Math.PI / 180F)); // (lying back in the tub)
        if (kind == GT) // the driver in the middle; the passenger seat set back a little on the right
            return new Vec3(i <= 0 ? 0 : -0.44, 0.26, i <= 0 ? 0.02 : -0.34).yRot(-getYRot() * ((float) Math.PI / 180F));
        double side = (i <= 0 ? 1 : -1) * (kind == 2 ? 0.42 : kind == 4 || kind == HAULER ? 0.52 : kind == 1 || kind == 3 ? 0.34 : 0.36); // +x is the car's left when it faces +z
        double up = kind == 2 ? 0.62 : kind == 4 || kind == HAULER ? 1.45 : kind == 1 ? 0.3 : kind == 3 ? 0.34 : 0.42, fwd = kind == 2 ? 0.45 : kind == 4 || kind == HAULER ? 3.3 : kind == 1 ? -0.15 : kind == 3 ? -0.25 : -0.05;
        return new Vec3(side, up, fwd).yRot(-getYRot() * ((float) Math.PI / 180F));
    }

    /** Everyone sits facing the way the car points (you can still look around, like in a boat). */
    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        super.positionRider(passenger, move);
        if (passenger instanceof CarEntity c) { // a car on the hauler points the way the hauler does
            c.setYRot(getYRot());
            c.yRotO = yRotO;
            c.setYBodyRot(getYRot());
            c.setYHeadRot(getYRot());
            return;
        }
        if (kind == LIMO && !(passenger instanceof Player) && !herBeside()) {
            // across from you: she faces the back of the car
            float face = getYRot() + 180;
            if (passenger instanceof LivingEntity le) le.setYBodyRot(face);
            float f = net.minecraft.util.Mth.wrapDegrees(passenger.getYRot() - face), g = net.minecraft.util.Mth.clamp(f, -70, 70);
            passenger.setYRot(passenger.getYRot() + g - f);
            passenger.yRotO += g - f;
            passenger.setYHeadRot(passenger.getYRot());
            return;
        }
        if (passenger instanceof LivingEntity le) le.setYBodyRot(getYRot());
        if (!(passenger instanceof Player)) clamp(passenger, 70);
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (kind == LIMO && !(passenger instanceof Player)) {
            setHerBeside(false);
            setSunroof(false);
        }
    }

    @Override
    public void onPassengerTurned(Entity passenger) {
        clamp(passenger, 110);
    }

    private void clamp(Entity e, float max) {
        float f = net.minecraft.util.Mth.wrapDegrees(e.getYRot() - getYRot());
        float g = net.minecraft.util.Mth.clamp(f, -max, max);
        e.yRotO += g - f;
        e.setYRot(e.getYRot() + g - f);
        e.setYHeadRot(e.getYRot());
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 side = new Vec3(getPassengers().indexOf(passenger) <= 0 ? 1.6 : -1.6, 0, 0).yRot(-getYRot() * ((float) Math.PI / 180F));
        return position().add(side);
    }

    // ---------------------------------------------------------------- driving

    // ---------------------------------------------------------------- the muscle car: momentum, grip and drifting

    /** Set on the client by the keys (client CarControls): the handbrake (Space). */
    public static volatile boolean handbrakeKey;
    /** The muscle car's real velocity (it can point one way and slide another). */
    private double vx, vz;
    /** Client: how much it's sliding sideways right now (for smoke and the renderer). */
    public float slip;

    /** Every car but the van slides: momentum, grip, the handbrake (Space) and drifting. The van just drives. */
    public boolean slides() {
        return kind == 0 || kind == 1 || kind == 3 || kind == GT || kind == WIDEBODY || kind == FORMULA; // (not the van, the semi or the tractor)
    }

    /** Top speed (blocks a tick) in the sliding model: the muscle car, the sports car, the convertible. */
    private double slideTop() {
        return kind == FORMULA ? 2.15 : kind == GT ? 1.95 : kind == WIDEBODY ? 1.75 : kind == 3 ? 1.55 : kind == 1 ? 1.7 : 1.15;
    }

    private void muscleTick(Player driver) {
        Vec3 f = Vec3.directionFromRotation(0, getYRot());
        double fx = f.x, fz = f.z, rx = -fz, rz = fx;            // forward, and to the car's left
        double vf = vx * fx + vz * fz, vs = vx * rx + vz * rz;    // speed along the nose, and sideways
        boolean handbrake = handbrakeKey && level().isClientSide();
        double top = slideTop();
        // engine and brakes: the muscle car has lots of torque low down; the sports car pulls hard; the convertible is gentle
        double low = kind == FORMULA ? 0.078 : kind == WIDEBODY ? 0.064 : kind == GT ? 0.068 : kind == 3 ? 0.07 : kind == 1 ? 0.06 : 0.045, high = kind == FORMULA ? 0.046 : kind == WIDEBODY ? 0.034 : kind == GT ? 0.04 : kind == 3 ? 0.035 : kind == 1 ? 0.032 : 0.022;
        if (driver.zza > 0) vf += (vf < 0.6 ? low : high) * (1 - vf / top);
        else if (driver.zza < 0) vf = vf > 0.05 ? vf - 0.09 : Math.max(-0.35, vf - 0.03);
        else vf *= 0.985;
        if (handbrake) vf *= 0.975;
        // grip: the tyres kill sideways motion, less so at speed, much less on the handbrake or with the throttle pinned mid-turn
        double speedFrac = Math.min(1, Math.abs(vf) / top);
        // (the sports car grips hardest; the muscle car's back end steps out under power)
        double keep = handbrake ? (kind == 1 || kind == GT ? 0.955 : 0.965) : (kind == FORMULA ? 0.3 : kind == GT ? 0.4 : kind == WIDEBODY ? 0.5 : kind == 1 ? 0.45 : kind == 3 ? 0.55 : 0.5) + 0.33 * speedFrac;
        if (kind == 3 && driver.zza > 0 && Math.abs(driver.xxa) > 0 && speedFrac > 0.35) keep = Math.max(keep, 0.9); // power oversteer
        vs *= keep;
        // steering: quick at low speed, calmer at high speed, sharper on the handbrake
        double rolling = Math.min(1, Math.abs(vf) / 0.15);
        float steerRate = (float) ((5.2 - 2.4 * speedFrac) * rolling * (handbrake ? 1.7 : 1.0) * Math.signum(vf == 0 ? 1 : vf));
        float turn = driver.xxa * steerRate;
        setYRot(getYRot() - turn);
        yRotO = getYRot() + turn;
        // the velocity stays in the world: re-express it on the new heading
        vx = fx * vf + rx * vs;
        vz = fz * vf + rz * vs;
        if (horizontalCollision) {
            vx *= 0.35;
            vz *= 0.35;
        }
        slip = (float) Math.abs(vs);
        speed = vf;
        setXRot(0);
        yBodyRot = getYRot();
        yHeadRot = getYRot();
        steer = driver.xxa;
        // tyre smoke when it's sliding or doing a burnout
        if (level().isClientSide() && (slip > 0.18 || (driver.zza > 0 && vf < 0.4 && handbrake))) {
            for (int side : new int[]{-1, 1}) {
                Vec3 w = position().add(new Vec3(side * 0.8, 0.15, -1.1).yRot(-getYRot() * ((float) Math.PI / 180F)));
                level().addParticle(net.minecraft.core.particles.ParticleTypes.CLOUD, w.x, w.y, w.z, 0, 0.02, 0);
            }
        }
    }

    @Override
    public void travel(Vec3 input) {
        if (traffic != null) return; // the traffic driver moves it
        if (!slides() || getControllingPassenger() == null || !isLocalInstanceAuthoritative()) {
            super.travel(input);
            return;
        }
        double vy = onGround() ? -0.08 : getDeltaMovement().y - 0.08;
        Vec3 v = new Vec3(vx, vy, vz);
        setDeltaMovement(v);
        move(net.minecraft.world.entity.MoverType.SELF, v);
        if (onGround()) setDeltaMovement(getDeltaMovement().multiply(1, 0, 1));
    }

    @Override
    protected void tickRidden(Player driver, Vec3 input) {
        if (slides()) {
            super.tickRidden(driver, input);
            muscleTick(driver);
            return;
        }
        super.tickRidden(driver, input);
        double target = driver.zza > 0 ? maxSpeed : driver.zza < 0 ? -reverse : 0;
        double rate = driver.zza == 0 ? 0.04 : (Math.signum(target) != Math.signum(speed) && speed != 0 ? 0.09 : accel); // braking is quicker than speeding up
        speed += Math.clamp(target - speed, -rate, rate);
        if (Math.abs(speed) < 0.004 && driver.zza == 0) speed = 0;
        if (!onGround()) speed *= 0.98;
        if (horizontalCollision) speed *= 0.5;
        // steer: only while rolling, the other way when reversing
        float grip = (float) Math.min(1, Math.abs(speed) / 0.12);
        float turn = driver.xxa * (kind == 2 ? 3.4f : kind == 4 || kind == HAULER ? 2.2f : kind == 5 ? 3.8f : kind == 1 ? 4.6f : 4.2f) * grip * (speed >= 0 ? 1 : -1);
        setYRot(getYRot() - turn);
        yRotO = getYRot() + turn;
        setXRot(0);
        yBodyRot = getYRot();
        yHeadRot = getYRot();
        steer = driver.xxa;
    }

    @Override
    protected Vec3 getRiddenInput(Player driver, Vec3 input) {
        return speed == 0 ? Vec3.ZERO : new Vec3(0, 0, speed > 0 ? 1 : -1);
    }

    @Override
    protected float getRiddenSpeed(Player driver) {
        return (float) Math.abs(speed);
    }

    /** Cars shrug off drops (off a ramp, a hill): nobody inside gets hurt by the landing. */
    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source) {
        for (Entity e : getPassengers()) e.resetFallDistance();
        return false;
    }

    private boolean valetChecked;
    /** Set while it's a city traffic car (driving itself); cleared the moment someone gets in. Never saved. */
    private com.beckytidus.girlfriendmod.city.Traffic.Driver traffic;

    public boolean isTraffic() {
        return traffic != null;
    }

    public com.beckytidus.girlfriendmod.city.Traffic.Driver trafficDriver() {
        return traffic;
    }

    public void makeTraffic(com.beckytidus.girlfriendmod.city.Traffic.Driver d) {
        traffic = d;
        setNoGravity(true);
        entityData.set(CHAUFFEUR, d.chauffeur);
    }

    public boolean herDriving() {
        return entityData.get(CHAUFFEUR);
    }

    /** Back to normal (she's done driving, or a traffic car gets taken). */
    public void clearTraffic() {
        traffic = null;
        entityData.set(CHAUFFEUR, false);
        setNoGravity(false);
        speed = 0;
        vx = 0;
        vz = 0;
        setDeltaMovement(Vec3.ZERO);
    }

    @Override
    public boolean shouldBeSaved() {
        return (traffic == null || traffic.chauffeur) && super.shouldBeSaved();
    }

    @Override
    public void tick() {
        if (kind == LIMO && !level().isClientSide()) com.beckytidus.girlfriendmod.ride.Limo.tick(this);
        if (isRemoved()) return;
        if (!level().isClientSide() && traffic != null && kind != LIMO) {
            boolean player = false;
            for (Entity e : getPassengers()) if (e instanceof Player) player = true;
            if (traffic.chauffeur) {
                // she's driving you: stop if you got out, pull up when you're there
                if (!player || !com.beckytidus.girlfriendmod.city.Traffic.drive(this, traffic)) com.beckytidus.girlfriendmod.city.Chauffeur.stop(this, !player);
                else if (traffic.done) com.beckytidus.girlfriendmod.city.Chauffeur.arrive(this);
            } else if (traffic.police && !getPassengers().isEmpty()) {
                // you jumped in a police car. Bold.
                traffic = null;
                setNoGravity(false);
                speed = 0;
                for (Entity e : getPassengers())
                    if (e instanceof net.minecraft.server.level.ServerPlayer sp) com.beckytidus.girlfriendmod.city.Wanted.add(sp, 2, "stole a police car");
            } else if (traffic.police) {
                var nd = com.beckytidus.girlfriendmod.city.Wanted.chase(this, traffic);
                if (nd == null) {
                    discard();
                    return;
                }
                traffic = nd;
            } else if (!getPassengers().isEmpty()) {
                // someone got in: it's theirs now
                traffic = null;
                setNoGravity(false);
                speed = 0;
            } else if (!com.beckytidus.girlfriendmod.city.Traffic.drive(this, traffic)) {
                discard();
                return;
            }
        }
        if (!level().isClientSide()) {
            if (!valetChecked) {
                valetChecked = true;
                if (Valet.retired(this)) { // replaced by a fresh one while it was parked out of reach
                    discard();
                    return;
                }
            }
            if (getControllingPassenger() instanceof net.minecraft.server.level.ServerPlayer driver && tickCount % 20 == 0) Valet.remember(driver, this);
            if (kind == HAULER) {
                if (unloadCooldown > 0) unloadCooldown--;
                else if (tickCount % 5 == 0) loadFromRamp();
            }
        }
        for (Entity e : getPassengers()) e.resetFallDistance();
        super.tick();
        wheelSpinO = wheelSpin;
        steerO = steer;
        double dx = getX() - xo, dz = getZ() - zo, moved = Math.sqrt(dx * dx + dz * dz);
        Vec3 look = Vec3.directionFromRotation(0, getYRot());
        double along = dx * look.x + dz * look.z;
        wheelSpin += (float) (along / 0.22); // radians: distance / wheel radius
        if (getPassengers().isEmpty() && isDriveIn() && !level().isClientSide()) setDriveIn(false);
        if (level() instanceof ServerLevel sl) sinkTick(sl);
        if (getControllingPassenger() == null) {
            speed *= 0.8;
            steer *= 0.7f;
            vx *= 0.8;
            vz *= 0.8;
            slip = 0;
        }
        if (!level().isClientSide() && tickCount % 5 == 0) RideTalk.car(this, slip, horizontalCollision);
        if (!level().isClientSide() && moved > 0.08 && tickCount % 12 == 0)
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.MINECART_RIDING, SoundSource.NEUTRAL, kind == 3 ? 0.14f : 0.08f, (kind == 3 ? 0.4f : 0.6f) + (float) moved * (kind == 3 ? 0.5f : 1f));
    }

    /** Too deep in water (over the doors) for a few seconds and the engine floods: the car is gone. */
    private void sinkTick(ServerLevel level) {
        double deep = getFluidHeight(net.minecraft.tags.FluidTags.WATER);
        if (deep < (kind == 2 ? 1.3 : 0.8)) {
            soaked = Math.max(0, soaked - 2);
            return;
        }
        soaked++;
        if (soaked % 10 == 0) level.sendParticles(net.minecraft.core.particles.ParticleTypes.BUBBLE, getX(), getY() + 0.8, getZ(), 12, 0.6, 0.3, 0.6, 0.05);
        if (soaked == 20 && getFirstPassenger() instanceof Player p)
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal("🌊 Your " + kindName() + " is flooding! Get it out of the water!").withColor(0xFF7070));
        if (soaked == 40) playSound(SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 1f, 0.6f);
        if (soaked >= SINK_TICKS) sink(level);
    }

    /** Lost to the water: everyone climbs out, the cargo floats up, and the car is gone. */
    public void sink(ServerLevel level) {
        Player owner = getFirstPassenger() instanceof Player p ? p : null;
        ejectPassengers();
        if (kind == 2) dropCargo(level);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.BUBBLE_COLUMN_UP, getX(), getY() + 0.5, getZ(), 40, 0.8, 0.6, 0.8, 0.1);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.NEUTRAL, 1f, 0.5f);
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(24)))
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal("🌊 The " + kindName() + " sank. It's gone...").withColor(0xB9A9C0));
        discard();
    }

    public int soakedTicks() {
        return soaked;
    }

    /** No AI: it only goes where you drive it. */
    @Override
    protected void registerGoals() {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /** The cargo, to carry in the van's keys when you pack it away (so nothing is lost). */
    private net.minecraft.nbt.CompoundTag cargoTag() {
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.putInt("CargoRows", rows);
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        var ops = registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        for (int i = 0; i < cargo.getContainerSize(); i++) {
            ItemStack st = cargo.getItem(i);
            if (st.isEmpty()) continue;
            var enc = ItemStack.CODEC.encodeStart(ops, st).result();
            if (enc.isEmpty()) continue;
            net.minecraft.nbt.CompoundTag e = new net.minecraft.nbt.CompoundTag();
            e.putInt("Slot", i);
            e.put("Item", enc.get());
            list.add(e);
        }
        t.put("Cargo", list);
        return t;
    }

    /** Unpacks the cargo from keys (see {@link #cargoTag}). */
    public void loadCargoTag(net.minecraft.nbt.CompoundTag t) {
        rows = Math.clamp(t.getIntOr("CargoRows", 3), 3, 6);
        var ops = registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        for (net.minecraft.nbt.Tag el : t.getListOrEmpty("Cargo")) {
            if (!(el instanceof net.minecraft.nbt.CompoundTag e)) continue;
            int slot = e.getIntOr("Slot", -1);
            var item = e.get("Item");
            if (slot < 0 || slot >= 54 || item == null) continue;
            ItemStack.CODEC.parse(ops, item).result().ifPresent(st -> cargo.setItem(slot, st));
        }
    }

    @Override
    public boolean canBeCollidedWith(Entity other) {
        return true;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    /** Punch it (when nobody's in it) to pick it up as car keys. Nothing else hurts it. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (isRental()) return false; // (a hired limo isn't yours to take)
        if (source.getEntity() instanceof Player p && getPassengers().isEmpty() && !(isPolice() && isTraffic())) {
            ItemStack keys = new ItemStack(kind == FORMULA ? ItemRegistry.FORMULA_KEYS : kind == HAULER ? ItemRegistry.CAR_HAULER_KEYS : kind == WIDEBODY ? ItemRegistry.WIDEBODY_KEYS : kind == GT ? ItemRegistry.GT_CAR_KEYS : kind == 3 ? ItemRegistry.MUSCLE_CAR_KEYS : kind == 2 ? ItemRegistry.VAN_KEYS : kind == 1 ? ItemRegistry.SPORTS_CAR_KEYS
                : kind == 4 ? ItemRegistry.SEMI_KEYS : kind == 5 ? ItemRegistry.TRACTOR_KEYS : ItemRegistry.CAR_KEYS);
            net.minecraft.nbt.CompoundTag keyTag = kind == 2 ? cargoTag() : new net.minecraft.nbt.CompoundTag();
            keyTag.putInt("Finish", getFinish());
            keys.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(keyTag));
            keys.set(net.minecraft.core.component.DataComponents.BASE_COLOR, getColor());
            if (!p.getInventory().add(keys)) spawnAtLocation(level, keys);
            playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1f, 1.2f);
            discard();
            return true;
        }
        return false;
    }

}
