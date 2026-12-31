package dev.suneater.windseasons.api;

import dev.suneater.windseasons.season.SeasonRuntime;
import dev.suneater.windseasons.wind.WindSimulation;
import dev.suneater.windseasons.world.WindSeasonManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Stable zero-dependency public integration API for external mods (e.g. Falling Trees).
 */
public final class WindApi {
	@FunctionalInterface
	public interface ClientSampler {
		void sample(double[] outGlobalVec);
	}

	private static volatile ClientSampler clientSampler;
	private static final ThreadLocal<double[]> CLIENT_TMP = ThreadLocal.withInitial(() -> new double[3]);

	private WindApi() {}

	public static void setClientSampler(ClientSampler sampler) {
		clientSampler = sampler;
	}

	/**
	 * Samples physical outdoor wind at {@code (x, y, z)} in {@code level}.
	 *
	 * @param outVec array of length {@code >= 3}; filled with {@code [windX, windZ, localStrength]}
	 * @return {@code true} if outdoor Overworld wind applies at this dimension/position
	 */
	public static boolean sampleWind(Level level, double x, double y, double z, double[] outVec) {
		if (outVec == null || outVec.length < 3) {
			return false;
		}
		if (level == null || !Level.OVERWORLD.equals(level.dimension())) {
			outVec[0] = 0.0;
			outVec[1] = 0.0;
			outVec[2] = 0.0;
			return false;
		}

		double exposure = computeSkyExposure(level, (int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
		if (exposure <= 0.01) {
			outVec[0] = 0.0;
			outVec[1] = 0.0;
			outVec[2] = 0.0;
			return false;
		}

		double globalStrength;
		double unitX;
		double unitZ;
		if (!level.isClientSide()) {
			WindSeasonManager manager = WindSeasonManager.get();
			globalStrength = manager.getWindStrength();
			unitX = manager.getUnitX();
			unitZ = manager.getUnitZ();
		} else {
			ClientSampler sampler = clientSampler;
			if (sampler == null) {
				outVec[0] = 0.0;
				outVec[1] = 0.0;
				outVec[2] = 0.0;
				return false;
			}
			sampler.sample(outVec);
			unitX = outVec[0];
			unitZ = outVec[1];
			globalStrength = outVec[2];
		}

		WindSimulation.computeLocalWind(unitX, unitZ, globalStrength, y, level.getSeaLevel(), exposure, outVec);
		return outVec[2] > 1.0e-4;
	}

	/**
	 * Lightweight O(1) shelter check using Minecraft's heightmap plus 3x3 eaves sampling.
	 */
	public static double computeSkyExposure(Level level, int bx, int by, int bz) {
		int centerSurface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
		if (by >= centerSurface) {
			return 1.0;
		}
		// Partially exposed right beneath canopy edge / eaves
		if (by >= centerSurface - 2) {
			return 0.45;
		}
		// Check adjacent blocks to distinguish sitting near an open doorway/wall edge from deep indoors
		int openNeighbors = 0;
		if (by >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx + 2, bz)) openNeighbors++;
		if (by >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx - 2, bz)) openNeighbors++;
		if (by >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz + 2)) openNeighbors++;
		if (by >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz - 2)) openNeighbors++;
		if (openNeighbors == 0) {
			return 0.0;
		}
		return 0.12 * openNeighbors;
	}

	public static double getWindStrength(Level level) {
		if (level == null || !Level.OVERWORLD.equals(level.dimension())) {
			return 0.0;
		}
		if (!level.isClientSide()) {
			return WindSeasonManager.get().getWindStrength();
		}
		ClientSampler sampler = clientSampler;
		if (sampler == null) return 0.0;
		double[] tmp = CLIENT_TMP.get();
		sampler.sample(tmp);
		return tmp[2];
	}

	public static String getSeasonName(Level level) {
		return SeasonRuntime.get().season().id();
	}
}
