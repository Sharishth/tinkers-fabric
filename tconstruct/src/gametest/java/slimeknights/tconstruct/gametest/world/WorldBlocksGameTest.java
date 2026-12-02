package slimeknights.tconstruct.gametest.world;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.registry.LandPathTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.common.Sounds;
import slimeknights.tconstruct.common.registration.GeodeItemObject.BudSize;
import slimeknights.tconstruct.shared.block.SlimeType;
import slimeknights.tconstruct.world.TinkerWorld;

import java.util.List;

/** Checks T-21b world blocks: slime stickiness, congealed slime, geodes and registry names */
public class WorldBlocksGameTest {
  /** Piston position inside the test area; it pushes east into {@link #FRONT} */
  private static final BlockPos PISTON = new BlockPos(1, 2, 1);
  private static final BlockPos FRONT = PISTON.east();
  private static final BlockPos ABOVE_FRONT = FRONT.above();

  /**
   * Checks whether a piston pushing {@code front} also drags the block above it, using vanilla's own resolver.
   * @return  True if the block above moves with the front block
   */
  private static boolean dragsNeighbour(GameTestHelper helper, Block front, Block above) {
    helper.setBlock(FRONT, front);
    helper.setBlock(ABOVE_FRONT, above);
    PistonStructureResolver resolver = new PistonStructureResolver(helper.getLevel(), helper.absolutePos(PISTON), Direction.EAST, true);
    helper.assertTrue(resolver.resolve(), "piston can push " + front);
    return resolver.getToPush().contains(helper.absolutePos(ABOVE_FRONT));
  }

  @GameTest
  public void slimeStickinessFollowsUpstreamRules(GameTestHelper helper) {
    Block sky = TinkerWorld.slime.get(SlimeType.SKY);
    Block ichor = TinkerWorld.slime.get(SlimeType.ICHOR);
    Block ender = TinkerWorld.slime.get(SlimeType.ENDER);
    // sky sticks to anything
    helper.assertTrue(dragsNeighbour(helper, sky, Blocks.STONE), "sky slime drags stone");
    helper.assertTrue(dragsNeighbour(helper, sky, Blocks.HONEY_BLOCK), "sky slime drags honey");
    // ichor sticks to anything but itself
    helper.assertTrue(dragsNeighbour(helper, ichor, Blocks.STONE), "ichor slime drags stone");
    helper.assertFalse(dragsNeighbour(helper, ichor, ichor), "ichor slime does not stick to ichor slime");
    // ender only sticks to itself
    helper.assertFalse(dragsNeighbour(helper, ender, Blocks.STONE), "ender slime does not drag stone");
    helper.assertTrue(dragsNeighbour(helper, ender, ender), "ender slime sticks to ender slime");
    // vanilla pairs keep vanilla's rule
    helper.assertTrue(dragsNeighbour(helper, Blocks.SLIME_BLOCK, Blocks.STONE), "vanilla slime drags stone");
    helper.assertFalse(dragsNeighbour(helper, Blocks.SLIME_BLOCK, Blocks.HONEY_BLOCK), "vanilla slime and honey do not stick");
    helper.assertFalse(dragsNeighbour(helper, Blocks.STONE, Blocks.STONE), "stone is not sticky");
    helper.succeed();
  }

  @GameTest
  public void slimeBlocksBounceLikeVanillaSlime(GameTestHelper helper) {
    float vanilla = Blocks.SLIME_BLOCK.getBounceRestitution();
    for (SlimeType type : SlimeType.values()) {
      helper.assertValueEqual(TinkerWorld.slime.get(type).getBounceRestitution(), vanilla, type + " slime bounce");
      helper.assertValueEqual(TinkerWorld.congealedSlime.get(type).getBounceRestitution(), vanilla, type + " congealed slime bounce");
    }
    helper.succeed();
  }

  @GameTest
  public void congealedSlimeIsStickyToPathsAndSoftToFall(GameTestHelper helper) {
    BlockPos pos = new BlockPos(2, 1, 2);
    Block congealed = TinkerWorld.congealedSlime.get(SlimeType.SKY);
    helper.setBlock(pos, congealed);
    BlockState state = helper.getBlockState(pos);
    PathType pathType = LandPathTypeRegistry.getPathType(state, helper.getLevel(), helper.absolutePos(pos), false);
    helper.assertValueEqual(pathType, PathType.STICKY_HONEY, "congealed slime path type");
    helper.assertTrue(state.getCollisionShape(helper.getLevel(), helper.absolutePos(pos)).max(Direction.Axis.Y) < 1, "congealed slime is slightly lower than a full block");

    // a 20 block fall onto stone hurts; onto congealed slime it does not
    Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, pos.above());
    float health = zombie.getHealth();
    congealed.fallOn(helper.getLevel(), state, helper.absolutePos(pos), zombie, 20);
    helper.assertValueEqual(zombie.getHealth(), health, "health after falling on congealed slime");
    Blocks.STONE.fallOn(helper.getLevel(), Blocks.STONE.defaultBlockState(), helper.absolutePos(pos), zombie, 20);
    helper.assertTrue(zombie.getHealth() < health, "the same fall onto stone hurts, so the check above means something");
    helper.succeed();
  }

  @GameTest
  public void buddingCrystalGrowsBuds(GameTestHelper helper) {
    BlockPos pos = new BlockPos(3, 3, 3);
    helper.setBlock(pos, TinkerWorld.skyGeode.getBudding());
    BlockState budding = helper.getBlockState(pos);
    RandomSource random = RandomSource.create(TConstruct.MOD_ID.hashCode());
    // 1 in 5 random ticks grows a bud on a random side; enough ticks grow every side to a cluster
    for (int tick = 0; tick < 2000; tick++) {
      budding.randomTick(helper.getLevel(), helper.absolutePos(pos), random);
    }
    for (Direction side : Direction.values()) {
      BlockState grown = helper.getBlockState(pos.relative(side));
      helper.assertTrue(grown.is(TinkerWorld.skyGeode.getBud(BudSize.CLUSTER)), "side " + side + " grew a cluster, found " + grown);
      helper.assertValueEqual(grown.getValue(AmethystClusterBlock.FACING), side, "cluster faces away from the budding block");
    }
    helper.succeed();
  }

  @GameTest
  public void worldIdsMatchUpstream(GameTestHelper helper) {
    List<String> blocks = List.of(
      "cobalt_ore", "raw_cobalt_block", "steel_cluster", "cobalt_cluster", "knightmetal_cluster",
      "sky_slime", "ichor_slime", "ender_slime",
      "earth_congealed_slime", "sky_congealed_slime", "ichor_congealed_slime", "ender_congealed_slime",
      "earth_slime_crystal_block", "budding_earth_slime_crystal", "earth_slime_crystal_cluster",
      "small_earth_slime_crystal_bud", "medium_earth_slime_crystal_bud", "large_earth_slime_crystal_bud",
      "ender_slime_crystal_block", "large_ender_slime_crystal_bud");
    for (String id : blocks) {
      Identifier key = TConstruct.getResource(id);
      helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(key), "block " + key);
      helper.assertTrue(BuiltInRegistries.ITEM.containsKey(key), "block item " + key);
    }
    for (String id : List.of("raw_cobalt", "steel_shard", "cobalt_shard", "knightmetal_shard", "earth_slime_crystal", "ichor_slime_crystal")) {
      helper.assertTrue(BuiltInRegistries.ITEM.containsKey(TConstruct.getResource(id)), "item " + id);
    }
    for (Sounds sound : Sounds.values()) {
      helper.assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(sound.getSound().location()), "sound " + sound.getSound().location());
    }
    helper.assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(TConstruct.getResource("block.earth_crystal.chime")), "dotted sound id kept");
    helper.succeed();
  }
}
