package com.kepty_.meteormod;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.material.MapColor;

import java.util.ArrayList;
import java.util.List;

/** Ores, the metals from them, and the parts that go into everything complicated. Recipes: tools/materials.js. */
public final class Materials {
	public static final List<Item> TAB_ITEMS = new ArrayList<>();
	/** Drawn as stone with the ore laid over it. */
	public static final List<Block> ORES = new ArrayList<>();
	public static final String[] ORE_NAMES = {"lead", "uranium", "titanium", "cobalt", "lithium"};

	static {
		for (String ore : ORE_NAMES) {
			int light = ore.equals("uranium") ? 4 : 0;
			UniformInt xp = ore.equals("lead") ? UniformInt.of(0, 1) : UniformInt.of(1, 4);
			ORES.add(block(ore + "_ore", new DropExperienceBlock(xp, BlockBehaviour.Properties.of().mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(3, 3).lightLevel(s -> light)), true));
			ORES.add(block("deepslate_" + ore + "_ore", new DropExperienceBlock(xp, BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops().strength(4.5f, 3).lightLevel(s -> light)), true));
		}
		for (String s : new String[]{"raw_lead", "raw_uranium", "raw_titanium", "raw_cobalt", "lithium", "lead_ingot", "titanium_ingot", "cobalt_ingot", "steel_blend", "steel_ingot"}) item(s, false);
		for (String metal : new String[]{"lead", "titanium", "cobalt", "steel"}) {
			block(metal + "_block", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL).requiresCorrectToolForDrops().strength(5, metal.equals("titanium") ? 60 : 12)), false);
		}
		for (String s : new String[]{"yellowcake", "circuit_board", "turbine_rotor", "pressure_vessel", "superconducting_coil"}) item(s, true);
	}

	private Materials() {}

	private static final class Hinted extends Item {
		private final String hint;

		Hinted(String name) {
			super(new Properties());
			hint = "item.meteormod." + name + ".hint";
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
			lines.add(Component.translatable(hint).withStyle(ChatFormatting.GRAY));
		}
	}

	private static void item(String name, boolean hint) {
		TAB_ITEMS.add(Registry.register(BuiltInRegistries.ITEM, MeteorMod.id(name), hint ? new Hinted(name) : new Item(new Item.Properties())));
	}

	private static Block block(String name, Block block, boolean ore) {
		Registry.register(BuiltInRegistries.BLOCK, MeteorMod.id(name), block);
		TAB_ITEMS.add(Registry.register(BuiltInRegistries.ITEM, MeteorMod.id(name), new BlockItem(block, new Item.Properties()) {
			@Override
			public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
				if (ore) lines.add(Component.translatable("block.meteormod." + name.replace("deepslate_", "") + ".hint").withStyle(ChatFormatting.GRAY));
			}
		}));
		return block;
	}

	public static Item get(String name) {
		return BuiltInRegistries.ITEM.get(MeteorMod.id(name));
	}

	static void register() {
		for (String ore : ORE_NAMES) {
			BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES, ResourceKey.create(Registries.PLACED_FEATURE, MeteorMod.id(ore + "_ore")));
		}
	}
}
