package dev.suneater.windseasons.season;

/**
 * Thread-safe lightweight snapshot of Overworld season state used by world/biome mixins and APIs.
 */
public final class SeasonRuntime {
	private static volatile Season.SeasonState currentState =
		new Season.SeasonState(Season.SPRING, 1, 7, 0.0f, Season.SUMMER, false);
	private static volatile boolean winterSnowActive = false;

	private SeasonRuntime() {}

	public static void update(Season.SeasonState state, boolean snowActive) {
		currentState = state;
		winterSnowActive = snowActive;
	}

	public static Season.SeasonState get() {
		return currentState;
	}

	public static boolean isWinterSnowActive() {
		return winterSnowActive;
	}
}
