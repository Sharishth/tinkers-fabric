package slimeknights.mantle.client.render;

import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.object.skull.SkullModelBase;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.SkullBlock;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.Nullable;
import slimeknights.mantle.mixin.client.SkullBlockRendererAccessor;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Model and skin for modded skull types, used by vanilla's skull block and item renderers.
 * WHY: replaces Forge's skull model event and its access-transformed skin map; 26.3 only knows vanilla skull types
 * and has no Fabric hook, so Mantle's client mixins read this registry (D-28).
 */
public final class SkullModels {
  /** Model factory for each registered skull type */
  private static final Map<SkullBlock.Type, Function<EntityModelSet, SkullModelBase>> MODELS = new ConcurrentHashMap<>();

  private SkullModels() {}

  /**
   * Registers how a skull type renders; call from a client entrypoint, before resources load.
   * @param type   Skull type of the blocks
   * @param model  Creates the model from the baked entity model layers
   * @param skin   Texture of the skull
   */
  public static void register(SkullBlock.Type type, Function<EntityModelSet, SkullModelBase> model, Identifier skin) {
    if (MODELS.putIfAbsent(type, model) != null) {
      throw new IllegalStateException("Skull type " + type.getSerializedName() + " already has a model");
    }
    // vanilla reads skins from its own map, so the skin goes there
    SkullBlockRendererAccessor.mantle$getSkinByType().put(type, skin);
  }

  /**
   * Creates the model of a registered skull type.
   * @return  Model, or null for types not registered here (vanilla handles its own)
   */
  @Internal
  public static @Nullable SkullModelBase create(EntityModelSet models, SkullBlock.Type type) {
    Function<EntityModelSet, SkullModelBase> factory = MODELS.get(type);
    return factory != null ? factory.apply(models) : null;
  }
}
