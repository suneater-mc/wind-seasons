package dev.suneater.windseasons.mixin;

import dev.suneater.windseasons.api.WindApi;
import dev.suneater.windseasons.config.WindSeasonsConfig;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Deflects airborne projectiles (arrows, tridents) outdoors proportionally to local physical wind.
 */
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin {
	@Shadow
	protected abstract boolean isInGround();

	@Unique
	private final double[] windseasons$vec = new double[3];

	@Inject(method = "tick", at = @At("TAIL"))
	private void windseasons$applyArrowWind(CallbackInfo ci) {
		WindSeasonsConfig cfg = WindSeasonsConfig.get();
		if (!cfg.enableWindPhysics || !cfg.enableArrowWind) {
			return;
		}
		AbstractArrow self = (AbstractArrow) (Object) this;
		Level level = self.level();
		if (level.isClientSide() || isInGround() || self.isInWater()) {
			return;
		}
		if (WindApi.sampleWind(level, self.getX(), self.getY(), self.getZ(), windseasons$vec)) {
			// Nonlinear lateral acceleration so light breezes are subtle while gales clearly deflect arrows
			double accel = 0.016 + 0.014 * windseasons$vec[2];
			self.addDeltaMovement(windseasons$vec[0] * accel, 0.0, windseasons$vec[1] * accel);
		}
	}
}
