package dev.suneater.windseasons.client;

import dev.suneater.windseasons.compat.XaeroCompatBridge;
import dev.suneater.windseasons.config.WindSeasonsConfig;
import dev.suneater.windseasons.network.WindSeasonSyncPayload;
import dev.suneater.windseasons.season.Season;
import dev.suneater.windseasons.season.SeasonRuntime;
import dev.suneater.windseasons.wind.WindSimulation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Client-side synced & interpolated wind/season cache with precomputed Sodium tint snapshots,
 * per-tick wind vectors, and staggered chunk tint refreshes.
 */
public final class ClientWindSeasonState {
	private static final int BIRCH_DEFAULT_RGB = 0x80A755;
	private static final int SPRUCE_DEFAULT_RGB = 0x619961;
	private static final int AUTUMN_BIRCH_GOLD_RGB = 0xE5B432;

	public record TintSnapshot(
		boolean enabled,
		int grassTargetRgb,
		float grassWeight,
		int foliageTargetRgb,
		float foliageWeight,
		int birchLeafArgb,
		int spruceLeafArgb
	) {
		public static final TintSnapshot DISABLED = new TintSnapshot(
			false, 0, 0.0f, 0, 0.0f, 0xFF000000 | BIRCH_DEFAULT_RGB, 0xFF000000 | SPRUCE_DEFAULT_RGB
		);
	}

	private static volatile boolean active = false;
	private static volatile boolean inOverworld = false;
	private static volatile Season season = Season.SPRING;
	private static volatile Season nextSeason = Season.SUMMER;
	private static volatile int dayInSeason = 1;
	private static volatile int daysPerSeason = 7;
	private static volatile float seasonProgress = 0.0f;
	private static volatile boolean winterSnowActive = false;
	private static volatile TintSnapshot tintSnapshot = TintSnapshot.DISABLED;

	private static volatile float targetWindX = 0.0f;
	private static volatile float targetWindZ = 0.0f;
	private static volatile float targetStrength = 0.0f;
	private static volatile float targetGust = 0.0f;

	private static float smoothWindX = 0.0f;
	private static float smoothWindZ = 0.0f;
	private static float smoothStrength = 0.0f;
	private static float smoothUnitX = 0.0f;
	private static float smoothUnitZ = 0.0f;
	private static boolean particleWindActive = false;
	private static float weatherShearX = 0.0f;
	private static float weatherShearZ = 0.0f;

	private static int lastTintBucket = -1;
	private static int refreshCooldownTicks = 0;
	private static boolean lastTintInOverworld = false;
	private static boolean lastTintConfigEnabled = true;

	private static int pendingRefreshStage = 0;
	private static int pendingRefreshDelay = 0;
	private static int pendingCenterSx = 0;
	private static int pendingCenterSz = 0;
	private static int pendingMaxDist = 0;
	private static int pendingPrevRadius = 0;

	private ClientWindSeasonState() {}

	public static void onPayload(WindSeasonSyncPayload payload, Minecraft mc) {
		Season newSeason = Season.fromOrdinal(payload.seasonOrdinal());
		int newBucket = newSeason.ordinal() * 10 + Math.min(9, (int) (payload.seasonProgress() * 10.0f));

		boolean firstSync = !active;
		boolean bucketChanged = newBucket != lastTintBucket;

		active = true;
		inOverworld = mc.level == null || Level.OVERWORLD.equals(mc.level.dimension());
		season = newSeason;
		nextSeason = newSeason.next();
		dayInSeason = payload.dayInSeason();
		daysPerSeason = Math.max(1, payload.daysPerSeason());
		seasonProgress = payload.seasonProgress();
		winterSnowActive = payload.winterSnowActive();

		targetWindX = payload.windX();
		targetWindZ = payload.windZ();
		targetStrength = payload.windStrength();
		targetGust = payload.gustStrength();

		if (firstSync) {
			smoothWindX = targetWindX;
			smoothWindZ = targetWindZ;
			smoothStrength = targetStrength;
		}
		updateWindAndWeatherCaches();
		rebuildTintSnapshot();

		if (!mc.hasSingleplayerServer()) {
			SeasonRuntime.update(
				new Season.SeasonState(season, dayInSeason, daysPerSeason, seasonProgress, nextSeason, false),
				winterSnowActive
			);
		}

		if (WindSeasonsConfig.get().enableSeasonColors && (payload.forceTintRefresh() || (bucketChanged && refreshCooldownTicks <= 0))) {
			lastTintBucket = newBucket;
			refreshCooldownTicks = 60;
			refreshVisibleChunkTints(mc);
		}
	}

	public static void tick(Minecraft mc) {
		if (mc.level == null) {
			inOverworld = false;
			if (active) {
				reset();
			}
			return;
		}
		inOverworld = Level.OVERWORLD.equals(mc.level.dimension());
		boolean cfgColors = WindSeasonsConfig.get().enableSeasonColors;
		if (inOverworld != lastTintInOverworld || cfgColors != lastTintConfigEnabled) {
			rebuildTintSnapshot();
		}

		if (refreshCooldownTicks > 0) {
			refreshCooldownTicks--;
		}
		smoothWindX += (targetWindX - smoothWindX) * 0.15f;
		smoothWindZ += (targetWindZ - smoothWindZ) * 0.15f;
		smoothStrength += (targetStrength - smoothStrength) * 0.15f;
		updateWindAndWeatherCaches();

		if (pendingRefreshStage > 0) {
			tickStaggeredChunkRefresh(mc.level);
		}
	}

	private static void updateWindAndWeatherCaches() {
		double len = Math.hypot(smoothWindX, smoothWindZ);
		if (!active || smoothStrength < 1.0e-4f || len < 1.0e-5) {
			smoothUnitX = 0.0f;
			smoothUnitZ = 0.0f;
		} else {
			smoothUnitX = (float) (smoothWindX / len);
			smoothUnitZ = (float) (smoothWindZ / len);
		}
		WindSeasonsConfig cfg = WindSeasonsConfig.get();
		boolean particlesEnabled = active && inOverworld && cfg.enableAmbientParticles;
		particleWindActive = particlesEnabled && smoothStrength >= 0.05f && len >= 1.0e-5;
		if (particlesEnabled) {
			weatherShearX = Math.clamp(smoothWindX * 0.36f, -0.65f, 0.65f);
			weatherShearZ = Math.clamp(smoothWindZ * 0.36f, -0.65f, 0.65f);
		} else {
			weatherShearX = 0.0f;
			weatherShearZ = 0.0f;
		}
	}

	private static void rebuildTintSnapshot() {
		boolean cfgEnabled = WindSeasonsConfig.get().enableSeasonColors;
		lastTintInOverworld = inOverworld;
		lastTintConfigEnabled = cfgEnabled;
		if (!active || !inOverworld || !cfgEnabled) {
			tintSnapshot = TintSnapshot.DISABLED;
			return;
		}

		Season current = season;
		Season next = nextSeason;
		float progress = seasonProgress;
		Season.TintParams params = current.computeTintParams(progress, next);

		int birchRgb = current.blendColor(BIRCH_DEFAULT_RGB, true, progress, next, 1.0f);
		if (current == Season.AUTUMN) {
			float goldMix = progress > 0.75f
				? 0.85f * (1.0f - (progress - 0.75f) / 0.25f * 0.45f)
				: 0.85f;
			birchRgb = Season.lerpRgb(birchRgb, AUTUMN_BIRCH_GOLD_RGB, goldMix);
		} else if (current == Season.SUMMER && progress > 0.75f) {
			birchRgb = Season.lerpRgb(birchRgb, AUTUMN_BIRCH_GOLD_RGB, ((progress - 0.75f) / 0.25f) * 0.35f);
		}

		float spruceScale = switch (current) {
			case SPRING -> 0.35f;
			case SUMMER -> 0.20f;
			case AUTUMN -> 0.45f;
			case WINTER -> 0.70f;
		};
		int spruceRgb = current.blendColor(SPRUCE_DEFAULT_RGB, true, progress, next, spruceScale);

		tintSnapshot = new TintSnapshot(
			true,
			params.grassTargetRgb(),
			params.grassWeight(),
			params.foliageTargetRgb(),
			params.foliageWeight(),
			0xFF000000 | birchRgb,
			0xFF000000 | spruceRgb
		);
	}

	public static void sampleGlobal(double[] outGlobal) {
		if (!active || smoothStrength < 1.0e-4f || (smoothUnitX == 0.0f && smoothUnitZ == 0.0f)) {
			outGlobal[0] = 0.0;
			outGlobal[1] = 0.0;
			outGlobal[2] = 0.0;
			return;
		}
		outGlobal[0] = smoothUnitX;
		outGlobal[1] = smoothUnitZ;
		outGlobal[2] = smoothStrength;
	}

	public static double computeParticleExposure(ClientLevel level, double x, double y, double z) {
		if (level == null) {
			return 0.0;
		}
		int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
		return y >= surfaceY - 1 ? 1.0 : (y >= surfaceY - 3 ? 0.45 : 0.0);
	}

	public static boolean sampleClientParticleWindWithExposure(int seaLevel, double y, double exposure, double[] outVec) {
		if (!particleWindActive || exposure <= 0.01) {
			return false;
		}
		WindSimulation.computeLocalWind(smoothUnitX, smoothUnitZ, smoothStrength, y, seaLevel, exposure, outVec);
		return outVec[2] > 1.0e-4;
	}

	/**
	 * Fast zero-allocation wind sampling for ticking client particles outdoors.
	 */
	public static boolean sampleClientParticleWind(ClientLevel level, double x, double y, double z, double[] outVec) {
		if (!particleWindActive || level == null) {
			return false;
		}
		double exposure = computeParticleExposure(level, x, y, z);
		return sampleClientParticleWindWithExposure(level.getSeaLevel(), y, exposure, outVec);
	}

	public static void reset() {
		active = false;
		inOverworld = false;
		lastTintBucket = -1;
		refreshCooldownTicks = 0;
		pendingRefreshStage = 0;
		smoothWindX = 0.0f;
		smoothWindZ = 0.0f;
		smoothStrength = 0.0f;
		smoothUnitX = 0.0f;
		smoothUnitZ = 0.0f;
		particleWindActive = false;
		weatherShearX = 0.0f;
		weatherShearZ = 0.0f;
		tintSnapshot = TintSnapshot.DISABLED;
		lastTintInOverworld = false;
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && !mc.hasSingleplayerServer()) {
			SeasonRuntime.update(new Season.SeasonState(Season.SPRING, 1, 7, 0.0f, Season.SUMMER, false), false);
		}
	}

	private static void refreshVisibleChunkTints(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) {
			return;
		}
		level.clearTintCaches();
		XaeroCompatBridge.refreshMinimapColors();
		int viewDist = Math.max(4, Math.min(12, mc.options.renderDistance().get()));
		int sx = SectionPos.blockToSectionCoord(mc.player.getBlockX());
		int sz = SectionPos.blockToSectionCoord(mc.player.getBlockZ());
		int minSy = level.getMinSectionY();
		int maxSy = level.getMaxSectionY();
		int r0 = Math.min(4, viewDist);
		level.setSectionRangeDirty(sx - r0, minSy, sz - r0, sx + r0, maxSy, sz + r0);
		if (viewDist > r0) {
			pendingRefreshStage = 1;
			pendingRefreshDelay = 3;
			pendingCenterSx = sx;
			pendingCenterSz = sz;
			pendingMaxDist = viewDist;
			pendingPrevRadius = r0;
		} else {
			pendingRefreshStage = 0;
		}
	}

	private static void tickStaggeredChunkRefresh(ClientLevel level) {
		if (!inOverworld) {
			pendingRefreshStage = 0;
			return;
		}
		if (--pendingRefreshDelay > 0) {
			return;
		}
		int cx = pendingCenterSx;
		int cz = pendingCenterSz;
		int prevR = pendingPrevRadius;
		int nextR = (pendingRefreshStage == 1) ? Math.min(8, pendingMaxDist) : pendingMaxDist;
		if (nextR > prevR) {
			int minSy = level.getMinSectionY();
			int maxSy = level.getMaxSectionY();
			level.setSectionRangeDirty(cx - nextR, minSy, cz - nextR, cx + nextR, maxSy, cz - prevR - 1);
			level.setSectionRangeDirty(cx - nextR, minSy, cz + prevR + 1, cx + nextR, maxSy, cz + nextR);
			level.setSectionRangeDirty(cx - nextR, minSy, cz - prevR, cx - prevR - 1, maxSy, cz + prevR);
			level.setSectionRangeDirty(cx + prevR + 1, minSy, cz - prevR, cx + nextR, maxSy, cz + prevR);
		}
		if (pendingRefreshStage == 1 && nextR < pendingMaxDist) {
			pendingRefreshStage = 2;
			pendingPrevRadius = nextR;
			pendingRefreshDelay = 3;
		} else {
			pendingRefreshStage = 0;
		}
	}

	public static TintSnapshot tintSnapshot() {
		return tintSnapshot;
	}

	public static boolean isActive() {
		return active;
	}

	public static boolean isOverworldActive() {
		return active && inOverworld;
	}

	public static boolean isParticleWindActive() {
		return particleWindActive;
	}

	public static Season season() {
		return season;
	}

	public static Season nextSeason() {
		return nextSeason;
	}

	public static int dayInSeason() {
		return dayInSeason;
	}

	public static int daysPerSeason() {
		return daysPerSeason;
	}

	public static float seasonProgress() {
		return seasonProgress;
	}

	public static boolean isWinterSnowActive() {
		return winterSnowActive;
	}

	public static float smoothWindX() {
		return smoothWindX;
	}

	public static float smoothWindZ() {
		return smoothWindZ;
	}

	public static float smoothUnitX() {
		return smoothUnitX;
	}

	public static float smoothUnitZ() {
		return smoothUnitZ;
	}

	public static float smoothStrength() {
		return smoothStrength;
	}

	public static float weatherShearX() {
		return weatherShearX;
	}

	public static float weatherShearZ() {
		return weatherShearZ;
	}

	public static float gustStrength() {
		return targetGust;
	}
}
