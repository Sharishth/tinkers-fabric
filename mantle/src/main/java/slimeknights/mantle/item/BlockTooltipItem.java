package slimeknights.mantle.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;
import slimeknights.mantle.util.TranslationHelper;

import java.util.function.Consumer;

/**
 * Block item with automatic tooltip support.
 * Shows the lines of {@code <description id>.tooltip} after the default block item lines.
 */
public class BlockTooltipItem extends BlockItem {
  public BlockTooltipItem(Block block, Item.Properties properties) {
    super(block, properties);
  }

  // WHY suppressed: 26.3 deprecates appendHoverText in favour of tooltip components, but vanilla's own items
  // (smithing templates, disc fragments) still override it; a component per item would only show a translation
  @SuppressWarnings("deprecation")
  @Override
  public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
    super.appendHoverText(stack, context, display, tooltip, flag);
    TranslationHelper.addOptionalTooltip(stack, tooltip);
  }
}
