package dev.suneater.windseasons;

import dev.suneater.windseasons.command.WindSeasonCommands;
import dev.suneater.windseasons.config.WindSeasonsConfig;
import dev.suneater.windseasons.network.WindSeasonSyncPayload;
import dev.suneater.windseasons.registry.ModBlocks;
import dev.suneater.windseasons.registry.ModParticles;
import dev.suneater.windseasons.world.WindSeasonManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main Fabric entrypoint for Wind & Seasons.
 */
public final class WindSeasonsMod implements ModInitializer {
	public static final String MOD_ID = "windseasons";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		WindSeasonsConfig.load();
		ModBlocks.register();
		ModParticles.register();
		PayloadTypeRegistry.clientboundPlay().register(
			WindSeasonSyncPayload.TYPE,
			WindSeasonSyncPayload.STREAM_CODEC
		);

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			WindSeasonCommands.register(dispatcher)
		);

		ServerLifecycleEvents.SERVER_STARTED.register(server ->
			WindSeasonManager.get().onServerStarted(server)
		);
		ServerLifecycleEvents.SERVER_STOPPING.register(server ->
			WindSeasonManager.get().onServerStopping()
		);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
			WindSeasonManager.get().onPlayerJoin(handler.getPlayer(), server)
		);
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (Level.OVERWORLD.equals(level.dimension())) {
				WindSeasonManager.get().tickOverworld(level);
			}
		});

		LOGGER.info("Wind & Seasons initialized (daysPerSeason={})", WindSeasonsConfig.get().daysPerSeason);
	}
}
