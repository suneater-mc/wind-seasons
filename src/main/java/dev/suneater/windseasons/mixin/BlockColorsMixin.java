package dev.suneater.windseasons.mixin;

import dev.suneater.windseasons.client.ClientWindSeasonState;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Overrides hardcoded Birch and Spruce leaf constants in BlockColors using precomputed
 * seasonal tint snapshots from {@link ClientWindSeasonState}.
 */
@Mixin(BlockColors.class)
public abstract class BlockColorsMixin {
	private static final int BIRCH_DEFAULT_ARGB = 0xFF80A755;
	private static final int SPRUCE_DEFAULT_ARGB = 0xFF619961;

	@Inject(method = "createDefault", at = @At("RETURN"))
	private static void windseasons$registerSeasonalConstantLeaves(CallbackInfoReturnable<BlockColors> cir) {
		BlockColors colors = cir.getReturnValue();
		colors.register(List.of(new SeasonalLeafTintSource(true)), Blocks.BIRCH_LEAVES);
		colors.register(List.of(new SeasonalLeafTintSource(false)), Blocks.SPRUCE_LEAVES);
	}

	private record SeasonalLeafTintSource(boolean birch) implements BlockTintSource {
		@Override
		public int color(BlockState state) {
			ClientWindSeasonState.TintSnapshot snap = ClientWindSeasonState.tintSnapshot();
			if (!snap.enabled()) {
				return this.birch ? BIRCH_DEFAULT_ARGB : SPRUCE_DEFAULT_ARGB;
			}
			return this.birch ? snap.birchLeafArgb() : snap.spruceLeafArgb();
		}

		@Override
		public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
			return color(state);
		}

		@Override
		public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
			return color(state);
		}
	}
}
