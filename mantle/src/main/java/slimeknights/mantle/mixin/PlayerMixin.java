package slimeknights.mantle.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import slimeknights.mantle.MantleEvents;

/**
 * Keeps soulbound stacks when a player's inventory drops on death.
 * WHY: Fabric has no event for a player's death drops; vanilla calls Inventory.dropAll from dropEquipment only
 * without keep inventory, after removing vanishing curse items, so wrapping that call matches upstream's timing.
 */
@Mixin(Player.class)
abstract class PlayerMixin {
  /** Runs vanilla's drop with soulbound stacks taken out */
  @WrapOperation(method = "dropEquipment", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;dropAll()V"))
  private void mantle$keepSoulbound(Inventory inventory, Operation<Void> original) {
    MantleEvents.dropAllExceptSoulbound((Player) (Object) this, inventory, () -> original.call(inventory));
  }
}
