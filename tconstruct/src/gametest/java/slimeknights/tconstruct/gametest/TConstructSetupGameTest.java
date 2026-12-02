package slimeknights.tconstruct.gametest;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTestHelper;
import slimeknights.mantle.Mantle;
import slimeknights.mantle.registration.deferred.RegistrationQueue;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.common.TinkerModule;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.common.config.Config;
import slimeknights.tconstruct.common.network.TinkerNetwork;
import slimeknights.tconstruct.common.network.UpdateNeighborsPacket;

import java.util.List;

/** Checks what the Tinkers entrypoint set up in a real server: modules, registers, config and network (T-20) */
public class TConstructSetupGameTest {
  /** Module classes in upstream's construction order */
  private static final List<String> MODULE_ORDER = List.of(
    "TinkerCommons", "TinkerMaterials", "TinkerEffects", "TinkerGadgets", "TinkerAttributes",
    "TinkerWorld", "TinkerStructures",
    "TinkerTables", "TinkerModifiers", "TinkerToolParts", "TinkerTools",
    "TinkerSmeltery", "TinkerFluids");

  @GameTest
  public void modulesAreCreatedInUpstreamOrder(GameTestHelper helper) {
    helper.assertTrue(TConstruct.instance != null, "the tconstruct entrypoint did not run");
    List<String> names = TConstruct.instance.getModules().stream().map(module -> module.getClass().getSimpleName()).toList();
    helper.assertValueEqual(names, MODULE_ORDER, "module construction order");
    for (TinkerModule module : TConstruct.instance.getModules()) {
      helper.assertTrue(module.getClass().getName().startsWith("slimeknights.tconstruct."), "module outside tconstruct: " + module.getClass().getName());
    }
    helper.succeed();
  }

  @GameTest
  public void tinkersStartsFromMantlesEntrypoint(GameTestHelper helper) {
    // WHY: with a plain "main" entrypoint the guard only fails when Fabric happens to run Tinkers first (D-26)
    FabricLoader loader = FabricLoader.getInstance();
    helper.assertTrue(Mantle.isInitialized(), "Mantle did not finish initializing");
    helper.assertTrue(loader.getEntrypoints(Mantle.MAIN_ENTRYPOINT, ModInitializer.class).contains(TConstruct.instance),
      "TConstruct should be the instance Mantle started through " + Mantle.MAIN_ENTRYPOINT);
    boolean inPlainMain = loader.getEntrypoints("main", ModInitializer.class).stream().anyMatch(TConstruct.class::isInstance);
    helper.assertTrue(!inPlainMain, "TConstruct must not also be a plain main entrypoint");
    helper.succeed();
  }

  @GameTest
  public void everyRegisterIsFlushed(GameTestHelper helper) {
    // a register queued after the last flush would silently never reach its registry
    helper.assertValueEqual(RegistrationQueue.pendingCount(), 0, "registers waiting for a flush");
    helper.succeed();
  }

  @GameTest
  public void commonConfigLoadsAtStartup(GameTestHelper helper) {
    // FCAP loads common configs when registered, so the entrypoint's registration is enough
    helper.assertTrue(Config.commonSpec.isLoaded(), "tconstruct common config is not loaded");
    helper.assertTrue(Config.COMMON.glassRecipeFix.get(), "glassRecipeFix should keep its default in tests");
    helper.succeed();
  }

  @GameTest
  public void tagsAreMarkedLoaded(GameTestHelper helper) {
    // Fabric's TAGS_LOADED fired when the test world's data loaded (T-22a)
    helper.assertTrue(TinkerTags.isTagsLoaded(), "TinkerTags did not see the tag load");
    helper.succeed();
  }

  @GameTest
  public void networkRegistersSharedPayloads(GameTestHelper helper) {
    boolean registered = TinkerNetwork.getInstance().registeredCodecs().containsKey(UpdateNeighborsPacket.TYPE.id());
    helper.assertTrue(registered, "update_neighbors payload is not registered");
    helper.succeed();
  }
}
