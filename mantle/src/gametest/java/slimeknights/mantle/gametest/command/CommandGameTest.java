package slimeknights.mantle.gametest.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.synchronization.ArgumentTypeInfos;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import slimeknights.mantle.Mantle;
import slimeknights.mantle.command.argument.ResourceOrTagKeyArgument;
import slimeknights.mantle.gametest.network.TestPlayers;
import slimeknights.mantle.gametest.registration.RegistrationTestContent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Runs the read-only Mantle commands on the test server */
public class CommandGameTest {
  /** Success message of tags-for */
  private static final String TAGS_FOR = "command.mantle.tags_for.success";
  /** Where the player stands, relative to the test structure */
  private static final BlockPos PLAYER_FEET = new BlockPos(1, 2, 1);
  /** Block below the player, which a player looking straight down targets */
  private static final BlockPos BELOW = PLAYER_FEET.below();
  /** Pitch looking straight down */
  private static final float LOOK_DOWN = 90;
  /** Yaw facing south (+Z) */
  private static final float FACE_SOUTH = 0;

  @GameTest
  public void argumentTypesAreRegistered(GameTestHelper helper) {
    helper.assertTrue(ArgumentTypeInfos.isClassRecognized(ResourceOrTagKeyArgument.class), "Mantle's argument class is mapped to its info");
    helper.assertTrue(BuiltInRegistries.COMMAND_ARGUMENT_TYPE.containsKey(Mantle.getResource("resource_or_tag_key")), "Mantle's argument type is in the registry");

    // ArgumentTypeDeferredRegister: registry entry, handle and class mapping must agree
    var info = RegistrationTestContent.TEST_ARGUMENT.get();
    helper.assertValueEqual(BuiltInRegistries.COMMAND_ARGUMENT_TYPE.getValue(RegistrationTestContent.TEST_ARGUMENT.getId()), info, "registered entry");
    helper.assertTrue(RegistrationTestContent.TEST_ARGUMENT.getHolder().isPresent(), "handle has a holder");
    helper.assertValueEqual(ArgumentTypeInfos.byClass(new RegistrationTestContent.TestArgument()), info, "class mapped to the registered info");
    helper.succeed();
  }

  /** Gets the names of the children of a command node */
  private static List<String> children(CommandNode<CommandSourceStack> node) {
    return node.getChildren().stream().map(CommandNode::getName).toList();
  }

  @GameTest
  public void commandTreeMatchesUpstream(GameTestHelper helper) {
    CommandNode<CommandSourceStack> root = helper.getLevel().getServer().getCommands().getDispatcher().getRoot();
    CommandNode<CommandSourceStack> mantle = root.getChild("mantle");
    helper.assertTrue(mantle != null, "/mantle registered");
    helper.assertTrue(root.getChild("mantle_client") == null, "client commands stay off the server");
    helper.assertTrue(children(mantle).containsAll(List.of("tags", "remove", "sources", "hunger")), "root subcommands: " + children(mantle));
    helper.assertTrue(children(mantle.getChild("tags")).containsAll(List.of("view", "entries", "dump", "for", "add", "remove", "clear")), "tag subcommands");
    helper.assertTrue(children(mantle.getChild("remove")).containsAll(List.of("recipes", "structure_set")), "remove subcommands");
    helper.assertTrue(children(mantle.getChild("sources").getChild("data")).containsAll(List.of("path", "loot_tables", "recipes")), "data source folders");
    helper.succeed();
  }

  /** Tests the requirement of the node and every node below it, returning how many nodes refused the source */
  private static int countRefused(CommandNode<CommandSourceStack> node, CommandSourceStack source) {
    int refused = node.getRequirement().test(source) ? 0 : 1;
    for (CommandNode<CommandSourceStack> child : node.getChildren()) {
      refused += countRefused(child, source);
    }
    return refused;
  }

  /**
   * Inspector like the one vanilla uses for joining players.
   * WHY: vanilla's is an anonymous class, so the test builds the same answers to encode the real packet.
   */
  private static ClientboundCommandsPacket.NodeInspector<CommandSourceStack> inspector(CommandSourceStack noPermissions) {
    return new ClientboundCommandsPacket.NodeInspector<>() {
      @Override
      public Identifier suggestionId(ArgumentCommandNode<CommandSourceStack, ?> node) {
        SuggestionProvider<CommandSourceStack> provider = node.getCustomSuggestions();
        return provider == null ? null : SuggestionProviders.getName(provider);
      }

      @Override
      public boolean isExecutable(CommandNode<CommandSourceStack> node) {
        return node.getCommand() != null;
      }

      @Override
      public boolean isRestricted(CommandNode<CommandSourceStack> node) {
        return !node.getRequirement().test(noPermissions);
      }
    };
  }

  /**
   * Regression: a requirement reading the world crashed every player join.
   * 26.3 tests requirements against a compilation source without a level when it builds the command tree packet.
   */
  @GameTest
  public void commandTreeSurvivesPlayerJoin(GameTestHelper helper) {
    CommandDispatcher<CommandSourceStack> dispatcher = helper.getLevel().getServer().getCommands().getDispatcher();
    CommandNode<CommandSourceStack> mantle = dispatcher.getRoot().getChild("mantle");
    CommandSourceStack noPermissions = Commands.createCompilationContext(PermissionSet.NO_PERMISSIONS);
    helper.assertTrue(countRefused(mantle, noPermissions) > 0, "without a world or permissions, debug commands are restricted");
    helper.assertValueEqual(countRefused(mantle, Commands.createCompilationContext(PermissionSet.ALL_PERMISSIONS)), 0, "all permissions open every node");

    // the path that crashed: building the command tree for a joining player
    helper.getLevel().getServer().getCommands().sendCommands(TestPlayers.create(helper));

    // the packet a remote client receives, including Mantle's argument type, survives encoding and decoding
    FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
    ClientboundCommandsPacket.STREAM_CODEC.encode(buffer, new ClientboundCommandsPacket(dispatcher.getRoot(), inspector(noPermissions)));
    ClientboundCommandsPacket.STREAM_CODEC.decode(buffer);
    helper.assertFalse(buffer.isReadable(), "decoding read the whole command tree");
    helper.succeed();
  }

  @GameTest
  public void viewTagListsValues(GameTestHelper helper) {
    CommandRunner console = CommandRunner.console(helper);
    int logs = helper.getLevel().registryAccess().lookupOrThrow(Registries.BLOCK).getOrThrow(BlockTags.LOGS).size();
    helper.assertValueEqual(console.run("mantle tags view minecraft:block minecraft:logs"), logs, "one result per log block");
    helper.assertTrue(console.lastText().contains("\n* minecraft:oak_log"), "lists oak log: " + console.lastText());
    helper.assertTrue(console.fails("mantle tags view minecraft:block mantle_test:missing"), "unknown tag fails");
    helper.assertTrue(console.fails("mantle tags view mantle_test:missing minecraft:logs"), "unknown tag source fails");
    helper.succeed();
  }

  @GameTest
  public void tagsForIdListsTags(GameTestHelper helper) {
    CommandRunner console = CommandRunner.console(helper);
    int count = console.run("mantle tags for id minecraft:block minecraft:oak_log");
    helper.assertValueEqual(count, (int) BuiltInRegistries.BLOCK.wrapAsHolder(Blocks.OAK_LOG).tags().count(), "one result per tag");
    helper.assertTrue(console.lastText().contains("\n* minecraft:logs"), "oak log is in logs");
    helper.assertTrue(console.fails("mantle tags for id minecraft:block mantle_test:missing"), "unknown value fails");
    helper.succeed();
  }

  /** Runs a tags-for subcommand for a player holding the stack, returning the message key */
  private static String heldKey(GameTestHelper helper, ServerPlayer player, ItemStack stack, String target) {
    player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    CommandRunner runner = CommandRunner.player(helper, player, PermissionSet.NO_PERMISSIONS);
    runner.run("mantle tags for held " + target);
    return runner.lastKey();
  }

  @GameTest
  public void tagsForHeldStacks(GameTestHelper helper) {
    ServerPlayer player = TestPlayers.create(helper);
    ItemStack sword = new ItemStack(Items.IRON_SWORD);
    sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 1);
    // without permissions: tags-for only needs debug info, which is on by default
    helper.assertValueEqual(heldKey(helper, player, new ItemStack(Items.OAK_LOG), "item"), TAGS_FOR, "held item");
    helper.assertValueEqual(heldKey(helper, player, new ItemStack(Items.OAK_LOG), "block"), TAGS_FOR, "held block");
    helper.assertValueEqual(heldKey(helper, player, new ItemStack(Items.WATER_BUCKET), "fluid"), TAGS_FOR, "held fluid through Fabric's item fluid storage");
    helper.assertValueEqual(heldKey(helper, player, sword, "enchantment"), TAGS_FOR, "held enchantment from the world registry");
    helper.assertValueEqual(heldKey(helper, player, PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS), "potion"), TAGS_FOR, "held potion");
    helper.assertValueEqual(heldKey(helper, player, new ItemStack(Items.PIG_SPAWN_EGG), "entity"), TAGS_FOR, "held spawn egg");
    // missing targets answer with their own message
    ItemStack stick = new ItemStack(Items.STICK);
    helper.assertValueEqual(heldKey(helper, player, stick, "block"), "command.mantle.tags_for.no_held_block", "stick is no block");
    helper.assertValueEqual(heldKey(helper, player, stick, "fluid"), "command.mantle.tags_for.no_held_fluid", "stick holds no fluid");
    helper.assertValueEqual(heldKey(helper, player, stick, "enchantment"), "command.mantle.tags_for.no_held_enchantment", "stick is not enchanted");
    helper.assertValueEqual(heldKey(helper, player, stick, "potion"), "command.mantle.tags_for.no_held_potion", "stick is no potion");
    helper.assertValueEqual(heldKey(helper, player, stick, "entity"), "command.mantle.tags_for.no_held_entity", "stick is no spawn egg");
    helper.succeed();
  }

  /** Creates a player standing in the test structure with the given look direction */
  private static ServerPlayer placedPlayer(GameTestHelper helper, float yaw, float pitch) {
    ServerPlayer player = TestPlayers.create(helper);
    Vec3 feet = helper.absoluteVec(Vec3.atBottomCenterOf(PLAYER_FEET));
    player.snapTo(feet.x, feet.y, feet.z, yaw, pitch);
    return player;
  }

  /** Runs a targeted tags-for subcommand, returning the runner to read the result */
  private static CommandRunner targeted(GameTestHelper helper, ServerPlayer player, String target) {
    CommandRunner runner = CommandRunner.player(helper, player, PermissionSet.NO_PERMISSIONS);
    runner.run("mantle tags for targeted " + target);
    return runner;
  }

  @GameTest
  public void tagsForTargetedBlocks(GameTestHelper helper) {
    ServerPlayer player = placedPlayer(helper, FACE_SOUTH, LOOK_DOWN);
    helper.setBlock(BELOW, Blocks.OAK_LOG);
    CommandRunner block = targeted(helper, player, "block");
    helper.assertTrue(block.lastText().contains("\n* minecraft:logs"), "targeted block is the log: " + block.lastText());

    helper.setBlock(BELOW, Blocks.CHEST);
    helper.assertValueEqual(targeted(helper, player, "block_entity").lastKey(), TAGS_FOR, "targeted chest block entity");

    helper.setBlock(BELOW, Blocks.WATER);
    CommandRunner fluid = targeted(helper, player, "fluid");
    helper.assertTrue(fluid.lastText().contains("\n* minecraft:water"), "targeted water: " + fluid.lastText());
    helper.succeed();
  }

  @GameTest
  public void tagsForTargetedEntity(GameTestHelper helper) {
    ServerPlayer player = placedPlayer(helper, FACE_SOUTH, 0);
    // two blocks south, tall enough for the eye-level ray
    helper.spawn(EntityTypes.ARMOR_STAND, PLAYER_FEET.south(2));
    CommandRunner entity = targeted(helper, player, "entity");
    helper.assertValueEqual(entity.lastKey(), TAGS_FOR, "found the armor stand");
    helper.assertValueEqual(entity.lastArgs().get(1), "minecraft:armor_stand", "tags of the armor stand");
    helper.succeed();
  }

  @GameTest
  public void sourcesListPacks(GameTestHelper helper) {
    CommandRunner console = CommandRunner.console(helper);
    helper.assertTrue(console.run("mantle sources data path minecraft:recipe/stick.json") >= 1, "vanilla holds the stick recipe");
    helper.assertTrue(console.lastText().contains("\n* vanilla"), "lists the vanilla pack: " + console.lastText());
    helper.assertTrue(console.run("mantle sources data recipes minecraft:stick") >= 1, "recipes folder maps to 26.x 'recipe'");
    helper.assertTrue(console.run("mantle sources data loot_tables minecraft:blocks/stone") >= 1, "loot tables folder maps to 26.x 'loot_table'");
    helper.assertTrue(console.fails("mantle sources data path mantle_test:missing.json"), "missing file fails");
    helper.succeed();
  }

  @GameTest
  public void hungerChangesFood(GameTestHelper helper) {
    ServerPlayer player = TestPlayers.create(helper);
    CommandRunner op = CommandRunner.player(helper, player, PermissionSet.ALL_PERMISSIONS);
    op.run("mantle hunger set @s 5");
    helper.assertValueEqual(player.getFoodData().getFoodLevel(), 5, "set");
    op.run("mantle hunger add @s 2");
    helper.assertValueEqual(player.getFoodData().getFoodLevel(), 7, "add");
    op.run("mantle hunger subtract @s 10");
    helper.assertValueEqual(player.getFoodData().getFoodLevel(), 0, "subtract stops at zero");
    // game commands permission (upstream level 2) is required
    helper.assertTrue(CommandRunner.player(helper, player, PermissionSet.NO_PERMISSIONS).fails("mantle hunger set @s 5"), "refused without permission");
    helper.succeed();
  }

  /** Deletes a folder written by a test */
  static void deleteTree(Path folder) {
    if (!Files.exists(folder)) {
      return;
    }
    try (var paths = Files.walk(folder)) {
      for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) {
        Files.delete(path);
      }
    } catch (IOException e) {
      throw new IllegalStateException("Could not clean up " + folder, e);
    }
  }

  @GameTest
  public void dumpTagsWriteFiles(GameTestHelper helper) {
    CommandRunner console = CommandRunner.console(helper);
    Path dump = helper.getLevel().getServer().getFile("mantle_data_dump");
    try {
      helper.assertTrue(console.run("mantle tags entries log minecraft:block minecraft:logs") >= 1, "logs tag found in a pack");
      console.run("mantle tags entries save minecraft:block minecraft:logs");
      helper.assertTrue(Files.isRegularFile(dump.resolve("minecraft/tags/block/logs.json")), "saved logs tag");
      helper.assertTrue(console.run("mantle tags dump minecraft:fluid") >= 2, "water and lava tags dumped");
      helper.assertTrue(Files.isRegularFile(dump.resolve("minecraft/tags/fluid/water.json")), "saved water tag");
    } finally {
      deleteTree(dump);
    }
    helper.succeed();
  }
}
