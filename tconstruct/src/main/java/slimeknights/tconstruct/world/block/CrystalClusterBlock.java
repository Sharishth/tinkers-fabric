package slimeknights.tconstruct.world.block;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Slime crystal bud or cluster that chimes when a projectile hits it */
public class CrystalClusterBlock extends AmethystClusterBlock {
  private final SoundEvent chimeSound;

  /**
   * Creates the block.
   * @param chimeSound  Sound played when a projectile hits it
   * @param height      Height in pixels, as vanilla amethyst clusters
   * @param width       Inset from the block edge in pixels
   * @param props       Block properties
   */
  public CrystalClusterBlock(SoundEvent chimeSound, float height, float width, Properties props) {
    super(height, width, props);
    this.chimeSound = chimeSound;
  }

  @Override
  protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
    CrystalBlock.playChime(level, state, hit, chimeSound);
  }
}
