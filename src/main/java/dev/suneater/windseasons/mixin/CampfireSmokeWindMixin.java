package dev.suneater.windseasons.mixin;

import dev.suneater.windseasons.client.ClientWindSeasonState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.CampfireSmokeParticle;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Continuously bends campfire smoke columns downwind as they rise above rooftops and campfires.
 */
@Mixin(CampfireSmokeParticle.class)
public abstract class CampfireSmokeWindMixin extends Particle {
	@Unique
	private static final double[] windseasons$tmp = new double[3];

	@Unique
	private double windseasons$cachedExposure = -1.0;

	protected CampfireSmokeWindMixin(ClientLevel level, double x, double y, double z) {
		super(level, x, y, z);
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void windseasons$bendSmokePlume(CallbackInfo ci) {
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

		double speedScale = 0.16 + 0.10 * strength;
		this.xd += (wx * speedScale - this.xd) * 0.18;
		this.zd += (wz * speedScale - this.zd) * 0.18;
		this.yd *= Math.max(0.92, 1.0 - 0.032 * Math.min(strength, 1.5));
	}
}
