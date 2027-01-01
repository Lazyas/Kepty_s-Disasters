package com.kepty_.meteormod;

import com.kepty_.meteormod.config.Settings;
import com.kepty_.meteormod.defence.InterceptorEntity;
import com.kepty_.meteormod.entity.DebrisEntity;
import com.kepty_.meteormod.entity.MeteorEntity;
import com.kepty_.meteormod.impact.ImpactManager;
import com.kepty_.meteormod.far.FarLand;
import com.kepty_.meteormod.item.AirstripItem;
import com.kepty_.meteormod.item.MeteoriteBlock;
import com.kepty_.meteormod.item.StarcallerItem;
import com.kepty_.meteormod.item.StormcallerItem;
import com.kepty_.meteormod.network.MeteorNetwork;
import com.kepty_.meteormod.nuke.BomberEntity;
import com.kepty_.meteormod.nuke.NukeBlockEntity;
import com.kepty_.meteormod.nuke.NukeEntity;
import com.kepty_.meteormod.nuke.NukeSettings;
import com.kepty_.meteormod.quake.Earthquakes;
import com.kepty_.meteormod.reactor.CoreBlockEntity;
import com.kepty_.meteormod.reactor.Reactors;
import com.kepty_.meteormod.scar.Scars;
import com.kepty_.meteormod.tornado.TornadoManager;
import com.kepty_.meteormod.tornado.TornadoMath;
import com.kepty_.meteormod.tsunami.Tsunamis;
import com.kepty_.meteormod.volcano.Volcanic;
import com.mojang.serialization.Codec;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class MeteorMod implements ModInitializer {
	public static final String MOD_ID = "meteormod";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static final int MIN_RADIUS = 1;
	public static final int MAX_RADIUS = 300;
	public static final int DEFAULT_RADIUS = 20;

	// ---- game rules (these are saved with the world, so no config file is needed) ----
	public static final GameRules.Key<GameRules.IntegerValue> RULE_DEFAULT_RADIUS = GameRuleRegistry.register(
			"meteorDefaultRadius", GameRules.Category.MISC,
			GameRuleFactory.createIntRule(DEFAULT_RADIUS, MIN_RADIUS, MAX_RADIUS));
	public static final GameRules.Key<GameRules.IntegerValue> RULE_MAX_RADIUS = GameRuleRegistry.register(
			"meteorMaxRadius", GameRules.Category.MISC,
			GameRuleFactory.createIntRule(MAX_RADIUS, MIN_RADIUS, MAX_RADIUS));
	public static final GameRules.Key<GameRules.BooleanValue> RULE_GRIEFING = GameRuleRegistry.register(
			"meteorGriefing", GameRules.Category.MISC, GameRuleFactory.createBooleanRule(true));

	public static final GameRules.Key<GameRules.BooleanValue> RULE_TORNADO_GRIEFING = GameRuleRegistry.register(
			"tornadoGriefing", GameRules.Category.MISC, GameRuleFactory.createBooleanRule(true));

	public static final GameRules.Key<GameRules.IntegerValue> RULE_NUKE_MAX_RADIUS = GameRuleRegistry.register(
			"nukeMaxRadius", GameRules.Category.MISC,
			GameRuleFactory.createIntRule(NukeSettings.MAX_RADIUS, NukeSettings.MIN_RADIUS, NukeSettings.MAX_RADIUS));

	public static final GameRules.Key<GameRules.BooleanValue> RULE_VOLCANO_GRIEFING = GameRuleRegistry.register(
			"volcanoGriefing", GameRules.Category.MISC, GameRuleFactory.createBooleanRule(true));

	public static final GameRules.Key<GameRules.BooleanValue> RULE_EARTHQUAKE_GRIEFING = GameRuleRegistry.register(
			"earthquakeGriefing", GameRules.Category.MISC, GameRuleFactory.createBooleanRule(true));

	public static final GameRules.Key<GameRules.BooleanValue> RULE_TSUNAMI_GRIEFING = GameRuleRegistry.register(
			"tsunamiGriefing", GameRules.Category.MISC, GameRuleFactory.createBooleanRule(true));

	// ---- entities ----
	public static final EntityType<MeteorEntity> METEOR = Registry.register(
			BuiltInRegistries.ENTITY_TYPE, id("meteor"),
			EntityType.Builder.<MeteorEntity>of(MeteorEntity::new, MobCategory.MISC)
					.sized(1.0f, 1.0f).fireImmune().clientTrackingRange(32).updateInterval(1)
					.build("meteormod:meteor"));
	public static final EntityType<DebrisEntity> DEBRIS = Registry.register(
			BuiltInRegistries.ENTITY_TYPE, id("debris"),
			EntityType.Builder.<DebrisEntity>of(DebrisEntity::new, MobCategory.MISC)
					.sized(0.9f, 0.9f).fireImmune().noSave().clientTrackingRange(16).updateInterval(4)
					.build("meteormod:debris"));

	public static final EntityType<NukeEntity> NUKE = Registry.register(
			BuiltInRegistries.ENTITY_TYPE, id("nuke"),
			EntityType.Builder.<NukeEntity>of(NukeEntity::new, MobCategory.MISC)
					.sized(1.0f, 1.0f).fireImmune().clientTrackingRange(32).updateInterval(10)
					.build("meteormod:nuke"));
	public static final EntityType<BomberEntity> BOMBER = Registry.register(
			BuiltInRegistries.ENTITY_TYPE, id("bomber"),
			EntityType.Builder.<BomberEntity>of(BomberEntity::new, MobCategory.MISC)
					.sized(4.0f, 3.2f).fireImmune().clientTrackingRange(32).updateInterval(1)
					.build("meteormod:bomber"));

	// ---- blocks & items ----
	public static final Block METEORITE = Registry.register(BuiltInRegistries.BLOCK, id("meteorite"),
			new MeteoriteBlock(BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_BLACK).strength(8.0f, 30.0f).requiresCorrectToolForDrops()
					.sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 9)
					.isValidSpawn((state, level, pos, type) -> type.fireImmune())
					.emissiveRendering((state, level, pos) -> true)));
	public static final Item METEORITE_ITEM = Registry.register(BuiltInRegistries.ITEM, id("meteorite"),
			new BlockItem(METEORITE, new Item.Properties().fireResistant()));

	/** What a nuclear explosion leaves behind. */
	public static final Block TRINITITE = register("trinitite", new Block(BlockBehaviour.Properties.of()
			.mapColor(MapColor.COLOR_LIGHT_GREEN).strength(1.5f, 6).sound(SoundType.GLASS).emissiveRendering((state, level, pos) -> true)));
	public static final Block SCORCHED_EARTH = register("scorched_earth", new Block(BlockBehaviour.Properties.of()
			.mapColor(MapColor.COLOR_BLACK).strength(0.6f).sound(SoundType.GRAVEL)));
	public static final Block CHARRED_LOG = register("charred_log", new RotatedPillarBlock(BlockBehaviour.Properties.of()
			.mapColor(MapColor.COLOR_BLACK).strength(1.2f, 2).sound(SoundType.WOOD)));

	private static Block register(String name, Block block) {
		Registry.register(BuiltInRegistries.ITEM, id(name), new BlockItem(block, new Item.Properties()));
		return Registry.register(BuiltInRegistries.BLOCK, id(name), block);
	}

	public static final DataComponentType<Integer> BLAST_RADIUS = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, id("blast_radius"),
			DataComponentType.<Integer>builder()
					.persistent(Codec.intRange(MIN_RADIUS, MAX_RADIUS))
					.networkSynchronized(ByteBufCodecs.VAR_INT).build());
	public static final Item STARCALLER = Registry.register(BuiltInRegistries.ITEM, id("starcaller"),
			new StarcallerItem(new Item.Properties().durability(64).rarity(Rarity.EPIC).fireResistant()
					.component(BLAST_RADIUS, DEFAULT_RADIUS)));

	public static final DataComponentType<Integer> STORM_LEVEL = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, id("storm_level"),
			DataComponentType.<Integer>builder()
					.persistent(Codec.intRange(0, TornadoMath.MAX_LEVEL))
					.networkSynchronized(ByteBufCodecs.VAR_INT).build());
	public static final Item STORMCALLER = Registry.register(BuiltInRegistries.ITEM, id("stormcaller"),
			new StormcallerItem(new Item.Properties().durability(64).rarity(Rarity.EPIC).component(STORM_LEVEL, 2)));

	public static final Item AIRSTRIP = Registry.register(BuiltInRegistries.ITEM, id("airstrip"),
			new AirstripItem(false, new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
	public static final Item BOMBER_ITEM = Registry.register(BuiltInRegistries.ITEM, id("bomber"),
			new AirstripItem(true, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

	/** The mod's own creative tab. New blocks and items belong here. */
	public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("meteormod"),
			FabricItemGroup.builder()
					.title(Component.translatable("itemGroup.meteormod"))
					.icon(() -> new ItemStack(STARCALLER))
					.displayItems((params, output) -> {
						output.accept(STARCALLER);
						output.accept(STORMCALLER);
						output.accept(Earthquakes.QUAKECALLER);
						output.accept(Tsunamis.TIDECALLER);
						output.accept(Earthquakes.DAMPER_ITEM);
						output.accept(METEORITE_ITEM);
						output.accept(TRINITITE);
						output.accept(SCORCHED_EARTH);
						output.accept(CHARRED_LOG);
						Volcanic.TAB_ITEMS.forEach(output::accept);
					}).build());

	public static final ResourceKey<DamageType> METEOR_DAMAGE =
			ResourceKey.create(Registries.DAMAGE_TYPE, id("meteor"));

	public static final ResourceKey<DamageType> COLLAPSE_DAMAGE =
			ResourceKey.create(Registries.DAMAGE_TYPE, id("collapse"));

	public static final ResourceKey<DamageType> TSUNAMI_DAMAGE =
			ResourceKey.create(Registries.DAMAGE_TYPE, id("tsunami"));

	public static final ResourceKey<DamageType> TORNADO_DAMAGE =
			ResourceKey.create(Registries.DAMAGE_TYPE, id("tornado"));

	/** Lets common entity code drive client effects without ever touching client classes. */
	public interface ClientHooks {
		default void meteorTick(MeteorEntity meteor) {}

		default void debrisTick(DebrisEntity debris) {}

		default void nukeTick(NukeEntity nuke) {}

		default void bomberTick(BomberEntity plane) {}

		default void bomberCrash(BomberEntity plane) {}

		default void openNukeScreen(BomberEntity plane) {}

		default void openBombScreen(NukeBlockEntity bomb) {}

		default void interceptorTick(InterceptorEntity interceptor) {}

		default void sirenTick(BlockPos pos) {}

		default void reactorTick(CoreBlockEntity core) {}

		default void openReactorScreen(CoreBlockEntity core) {}

		default void openReactorManual() {}
	}

	public static ClientHooks clientHooks = new ClientHooks() {};

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}

	/** Worlds from when 100 was the maximum have that saved as their limit. Raise it once; later changes are respected. */
	private static void raiseOldLimit(MinecraftServer server) {
		Path marker = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("meteormod_limit_raised");
		if (Files.exists(marker)) return;
		try {
			Files.createDirectories(marker.getParent());
			Files.createFile(marker);
		} catch (IOException e) {
			LOGGER.warn("Could not note that the radius limit was raised", e);
			return;
		}
		GameRules.IntegerValue limit = server.getGameRules().getRule(RULE_MAX_RADIUS);
		if (limit.get() == 100) limit.set(MAX_RADIUS, server);
	}

	@Override
	public void onInitialize() {
		MeteorNetwork.register();
		Settings.register();
		Scars.register();
		FarLand.register();
		MeteorCommand.register();
		ChatTrigger.register();
		ImpactManager.register();
		TornadoCommand.register();
		NukeCommand.register();
		Nuclear.register();
		Reactors.register();
		Materials.register();
		Volcanic.register();
		Earthquakes.register();
		Tsunamis.register();
		TornadoManager.register();
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(e -> {
			e.accept(STARCALLER);
			e.accept(STORMCALLER);
			e.accept(Earthquakes.QUAKECALLER);
			e.accept(Tsunamis.TIDECALLER);
		});
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.NATURAL_BLOCKS).register(e -> e.accept(METEORITE_ITEM));
		ServerLifecycleEvents.SERVER_STARTED.register(MeteorMod::raiseOldLimit);
		LOGGER.info("Kepty_'s Disasters ready. Look up.");
	}
}
