package slimeknights.tconstruct.common.registration;

import slimeknights.mantle.registration.deferred.BlockDeferredRegister;

/** Block register with Tinkers' extra shapes, such as geodes */
public class BlockDeferredRegisterExtension extends BlockDeferredRegister {
  public BlockDeferredRegisterExtension(String modID) {
    super(modID);
  }

  // TODO(T-21b): registerGeode and GeodeItemObject; they need the crystal blocks from world/block
}
