package slimeknights.tconstruct.world;

import net.fabricmc.fabric.api.registry.LandPathTypeRegistry;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlimeBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathType;
import slimeknights.mantle.registration.object.EnumObject;
import slimeknights.mantle.registration.object.ItemObject;
import slimeknights.tconstruct.common.Sounds;
import slimeknights.tconstruct.common.TinkerModule;
import slimeknights.tconstruct.common.registration.GeodeItemObject;
import slimeknights.tconstruct.common.registration.GeodeItemObject.GeodeStyle;
import slimeknights.tconstruct.shared.block.SlimeType;
import slimeknights.tconstruct.world.block.CongealedSlimeBlock;
import slimeknights.tconstruct.world.block.CrystalClusterBlock;
import slimeknights.tconstruct.world.block.StickySlimeBlock;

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

  // TODO(T-21b): slime dirt, grass, seeds, slimewood, roots, plants, saplings, leaves, vines (next T-21b commit)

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

  // TODO(T-21b): heads (TinkerHeadType, skull blocks, head items) in the last T-21b commit
  // TODO(T-21e): entities without tools, particles; TODO(T-80): tool-wearing slimes, wanderer trade

  /** Properties shared by the metal clusters */
  private static BlockBehaviour.Properties clusterProps() {
    return BlockBehaviour.Properties.of().forceSolidOn().noOcclusion().randomTicks().strength(2.5f).requiresCorrectToolForDrops().pushReaction(PushReaction.POPPED);
  }

  @Override
  public void commonSetup() {
    // WHY Fabric's registry: replaces upstream's Forge getBlockPathType; mobs avoid congealed slime as they avoid honey
    congealedSlime.forEach(block -> LandPathTypeRegistry.register(block, PathType.STICKY_HONEY, null));
  }
}
