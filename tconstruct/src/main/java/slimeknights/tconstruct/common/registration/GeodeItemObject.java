package slimeknights.tconstruct.common.registration;

import lombok.Getter;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import slimeknights.mantle.registration.deferred.BlockDeferredRegister;
import slimeknights.mantle.registration.deferred.RegistryObject;
import slimeknights.mantle.registration.object.ItemObject;
import slimeknights.tconstruct.world.block.BuddingCrystalBlock;
import slimeknights.tconstruct.world.block.CrystalBlock;
import slimeknights.tconstruct.world.block.CrystalClusterBlock;

import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;

/** Item object for geode related blocks. The object itself resolves to the shard item */
public class GeodeItemObject extends ItemObject<Item> {
  /** Cluster height and width, same as vanilla amethyst; buds use smaller heights */
  private static final float CLUSTER_WIDTH = 3;

  private final Supplier<? extends Block> block;
  private final Supplier<? extends Block> budding;
  private final Supplier<? extends Block> cluster;
  private final Supplier<? extends Block> smallBud;
  private final Supplier<? extends Block> mediumBud;
  private final Supplier<? extends Block> largeBud;

  /**
   * Registers every block of the geode; called by {@link BlockDeferredRegisterExtension#registerGeode}.
   * @param shard  Registered shard item, named after the geode
   * @param register  Register for the blocks
   * @param style     Map color, sounds and light of the geode
   * @param itemProps Applied to the properties of each block item
   */
  public GeodeItemObject(RegistryObject<? extends Item> shard, BlockDeferredRegister register, GeodeStyle style, UnaryOperator<Item.Properties> itemProps) {
    super(shard);
    String name = shard.getId().getPath();
    BiFunction<Block, Item.Properties, BlockItem> blockItem = (b, props) -> new BlockItem(b, itemProps.apply(props));
    ToIntFunction<BlockState> crystalLight = style.light(0);
    SoundEvent chime = style.chimeSound();
    block = register.register(name + "_block", () -> style.solidProps(crystalLight), props -> new CrystalBlock(chime, props), blockItem);
    budding = register.register("budding_" + name, () -> style.solidProps(crystalLight).randomTicks().pushReaction(PushReaction.POPPED),
                                props -> new BuddingCrystalBlock(this, chime, props), blockItem);
    cluster   = registerBud(register, "%s_cluster", name, style, BudSize.CLUSTER, blockItem);
    smallBud  = registerBud(register, "small_%s_bud", name, style, BudSize.SMALL, blockItem);
    mediumBud = registerBud(register, "medium_%s_bud", name, style, BudSize.MEDIUM, blockItem);
    largeBud  = registerBud(register, "large_%s_bud", name, style, BudSize.LARGE, blockItem);
  }

  /** Registers one bud or cluster block; heights 3, 4, 5 for buds and 7 for the cluster as upstream */
  private static Supplier<? extends Block> registerBud(BlockDeferredRegister register, String format, String name, GeodeStyle style, BudSize size, BiFunction<Block, Item.Properties, BlockItem> blockItem) {
    return register.register(String.format(Locale.ROOT, format, name), () -> style.budProps(size),
                             props -> new CrystalClusterBlock(style.chimeSound(), size.getHeight(), CLUSTER_WIDTH, props), blockItem);
  }

  /** Gets the block form of this */
  public Block getBlock() {
    return block.get();
  }

  /** Gets the budding form of the crystal */
  public Block getBudding() {
    return budding.get();
  }

  /** Gets a specific size of bud */
  public Block getBud(BudSize size) {
    return switch (size) {
      case SMALL -> smallBud.get();
      case MEDIUM -> mediumBud.get();
      case LARGE -> largeBud.get();
      case CLUSTER -> cluster.get();
    };
  }

  /**
   * Look of a geode: map color, sounds and light.
   * @param color          Map color of every block
   * @param blockSound     Sound of the block and budding block
   * @param chimeSound     Sound played when a projectile hits a crystal
   * @param clusterSounds  Sound of each bud size
   * @param baseLight      Light level added to every block, capped at 15
   */
  public record GeodeStyle(MapColor color, SoundType blockSound, SoundEvent chimeSound, Map<BudSize, SoundType> clusterSounds, int baseLight) {
    /** Light function for the given extra light, so crystals can glow */
    ToIntFunction<BlockState> light(int extra) {
      int calculated = Math.min(extra + baseLight, 15);
      return state -> calculated;
    }

    /** Properties of the crystal block and budding block */
    BlockBehaviour.Properties solidProps(ToIntFunction<BlockState> light) {
      return BlockBehaviour.Properties.of().mapColor(color).lightLevel(light).strength(1.5F).sound(blockSound).requiresCorrectToolForDrops();
    }

    /** Properties of a bud or cluster of the given size */
    BlockBehaviour.Properties budProps(BudSize size) {
      return BlockBehaviour.Properties.of().mapColor(color).forceSolidOn().noOcclusion().randomTicks().strength(1.5F)
        .requiresCorrectToolForDrops().pushReaction(PushReaction.POPPED)
        .lightLevel(light(size.getExtraLight())).sound(clusterSounds.get(size));
    }
  }

  /** Variants for the bud */
  public enum BudSize {
    SMALL(3, 1),
    MEDIUM(4, 2),
    LARGE(5, 4),
    CLUSTER(7, 5);

    public static final BudSize[] SIZES = {SMALL, MEDIUM, LARGE};

    @Getter
    private final String name = name().toLowerCase(Locale.ROOT);
    @Getter
    private final int size = ordinal() + 1;
    /** Block height of this bud, as given to the cluster block */
    @Getter
    private final float height;
    /** Light added on top of the geode's base light */
    @Getter
    private final int extraLight;

    BudSize(float height, int extraLight) {
      this.height = height;
      this.extraLight = extraLight;
    }

    /** Gets the next bud size */
    public BudSize getNext() {
      return switch (this) {
        case SMALL -> MEDIUM;
        case MEDIUM -> LARGE;
        case LARGE -> CLUSTER;
        // as upstream; growth only asks SIZES, so a cluster never grows
        case CLUSTER -> SMALL;
      };
    }
  }
}
