package slimeknights.mantle.gametest.command;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.tags.TagFile;
import slimeknights.mantle.command.GeneratePackHelper;
import slimeknights.mantle.util.JsonHelper;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Runs the Mantle commands that write the generated data pack, then reads the files back with the game's own codecs.
 * Each test deletes the pack when done, so no other test or later run loads it.
 */
public class GeneratedPackGameTest {
  /** Recipe of the stick, used by every recipe removal test */
  private static final Identifier STICK = Identifier.withDefaultNamespace("stick");

  /** Gets the data folder of the generated pack */
  private static Path data(Path pack) {
    return pack.resolve(PackType.SERVER_DATA.getDirectory());
  }

  /** Reads a JSON file written by a command */
  private static JsonObject readJson(GameTestHelper helper, Path path) {
    helper.assertTrue(Files.isRegularFile(path), "file written at " + path);
    try (Reader reader = Files.newBufferedReader(path)) {
      return JsonHelper.DEFAULT_GSON.fromJson(reader, JsonObject.class);
    } catch (IOException e) {
      throw new IllegalStateException("Could not read " + path, e);
    }
  }

  /** Checks the file holds load conditions that Fabric's own codec reads as never loading */
  private static void assertDisabled(GameTestHelper helper, Path path) {
    JsonObject json = readJson(helper, path);
    List<ResourceCondition> conditions = ResourceCondition.LIST_CODEC.parse(JsonOps.INSTANCE, json.get(ResourceConditions.CONDITIONS_KEY)).getOrThrow();
    helper.assertTrue(conditions.stream().anyMatch(condition -> !condition.test(null)), "file at " + path + " never loads");
  }

  /** Checks the pack has metadata vanilla can read */
  private static void assertPackMeta(GameTestHelper helper, Path pack) {
    MetadataSectionType<PackMetadataSection> type = PackMetadataSection.forPackType(PackType.SERVER_DATA);
    JsonObject meta = readJson(helper, pack.resolve("pack.mcmeta"));
    PackMetadataSection section = type.codec().parse(JsonOps.INSTANCE, meta.get(type.name())).getOrThrow();
    helper.assertTrue(section.description().getString().contains("SlimeKnights"), "pack description");
  }

  /** Gets the generated pack of the test server, deleting any left from a failed run */
  private static Path freshPack(GameTestHelper helper) {
    Path pack = GeneratePackHelper.getDatapackPath(helper.getLevel().getServer());
    CommandGameTest.deleteTree(pack);
    return pack;
  }

  @GameTest
  public void modifyTagWritesFabricTags(GameTestHelper helper) {
    CommandRunner console = CommandRunner.console(helper);
    Path pack = freshPack(helper);
    try {
      Path tag = data(pack).resolve("mantle_test/tags/item/command_tag.json");
      helper.assertValueEqual(console.run("mantle tags add minecraft:item mantle_test:command_tag minecraft:stick"), 1, "added");
      helper.assertValueEqual(console.run("mantle tags add minecraft:item mantle_test:command_tag minecraft:stick"), 0, "already added");
      helper.assertValueEqual(console.run("mantle tags remove minecraft:item mantle_test:command_tag #minecraft:logs"), 1, "removal written");
      assertPackMeta(helper, pack);

      // vanilla's codec, extended by Fabric's tag API, reads both lists back
      TagFile file = JsonHelper.parse(TagFile.CODEC, readJson(helper, tag));
      helper.assertValueEqual(file.entries().toString(), "[minecraft:stick]", "values");
      helper.assertValueEqual(file.remove().toString(), "[#minecraft:logs]", "fabric:remove");

      console.run("mantle tags clear minecraft:item mantle_test:command_tag");
      TagFile cleared = JsonHelper.parse(TagFile.CODEC, readJson(helper, tag));
      helper.assertTrue(cleared.replace() && cleared.entries().isEmpty() && cleared.remove().isEmpty(), "cleared tag replaces with nothing");
    } finally {
      CommandGameTest.deleteTree(pack);
    }
    helper.succeed();
  }

  /** Gets the ids of advancements unlocking the stick recipe */
  private static List<Identifier> stickAdvancements(MinecraftServer server) {
    return server.getAdvancements().getAllAdvancements().stream()
      .filter(holder -> holder.value().rewards().recipes().stream().anyMatch(key -> key.identifier().equals(STICK)))
      .map(AdvancementHolder::id)
      .toList();
  }

  /** Checks the stick recipe and its advancements are disabled in the pack */
  private static void assertStickRemoved(GameTestHelper helper, Path pack) {
    assertDisabled(helper, data(pack).resolve("minecraft/recipe/stick.json"));
    List<Identifier> advancements = stickAdvancements(helper.getLevel().getServer());
    helper.assertFalse(advancements.isEmpty(), "vanilla has an advancement unlocking the stick recipe");
    for (Identifier advancement : advancements) {
      assertDisabled(helper, data(pack).resolve(advancement.getNamespace() + "/advancement/" + advancement.getPath() + ".json"));
    }
    assertPackMeta(helper, pack);
  }

  /** Runs a recipe removal and checks the stick recipe is disabled */
  private static void removeStick(GameTestHelper helper, String command) {
    Path pack = freshPack(helper);
    try {
      helper.assertTrue(CommandRunner.console(helper).run(command) >= 1, "/" + command + " removed something");
      assertStickRemoved(helper, pack);
    } finally {
      CommandGameTest.deleteTree(pack);
    }
  }

  @GameTest
  public void removeRecipesById(GameTestHelper helper) {
    removeStick(helper, "mantle remove recipes id minecraft:stick");
    helper.succeed();
  }

  @GameTest
  public void removeRecipesByResult(GameTestHelper helper) {
    removeStick(helper, "mantle remove recipes result minecraft:crafting minecraft:stick");
    helper.succeed();
  }

  @GameTest
  public void removeRecipesByInput(GameTestHelper helper) {
    removeStick(helper, "mantle remove recipes input minecraft:crafting #minecraft:planks");
    helper.succeed();
  }

  @GameTest
  public void removeRecipesByPreset(GameTestHelper helper) {
    removeStick(helper, "mantle remove recipes preset mantle_test:sticks");
    helper.assertTrue(CommandRunner.console(helper).fails("mantle remove recipes preset mantle_test:missing"), "missing preset fails");
    helper.succeed();
  }

  /** Id path climbing above the pack from any of its data folders */
  private static final String ESCAPE = "../../../../../../../mantle_escape_test";

  /** Checks the command is refused and the file it would have written outside the pack does not exist */
  private static void assertRefusedEscape(GameTestHelper helper, Path pack, String command, String folderInPack) {
    Path target = pack.resolve(folderInPack + '/' + ESCAPE + ".json").normalize();
    helper.assertFalse(target.startsWith(pack), "test id must point outside the pack: " + target);
    helper.assertTrue(CommandRunner.console(helper).fails(command), "refused: /" + command);
    helper.assertFalse(Files.exists(target), "nothing written at " + target);
  }

  /** SECURITY: ids may contain "..", which would write outside the pack, for example over the server's ops.json (A-007) */
  @GameTest
  public void idsCannotLeaveThePack(GameTestHelper helper) {
    helper.assertTrue(Identifier.tryParse("minecraft:" + ESCAPE) != null, "the escape id is a valid identifier, so only Mantle's check stops it");
    Path pack = freshPack(helper);
    try {
      assertRefusedEscape(helper, pack, "mantle tags add minecraft:item minecraft:" + ESCAPE + " minecraft:stick", "data/minecraft/tags/item");
      assertRefusedEscape(helper, pack, "mantle tags clear minecraft:item minecraft:" + ESCAPE, "data/minecraft/tags/item");
      assertRefusedEscape(helper, pack, "mantle remove recipes id minecraft:" + ESCAPE, "data/minecraft/recipe");
      assertRefusedEscape(helper, pack, "mantle remove structure_set minecraft:" + ESCAPE, "data/minecraft/worldgen/structure_set");
    } finally {
      CommandGameTest.deleteTree(pack);
    }
    helper.succeed();
  }

  @GameTest
  public void removeStructureSet(GameTestHelper helper) {
    Path pack = freshPack(helper);
    try {
      helper.assertValueEqual(CommandRunner.console(helper).run("mantle remove structure_set minecraft:villages"), 1, "one file");
      assertDisabled(helper, data(pack).resolve("minecraft/worldgen/structure_set/villages.json"));
      assertPackMeta(helper, pack);
    } finally {
      CommandGameTest.deleteTree(pack);
    }
    helper.succeed();
  }
}
