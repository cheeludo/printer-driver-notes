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
    public static EntityType<com.beckytidus.girlfriendmod.entity.CarEntity> CAR, SPORTS_CAR, VAN;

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
        Identifier vid = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "van");
        VAN = Registry.register(BuiltInRegistries.ENTITY_TYPE, vid,
            EntityType.Builder.of(com.beckytidus.girlfriendmod.entity.CarEntity::new, MobCategory.MISC).sized(2.0f, 2.2f).clientTrackingRange(10)
                .build(ResourceKey.create(BuiltInRegistries.ENTITY_TYPE.key(), vid)));
    }
}
