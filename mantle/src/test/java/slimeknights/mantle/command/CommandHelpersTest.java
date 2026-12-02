package slimeknights.mantle.command;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagFile;
import net.minecraft.world.food.FoodData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import slimeknights.mantle.command.DumpTagCommand.TagEntrySource;
import slimeknights.mantle.command.HungerCommand.Operation;
import slimeknights.mantle.command.tags.ModifyTagCommand.Action;
import slimeknights.mantle.command.tags.ModifyTagCommand.TagContents;
import slimeknights.mantle.util.JsonHelper;
import slimeknights.mantle.util.TranslationHelper;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks command logic that needs no running server: permissions, hunger math, tag files and pack JSON */
class CommandHelpersTest {
  private static final TagEntry STICK = TagEntry.element(Identifier.withDefaultNamespace("stick"));
  private static final TagEntry LOGS = TagEntry.tag(Identifier.withDefaultNamespace("logs"));

  @BeforeAll
  static void setup() {
    // permission and click event codecs touch the built-in registries
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
  }

  /** Permission check for an upstream numeric level */
  private static PermissionCheck level(int upstreamLevel) {
    return new PermissionCheck.Require(new Permission.HasCommandLevel(PermissionLevel.byId(upstreamLevel)));
  }

  @Test
  void permissionsMatchUpstreamLevels() {
    assertEquals(level(1), MantleCommand.PERMISSION_EDIT_SPAWN);
    assertEquals(level(2), MantleCommand.PERMISSION_GAME_COMMANDS);
    assertEquals(level(3), MantleCommand.PERMISSION_PLAYER_COMMANDS);
    assertEquals(level(4), MantleCommand.PERMISSION_OWNER);
  }

  /** Food data with the given levels */
  private static FoodData food(int foodLevel, float saturation) {
    FoodData food = new FoodData();
    food.setFoodLevel(foodLevel);
    food.setSaturation(saturation);
    return food;
  }

  @Test
  void hungerSetCapsSaturationAtTheFoodLevel() {
    FoodData food = food(20, 5);
    Operation.SET.apply(food, 3, 20);
    assertEquals(3, food.getFoodLevel());
    assertEquals(3, food.getSaturationLevel());
  }

  @Test
  void hungerAddUsesVanillaEating() {
    FoodData food = food(10, 0);
    Operation.ADD.apply(food, 4, 1);
    assertEquals(14, food.getFoodLevel());
    // vanilla: saturation gained = food points * modifier * 2, capped at the food level
    assertEquals(8, food.getSaturationLevel());
  }

  @Test
  void hungerSubtractClampsAtZero() {
    FoodData food = food(5, 5);
    Operation.SUBTRACT.apply(food, 8, 0);
    assertEquals(0, food.getFoodLevel());
    assertEquals(0, food.getSaturationLevel(), "saturation cannot exceed the food level");

    FoodData partial = food(20, 5);
    Operation.SUBTRACT.apply(partial, 2, 1);
    assertEquals(18, partial.getFoodLevel());
    assertEquals(1, partial.getSaturationLevel(), "5 - 2 * 1 * 2");
  }

  @Test
  void tagJsonWritesFabricRemovals() {
    JsonObject json = DumpTagCommand.tagJson(List.of(STICK), false, List.of(LOGS));
    assertEquals("minecraft:stick", json.getAsJsonArray("values").get(0).getAsString());
    assertEquals("#minecraft:logs", json.getAsJsonArray(DumpTagCommand.FABRIC_REMOVE).get(0).getAsString());

    // Fabric's tag API reads the removals back through vanilla's tag file codec
    TagFile file = JsonHelper.parse(TagFile.CODEC, json);
    assertEquals("[minecraft:stick]", file.entries().toString());
    assertEquals("[#minecraft:logs]", file.remove().toString());
    assertFalse(file.replace());
  }

  @Test
  void tagJsonOmitsAnEmptyRemoveList() {
    JsonObject json = DumpTagCommand.tagJson(List.of(), true, List.of());
    assertFalse(json.has(DumpTagCommand.FABRIC_REMOVE));
    assertTrue(json.get("replace").getAsBoolean());
  }

  @Test
  void dumpedTagReplacesAndKeepsSources() {
    List<TagEntrySource> entries = List.of(new TagEntrySource(STICK, "vanilla", false), new TagEntrySource(LOGS, "file/pack", true));
    TagFile file = JsonHelper.parse(TagFile.CODEC, JsonHelper.DEFAULT_GSON.fromJson(DumpTagCommand.tagToJson(entries), JsonObject.class));
    assertTrue(file.replace(), "a dump stands for the merged tag, so it replaces lower packs");
    assertEquals("[#minecraft:logs]", file.remove().toString());

    String sources = DumpTagCommand.describeSources(Identifier.withDefaultNamespace("item"), Identifier.withDefaultNamespace("test"), entries);
    assertTrue(sources.contains("+ 'minecraft:stick' from 'vanilla'"), sources);
    assertTrue(sources.contains("- '#minecraft:logs' from 'file/pack'"), sources);
  }

  @Test
  void modifyTagMovesEntriesBetweenLists() {
    TagContents contents = TagContents.mutable(List.of(), List.of(), false);
    assertEquals(1, contents.apply(Action.ADD, STICK), "added");
    assertEquals(0, contents.apply(Action.ADD, STICK), "already added");
    assertEquals(2, contents.apply(Action.REMOVE, STICK), "taken out of values and put in removals");
    assertEquals("[]", contents.add().toString());
    assertEquals("[minecraft:stick]", contents.remove().toString());
    assertEquals(0, contents.apply(Action.REMOVE, STICK), "already removed");
    assertEquals(1, contents.apply(Action.ADD, LOGS), "a tag is a different entry than a value");
    assertEquals(2, contents.apply(Action.ADD, STICK));
    assertEquals("[#minecraft:logs, minecraft:stick]", contents.add().toString());
  }

  /**
   * Checks the shape only.
   * WHY: Fabric registers condition types in its mod initializer, which unit tests do not run; CommandGameTest decodes it.
   */
  @Test
  void disabledJsonHoldsOneLoadCondition() {
    JsonObject json = GeneratePackHelper.disabledJson();
    JsonArray conditions = json.getAsJsonArray(ResourceConditions.CONDITIONS_KEY);
    assertEquals(1, conditions.size());
    assertEquals(ResourceConditions.alwaysFalse().getType().id().toString(), conditions.get(0).getAsJsonObject().get("condition").getAsString());
  }

  @Test
  void outputPathCopiesWhenClicked() {
    Component component = GeneratePackHelper.getOutputComponent("C:/some/pack");
    Style style = component.getStyle();
    ClickEvent.CopyToClipboard click = assertInstanceOf(ClickEvent.CopyToClipboard.class, style.getClickEvent());
    assertEquals("C:/some/pack", click.value());
    assertTrue(click.action().isAllowedFromServer(), "servers may send this click event to remote players");
  }

  @Test
  void resolveInsideRefusesEscapes() throws CommandSyntaxException {
    Path pack = Path.of("world", "datapacks", "pack");
    assertEquals(pack.resolve("data").resolve("minecraft").resolve("tags").resolve("logs.json"), GeneratePackHelper.resolveInside(pack, "data/minecraft/tags/logs.json"));
    for (String escape : List.of("data/minecraft/../../../ops.json", "../ops.json", "data/./x.json", "data//x.json", "data/../x.json", "/abs.json", "C:/x.json")) {
      assertThrows(CommandSyntaxException.class, () -> GeneratePackHelper.resolveInside(pack, escape), escape);
    }
  }

  @Test
  void translationArgsAreSendable() {
    Identifier stick = Identifier.withDefaultNamespace("stick");
    Component asComponent = assertInstanceOf(Component.class, TranslationHelper.translationArg(stick), "ids become components");
    assertEquals("minecraft:stick", asComponent.getString());
    assertEquals("C:" + java.io.File.separator + "x", TranslationHelper.translationArg(Path.of("C:", "x")), "other objects become text");
    assertEquals("null", TranslationHelper.translationArg(null));
    Component literal = Component.literal("kept");
    assertEquals(literal, TranslationHelper.translationArg(literal));
    assertEquals(3, TranslationHelper.translationArg(3));
    assertEquals(true, TranslationHelper.translationArg(true));
    assertEquals("text", TranslationHelper.translationArg("text"));
  }

  @Test
  void sourceFilePaths() {
    Identifier stick = Identifier.withDefaultNamespace("stick");
    assertEquals(Identifier.withDefaultNamespace("recipe/stick.json"), SourcesCommand.filePath("recipe", stick, ".json"));
    assertEquals(Identifier.withDefaultNamespace("models/item/stick.json"),
      new SourcesCommand.SourceFolder<>("item_models", "models/item", ".json", (context, builder) -> builder.buildFuture()).path(stick));
  }
}
