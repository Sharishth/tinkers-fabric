package slimeknights.mantle.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ConsumeEffect;
import slimeknights.mantle.util.TranslationHelper;

import java.util.function.Consumer;

/**
 * Food item that lists the effects it applies in its tooltip.
 * WHY: vanilla 26.3 tooltips show potion and suspicious stew effects, but not the effects a food applies.
 */
public class EdibleItem extends Item {
  /**
   * Creates the item with the given food and how it is eaten.
   * WHY food is a parameter: 26.x binds item components only after registration, so upstream's
   * "must set food" check cannot run in the constructor; taking the food makes it impossible to forget.
   * @param food        Nutrition and saturation
   * @param consumable  How it is eaten, including status effects, for example from {@code Consumables.defaultFood()}
   * @param properties  Item properties from the register factory
   */
  public EdibleItem(FoodProperties food, Consumable consumable, Item.Properties properties) {
    super(properties.food(food, consumable));
  }

  /**
   * Creates the item with the given food, eaten like vanilla food with no effects.
   * @param food        Nutrition and saturation
   * @param properties  Item properties from the register factory
   */
  public EdibleItem(FoodProperties food, Item.Properties properties) {
    super(properties.food(food));
  }

  // WHY this deprecated hook: see TooltipItem; vanilla's own items still override it in 26.3.
  // javac warns on the override itself, even without a super call (VS Code calls this suppression unnecessary)
  @SuppressWarnings("deprecation")
  @Override
  public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
    TranslationHelper.addOptionalTooltip(stack, tooltip);
    addEffectNames(stack, tooltip);
  }

  /**
   * Adds the name of every status effect the stack applies when eaten, as upstream did (no level or duration).
   * @param stack    Stack to describe
   * @param tooltip  Tooltip line consumer
   */
  public static void addEffectNames(ItemStack stack, Consumer<Component> tooltip) {
    Consumable consumable = stack.get(DataComponents.CONSUMABLE);
    if (consumable == null) {
      return;
    }
    for (ConsumeEffect effect : consumable.onConsumeEffects()) {
      if (effect instanceof ApplyStatusEffectsConsumeEffect statusEffects) {
        for (MobEffectInstance instance : statusEffects.effects()) {
          tooltip.accept(Component.translatable(instance.getDescriptionId()).withStyle(ChatFormatting.GRAY));
        }
      }
    }
  }
}
