package dev.suneater.windseasons.mixin;

import dev.suneater.windseasons.config.WindSeasonsConfig;
import dev.suneater.windseasons.season.SeasonRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Applies mild seasonal crop growth modifiers, softening Winter slowdown inside greenhouses/sheltered farms.
 */
@Mixin(CropBlock.class)
public abstract class CropBlockMixin {
	@Inject(method = "getGrowthSpeed", at = @At("RETURN"), cancellable = true)
	private static void windseasons$applySeasonalCropSpeed(
		Block block,
		BlockGetter blockGetter,
		BlockPos pos,
		CallbackInfoReturnable<Float> cir
	) {
		if (!WindSeasonsConfig.get().enableCropModifiers) {
			return;
		}
		if (blockGetter instanceof Level level && Level.OVERWORLD.equals(level.dimension())) {
			int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
			boolean sheltered = pos.getY() < surfaceY - 1;
			float mult = SeasonRuntime.get().season().cropGrowthMultiplier(sheltered);
			cir.setReturnValue(Math.max(0.25f, cir.getReturnValueF() * mult));
		}
	}
}
