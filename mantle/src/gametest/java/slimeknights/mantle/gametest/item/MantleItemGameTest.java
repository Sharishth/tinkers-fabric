package slimeknights.mantle.gametest.item;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import slimeknights.mantle.gametest.registration.RegistrationTestContent;
import slimeknights.mantle.item.EdibleItem;

import java.util.ArrayList;
import java.util.List;

/** Checks Mantle's tooltip and food items on registered test content (T-21a) */
public class MantleItemGameTest {
  /** Collects the lines an item adds to its tooltip, the way vanilla builds it */
  @SuppressWarnings("deprecation")  // the call vanilla makes; see TooltipItem for why the method is still used
  private static List<Component> hoverText(ItemStack stack) {
    List<Component> lines = new ArrayList<>();
    stack.getItem().appendHoverText(stack, Item.TooltipContext.EMPTY, TooltipDisplay.DEFAULT, lines::add, TooltipFlag.NORMAL);
    return lines;
  }

  /** Gets the plain text of the item's tooltip lines */
  private static List<String> hoverLines(ItemStack stack) {
    return hoverText(stack).stream().map(Component::getString).toList();
  }

  /** Checks every line is gray, like upstream's tooltip lines */
  private static void assertGray(GameTestHelper helper, ItemStack stack) {
    TextColor gray = TextColor.fromLegacyFormat(ChatFormatting.GRAY);
    for (Component line : hoverText(stack)) {
      helper.assertValueEqual(line.getStyle().getColor(), gray, "tooltip line color");
    }
  }

  @GameTest
  public void tooltipItemShowsEachTranslatedLine(GameTestHelper helper) {
    // the server's language includes mod en_us files, as the tooltip keys below come from the test mod
    ItemStack stack = new ItemStack(RegistrationTestContent.TOOLTIP_ITEM.get());
    helper.assertValueEqual(hoverLines(stack), List.of("First line", "Second line"), "tooltip item lines");
    assertGray(helper, stack);
    helper.succeed();
  }

  @GameTest
  public void blockTooltipItemShowsItsBlockKey(GameTestHelper helper) {
    ItemStack stack = new ItemStack(RegistrationTestContent.TOOLTIP_BLOCK.get());
    helper.assertTrue(stack.getItem() instanceof BlockItem, "tooltip block has a block item");
    helper.assertValueEqual(hoverLines(stack), List.of("Block line"), "block tooltip lines (block. key)");
    helper.succeed();
  }

  @GameTest
  public void edibleItemListsEffectsAndNoMissingTooltip(GameTestHelper helper) {
    ItemStack stack = new ItemStack(RegistrationTestContent.EDIBLE_ITEM.get());
    helper.assertTrue(stack.has(DataComponents.FOOD), "edible item keeps its food component");
    // no .tooltip translation exists, so only the effect name is added
    String speed = Component.translatable(MobEffects.SPEED.value().getDescriptionId()).getString();
    helper.assertValueEqual(hoverLines(stack), List.of(speed), "edible item lines");
    assertGray(helper, stack);
    // the food-only constructor uses vanilla's default consumable: edible, but no effects to list
    ItemStack plainFood = new ItemStack(RegistrationTestContent.PLAIN_FOOD.get());
    helper.assertTrue(plainFood.has(DataComponents.FOOD) && plainFood.has(DataComponents.CONSUMABLE), "plain food is edible");
    helper.assertValueEqual(hoverLines(plainFood), List.of(), "plain food lines");
    helper.succeed();
  }

  @GameTest
  public void effectNamesNeedAConsumable(GameTestHelper helper) {
    // a plain stack has no consumable component, so nothing is listed
    List<Component> lines = new ArrayList<>();
    EdibleItem.addEffectNames(new ItemStack(RegistrationTestContent.PLAIN_ITEM.get()), lines::add);
    helper.assertTrue(lines.isEmpty(), "plain item lists no effects");
    helper.succeed();
  }
}
