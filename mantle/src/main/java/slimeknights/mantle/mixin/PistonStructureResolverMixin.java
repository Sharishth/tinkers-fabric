package slimeknights.mantle.mixin;

import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.mantle.block.IStickyBlock;

/**
 * Lets {@link IStickyBlock} blocks decide how pistons drag them.
 * WHY: vanilla's two checks are private static and only know slime and honey; Fabric has no hook for them.
 * Vanilla blocks next to vanilla blocks keep vanilla's answer, because the helpers return null for them.
 */
@Mixin(PistonStructureResolver.class)
abstract class PistonStructureResolverMixin {
  /** Answers for sticky blocks before vanilla's slime and honey check */
  @Inject(method = "isSticky", at = @At("HEAD"), cancellable = true)
  private static void mantle$isSticky(BlockState state, CallbackInfoReturnable<Boolean> callback) {
    Boolean sticky = IStickyBlock.isSticky(state);
    if (sticky != null) {
      callback.setReturnValue(sticky);
    }
  }

  /** Answers for pairs that include a sticky block before vanilla's slime and honey rule */
  @Inject(method = "canStickToEachOther", at = @At("HEAD"), cancellable = true)
  private static void mantle$canStickToEachOther(BlockState first, BlockState second, CallbackInfoReturnable<Boolean> callback) {
    Boolean stick = IStickyBlock.canStickToEachOther(first, second);
    if (stick != null) {
      callback.setReturnValue(stick);
    }
  }
}
