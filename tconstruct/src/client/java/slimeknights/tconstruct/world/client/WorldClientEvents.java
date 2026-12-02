package slimeknights.tconstruct.world.client;

import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.TexturedLayerDefinitionProvider;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.object.skull.PiglinHeadModel;
import net.minecraft.client.model.object.skull.SkullModel;
import net.minecraft.resources.Identifier;
import slimeknights.mantle.client.render.SkullModels;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.world.TinkerHeadType;

import java.util.EnumMap;
import java.util.Map;

/**
 * Client setup for the world module.
 * So far: head models and skins; TODO(T-74): slime entity renderers, foliage colors and the rest of upstream's world client events.
 */
public final class WorldClientEvents {
  private WorldClientEvents() {}

  /** Registers everything this module needs on the client; called once from the client entrypoint */
  public static void init() {
    registerHeadLayers();
    registerHeadModels();
  }

  /** Registers the model layer of each head, shapes as upstream */
  private static void registerHeadLayers() {
    // WHY one provider per shape: upstream shared one lazy layer definition between heads with the same shape
    TexturedLayerDefinitionProvider normalHead = SkullModel::createMobHeadLayer;
    TexturedLayerDefinitionProvider customHead = () -> SkullModelHelper.createHeadLayer(0, 0, 32, 16);
    TexturedLayerDefinitionProvider headOverlayCustom = () -> SkullModelHelper.createHeadHatLayer(0, 16, 32, 32);
    TexturedLayerDefinitionProvider spiderHead = () -> SkullModelHelper.createHeadLayer(32, 4, 64, 32);
    TexturedLayerDefinitionProvider piglinHead = () -> LayerDefinition.create(PiglinHeadModel.createHeadModel(), 64, 64);
    Map<TinkerHeadType, TexturedLayerDefinitionProvider> shapes = new EnumMap<>(TinkerHeadType.class);
    shapes.put(TinkerHeadType.BLAZE, normalHead);
    shapes.put(TinkerHeadType.ENDERMAN, customHead);
    shapes.put(TinkerHeadType.STRAY, headOverlayCustom);
    // zombies
    shapes.put(TinkerHeadType.HUSK, () -> SkullModelHelper.createHeadLayer(0, 0, 64, 64));
    shapes.put(TinkerHeadType.DROWNED, headOverlayCustom);
    // spiders
    shapes.put(TinkerHeadType.SPIDER, spiderHead);
    shapes.put(TinkerHeadType.CAVE_SPIDER, spiderHead);
    // piglins
    shapes.put(TinkerHeadType.PIGLIN_BRUTE, piglinHead);
    shapes.put(TinkerHeadType.ZOMBIFIED_PIGLIN, piglinHead);
    shapes.forEach((type, shape) -> ModelLayerRegistry.registerModelLayer(SkullModelHelper.HEAD_LAYERS.get(type), shape));
  }

  /**
   * Registers the model and skin of each head.
   * WHY 26.3 paths: vanilla moved the blaze texture into a blaze folder; the others are unchanged.
   * TODO(T-64): the matching slimeskull armor models upstream registered alongside each head
   */
  private static void registerHeadModels() {
    registerHead(TinkerHeadType.BLAZE, Identifier.withDefaultNamespace("textures/entity/blaze/blaze.png"));
    registerHead(TinkerHeadType.ENDERMAN, TConstruct.getResource("textures/entity/skull/enderman.png"));
    registerHead(TinkerHeadType.STRAY, TConstruct.getResource("textures/entity/skull/stray.png"));
    // zombies
    registerHead(TinkerHeadType.HUSK, Identifier.withDefaultNamespace("textures/entity/zombie/husk.png"));
    registerHead(TinkerHeadType.DROWNED, TConstruct.getResource("textures/entity/skull/drowned.png"));
    // spiders
    registerHead(TinkerHeadType.SPIDER, Identifier.withDefaultNamespace("textures/entity/spider/spider.png"));
    registerHead(TinkerHeadType.CAVE_SPIDER, Identifier.withDefaultNamespace("textures/entity/spider/cave_spider.png"));
    // piglins
    registerHead(TinkerHeadType.PIGLIN_BRUTE, Identifier.withDefaultNamespace("textures/entity/piglin/piglin_brute.png"));
    registerHead(TinkerHeadType.ZOMBIFIED_PIGLIN, Identifier.withDefaultNamespace("textures/entity/piglin/zombified_piglin.png"));
  }

  /** Registers one head: piglin heads use the piglin model with ears, the rest the plain skull model */
  private static void registerHead(TinkerHeadType type, Identifier skin) {
    ModelLayerLocation layer = SkullModelHelper.HEAD_LAYERS.get(type);
    if (type.isPiglin()) {
      SkullModels.register(type, models -> new PiglinHeadModel(models.bakeLayer(layer)), skin);
    } else {
      SkullModels.register(type, models -> new SkullModel(models.bakeLayer(layer)), skin);
    }
  }
}
