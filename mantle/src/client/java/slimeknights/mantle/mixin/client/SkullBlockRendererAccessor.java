package slimeknights.mantle.mixin.client;

import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.SkullBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/**
 * Exposes vanilla's skull skin map so Mantle's SkullModels can add modded skull types.
 * WHY: the map is private static in 26.3; upstream reached it through Forge's access transformer.
 */
@Mixin(SkullBlockRenderer.class)
public interface SkullBlockRendererAccessor {
  /** Gets vanilla's mutable map of skull type to skin texture */
  @Accessor("SKIN_BY_TYPE")
  static Map<SkullBlock.Type, Identifier> mantle$getSkinByType() {
    throw new AssertionError("mixin accessor not applied");
  }
}
