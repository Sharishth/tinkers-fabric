package slimeknights.mantle.gametest;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import slimeknights.mantle.Mantle;

/** Server smoke tests: Mantle loads into a world. */
public class MantleSmokeGameTest {
  @GameTest
  public void mantleIsLoaded(GameTestHelper helper) {
    helper.assertTrue(FabricLoader.getInstance().isModLoaded("mantle"), "mantle should be loaded");
    helper.succeed();
  }

  @GameTest
  public void mantleEntrypointRanOnce(GameTestHelper helper) {
    helper.assertTrue(Mantle.instance != null, "Mantle.onInitialize should have set the instance");
    // WHY: guards against a second Mantle instance, e.g. listed twice in fabric.mod.json
    long mantleEntrypoints = FabricLoader.getInstance().getEntrypoints("main", ModInitializer.class).stream()
      .filter(Mantle.class::isInstance)
      .count();
    helper.assertTrue(mantleEntrypoints == 1, "expected one Mantle main entrypoint, found " + mantleEntrypoints);
    helper.assertTrue(FabricLoader.getInstance().getEntrypoints("main", ModInitializer.class).contains(Mantle.instance),
      "Mantle.instance should be the entrypoint Fabric created");
    helper.succeed();
  }

  /**
   * The GameTest server runs as a dedicated server, and Mantle's client entrypoint did not run there.
   * WHY not "client classes are absent": Loom keeps the client jar on the dev classpath even for server runs, so that
   * cannot be checked here; Loom's split source sets stop common code from referencing client code at compile time.
   * The client config is registered only by the client entrypoint, so its absence shows client setup stayed off.
   */
  @GameTest
  public void serverSkipsClientSetup(GameTestHelper helper) {
    helper.assertValueEqual(FabricLoader.getInstance().getEnvironmentType(), EnvType.SERVER, "environment");
    boolean clientConfig = ModConfigs.getModConfigs(Mantle.modId).stream().anyMatch(config -> config.getType() == ModConfig.Type.CLIENT);
    helper.assertFalse(clientConfig, "Mantle's client entrypoint registered a client config on the server");
    helper.succeed();
  }
}
