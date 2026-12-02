package slimeknights.tconstruct.common.config;

import org.junit.jupiter.api.Test;
import slimeknights.tconstruct.common.config.Config.Common.LogInvalidToolStack;
import slimeknights.tconstruct.common.config.Config.ToolSyncType;
import slimeknights.tconstruct.library.utils.Orientation2D;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the Tinkers config specs without loading a file; loading is covered by TConstructSetupGameTest */
class ConfigTest {
  @Test
  void commonKeysMatchUpstreamLayout() {
    Config.Common common = Config.COMMON;
    assertEquals(List.of("gameplay", "shouldSpawnWithTinkersBook"), common.shouldSpawnWithTinkersBook.getPath());
    assertEquals(List.of("gameplay", "toolInventorySync"), common.toolInventorySync.getPath());
    assertEquals(List.of("recipes", "glassRecipeFix"), common.glassRecipeFix.getPath());
    assertEquals(List.of("recipes", "ore_rates", "foundry_byproduct", "nuggetsPerMetal"), common.foundryByproductRate.nuggetsPerMetal.getPath());
    assertEquals(List.of("loot", "wanderer_ancient_tool_weight"), common.wandererAncientToolWeight.getPath());
    // one head drop switch per head, inside recipes like upstream
    assertEquals(slimeknights.tconstruct.world.TinkerHeadType.values().length, common.headDrops.size());
    assertEquals(List.of("recipes", "heads", "zombified_piglin"), common.headDrops.get(slimeknights.tconstruct.world.TinkerHeadType.ZOMBIFIED_PIGLIN).getPath());
    assertTrue(common.headDrops.get(slimeknights.tconstruct.world.TinkerHeadType.BLAZE).getDefault());
    assertEquals(List.of("compatability", "allowIngotlessAlloys"), common.allowIngotlessAlloys.getPath());
    assertEquals(List.of("debug", "logInvalidToolStack"), common.logInvalidToolStack.getPath());
  }

  @Test
  void commonDefaultsMatchUpstream() {
    Config.Common common = Config.COMMON;
    assertTrue(common.shouldSpawnWithTinkersBook.getDefault());
    assertEquals(ToolSyncType.MINIMAL, common.toolInventorySync.getDefault());
    assertEquals(2.0, common.repairKitAmount.getDefault());
    assertEquals(6, common.wandererAncientToolWeight.getDefault());
    assertEquals(LogInvalidToolStack.WARNING, common.logInvalidToolStack.getDefault());
    assertFalse(common.forceIntegrationMaterials.getDefault());
    // melter and smeltery give 12 nuggets and 8 shards, the foundry 9 and 4 plus a 3 and 4 byproduct
    assertEquals(12, common.melterOreRate.nuggetsPerMetal.getDefault());
    assertEquals(8, common.smelteryOreRate.shardsPerGem.getDefault());
    assertEquals(9, common.foundryOreRate.nuggetsPerMetal.getDefault());
    assertEquals(3, common.foundryByproductRate.nuggetsPerMetal.getDefault());
    assertEquals(4, common.foundryByproductRate.shardsPerGem.getDefault());
  }

  @Test
  void clientKeysAndDefaultsMatchUpstream() {
    Config.Client client = Config.CLIENT;
    assertEquals(List.of("client", "jei", "showModifiers"), client.showModifiersInJEI.getPath());
    assertEquals(List.of("client", "maxSmelteryItemQuads"), client.maxSmelteryItemQuads.getPath());
    assertEquals(List.of("client", "modifiers", "itemFrame", "location"), client.itemFrameLocation.getPath());
    assertEquals(List.of("client", "modifiers", "minimap", "scale"), client.mapScale.getPath());
    assertEquals(3500, client.maxSmelteryItemQuads.getDefault());
    assertEquals(Orientation2D.TOP_LEFT, client.mapLocation.getDefault());
    assertEquals("", client.showOnlyToolMaterial.getDefault());
  }

  @Test
  void clientAndCommonOptionsLiveInSeparateSpecs() {
    assertTrue(Config.commonSpec.getSpec().contains("gameplay"));
    assertFalse(Config.commonSpec.getSpec().contains("client"));
    assertTrue(Config.clientSpec.getSpec().contains("client"));
    assertFalse(Config.clientSpec.getSpec().contains("gameplay"));
  }

  @Test
  void valuesCannotBeReadBeforeTheirConfigLoads() {
    // unit tests run no entrypoint, so neither spec is registered or loaded here
    assertFalse(Config.commonSpec.isLoaded());
    assertThrows(IllegalStateException.class, Config.COMMON.glassRecipeFix::get);
    assertThrows(IllegalStateException.class, Config.CLIENT.tankFluidModel::get);
  }
}
