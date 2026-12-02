package slimeknights.mantle.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import slimeknights.mantle.util.TranslationHelper;

import java.util.function.Consumer;

/**
 * Item with automatic tooltip support.
 * Shows the lines of {@code <description id>.tooltip} when that key is translated.
 */
public class TooltipItem extends Item {
  public TooltipItem(Properties properties) {
    super(properties);
  }

  // WHY suppressed: 26.3 deprecates appendHoverText in favour of tooltip components, but vanilla's own items
  // (smithing templates, disc fragments) still override it; a component per item would only show a translation
  @SuppressWarnings("deprecation")
  @Override
  public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
    TranslationHelper.addOptionalTooltip(stack, tooltip);
    super.appendHoverText(stack, context, display, tooltip, flag);
  }
}
