package dev.suneater.windseasons.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Lightweight JSON configuration persisted at {@code config/windseasons.json}.
 */
public final class WindSeasonsConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static volatile WindSeasonsConfig instance = new WindSeasonsConfig();

	public int daysPerSeason = 7;
	public boolean enableWindPhysics = true;
	public boolean enableArrowWind = true;
	public boolean enableBoatWind = true;
	public boolean enableStormEntityPush = true;
	public boolean enableSeasonSnow = true;
	public boolean enableSpringThaw = true;
	public boolean enableCropModifiers = true;
	public boolean enableSeasonColors = true;
	public boolean enableAmbientParticles = true;
	public boolean enableHud = true;
	public boolean autoHideHudWithXaero = true;
	public boolean enableXaeroWindCompass = true;
	public boolean enableXaeroMinimapColors = true;
	public double windStrengthMultiplier = 1.0;
	public int hudX = 8;
	public int hudY = 8;

	public static WindSeasonsConfig get() {
		return instance;
	}

	public static void load() {
		Path path = configPath();
		WindSeasonsConfig loaded = null;
		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path)) {
				loaded = GSON.fromJson(reader, WindSeasonsConfig.class);
			} catch (Exception ignored) {
			}
		}
		if (loaded == null) {
			loaded = new WindSeasonsConfig();
		}
		loaded.sanitize();
		instance = loaded;
		save();
	}

	public static void save() {
		Path path = configPath();
		try {
			Files.createDirectories(path.getParent());
			try (Writer writer = Files.newBufferedWriter(path)) {
				GSON.toJson(instance, writer);
			}
		} catch (IOException ignored) {
		}
	}

	public void sanitize() {
		if (daysPerSeason < 1) {
			daysPerSeason = 1;
		} else if (daysPerSeason > 365) {
			daysPerSeason = 365;
		}
		if (!Double.isFinite(windStrengthMultiplier)) {
			windStrengthMultiplier = 1.0;
		} else {
			windStrengthMultiplier = Math.max(0.0, Math.min(3.0, windStrengthMultiplier));
		}
		hudX = Math.max(2, hudX);
		hudY = Math.max(2, hudY);
	}

	private static Path configPath() {
		return FabricLoader.getInstance().getConfigDir().resolve("windseasons.json");
	}
}
