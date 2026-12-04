package com.beckytidus.girlfriendmod;

import com.beckytidus.girlfriendmod.chat.GirlfriendChatHandler;
import com.beckytidus.girlfriendmod.command.GirlFriendCommand;
import com.beckytidus.girlfriendmod.config.GirlfriendConfig;
import com.beckytidus.girlfriendmod.dialogue.DelayedChatReply;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActions;
import com.beckytidus.girlfriendmod.registry.EntityRegistry;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTabs;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GirlfriendMod implements ModInitializer {
	public static final String MOD_ID = "girlfriend-mod";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	private static final double COMPANION_RANGE = 24.0;

	@Override
	public void onInitialize() {
		GirlfriendConfig.load();
		ServerLifecycleEvents.SERVER_STARTING.register(server -> GirlfriendContent.load());
		// jobs, dates, races and wanted stars belong to one world: none carry over to the next one you open
		// (chunks the builder held loaded are let go before the world is saved, so they don't stay loaded for ever)
		ServerLifecycleEvents.SERVER_STOPPING.register(com.beckytidus.girlfriendmod.city.BuildQueue::releaseAll);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			com.beckytidus.girlfriendmod.city.Courier.forgetAll();
			com.beckytidus.girlfriendmod.city.DateNight.forgetAll();
			com.beckytidus.girlfriendmod.city.Wanted.forgetAll();
			com.beckytidus.girlfriendmod.city.Race.forgetAll();
			com.beckytidus.girlfriendmod.city.Traffic.forgetAll();
			com.beckytidus.girlfriendmod.city.AirTraffic.forgetAll();
			com.beckytidus.girlfriendmod.city.HighwayTraffic.forgetAll();
			com.beckytidus.girlfriendmod.city.StreetTraffic.forgetAll();
			com.beckytidus.girlfriendmod.ride.Trains.forget();
			com.beckytidus.girlfriendmod.city.Railway.forget();
			com.beckytidus.girlfriendmod.city.Civic.forgetAll();
			com.beckytidus.girlfriendmod.city.Sports.forgetAll();
			com.beckytidus.girlfriendmod.shop.ShopServer.forgetAll();
			com.beckytidus.girlfriendmod.command.Travel.GPS.clear();
		});
		EntityRegistry.register();
		ItemRegistry.register();
		FabricDefaultAttributeRegistry.register(EntityRegistry.GIRLFRIEND, GirlFriendEntity.createGirlfriendAttributes());
		FabricDefaultAttributeRegistry.register(EntityRegistry.FRIEND, GirlFriendEntity.createGirlfriendAttributes());
		FabricDefaultAttributeRegistry.register(EntityRegistry.CAR, com.beckytidus.girlfriendmod.entity.CarEntity.createCarAttributes());
		FabricDefaultAttributeRegistry.register(EntityRegistry.SPORTS_CAR, com.beckytidus.girlfriendmod.entity.CarEntity.createCarAttributes());
		FabricDefaultAttributeRegistry.register(EntityRegistry.VAN, com.beckytidus.girlfriendmod.entity.CarEntity.createCarAttributes());
		FabricDefaultAttributeRegistry.register(EntityRegistry.MUSCLE_CAR, com.beckytidus.girlfriendmod.entity.CarEntity.createCarAttributes());
		FabricDefaultAttributeRegistry.register(EntityRegistry.SEMI, com.beckytidus.girlfriendmod.entity.CarEntity.createCarAttributes());
		FabricDefaultAttributeRegistry.register(EntityRegistry.TRACTOR, com.beckytidus.girlfriendmod.entity.CarEntity.createCarAttributes());
		FabricDefaultAttributeRegistry.register(EntityRegistry.LIMO, com.beckytidus.girlfriendmod.entity.CarEntity.createCarAttributes());
		FabricDefaultAttributeRegistry.register(EntityRegistry.GT_CAR, com.beckytidus.girlfriendmod.entity.CarEntity.createCarAttributes());
		FabricDefaultAttributeRegistry.register(EntityRegistry.CAR_HAULER, com.beckytidus.girlfriendmod.entity.CarEntity.createCarAttributes());
		FabricDefaultAttributeRegistry.register(EntityRegistry.WIDEBODY, com.beckytidus.girlfriendmod.entity.CarEntity.createCarAttributes());
		FabricDefaultAttributeRegistry.register(EntityRegistry.FORMULA, com.beckytidus.girlfriendmod.entity.CarEntity.createCarAttributes());
		FabricDefaultAttributeRegistry.register(EntityRegistry.PRIVATE_JET, com.beckytidus.girlfriendmod.entity.PrivateJetEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(EntityRegistry.TRAIN_CAR, com.beckytidus.girlfriendmod.entity.TrainCarEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(EntityRegistry.JET, com.beckytidus.girlfriendmod.entity.JetEntity.createJetAttributes());
		FabricDefaultAttributeRegistry.register(EntityRegistry.HELI, com.beckytidus.girlfriendmod.entity.HeliEntity.createHeliAttributes());
		com.beckytidus.girlfriendmod.util.ModSettings.load();
		com.beckytidus.girlfriendmod.interaction.OwnerEvents.register();
		com.beckytidus.girlfriendmod.talk.Senses.init();
		GirlFriendCommand.register();
		GirlfriendChatHandler.register();
		GirlfriendActions.register();
		ServerTickEvents.END_SERVER_TICK.register(DelayedChatReply::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.BuildQueue::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.CityLife::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.Traffic::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.Wanted::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.Courier::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.DateNight::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.Properties::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.Vegas::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.Museum::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.AirTraffic::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.HighwayTraffic::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.ride.Trains::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.interaction.GymDay::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.interaction.DateDay::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.StreetTraffic::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.Civic::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.Sports::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.shop.ShopServer::tick);
		// bells: the counters at the mall's shops and the dealership, and the kit stands at the sports park
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || !(player instanceof net.minecraft.server.level.ServerPlayer sp) || hand != net.minecraft.world.InteractionHand.MAIN_HAND) return net.minecraft.world.InteractionResult.PASS;
			if (!level.getBlockState(hit.getBlockPos()).is(net.minecraft.world.level.block.Blocks.BELL)) return net.minecraft.world.InteractionResult.PASS;
			if (com.beckytidus.girlfriendmod.city.Sightseeing.bell(sp, hit.getBlockPos())) return net.minecraft.world.InteractionResult.SUCCESS;
			if (com.beckytidus.girlfriendmod.city.Sports.bell(sp, hit.getBlockPos())) return net.minecraft.world.InteractionResult.SUCCESS;
			String store = com.beckytidus.girlfriendmod.shop.ShopServer.storeAt(sp.level().getServer(), hit.getBlockPos());
			if (store == null) return net.minecraft.world.InteractionResult.PASS;
			level.playSound(null, hit.getBlockPos(), net.minecraft.sounds.SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 1.6f);
			com.beckytidus.girlfriendmod.shop.ShopServer.open(sp, store, false);
			return net.minecraft.world.InteractionResult.SUCCESS;
		});
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.Club::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.Sightseeing::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.WorldMap::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.city.Race::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.util.Later::tick);
		com.beckytidus.girlfriendmod.interaction.Blackjack.init();
		com.beckytidus.girlfriendmod.util.SmokeTest.register();
		com.beckytidus.girlfriendmod.util.StarterHouse.register();
		com.beckytidus.girlfriendmod.util.HerProfile.register();
		com.beckytidus.girlfriendmod.util.BuildPeace.register();
		ServerTickEvents.END_SERVER_TICK.register(s -> com.beckytidus.girlfriendmod.util.Seasons.update(s.overworld()));
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.zone.ZoneTools::tick);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.interaction.OwnerEvents::tickCompasses);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.interaction.OwnerEvents::tickAfterDeath);
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.interaction.PetBunnies::tick);
		com.beckytidus.girlfriendmod.interaction.PetBunnies.register();
		ServerTickEvents.END_SERVER_TICK.register(server -> { if (server.getTickCount() % 600 == 0) com.beckytidus.girlfriendmod.util.ModSettings.maybeReload(); });
		ServerTickEvents.END_SERVER_TICK.register(com.beckytidus.girlfriendmod.phone.PhoneServer::tick);
		com.beckytidus.girlfriendmod.phone.PhoneServer.register();

		// Soulmates pull you back from death once per in-game day.
		// nobody suffocates in their seat (a cockpit up front can poke into a wall the jet's nose is pressed against)
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
			!com.beckytidus.girlfriendmod.ride.SeatSafety.ignore(entity, source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)));

		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer player)) return true;
			for (GirlFriendEntity gf : player.level().getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(COMPANION_RANGE), g -> g.isOwnedBy(player))) {
				if (gf.tryRescueOwner(player)) return false;
			}
			return true;
		});

		EntitySleepEvents.START_SLEEPING.register((entity, pos) -> {
			if (!(entity instanceof ServerPlayer player)) return;
			for (GirlFriendEntity gf : player.level().getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(COMPANION_RANGE), g -> g.isOwnedBy(player))) {
				gf.onOwnerSleep(player, pos);
			}
		});

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output -> output.accept(ItemRegistry.GIRLFRIEND_SUMMONER));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> output.accept(ItemRegistry.GIRLFRIEND_SUMMONER));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(output -> {
			output.accept(ItemRegistry.SEWING_TABLE_ITEM);
			for (var item : ItemRegistry.FURNITURE_ITEMS) output.accept(item);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
			output.accept(ItemRegistry.HEART_LOCKET);
			output.accept(ItemRegistry.PHONE);
			output.accept(ItemRegistry.TRAVEL_MAP);
			output.accept(ItemRegistry.HANDHELD);
			output.accept(ItemRegistry.MOMMY_POTION);
			output.accept(ItemRegistry.LIMO_CARD);
			output.accept(ItemRegistry.JET_CARD);
			output.accept(ItemRegistry.TRAIN_PASS);
			output.accept(ItemRegistry.CAMERA);
			output.accept(ItemRegistry.SCRAPBOOK);
			output.accept(ItemRegistry.GUIDE);
			output.accept(ItemRegistry.BUILDING_CHALK);
			output.accept(ItemRegistry.ROAD_PLANNER);
			output.accept(ItemRegistry.BACKPACK);
			output.accept(ItemRegistry.UMBRELLA);
			for (var item : ItemRegistry.JEWELRY) output.accept(item);
			for (var item : ItemRegistry.NAIL_POLISH) output.accept(item);
			for (var item : ItemRegistry.COSTUMES) output.accept(item);
			output.accept(ItemRegistry.CASINO_CHIP);
			output.accept(ItemRegistry.GAME_CONTROLLER);
			output.accept(ItemRegistry.POOL_CUE);
			output.accept(ItemRegistry.SPEAKER_CABLE);
			output.accept(ItemRegistry.CAR_KEYS);
			output.accept(ItemRegistry.SPORTS_CAR_KEYS);
			output.accept(ItemRegistry.MUSCLE_CAR_KEYS);
			output.accept(ItemRegistry.GT_CAR_KEYS);
			output.accept(ItemRegistry.WIDEBODY_KEYS);
			output.accept(ItemRegistry.CAR_HAULER_KEYS);
			output.accept(ItemRegistry.FORMULA_KEYS);
			output.accept(ItemRegistry.SEMI_KEYS);
			output.accept(ItemRegistry.TRACTOR_KEYS);
			output.accept(ItemRegistry.FIGHTER_JET);
			output.accept(ItemRegistry.HELICOPTER);
			for (var d : ItemRegistry.DRINKS) output.accept(d);
			output.accept(ItemRegistry.VAN_KEYS);
			output.accept(ItemRegistry.VAN_UPGRADE);
			output.accept(ItemRegistry.DIRTY_PLATES);
			output.accept(ItemRegistry.BEACH_HOUSE_BLUEPRINT);
			output.accept(ItemRegistry.HEART_COMPASS);
			output.accept(ItemRegistry.AREA_BRUSH);
			output.accept(ItemRegistry.AREA_RULER);
			output.accept(ItemRegistry.AREA_POST);
		});
	}
}
