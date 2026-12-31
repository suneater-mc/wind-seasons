package dev.suneater.windseasons.mixin;

import dev.suneater.windseasons.client.ClientWindSeasonState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.BaseAshSmokeParticle;
import net.minecraft.client.particle.DustParticleBase;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SnowflakeParticle;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Continuously accelerates airborne snowflakes, wind-streak dust, and ash particles along local wind.
 */
@Mixin(Particle.class)
public abstract class ParticleWindMixin {
	@Shadow
	@Final
	protected ClientLevel level;
	@Shadow
	protected int age;
	@Shadow
	protected double x;
	@Shadow
	protected double y;
	@Shadow
	protected double z;
	@Shadow
	protected double xd;
	@Shadow
	protected double yd;
	@Shadow
	protected double zd;

	@Unique
	private static final double[] windseasons$tmp = new double[3];

	@Unique
	private double windseasons$cachedExposure = -1.0;

	@Inject(method = "tick", at = @At("HEAD"))
	private void windseasons$applyParticleWind(CallbackInfo ci) {
		if (!ClientWindSeasonState.isParticleWindActive()) {
			return;
		}
		Object self = this;
		boolean isSnow = self instanceof SnowflakeParticle;
		boolean isWindRibbon = !isSnow && (self instanceof BaseAshSmokeParticle || self instanceof DustParticleBase);
		if (!isSnow && !isWindRibbon) {
			return;
		}
		if (this.windseasons$cachedExposure < 0.0 || (this.age & 3) == 0) {
			this.windseasons$cachedExposure = ClientWindSeasonState.computeParticleExposure(this.level, this.x, this.y, this.z);
		}
		if (!ClientWindSeasonState.sampleClientParticleWindWithExposure(
			this.level.getSeaLevel(),
			this.y,
			this.windseasons$cachedExposure,
			windseasons$tmp
		)) {
			return;
		}

		double wx = windseasons$tmp[0];
		double wz = windseasons$tmp[1];
		double strength = windseasons$tmp[2];

		double speedScale = isSnow ? (0.28 + 0.18 * strength) : (0.36 + 0.24 * strength);
		double coupling = isSnow ? 0.28 : 0.35;
		this.xd += (wx * speedScale - this.xd) * coupling;
		this.zd += (wz * speedScale - this.zd) * coupling;
		if (isSnow) {
			this.yd = Math.max(this.yd, -0.065);
		} else {
			this.yd *= 0.80;
		}
	}
}
