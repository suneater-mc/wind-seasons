package dev.suneater.windseasons.mixin;

import dev.suneater.windseasons.client.ClientWindSeasonState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.FallingParticle;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Carries falling leaf and cherry blossom particles strongly downwind with gust flutter/lift,
 * overriding vanilla FallingParticle's fixed-vertical fall behavior.
 */
@Mixin(FallingParticle.class)
public abstract class FallingParticleWindMixin extends Particle {
	@Unique
	private static final double[] windseasons$tmp = new double[3];

	@Unique
	private double windseasons$cachedExposure = -1.0;

	protected FallingParticleWindMixin(ClientLevel level, double x, double y, double z) {
		super(level, x, y, z);
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void windseasons$carryLeavesInWind(CallbackInfo ci) {
		if (!ClientWindSeasonState.isParticleWindActive()) {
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

		double speedScale = 0.28 + 0.16 * strength;
		this.xd += (wx * speedScale - this.xd) * 0.24;
		this.zd += (wz * speedScale - this.zd) * 0.24;

		// Turbulent upward eddies keep leaves airborne and gliding across the screen in gales
		double gustWave = Math.sin(this.age * 0.38 + this.x * 0.7 + this.z * 0.5);
		this.yd += gustWave * 0.014 * Math.min(strength, 1.5);
		if (strength > 0.55) {
			this.yd = Math.max(this.yd, -0.042);
		}
	}
}
