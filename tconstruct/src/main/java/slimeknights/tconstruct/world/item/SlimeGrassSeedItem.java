package slimeknights.tconstruct.world.item;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jspecify.annotations.Nullable;
import slimeknights.mantle.item.TooltipItem;
import slimeknights.tconstruct.world.TinkerWorld;
import slimeknights.tconstruct.world.block.DirtType;
import slimeknights.tconstruct.world.block.FoliageType;
import slimeknights.tconstruct.world.block.SlimeVineBlock;
import slimeknights.tconstruct.world.block.SlimeVineBlock.VineStage;

/** Seeds that turn dirt into slime grass of their foliage, and (sky and ender) vines into slime vines */
public class SlimeGrassSeedItem extends TooltipItem {
  private final FoliageType foliage;

  public SlimeGrassSeedItem(Properties properties, FoliageType foliage) {
    super(properties);
    this.foliage = foliage;
  }

  /** Gets the dirt type of the given block, null if it is no dirt slime grass can grow on */
  private static @Nullable DirtType getDirtType(Block block) {
    for (DirtType type : DirtType.values()) {
      if (TinkerWorld.allDirt.get(type) == block) {
        return type;
      }
    }
    return null;
  }

  /** Gets the vines associated with these seeds */
  private @Nullable Block getVines() {
    return switch (foliage) {
      case SKY -> TinkerWorld.skySlimeVine.get();
      case ENDER -> TinkerWorld.enderSlimeVine.get();
      default -> null;
    };
  }

  @Override
  public InteractionResult useOn(UseOnContext context) {
    BlockPos pos = context.getClickedPos();
    Level level = context.getLevel();
    BlockState newState = convert(level.getBlockState(pos));
    if (newState == null) {
      return InteractionResult.PASS;
    }
    if (!level.isClientSide()) {
      level.setBlockAndUpdate(pos, newState);
      level.playSound(null, pos, newState.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1.0f, 1.0f);
      Player player = context.getPlayer();
      if (player == null || !player.isCreative()) {
        context.getItemInHand().shrink(1);
      }
    }
    return InteractionResult.SUCCESS;
  }

  /** Gets the block the clicked block becomes: slime vines first, then slime grass; null if neither applies */
  private @Nullable BlockState convert(BlockState state) {
    if (state.is(Blocks.VINE)) {
      Block slimyVines = getVines();
      if (slimyVines != null) {
        // copy over the directions
        BlockState vines = slimyVines.defaultBlockState().setValue(SlimeVineBlock.STAGE, VineStage.START);
        for (BooleanProperty prop : VineBlock.PROPERTY_BY_DIRECTION.values()) {
          if (state.getValue(prop)) {
            vines = vines.setValue(prop, true);
          }
        }
        return vines;
      }
    }
    DirtType type = getDirtType(state.getBlock());
    return type != null ? TinkerWorld.slimeGrass.get(type).get(foliage).defaultBlockState() : null;
  }
}
