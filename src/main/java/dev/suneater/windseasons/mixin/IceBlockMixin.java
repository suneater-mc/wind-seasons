package dev.suneater.windseasons.mixin;

import dev.suneater.windseasons.config.WindSeasonsConfig;
import dev.suneater.windseasons.season.SeasonRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Melts open-sky river and lake ice naturally across temperate biomes once Winter ends,
 * leaving permanent cold-biome ice untouched.
 */
@Mixin(IceBlock.class)
public abstract class IceBlockMixin {
	@Shadow
	protected abstract void melt(BlockState state, Level level, BlockPos pos);

	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void windseasons$springIceThaw(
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
			this.melt(state, level, pos);
			ci.cancel();
		}
	}
}
