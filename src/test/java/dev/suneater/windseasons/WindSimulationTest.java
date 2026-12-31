package dev.suneater.windseasons;

import dev.suneater.windseasons.season.Season;
import dev.suneater.windseasons.wind.WindSimulation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WindSimulationTest {
	@Test
	void stormWeatherRaisesWindAboveCalmWeather() {
		WindSimulation calm = new WindSimulation();
		WindSimulation storm = new WindSimulation();
		for (long t = 0; t < 250; t++) {
			calm.tick(t, 0.0f, 0.0f, Season.SUMMER, 1.0);
			storm.tick(t, 1.0f, 1.0f, Season.WINTER, 1.0);
		}
		assertTrue(storm.effectiveStrength() > calm.effectiveStrength() + 0.35,
			"storm=" + storm.effectiveStrength() + " calm=" + calm.effectiveStrength());
		assertTrue(storm.effectiveStrength() <= 1.5);
		assertTrue(calm.effectiveStrength() >= 0.0);
	}

	@Test
	void localWindScalesWithAltitudeAndShelter() {
		double[] openLow = new double[3];
		double[] openHigh = new double[3];
		double[] indoors = new double[3];

		WindSimulation.computeLocalWind(1.0, 0.0, 0.8, 63.0, 63, 1.0, openLow);
		WindSimulation.computeLocalWind(1.0, 0.0, 0.8, 180.0, 63, 1.0, openHigh);
		WindSimulation.computeLocalWind(1.0, 0.0, 0.8, 63.0, 63, 0.0, indoors);

		assertTrue(openHigh[2] > openLow[2], "high altitude wind must exceed sea level wind");
		assertEquals(0.0, indoors[2], 1.0e-9);
		assertEquals(0.0, indoors[0], 1.0e-9);
	}

	@Test
	void overrideAndAutoToggleBehavesCleanly() {
		WindSimulation sim = new WindSimulation();
		sim.setOverride(1.1, 90.0);
		sim.tick(100L, 0.0f, 0.0f, Season.SPRING, 1.0);

		assertTrue(sim.isOverrideActive());
		assertEquals(1.1, sim.effectiveStrength(), 1.0e-6);
		assertEquals("E", WindSimulation.compassLabel(sim.unitX(), sim.unitZ()));
		assertTrue(WindSimulation.toRedstonePower(sim.effectiveStrength()) >= 12);

		sim.setAuto();
		assertFalse(sim.isOverrideActive());
		assertEquals(0, WindSimulation.toRedstonePower(0.0));
		assertEquals(15, WindSimulation.toRedstonePower(1.5));
	}

	@Test
	void compassAndGustWorkWithinBounds() {
		assertEquals("N", WindSimulation.compassLabel(0.0, -1.0));
		assertEquals("S", WindSimulation.compassLabel(0.0, 1.0));
		assertEquals("W", WindSimulation.compassLabel(-1.0, 0.0));
		assertEquals("NE", WindSimulation.compassLabel(1.0, -1.0));

		WindSimulation sim = new WindSimulation();
		double before = sim.gustStrength();
		sim.triggerGust(0.75);
		for (long t = 0; t < 20; t++) {
			sim.tick(t, 0.0f, 0.0f, Season.AUTUMN, 1.0);
		}
		assertTrue(sim.gustStrength() > before + 0.15);
		assertTrue(sim.gustStrength() <= 1.0);
	}

	@Test
	void screenCompassArrowRotatesWithMinimap() {
		// North-locked minimap (ps=1, pc=0): screen directions match world compass.
		assertEquals("↑", WindSimulation.screenCompassArrow(0.0, -1.0, 1.0, 0.0));
		assertEquals("→", WindSimulation.screenCompassArrow(1.0, 0.0, 1.0, 0.0));
		assertEquals("↓", WindSimulation.screenCompassArrow(0.0, 1.0, 1.0, 0.0));
		assertEquals("←", WindSimulation.screenCompassArrow(-1.0, 0.0, 1.0, 0.0));

		// East-up minimap (ps=0, pc=-1): East points UP on screen, North points LEFT.
		assertEquals("↑", WindSimulation.screenCompassArrow(1.0, 0.0, 0.0, -1.0));
		assertEquals("←", WindSimulation.screenCompassArrow(0.0, -1.0, 0.0, -1.0));

		// South-up minimap (ps=-1, pc=0): South points UP on screen, East points LEFT.
		assertEquals("↑", WindSimulation.screenCompassArrow(0.0, 1.0, -1.0, 0.0));
		assertEquals("←", WindSimulation.screenCompassArrow(1.0, 0.0, -1.0, 0.0));
	}

	@Test
	void screenWindAngleRadMatchesContinuousRotation() {
		// North-locked (ps=1, pc=0)
		assertEquals(0.0, WindSimulation.screenWindAngleRad(0.0, -1.0, 1.0, 0.0), 1.0e-6);
		assertEquals(Math.PI / 2.0, WindSimulation.screenWindAngleRad(1.0, 0.0, 1.0, 0.0), 1.0e-6);
		assertEquals(-Math.PI / 2.0, WindSimulation.screenWindAngleRad(-1.0, 0.0, 1.0, 0.0), 1.0e-6);
		assertEquals(Math.PI / 4.0, WindSimulation.screenWindAngleRad(1.0, -1.0, 1.0, 0.0), 1.0e-6);

		// East-up 90 deg rotation (ps=0, pc=-1)
		assertEquals(0.0, WindSimulation.screenWindAngleRad(1.0, 0.0, 0.0, -1.0), 1.0e-6);
		assertEquals(Math.PI / 2.0, WindSimulation.screenWindAngleRad(0.0, 1.0, 0.0, -1.0), 1.0e-6);
		assertEquals(-Math.PI / 2.0, WindSimulation.screenWindAngleRad(0.0, -1.0, 0.0, -1.0), 1.0e-6);

		// Arbitrary 30 deg rotation (ps=cos(30), pc=-sin(30)): North shifts by -30 deg
		double rad30 = Math.toRadians(30.0);
		assertEquals(-rad30, WindSimulation.screenWindAngleRad(0.0, -1.0, Math.cos(rad30), -Math.sin(rad30)), 1.0e-6);
	}
}
