package dev.suneater.windseasons.mixin;

import dev.suneater.windseasons.api.WindApi;
import dev.suneater.windseasons.config.WindSeasonsConfig;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies physical wind drift/sailing push to boats floating on open water.
 */
@Mixin(AbstractBoat.class)
public abstract class AbstractBoatMixin {
	@Unique
	private final double[] windseasons$vec = new double[3];

	@Inject(method = "tick", at = @At("TAIL"))
	private void windseasons$applyBoatWind(CallbackInfo ci) {
		WindSeasonsConfig cfg = WindSeasonsConfig.get();
		if (!cfg.enableWindPhysics || !cfg.enableBoatWind) {
			return;
		}
		AbstractBoat self = (AbstractBoat) (Object) this;
		Level level = self.level();
		if (level.isClientSide() || !self.isInWater()) {
			return;
		}
		if (WindApi.sampleWind(level, self.getX(), self.getY() + 0.5, self.getZ(), windseasons$vec)) {
			double accel = (self.isVehicle() ? 0.012 : 0.018) * (1.0 + 0.45 * windseasons$vec[2]);
			self.addDeltaMovement(windseasons$vec[0] * accel, 0.0, windseasons$vec[1] * accel);
		}
	}
}
