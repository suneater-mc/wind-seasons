package dev.suneater.windseasons.mixin;

import dev.suneater.windseasons.config.WindSeasonsConfig;
import dev.suneater.windseasons.season.BiomeClimateHelper;
import dev.suneater.windseasons.season.SeasonRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Enables snowfall and ice freezing across temperate biomes during Winter,
 * handles smooth dithered river transitions bordering Savanna/Badlands/Desert,
 * and allows rare thin (1-layer) snowfall in Savanna &amp; Badlands during Winter thunderstorms.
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
		if (baseTemp <= 1.15f) {
			cir.setReturnValue(false);
		}
	}

	@Inject(
		method = "shouldFreeze(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Z)Z",
		at = @At("HEAD"),
		cancellable = true
	)
	private void windseasons$skipAridRiverFreeze(
		LevelReader level,
		BlockPos pos,
		boolean checkEdge,
		CallbackInfoReturnable<Boolean> cir
	) {
		if (BiomeClimateHelper.shouldBlockWinterFreeze(level, pos)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(
		method = "shouldSnow(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z",
		at = @At("HEAD"),
		cancellable = true
	)
	private void windseasons$handleAridAndTransitionSnow(
		LevelReader level,
		BlockPos pos,
		CallbackInfoReturnable<Boolean> cir
	) {
		if (BiomeClimateHelper.shouldBlockWinterSnowOnWaterway(level, pos)) {
			cir.setReturnValue(false);
			return;
		}
		if (BiomeClimateHelper.shouldAllowThinWinterStormSnow(level, pos)) {
			cir.setReturnValue(true);
		}
	}
}
