package dev.suneater.windseasons.mixin;

import dev.suneater.windseasons.api.WindApi;
import dev.suneater.windseasons.config.WindSeasonsConfig;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Tilts campfire smoke particles downwind for immediate visual feedback of wind vector & strength.
 */
@Mixin(CampfireBlock.class)
public abstract class CampfireBlockMixin {
	@Redirect(
		method = "makeParticles",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;addAlwaysVisibleParticle(Lnet/minecraft/core/particles/ParticleOptions;ZDDDDDD)V"
		)
	)
	private static void windseasons$tiltCampfireSmoke(
		Level level,
		ParticleOptions options,
		boolean alwaysVisible,
		double x,
		double y,
		double z,
		double xd,
		double yd,
		double zd
	) {
		if (WindSeasonsConfig.get().enableAmbientParticles) {
			double[] vec = new double[3];
			if (WindApi.sampleWind(level, x, y, z, vec)) {
				xd += vec[0] * 0.055;
				zd += vec[1] * 0.055;
			}
		}
		level.addAlwaysVisibleParticle(options, alwaysVisible, x, y, z, xd, yd, zd);
	}
}
