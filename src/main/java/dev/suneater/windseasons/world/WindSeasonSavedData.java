package dev.suneater.windseasons.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.suneater.windseasons.WindSeasonsMod;
import dev.suneater.windseasons.season.Season;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Per-world persistence for season offset, optional season lock, and wind state.
 */
public final class WindSeasonSavedData extends SavedData {
	public static final Codec<WindSeasonSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.INT.optionalFieldOf("day_offset", 0).forGetter(WindSeasonSavedData::getDayOffset),
		Codec.STRING.optionalFieldOf("locked_season", "").forGetter(WindSeasonSavedData::getLockedSeasonName),
		Codec.DOUBLE.optionalFieldOf("wind_angle_rad", Math.toRadians(60.0)).forGetter(WindSeasonSavedData::getWindAngleRad),
		Codec.DOUBLE.optionalFieldOf("wind_base_strength", 0.25).forGetter(WindSeasonSavedData::getWindBaseStrength),
		Codec.BOOL.optionalFieldOf("override_wind", false).forGetter(WindSeasonSavedData::isOverrideWind),
		Codec.DOUBLE.optionalFieldOf("override_strength", 0.5).forGetter(WindSeasonSavedData::getOverrideStrength),
		Codec.DOUBLE.optionalFieldOf("override_angle_rad", 0.0).forGetter(WindSeasonSavedData::getOverrideAngleRad)
	).apply(instance, WindSeasonSavedData::new));

	public static final SavedDataType<WindSeasonSavedData> TYPE = new SavedDataType<>(
		Identifier.fromNamespaceAndPath(WindSeasonsMod.MOD_ID, "wind_seasons"),
		WindSeasonSavedData::new,
		CODEC,
		DataFixTypes.LEVEL
	);

	private int dayOffset;
	private String lockedSeasonName;
	private double windAngleRad;
	private double windBaseStrength;
	private boolean overrideWind;
	private double overrideStrength;
	private double overrideAngleRad;

	public WindSeasonSavedData() {
		this(0, "", Math.toRadians(60.0), 0.25, false, 0.5, 0.0);
	}

	public WindSeasonSavedData(
		int dayOffset,
		String lockedSeasonName,
		double windAngleRad,
		double windBaseStrength,
		boolean overrideWind,
		double overrideStrength,
		double overrideAngleRad
	) {
		this.dayOffset = dayOffset;
		this.lockedSeasonName = lockedSeasonName != null ? lockedSeasonName : "";
		this.windAngleRad = windAngleRad;
		this.windBaseStrength = windBaseStrength;
		this.overrideWind = overrideWind;
		this.overrideStrength = overrideStrength;
		this.overrideAngleRad = overrideAngleRad;
	}

	public int getDayOffset() {
		return dayOffset;
	}

	public void setDayOffset(int dayOffset) {
		this.dayOffset = dayOffset;
		setDirty();
	}

	public String getLockedSeasonName() {
		return lockedSeasonName;
	}

	public Season getLockedSeason() {
		return Season.fromName(lockedSeasonName);
	}

	public void setLockedSeason(Season season) {
		this.lockedSeasonName = season != null ? season.id() : "";
		setDirty();
	}

	public double getWindAngleRad() {
		return windAngleRad;
	}

	public double getWindBaseStrength() {
		return windBaseStrength;
	}

	public boolean isOverrideWind() {
		return overrideWind;
	}

	public double getOverrideStrength() {
		return overrideStrength;
	}

	public double getOverrideAngleRad() {
		return overrideAngleRad;
	}

	public void updateWindState(
		double angleRad,
		double baseStrength,
		boolean overrideWind,
		double overrideStrength,
		double overrideAngleRad
	) {
		this.windAngleRad = angleRad;
		this.windBaseStrength = baseStrength;
		this.overrideWind = overrideWind;
		this.overrideStrength = overrideStrength;
		this.overrideAngleRad = overrideAngleRad;
		setDirty();
	}
}
