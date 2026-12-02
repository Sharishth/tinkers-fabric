package slimeknights.tconstruct.common.network;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Round trips the payload codec; delivery to a client is covered by the client game tests */
class UpdateNeighborsPacketTest {
  @BeforeAll
  static void setup() {
    // block state ids come from the built-in block registry
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
  }

  @Test
  void codecKeepsStateAndPosition() {
    BlockState state = Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    UpdateNeighborsPacket packet = new UpdateNeighborsPacket(state, new BlockPos(-3, 70, 12));
    ByteBuf buffer = Unpooled.buffer();
    UpdateNeighborsPacket.STREAM_CODEC.encode(buffer, packet);
    UpdateNeighborsPacket decoded = UpdateNeighborsPacket.STREAM_CODEC.decode(buffer);
    assertEquals(packet, decoded, "a non-default state survives, not just the block");
    assertFalse(buffer.isReadable(), "decode reads every byte encode wrote");
  }
}
