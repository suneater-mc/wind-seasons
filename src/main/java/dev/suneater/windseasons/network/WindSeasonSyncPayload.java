package dev.suneater.windseasons.network;

import dev.suneater.windseasons.WindSeasonsMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Lightweight Server->Client snapshot of current Overworld wind and season state.
 */
public record WindSeasonSyncPayload(
	float windX,
	float windZ,
	float windStrength,
	float gustStrength,
	int seasonOrdinal,
	int dayInSeason,
	int daysPerSeason,
	float seasonProgress,
	boolean winterSnowActive,
	boolean forceTintRefresh
) implements CustomPacketPayload {

	public static final CustomPacketPayload.Type<WindSeasonSyncPayload> TYPE =
		new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(WindSeasonsMod.MOD_ID, "wind_season_sync"));

	public static final StreamCodec<RegistryFriendlyByteBuf, WindSeasonSyncPayload> STREAM_CODEC =
		CustomPacketPayload.codec(WindSeasonSyncPayload::write, WindSeasonSyncPayload::read);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeFloat(windX);
		buf.writeFloat(windZ);
		buf.writeFloat(windStrength);
		buf.writeFloat(gustStrength);
		buf.writeVarInt(seasonOrdinal);
		buf.writeVarInt(dayInSeason);
		buf.writeVarInt(daysPerSeason);
		buf.writeFloat(seasonProgress);
		buf.writeBoolean(winterSnowActive);
		buf.writeBoolean(forceTintRefresh);
	}

	private static WindSeasonSyncPayload read(RegistryFriendlyByteBuf buf) {
		return new WindSeasonSyncPayload(
			buf.readFloat(),
			buf.readFloat(),
			buf.readFloat(),
			buf.readFloat(),
			buf.readVarInt(),
			buf.readVarInt(),
			buf.readVarInt(),
			buf.readFloat(),
			buf.readBoolean(),
			buf.readBoolean()
		);
	}
}
