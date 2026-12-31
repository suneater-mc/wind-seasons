package dev.suneater.windseasons.client;

import dev.suneater.windseasons.api.WindApi;
import dev.suneater.windseasons.config.WindSeasonsConfig;
import dev.suneater.windseasons.registry.ModParticles;
import dev.suneater.windseasons.season.Season;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Lightweight ambient wind effects tailored for Sodium + Iris shaders and Better Leaves:
 * decoupled from player head shelter so exposed treetops and hills stay active while sheltered,
 * staggered across ticks, honoring vanilla ParticleStatus, with pre-cached options and biome checks.
 */
public final class WindParticleSpawner {
	private static final ColorParticleOption[] AUTUMN_LEAF_OPTIONS = {
		ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFFD96B27),
		ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFFE69A28),
		ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFFB84A24),
		ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFFC97D2C)
	};
	private static final DustParticleOptions SAND_DUST = new DustParticleOptions(0xDEC89A, 0.62f);
	private static final DustParticleOptions RED_SAND_DUST = new DustParticleOptions(0xB86238, 0.62f);

	private static final BlockPos.MutableBlockPos MUTABLE_POS = new BlockPos.MutableBlockPos();
	private static double smoothPlayerExposure = 1.0;
	private static double cachedPlayerExposure = 1.0;
	private static long lastExposureSampleTick = Long.MIN_VALUE;
	private static boolean cachedWinterFlurryBiomeAllowed = false;
	private static long lastWinterBiomeTick = Long.MIN_VALUE;
	private static int lastWinterBiomeX = Integer.MIN_VALUE;
	private static int lastWinterBiomeZ = Integer.MIN_VALUE;
	private static int windSoundCooldown = 0;
	private static int leafSoundCooldown = 0;
	private static int grassSoundCooldown = 0;

	private WindParticleSpawner() {}

	public static void tick(ClientLevel level) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.isPaused() || mc.player == null || !WindSeasonsConfig.get().enableAmbientParticles || !ClientWindSeasonState.isActive()) {
			return;
		}
		if (!Level.OVERWORLD.equals(level.dimension())) {
			return;
		}

		if (windSoundCooldown > 0) {
			windSoundCooldown--;
		}
		if (leafSoundCooldown > 0) {
			leafSoundCooldown--;
		}
		if (grassSoundCooldown > 0) {
			grassSoundCooldown--;
		}

		double globalStrength = ClientWindSeasonState.smoothStrength();
		if (globalStrength < 0.06) {
			return;
		}
		float gwx = ClientWindSeasonState.smoothWindX();
		float gwz = ClientWindSeasonState.smoothWindZ();
		double unitX = ClientWindSeasonState.smoothUnitX();
		double unitZ = ClientWindSeasonState.smoothUnitZ();
		if (unitX == 0.0 && unitZ == 0.0) {
			return;
		}
		double perpX = -unitZ;
		double perpZ = unitX;

		double px = mc.player.getX();
		double py = mc.player.getY();
		double pz = mc.player.getZ();
		int bx = mc.player.getBlockX();
		int by = mc.player.getBlockY();
		int bz = mc.player.getBlockZ();
		long tickIdx = level.getGameTime();

		if (lastExposureSampleTick == Long.MIN_VALUE || Math.abs(tickIdx - lastExposureSampleTick) >= 5L) {
			lastExposureSampleTick = tickIdx;
			cachedPlayerExposure = WindApi.computeSkyExposure(level, bx, by + 1, bz);
		}
		smoothPlayerExposure += (cachedPlayerExposure - smoothPlayerExposure) * 0.08;

		RandomSource rand = level.getRandom();
		Season season = ClientWindSeasonState.season();

		tickOpenAirWindAudio(level, rand, px, py, pz, unitX, unitZ, globalStrength);

		ParticleStatus status = mc.options.particles().get();
		if (status == ParticleStatus.MINIMAL) {
			return;
		}
		boolean decreased = status == ParticleStatus.DECREASED;
		int phase = (int) (tickIdx & 3L);

		if (!decreased || (phase & 1) == 0) {
			spawnWindStreaks(level, rand, px, py, pz, gwx, gwz, unitX, unitZ, perpX, perpZ, globalStrength);
		}
		if (decreased ? phase == 0 : (phase & 1) == 0) {
			spawnBlownLeavesAndAudio(level, rand, px, py, pz, gwx, gwz, globalStrength, season);
		}
		if (decreased ? phase == 1 : (phase & 1) == 1) {
			spawnTallGrassRustleAndAudio(level, rand, px, pz, gwx, gwz, globalStrength);
		}
		if (decreased ? phase == 2 : (phase & 1) == 0) {
			spawnSnowOrSandDrift(level, rand, px, pz, gwx, gwz, unitX, unitZ, perpX, perpZ, globalStrength);
		}
		if (season == Season.WINTER && globalStrength > 0.28 && (decreased ? phase == 3 : (phase & 1) == 1)) {
			if (lastWinterBiomeTick == Long.MIN_VALUE
				|| Math.abs(tickIdx - lastWinterBiomeTick) >= 20L
				|| Math.abs(bx - lastWinterBiomeX) > 24
				|| Math.abs(bz - lastWinterBiomeZ) > 24
			) {
				lastWinterBiomeTick = tickIdx;
				lastWinterBiomeX = bx;
				lastWinterBiomeZ = bz;
				MUTABLE_POS.set(bx, by, bz);
				Biome biome = level.getBiome(MUTABLE_POS).value();
				cachedWinterFlurryBiomeAllowed = biome.hasPrecipitation() && biome.getBaseTemperature() <= 1.25f;
			}
			if (cachedWinterFlurryBiomeAllowed) {
				spawnWinterFlurries(level, rand, px, py, pz, gwx, gwz, unitX, unitZ, perpX, perpZ, globalStrength);
			}
		}
	}

	private static void spawnWindStreaks(
		ClientLevel level,
		RandomSource rand,
		double px, double py, double pz,
		double wx, double wz,
		double ux, double uz,
		double perpX, double perpZ,
		double strength
	) {
		if (strength < 0.72) {
			return;
		}
		int count = strength >= 1.15 ? 3 : (strength >= 0.92 ? 2 : 1);
		double vx = wx * 0.48;
		double vz = wz * 0.48;

		for (int i = 0; i < count; i++) {
			if (rand.nextFloat() > (strength >= 1.15 ? 0.85f : 0.60f)) continue;
			double forwardOffset = -(5.0 + rand.nextDouble() * 11.0);
			double lateralOffset = (rand.nextDouble() - 0.5) * 28.0;
			double sx = px + ux * forwardOffset + perpX * lateralOffset;
			double sz = pz + uz * forwardOffset + perpZ * lateralOffset;

			int skyY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(sx), (int) Math.floor(sz));
			// Glide cleanly above terrain mounds and rooftops even if the player stands beside one
			double sy = Math.max(py + 1.2, skyY + 1.0) + rand.nextDouble() * 6.5;
			if (sy - py > 18.0) continue;

			level.addParticle(ModParticles.WIND_STREAK, sx, sy, sz, vx, 0.0, vz);
		}
	}

	private static void spawnBlownLeavesAndAudio(
		ClientLevel level,
		RandomSource rand,
		double px, double py, double pz,
		double wx, double wz,
		double strength,
		Season season
	) {
		int baseProbes = switch (season) {
			case AUTUMN -> 7;
			case SPRING -> 5;
			case SUMMER -> 4;
			case WINTER -> 2;
		};
		int probes = baseProbes + (int) (strength * 5.0);
		float spawnChance = switch (season) {
			case AUTUMN -> (float) Math.min(0.95, 0.25 + strength * 0.55);
			case SPRING -> (float) Math.min(0.75, 0.14 + strength * 0.44);
			default -> (float) Math.min(0.65, 0.06 + strength * 0.38);
		};

		boolean playedLeafSoundThisTick = false;
		for (int i = 0; i < probes; i++) {
			int bx = (int) Math.floor(px) + rand.nextIntBetweenInclusive(-18, 18);
			int by = (int) Math.floor(py) + rand.nextIntBetweenInclusive(1, 14);
			int bz = (int) Math.floor(pz) + rand.nextIntBetweenInclusive(-18, 18);
			MUTABLE_POS.set(bx, by, bz);
			BlockState state = level.getBlockState(MUTABLE_POS);
			if (!state.is(BlockTags.LEAVES)) continue;

			int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
			if (by < surfaceY - 4) continue;

			if (!playedLeafSoundThisTick && leafSoundCooldown <= 0 && strength >= 0.45 && rand.nextInt(3) == 0) {
				float vol = (float) Math.max(0.06, Math.min(0.20, 0.05 + strength * 0.11));
				float pitch = 0.85f + rand.nextFloat() * 0.30f;
				level.playLocalSound(
					bx + 0.5, by + 0.5, bz + 0.5,
					SoundEvents.POPLAR_LEAVES_AMBIENT.value(),
					SoundSource.AMBIENT,
					vol,
					pitch,
					false
				);
				leafSoundCooldown = 30 + rand.nextInt(26);
				playedLeafSoundThisTick = true;
			}

			if (rand.nextFloat() > spawnChance) continue;
			MUTABLE_POS.set(bx, by - 1, bz);
			if (!level.getBlockState(MUTABLE_POS).isAir()) continue;

			double lx = bx + rand.nextDouble();
			double ly = by - 0.05;
			double lz = bz + rand.nextDouble();

			if (season == Season.SPRING && rand.nextInt(4) == 0) {
				level.addParticle(ParticleTypes.CHERRY_LEAVES, lx, ly, lz, wx * 0.25, -0.02, wz * 0.25);
			} else if (season == Season.AUTUMN) {
				level.addParticle(
					AUTUMN_LEAF_OPTIONS[rand.nextInt(AUTUMN_LEAF_OPTIONS.length)],
					lx, ly, lz,
					wx * 0.26, -0.02, wz * 0.26
				);
			} else {
				MUTABLE_POS.set(bx, by, bz);
				int rgb = level.getClientLeafTintColor(MUTABLE_POS);
				level.addParticle(
					ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFF000000 | rgb),
					lx, ly, lz,
					wx * 0.26, -0.02, wz * 0.26
				);
			}
		}
	}

	private static void spawnTallGrassRustleAndAudio(
		ClientLevel level,
		RandomSource rand,
		double px, double pz,
		double wx, double wz,
		double strength
	) {
		if (strength < 0.40) {
			return;
		}

		int probes = 4 + (int) (strength * 4.0);
		boolean playedGrassSound = false;
		for (int i = 0; i < probes; i++) {
			int bx = (int) Math.floor(px) + rand.nextIntBetweenInclusive(-16, 16);
			int bz = (int) Math.floor(pz) + rand.nextIntBetweenInclusive(-16, 16);
			int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
			if (topY < level.getMinY() || topY >= level.getMaxY()) continue;

			// Plant blocks sit at topY (if non-blocking) or topY - 1
			MUTABLE_POS.set(bx, topY, bz);
			BlockState state = level.getBlockState(MUTABLE_POS);
			int pyBlock = topY;
			if (!isFoliagePlant(state)) {
				MUTABLE_POS.set(bx, topY - 1, bz);
				state = level.getBlockState(MUTABLE_POS);
				pyBlock = topY - 1;
				if (!isFoliagePlant(state)) continue;
			}

			if (!playedGrassSound && grassSoundCooldown <= 0 && strength >= 0.48 && rand.nextInt(3) == 0) {
				float vol = (float) Math.max(0.05, Math.min(0.16, 0.04 + strength * 0.09));
				float pitch = 0.85f + rand.nextFloat() * 0.25f;
				level.playLocalSound(
					bx + 0.5, pyBlock + 0.5, bz + 0.5,
					SoundEvents.DRY_GRASS,
					SoundSource.AMBIENT,
					vol,
					pitch,
					false
				);
				grassSoundCooldown = 40 + rand.nextInt(31);
				playedGrassSound = true;
			}

			if (rand.nextFloat() > Math.min(0.75f, (float) (strength * 0.55))) continue;
			double sx = bx + rand.nextDouble();
			double sy = pyBlock + 0.65 + rand.nextDouble() * 0.45;
			double sz = bz + rand.nextDouble();

			if (strength >= 0.85 && rand.nextInt(3) == 0) {
				int grassRgb = BiomeColors.getAverageGrassColor(level, MUTABLE_POS);
				level.addParticle(
					ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFF000000 | grassRgb),
					sx, sy, sz,
					wx * 0.28, 0.01, wz * 0.28
				);
			} else {
				// Tiny crisp pollen/seed speck skimming off grass tips (non-smoky)
				level.addParticle(ParticleTypes.WHITE_ASH, sx, sy, sz, wx * 0.36, 0.015, wz * 0.36);
			}
		}
	}

	private static boolean isFoliagePlant(BlockState state) {
		return state.is(Blocks.TALL_GRASS)
			|| state.is(Blocks.SHORT_GRASS)
			|| state.is(Blocks.FERN)
			|| state.is(Blocks.LARGE_FERN)
			|| state.is(BlockTags.CROPS)
			|| state.is(BlockTags.FLOWERS);
	}

	private static void spawnSnowOrSandDrift(
		ClientLevel level,
		RandomSource rand,
		double px, double pz,
		double wx, double wz,
		double ux, double uz,
		double perpX, double perpZ,
		double strength
	) {
		if (strength < 0.65) {
			return;
		}
		int probes = strength >= 1.15 ? 5 : 3;
		for (int i = 0; i < probes; i++) {
			double forwardOffset = -(2.0 + rand.nextDouble() * 13.0);
			double lateralOffset = (rand.nextDouble() - 0.5) * 26.0;
			int gx = (int) Math.floor(px + ux * forwardOffset + perpX * lateralOffset);
			int gz = (int) Math.floor(pz + uz * forwardOffset + perpZ * lateralOffset);
			int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING, gx, gz) - 1;
			if (gy < level.getMinY() || gy >= level.getMaxY()) continue;

			MUTABLE_POS.set(gx, gy, gz);
			BlockState surface = level.getBlockState(MUTABLE_POS);
			double sx = gx + rand.nextDouble();
			double sy = gy + 1.12;
			double sz = gz + rand.nextDouble();

			if (surface.is(Blocks.SNOW) || surface.is(Blocks.SNOW_BLOCK) || surface.is(Blocks.ICE)) {
				level.addParticle(ParticleTypes.SNOWFLAKE, sx, sy, sz, wx * 0.35, 0.02, wz * 0.35);
			} else if (surface.is(Blocks.SAND)) {
				level.addParticle(SAND_DUST, sx, sy, sz, wx * 0.45, 0.02, wz * 0.45);
			} else if (surface.is(Blocks.RED_SAND)) {
				level.addParticle(RED_SAND_DUST, sx, sy, sz, wx * 0.45, 0.02, wz * 0.45);
			}
		}
	}

	private static void spawnWinterFlurries(
		ClientLevel level,
		RandomSource rand,
		double px, double py, double pz,
		double wx, double wz,
		double ux, double uz,
		double perpX, double perpZ,
		double strength
	) {
		int flakes = Math.min(10, 3 + (int) Math.round(strength * 5.0));
		for (int i = 0; i < flakes; i++) {
			double forwardOffset = -(3.0 + rand.nextDouble() * 14.0);
			double lateralOffset = (rand.nextDouble() - 0.5) * 26.0;
			double sx = px + ux * forwardOffset + perpX * lateralOffset;
			double sz = pz + uz * forwardOffset + perpZ * lateralOffset;
			int skyY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(sx), (int) Math.floor(sz));
			double sy = Math.max(py + 1.5, skyY + 1.0) + rand.nextDouble() * 8.5;
			if (sy - py < 18.0) {
				level.addParticle(ParticleTypes.SNOWFLAKE, sx, sy, sz, wx * 0.30, -0.03, wz * 0.30);
			}
		}
	}

	private static void tickOpenAirWindAudio(
		ClientLevel level,
		RandomSource rand,
		double px, double py, double pz,
		double ux, double uz,
		double strength
	) {
		if (windSoundCooldown > 0 || strength < 0.68) {
			return;
		}
		double shelterGain = 0.30 + 0.70 * smoothPlayerExposure;
		float volume = (float) Math.max(0.03, Math.min(0.20, (strength - 0.60) * 0.20 * shelterGain));
		float pitch = 0.55f + rand.nextFloat() * 0.25f;
		level.playLocalSound(
			px - ux * 3.0, py + 2.0, pz - uz * 3.0,
			SoundEvents.BREEZE_IDLE_AIR,
			SoundSource.WEATHER,
			volume,
			pitch,
			false
		);
		windSoundCooldown = 35 + rand.nextInt(21);
	}
}
