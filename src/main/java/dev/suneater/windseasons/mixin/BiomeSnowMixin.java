package dev.suneater.windseasons.mixin;

import dev.suneater.windseasons.config.WindSeasonsConfig;
import dev.suneater.windseasons.season.SeasonRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Enables snowfall and ice freezing across temperate biomes during Winter.
 */
@Mixin(Biome.class)
public abstract class BiomeSnowMixin {
	@Shadow
	public abstract boolean hasPrecipitation();

	@Shadow
	public abstract float getBaseTemperature();

	@Inject(method = "warmEnoughToRain", at = @At("RETURN"), cancellable = true)
	private void windseasons$winterSnowOverride(BlockPos pos, int seaLevel, CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ()) {
			return;
		}
		if (!WindSeasonsConfig.get().enableSeasonSnow || !SeasonRuntime.isWinterSnowActive()) {
			return;
		}
		if (!this.hasPrecipitation()) {
			return;
		}
		float baseTemp = this.getBaseTemperature();
		// Temperate, mountain, and warm rainy biomes freeze and receive snow in Winter; arid deserts stay snow-free
		if (baseTemp <= 1.15f) {
			cir.setReturnValue(false);
		}
	}
}
