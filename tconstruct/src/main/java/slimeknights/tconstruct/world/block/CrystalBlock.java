package slimeknights.tconstruct.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Slime crystal block that chimes when a projectile hits it, like amethyst */
public class CrystalBlock extends Block {
  private final SoundEvent chimeSound;

  public CrystalBlock(SoundEvent chimeSound, Properties props) {
    super(props);
    this.chimeSound = chimeSound;
  }

  @Override
  protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
    playChime(level, state, hit, chimeSound);
  }

  /**
   * Plays the hit sound and the chime at the hit block, at a random pitch, as upstream did.
   * @param level  Level of the block; nothing plays on the client
   * @param state  Block hit
   * @param hit    Hit result
   * @param chime  Chime sound of the crystal
   */
  static void playChime(Level level, BlockState state, BlockHitResult hit, SoundEvent chime) {
    if (level.isClientSide()) {
      return;
    }
    BlockPos pos = hit.getBlockPos();
    level.playSound(null, pos, state.getSoundType().getHitSound(), SoundSource.BLOCKS, 1.0F, 0.5F + level.getRandom().nextFloat() * 1.2F);
    level.playSound(null, pos, chime, SoundSource.BLOCKS, 1.0F, 0.5F + level.getRandom().nextFloat() * 1.2F);
  }
}
