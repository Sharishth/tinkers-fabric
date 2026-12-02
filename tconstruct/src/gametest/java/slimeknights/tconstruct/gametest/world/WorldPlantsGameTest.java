package slimeknights.tconstruct.gametest.world;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.MangrovePropaguleBlock;
import net.minecraft.world.level.block.state.BlockState;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.world.TinkerWorld;
import slimeknights.tconstruct.world.block.DirtType;
import slimeknights.tconstruct.world.block.FoliageType;
import slimeknights.tconstruct.world.block.SlimeGrassBlock;
import slimeknights.tconstruct.world.block.SlimePropaguleLeavesBlock;
import slimeknights.tconstruct.world.block.SlimeTallGrassBlock;

import java.util.List;

/** Checks T-21b part 2: slime soil, grass, plants, saplings, leaves and registry names */
public class WorldPlantsGameTest {
  private static final BlockPos GROUND = new BlockPos(2, 1, 2);

  @GameTest
  public void plantIdsMatchUpstream(GameTestHelper helper) {
    List<String> blocks = List.of(
      "earth_slime_dirt", "ender_slime_dirt",
      "earth_vanilla_slime_grass", "blood_ichor_slime_grass", "sky_earth_slime_grass",
      "greenheart_log", "skyroot_planks", "bloodshroom_wood", "enderbark_door",
      "enderbark_roots", "earth_enderbark_roots", "ichor_enderbark_roots",
      "earth_slime_fern", "blood_slime_tall_grass",
      "earth_slime_sapling", "sky_slime_sapling", "blood_slime_sapling", "ichor_slime_sapling", "ender_slime_sapling",
      "earth_slime_leaves", "ichor_slime_leaves", "blood_slime_leaves", "ender_slime_leaves",
      "sky_slime_vine", "ender_slime_vine");
    for (String id : blocks) {
      helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(TConstruct.getResource(id)), "block " + id);
      helper.assertTrue(BuiltInRegistries.ITEM.containsKey(TConstruct.getResource(id)), "block item " + id);
    }
    for (String id : List.of("potted_earth_slime_fern", "potted_ender_slime_sapling", "potted_blood_slime_sapling")) {
      helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(TConstruct.getResource(id)), "potted block " + id);
    }
    helper.assertTrue(BuiltInRegistries.ITEM.containsKey(TConstruct.getResource("ender_slime_grass_seeds")), "seeds item");
    helper.succeed();
  }

  @GameTest
  public void grassAndDirtMapToEachOther(GameTestHelper helper) {
    for (DirtType dirt : DirtType.values()) {
      for (FoliageType foliage : FoliageType.values()) {
        BlockState grass = SlimeGrassBlock.getStateFromDirt(TinkerWorld.allDirt.get(dirt).defaultBlockState(), foliage);
        helper.assertTrue(grass != null && grass.is(TinkerWorld.slimeGrass.get(dirt).get(foliage)), dirt + " dirt with " + foliage + " foliage");
        helper.assertValueEqual(SlimeGrassBlock.getDirtState(grass).getBlock(), TinkerWorld.allDirt.get(dirt), "grass reverts to its own dirt");
      }
    }
    helper.assertTrue(SlimeGrassBlock.getStateFromDirt(Blocks.STONE.defaultBlockState(), FoliageType.SKY) == null, "stone does not take grass");
    helper.succeed();
  }

  @GameTest
  public void coveredGrassDiesButNyliumSurvivesWater(GameTestHelper helper) {
    RandomSource random = RandomSource.create(1);
    // grass under a full block dies back to its own dirt
    BlockPos grassPos = GROUND;
    helper.setBlock(grassPos, TinkerWorld.earthSlimeGrass.get(FoliageType.SKY));
    helper.setBlock(grassPos.above(), Blocks.STONE);
    helper.getBlockState(grassPos).randomTick(helper.getLevel(), helper.absolutePos(grassPos), random);
    helper.assertBlockPresent(TinkerWorld.slimeDirt.get(DirtType.EARTH), grassPos);
    // grass under water dies; nylium only checks light, as upstream, so it stays
    BlockPos wetGrass = GROUND.east(2);
    BlockPos wetNylium = GROUND.east(4);
    helper.setBlock(wetGrass, TinkerWorld.skySlimeGrass.get(FoliageType.EARTH));
    helper.setBlock(wetGrass.above(), Blocks.WATER);
    helper.setBlock(wetNylium, TinkerWorld.skySlimeGrass.get(FoliageType.ICHOR));
    helper.setBlock(wetNylium.above(), Blocks.WATER);
    helper.getBlockState(wetGrass).randomTick(helper.getLevel(), helper.absolutePos(wetGrass), random);
    helper.getBlockState(wetNylium).randomTick(helper.getLevel(), helper.absolutePos(wetNylium), random);
    helper.assertBlockPresent(TinkerWorld.slimeDirt.get(DirtType.SKY), wetGrass);
    helper.assertBlockPresent(TinkerWorld.skySlimeGrass.get(FoliageType.ICHOR), wetNylium);
    helper.succeed();
  }

  @GameTest
  public void bonemealGrowsSlimePlants(GameTestHelper helper) {
    helper.setBlock(GROUND, TinkerWorld.earthSlimeGrass.get(FoliageType.EARTH));
    BlockState grass = helper.getBlockState(GROUND);
    SlimeGrassBlock block = (SlimeGrassBlock) grass.getBlock();
    helper.assertTrue(block.isValidBonemealTarget(helper.getLevel(), helper.absolutePos(GROUND), grass, BonemealSource.INTERACTION), "air above accepts bone meal");
    block.performBonemeal(helper.getLevel(), RandomSource.create(2), helper.absolutePos(GROUND), grass, BonemealSource.INTERACTION);
    // the first attempts target the block right above, so a plant must grow there
    BlockState plant = helper.getBlockState(GROUND.above());
    helper.assertTrue(plant.getBlock() instanceof SlimeTallGrassBlock tall && tall.getFoliageType() == FoliageType.EARTH, "earth slime plant above, found " + plant);
    helper.succeed();
  }

  @GameTest
  public void saplingsNeedSlimySoil(GameTestHelper helper) {
    BlockState sapling = TinkerWorld.slimeSapling.get(FoliageType.EARTH).defaultBlockState();
    helper.setBlock(GROUND, TinkerWorld.slimeDirt.get(DirtType.SKY));
    helper.assertTrue(sapling.canSurvive(helper.getLevel(), helper.absolutePos(GROUND.above())), "sapling lives on slime dirt");
    helper.setBlock(GROUND, Blocks.DIRT);
    helper.assertFalse(sapling.canSurvive(helper.getLevel(), helper.absolutePos(GROUND.above())), "sapling does not live on vanilla dirt");
    helper.succeed();
  }

  @GameTest
  public void slimeLeavesOnlyCountSlimeLeaves(GameTestHelper helper) {
    BlockPos leavesPos = new BlockPos(2, 2, 2);
    BlockPos neighbor = leavesPos.east();
    RandomSource random = RandomSource.create(3);
    // another slime leaf at distance 2 makes this one 3
    helper.setBlock(neighbor, TinkerWorld.slimeLeaves.get(FoliageType.SKY).defaultBlockState().setValue(LeavesBlock.DISTANCE, 2).setValue(LeavesBlock.PERSISTENT, true));
    helper.setBlock(leavesPos, TinkerWorld.slimeLeaves.get(FoliageType.EARTH).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
    helper.getBlockState(leavesPos).tick(helper.getLevel(), helper.absolutePos(leavesPos), random);
    helper.assertValueEqual(helper.getBlockState(leavesPos).getValue(LeavesBlock.DISTANCE), 3, "distance through slime leaves");
    // vanilla leaves pass nothing on, even at distance 1
    helper.setBlock(neighbor, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1).setValue(LeavesBlock.PERSISTENT, true));
    helper.getBlockState(leavesPos).tick(helper.getLevel(), helper.absolutePos(leavesPos), random);
    helper.assertValueEqual(helper.getBlockState(leavesPos).getValue(LeavesBlock.DISTANCE), LeavesBlock.DECAY_DISTANCE, "vanilla leaves do not hold slime leaves");
    helper.succeed();
  }

  @GameTest
  public void enderLeavesHangAPropagule(GameTestHelper helper) {
    BlockPos leavesPos = new BlockPos(2, 4, 2);
    helper.setBlock(leavesPos, TinkerWorld.slimeLeaves.get(FoliageType.ENDER).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
    BlockState leaves = helper.getBlockState(leavesPos);
    SlimePropaguleLeavesBlock block = (SlimePropaguleLeavesBlock) leaves.getBlock();
    helper.assertTrue(block.isValidBonemealTarget(helper.getLevel(), helper.absolutePos(leavesPos), leaves, BonemealSource.INTERACTION), "air below accepts bone meal");
    block.performBonemeal(helper.getLevel(), RandomSource.create(4), helper.absolutePos(leavesPos), leaves, BonemealSource.INTERACTION);
    BlockState propagule = helper.getBlockState(leavesPos.below());
    helper.assertTrue(propagule.is(TinkerWorld.slimeSapling.get(FoliageType.ENDER)), "ender propagule below, found " + propagule);
    helper.assertTrue(propagule.getValue(MangrovePropaguleBlock.HANGING), "propagule hangs");
    helper.assertValueEqual(propagule.getValue(MangrovePropaguleBlock.AGE), 0, "propagule starts young");
    helper.succeed();
  }
}
