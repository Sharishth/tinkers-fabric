package slimeknights.mantle.mixin.client;

import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.object.skull.SkullModelBase;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.world.level.block.SkullBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.mantle.client.render.SkullModels;

/**
 * Creates models for skull types registered in Mantle's SkullModels.
 * WHY: vanilla's createModel only switches over its own skull types; it serves the block renderer and the head item renderer.
 */
@Mixin(SkullBlockRenderer.class)
abstract class SkullBlockRendererMixin {
  /** Answers for modded skull types before vanilla's switch */
  @Inject(method = "createModel", at = @At("HEAD"), cancellable = true)
  private static void mantle$createModel(EntityModelSet models, SkullBlock.Type type, CallbackInfoReturnable<SkullModelBase> callback) {
    SkullModelBase model = SkullModels.create(models, type);
    if (model != null) {
      callback.setReturnValue(model);
    }
  }
}
