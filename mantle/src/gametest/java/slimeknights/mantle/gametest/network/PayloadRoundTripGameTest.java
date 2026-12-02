package slimeknights.mantle.gametest.network;

import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import slimeknights.mantle.network.MantleNetwork;
import slimeknights.mantle.network.packet.DropLecternBookPacket;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Every payload registered on Mantle's network survives its registered codec (T-002).
 * WHY a GameTest: the registered codecs exist only after Mantle's initializer ran, with world registries for the buffer.
 */
public class PayloadRoundTripGameTest {
  /** One payload per registered type; a new payload needs a sample here or the test fails */
  private static List<CustomPacketPayload> samples() {
    return List.of(new DropLecternBookPacket(new BlockPos(1, -64, 300)));
  }

  /** Encodes and decodes the payload with the codec, failing if it changed or bytes are left */
  @SuppressWarnings("unchecked")  // the codec was registered for this payload's type id
  private static void roundTrip(StreamCodec<RegistryFriendlyByteBuf, ?> codec, CustomPacketPayload payload, RegistryFriendlyByteBuf buffer) {
    StreamCodec<RegistryFriendlyByteBuf, CustomPacketPayload> typed = (StreamCodec<RegistryFriendlyByteBuf, CustomPacketPayload>) codec;
    typed.encode(buffer, payload);
    CustomPacketPayload read = typed.decode(buffer);
    if (buffer.isReadable()) {
      throw new AssertionError(buffer.readableBytes() + " bytes left after decoding " + payload);
    }
    if (!payload.equals(read)) {
      throw new AssertionError(payload + " became " + read);
    }
  }

  @GameTest
  public void everyMantlePayloadRoundTrips(GameTestHelper helper) {
    Map<Identifier, StreamCodec<RegistryFriendlyByteBuf, ?>> codecs = MantleNetwork.INSTANCE.registeredCodecs();
    List<String> failures = new ArrayList<>();
    List<Identifier> sampled = new ArrayList<>();
    for (CustomPacketPayload payload : samples()) {
      Identifier id = payload.type().id();
      sampled.add(id);
      StreamCodec<RegistryFriendlyByteBuf, ?> codec = codecs.get(id);
      if (codec == null) {
        failures.add(id + " has a sample but is not registered");
        continue;
      }
      RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
      try {
        roundTrip(codec, payload, buffer);
      } catch (RuntimeException | AssertionError e) {
        failures.add(id + ": " + e.getMessage());
      } finally {
        buffer.release();
      }
    }
    codecs.keySet().stream().filter(id -> !sampled.contains(id)).forEach(id -> failures.add(id + " is registered without a sample"));
    helper.assertTrue(failures.isEmpty(), "payload round trips failed: " + failures);
    helper.succeed();
  }
}
