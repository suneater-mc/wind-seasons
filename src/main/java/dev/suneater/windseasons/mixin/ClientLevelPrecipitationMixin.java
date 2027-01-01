package dev.suneater.windseasons.mixin;

import dev.suneater.windseasons.season.BiomeClimateHelper;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Applies climate-aware client weather visuals for Savanna, Badlands, Desert,
 * and rivers/beaches running through or bordering them.
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelPrecipitationMixin {
	@Inject(method = "getPrecipitationAt", at = @At("RETURN"), cancellable = true)
	private void windseasons$resolveClientPrecipitation(
		BlockPos pos,
		CallbackInfoReturnable<Biome.Precipitation> cir
	) {
		Biome.Precipitation vanilla = cir.getReturnValue();
		Biome.Precipitation resolved = BiomeClimateHelper.resolveEffectivePrecipitation(
			(ClientLevel) (Object) this,
			pos,
			vanilla
		);
		if (resolved != vanilla) {
			cir.setReturnValue(resolved);
		}
	}
}
