package com.kepty_.meteormod;

import com.kepty_.meteormod.defence.DefenceBlock;
import com.kepty_.meteormod.defence.DefenceBlockEntity;
import com.kepty_.meteormod.defence.DefenceModule;
import com.kepty_.meteormod.defence.DefenceTier;
import com.kepty_.meteormod.defence.InterceptorEntity;
import com.kepty_.meteormod.defence.SirenBlock;
import com.kepty_.meteormod.nuke.NukeBlock;
import com.kepty_.meteormod.nuke.NukeBlockEntity;
import com.kepty_.meteormod.nuke.NukeEntity;
import com.kepty_.meteormod.nuke.NukeType;
import com.kepty_.meteormod.radiation.MedicineItem;
import com.kepty_.meteormod.radiation.Radiation;
import com.kepty_.meteormod.reactor.Reactors;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Everything nuclear: bombs, radiation gear and air defence. */
public final class Nuclear {
	/** In the order they appear in the creative tab. */
	private static final List<Item> TAB_ITEMS = new ArrayList<>();

	/** Batteries that have ticked, for an EMP to find. */
	public static final Set<DefenceBlockEntity> BATTERIES = Collections.newSetFromMap(new WeakHashMap<>());
	/** Falling bombs the client knows of, for launchers to follow. */
	public static final Set<NukeEntity> clientBombs = Collections.newSetFromMap(new WeakHashMap<>());

	// ---- bombs ----
	private static final Map<NukeType, Block> BOMBS = new EnumMap<>(NukeType.class);

	static {
		for (NukeType type : NukeType.values()) {
			BOMBS.put(type, block(type.getSerializedName(), new NukeBlock(type, metal().strength(4, 1200)), new Item.Properties().stacksTo(4).rarity(type.radius > 150 ? Rarity.EPIC : Rarity.RARE)));
		}
	}

	public static final BlockEntityType<NukeBlockEntity> NUKE_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, MeteorMod.id("nuke"),
			BlockEntityType.Builder.of(NukeBlockEntity::new, BOMBS.values().toArray(Block[]::new)).build(null));

	// ---- radiation ----
	public static final ResourceKey<DamageType> RADIATION_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, MeteorMod.id("radiation"));

	private static final class Sickness extends MobEffect {
		Sickness() {
			super(MobEffectCategory.HARMFUL, 0x8FBF3F);
		}
	}

	/** The damage and vomiting are done by {@link Radiation}; this is the lasting weakness, worse with each stage. */
	public static final Holder<MobEffect> RADIATION_SICKNESS = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, MeteorMod.id("radiation_sickness"),
			new Sickness()
					.addAttributeModifier(Attributes.MOVEMENT_SPEED, MeteorMod.id("radiation_speed"), -0.07, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
					.addAttributeModifier(Attributes.ATTACK_DAMAGE, MeteorMod.id("radiation_strength"), -1, AttributeModifier.Operation.ADD_VALUE)
					.addAttributeModifier(Attributes.MAX_HEALTH, MeteorMod.id("radiation_health"), -2, AttributeModifier.Operation.ADD_VALUE));

	public static final Item GEIGER = item("geiger_counter", new Hinted("geiger_counter", new Item.Properties().stacksTo(1)));
	private static final Holder<ArmorMaterial> HAZMAT_MATERIAL = Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL, MeteorMod.id("hazmat"),
			new ArmorMaterial(Map.of(ArmorItem.Type.HELMET, 1, ArmorItem.Type.CHESTPLATE, 2, ArmorItem.Type.LEGGINGS, 2, ArmorItem.Type.BOOTS, 1, ArmorItem.Type.BODY, 2),
					5, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.EMPTY, List.of(new ArmorMaterial.Layer(MeteorMod.id("hazmat"))), 0, 0));
	public static final Item HAZMAT_HELMET = hazmat("hazmat_helmet", ArmorItem.Type.HELMET);

	static {
		hazmat("hazmat_chestplate", ArmorItem.Type.CHESTPLATE);
		hazmat("hazmat_leggings", ArmorItem.Type.LEGGINGS);
		hazmat("hazmat_boots", ArmorItem.Type.BOOTS);
		item("iodine_tablets", new MedicineItem(0.8f, new Item.Properties().stacksTo(16)));
		item("antirad_injection", new MedicineItem(3.5f, new Item.Properties().stacksTo(8).rarity(Rarity.UNCOMMON)));
	}

	// ---- air defence ----
	private static final Map<DefenceTier, Block> LAUNCHERS = new EnumMap<>(DefenceTier.class);
	private static final Map<DefenceTier, Item> AMMO = new EnumMap<>(DefenceTier.class);
	private static final Map<DefenceModule, Item> MODULES = new EnumMap<>(DefenceModule.class);
	public static final Block SIREN = block("air_raid_siren", new SirenBlock(metal().strength(2).lightLevel(s -> s.getValue(SirenBlock.LIT) ? 9 : 0)), new Item.Properties());

	static {
		for (DefenceTier tier : DefenceTier.values()) LAUNCHERS.put(tier, block(tier.block, new DefenceBlock(tier, metal().strength(5, 30)), new Item.Properties().stacksTo(8)));
		for (DefenceTier tier : DefenceTier.values()) AMMO.put(tier, item(tier.ammo, new Item(new Item.Properties().stacksTo(tier == DefenceTier.FLAK ? 64 : 16))));
		for (DefenceModule module : DefenceModule.values()) MODULES.put(module, item(module.item, new Hinted(module.item, new Item.Properties().stacksTo(16))));
	}

	public static final BlockEntityType<DefenceBlockEntity> DEFENCE_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, MeteorMod.id("defence"),
			BlockEntityType.Builder.of(DefenceBlockEntity::new, LAUNCHERS.values().toArray(Block[]::new)).build(null));
	public static final BlockEntityType<SirenBlock.Entity> SIREN_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, MeteorMod.id("siren"),
			BlockEntityType.Builder.of(SirenBlock.Entity::new, SIREN).build(null));
	public static final EntityType<InterceptorEntity> INTERCEPTOR = Registry.register(BuiltInRegistries.ENTITY_TYPE, MeteorMod.id("interceptor"),
			EntityType.Builder.<InterceptorEntity>of(InterceptorEntity::new, MobCategory.MISC).sized(0.6f, 0.6f).fireImmune().noSave().clientTrackingRange(32).updateInterval(5)
					.build("meteormod:interceptor"));

	// ---- parts ----
	static {
		for (String part : new String[]{"enriched_uranium", "plutonium_core", "deuterium_cell", "cobalt_jacket", "guidance_chip"}) item(part, new Item(new Item.Properties()));
	}

	public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, MeteorMod.id("nuclear"),
			FabricItemGroup.builder().title(Component.translatable("itemGroup.meteormod.nuclear")).icon(() -> new ItemStack(bomb(NukeType.FAT_MAN)))
					.displayItems((params, output) -> {
						output.accept(MeteorMod.AIRSTRIP);
						output.accept(MeteorMod.BOMBER_ITEM);
						Reactors.TAB_ITEMS.forEach(output::accept);
						TAB_ITEMS.forEach(output::accept);
						Materials.TAB_ITEMS.forEach(output::accept);
					}).build());

	private Nuclear() {}

	/** An item with one explanatory line. */
	private static final class Hinted extends Item {
		private final String name;

		Hinted(String name, Properties properties) {
			super(properties);
			this.name = name;
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
			lines.add(Component.translatable("item.meteormod." + name + ".hint").withStyle(ChatFormatting.GRAY));
		}
	}

	private static BlockBehaviour.Properties metal() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL).noOcclusion();
	}

	private static Item item(String name, Item item) {
		TAB_ITEMS.add(item);
		return Registry.register(BuiltInRegistries.ITEM, MeteorMod.id(name), item);
	}

	private static Block block(String name, Block block, Item.Properties properties) {
		Registry.register(BuiltInRegistries.BLOCK, MeteorMod.id(name), block);
		item(name, new BlockItem(block, properties));
		return block;
	}

	private static Item hazmat(String name, ArmorItem.Type type) {
		return item(name, new ArmorItem(HAZMAT_MATERIAL, type, new Item.Properties().durability(type.getDurability(14))));
	}

	public static boolean isHazmat(ItemStack stack) {
		return stack.getItem() instanceof ArmorItem armour && armour.getMaterial() == HAZMAT_MATERIAL;
	}

	public static Block bomb(NukeType type) {
		return BOMBS.get(type);
	}

	public static Item ammoOf(DefenceTier tier) {
		return AMMO.get(tier);
	}

	public static Item itemOf(DefenceModule module) {
		return MODULES.get(module);
	}

	@Nullable
	public static DefenceModule moduleOf(ItemStack stack) {
		for (var entry : MODULES.entrySet()) if (stack.is(entry.getValue())) return entry.getKey();
		return null;
	}

	static void register() {
		Radiation.register();
	}
}
