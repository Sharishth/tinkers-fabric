package slimeknights.tconstruct.common.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import slimeknights.tconstruct.TConstruct;

/**
 * Tells clients to update the neighbors of a changed block.
 * Used when breaking blocks in contexts where vanilla suppresses the update; the client receiver lives in src/client.
 * @param state  State the block changed to
 * @param pos    Position of the block
 */
public record UpdateNeighborsPacket(BlockState state, BlockPos pos) implements CustomPacketPayload {
  public static final Type<UpdateNeighborsPacket> TYPE = new Type<>(TConstruct.getResource("update_neighbors"));
  public static final StreamCodec<ByteBuf, UpdateNeighborsPacket> STREAM_CODEC = StreamCodec.composite(
    ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY), UpdateNeighborsPacket::state,
    BlockPos.STREAM_CODEC, UpdateNeighborsPacket::pos,
    UpdateNeighborsPacket::new);

  @Override
  public Type<UpdateNeighborsPacket> type() {
    return TYPE;
  }
}
