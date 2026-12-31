package dev.suneater.windseasons.season;

import java.util.Locale;

/**
 * Four-season cycle with smooth color transitions, wind climate baselines, and crop modifiers.
 */
public enum Season {
	SPRING("spring", 0xFF6EEB83, 0x3AD65A, 0x4CE86B, 0.22f, 0.30f, 1.05, 1.20f, 1.20f),
	SUMMER("summer", 0xFFFFD166, 0x67C940, 0x4FB832, 0.08f, 0.10f, 0.80, 1.00f, 1.00f),
	AUTUMN("autumn", 0xFFF48444, 0xB89B3B, 0xD96B27, 0.42f, 0.72f, 1.25, 1.10f, 1.10f),
	WINTER("winter", 0xFF8BE0FF, 0x9BB5AD, 0x8BA69E, 0.48f, 0.56f, 1.35, 0.55f, 0.90f);

	private static final Season[] VALUES = values();

	private final String id;
	private final int hudAccentArgb;
	private final int grassTargetRgb;
	private final int foliageTargetRgb;
	private final float grassBlend;
	private final float foliageBlend;
	private final double windMultiplier;
	private final float outdoorCropMultiplier;
	private final float shelteredCropMultiplier;

	Season(
		String id,
		int hudAccentArgb,
		int grassTargetRgb,
		int foliageTargetRgb,
		float grassBlend,
		float foliageBlend,
		double windMultiplier,
		float outdoorCropMultiplier,
		float shelteredCropMultiplier
	) {
		this.id = id;
		this.hudAccentArgb = hudAccentArgb;
		this.grassTargetRgb = grassTargetRgb;
		this.foliageTargetRgb = foliageTargetRgb;
		this.grassBlend = grassBlend;
		this.foliageBlend = foliageBlend;
		this.windMultiplier = windMultiplier;
		this.outdoorCropMultiplier = outdoorCropMultiplier;
		this.shelteredCropMultiplier = shelteredCropMultiplier;
	}

	public record SeasonState(
		Season season,
		int dayInSeason,
		int daysPerSeason,
		float progress,
		Season nextSeason,
		boolean locked
	) {
		public String translationKey() {
			return season.translationKey();
		}
	}

	public String id() {
		return id;
	}

	public String translationKey() {
		return "season.windseasons." + id;
	}

	public int hudAccentArgb() {
		return hudAccentArgb;
	}

	public int grassTargetRgb() {
		return grassTargetRgb;
	}

	public int foliageTargetRgb() {
		return foliageTargetRgb;
	}

	public double windBaselineMultiplier() {
		return windMultiplier;
	}

	public float cropGrowthMultiplier(boolean sheltered) {
		return sheltered ? shelteredCropMultiplier : outdoorCropMultiplier;
	}

	public boolean isWinterSnowSeason() {
		return this == WINTER;
	}

	public record TintParams(int grassTargetRgb, float grassWeight, int foliageTargetRgb, float foliageWeight) {}

	public Season next() {
		return VALUES[(ordinal() + 1) % VALUES.length];
	}

	public static Season fromName(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		String normalized = raw.trim().toLowerCase(Locale.ROOT);
		for (Season s : VALUES) {
			if (s.id.equals(normalized)) {
				return s;
			}
		}
		return null;
	}

	public static Season fromOrdinal(int ord) {
		if (ord < 0 || ord >= VALUES.length) {
			return SPRING;
		}
		return VALUES[ord];
	}

	/**
	 * Computes the active season state from Overworld ticks divided into 24,000-tick days.
	 */
	public static SeasonState compute(long worldDay, int daysPerSeason, int dayOffset, Season lockedSeason) {
		int safeDays = Math.max(1, daysPerSeason);
		long totalDays = worldDay + dayOffset;
		int cycleLength = safeDays * VALUES.length;
		long mod = Math.floorMod(totalDays, cycleLength);
		int index = (int) (mod / safeDays);
		int dayInSeason = (int) (mod % safeDays) + 1;
		float progress = (mod % safeDays) / (float) safeDays;

		if (lockedSeason != null) {
			return new SeasonState(lockedSeason, dayInSeason, safeDays, progress, lockedSeason, true);
		}
		Season current = fromOrdinal(index);
		return new SeasonState(current, dayInSeason, safeDays, progress, current.next(), false);
	}

	/**
	 * Precomputes cross-faded seasonal target colors and blend weights so block/biome tint
	 * callbacks avoid repeating progress/next-season math for every vertex or block.
	 */
	public TintParams computeTintParams(float progress, Season nextSeason) {
		float clampedProgress = Math.max(0.0f, Math.min(1.0f, progress));
		float nextMix = 0.0f;
		if (nextSeason != null && nextSeason != this && clampedProgress > 0.75f) {
			nextMix = (clampedProgress - 0.75f) / 0.25f * 0.5f;
		}
		int gTargetB = nextSeason != null ? nextSeason.grassTargetRgb : this.grassTargetRgb;
		float gWeightB = nextSeason != null ? nextSeason.grassBlend : this.grassBlend;
		int fTargetB = nextSeason != null ? nextSeason.foliageTargetRgb : this.foliageTargetRgb;
		float fWeightB = nextSeason != null ? nextSeason.foliageBlend : this.foliageBlend;
		return new TintParams(
			lerpRgb(this.grassTargetRgb, gTargetB, nextMix),
			this.grassBlend + (gWeightB - this.grassBlend) * nextMix,
			lerpRgb(this.foliageTargetRgb, fTargetB, nextMix),
			this.foliageBlend + (fWeightB - this.foliageBlend) * nextMix
		);
	}

	/**
	 * Smoothly blends a biome RGB tint toward the current season (cross-fading into the next season
	 * during the final 25% of each season).
	 */
	public int blendColor(int baseRgb, boolean foliage, float progress, Season nextSeason) {
		return blendColor(baseRgb, foliage, progress, nextSeason, 1.0f);
	}

	/**
	 * Climate-scaled variant allowing dry or evergreen biomes to receive gentler seasonal shifts
	 * while still visibly participating in every season.
	 */
	public int blendColor(int baseRgb, boolean foliage, float progress, Season nextSeason, float intensityScale) {
		float scale = Math.max(0.0f, Math.min(1.0f, intensityScale));
		if (scale <= 1.0e-5f) {
			return baseRgb & 0xFFFFFF;
		}
		TintParams params = computeTintParams(progress, nextSeason);
		int targetRgb = foliage ? params.foliageTargetRgb() : params.grassTargetRgb();
		float weight = (foliage ? params.foliageWeight() : params.grassWeight()) * scale;
		return lerpRgb(baseRgb, targetRgb, weight);
	}

	public static int lerpRgb(int rgbA, int rgbB, float t) {
		float clamped = Math.max(0.0f, Math.min(1.0f, t));
		int rA = (rgbA >> 16) & 0xFF;
		int gA = (rgbA >> 8) & 0xFF;
		int bA = rgbA & 0xFF;

		int rB = (rgbB >> 16) & 0xFF;
		int gB = (rgbB >> 8) & 0xFF;
		int bB = rgbB & 0xFF;

		int r = Math.round(rA + (rB - rA) * clamped);
		int g = Math.round(gA + (gB - gA) * clamped);
		int b = Math.round(bA + (bB - bA) * clamped);
		return ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
	}
}
