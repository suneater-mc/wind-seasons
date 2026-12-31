package dev.suneater.windseasons.client;

import dev.suneater.windseasons.WindSeasonsMod;
import dev.suneater.windseasons.api.WindApi;
import dev.suneater.windseasons.client.particle.WindStreakParticle;
import dev.suneater.windseasons.network.WindSeasonSyncPayload;
import dev.suneater.windseasons.registry.ModParticles;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;

/**
 * Client entrypoint for Wind & Seasons: payload handling, smooth wind state, particles, and HUD.
 */
public final class WindSeasonsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		WindApi.setClientSampler(ClientWindSeasonState::sampleGlobal);

		ParticleProviderRegistry.getInstance().register(
			ModParticles.WIND_STREAK,
			WindStreakParticle.Provider::new
		);

		ClientPlayNetworking.registerGlobalReceiver(
			WindSeasonSyncPayload.TYPE,
			(payload, context) -> context.client().execute(() ->
				ClientWindSeasonState.onPayload(payload, context.client())
			)
		);

		ClientTickEvents.END_CLIENT_TICK.register(ClientWindSeasonState::tick);
		ClientTickEvents.END_LEVEL_TICK.register(WindParticleSpawner::tick);

		HudElementRegistry.attachElementAfter(
			VanillaHudElements.MISC_OVERLAYS,
			Identifier.fromNamespaceAndPath(WindSeasonsMod.MOD_ID, "hud"),
			WindSeasonHud::render
		);
	}
}
