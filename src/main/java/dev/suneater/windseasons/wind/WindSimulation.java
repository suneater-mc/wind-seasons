package dev.suneater.windseasons.wind;

import dev.suneater.windseasons.season.Season;

/**
 * Lightweight physical wind engine using smooth directional drift and Ornstein-Uhlenbeck gusts.
 * Pure Java so physics and climate logic are fully unit-testable outside Minecraft.
 */
public final class WindSimulation {
	public enum Beaufort {
		CALM("calm", 0xFFA8B4C2),
		LIGHT_BREEZE("light_breeze", 0xFF8BE8CB),
		BREEZY("breezy", 0xFF66D1FF),
		STRONG("strong", 0xFFFFC857),
		STORM("storm", 0xFFFF6B6B);

		private final String id;
		private final int colorArgb;

		Beaufort(String id, int colorArgb) {
			this.id = id;
			this.colorArgb = colorArgb;
		}

		public String id() {
			return id;
		}

		public String translationKey() {
			return "wind.windseasons." + id;
		}

		public int colorArgb() {
			return colorArgb;
		}
	}

	private static final String[] COMPASS_8 = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
	private static final String[] ARROWS_8 = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

	private double angleRad = Math.toRadians(60.0);
	private double angularVelocity = 0.0;
	private double baseStrength = 0.25;
	private double gustStrength = 0.0;
	private double gustTarget = 0.0;
	private int ticksUntilNextGust = 160;
	private boolean overrideActive = false;
	private double overrideStrength = 0.5;
	private double overrideAngleRad = 0.0;
	private double currentEffectiveStrength = 0.25;
	private long randomState = 0x5EED_CAFE_1234_5678L;

	public void restore(
		double angleRad,
		double baseStrength,
		boolean overrideActive,
		double overrideStrength,
		double overrideAngleRad
	) {
		this.angleRad = wrapAngle(angleRad);
		this.baseStrength = clamp(baseStrength, 0.0, 1.5);
		this.overrideActive = overrideActive;
		this.overrideStrength = clamp(overrideStrength, 0.0, 1.5);
		this.overrideAngleRad = wrapAngle(overrideAngleRad);
		this.currentEffectiveStrength = overrideActive ? this.overrideStrength : this.baseStrength;
	}

	public void setOverride(double strength, double angleDeg) {
		this.overrideActive = true;
		this.overrideStrength = clamp(strength, 0.0, 1.5);
		this.overrideAngleRad = wrapAngle(Math.toRadians(angleDeg));
		this.angleRad = this.overrideAngleRad;
		this.currentEffectiveStrength = this.overrideStrength;
		this.gustStrength = Math.max(0.0, this.overrideStrength - 0.5);
	}

	public void setAuto() {
		this.overrideActive = false;
	}

	public void triggerGust(double targetBoost) {
		this.gustTarget = Math.max(this.gustTarget, clamp(targetBoost, 0.15, 0.90));
		this.ticksUntilNextGust = 140;
	}

	public void tick(long gameTime, float rainLevel, float thunderLevel, Season season, double configMultiplier) {
		double clampedMult = clamp(configMultiplier, 0.0, 3.0);
		if (overrideActive) {
			angleRad = overrideAngleRad;
			currentEffectiveStrength = clamp(overrideStrength * clampedMult, 0.0, 1.5);
			return;
		}

		// Smooth slow wind direction drift
		double harmonic = Math.sin(gameTime * 0.00075) * 0.0009 + Math.cos(gameTime * 0.00031) * 0.0006;
		double jitter = (nextSignedUnit() * 0.0011);
		angularVelocity = angularVelocity * 0.94 + (harmonic + jitter) * 0.06;
		angleRad = wrapAngle(angleRad + angularVelocity);

		// Synoptic smooth baseline modulated by season and vanilla weather
		double wave = 0.24 + 0.14 * Math.sin(gameTime * 0.00095 + 0.7) + 0.08 * Math.cos(gameTime * 0.0023);
		double weatherBoost = clamp(rainLevel, 0.0, 1.0) * 0.30 + clamp(thunderLevel, 0.0, 1.0) * 0.45;
		double targetBase = (wave * season.windBaselineMultiplier()) + weatherBoost;
		baseStrength += (clamp(targetBase, 0.04, 1.25) - baseStrength) * 0.015;

		// Periodic Ornstein-Uhlenbeck gusts
		ticksUntilNextGust--;
		if (ticksUntilNextGust <= 0) {
			double stormChance = 0.22 + clamp(rainLevel, 0.0, 1.0) * 0.35 + clamp(thunderLevel, 0.0, 1.0) * 0.35;
			if (nextUnit() < stormChance) {
				gustTarget = 0.16 + nextUnit() * (0.28 + thunderLevel * 0.38);
				ticksUntilNextGust = 60 + nextInt(120);
			} else {
				gustTarget = 0.0;
				ticksUntilNextGust = 120 + nextInt(200);
			}
		} else if (ticksUntilNextGust < 25 && gustTarget > 0.0) {
			gustTarget *= 0.90;
		}
		gustStrength += (gustTarget - gustStrength) * 0.06;
		if (gustStrength < 0.002 && gustTarget < 0.002) {
			gustStrength = 0.0;
			gustTarget = 0.0;
		}

		currentEffectiveStrength = clamp((baseStrength + gustStrength * 0.75) * clampedMult, 0.0, 1.5);
	}

	/**
	 * Adjusts regional wind vector by elevation and sky-exposure shelter factor.
	 * {@code outVec} receives {@code [windX, windZ, localStrength]}.
	 */
	public static void computeLocalWind(
		double unitDirX,
		double unitDirZ,
		double effectiveStrength,
		double y,
		int seaLevel,
		double exposure,
		double[] outVec
	) {
		double altFactor = 1.0 + clamp((y - seaLevel) / 140.0, -0.15, 0.45);
		double exp = clamp(exposure, 0.0, 1.0);
		double local = clamp(effectiveStrength * altFactor * exp, 0.0, 1.8);
		outVec[0] = unitDirX * local;
		outVec[1] = unitDirZ * local;
		outVec[2] = local;
	}

	public static Beaufort classify(double strength) {
		if (strength < 0.12) return Beaufort.CALM;
		if (strength < 0.36) return Beaufort.LIGHT_BREEZE;
		if (strength < 0.68) return Beaufort.BREEZY;
		if (strength < 1.02) return Beaufort.STRONG;
		return Beaufort.STORM;
	}

	public static int toRedstonePower(double strength) {
		if (strength <= 0.04) return 0;
		return (int) Math.min(15, Math.max(1, Math.round((strength / 1.35) * 15.0)));
	}

	/**
	 * Returns 8-way compass label where (0, -1) is North (0 deg), (+1, 0) is East (90 deg).
	 */
	public static String compassLabel(double windX, double windZ) {
		return COMPASS_8[compassIndex(windX, windZ)];
	}

	public static String compassArrow(double windX, double windZ) {
		return ARROWS_8[compassIndex(windX, windZ)];
	}

	/**
	 * Projects world wind vector into Xaero minimap screen space using Xaero's {@code (ps, pc)}
	 * rotation pair and returns the 8-way screen-aligned arrow glyph.
	 * <p>Verified from {@code MinimapElementOverMapRendererHandler.translatePosition}:
	 * {@code screenDx = ps * offX - pc * offZ} (+right), {@code screenDy = pc * offX + ps * offZ} (+down).
	 */
	public static String screenCompassArrow(double windX, double windZ, double ps, double pc) {
		double screenDx = ps * windX - pc * windZ;
		double screenDy = pc * windX + ps * windZ;
		return compassArrow(screenDx, screenDy);
	}

	/**
	 * Returns continuous screen-space clockwise angle in radians (0 = UP, +PI/2 = RIGHT,
	 * PI = DOWN, -PI/2 = LEFT) for a world wind vector projected with Xaero's {@code (ps, pc)} pair.
	 */
	public static double screenWindAngleRad(double windX, double windZ, double ps, double pc) {
		double screenDx = ps * windX - pc * windZ;
		double screenDy = pc * windX + ps * windZ;
		return Math.atan2(screenDx, -screenDy);
	}

	private static int compassIndex(double windX, double windZ) {
		// In Minecraft coordinates: -Z = North, +X = East, +Z = South, -X = West.
		double deg = Math.toDegrees(Math.atan2(windX, -windZ));
		if (deg < 0.0) deg += 360.0;
		return ((int) Math.round(deg / 45.0)) & 7;
	}

	public double angleRad() {
		return angleRad;
	}

	public double unitX() {
		return Math.sin(angleRad);
	}

	public double unitZ() {
		return -Math.cos(angleRad);
	}

	public double windX() {
		return unitX() * currentEffectiveStrength;
	}

	public double windZ() {
		return unitZ() * currentEffectiveStrength;
	}

	public double baseStrength() {
		return baseStrength;
	}

	public double gustStrength() {
		return gustStrength;
	}

	public double effectiveStrength() {
		return currentEffectiveStrength;
	}

	public boolean isOverrideActive() {
		return overrideActive;
	}

	public double overrideStrength() {
		return overrideStrength;
	}

	public double overrideAngleRad() {
		return overrideAngleRad;
	}

	private double nextUnit() {
		long z = (randomState += 0x9E3779B97F4A7C15L);
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		z = z ^ (z >>> 31);
		return ((z >>> 11) * 0x1.0p-53);
	}

	private double nextSignedUnit() {
		return nextUnit() * 2.0 - 1.0;
	}

	private int nextInt(int bound) {
		return (int) (nextUnit() * bound);
	}

	private static double wrapAngle(double rad) {
		double twoPi = Math.PI * 2.0;
		double r = rad % twoPi;
		return r < 0.0 ? r + twoPi : r;
	}

	public static double clamp(double v, double min, double max) {
		return Math.max(min, Math.min(max, v));
	}
}
