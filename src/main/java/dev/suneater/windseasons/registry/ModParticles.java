package dev.suneater.windseasons.registry;

import dev.suneater.windseasons.WindSeasonsMod;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/**
 * Registers custom lightweight particles for Wind & Seasons.
 */
public final class ModParticles {
	public static final Identifier WIND_STREAK_ID = Identifier.fromNamespaceAndPath(WindSeasonsMod.MOD_ID, "wind_streak");
	public static final SimpleParticleType WIND_STREAK = FabricParticleTypes.simple(false);

	private ModParticles() {}

	public static void register() {
		Registry.register(BuiltInRegistries.PARTICLE_TYPE, WIND_STREAK_ID, WIND_STREAK);
	}
}
