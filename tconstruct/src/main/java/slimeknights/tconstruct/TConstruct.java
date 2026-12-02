package slimeknights.tconstruct;

import net.fabricmc.api.ModInitializer;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import slimeknights.mantle.Mantle;
import slimeknights.mantle.registration.deferred.RegistrationQueue;
import slimeknights.mantle.util.TranslationHelper;
import slimeknights.tconstruct.common.Sounds;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.common.TinkerModule;
import slimeknights.tconstruct.common.config.Config;
import slimeknights.tconstruct.common.network.TinkerNetwork;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.gadgets.TinkerGadgets;
import slimeknights.tconstruct.shared.TinkerAttributes;
import slimeknights.tconstruct.shared.TinkerCommons;
import slimeknights.tconstruct.shared.TinkerEffects;
import slimeknights.tconstruct.shared.TinkerMaterials;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.TinkerToolParts;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.world.TinkerStructures;
import slimeknights.tconstruct.world.TinkerWorld;

import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * TConstruct, the tool mod. Craft your tools with style, then modify until the original is gone!
 * Fabric creates one instance through the "mantle:main" entrypoint in fabric.mod.json, which Mantle invokes
 * at the end of its own initialization (D-26).
 *
 * @author mDiyo
 */
public class TConstruct implements ModInitializer {
  public static final String MOD_ID = "tconstruct";
  public static final Logger LOG = LogManager.getLogger(MOD_ID);
  public static final Random RANDOM = new Random();

  /** Instance of this mod, set once Fabric runs the entrypoint */
  public static TConstruct instance;

  /** Modules in upstream construction order, filled by {@link #onInitialize()} */
  private List<TinkerModule> modules = List.of();

  @Override
  public void onInitialize() {
    // Tinkers entries may read Mantle's while registering, so Mantle must have flushed first (D-26)
    if (!Mantle.isInitialized()) {
      throw new IllegalStateException("Tinkers' Construct initialized before Mantle; list TConstruct under the \""
        + Mantle.MAIN_ENTRYPOINT + "\" entrypoint, not \"main\"");
    }
    instance = this;

    // the client config is registered by the client entrypoint, see Config.registerClient
    Config.registerCommon();
    // TODO(T-70): TinkerItemDisplays.init
    // TODO(T-30): MaterialRegistry.init

    // constructing a module loads its class, which queues its static registry entries
    modules = createModules();

    TinkerModule.initRegisters();
    Sounds.register();
    // payload types must be known on both sides before any send, and this entrypoint runs on both
    TinkerNetwork.setup();
    // tag keys register nothing in 26.x; init only listens for the first tag load (T-22b keeps the tag data)
    TinkerTags.init();

    // TODO(T-77): compat plugins (Immersive Engineering, JSON Things, Diet, Crafting Tweaks, Dummmmmmy) behind FabricLoader.isModLoaded

    // every register queued above is written once, here (D-18)
    RegistrationQueue.flush();
    commonSetup();
    LOG.info("Tinkers' Construct initialized");
  }

  /**
   * Creates every module, in upstream's order.
   * WHY explicit order, not entrypoint scanning: later modules read entries of earlier ones while queueing.
   */
  private static List<TinkerModule> createModules() {
    return List.of(
      // base
      new TinkerCommons(),
      new TinkerMaterials(),
      new TinkerEffects(),
      new TinkerGadgets(),
      new TinkerAttributes(),
      // world
      new TinkerWorld(),
      new TinkerStructures(),
      // tools
      new TinkerTables(),
      new TinkerModifiers(),
      new TinkerToolParts(),
      new TinkerTools(),
      // smeltery
      new TinkerSmeltery(),
      new TinkerFluids()
    );
  }

  /**
   * Runs what upstream did in FMLCommonSetupEvent, now that every registry entry exists.
   * WHY here: Fabric has no setup event; Forge fired it after registration, which on Fabric is the flush above.
   */
  private void commonSetup() {
    // TODO(T-32): ToolDefinitionLoader.init
    // TODO(T-32): StationSlotLayoutLoader.init
    for (TinkerModule module : modules) {
      module.commonSetup();
    }
  }

  /** Gets the modules in construction order; empty until the entrypoint ran */
  public List<TinkerModule> getModules() {
    return modules;
  }


  /* Utils */

  /**
   * Gets an identifier for Tinkers.
   * @param name  Resource path
   * @return  Identifier in the tconstruct namespace
   */
  public static Identifier getResource(String name) {
    return Identifier.fromNamespaceAndPath(MOD_ID, name);
  }

  // TODO(T-35): createKey(name) and createKey(name, constructor) for TinkerDataKey/ComputableDataKey

  /**
   * Returns the given resource prefixed with the Tinkers namespace.
   * Use this function instead of hardcoding identifiers.
   */
  public static String resourceString(String res) {
    return MOD_ID + ':' + res;
  }

  /**
   * Prefixes the given unlocalized name with the Tinkers prefix.
   * Use this when passing unlocalized names for a uniform namespace.
   */
  public static String prefix(String name) {
    return MOD_ID + "." + name.toLowerCase(Locale.US);
  }

  /** Makes a Tinkers description id, such as {@code item.tconstruct.name} */
  public static String makeDescriptionId(String type, String name) {
    return type + "." + MOD_ID + "." + name;
  }

  /**
   * Makes a translation key for the given name.
   * @param base  Base name, such as "block" or "gui"
   * @param name  Object name
   * @return  Translation key
   */
  public static String makeTranslationKey(String base, String name) {
    return Util.makeDescriptionId(base, getResource(name));
  }

  /**
   * Makes a translation text component for the given name.
   * @param base  Base name, such as "block" or "gui"
   * @param name  Object name
   * @return  Translatable component
   */
  public static MutableComponent makeTranslation(String base, String name) {
    return TranslationHelper.translatable(makeTranslationKey(base, name));
  }

  /**
   * Makes a translation text component for the given name.
   * @param base       Base name, such as "block" or "gui"
   * @param name       Object name
   * @param arguments  Additional arguments to the translation
   * @return  Translatable component
   */
  public static MutableComponent makeTranslation(String base, String name, Object... arguments) {
    // ids and other objects become arguments players can receive (A-008)
    return TranslationHelper.translatable(makeTranslationKey(base, name), arguments);
  }

  /**
   * Stops addons from extending internal classes they would misuse.
   * Called in the constructor of internal classes that are a common target for addons to wrongly extend.
   * Anything outside the library package can and will change arbitrarily; addons should request features instead.
   * @param self      Instance being constructed
   * @param base      Name of the guarded class, for the error
   * @param solution  What the addon should do instead, for the error
   */
  public static void sealTinkersClass(Object self, String base, String solution) {
    // WHY not Java sealed classes: without JPMS modules they are restricted to one package
    String name = self.getClass().getName();
    if (!name.startsWith("slimeknights.tconstruct.")) {
      throw new IllegalStateException(base + " being extended from invalid package " + name + ". " + solution);
    }
  }
}
