package slimeknights.tconstruct.world;

import net.fabricmc.fabric.api.registry.LandPathTypeRegistry;
import net.minecraft.core.Direction;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.SlimeBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockBehaviour.OffsetType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathType;
import slimeknights.mantle.registration.object.EnumObject;
import slimeknights.mantle.registration.object.ItemObject;
import slimeknights.mantle.registration.object.WoodBlockObject;
import slimeknights.mantle.registration.object.WoodBlockObject.WoodVariant;
import slimeknights.tconstruct.common.Sounds;
import slimeknights.tconstruct.common.TinkerModule;
import slimeknights.tconstruct.common.registration.GeodeItemObject;
import slimeknights.tconstruct.common.registration.GeodeItemObject.GeodeStyle;
import slimeknights.tconstruct.shared.block.SlimeType;
import slimeknights.tconstruct.world.block.CongealedSlimeBlock;
import slimeknights.tconstruct.world.block.CrystalClusterBlock;
import slimeknights.tconstruct.world.block.DirtType;
import slimeknights.tconstruct.world.block.FoliageType;
import slimeknights.tconstruct.world.block.PiglinHeadBlock;
import slimeknights.tconstruct.world.block.PiglinWallHeadBlock;
import slimeknights.tconstruct.world.block.SlimeFungusBlock;
import slimeknights.tconstruct.world.block.SlimeGrassBlock;
import slimeknights.tconstruct.world.block.SlimeLeavesBlock;
import slimeknights.tconstruct.world.block.SlimeNyliumBlock;
import slimeknights.tconstruct.world.block.SlimePropaguleBlock;
import slimeknights.tconstruct.world.block.SlimePropaguleLeavesBlock;
import slimeknights.tconstruct.world.block.SlimeRootsBlock;
import slimeknights.tconstruct.world.block.SlimeSaplingBlock;
import slimeknights.tconstruct.world.block.SlimeTallGrassBlock;
import slimeknights.tconstruct.world.block.SlimeVineBlock;
import slimeknights.tconstruct.world.block.StickySlimeBlock;
import slimeknights.tconstruct.world.item.SlimeGrassSeedItem;
import slimeknights.tconstruct.world.worldgen.trees.SlimeTree;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * Contains blocks and items relevant to structures and world gen.
 */
public final class TinkerWorld extends TinkerModule {
  /** Bounce of vanilla slime blocks; 26.x bounces entities from this block property, not from the block class */
  private static final float SLIME_BOUNCE = 1.0F;
  /** Cluster height and inset in pixels, as vanilla amethyst clusters */
  private static final float CLUSTER_HEIGHT = 7;
  private static final float CLUSTER_WIDTH = 3;

  // TODO(T-23): world creative tab

  /*
   * Metals
   */
  // ores
  public static final ItemObject<Block> cobaltOre = BLOCKS.register("cobalt_ore", () -> builder(MapColor.NETHER, SoundType.NETHER_ORE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(10.0F), BLOCK_ITEM);
  public static final ItemObject<Block> rawCobaltBlock = BLOCKS.register("raw_cobalt_block", () -> builder(MapColor.COLOR_BLUE, SoundType.NETHER_ORE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(6.0f, 7.0f), BLOCK_ITEM);
  public static final ItemObject<Item> rawCobalt = ITEMS.register("raw_cobalt");

  // shards
  public static final ItemObject<Item> steelShard = ITEMS.register("steel_shard", TOOLTIP_ITEM);
  public static final ItemObject<Item> cobaltShard = ITEMS.register("cobalt_shard", TOOLTIP_ITEM);
  public static final ItemObject<Item> knightmetalShard = ITEMS.register("knightmetal_shard", TOOLTIP_ITEM);
  public static final ItemObject<CrystalClusterBlock> steelCluster = BLOCKS.register("steel_cluster", () -> clusterProps().mapColor(MapColor.STONE).lightLevel(state -> 5).sound(SoundType.METAL),
    props -> new CrystalClusterBlock(Sounds.SKY_CRYSTAL_CHIME.getSound(), CLUSTER_HEIGHT, CLUSTER_WIDTH, props), TOOLTIP_BLOCK_ITEM);
  public static final ItemObject<CrystalClusterBlock> cobaltCluster = BLOCKS.register("cobalt_cluster", () -> clusterProps().mapColor(MapColor.COLOR_BLUE).lightLevel(state -> 8).sound(SoundType.NETHERITE_BLOCK),
    props -> new CrystalClusterBlock(Sounds.ICHOR_CRYSTAL_CHIME.getSound(), CLUSTER_HEIGHT, CLUSTER_WIDTH, props), TOOLTIP_BLOCK_ITEM);
  public static final ItemObject<CrystalClusterBlock> knightmetalCluster = BLOCKS.register("knightmetal_cluster", () -> clusterProps().mapColor(MapColor.GRASS).lightLevel(state -> 12).sound(SoundType.NETHERITE_BLOCK),
    props -> new CrystalClusterBlock(Sounds.ENDER_CRYSTAL_CHIME.getSound(), CLUSTER_HEIGHT, CLUSTER_WIDTH, props), TOOLTIP_BLOCK_ITEM);

  // slime
  /** Slime blocks by type; earth slime is the vanilla slime block */
  public static final EnumObject<SlimeType, SlimeBlock> slime = Util.make(() -> {
    Function<SlimeType, BlockBehaviour.Properties> slimeProps = type -> builder(type.getMapColor(), SoundType.SLIME_BLOCK).friction(0.8F).bounceRestitution(SLIME_BOUNCE).noOcclusion();
    return new EnumObject.Builder<SlimeType, SlimeBlock>(SlimeType.class)
      .put(SlimeType.EARTH, () -> (SlimeBlock) Blocks.SLIME_BLOCK)
      // sky slime: sticks to anything, but will not pull back
      .put(SlimeType.SKY, BLOCKS.register("sky_slime", () -> slimeProps.apply(SlimeType.SKY),
        props -> new StickySlimeBlock(props, (state, other) -> true), TOOLTIP_BLOCK_ITEM))
      // ichor: does not stick to self, but sticks to anything else
      .put(SlimeType.ICHOR, BLOCKS.register("ichor_slime", () -> slimeProps.apply(SlimeType.ICHOR).lightLevel(s -> SlimeType.ICHOR.getLightLevel()),
        props -> new StickySlimeBlock(props, (state, other) -> other.getBlock() != state.getBlock()), TOOLTIP_BLOCK_ITEM))
      // ender: only sticks to self
      .put(SlimeType.ENDER, BLOCKS.register("ender_slime", () -> slimeProps.apply(SlimeType.ENDER),
        props -> new StickySlimeBlock(props, (state, other) -> other.getBlock() == state.getBlock()), TOOLTIP_BLOCK_ITEM))
      .build();
  });
  public static final EnumObject<SlimeType, CongealedSlimeBlock> congealedSlime = BLOCKS.registerEnum(SlimeType.values(), "congealed_slime",
    type -> builder(type.getMapColor(), SoundType.SLIME_BLOCK).strength(0.5F).friction(0.5F).bounceRestitution(SLIME_BOUNCE).lightLevel(s -> type.getLightLevel()),
    (type, props) -> new CongealedSlimeBlock(props), TOOLTIP_BLOCK_ITEM);

  // island blocks
  /** Slime dirt; plants other than slime plants grow on it through the vanilla supports_vegetation tag (T-22b) */
  public static final EnumObject<DirtType, Block> slimeDirt = BLOCKS.registerEnum(DirtType.TINKER, "slime_dirt",
    type -> builder(type.getMapColor(), SoundType.SLIME_BLOCK).strength(1.9f), (type, props) -> new Block(props), TOOLTIP_BLOCK_ITEM);
  public static final EnumObject<DirtType, Block> allDirt = new EnumObject.Builder<DirtType, Block>(DirtType.class).put(DirtType.VANILLA, () -> Blocks.DIRT).putAll(slimeDirt).build();

  /** Grass variants, the name represents the dirt type */
  public static final EnumObject<FoliageType, Block> vanillaSlimeGrass, earthSlimeGrass, skySlimeGrass, enderSlimeGrass, ichorSlimeGrass;
  /** Map of dirt type to slime grass type. Each slime grass is a map from foliage to grass type */
  public static final Map<DirtType, EnumObject<FoliageType, Block>> slimeGrass = new EnumMap<>(DirtType.class);

  static {
    FoliageType[] values = FoliageType.values();
    vanillaSlimeGrass = registerSlimeGrass(values, "vanilla_slime_grass");
    earthSlimeGrass   = registerSlimeGrass(values, "earth_slime_grass");
    skySlimeGrass     = registerSlimeGrass(values, "sky_slime_grass");
    enderSlimeGrass   = registerSlimeGrass(values, "ender_slime_grass");
    ichorSlimeGrass   = registerSlimeGrass(values, "ichor_slime_grass");
    slimeGrass.put(DirtType.VANILLA, vanillaSlimeGrass);
    slimeGrass.put(DirtType.EARTH, earthSlimeGrass);
    slimeGrass.put(DirtType.SKY,   skySlimeGrass);
    slimeGrass.put(DirtType.ENDER, enderSlimeGrass);
    slimeGrass.put(DirtType.ICHOR, ichorSlimeGrass);
  }
  public static final EnumObject<FoliageType, SlimeGrassSeedItem> slimeGrassSeeds = ITEMS.registerEnum(FoliageType.values(), "slime_grass_seeds", (type, props) -> new SlimeGrassSeedItem(props, type));

  // wood
  public static final WoodBlockObject greenheart  = BLOCKS.registerWood("greenheart",  createSlimewood(MapColor.COLOR_LIGHT_GREEN, MapColor.COLOR_GREEN),     false);
  public static final WoodBlockObject skyroot     = BLOCKS.registerWood("skyroot",     createSlimewood(MapColor.COLOR_CYAN,        MapColor.TERRACOTTA_CYAN), false);
  public static final WoodBlockObject bloodshroom = BLOCKS.registerWood("bloodshroom", createSlimewood(MapColor.COLOR_RED,         MapColor.COLOR_ORANGE),    false);
  public static final WoodBlockObject enderbark   = BLOCKS.registerWood("enderbark",   createSlimewood(MapColor.COLOR_BLACK,       MapColor.COLOR_BLACK),     false);
  public static final ItemObject<SlimeRootsBlock> enderbarkRoots = BLOCKS.register("enderbark_roots",
    () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASS).strength(0.7F).randomTicks().sound(SoundType.MANGROVE_ROOTS)
      .noOcclusion().isSuffocating(TinkerModule::never).isViewBlocking((state, level, pos, box) -> false),
    SlimeRootsBlock::new, BLOCK_ITEM);
  public static final EnumObject<SlimeType, Block> slimyEnderbarkRoots = BLOCKS.registerEnum(SlimeType.values(), "enderbark_roots",
    type -> BlockBehaviour.Properties.of().mapColor(type.getMapColor()).strength(0.7F).sound(SoundType.MUDDY_MANGROVE_ROOTS).lightLevel(s -> type.getLightLevel()),
    (type, props) -> new Block(props), BLOCK_ITEM);

  // plants
  public static final EnumObject<FoliageType, SlimeTallGrassBlock> slimeFern = BLOCKS.registerEnum(FoliageType.values(), "slime_fern",
    TinkerWorld::plantProps, (type, props) -> new SlimeTallGrassBlock(props, type), BLOCK_ITEM);
  public static final EnumObject<FoliageType, SlimeTallGrassBlock> slimeTallGrass = BLOCKS.registerEnum(FoliageType.values(), "slime_tall_grass",
    TinkerWorld::plantProps, (type, props) -> new SlimeTallGrassBlock(props, type), BLOCK_ITEM);
  public static final EnumObject<FoliageType, FlowerPotBlock> pottedSlimeFern = BLOCKS.registerPottedEnum("slime_fern", slimeFern);

  // trees
  /** Saplings by foliage: tree saplings for earth and sky, a propagule for ender, fungus for blood and ichor */
  public static final EnumObject<FoliageType, Block> slimeSapling = new EnumObject.Builder<FoliageType, Block>(FoliageType.class)
    .putAll(BLOCKS.registerEnum(FoliageType.OVERWORLD, "slime_sapling", type -> saplingProps(type).randomTicks(),
      (type, props) -> new SlimeSaplingBlock(SlimeTree.forFoliage(type), props), TOOLTIP_BLOCK_ITEM))
    .put(FoliageType.BLOOD, BLOCKS.register("blood_slime_sapling", () -> saplingProps(FoliageType.BLOOD),
      props -> new SlimeFungusBlock(TinkerStructures.bloodSlimeFungus, slimeDirt.get(DirtType.ICHOR), props), TOOLTIP_BLOCK_ITEM))
    .put(FoliageType.ICHOR, BLOCKS.register("ichor_slime_sapling", () -> saplingProps(FoliageType.ICHOR),
      props -> new SlimeFungusBlock(TinkerStructures.ichorSlimeFungus, slimeDirt.get(DirtType.ICHOR), props), BLOCK_ITEM))
    .put(FoliageType.ENDER, BLOCKS.register("ender_slime_sapling", () -> saplingProps(FoliageType.ENDER).randomTicks(),
      props -> new SlimePropaguleBlock(SlimeTree.ENDER, props), TOOLTIP_BLOCK_ITEM))
    .build();
  public static final EnumObject<FoliageType, FlowerPotBlock> pottedSlimeSapling = BLOCKS.registerPottedEnum(FoliageType.values(), "slime_sapling", slimeSapling);
  public static final EnumObject<FoliageType, Block> slimeLeaves = new EnumObject.Builder<FoliageType, Block>(FoliageType.class)
    .putAll(BLOCKS.registerEnum(FoliageType.OVERWORLD, "slime_leaves", TinkerWorld::leavesProps, (type, props) -> new SlimeLeavesBlock(props, type), BLOCK_ITEM))
    .putAll(BLOCKS.registerEnum(FoliageType.NETHER, "slime_leaves",
      type -> builder(type.getMapColor(), SoundType.WART_BLOCK).strength(1.5F).isValidSpawn((state, level, pos, entity) -> false),
      (type, props) -> new Block(props), BLOCK_ITEM))
    .put(FoliageType.ENDER, BLOCKS.register("ender_slime_leaves", () -> leavesProps(FoliageType.ENDER),
      props -> new SlimePropaguleLeavesBlock(props, FoliageType.ENDER), BLOCK_ITEM))
    .build();

  // slime vines
  public static final ItemObject<SlimeVineBlock> skySlimeVine = BLOCKS.register("sky_slime_vine", () -> vineProps(SlimeType.SKY),
    props -> new SlimeVineBlock(props, SlimeType.SKY), BLOCK_ITEM);
  public static final ItemObject<SlimeVineBlock> enderSlimeVine = BLOCKS.register("ender_slime_vine", () -> vineProps(SlimeType.ENDER),
    props -> new SlimeVineBlock(props, SlimeType.ENDER), BLOCK_ITEM);

  // geodes
  public static final GeodeItemObject earthGeode = BLOCKS.registerGeode("earth_slime_crystal",
    new GeodeStyle(MapColor.COLOR_LIGHT_GREEN, Sounds.EARTH_CRYSTAL, Sounds.EARTH_CRYSTAL_CHIME.getSound(), Sounds.EARTH_CRYSTAL_CLUSTER, 3), UnaryOperator.identity());
  public static final GeodeItemObject skyGeode = BLOCKS.registerGeode("sky_slime_crystal",
    new GeodeStyle(MapColor.COLOR_BLUE, Sounds.SKY_CRYSTAL, Sounds.SKY_CRYSTAL_CHIME.getSound(), Sounds.SKY_CRYSTAL_CLUSTER, 0), UnaryOperator.identity());
  public static final GeodeItemObject ichorGeode = BLOCKS.registerGeode("ichor_slime_crystal",
    new GeodeStyle(MapColor.COLOR_ORANGE, Sounds.ICHOR_CRYSTAL, Sounds.ICHOR_CRYSTAL_CHIME.getSound(), Sounds.ICHOR_CRYSTAL_CLUSTER, 10), UnaryOperator.identity());
  public static final GeodeItemObject enderGeode = BLOCKS.registerGeode("ender_slime_crystal",
    new GeodeStyle(MapColor.COLOR_PURPLE, Sounds.ENDER_CRYSTAL, Sounds.ENDER_CRYSTAL_CHIME.getSound(), Sounds.ENDER_CRYSTAL_CLUSTER, 7), UnaryOperator.identity());
  // TODO(T-80): geode feature and biome keys (earth/sky/ichor/ender geode); 26.x replaced configured features

  // heads
  public static final EnumObject<TinkerHeadType, SkullBlock> heads = BLOCKS.registerEnumNoItem(TinkerHeadType.values(), "head",
    type -> headProps(), (type, props) -> type.isPiglin() ? new PiglinHeadBlock(type, props) : new SkullBlock(type, props));
  /** Wall heads drop and are named as their standing head, like vanilla wall skulls */
  public static final EnumObject<TinkerHeadType, WallSkullBlock> wallHeads = BLOCKS.registerEnumNoItem(TinkerHeadType.values(), "wall_head",
    type -> headProps().overrideLootTable(heads.get(type).getLootTable()).overrideDescription(heads.get(type).getDescriptionId()),
    (type, props) -> type.isPiglin() ? new PiglinWallHeadBlock(type, props) : new WallSkullBlock(type, props));
  /**
   * Head items: worn on the head, and the head's own mob sees the wearer half as well.
   * WHY components: 26.x item data replaces upstream's Forge LivingVisibilityEvent; the enderman mask is the
   * vanilla gaze_disguise_equipment tag (data, T-22b)
   */
  public static final EnumObject<TinkerHeadType, StandingAndWallBlockItem> headItems = ITEMS.registerEnum(TinkerHeadType.values(), "head",
    (type, props) -> new StandingAndWallBlockItem(heads.get(type), wallHeads.get(type), Direction.DOWN,
      props.useBlockDescriptionPrefix().rarity(Rarity.UNCOMMON).equippableUnswappable(EquipmentSlot.HEAD).loweredMobVisibility(type.getTypeKey())));
  // TODO(T-21e): entities without tools, particles; TODO(T-80): tool-wearing slimes, wanderer trade

  /** Registers one slime grass variant per foliage: nylium for nether foliage, grass otherwise */
  private static EnumObject<FoliageType, Block> registerSlimeGrass(FoliageType[] values, String name) {
    return BLOCKS.registerEnum(values, name,
      type -> builder(type.getMapColor(), SoundType.SLIME_BLOCK).strength(2.0f).requiresCorrectToolForDrops().randomTicks(),
      (type, props) -> type.isNether() ? new SlimeNyliumBlock(props, type) : new SlimeGrassBlock(props, type), TOOLTIP_BLOCK_ITEM);
  }

  /** Creates a wood variant properties function */
  private static Function<WoodVariant, BlockBehaviour.Properties> createSlimewood(MapColor planks, MapColor bark) {
    return type -> switch (type) {
      case WOOD -> BlockBehaviour.Properties.of().instrument(NoteBlockInstrument.BASS).mapColor(bark).sound(SoundType.WOOD).requiresCorrectToolForDrops();
      case LOG -> BlockBehaviour.Properties.of().instrument(NoteBlockInstrument.BASS)
        .mapColor(state -> state.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y ? planks : bark).sound(SoundType.WOOD).requiresCorrectToolForDrops();
      case PLANKS -> BlockBehaviour.Properties.of().instrument(NoteBlockInstrument.BASS).mapColor(planks).sound(SoundType.SLIME_BLOCK);
    };
  }

  /** Properties of ferns and tall grass of the given foliage */
  private static BlockBehaviour.Properties plantProps(FoliageType type) {
    BlockBehaviour.Properties properties = BlockBehaviour.Properties.of().mapColor(type.getMapColor());
    if (type.isNether()) {
      properties.sound(SoundType.ROOTS).offsetType(OffsetType.XZ);
    } else {
      properties.sound(SoundType.GRASS).offsetType(OffsetType.XYZ);
    }
    return properties.replaceable().instabreak().noCollision().pushReaction(PushReaction.POPPED);
  }

  /** Properties of saplings and fungus of the given foliage */
  private static BlockBehaviour.Properties saplingProps(FoliageType type) {
    return builder(type.getMapColor(), type.isNether() ? SoundType.FUNGUS : SoundType.GRASS).instabreak().noCollision().pushReaction(PushReaction.POPPED);
  }

  /** Properties of overworld and ender slime leaves */
  private static BlockBehaviour.Properties leavesProps(FoliageType type) {
    return builder(type.getMapColor(), SoundType.GRASS).strength(1.0f).randomTicks().noOcclusion().isValidSpawn((state, level, pos, entity) -> false)
      .isSuffocating(TinkerModule::never).isViewBlocking((state, level, pos, box) -> false).pushReaction(PushReaction.POPPED).isRedstoneConductor(TinkerModule::never);
  }

  /** Properties of slime vines */
  private static BlockBehaviour.Properties vineProps(SlimeType type) {
    return builder(type.getMapColor(), SoundType.GRASS).replaceable().strength(0.75F).noCollision().randomTicks().pushReaction(PushReaction.POPPED);
  }

  /**
   * Properties of standing and wall heads.
   * WHY noOcclusion: 26.3 vanilla heads set it; upstream copied 1.20 vanilla heads, which did not need it.
   * No note block instrument: 26.x instruments are a fixed enum, as upstream also noted
   */
  private static BlockBehaviour.Properties headProps() {
    return BlockBehaviour.Properties.of().strength(1.0F).pushReaction(PushReaction.POPPED).noOcclusion();
  }

  /** Properties shared by the metal clusters */
  private static BlockBehaviour.Properties clusterProps() {
    return BlockBehaviour.Properties.of().forceSolidOn().noOcclusion().randomTicks().strength(2.5f).requiresCorrectToolForDrops().pushReaction(PushReaction.POPPED);
  }

  @Override
  public void commonSetup() {
    // WHY Fabric's registry: replaces upstream's Forge getBlockPathType; mobs avoid congealed slime as they avoid honey
    congealedSlime.forEach(block -> LandPathTypeRegistry.register(block, PathType.STICKY_HONEY, null));
    // WHY Fabric's addValidBlock: heads use vanilla's skull block entity, which only accepts listed blocks (as signs, D-19)
    heads.forEach(BlockEntityTypes.SKULL::addValidBlock);
    wallHeads.forEach(BlockEntityTypes.SKULL::addValidBlock);
  }
}
