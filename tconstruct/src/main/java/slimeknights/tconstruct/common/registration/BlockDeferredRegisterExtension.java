package slimeknights.tconstruct.common.registration;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import slimeknights.mantle.registration.deferred.BlockDeferredRegister;
import slimeknights.mantle.registration.deferred.RegistryObject;
import slimeknights.tconstruct.common.registration.GeodeItemObject.GeodeStyle;

import java.util.function.UnaryOperator;

/** Block register with Tinkers' extra shapes, such as geodes */
public class BlockDeferredRegisterExtension extends BlockDeferredRegister {
  public BlockDeferredRegisterExtension(String modID) {
    super(modID);
  }

  /**
   * Registers a geode: the shard item plus crystal block, budding block, three buds and a cluster.
   * @param name       Geode name, also the shard id
   * @param style      Map color, sounds and light of the geode
   * @param itemProps  Applied to the properties of the shard and of each block item
   * @return The geode object, resolving to the shard
   */
  public GeodeItemObject registerGeode(String name, GeodeStyle style, UnaryOperator<Item.Properties> itemProps) {
    ResourceKey<Item> shardKey = key(Registries.ITEM, name);
    RegistryObject<Item> shard = itemRegister.register(name, () -> new Item(itemProps.apply(new Item.Properties().setId(shardKey))));
    return new GeodeItemObject(shard, this, style, itemProps);
  }
}
