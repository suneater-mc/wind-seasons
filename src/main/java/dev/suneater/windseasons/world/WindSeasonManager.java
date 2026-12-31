package dev.suneater.windseasons.world;

import dev.suneater.windseasons.api.WindApi;
import dev.suneater.windseasons.config.WindSeasonsConfig;
import dev.suneater.windseasons.network.WindSeasonSyncPayload;
import dev.suneater.windseasons.season.Season;
import dev.suneater.windseasons.season.SeasonRuntime;
import dev.suneater.windseasons.wind.WindSimulation;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Coordinates Overworld wind physics, season progression, storm pushes, spring thaw, and client syncing.
 */
public final class WindSeasonManager {
	private static final WindSeasonManager INSTANCE = new WindSeasonManager();

	private final WindSimulation wind = new WindSimulation();
	private final double[] tmpWind = new double[3];
	private final BlockPos.MutableBlockPos thawPos = new BlockPos.MutableBlockPos();
	private final BlockPos.MutableBlockPos thawAbovePos = new BlockPos.MutableBlockPos();

	private ServerLevel overworldRef;
	private WindSeasonSavedData cachedData;
	private long cachedWorldDay = Long.MIN_VALUE;
	private int cachedDaysPerSeason = -1;
	private boolean cachedEnableSnow = false;
	private long tickCounter = 0;
	private Season lastSeason = Season.SPRING;
	private boolean loadedFromDisk = false;

	private WindSeasonManager() {}

	public static WindSeasonManager get() {
		return INSTANCE;
	}

	public void onServerStarted(MinecraftServer server) {
		overworldRef = server.overworld();
		cachedData = null;
		cachedWorldDay = Long.MIN_VALUE;
		cachedDaysPerSeason = -1;
		loadedFromDisk = false;
		tickCounter = 0;
		ensureLoaded(overworldRef);
		refreshSeasonRuntime(overworldRef, true);
	}

	public void onServerStopping() {
		if (overworldRef != null && loadedFromDisk) {
			WindSeasonSavedData data = getOrLoadData(overworldRef);
			saveWindToData(data);
		}
		overworldRef = null;
		cachedData = null;
		cachedWorldDay = Long.MIN_VALUE;
		loadedFromDisk = false;
	}

	public void onPlayerJoin(ServerPlayer player, MinecraftServer server) {
		ServerLevel overworld = server.overworld();
		ensureLoaded(overworld);
		refreshSeasonRuntime(overworld, true);
		ServerPlayNetworking.send(player, createPayload(true));
	}

	public void tickOverworld(ServerLevel level) {
		if (!Level.OVERWORLD.equals(level.dimension())) {
			return;
		}
		overworldRef = level;
		ensureLoaded(level);

		tickCounter++;
		WindSeasonsConfig cfg = WindSeasonsConfig.get();
		Season.SeasonState seasonState = refreshSeasonRuntime(level, false);

		float rain = level.getRainLevel(1.0f);
		float thunder = level.getThunderLevel(1.0f);
		wind.tick(level.getLevelData().getGameTime(), rain, thunder, seasonState.season(), cfg.windStrengthMultiplier);

		if (tickCounter % 200 == 0) {
			WindSeasonSavedData data = getOrLoadData(level);
			saveWindToData(data);
		}

		if (cfg.enableWindPhysics && cfg.enableStormEntityPush) {
			tickStormEntityPush(level);
		}

		if (cfg.enableSpringThaw && !SeasonRuntime.isWinterSnowActive() && tickCounter % 20 == 0) {
			tickSpringThaw(level, seasonState.season());
		}

		boolean seasonChanged = seasonState.season() != lastSeason;
		if (seasonChanged || tickCounter % 40 == 0) {
			lastSeason = seasonState.season();
			syncAllPlayers(level.getServer(), seasonChanged);
		}
	}

	private void tickStormEntityPush(ServerLevel level) {
		double globalStrength = wind.effectiveStrength();
		if (globalStrength < 0.35) {
			return;
		}

		boolean scanItemsThisTick = (tickCounter % 3) == 0;
		List<ServerPlayer> players = level.players();
		for (ServerPlayer player : players) {
			if (globalStrength >= 0.62
				&& !player.isCreative()
				&& !player.isSpectator()
				&& !player.getAbilities().flying
				&& !player.isShiftKeyDown()
				&& !player.isInWater()
				&& !player.isPassenger()
			) {
				if (WindApi.sampleWind(level, player.getX(), player.getY() + 1.0, player.getZ(), tmpWind)
					&& tmpWind[2] >= 0.58
				) {
					double excess = (tmpWind[2] - 0.52) * 0.030;
					double invLen = 1.0 / tmpWind[2];
					double px = tmpWind[0] * invLen * excess;
					double pz = tmpWind[1] * invLen * excess;
					player.push(px, 0.0, pz);
					player.connection.send(new ClientboundSetEntityMotionPacket(player));
				}
			}

			if (!scanItemsThisTick) {
				continue;
			}

			// Loose dropped items blow across open ground and tumble in strong storms (scanned every 3 ticks)
			AABB box = player.getBoundingBox().inflate(24.0, 12.0, 24.0);
			List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, box);
			for (ItemEntity item : items) {
				if (item.isInWater()) continue;
				if (WindApi.sampleWind(level, item.getX(), item.getY() + 0.2, item.getZ(), tmpWind)
					&& tmpWind[2] >= 0.35
				) {
					double force = (tmpWind[2] - 0.28) * 0.044 * 2.6;
					double lift = (tmpWind[2] > 0.95 ? 0.008 * tmpWind[2] : 0.002) * 2.2;
					double invLen = 1.0 / tmpWind[2];
					item.addDeltaMovement(
						tmpWind[0] * invLen * force,
						lift,
						tmpWind[1] * invLen * force
					);
					item.needsSync = true;
				}
			}
		}
	}

	private void tickSpringThaw(ServerLevel level, Season season) {
		int samplesPerPlayer = season == Season.SPRING ? 12 : 16;
		RandomSource rand = level.getRandom();
		int seaLevel = level.getSeaLevel();
		for (ServerPlayer player : level.players()) {
			int px = player.getBlockX();
			int pz = player.getBlockZ();
			for (int i = 0; i < samplesPerPlayer; i++) {
				int x = px + rand.nextIntBetweenInclusive(-32, 32);
				int z = pz + rand.nextIntBetweenInclusive(-32, 32);
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
				if (y < level.getMinY() || y >= level.getMaxY()) continue;

				thawPos.set(x, y, z);
				BlockState state = level.getBlockState(thawPos);
				if (!state.is(Blocks.SNOW)) {
					thawAbovePos.set(x, y + 1, z);
					BlockState aboveState = level.getBlockState(thawAbovePos);
					if (aboveState.is(Blocks.SNOW)) {
						y = y + 1;
						thawPos.set(x, y, z);
						state = aboveState;
					}
				}

				if (state.is(Blocks.SNOW) && level.getBiome(thawPos).value().warmEnoughToRain(thawPos, seaLevel)) {
					int layers = state.getValue(SnowLayerBlock.LAYERS);
					BlockPos target = thawPos.immutable();
					if (layers <= 1) {
						level.removeBlock(target, false);
					} else {
						level.setBlock(target, state.setValue(SnowLayerBlock.LAYERS, layers - 1), 3);
					}
				} else if (state.is(Blocks.ICE)) {
					thawAbovePos.set(x, y + 1, z);
					if (level.getBlockState(thawAbovePos).isAir()
						&& rand.nextInt(3) == 0
						&& level.getBiome(thawPos).value().warmEnoughToRain(thawPos, seaLevel)
					) {
						level.setBlock(thawPos.immutable(), Blocks.WATER.defaultBlockState(), 3);
					}
				}
			}
		}
	}

	private WindSeasonSavedData getOrLoadData(ServerLevel level) {
		if (cachedData == null || level != overworldRef) {
			cachedData = level.getDataStorage().computeIfAbsent(WindSeasonSavedData.TYPE);
		}
		return cachedData;
	}

	private void ensureLoaded(ServerLevel level) {
		if (loadedFromDisk || level == null) {
			return;
		}
		WindSeasonSavedData data = getOrLoadData(level);
		wind.restore(
			data.getWindAngleRad(),
			data.getWindBaseStrength(),
			data.isOverrideWind(),
			data.getOverrideStrength(),
			data.getOverrideAngleRad()
		);
		loadedFromDisk = true;
	}

	private void saveWindToData(WindSeasonSavedData data) {
		data.updateWindState(
			wind.angleRad(),
			wind.baseStrength(),
			wind.isOverrideActive(),
			wind.overrideStrength(),
			wind.overrideAngleRad()
		);
	}

	public Season.SeasonState refreshSeasonRuntime(ServerLevel level) {
		return refreshSeasonRuntime(level, true);
	}

	private Season.SeasonState refreshSeasonRuntime(ServerLevel level, boolean force) {
		WindSeasonsConfig cfg = WindSeasonsConfig.get();
		long worldDay = Math.floorDiv(level.getOverworldClockTime(), 24000L);
		if (!force
			&& worldDay == cachedWorldDay
			&& cfg.daysPerSeason == cachedDaysPerSeason
			&& cfg.enableSeasonSnow == cachedEnableSnow
		) {
			return SeasonRuntime.get();
		}
		WindSeasonSavedData data = getOrLoadData(level);
		Season.SeasonState state = Season.compute(worldDay, cfg.daysPerSeason, data.getDayOffset(), data.getLockedSeason());
		boolean snowActive = cfg.enableSeasonSnow && state.season().isWinterSnowSeason();
		SeasonRuntime.update(state, snowActive);
		cachedWorldDay = worldDay;
		cachedDaysPerSeason = cfg.daysPerSeason;
		cachedEnableSnow = cfg.enableSeasonSnow;
		return state;
	}

	public void setSeason(ServerLevel overworld, Season targetSeason) {
		WindSeasonsConfig cfg = WindSeasonsConfig.get();
		WindSeasonSavedData data = getOrLoadData(overworld);
		int safeDays = Math.max(1, cfg.daysPerSeason);
		long worldDay = Math.floorDiv(overworld.getOverworldClockTime(), 24000L);
		int cycle = safeDays * Season.values().length;
		int desiredMod = targetSeason.ordinal() * safeDays;
		int currentWorldMod = (int) Math.floorMod(worldDay, cycle);
		int newOffset = Math.floorMod(desiredMod - currentWorldMod, cycle);
		data.setLockedSeason(null);
		data.setDayOffset(newOffset);
		refreshSeasonRuntime(overworld, true);
		syncAllPlayers(overworld.getServer(), true);
	}

	public void setDayInSeason(ServerLevel overworld, int dayOneBased) {
		WindSeasonsConfig cfg = WindSeasonsConfig.get();
		WindSeasonSavedData data = getOrLoadData(overworld);
		int safeDays = Math.max(1, cfg.daysPerSeason);
		int clampedDay = Math.max(1, Math.min(safeDays, dayOneBased));
		Season.SeasonState current = refreshSeasonRuntime(overworld, true);
		long worldDay = Math.floorDiv(overworld.getOverworldClockTime(), 24000L);
		int cycle = safeDays * Season.values().length;
		int desiredMod = current.season().ordinal() * safeDays + (clampedDay - 1);
		int currentWorldMod = (int) Math.floorMod(worldDay, cycle);
		data.setDayOffset(Math.floorMod(desiredMod - currentWorldMod, cycle));
		refreshSeasonRuntime(overworld, true);
		syncAllPlayers(overworld.getServer(), true);
	}

	public void setLockedSeason(ServerLevel overworld, Season seasonOrNull) {
		WindSeasonSavedData data = getOrLoadData(overworld);
		data.setLockedSeason(seasonOrNull);
		refreshSeasonRuntime(overworld, true);
		syncAllPlayers(overworld.getServer(), true);
	}

	public void setWindOverride(ServerLevel overworld, double strength, double angleDeg) {
		WindSeasonSavedData data = getOrLoadData(overworld);
		wind.setOverride(strength, angleDeg);
		saveWindToData(data);
		syncAllPlayers(overworld.getServer(), false);
	}

	public void triggerGust(ServerLevel overworld) {
		wind.triggerGust(0.70);
		syncAllPlayers(overworld.getServer(), false);
	}

	public void setWindAuto(ServerLevel overworld) {
		WindSeasonSavedData data = getOrLoadData(overworld);
		wind.setAuto();
		saveWindToData(data);
		syncAllPlayers(overworld.getServer(), false);
	}

	public void syncAllPlayers(MinecraftServer server, boolean forceTintRefresh) {
		if (server == null) return;
		WindSeasonSyncPayload payload = createPayload(forceTintRefresh);
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	private WindSeasonSyncPayload createPayload(boolean forceTintRefresh) {
		Season.SeasonState state = SeasonRuntime.get();
		return new WindSeasonSyncPayload(
			(float) wind.windX(),
			(float) wind.windZ(),
			(float) wind.effectiveStrength(),
			(float) wind.gustStrength(),
			state.season().ordinal(),
			state.dayInSeason(),
			state.daysPerSeason(),
			state.progress(),
			SeasonRuntime.isWinterSnowActive(),
			forceTintRefresh
		);
	}

	public WindSimulation windSimulation() {
		return wind;
	}

	public double getWindStrength() {
		return wind.effectiveStrength();
	}

	public double getUnitX() {
		return wind.unitX();
	}

	public double getUnitZ() {
		return wind.unitZ();
	}
}
