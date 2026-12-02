package slimeknights.tconstruct.common.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.LevelAccessor;
import org.jspecify.annotations.Nullable;
import slimeknights.mantle.network.NetworkWrapper;
import slimeknights.tconstruct.TConstruct;

/**
 * Network for every Tinkers payload (D-23).
 * Upstream's network version string is gone: Fabric has no per-channel versions (see PORTING.md).
 */
public class TinkerNetwork extends NetworkWrapper {
  private static @Nullable TinkerNetwork instance = null;

  private TinkerNetwork() {
    super(TConstruct.MOD_ID);
  }

  /** Gets the instance of the network */
  public static TinkerNetwork getInstance() {
    if (instance == null) {
      throw new IllegalStateException("Attempt to call network getInstance before network is setup");
    }
    return instance;
  }

  /**
   * Creates the network and registers every payload type; called once from the common entrypoint.
   * Clientbound receivers are registered by the client entrypoint.
   */
  public static void setup() {
    if (instance != null) {
      return;
    }
    TinkerNetwork network = new TinkerNetwork();
    instance = network;

    // shared
    // TODO(T-52): InventorySlotSyncPacket (clientbound); its receiver writes into block entity item storage (Transfer API)
    network.registerClientbound(UpdateNeighborsPacket.TYPE, UpdateNeighborsPacket.STREAM_CODEC);
    // TODO(T-74): GeneratePartTexturesPacket (clientbound)
    // TODO(T-34): SyncPersistentDataPacket (clientbound), needs the player persistent data attachment
    // TODO(T-66): gadgets EntityMovementChangePacket
    // TODO(T-40): tables StationTabPacket, TinkerStationRenamePacket, UpdateCraftingRecipePacket, TinkerStationSelectionPacket, UpdateTinkerSlotLayoutsPacket, UpdateStationScreenPacket, UpdateTinkerStationRecipePacket
    // TODO(T-30): tools UpdateMaterialsPacket, UpdateMaterialStatsPacket, UpdateMaterialTraitsPacket
    // TODO(T-32): UpdateToolDefinitionDataPacket
    // TODO(T-57): ToolContainerFluidUpdatePacket
    // TODO(T-63): SyncProjectileModifiersPacket
    // TODO(T-35): modifiers TinkerControlPacket, InteractWithAirPacket, UpdateModifiersPacket, PushBlockRowPacket
    // TODO(T-51): UpdateFluidEffectsPacket
    // TODO(T-52): smeltery FluidUpdatePacket, FaucetActivationPacket, ChannelFlowPacket
    // TODO(T-53): SmelteryTankUpdatePacket, StructureUpdatePacket, SmelteryFluidClickedPacket, StructureErrorPositionPacket
  }

  /**
   * Same as {@link #sendToClientsAround(CustomPacketPayload, ServerLevel, BlockPos)}, but checks that the level is a server level
   * @param payload   Payload to send
   * @param level     Level instance, does nothing unless it is a server level
   * @param position  Target position
   */
  public void sendToClientsAround(CustomPacketPayload payload, @Nullable LevelAccessor level, BlockPos position) {
    if (level instanceof ServerLevel server) {
      sendToClientsAround(payload, server, position);
    }
  }

  /**
   * Sends a payload to one player, or to the whole player list.
   * @param targetedPlayer  Main player to target, if null uses whole list
   * @param playerList      Player list to use if main player is null
   * @param payload         Payload to send
   */
  public void sendToPlayerList(@Nullable ServerPlayer targetedPlayer, PlayerList playerList, CustomPacketPayload payload) {
    if (targetedPlayer != null) {
      sendTo(payload, targetedPlayer);
    } else {
      for (ServerPlayer player : playerList.getPlayers()) {
        sendTo(payload, player);
      }
    }
  }
}
