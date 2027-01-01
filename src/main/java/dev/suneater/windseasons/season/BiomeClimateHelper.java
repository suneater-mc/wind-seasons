package dev.suneater.windseasons.season;

import dev.suneater.windseasons.config.WindSeasonsConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Context-aware climate rules for semi-arid biomes (Savanna &amp; Badlands), Deserts,
 * and waterways ({@code river} / {@code beach}) crossing or bordering them:
 * <ul>
 *   <li>Savanna &amp; Badlands (+ surrounding waterways): rain during Spring &amp; thunderstorms;
 *       rare thin 1-layer snowfall during Winter thunderstorms without freezing water.</li>
 *   <li>Desert (+ surrounding waterways): dry year-round.</li>
 *   <li>Transition zones (Savanna/Badlands/Desert &harr; Plains/Forest): deterministic patched
 *       dithered freezing &amp; snow so rivers fade smoothly from solid ice to open water.</li>
 * </ul>
 */
public final class BiomeClimateHelper {
	private static final int[] OFFSETS_X = {12, -12, 0, 0, 24, -24, 0, 0};
	private static final int[] OFFSETS_Z = {0, 0, 12, -12, 0, 0, 24, -24};
	private static final ThreadLocal<BlockPos.MutableBlockPos> PROBE_POS =
		ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);
	private static final ThreadLocal<int[]> COUNTS_TMP =
		ThreadLocal.withInitial(() -> new int[3]); // [temperate, semiArid, desert]

	private BiomeClimateHelper() {}

	/**
	 * Resolves effective precipitation for client weather curtains and ambient flurries.
	 */
	public static Biome.Precipitation resolveEffectivePrecipitation(
		LevelReader level,
		BlockPos pos,
		Biome.Precipitation vanillaPrecip
	) {
		if (level == null || pos == null) {
			return vanillaPrecip;
		}
		if (!(level instanceof Level lvl) || !Level.OVERWORLD.equals(lvl.dimension())) {
			return vanillaPrecip;
		}
		Season season = SeasonRuntime.get().season();
		boolean winterSnow = WindSeasonsConfig.get().enableSeasonSnow && SeasonRuntime.isWinterSnowActive();
		boolean thundering = lvl.isThundering();

		Holder<Biome> holder = level.getBiome(pos);
		if (isSemiAridBiome(holder)) {
			return resolveSemiAridPrecipitation(season, winterSnow, thundering);
		}
		if (isDesertBiome(holder)) {
			return Biome.Precipitation.NONE;
		}
		if (!isWaterwayBiome(holder)) {
			return vanillaPrecip;
		}

		int[] counts = sampleLandNeighbors(level, pos);
		int temperate = counts[0];
		int semiArid = counts[1];
		int desert = counts[2];
		int aridTotal = semiArid + desert;
		if (aridTotal == 0) {
			return vanillaPrecip;
		}

		if (temperate == 0) {
			if (semiArid >= desert) {
				return resolveSemiAridPrecipitation(season, winterSnow, thundering);
			}
			return Biome.Precipitation.NONE;
		}

		float aridRatio = (float) aridTotal / (aridTotal + temperate);
		if (passesTransitionDither(pos.getX() >> 2, pos.getZ() >> 2, aridRatio)) {
			return vanillaPrecip;
		}
		if (semiArid >= desert) {
			return resolveSemiAridPrecipitation(season, winterSnow, thundering);
		}
		return Biome.Precipitation.NONE;
	}

	/**
	 * Pure rule for Savanna &amp; Badlands precipitation:
	 * Spring -&gt; rain; Summer/Autumn -&gt; rain only during thunderstorm;
	 * Winter -&gt; snow only during thunderstorm.
	 */
	public static Biome.Precipitation resolveSemiAridPrecipitation(
		Season season,
		boolean winterSnowActive,
		boolean thundering
	) {
		if (winterSnowActive) {
			return thundering ? Biome.Precipitation.SNOW : Biome.Precipitation.NONE;
		}
		if (season == Season.SPRING || thundering) {
			return Biome.Precipitation.RAIN;
		}
		return Biome.Precipitation.NONE;
	}

	/**
	 * Returns {@code true} when water freezing should be blocked during Winter:
	 * always blocked in Savanna, Badlands, Desert, and rivers/beaches fully surrounded by them;
	 * smoothly dithered into patchy ice floes across Savanna/Desert &harr; Plains border zones.
	 */
	public static boolean shouldBlockWinterFreeze(LevelReader level, BlockPos pos) {
		if (level == null || pos == null) {
			return false;
		}
		if (!WindSeasonsConfig.get().enableSeasonSnow || !SeasonRuntime.isWinterSnowActive()) {
			return false;
		}
		Holder<Biome> holder = level.getBiome(pos);
		if (isSemiAridBiome(holder) || isDesertBiome(holder)) {
			return true;
		}
		if (!isWaterwayBiome(holder)) {
			return false;
		}

		int[] counts = sampleLandNeighbors(level, pos);
		int temperate = counts[0];
		int aridTotal = counts[1] + counts[2];
		if (aridTotal == 0) {
			return false;
		}
		if (temperate == 0) {
			return true;
		}
		float aridRatio = (float) aridTotal / (aridTotal + temperate);
		// 2x2 block patch hash creates natural floating ice floes along transition borders
		return !passesTransitionDither(pos.getX() >> 1, pos.getZ() >> 1, aridRatio);
	}

	/**
	 * Returns {@code true} when snow accumulation should be suppressed on arid waterways
	 * or feathered out along arid &harr; temperate river transitions.
	 */
	public static boolean shouldBlockWinterSnowOnWaterway(LevelReader level, BlockPos pos) {
		if (level == null || pos == null) {
			return false;
		}
		if (!WindSeasonsConfig.get().enableSeasonSnow || !SeasonRuntime.isWinterSnowActive()) {
			return false;
		}
		Holder<Biome> holder = level.getBiome(pos);
		if (!isWaterwayBiome(holder)) {
			return false;
		}
		int[] counts = sampleLandNeighbors(level, pos);
		int temperate = counts[0];
		int semiArid = counts[1];
		int desert = counts[2];
		int aridTotal = semiArid + desert;
		if (aridTotal == 0) {
			return false;
		}
		boolean thundering = level instanceof Level lvl && lvl.isThundering();
		if (temperate == 0) {
			if (semiArid >= desert && thundering) {
				return !canPlaceThinStormDusting(level, pos);
			}
			return true;
		}
		float aridRatio = (float) aridTotal / (aridTotal + temperate);
		if (passesTransitionDither(pos.getX() >> 1, pos.getZ() >> 1, aridRatio)) {
			return false;
		}
		if (semiArid >= desert && thundering) {
			return !canPlaceThinStormDusting(level, pos);
		}
		return true;
	}

	/**
	 * Allows rare, thin (1-layer max) snow accumulation directly on Savanna &amp; Badlands land
	 * during Winter thunderstorms.
	 */
	public static boolean shouldAllowThinWinterStormSnow(LevelReader level, BlockPos pos) {
		if (level == null || pos == null) {
			return false;
		}
		if (!WindSeasonsConfig.get().enableSeasonSnow || !SeasonRuntime.isWinterSnowActive()) {
			return false;
		}
		if (!(level instanceof Level lvl) || !Level.OVERWORLD.equals(lvl.dimension()) || !lvl.isThundering()) {
			return false;
		}
		Holder<Biome> holder = level.getBiome(pos);
		if (!isSemiAridBiome(holder)) {
			return false;
		}
		return canPlaceThinStormDusting(level, pos);
	}

	private static boolean canPlaceThinStormDusting(LevelReader level, BlockPos pos) {
		if (!level.isInsideBuildHeight(pos.getY())) {
			return false;
		}
		if (level.getBrightness(LightLayer.BLOCK, pos) >= 10) {
			return false;
		}
		BlockState current = level.getBlockState(pos);
		// Cap at 1 thin layer: only place snow on air, never stack deeper than 1 layer
		if (!current.isAir()) {
			return false;
		}
		return Blocks.SNOW.defaultBlockState().canSurvive(level, pos);
	}

	/**
	 * Deterministic spatial dither returning {@code true} when a transition-zone cell
	 * behaves as temperate (freeze/snow) rather than arid.
	 */
	public static boolean passesTransitionDither(int cellX, int cellZ, float aridRatio) {
		if (aridRatio <= 0.0f) {
			return true;
		}
		if (aridRatio >= 1.0f) {
			return false;
		}
		long h = (long) cellX * 0x9E3779B97F4A7C15L ^ (long) cellZ * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		h = h ^ (h >>> 31);
		float sample = ((h >>> 40) & 0xFFFFFF) / (float) (1 << 24);
		return sample >= aridRatio;
	}

	public static boolean isSemiAridBiome(Holder<Biome> holder) {
		return holder.is(Biomes.SAVANNA)
			|| holder.is(Biomes.SAVANNA_PLATEAU)
			|| holder.is(Biomes.WINDSWEPT_SAVANNA)
			|| holder.is(Biomes.BADLANDS)
			|| holder.is(Biomes.ERODED_BADLANDS)
			|| holder.is(Biomes.WOODED_BADLANDS);
	}

	public static boolean isDesertBiome(Holder<Biome> holder) {
		if (holder.is(Biomes.DESERT)) {
			return true;
		}
		if (isSemiAridBiome(holder)) {
			return false;
		}
		Biome b = holder.value();
		return !b.hasPrecipitation() || b.getBaseTemperature() > 1.15f;
	}

	public static boolean isWaterwayBiome(Holder<Biome> holder) {
		return holder.is(Biomes.RIVER) || holder.is(Biomes.BEACH);
	}

	private static boolean isWaterwayOrOcean(Holder<Biome> holder) {
		return isWaterwayBiome(holder)
			|| holder.is(Biomes.WARM_OCEAN)
			|| holder.is(Biomes.LUKEWARM_OCEAN)
			|| holder.is(Biomes.DEEP_LUKEWARM_OCEAN);
	}

	private static int[] sampleLandNeighbors(LevelReader level, BlockPos pos) {
		int[] counts = COUNTS_TMP.get();
		counts[0] = 0; // temperate
		counts[1] = 0; // semiArid
		counts[2] = 0; // desert

		BlockPos.MutableBlockPos probe = PROBE_POS.get();
		int bx = pos.getX();
		int by = pos.getY();
		int bz = pos.getZ();

		for (int i = 0; i < OFFSETS_X.length; i++) {
			int px = bx + OFFSETS_X[i];
			int pz = bz + OFFSETS_Z[i];
			if (!level.hasChunk(px >> 4, pz >> 4)) {
				continue;
			}
			probe.set(px, by, pz);
			Holder<Biome> neighbor = level.getBiome(probe);
			if (isWaterwayOrOcean(neighbor)) {
				continue;
			}
			if (isSemiAridBiome(neighbor)) {
				counts[1]++;
			} else if (isDesertBiome(neighbor)) {
				counts[2]++;
			} else {
				counts[0]++;
			}
		}
		return counts;
	}
}
