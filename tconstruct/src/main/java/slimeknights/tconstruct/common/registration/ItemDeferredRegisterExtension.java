package slimeknights.tconstruct.common.registration;

import net.minecraft.world.item.Item;
import slimeknights.mantle.registration.deferred.ItemDeferredRegister;
import slimeknights.mantle.registration.object.ItemObject;

import java.util.function.Function;

/** Item register with Tinkers' extra shapes, such as casts */
public class ItemDeferredRegisterExtension extends ItemDeferredRegister {
  public ItemDeferredRegisterExtension(String modID) {
    super(modID);
  }

  /**
   * Registers a set of three cast items at once.
   * @param name     Base name of cast
   * @param factory  Creates each cast from its own id-stamped properties (D-18), for example {@code Item::new}
   * @return  Object containing casts
   */
  public CastItemObject registerCast(String name, Function<Item.Properties, ? extends Item> factory) {
    ItemObject<Item> cast = register(name + "_cast", factory);
    ItemObject<Item> sandCast = register(name + "_sand_cast", factory);
    ItemObject<Item> redSandCast = register(name + "_red_sand_cast", factory);
    return new CastItemObject(resource(name), cast, sandCast, redSandCast);
  }

  // TODO(T-43): registerCast(ItemObject<? extends IMaterialItem>, props) for part casts (PartCastItem)
}
