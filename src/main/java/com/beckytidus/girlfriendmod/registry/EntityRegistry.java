package com.beckytidus.girlfriendmod.registry;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public class EntityRegistry {
    public static EntityType<GirlFriendEntity> GIRLFRIEND;
    public static EntityType<com.beckytidus.girlfriendmod.entity.FriendEntity> FRIEND;
    public static EntityType<com.beckytidus.girlfriendmod.entity.CarEntity> CAR, SPORTS_CAR, VAN, MUSCLE_CAR, SEMI, TRACTOR, LIMO, GT_CAR, CAR_HAULER, WIDEBODY, FORMULA;
    public static EntityType<com.beckytidus.girlfriendmod.entity.JetEntity> JET;
    public static EntityType<com.beckytidus.girlfriendmod.entity.PrivateJetEntity> PRIVATE_JET;
    public static EntityType<com.beckytidus.girlfriendmod.entity.TrainCarEntity> TRAIN_CAR;
    public static EntityType<com.beckytidus.girlfriendmod.entity.HeliEntity> HELI;
    public static EntityType<com.beckytidus.girlfriendmod.entity.SkyPlaneEntity> SKY_PLANE;
    public static EntityType<com.beckytidus.girlfriendmod.jet.MissileEntity> MISSILE;

    public static void register() {
        Identifier id = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "girlfriend");
        ResourceKey<EntityType<?>> key = ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), id);

        GIRLFRIEND = Registry.register(
                BuiltInRegistries.ENTITY_TYPE,
                id,
                EntityType.Builder.of(GirlFriendEntity::new, MobCategory.CREATURE)
                        .sized(0.9f, 1.9f)
                        .build(key)
        );
        Identifier fid = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "friend");
        FRIEND = Registry.register(BuiltInRegistries.ENTITY_TYPE, fid,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.FriendEntity::new, MobCategory.CREATURE).sized(0.9f, 1.9f)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), fid)));
        Identifier cid = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "car");
        CAR = Registry.register(BuiltInRegistries.ENTITY_TYPE, cid,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.CarEntity::new, MobCategory.MISC).sized(1.9f, 1.1f).clientTrackingRange(10)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), cid)));
        Identifier sid = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "sports_car");
        SPORTS_CAR = Registry.register(BuiltInRegistries.ENTITY_TYPE, sid,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.CarEntity::new, MobCategory.MISC).sized(1.9f, 0.95f).clientTrackingRange(10)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), sid)));
        Identifier mid = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "muscle_car");
        MUSCLE_CAR = Registry.register(BuiltInRegistries.ENTITY_TYPE, mid,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.CarEntity::new, MobCategory.MISC).sized(1.95f, 1.0f).clientTrackingRange(10)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), mid)));
        Identifier semiId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "semi_truck");
        SEMI = Registry.register(BuiltInRegistries.ENTITY_TYPE, semiId,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.CarEntity::new, MobCategory.MISC).sized(2.6f, 3.4f).clientTrackingRange(12)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), semiId)));
        Identifier tractorId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "tractor");
        TRACTOR = Registry.register(BuiltInRegistries.ENTITY_TYPE, tractorId,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.CarEntity::new, MobCategory.MISC).sized(2.0f, 2.6f).clientTrackingRange(10)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), tractorId)));
        Identifier limoId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "limo");
        LIMO = Registry.register(BuiltInRegistries.ENTITY_TYPE, limoId,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.CarEntity::new, MobCategory.MISC).sized(2.1f, 1.9f).clientTrackingRange(12)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), limoId)));
        Identifier gtId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "gt_race_car");
        GT_CAR = Registry.register(BuiltInRegistries.ENTITY_TYPE, gtId,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.CarEntity::new, MobCategory.MISC).sized(1.9f, 0.95f).clientTrackingRange(10)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), gtId)));
        Identifier haulerId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "car_hauler");
        CAR_HAULER = Registry.register(BuiltInRegistries.ENTITY_TYPE, haulerId,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.CarEntity::new, MobCategory.MISC).sized(2.6f, 3.4f).clientTrackingRange(12)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), haulerId)));
        Identifier wideId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "widebody");
        WIDEBODY = Registry.register(BuiltInRegistries.ENTITY_TYPE, wideId,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.CarEntity::new, MobCategory.MISC).sized(1.95f, 0.95f).clientTrackingRange(10)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), wideId)));
        Identifier fId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "formula_car");
        FORMULA = Registry.register(BuiltInRegistries.ENTITY_TYPE, fId,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.CarEntity::new, MobCategory.MISC).sized(1.8f, 0.85f).clientTrackingRange(10)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), fId)));
        Identifier pjId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "private_jet");
        PRIVATE_JET = Registry.register(BuiltInRegistries.ENTITY_TYPE, pjId,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.PrivateJetEntity::new, MobCategory.MISC).sized(3.0f, 3.2f).clientTrackingRange(16).updateInterval(1)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), pjId)));
        Identifier trainId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "train_car");
        TRAIN_CAR = Registry.register(BuiltInRegistries.ENTITY_TYPE, trainId,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.TrainCarEntity::new, MobCategory.MISC).sized(2.9f, 3.8f).clientTrackingRange(16).updateInterval(1)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), trainId)));
        Identifier jid = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "fighter_jet");
        JET = Registry.register(BuiltInRegistries.ENTITY_TYPE, jid,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.JetEntity::new, MobCategory.MISC).sized(4.5f, 2.2f).clientTrackingRange(16).updateInterval(1)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), jid)));
        Identifier hid = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "helicopter");
        HELI = Registry.register(BuiltInRegistries.ENTITY_TYPE, hid,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.HeliEntity::new, MobCategory.MISC).sized(2.6f, 2.4f).clientTrackingRange(16).updateInterval(1)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), hid)));
        Identifier spId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "sky_plane");
        SKY_PLANE = Registry.register(BuiltInRegistries.ENTITY_TYPE, spId,
            EntityType.Builder.<com.beckytidus.girlfriendmod.entity.SkyPlaneEntity>of(com.beckytidus.girlfriendmod.entity.SkyPlaneEntity::new, MobCategory.MISC).sized(6f, 3f)
                .clientTrackingRange(32).updateInterval(1).build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), spId)));
        Identifier misId = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "missile");
        MISSILE = Registry.register(BuiltInRegistries.ENTITY_TYPE, misId,
            EntityType.Builder.<com.beckytidus.girlfriendmod.jet.MissileEntity>of(com.beckytidus.girlfriendmod.jet.MissileEntity::new, MobCategory.MISC).sized(0.5f, 0.5f)
                .clientTrackingRange(16).updateInterval(1).build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), misId)));
        Identifier vid = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "van");
        VAN = Registry.register(BuiltInRegistries.ENTITY_TYPE, vid,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.CarEntity::new, MobCategory.MISC).sized(2.0f, 2.2f).clientTrackingRange(10)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), vid)));
    }
}
