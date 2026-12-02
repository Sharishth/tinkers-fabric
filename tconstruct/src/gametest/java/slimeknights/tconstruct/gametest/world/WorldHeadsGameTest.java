package slimeknights.tconstruct.gametest.world;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.MobVisibility;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.world.TinkerHeadType;
import slimeknights.tconstruct.world.TinkerWorld;
import slimeknights.tconstruct.world.block.PiglinHeadBlock;

/** Checks Tinkers heads: ids, skull type names, block entity, wall variants and item components (T-21b part 3) */
public class WorldHeadsGameTest {
  @GameTest
  public void headsAreRegisteredUnderUpstreamIds(GameTestHelper helper) {
    for (TinkerHeadType type : TinkerHeadType.values()) {
      String name = type.getSerializedName();
      helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(TConstruct.getResource(name + "_head")), "head block " + name);
      helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(TConstruct.getResource(name + "_wall_head")), "wall head block " + name);
      helper.assertTrue(BuiltInRegistries.ITEM.containsKey(TConstruct.getResource(name + "_head")), "head item " + name);
      helper.assertTrue(SkullBlock.Type.TYPES.get(name) == type, "skull type name " + name + " resolves to the Tinkers type");
    }
    helper.assertValueEqual(TinkerHeadType.BLAZE.getType(), EntityTypes.BLAZE, "blaze head mob");
    helper.assertTrue(TinkerHeadType.fromEntityType(EntityTypes.ZOMBIFIED_PIGLIN) == TinkerHeadType.ZOMBIFIED_PIGLIN, "head type from mob");
    helper.assertTrue(TinkerWorld.heads.get(TinkerHeadType.PIGLIN_BRUTE) instanceof PiglinHeadBlock, "piglin heads use the piglin block");
    helper.succeed();
  }

  @GameTest
  public void headsGetSkullBlockEntities(GameTestHelper helper) {
    BlockPos pos = new BlockPos(1, 2, 1);
    for (TinkerHeadType type : TinkerHeadType.values()) {
      helper.assertTrue(BlockEntityTypes.SKULL.isValid(TinkerWorld.heads.get(type).defaultBlockState()), "skull BE accepts head " + type);
      helper.assertTrue(BlockEntityTypes.SKULL.isValid(TinkerWorld.wallHeads.get(type).defaultBlockState()), "skull BE accepts wall head " + type);
    }
    helper.setBlock(pos, TinkerWorld.heads.get(TinkerHeadType.ENDERMAN));
    helper.assertTrue(helper.getBlockEntity(pos, SkullBlockEntity.class) != null, "a placed head has a skull block entity");
    helper.succeed();
  }

  @GameTest
  public void wallHeadsDropAndNameAsTheirHead(GameTestHelper helper) {
    for (TinkerHeadType type : TinkerHeadType.values()) {
      helper.assertValueEqual(TinkerWorld.wallHeads.get(type).getLootTable(), TinkerWorld.heads.get(type).getLootTable(), "wall head loot " + type);
      helper.assertValueEqual(TinkerWorld.wallHeads.get(type).getDescriptionId(), TinkerWorld.heads.get(type).getDescriptionId(), "wall head name " + type);
    }
    helper.succeed();
  }

  @GameTest
  public void headItemsAreWornAndHideFromTheirMob(GameTestHelper helper) {
    for (TinkerHeadType type : TinkerHeadType.values()) {
      ItemStack stack = new ItemStack(TinkerWorld.headItems.get(type));
      Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
      helper.assertTrue(equippable != null && equippable.slot() == EquipmentSlot.HEAD, "head item worn on the head: " + type);
      MobVisibility visibility = stack.get(DataComponents.MOB_VISIBILITY);
      helper.assertTrue(visibility != null && visibility.targetingEntityTypes().stream().anyMatch(holder -> holder.is(type.getTypeKey())),
        "head lowers visibility for its own mob: " + type);
      // upstream halved visibility for the matching mob
      helper.assertValueEqual(visibility.visibility(), 0.5f, "visibility multiplier " + type);
      helper.assertValueEqual(stack.getItem().getDescriptionId(), TinkerWorld.heads.get(type).getDescriptionId(), "item named as its block " + type);
    }
    helper.succeed();
  }
}
