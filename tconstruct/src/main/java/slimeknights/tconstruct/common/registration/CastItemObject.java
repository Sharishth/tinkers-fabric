package slimeknights.tconstruct.common.registration;

import lombok.Getter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import slimeknights.mantle.registration.object.ItemObject;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Deferred wrapper holding gold, sand, and red sand casts.
 * The object itself resolves to the gold cast.
 */
public class CastItemObject extends ItemObject<Item> {
  /** Base name of the cast, such as {@code tconstruct:ingot} */
  @Getter
  private final Identifier name;
  private final Supplier<? extends Item> sand;
  private final Supplier<? extends Item> redSand;
  /** Tag holding every single use (sand) cast of this shape */
  @Getter
  private final TagKey<Item> singleUseTag;
  /** Tag holding every multi use (gold) cast of this shape */
  @Getter
  private final TagKey<Item> multiUseTag;

  /** Creates an object for already registered casts */
  public CastItemObject(Identifier name, Item gold, Item sand, Item redSand) {
    super(BuiltInRegistries.ITEM, gold);
    this.name = name;
    this.sand = () -> sand;
    this.redSand = () -> redSand;
    this.singleUseTag = makeTag("single_use");
    this.multiUseTag = makeTag("multi_use");
  }

  /** Creates an object for casts that resolve once registered */
  public CastItemObject(Identifier name, ItemObject<? extends Item> gold, Supplier<? extends Item> sand, Supplier<? extends Item> redSand) {
    super(gold);
    this.name = name;
    this.sand = sand;
    this.redSand = redSand;
    this.singleUseTag = makeTag("single_use");
    this.multiUseTag = makeTag("multi_use");
  }

  /**
   * Makes the cast tag of the given use type.
   * @param type  Use type, {@code single_use} or {@code multi_use}
   * @return  Tag such as {@code tconstruct:casts/single_use/ingot}
   */
  protected TagKey<Item> makeTag(String type) {
    return TagKey.create(Registries.ITEM, name.withPrefix("casts/" + type + '/'));
  }

  /**
   * Gets the yellow sand variant
   * @return  Yellow sand variant
   */
  public Item getSand() {
    return Objects.requireNonNull(this.sand.get(), "CastItemObject missing sand");
  }

  /**
   * Gets the red sand variant
   * @return  Red sand variant
   */
  public Item getRedSand() {
    return Objects.requireNonNull(this.redSand.get(), "CastItemObject missing red sand");
  }

  /**
   * Gets a list of all variants
   * @return  Gold, sand and red sand casts, in that order
   */
  public List<Item> values() {
    return List.of(this.get(), this.getSand(), this.getRedSand());
  }
}
