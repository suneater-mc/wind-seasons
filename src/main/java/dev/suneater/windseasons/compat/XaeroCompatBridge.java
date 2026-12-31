package dev.suneater.windseasons.compat;

import dev.suneater.windseasons.compat.xaero.XaeroCompat;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Safe bridge to optional Xaero's Minimap integration.
 * Contains no direct {@code xaero.*} imports so standalone clients never trigger classloading when Xaero is absent.
 */
public final class XaeroCompatBridge {
	private static final boolean XAERO_LOADED = FabricLoader.getInstance().isModLoaded("xaerominimap");

	private XaeroCompatBridge() {}

	public static boolean isXaeroLoaded() {
		return XAERO_LOADED;
	}

	public static boolean isXaeroMinimapActive() {
		if (!XAERO_LOADED) {
			return false;
		}
		try {
			return XaeroCompat.isXaeroMinimapActive();
		} catch (Throwable ignored) {
			return false;
		}
	}

	public static void refreshMinimapColors() {
		if (!XAERO_LOADED) {
			return;
		}
		try {
			XaeroCompat.refreshMinimapColors();
		} catch (Throwable ignored) {
		}
	}
}
