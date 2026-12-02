package slimeknights.mantle;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import org.jetbrains.annotations.ApiStatus.Internal;
import slimeknights.mantle.datagen.MantleTags;
import slimeknights.mantle.registration.deferred.RegistryObject;
import slimeknights.mantle.registration.deferred.SynchronizedDeferredRegister;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles events for any Mantle driven logic: soulbound items.
 * Soulbound stacks stay in their slot when a player dies without keep inventory, and move to the respawned player.
 * WHY a mixin and not an event: Fabric has no event for a player's death drops; {@code mixin/PlayerMixin} wraps the
 * inventory drop in Player.dropEquipment and calls {@link #dropAllExceptSoulbound} (D-08).
 */
public class MantleEvents {
  /** Register for Mantle's data components */
  private static final SynchronizedDeferredRegister<DataComponentType<?>> COMPONENTS = SynchronizedDeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Mantle.modId);

  /* Soulbound */
  /**
   * Inventory slot a soulbound stack returns to, set when its player dies and removed once the respawned player has it.
   * WHY a saved component: replaces upstream's "mantle_soulbound" NBT int; a player saved while dead must keep the mark.
   */
  public static final RegistryObject<DataComponentType<Integer>> SOULBOUND_SLOT = COMPONENTS.register("soulbound_slot",
    () -> DataComponentType.<Integer>builder().persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

  /** Decides if a stack stays with its player on death */
  @FunctionalInterface
  public interface SoulboundCheck {
    /**
     * Checks a stack of a dying player.
     * @param player  Player dying without keep inventory
     * @param stack   Stack in the slot, not empty
     * @param slot    Inventory slot of the stack, including armor and offhand
     * @return  True to keep the stack
     */
    boolean isSoulbound(ServerPlayer player, ItemStack stack, int slot);
  }

  /**
   * Lets mods make stacks soulbound for their own reasons; upstream mods set the slot NBT in LivingDeathEvent instead.
   * Items in {@link MantleTags.Items#SOULBOUND} are always soulbound. A stack is kept if any listener returns true.
   */
  public static final Event<SoulboundCheck> SOULBOUND = EventFactory.createArrayBacked(SoulboundCheck.class, listeners -> (player, stack, slot) -> {
    for (SoulboundCheck listener : listeners) {
      if (listener.isSoulbound(player, stack, slot)) {
        return true;
      }
    }
    return false;
  });

  private MantleEvents() {}

  /** Registers the soulbound component and the respawn listener; call once from the common entrypoint */
  public static void init() {
    COMPONENTS.register();
    ServerPlayerEvents.COPY_FROM.register(MantleEvents::restoreSoulbound);
  }

  /** Checks if the stack stays with the player on death */
  private static boolean isSoulbound(ServerPlayer player, ItemStack stack, int slot) {
    return stack.is(MantleTags.Items.SOULBOUND) || SOULBOUND.invoker().isSoulbound(player, stack, slot);
  }

  /**
   * Drops the inventory of a dying player, keeping soulbound stacks in their slots.
   * Called by the player mixin in place of Inventory.dropAll, which vanilla only calls without keep inventory.
   * @param player     Dying player
   * @param inventory  Inventory of the player
   * @param dropAll    Vanilla's drop of the whole inventory
   */
  @Internal
  public static void dropAllExceptSoulbound(Player player, Inventory inventory, Runnable dropAll) {
    // only real players: fake players never respawn
    if (!(player instanceof ServerPlayer serverPlayer) || player instanceof FakePlayer) {
      dropAll.run();
      return;
    }
    // take soulbound stacks out so the drop skips them
    List<SlotStack> kept = new ArrayList<>();
    for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
      ItemStack stack = inventory.getItem(slot);
      if (!stack.isEmpty() && isSoulbound(serverPlayer, stack, slot)) {
        stack.set(SOULBOUND_SLOT.get(), slot);
        kept.add(new SlotStack(slot, stack));
        inventory.setItem(slot, ItemStack.EMPTY);
      }
    }
    dropAll.run();
    // put them back; the mark stays for the respawned player
    for (SlotStack entry : kept) {
      if (inventory.getItem(entry.slot).isEmpty()) {
        inventory.setItem(entry.slot, entry.stack);
      } else {
        // another mod kept something in the slot
        giveOrDrop(serverPlayer, entry.stack);
      }
    }
  }

  /**
   * Moves soulbound stacks from the dead player to the respawned one.
   * Runs from Fabric's COPY_FROM, after vanilla copied what keep inventory allows.
   */
  private static void restoreSoulbound(ServerPlayer original, ServerPlayer clone, boolean alive) {
    // returning from the end, keep inventory, and spectators already have their inventory
    if (alive || original.isSpectator() || clone.level().getGameRules().get(GameRules.KEEP_INVENTORY)) {
      return;
    }
    Inventory originalInv = original.getInventory();
    Inventory cloneInv = clone.getInventory();
    int size = Math.min(originalInv.getContainerSize(), cloneInv.getContainerSize());
    // stacks whose slot is taken wait until every stack had its own slot, so they don't take someone else's
    List<ItemStack> takenSlot = new ArrayList<>();
    for (int slot = 0; slot < size; slot++) {
      ItemStack stack = originalInv.getItem(slot);
      if (stack.isEmpty() || stack.remove(SOULBOUND_SLOT.get()) == null) {
        continue;
      }
      originalInv.setItem(slot, ItemStack.EMPTY);
      if (cloneInv.getItem(slot).isEmpty()) {
        cloneInv.setItem(slot, stack);
      } else {
        takenSlot.add(stack);
      }
    }
    for (ItemStack stack : takenSlot) {
      giveOrDrop(clone, stack);
    }
  }

  /** Adds the stack to the inventory, dropping it if there is no room; a dropped stack loses its soulbound mark */
  private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
    if (!player.getInventory().add(stack)) {
      // should never happen, but better to be safe; without the mark it stacks like any other item
      stack.remove(SOULBOUND_SLOT.get());
      player.drop(stack, false, Prediction.SERVER_ONLY);
    }
  }

  /** A stack and the slot it was taken from */
  private record SlotStack(int slot, ItemStack stack) {}
}
