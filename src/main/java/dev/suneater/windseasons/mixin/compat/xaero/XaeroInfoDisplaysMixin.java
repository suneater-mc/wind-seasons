package dev.suneater.windseasons.mixin.compat.xaero;

import dev.suneater.windseasons.compat.xaero.XaeroCompat;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.hud.minimap.info.InfoDisplayIO;
import xaero.hud.minimap.info.InfoDisplayManager;
import xaero.hud.minimap.info.InfoDisplays;

/**
 * Registers Wind & Seasons native entries into Xaero's InfoDisplayManager before config load applies order.
 */
@Mixin(value = InfoDisplays.class, remap = false)
public abstract class XaeroInfoDisplaysMixin {
	@Shadow
	@Final
	private InfoDisplayManager manager;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void windseasons$registerInfoDisplays(InfoDisplayIO io, CallbackInfo ci) {
		XaeroCompat.registerInfoDisplays(this.manager);
	}
}
