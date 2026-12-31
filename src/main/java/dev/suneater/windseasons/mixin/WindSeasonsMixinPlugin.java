package dev.suneater.windseasons.mixin;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Conditionally enables optional mod-compatibility mixins (such as Xaero's Minimap)
 * only when the corresponding target mod is loaded at runtime.
 */
public final class WindSeasonsMixinPlugin implements IMixinConfigPlugin {
	private boolean xaeroLoaded;

	@Override
	public void onLoad(String mixinPackage) {
		this.xaeroLoaded = FabricLoader.getInstance().isModLoaded("xaerominimap");
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		if (mixinClassName.contains(".compat.xaero.")) {
			return this.xaeroLoaded;
		}
		return true;
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
	}

	@Override
	public List<String> getMixins() {
		return null;
	}

	@Override
	public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}

	@Override
	public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}
}
