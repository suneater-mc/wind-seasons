package dev.suneater.windseasons.registry;

import dev.suneater.windseasons.WindSeasonsMod;
import dev.suneater.windseasons.block.WindVaneBlock;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Registers Wind & Seasons blocks and items.
 */
public final class ModBlocks {
	public static final Identifier WIND_VANE_ID = Identifier.fromNamespaceAndPath(WindSeasonsMod.MOD_ID, "wind_vane");
	public static final ResourceKey<Block> WIND_VANE_BLOCK_KEY = ResourceKey.create(Registries.BLOCK, WIND_VANE_ID);
	public static final ResourceKey<Item> WIND_VANE_ITEM_KEY = ResourceKey.create(Registries.ITEM, WIND_VANE_ID);

	public static final Block WIND_VANE = new WindVaneBlock(
		BlockBehaviour.Properties.of()
			.setId(WIND_VANE_BLOCK_KEY)
			.strength(2.0f, 3.0f)
			.sound(BlockSoundSets.METAL)
			.noOcclusion()
	);

	public static final Item WIND_VANE_ITEM = new BlockItem(
		WIND_VANE,
		new Item.Properties().setId(WIND_VANE_ITEM_KEY)
	);

	private ModBlocks() {}

	public static void register() {
		Registry.register(BuiltInRegistries.BLOCK, WIND_VANE_BLOCK_KEY, WIND_VANE);
		Registry.register(BuiltInRegistries.ITEM, WIND_VANE_ITEM_KEY, WIND_VANE_ITEM);

		ResourceKey<CreativeModeTab> redstoneTab =
			ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("redstone_blocks"));
		CreativeModeTabEvents.modifyOutputEvent(redstoneTab).register(entries -> entries.accept(WIND_VANE_ITEM));
	}
}
