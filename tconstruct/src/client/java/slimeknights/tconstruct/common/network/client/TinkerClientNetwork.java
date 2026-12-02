package slimeknights.tconstruct.common.network.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;
import slimeknights.tconstruct.common.network.UpdateNeighborsPacket;

/** Client receivers for Tinkers' clientbound payloads; types are registered by TinkerNetwork.setup */
public final class TinkerClientNetwork {
  /** Same recursion limit vanilla uses for neighbor shape updates */
  private static final int UPDATE_LIMIT = 511;

  private TinkerClientNetwork() {}

  /** Registers every receiver; call once from the client entrypoint */
  public static void register() {
    boolean registered = ClientPlayNetworking.registerGlobalReceiver(UpdateNeighborsPacket.TYPE, (payload, context) -> handleUpdateNeighbors(payload, context.client().level));
    // a false result means another receiver owns the type and ours would never run
    if (!registered) {
      throw new IllegalStateException("Payload " + UpdateNeighborsPacket.TYPE.id() + " already has a client receiver; register it only once");
    }
  }

  /** Updates neighbor shapes around the changed block, as the server would have */
  static void handleUpdateNeighbors(UpdateNeighborsPacket packet, @Nullable ClientLevel level) {
    // receivers run on the client thread; the level is null only while not in a world
    if (level == null) {
      return;
    }
    packet.state().updateNeighbourShapes(level, packet.pos(), Block.UPDATE_CLIENTS, UPDATE_LIMIT);
    packet.state().updateIndirectNeighbourShapes(level, packet.pos(), Block.UPDATE_CLIENTS, UPDATE_LIMIT);
  }
}
