package dev.suneater.windseasons.mixin;

import dev.suneater.windseasons.client.ClientWindSeasonState;
import dev.suneater.windseasons.season.Season;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Applies smooth seasonal foliage and grass tinting across all Overworld biomes on the client,
 * using precomputed seasonal tint snapshots and per-biome cached climate intensity.
 */
@Mixin(Biome.class)
public abstract class BiomeClientColorMixin {
	@Shadow
	public abstract boolean hasPrecipitation();

	@Shadow
	public abstract float getBaseTemperature();

	@Unique
	private float windseasons$cachedScale = -1.0f;

	@Inject(method = "getGrassColor", at = @At("RETURN"), cancellable = true)
	private void windseasons$tintGrass(double x, double z, CallbackInfoReturnable<Integer> cir) {
		ClientWindSeasonState.TintSnapshot snap = ClientWindSeasonState.tintSnapshot();
		if (!snap.enabled()) return;
		cir.setReturnValue(Season.lerpRgb(cir.getReturnValueI(), snap.grassTargetRgb(), snap.grassWeight() * windseasons$intensityScale()));
	}

	@Inject(method = "getFoliageColor", at = @At("RETURN"), cancellable = true)
	private void windseasons$tintFoliage(CallbackInfoReturnable<Integer> cir) {
		ClientWindSeasonState.TintSnapshot snap = ClientWindSeasonState.tintSnapshot();
		if (!snap.enabled()) return;
		cir.setReturnValue(Season.lerpRgb(cir.getReturnValueI(), snap.foliageTargetRgb(), snap.foliageWeight() * windseasons$intensityScale()));
	}

	@Inject(method = "getDryFoliageColor", at = @At("RETURN"), cancellable = true)
	private void windseasons$tintDryFoliage(CallbackInfoReturnable<Integer> cir) {
		ClientWindSeasonState.TintSnapshot snap = ClientWindSeasonState.tintSnapshot();
		if (!snap.enabled()) return;
		cir.setReturnValue(Season.lerpRgb(cir.getReturnValueI(), snap.foliageTargetRgb(), snap.foliageWeight() * windseasons$intensityScale()));
	}

	@Unique
	private float windseasons$intensityScale() {
		float scale = this.windseasons$cachedScale;
		if (scale < 0.0f) {
			boolean precip = this.hasPrecipitation();
			float temp = this.getBaseTemperature();
			if (precip && temp <= 0.95f) {
				scale = 1.0f;
			} else if (precip && temp <= 1.25f) {
				scale = 0.80f;
			} else {
				scale = 0.55f;
			}
			this.windseasons$cachedScale = scale;
		}
		return scale;
	}
}
