package slimeknights.mantle.gametest.event;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import slimeknights.mantle.MantleEvents;

/** Registers a soulbound listener for the event GameTests, the way Tinkers' soulbound modifier will */
public class EventTestContent implements ModInitializer {
  /** Custom name that makes a stack soulbound through the event; nothing else in the game uses it */
  public static final String SOULBOUND_NAME = "mantle_test_soulbound";

  /** Creates a copy of the stack named so the test listener keeps it */
  public static ItemStack soulboundByEvent(ItemStack stack) {
    stack.set(DataComponents.CUSTOM_NAME, Component.literal(SOULBOUND_NAME));
    return stack;
  }

  @Override
  public void onInitialize() {
    MantleEvents.SOULBOUND.register((player, stack, slot) -> {
      Component name = stack.get(DataComponents.CUSTOM_NAME);
      return name != null && SOULBOUND_NAME.equals(name.getString());
    });
  }
}
