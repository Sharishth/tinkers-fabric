package slimeknights.tconstruct.shared.client;

import net.fabricmc.api.ClientModInitializer;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.common.config.Config;
import slimeknights.tconstruct.common.network.client.TinkerClientNetwork;
import slimeknights.tconstruct.world.client.WorldClientEvents;

/**
 * Client entrypoint for Tinkers; replaces upstream's TinkerClient.onConstruct.
 * Fabric creates one instance through the "mantle:client" entrypoint in fabric.mod.json, which Mantle's client
 * entrypoint invokes after its own setup (D-26); common initialization has finished by then.
 */
public class TinkerClient implements ClientModInitializer {
  @Override
  public void onInitializeClient() {
    Config.registerClient();
    TinkerClientNetwork.register();
    WorldClientEvents.init();
    // TODO(T-73): TinkerBook.initBook
    // TODO(T-74): ModifierIconManager, MaterialRenderInfoLoader, sprite transformers, color mappings, armor texture suppliers, modifier models
    // TODO(T-41): RecipeCacheInvalidator reload on client recipe updates
    // TODO(T-72): transparent block overlay (upstream renderBlockOverlay)
    // TODO(T-70): client module events (colors, models, renderers) per module
    TConstruct.LOG.info("Tinkers' Construct client initialized");
  }
}
