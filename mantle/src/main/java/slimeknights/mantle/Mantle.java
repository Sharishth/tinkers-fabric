package slimeknights.mantle;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.ArgumentTypeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import slimeknights.mantle.command.MantleCommand;
import slimeknights.mantle.command.argument.ResourceOrTagKeyArgument;
import slimeknights.mantle.config.Config;
import slimeknights.mantle.data.predicate.MantlePredicates;
import slimeknights.mantle.network.MantleNetwork;
import slimeknights.mantle.registration.RegistrationHelper;
import slimeknights.mantle.registration.deferred.RegistrationQueue;
import slimeknights.mantle.util.OffhandCooldownTracker;
import slimeknights.mantle.util.TranslationHelper;

/**
 * Central mod object for Mantle.
 * Fabric creates one instance through the "main" entrypoint in fabric.mod.json.
 */
public class Mantle implements ModInitializer {
  public static final String modId = "mantle";
  public static final Logger logger = LogManager.getLogger("Mantle");
  /**
   * Namespace for common tags.
   * WHY: upstream used "forge" on 1.20 and planned "c" for 1.21+; Fabric and 26.x vanilla use "c".
   */
  public static final String COMMON = "c";
  /** Entrypoint key for ModInitializers that must run after Mantle's own initialization (D-26) */
  public static final String MAIN_ENTRYPOINT = "mantle:main";
  /** Entrypoint key for ClientModInitializers that must run after Mantle's client initialization (D-26) */
  public static final String CLIENT_ENTRYPOINT = "mantle:client";

  /** Instance of this mod, set once Fabric runs the entrypoint */
  public static Mantle instance;
  /** True once Mantle's setup and registration finished, just before "mantle:main" entrypoints run */
  private static volatile boolean initialized = false;

  @Override
  public void onInitialize() {
    instance = this;
    // the client config is registered by the client entrypoint, see Config.registerClient
    Config.registerServer();
    // MantleTags needs no init: 26.x tag keys register nothing
    MantlePredicates.register();
    // payload types must be known on both sides before any send, and this entrypoint runs on both
    MantleNetwork.registerPackets();
    registerArgumentTypes();
    MantleCommand.init();
    MantleEvents.init();
    OffhandCooldownTracker.init();
    // TODO(T-44): recipe conditions, ingredients, TagPreference.init

    // TODO(T-45): LootTableInjector.init and global loot modifiers

    // TODO(T-50): FluidContainerTransferManager init and transfer deserializers

    // TODO(T-73): LecternBookItem right click on lecterns

    // registers queued above (data components) are written once, at the end (D-18)
    RegistrationQueue.flush();
    logger.info("Mantle initialized");
    initialized = true;
    // WHY: Fabric runs "main" entrypoints in no dependency order (Tinkers ran before Mantle), so mods that need
    // Mantle's registry entries and events use this entrypoint key, invoked once Mantle is ready (D-26)
    FabricLoader.getInstance().invokeEntrypoints(MAIN_ENTRYPOINT, ModInitializer.class, ModInitializer::onInitialize);
  }

  /**
   * Checks whether Mantle finished initializing.
   * WHY not {@link #instance}: it is set first, before any of Mantle's registry entries exist (D-26).
   * @return  True once Mantle's entries are registered
   */
  public static boolean isInitialized() {
    return initialized;
  }

  /**
   * Registers Mantle's command argument types.
   * WHY Fabric's ArgumentTypeRegistry: vanilla's registerByClass is private in 26.3, and the class mapping is what
   * lets the server describe the argument to clients.
   */
  private static void registerArgumentTypes() {
    ArgumentTypeRegistry.registerArgumentType(getResource("resource_or_tag_key"),
      RegistrationHelper.genericArgumentType(ResourceOrTagKeyArgument.class), new ResourceOrTagKeyArgument.Info<>());
  }

  /**
   * Gets an identifier in Mantle's namespace.
   * @param name  Path
   * @return  Identifier instance
   */
  public static Identifier getResource(String name) {
    return Identifier.fromNamespaceAndPath(modId, name);
  }

  /**
   * Gets an identifier in the common tag namespace.
   * @param name  Path
   * @return  Identifier instance
   */
  public static Identifier commonResource(String name) {
    return Identifier.fromNamespaceAndPath(COMMON, name);
  }

  /**
   * Makes a translation key for the given name.
   * @param base  Base name, such as "block" or "gui"
   * @param name  Object name
   * @return  Translation key
   */
  public static String makeDescriptionId(String base, String name) {
    return Util.makeDescriptionId(base, getResource(name));
  }

  /**
   * Makes a translation text component for the given name.
   * @param base  Base name, such as "block" or "gui"
   * @param name  Object name
   * @return  Translatable component
   */
  public static MutableComponent makeComponent(String base, String name) {
    return Component.translatable(makeDescriptionId(base, name));
  }

  /**
   * Makes a formatted translation text component for the given name.
   * @param base  Base name, such as "block" or "gui"
   * @param name  Object name
   * @param args  Additional arguments to format strings
   * @return  Translatable component
   */
  public static MutableComponent makeComponent(String base, String name, Object... args) {
    // ids and other objects become arguments players can receive (A-008)
    return TranslationHelper.translatable(makeDescriptionId(base, name), args);
  }
}
