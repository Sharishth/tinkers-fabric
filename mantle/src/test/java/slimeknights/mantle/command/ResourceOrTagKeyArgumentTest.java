package slimeknights.mantle.command;

import com.google.gson.JsonObject;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.netty.buffer.Unpooled;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import org.junit.jupiter.api.Test;
import slimeknights.mantle.command.argument.ResourceOrTagKeyArgument;
import slimeknights.mantle.command.argument.ResourceOrTagKeyArgument.Info;
import slimeknights.mantle.command.argument.ResourceOrTagKeyArgument.Result;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks parsing and serialization of Mantle's resource-or-tag argument, which needs no running server */
class ResourceOrTagKeyArgumentTest {
  private static final Identifier STONE = Identifier.withDefaultNamespace("stone");
  private static final Identifier LOGS = Identifier.withDefaultNamespace("logs");

  /** Parses the whole input with an argument without registry */
  private static Result parse(String input) throws CommandSyntaxException {
    return ResourceOrTagKeyArgument.key().parse(new StringReader(input));
  }

  @Test
  void parsesValueAndTag() throws CommandSyntaxException {
    assertEquals(new Result(STONE, false), parse("minecraft:stone"));
    assertEquals(new Result(STONE, false), parse("stone"), "default namespace");
    assertEquals(new Result(LOGS, true), parse("#minecraft:logs"));
    assertEquals(new Result(Identifier.fromNamespaceAndPath("mantle", "x"), true), parse("#mantle:x"));
  }

  @Test
  void parseStopsAtTheEndOfTheId() throws CommandSyntaxException {
    StringReader reader = new StringReader("#minecraft:logs next");
    assertEquals(new Result(LOGS, true), ResourceOrTagKeyArgument.key().parse(reader));
    assertEquals(" next", reader.getRemaining());
  }

  @Test
  void invalidTagResetsTheCursor() {
    StringReader reader = new StringReader("#a:b:c");
    assertThrows(CommandSyntaxException.class, () -> ResourceOrTagKeyArgument.key().parse(reader));
    assertEquals(0, reader.getCursor(), "cursor back before the '#', so brigadier reports the whole token");
  }

  @Test
  void resultKeys() {
    Result value = new Result(STONE, false);
    Result tag = new Result(LOGS, true);
    assertEquals(ResourceKey.create(Registries.BLOCK, STONE), value.resource(Registries.BLOCK), "a value gives a resource key, not a tag");
    assertEquals(TagKey.create(Registries.BLOCK, LOGS), tag.tag(Registries.BLOCK));
    assertThrows(IllegalStateException.class, () -> value.tag(Registries.BLOCK));
    assertThrows(IllegalStateException.class, () -> tag.resource(Registries.BLOCK));
  }

  @Test
  void resultText() {
    assertEquals("minecraft:stone", new Result(STONE, false).toString());
    assertEquals("#minecraft:logs", new Result(LOGS, true).toString());
    // tag entries print with the same '#' marker, required entries without '?'
    assertEquals("minecraft:stone", new Result(STONE, false).tagEntry().toString());
    assertEquals("#minecraft:logs", new Result(LOGS, true).tagEntry().toString());
  }

  /** Copies the unread bytes of a buffer */
  private static byte[] bytes(FriendlyByteBuf buffer) {
    byte[] bytes = new byte[buffer.readableBytes()];
    buffer.getBytes(buffer.readerIndex(), bytes);
    return bytes;
  }

  /** Writes the template of an argument, reads it back and writes it again; both writes must match */
  private static <T> void assertNetworkRoundTrip(ResourceOrTagKeyArgument<T> argument) {
    Info<T> info = new Info<>();
    FriendlyByteBuf first = new FriendlyByteBuf(Unpooled.buffer());
    info.serializeToNetwork(info.unpack(argument), first);
    byte[] written = bytes(first);

    Info<T>.Template read = info.deserializeFromNetwork(first);
    assertFalse(first.isReadable(), "template read all bytes");
    FriendlyByteBuf second = new FriendlyByteBuf(Unpooled.buffer());
    info.serializeToNetwork(read, second);
    assertArrayEquals(written, bytes(second));
  }

  @Test
  void templateNetworkRoundTrip() {
    assertNetworkRoundTrip(ResourceOrTagKeyArgument.key());
    assertNetworkRoundTrip(ResourceOrTagKeyArgument.registry(Registries.ITEM));
  }

  @Test
  void templateReadsTheRegistry() {
    Info<?> info = new Info<>();
    FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
    buffer.writeIdentifier(Registries.ITEM.identifier());
    JsonObject json = new JsonObject();
    writeJson(info, buffer, json);
    assertEquals("minecraft:item", json.get("registry").getAsString());

    FriendlyByteBuf empty = new FriendlyByteBuf(Unpooled.buffer());
    empty.writeUtf("");
    JsonObject emptyJson = new JsonObject();
    writeJson(info, empty, emptyJson);
    assertTrue(emptyJson.isEmpty(), "no registry writes no JSON");
  }

  /** Reads a template from the buffer and writes it as JSON */
  private static <T> void writeJson(Info<T> info, FriendlyByteBuf buffer, JsonObject json) {
    info.serializeToJson(info.deserializeFromNetwork(buffer), json);
  }
}
