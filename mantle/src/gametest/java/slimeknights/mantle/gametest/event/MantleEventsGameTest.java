package slimeknights.mantle.gametest.event;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import slimeknights.mantle.MantleEvents;
import slimeknights.mantle.gametest.network.TestPlayers;
import slimeknights.mantle.util.OffhandCooldownTracker;

import java.util.ArrayList;
import java.util.List;

import static slimeknights.mantle.gametest.event.EventTestContent.soulboundByEvent;

/**
 * Soulbound items through a real player death and respawn copy, and the offhand cooldown tracker.
 * Death runs vanilla's drop path through Mantle's player mixin; respawn runs restoreFrom, which fires Fabric's COPY_FROM.
 */
public class MantleEventsGameTest {
  /** Where the dying player stands, so drops land inside the test structure */
  private static final BlockPos PLAYER_FEET = new BlockPos(1, 2, 1);
  /** Hotbar slot of the compass, soulbound by the item tag */
  private static final int TAG_SLOT = 0;
  /** Slot of the named stick, soulbound by the event listener */
  private static final int EVENT_SLOT = 5;
  /** Slot of the dirt, which must drop */
  private static final int PLAIN_SLOT = 9;

  /** Creates a player standing in the test structure */
  private static ServerPlayer placedPlayer(GameTestHelper helper) {
    ServerPlayer player = TestPlayers.create(helper);
    Vec3 feet = helper.absoluteVec(Vec3.atBottomCenterOf(PLAYER_FEET));
    player.snapTo(feet.x, feet.y, feet.z, 0, 0);
    return player;
  }

  /** Gets the dropped item entities near the player */
  private static List<ItemEntity> dropsNear(GameTestHelper helper, ServerPlayer player) {
    return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(4), entity -> true);
  }

  /** Gives the player one stack of each kind and kills it */
  private static ServerPlayer killWithSoulboundItems(GameTestHelper helper) {
    helper.assertFalse(helper.getLevel().getGameRules().get(GameRules.KEEP_INVENTORY), "test world drops inventories");
    ServerPlayer player = placedPlayer(helper);
    Inventory inventory = player.getInventory();
    inventory.setItem(TAG_SLOT, new ItemStack(Items.COMPASS));
    inventory.setItem(EVENT_SLOT, soulboundByEvent(new ItemStack(Items.STICK)));
    inventory.setItem(PLAIN_SLOT, new ItemStack(Items.DIRT, 3));
    player.setItemInHand(InteractionHand.OFF_HAND, soulboundByEvent(new ItemStack(Items.SHIELD)));
    player.die(helper.getLevel().damageSources().generic());
    return player;
  }

  @GameTest
  public void soulboundStacksStayOnDeath(GameTestHelper helper) {
    ServerPlayer player = killWithSoulboundItems(helper);
    Inventory inventory = player.getInventory();
    helper.assertTrue(inventory.getItem(TAG_SLOT).is(Items.COMPASS), "tagged compass stays in its slot");
    helper.assertValueEqual(inventory.getItem(TAG_SLOT).get(MantleEvents.SOULBOUND_SLOT.get()), TAG_SLOT, "compass marked with its slot");
    helper.assertTrue(inventory.getItem(EVENT_SLOT).is(Items.STICK), "stick kept by the event listener");
    helper.assertTrue(player.getOffhandItem().is(Items.SHIELD), "equipment slots are kept too");
    helper.assertTrue(inventory.getItem(PLAIN_SLOT).isEmpty(), "dirt left the inventory");

    List<ItemEntity> drops = dropsNear(helper, player);
    helper.assertTrue(drops.stream().anyMatch(drop -> drop.getItem().is(Items.DIRT)), "dirt dropped");
    helper.assertFalse(drops.stream().anyMatch(drop -> drop.getItem().is(Items.COMPASS) || drop.getItem().is(Items.STICK)), "soulbound stacks not dropped");
    drops.forEach(ItemEntity::discard);
    helper.succeed();
  }

  @GameTest
  public void soulboundStacksMoveToRespawnedPlayer(GameTestHelper helper) {
    ServerPlayer original = killWithSoulboundItems(helper);
    ServerPlayer clone = placedPlayer(helper);
    // a stack already in the clone's slot sends the soulbound stack to another free slot
    clone.getInventory().setItem(EVENT_SLOT, new ItemStack(Items.BREAD));
    clone.restoreFrom(original, false);

    Inventory inventory = clone.getInventory();
    ItemStack compass = inventory.getItem(TAG_SLOT);
    helper.assertTrue(compass.is(Items.COMPASS), "compass back in its slot");
    helper.assertTrue(compass.get(MantleEvents.SOULBOUND_SLOT.get()) == null, "mark removed once the stack arrived");
    helper.assertTrue(inventory.getItem(EVENT_SLOT).is(Items.BREAD), "existing stack untouched");
    helper.assertTrue(inventory.contains(stack -> stack.is(Items.STICK) && stack.get(MantleEvents.SOULBOUND_SLOT.get()) == null), "stick moved to a free slot");
    helper.assertTrue(clone.getOffhandItem().is(Items.SHIELD), "offhand restored");
    helper.assertFalse(inventory.contains(stack -> stack.is(Items.DIRT)), "dropped dirt does not come back");
    helper.assertTrue(original.getInventory().isEmpty(), "nothing left behind on the dead player");
    dropsNear(helper, original).forEach(ItemEntity::discard);
    helper.succeed();
  }

  /** Runs Mantle's drop wrapper with a drop that records what was still in the inventory */
  private static List<ItemStack> dropWithRecorder(ServerPlayer player) {
    List<ItemStack> dropped = new ArrayList<>();
    Inventory inventory = player.getInventory();
    MantleEvents.dropAllExceptSoulbound(player, inventory, () -> {
      for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
        if (!inventory.getItem(slot).isEmpty()) {
          dropped.add(inventory.removeItemNoUpdate(slot));
        }
      }
    });
    return dropped;
  }

  @GameTest
  public void fakePlayersDropEverything(GameTestHelper helper) {
    FakePlayer fake = FakePlayer.get(helper.getLevel());
    fake.getInventory().setItem(TAG_SLOT, new ItemStack(Items.COMPASS));
    List<ItemStack> dropped = dropWithRecorder(fake);
    helper.assertTrue(dropped.stream().anyMatch(stack -> stack.is(Items.COMPASS)), "fake players never respawn, so nothing is kept");
    helper.assertTrue(fake.getInventory().isEmpty(), "fake player inventory dropped");
    helper.succeed();
  }

  @GameTest
  public void offhandCooldownFollowsTicks(GameTestHelper helper) {
    ServerPlayer player = TestPlayers.create(helper);
    player.tickCount = 100;
    helper.assertValueEqual(OffhandCooldownTracker.getCooldown(player), 1f, "no cooldown before any attack");
    // 20 ticks of vanilla cooldown at attack speed 2 = 10 ticks
    OffhandCooldownTracker.applyCooldown(player, 2f, OffhandCooldownTracker.VANILLA_COOLDOWN);
    helper.assertValueEqual(OffhandCooldownTracker.getCooldown(player), 0f, "just attacked");
    helper.assertFalse(OffhandCooldownTracker.isAttackReady(player), "no attack in the same tick");
    player.tickCount = 105;
    helper.assertValueEqual(OffhandCooldownTracker.getCooldown(player), 0.5f, "half way");
    helper.assertTrue(OffhandCooldownTracker.isAttackReady(player), "attacks allowed again before full power");
    player.tickCount = 111;
    helper.assertValueEqual(OffhandCooldownTracker.getCooldown(player), 1f, "full power");

    ServerPlayer other = TestPlayers.create(helper);
    helper.assertValueEqual(OffhandCooldownTracker.getCooldown(other), 1f, "each player has its own tracker");
    helper.succeed();
  }

  @GameTest
  public void swingHandStartsOneSwing(GameTestHelper helper) {
    ServerPlayer player = TestPlayers.create(helper);
    helper.assertFalse(player.isSwinging(), "not swinging yet");
    helper.assertTrue(OffhandCooldownTracker.swingHand(player, InteractionHand.OFF_HAND, false), "swing started");
    helper.assertTrue(player.isSwinging(), "swinging");
    helper.assertValueEqual(player.getCurrentSwing().hand(), InteractionHand.OFF_HAND, "the offhand swings");
    // WHY no "refused in the first half" check: before the entity ticks the swing counter is 0, and both vanilla and
    // upstream restart a swing that has not ticked yet; the counter is private and only advances with a full entity tick
    helper.succeed();
  }
}
