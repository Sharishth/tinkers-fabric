package slimeknights.tconstruct.common;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTab.TabVisibility;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import slimeknights.mantle.item.BlockTooltipItem;
import slimeknights.mantle.item.TooltipItem;
import slimeknights.mantle.registration.deferred.BlockEntityTypeDeferredRegister;
import slimeknights.mantle.registration.deferred.EntityTypeDeferredRegister;
import slimeknights.mantle.registration.deferred.EnumDeferredRegister;
import slimeknights.mantle.registration.deferred.MenuTypeDeferredRegister;
import slimeknights.mantle.registration.deferred.SynchronizedDeferredRegister;
import slimeknights.mantle.registration.object.BuildingBlockObject;
import slimeknights.mantle.registration.object.EnumObject;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.common.registration.BlockDeferredRegisterExtension;
import slimeknights.tconstruct.common.registration.ItemDeferredRegisterExtension;

import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * Contains base helpers for all Tinker modules. Should not be extended by other mods, this is only for internal usage.
 * A module queues its registry entries in static fields, so constructing it (in {@link TConstruct#onInitialize()})
 * loads the class and queues them; {@link #commonSetup()} runs once every entry is registered.
 */
public abstract class TinkerModule {
  protected TinkerModule() {
    TConstruct.sealTinkersClass(this, "TinkerModule", "This is a bug with the mod containing that class, they should create their own deferred registers.");
  }

  // deferred register instances
  // gameplay singleton
  protected static final BlockDeferredRegisterExtension BLOCKS = new BlockDeferredRegisterExtension(TConstruct.MOD_ID);
  protected static final ItemDeferredRegisterExtension ITEMS = new ItemDeferredRegisterExtension(TConstruct.MOD_ID);
  // TODO(T-50): FLUIDS (FluidDeferredRegisterExtension on Mantle's fluid register)
  protected static final EnumDeferredRegister<MobEffect> MOB_EFFECTS = new EnumDeferredRegister<>(Registries.MOB_EFFECT, TConstruct.MOD_ID);
  protected static final SynchronizedDeferredRegister<ParticleType<?>> PARTICLE_TYPES = SynchronizedDeferredRegister.create(Registries.PARTICLE_TYPE, TConstruct.MOD_ID);
  // TODO(T-50): DATA_SERIALIZERS for the fluid entity data serializer; 26.3 has no vanilla registry for them
  protected static final SynchronizedDeferredRegister<CreativeModeTab> CREATIVE_TABS = SynchronizedDeferredRegister.create(Registries.CREATIVE_MODE_TAB, TConstruct.MOD_ID);
  // gameplay instances
  protected static final BlockEntityTypeDeferredRegister BLOCK_ENTITIES = new BlockEntityTypeDeferredRegister(TConstruct.MOD_ID);
  protected static final EntityTypeDeferredRegister ENTITIES = new EntityTypeDeferredRegister(TConstruct.MOD_ID);
  protected static final MenuTypeDeferredRegister MENUS = new MenuTypeDeferredRegister(TConstruct.MOD_ID);
  // datapacks
  protected static final SynchronizedDeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = SynchronizedDeferredRegister.create(Registries.RECIPE_SERIALIZER, TConstruct.MOD_ID);
  // TODO(T-45): GLOBAL_LOOT_MODIFIERS; Forge-only registry, becomes Fabric LootTableEvents
  // WHY MapCodec: 26.x loot registries hold codecs instead of upstream's LootItemConditionType wrappers
  protected static final SynchronizedDeferredRegister<MapCodec<? extends LootItemCondition>> LOOT_CONDITIONS = SynchronizedDeferredRegister.create(Registries.LOOT_CONDITION_TYPE, TConstruct.MOD_ID);
  protected static final SynchronizedDeferredRegister<MapCodec<? extends LootItemFunction>> LOOT_FUNCTIONS = SynchronizedDeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, TConstruct.MOD_ID);
  protected static final SynchronizedDeferredRegister<MapCodec<? extends LootPoolEntryContainer>> LOOT_ENTRIES = SynchronizedDeferredRegister.create(Registries.LOOT_POOL_ENTRY_TYPE, TConstruct.MOD_ID);

  // base item properties
  // WHY operators, not shared Properties: item factories receive fresh id-stamped properties (D-18)
  /** Makes an item unstackable */
  protected static final UnaryOperator<Item.Properties> UNSTACKABLE_PROPS = props -> props.stacksTo(1);
  /** Plain block item for a block */
  protected static final BiFunction<Block, Item.Properties, BlockItem> BLOCK_ITEM = BlockItem::new;
  /** Block item showing its {@code .tooltip} translation */
  protected static final BiFunction<Block, Item.Properties, BlockItem> TOOLTIP_BLOCK_ITEM = BlockTooltipItem::new;
  /** Unstackable block item showing its {@code .tooltip} translation */
  protected static final BiFunction<Block, Item.Properties, BlockItem> UNSTACKABLE_BLOCK_ITEM = (block, props) -> new BlockTooltipItem(block, UNSTACKABLE_PROPS.apply(props));
  /** Item factory for an item showing its {@code .tooltip} translation */
  protected static final Function<Item.Properties, Item> TOOLTIP_ITEM = TooltipItem::new;

  /** Queues every register for {@link slimeknights.mantle.registration.deferred.RegistrationQueue#flush()} */
  public static void initRegisters() {
    // gameplay singleton
    BLOCKS.register();
    ITEMS.register();
    MOB_EFFECTS.register();
    PARTICLE_TYPES.register();
    CREATIVE_TABS.register();
    // gameplay instance
    BLOCK_ENTITIES.register();
    ENTITIES.register();
    MENUS.register();
    // datapacks
    RECIPE_SERIALIZERS.register();
    LOOT_CONDITIONS.register();
    LOOT_FUNCTIONS.register();
    LOOT_ENTRIES.register();
    // TODO(T-41): TinkerRecipeTypes.init
  }

  /**
   * Runs once after every registry entry exists; Fabric replacement for upstream's FMLCommonSetupEvent listeners.
   * Override in a module that wires entries together; the default does nothing.
   */
  public void commonSetup() {}


  /* Block properties */

  /**
   * We use this builder to ensure that our blocks all have the most important properties set.
   * This way it'll stick out if a block doesn't have a sound set.
   * Call it inside a properties supplier, so every block gets its own instance (D-18).
   */
  protected static BlockBehaviour.Properties builder(SoundType soundType) {
    return BlockBehaviour.Properties.of().sound(soundType);
  }

  /** Same as above, but with a color */
  protected static BlockBehaviour.Properties builder(MapColor color, SoundType soundType) {
    return builder(soundType).mapColor(color);
  }

  /** Builder that pre-supplies metal properties */
  protected static BlockBehaviour.Properties metalBuilder(MapColor color) {
    return builder(color, SoundType.METAL).instrument(NoteBlockInstrument.IRON_XYLOPHONE).requiresCorrectToolForDrops().strength(5.0f);
  }

  /** Builder that pre-supplies glass properties */
  protected static BlockBehaviour.Properties glassBuilder(MapColor color) {
    // WHY lambdas: vanilla's Blocks.never is private in 26.3, and isViewBlocking now also receives a box
    return builder(color, SoundType.GLASS)
      .instrument(NoteBlockInstrument.HAT)
      .strength(0.3F).noOcclusion().isValidSpawn((state, level, pos, entityType) -> false)
      .isRedstoneConductor(TinkerModule::never).isSuffocating(TinkerModule::never)
      .isViewBlocking((state, level, pos, box) -> false);
  }

  /** Builder that pre-supplies wood properties */
  protected static BlockBehaviour.Properties woodBuilder(MapColor color) {
    return builder(color, SoundType.WOOD).instrument(NoteBlockInstrument.BASS).strength(2.0F, 7.0F).ignitedByLava();
  }

  /** State predicate that is always false; vanilla's Blocks.never is private in 26.3 */
  protected static boolean never(BlockState state, BlockGetter level, BlockPos pos) {
    return false;
  }

  /** Creates a new resource key for tinkers */
  protected static <T> ResourceKey<T> key(ResourceKey<? extends Registry<T>> registry, String name) {
    return ResourceKey.create(registry, TConstruct.getResource(name));
  }


  /* Creative tab helpers */

  /** Adds an enum object to the given tab */
  protected static void accept(CreativeModeTab.Output output, EnumObject<?,? extends ItemLike> items, TabVisibility visibility) {
    items.forEach(item -> output.accept(item, visibility));
  }

  /** Adds an enum object to the given tab with default visibility */
  protected static void accept(CreativeModeTab.Output output, EnumObject<?,? extends ItemLike> items) {
    accept(output, items, TabVisibility.PARENT_AND_SEARCH_TABS);
  }

  /** Adds a building block object to the given tab */
  protected static void accept(CreativeModeTab.Output output, BuildingBlockObject object, TabVisibility visibility) {
    object.forEach(item -> output.accept(item, visibility));
  }

  /** Adds a building block object to the given tab with default visibility */
  protected static void accept(CreativeModeTab.Output output, BuildingBlockObject object) {
    accept(output, object, TabVisibility.PARENT_AND_SEARCH_TABS);
  }

  /**
   * Accepts the given item if the passed tag has items.
   * Tab contents are built after tags load, so the tag is filled by then.
   */
  protected static boolean acceptIfTag(CreativeModeTab.Output output, ItemLike item, TabVisibility visibility, TagKey<Item> tagCondition) {
    if (BuiltInRegistries.ITEM.getTagOrEmpty(tagCondition).iterator().hasNext()) {
      output.accept(item, visibility);
      return true;
    }
    return false;
  }

  /** Accepts the given item if the passed tag has items */
  protected static boolean acceptIfTag(CreativeModeTab.Output output, ItemLike item, TagKey<Item> tagCondition) {
    return acceptIfTag(output, item, TabVisibility.PARENT_AND_SEARCH_TABS, tagCondition);
  }

  // TODO(T-30): acceptIfMaterial(output, item, MaterialId) needs MaterialRegistry
}
