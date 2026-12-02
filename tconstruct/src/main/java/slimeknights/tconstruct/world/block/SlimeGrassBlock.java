package slimeknights.tconstruct.world.block;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LightEngine;
import org.jspecify.annotations.Nullable;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.world.TinkerWorld;

/**
 * Slime grass on one of the dirt types: spreads to matching dirt and grows slimy plants with bone meal.
 * Spreading follows vanilla 26.3 grass, reimplemented so slime grass picks the grass of the dirt it spreads to.
 */
public class SlimeGrassBlock extends SnowyBlock implements BonemealableBlock {
  /** Bone meal tries this many plant positions, as vanilla grass */
  private static final int BONEMEAL_ATTEMPTS = 128;
  /** Each 16 attempts reach one block further out */
  private static final int ATTEMPTS_PER_STEP = 16;
  /** One in this many plants is a sapling, when saplings are allowed */
  private static final int PLANT_CHOICES = 32;
  /** Plant choices below this (other than a sapling) grow a fern; the rest grow tall grass */
  private static final int FERN_CHOICES = 6;
  /** Grass needs this much light above it to spread, as vanilla grass */
  private static final int SPREAD_LIGHT = 9;
  private static final int SPREAD_ATTEMPTS = 4;
  /** Light dampening at or above this kills grass, as vanilla's maximum light level */
  private static final int MAX_LIGHT = 15;

  @Getter
  private final FoliageType foliageType;

  public SlimeGrassBlock(Properties properties, FoliageType foliageType) {
    super(properties);
    this.foliageType = foliageType;
  }

  /* Bonemeal interactions */

  @Override
  public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
    return level.getBlockState(pos.above()).isAir();
  }

  @Override
  public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
    return true;
  }

  @Override
  public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
    growGrass(level, random, pos, TinkerTags.Blocks.SLIMY_GRASS, foliageType, false, false);
  }

  /**
   * Shared logic to grow slimy grass from bonemeal, based on vanilla grass with slime plants.
   * @param level           Level instance
   * @param random          Random instance
   * @param pos             Position to grow
   * @param validBase       Tag of valid base blocks to grow on
   * @param foliageType     Foliage type to grow
   * @param includeSapling  If true, sapling may be grown
   * @param spread          If true, spreads foliage to relevant dirt blocks
   */
  public static void growGrass(ServerLevel level, RandomSource random, BlockPos pos, TagKey<Block> validBase, FoliageType foliageType, boolean includeSapling, boolean spread) {
    BlockPos up = pos.above();
    for (int attempt = 0; attempt < BONEMEAL_ATTEMPTS; attempt++) {
      BlockPos target = findTarget(level, random, up, attempt / ATTEMPTS_PER_STEP, validBase, foliageType, spread);
      if (target != null && level.isEmptyBlock(target)) {
        BlockState plantState = pickPlant(random, foliageType, includeSapling);
        if (plantState.canSurvive(level, target)) {
          level.setBlock(target, plantState, Block.UPDATE_ALL);
        }
      }
    }
  }

  /**
   * Walks randomly from the start for the given number of steps, spreading grass on the way if asked.
   * @return  Position to place a plant, or null if the walk stopped (blocked, spread, or off slimy ground)
   */
  private static @Nullable BlockPos findTarget(ServerLevel level, RandomSource random, BlockPos start, int steps, TagKey<Block> validBase, FoliageType foliageType, boolean spread) {
    BlockPos target = start;
    for (int step = 0; step < steps; step++) {
      target = target.offset(random.nextInt(3) - 1, (random.nextInt(3) - 1) * random.nextInt(3) / 2, random.nextInt(3) - 1);
      BlockPos below = target.below();
      BlockState belowState = level.getBlockState(below);
      // stop if opaque above
      if (level.getBlockState(target).isCollisionShapeFullBlock(level, target)) {
        return null;
      }
      // spread if requested; the walk ends here either way
      if (spread && TinkerWorld.allDirt.contains(belowState.getBlock())) {
        BlockState grassState = getStateFromDirt(belowState, foliageType);
        if (grassState != null) {
          level.setBlockAndUpdate(below, grassState);
        }
        return null;
      }
      // stop if not a valid base block
      if (!belowState.is(validBase)) {
        return null;
      }
    }
    return target;
  }

  /** Picks a fern, tall grass or (rarely) a sapling of the foliage type */
  private static BlockState pickPlant(RandomSource random, FoliageType foliageType, boolean includeSapling) {
    int plant = random.nextInt(PLANT_CHOICES);
    if (plant == 0 && includeSapling) {
      return TinkerWorld.slimeSapling.get(foliageType).defaultBlockState();
    }
    if (plant < FERN_CHOICES) {
      return TinkerWorld.slimeFern.get(foliageType).defaultBlockState();
    }
    return TinkerWorld.slimeTallGrass.get(foliageType).defaultBlockState();
  }

  /* Spreading */

  @Override
  protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
    // if this is no longer valid grass, destroy
    if (!canStayAlive(state, level, pos)) {
      level.setBlockAndUpdate(pos, getDirtState(state));
      return;
    }
    if (level.getMaxLocalRawBrightness(pos.above()) < SPREAD_LIGHT) {
      return;
    }
    for (int i = 0; i < SPREAD_ATTEMPTS; ++i) {
      BlockPos newGrass = pos.offset(random.nextInt(3) - 1, random.nextInt(5) - 3, random.nextInt(3) - 1);
      // WHY: replaces upstream's Forge isAreaLoaded; never load a chunk just to spread grass
      if (!level.isLoaded(newGrass)) {
        continue;
      }
      BlockState newState = getStateFromDirt(level.getBlockState(newGrass), foliageType);
      if (newState != null && canPropagate(newState, level, newGrass)) {
        level.setBlockAndUpdate(newGrass, newState.setValue(SNOWY, level.getBlockState(newGrass.above()).is(Blocks.SNOW)));
      }
    }
  }

  /** Checks if the position can be grass, as vanilla 26.3 grass: thin snow is fine, a full fluid or a dark block is not */
  static boolean canStayAlive(BlockState state, LevelReader level, BlockPos pos) {
    BlockPos above = pos.above();
    BlockState aboveState = level.getBlockState(above);
    if (aboveState.is(Blocks.SNOW) && aboveState.getValue(SnowLayerBlock.LAYERS) == 1) {
      return true;
    }
    if (aboveState.getFluidState().isFull()) {
      return false;
    }
    return LightEngine.getLightDampeningInto(state, aboveState, Direction.UP, aboveState.getLightDampening()) < MAX_LIGHT;
  }

  /** Checks if the grass at the given position can spread */
  private static boolean canPropagate(BlockState state, LevelReader level, BlockPos pos) {
    return canStayAlive(state, level, pos) && !level.getFluidState(pos.above()).is(FluidTags.WATER);
  }


  /* Helpers */

  /**
   * Checks if a slime plant or sapling may grow on the block: slime dirt or any slime grass.
   * WHY direct checks: upstream's plants used these blocks directly (Forge plant types are gone in 26.x).
   */
  public static boolean isSlimySoil(BlockState state) {
    Block block = state.getBlock();
    if (TinkerWorld.slimeDirt.contains(block)) {
      return true;
    }
    for (DirtType type : DirtType.values()) {
      if (TinkerWorld.slimeGrass.get(type).contains(block)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Gets the dirt state for the given grass state
   * @param grassState  Grass state
   * @return Dirt state
   */
  public static BlockState getDirtState(BlockState grassState) {
    Block block = grassState.getBlock();
    for (DirtType type : DirtType.values()) {
      if (TinkerWorld.slimeGrass.get(type).contains(block)) {
        return TinkerWorld.allDirt.get(type).defaultBlockState();
      }
    }
    // includes vanilla slime grass
    return Blocks.DIRT.defaultBlockState();
  }

  /**
   * Gets the grass state for this plus the given dirt state
   * @param dirtState  dirt state
   * @return Grass state, null if cannot spread there
   */
  public static @Nullable BlockState getStateFromDirt(BlockState dirtState, FoliageType foliageType) {
    Block block = dirtState.getBlock();
    for (DirtType type : DirtType.values()) {
      if (TinkerWorld.allDirt.get(type) == block) {
        return TinkerWorld.slimeGrass.get(type).get(foliageType).defaultBlockState();
      }
    }
    return null;
  }
}
