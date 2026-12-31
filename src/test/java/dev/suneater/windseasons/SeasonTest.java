package dev.suneater.windseasons;

import dev.suneater.windseasons.season.Season;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SeasonTest {
	@Test
	void seasonCyclesProperlyAcrossFullYear() {
		int dps = 7;
		assertEquals(Season.SPRING, Season.compute(0, dps, 0, null).season());
		assertEquals(1, Season.compute(0, dps, 0, null).dayInSeason());
		assertEquals(Season.SUMMER, Season.compute(7, dps, 0, null).season());
		assertEquals(Season.AUTUMN, Season.compute(14, dps, 0, null).season());
		assertEquals(Season.WINTER, Season.compute(21, dps, 0, null).season());
		assertEquals(Season.SPRING, Season.compute(28, dps, 0, null).season());

		Season.SeasonState midAutumn = Season.compute(17, dps, 0, null);
		assertEquals(Season.AUTUMN, midAutumn.season());
		assertEquals(4, midAutumn.dayInSeason());
		assertEquals(Season.WINTER, midAutumn.nextSeason());
		assertFalse(midAutumn.locked());
	}

	@Test
	void dayOffsetAndLockOverrideProgression() {
		Season.SeasonState shifted = Season.compute(0, 7, 14, null);
		assertEquals(Season.AUTUMN, shifted.season());

		Season.SeasonState locked = Season.compute(100, 7, 0, Season.WINTER);
		assertEquals(Season.WINTER, locked.season());
		assertTrue(locked.locked());
		assertTrue(locked.season().isWinterSnowSeason());
	}

	@Test
	void colorBlendingStaysValidAndTransitionsSmoothly() {
		int vanillaGrass = 0x79C05A;
		int autumnEarly = Season.AUTUMN.blendColor(vanillaGrass, true, 0.1f, Season.WINTER);
		int autumnLate = Season.AUTUMN.blendColor(vanillaGrass, true, 0.99f, Season.WINTER);

		assertNotEquals(vanillaGrass, autumnEarly);
		assertNotEquals(autumnEarly, autumnLate);
		assertEquals(0, autumnLate >>> 24);
	}

	@Test
	void scaledColorBlendingCoversAridAndTemperateIntensitiesCleanly() {
		int vanillaGrass = 0xBFB755;
		int unchanged = Season.AUTUMN.blendColor(vanillaGrass, false, 0.5f, Season.WINTER, 0.0f);
		int arid = Season.AUTUMN.blendColor(vanillaGrass, false, 0.5f, Season.WINTER, 0.55f);
		int temperate = Season.AUTUMN.blendColor(vanillaGrass, false, 0.5f, Season.WINTER, 1.0f);

		assertEquals(vanillaGrass, unchanged);
		assertNotEquals(vanillaGrass, arid);
		assertNotEquals(arid, temperate);
		assertEquals(0, arid >>> 24);
	}

	@Test
	void cropMultipliersProtectShelteredGreenhousesInWinter() {
		assertTrue(Season.SPRING.cropGrowthMultiplier(false) > 1.0f);
		assertEquals(1.0f, Season.SUMMER.cropGrowthMultiplier(false), 1.0e-5f);
		assertTrue(Season.WINTER.cropGrowthMultiplier(false) < 0.7f);
		assertTrue(Season.WINTER.cropGrowthMultiplier(true) > Season.WINTER.cropGrowthMultiplier(false));
	}

	@Test
	void precomputedTintParamsMatchBlendColorBitForBit() {
		int[] bases = {0x79C05A, 0xBFB755, 0x48B518, 0x8EB971};
		float[] progresses = {0.0f, 0.5f, 0.85f, 0.99f};
		float[] scales = {1.0f, 0.80f, 0.55f};

		for (Season s : Season.values()) {
			Season next = s.next();
			for (float progress : progresses) {
				Season.TintParams params = s.computeTintParams(progress, next);
				for (float scale : scales) {
					for (int base : bases) {
						int expectedGrass = s.blendColor(base, false, progress, next, scale);
						int actualGrass = Season.lerpRgb(base, params.grassTargetRgb(), params.grassWeight() * scale);
						assertEquals(expectedGrass, actualGrass, "Grass mismatch for " + s + " p=" + progress);

						int expectedFoliage = s.blendColor(base, true, progress, next, scale);
						int actualFoliage = Season.lerpRgb(base, params.foliageTargetRgb(), params.foliageWeight() * scale);
						assertEquals(expectedFoliage, actualFoliage, "Foliage mismatch for " + s + " p=" + progress);
					}
				}
			}
		}
	}
}
