package slimeknights.mantle.util;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import slimeknights.mantle.Mantle;

/**
 * Logic to handle offhand having its own cooldown.
 * WHY a data attachment: replaces upstream's Forge capability. Like the capability it is not saved and a respawned
 * player starts fresh; client and server players each have their own tracker.
 */
public class OffhandCooldownTracker {
  public static final Identifier KEY = Mantle.getResource("offhand_cooldown");
  /** Ticks of vanilla's attack cooldown, the scale for {@link #applyCooldown(Player, float, int)} */
  public static final int VANILLA_COOLDOWN = 20;
  /** Attachment holding the tracker of each player; transient, so neither saved nor synced */
  private static final AttachmentType<OffhandCooldownTracker> ATTACHMENT = AttachmentRegistry.create(KEY);

  /** Player receiving cooldowns */
  private final Player player;
  /** Scale of the last cooldown */
  private int lastCooldown = 0;
  /** Time in ticks when the player can next attack for full power */
  private int attackReady = 0;

  private OffhandCooldownTracker(Player player) {
    this.player = player;
  }

  /**
   * Registers the attachment type; call once from the common entrypoint, before any player exists.
   * WHY empty: calling it loads the class, whose static initializer creates the attachment type.
   */
  public static void init() {}

  /**
   * Applies the given amount of cooldown
   * @param cooldown  Cooldown in ticks
   */
  public void applyCooldown(int cooldown) {
    this.lastCooldown = cooldown;
    this.attackReady = player.tickCount + cooldown;
  }

  /**
   * Returns a number from 0 to 1 denoting the current cooldown amount, akin to {@link Player#getAttackStrengthScale(float)}
   * @return  number from 0 to 1, with 1 being no cooldown
   */
  public float getCooldown() {
    int ticksExisted = player.tickCount;
    if (ticksExisted > this.attackReady || this.lastCooldown == 0) {
      return 1.0f;
    }
    return Mth.clamp((this.lastCooldown + ticksExisted - this.attackReady) / (float) this.lastCooldown, 0f, 1f);
  }

  /**
   * Checks if we can perform another attack yet.
   * This counteracts rapid attacks via click macros, in a similar way to vanilla by limiting to once every 10 ticks
   */
  public boolean isAttackReady() {
    return player.tickCount + this.lastCooldown > this.attackReady;
  }


  /* Helpers */

  /** Gets the tracker instance for the player, creating it on first use */
  public static OffhandCooldownTracker get(Player player) {
    return player.getAttachedOrCreate(ATTACHMENT, () -> new OffhandCooldownTracker(player));
  }

  /**
   * Gets the offhand cooldown for the given player
   * @param player  Player
   * @return  Offhand cooldown
   */
  public static float getCooldown(Player player) {
    return get(player).getCooldown();
  }

  /**
   * Applies cooldown to the given player
   * @param player  Player
   * @param cooldown  Cooldown to apply
   */
  public static void applyCooldown(Player player, int cooldown) {
    get(player).applyCooldown(cooldown);
  }

  /**
   * Checks if the player can attack with the offhand again
   * @param player  Player
   */
  public static boolean isAttackReady(Player player) {
    return get(player).isAttackReady();
  }

  /**
   * Applies cooldown using attack speed
   * @param attackSpeed   Attack speed of the held item
   * @param cooldownTime  Relative cooldown time for the given source, {@link #VANILLA_COOLDOWN} is vanilla
   */
  public static void applyCooldown(Player player, float attackSpeed, int cooldownTime) {
    applyCooldown(player, Math.round(cooldownTime / attackSpeed));
  }

  /**
   * Swings the entity's hand without resetting attack cooldown, using the held item's attack animation.
   * WHY vanilla swing: 26.3 LivingEntity.swing only starts a swing that is not already in its first half, sends
   * ClientboundSwingAnimationPacket from the server and leaves attack strength alone (only swingAndResetAttackStrength
   * resets it), which is what upstream's SwingArmPacket rebuilt. For an interaction animation, call
   * {@code entity.swing(hand, stack.getInteractAnimation(), updateSelf)} directly.
   * @param entity      Entity swinging
   * @param hand        Hand to swing
   * @param updateSelf  If true, a swinging player also receives the animation
   * @return  True if a new swing started
   */
  public static boolean swingHand(LivingEntity entity, InteractionHand hand, boolean updateSelf) {
    return entity.swing(hand, entity.getItemInHand(hand).getAttackAnimation(), updateSelf);
  }
}
