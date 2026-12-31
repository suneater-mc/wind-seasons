package dev.suneater.windseasons.mixin;

import dev.suneater.windseasons.config.WindSeasonsConfig;
import dev.suneater.windseasons.season.SeasonRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Melts open-sky snow layers naturally when Winter ends in temperate biomes.
 */
@Mixin(SnowLayerBlock.class)
public abstract class SnowLayerBlockMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void windseasons$springThaw(
		BlockState state,
		ServerLevel level,
		BlockPos pos,
		RandomSource random,
		CallbackInfo ci
	) {
		if (!WindSeasonsConfig.get().enableSpringThaw || SeasonRuntime.isWinterSnowActive()) {
			return;
		}
		if (!Level.OVERWORLD.equals(level.dimension())) {
			return;
		}
		if (level.canSeeSkyFromBelowWater(pos) && level.getBiome(pos).value().warmEnoughToRain(pos, level.getSeaLevel())) {
			int layers = state.getValue(SnowLayerBlock.LAYERS);
			if (layers <= 1) {
				level.removeBlock(pos, false);
			} else {
				level.setBlock(pos, state.setValue(SnowLayerBlock.LAYERS, layers - 1), 3);
			}
			ci.cancel();
		}
	}
}
