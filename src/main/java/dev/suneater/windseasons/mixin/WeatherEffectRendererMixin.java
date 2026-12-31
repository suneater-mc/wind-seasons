package dev.suneater.windseasons.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.suneater.windseasons.client.ClientWindSeasonState;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Slants rain and snow curtains diagonally downwind during weather rendering
 * using precomputed per-tick shear vectors.
 */
@Mixin(WeatherEffectRenderer.class)
public abstract class WeatherEffectRendererMixin {
	@Redirect(
		method = "prepareInstances",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;addVertex(FFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;"
		)
	)
	private VertexConsumer windseasons$slantWeatherQuad(VertexConsumer consumer, float x, float y, float z) {
		float shearX = ClientWindSeasonState.weatherShearX();
		float shearZ = ClientWindSeasonState.weatherShearZ();
		if (shearX == 0.0f && shearZ == 0.0f) {
			return consumer.addVertex(x, y, z);
		}
		return consumer.addVertex(x - y * shearX, y, z - y * shearZ);
	}
}
