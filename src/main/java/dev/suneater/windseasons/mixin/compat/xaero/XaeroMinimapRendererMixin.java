package dev.suneater.windseasons.mixin.compat.xaero;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.suneater.windseasons.compat.xaero.XaeroCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.common.minimap.render.MinimapRenderer;
import xaero.common.settings.ModSettings;
import xaero.lib.client.config.ClientConfigManager;
import xaero.lib.client.graphics.XaeroBufferProvider;

/**
 * Renders the rotating circular Mini Wind Dial badge in the corner of Xaero's minimap frame.
 */
@Mixin(value = MinimapRenderer.class, remap = false)
public abstract class XaeroMinimapRendererMixin {
	@Inject(method = "renderCompass", at = @At("TAIL"))
	private void windseasons$renderWindDial(
		PoseStack poseStack,
		ModSettings settings,
		ClientConfigManager configManager,
		XaeroBufferProvider bufferProvider,
		int halfW,
		int halfH,
		int halfFrame,
		double ps,
		double pc,
		boolean circle,
		float minimapScale,
		CallbackInfo ci
	) {
		XaeroCompat.renderWindDial(poseStack, halfW, halfH, ps, pc, circle, minimapScale, bufferProvider);
	}
}
