package slimeknights.mantle.gametest.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import org.joml.Vector3f;
import slimeknights.mantle.data.loadable.Loadable;
import slimeknights.mantle.data.loadable.Loadables;
import slimeknights.mantle.data.loadable.common.BlockStateLoadable;
import slimeknights.mantle.data.loadable.common.ColorLoadable;
import slimeknights.mantle.data.loadable.common.DisplayContextLoadable;
import slimeknights.mantle.data.loadable.common.IngredientLoadable;
import slimeknights.mantle.data.loadable.common.ItemStackLoadable;
import slimeknights.mantle.data.loadable.common.NBTLoadable;
import slimeknights.mantle.data.loadable.common.Vector3fLoadable;
import slimeknights.mantle.data.loadable.field.ContextKey;
import slimeknights.mantle.data.loadable.primitive.BooleanLoadable;
import slimeknights.mantle.data.loadable.primitive.CharacterLoadable;
import slimeknights.mantle.data.loadable.primitive.DoubleLoadable;
import slimeknights.mantle.data.loadable.primitive.FloatLoadable;
import slimeknights.mantle.data.loadable.primitive.IdentifierLoadable;
import slimeknights.mantle.data.loadable.primitive.IntLoadable;
import slimeknights.mantle.data.loadable.primitive.LongLoadable;
import slimeknights.mantle.data.loadable.primitive.StringLoadable;
import slimeknights.mantle.util.typed.TypedMap;
import slimeknights.mantle.util.typed.TypedMapBuilder;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Every public loadable constant of Mantle's M1 API survives JSON and the network (T-001).
 * WHY a GameTest: item stacks need bound components and enchantments need the world's registries, both only in a world.
 * WHY compare JSON: item stacks, ingredients and loot entries have no equals; a value that writes the same JSON again
 * lost nothing the loadable stores.
 */
public class LoadableRoundTripGameTest {
  /** Classes whose public loadable constants make up the API; a new constant there needs a sample below */
  private static final List<Class<?>> HOLDERS = List.of(
    Loadables.class, ItemStackLoadable.class, IngredientLoadable.class, ColorLoadable.class, BlockStateLoadable.class,
    NBTLoadable.class, Vector3fLoadable.class, DisplayContextLoadable.class, BooleanLoadable.class, CharacterLoadable.class,
    DoubleLoadable.class, FloatLoadable.class, IntLoadable.class, LongLoadable.class, StringLoadable.class, IdentifierLoadable.class);

  /** One value to round-trip with a loadable */
  private record Sample<T>(String name, Loadable<T> loadable, T value) {}

  /** Creates a sample, keeping the value typed to the loadable */
  private static <T> Sample<T> sample(String name, Loadable<T> loadable, T value) {
    return new Sample<>(name, loadable, value);
  }

  /** Gets a stick with a custom name, so component loadables have components to keep */
  private static ItemStack namedStick(int count) {
    ItemStack stack = new ItemStack(Items.STICK, count);
    stack.set(DataComponents.CUSTOM_NAME, Component.literal("round trip"));
    return stack;
  }

  /** Samples for the registry and common loadables in {@link Loadables} */
  private static void addLoadables(List<Sample<?>> samples, RegistryAccess registries) {
    samples.add(sample("IDENTIFIER", Loadables.IDENTIFIER, Identifier.fromNamespaceAndPath("mantle", "test/path")));
    samples.add(sample("SOUND_EVENT", Loadables.SOUND_EVENT, BuiltInRegistries.SOUND_EVENT.getValue(Identifier.withDefaultNamespace("block.anvil.land"))));
    samples.add(sample("FLUID", Loadables.FLUID, Fluids.WATER));
    samples.add(sample("MOB_EFFECT", Loadables.MOB_EFFECT, MobEffects.SPEED.value()));
    samples.add(sample("BLOCK", Loadables.BLOCK, Blocks.STONE));
    samples.add(sample("ENTITY_TYPE", Loadables.ENTITY_TYPE, EntityTypes.PIG));
    samples.add(sample("ITEM", Loadables.ITEM, Items.STICK));
    samples.add(sample("POTION", Loadables.POTION, Potions.SWIFTNESS.value()));
    samples.add(sample("PARTICLE_TYPE", Loadables.PARTICLE_TYPE, ParticleTypes.FLAME));
    samples.add(sample("BLOCK_ENTITY_TYPE", Loadables.BLOCK_ENTITY_TYPE, BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("chest"))));
    samples.add(sample("ATTRIBUTE", Loadables.ATTRIBUTE, Attributes.ATTACK_DAMAGE.value()));
    samples.add(sample("RECIPE_TYPE", Loadables.RECIPE_TYPE, RecipeType.CRAFTING));
    samples.add(sample("ENCHANTMENT", Loadables.ENCHANTMENT, registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS)));
    samples.add(sample("NON_EMPTY_FLUID", Loadables.NON_EMPTY_FLUID, Fluids.LAVA));
    samples.add(sample("NON_EMPTY_BLOCK", Loadables.NON_EMPTY_BLOCK, Blocks.DIRT));
    samples.add(sample("NON_EMPTY_ITEM", Loadables.NON_EMPTY_ITEM, Items.APPLE));
    samples.add(sample("FLUID_TAG", Loadables.FLUID_TAG, TagKey.create(Registries.FLUID, Identifier.withDefaultNamespace("water"))));
    samples.add(sample("MOB_EFFECT_TAG", Loadables.MOB_EFFECT_TAG, TagKey.create(Registries.MOB_EFFECT, Identifier.fromNamespaceAndPath("mantle", "effects"))));
    samples.add(sample("BLOCK_TAG", Loadables.BLOCK_TAG, BlockTags.LOGS));
    samples.add(sample("ENCHANTMENT_TAG", Loadables.ENCHANTMENT_TAG, TagKey.create(Registries.ENCHANTMENT, Identifier.withDefaultNamespace("curse"))));
    samples.add(sample("ENTITY_TYPE_TAG", Loadables.ENTITY_TYPE_TAG, TagKey.create(Registries.ENTITY_TYPE, Identifier.withDefaultNamespace("undead"))));
    samples.add(sample("ITEM_TAG", Loadables.ITEM_TAG, TagKey.create(Registries.ITEM, Identifier.withDefaultNamespace("planks"))));
    samples.add(sample("POTION_TAG", Loadables.POTION_TAG, TagKey.create(Registries.POTION, Identifier.fromNamespaceAndPath("mantle", "potions"))));
    samples.add(sample("BLOCK_ENTITY_TYPE_TAG", Loadables.BLOCK_ENTITY_TYPE_TAG, TagKey.create(Registries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath("mantle", "gauge_blacklist"))));
    samples.add(sample("DAMAGE_TYPE_TAG", Loadables.DAMAGE_TYPE_TAG, TagKey.create(Registries.DAMAGE_TYPE, Identifier.withDefaultNamespace("is_fire"))));
    samples.add(sample("DAMAGE_TYPE_KEY", Loadables.DAMAGE_TYPE_KEY, DamageTypes.FALL));
    samples.add(sample("ENCHANTMENT_KEY", Loadables.ENCHANTMENT_KEY, Enchantments.SHARPNESS));
    samples.add(sample("LOOT_ENTRY", Loadables.LOOT_ENTRY, LootItem.lootTableItem(Items.STICK).build()));
    samples.add(sample("ROTATION", Loadables.ROTATION, 90));
    samples.add(sample("DIRECTION", Loadables.DIRECTION, Direction.NORTH));
  }

  /** Samples for stacks, ingredients and the other common loadables */
  private static void addCommon(List<Sample<?>> samples) {
    samples.add(sample("OPTIONAL_ITEM", ItemStackLoadable.OPTIONAL_ITEM, new ItemStack(Items.STICK)));
    samples.add(sample("OPTIONAL_ITEM empty", ItemStackLoadable.OPTIONAL_ITEM, ItemStack.EMPTY));
    samples.add(sample("OPTIONAL_STACK", ItemStackLoadable.OPTIONAL_STACK, new ItemStack(Items.STICK, 5)));
    samples.add(sample("OPTIONAL_STACK empty", ItemStackLoadable.OPTIONAL_STACK, ItemStack.EMPTY));
    samples.add(sample("OPTIONAL_ITEM_COMPONENTS", ItemStackLoadable.OPTIONAL_ITEM_COMPONENTS, namedStick(1)));
    samples.add(sample("OPTIONAL_STACK_COMPONENTS", ItemStackLoadable.OPTIONAL_STACK_COMPONENTS, namedStick(3)));
    samples.add(sample("REQUIRED_ITEM", ItemStackLoadable.REQUIRED_ITEM, new ItemStack(Items.APPLE)));
    samples.add(sample("REQUIRED_STACK", ItemStackLoadable.REQUIRED_STACK, new ItemStack(Items.APPLE, 7)));
    samples.add(sample("REQUIRED_ITEM_COMPONENTS", ItemStackLoadable.REQUIRED_ITEM_COMPONENTS, namedStick(1)));
    samples.add(sample("REQUIRED_STACK_COMPONENTS", ItemStackLoadable.REQUIRED_STACK_COMPONENTS, namedStick(2)));
    samples.add(sample("IngredientLoadable.DISALLOW_EMPTY", IngredientLoadable.DISALLOW_EMPTY, Ingredient.of(Items.STICK, Items.APPLE)));
    samples.add(sample("IngredientLoadable.OPTIONAL", IngredientLoadable.OPTIONAL, Optional.of(Ingredient.of(Items.STICK))));
    samples.add(sample("IngredientLoadable.OPTIONAL empty", IngredientLoadable.OPTIONAL, Optional.empty()));
    samples.add(sample("ColorLoadable.ALPHA", ColorLoadable.ALPHA, 0x80FF2010));
    samples.add(sample("ColorLoadable.NO_ALPHA", ColorLoadable.NO_ALPHA, 0x00FF2010));
    samples.add(sample("BlockStateLoadable.ALL", BlockStateLoadable.ALL, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X)));
    samples.add(sample("BlockStateLoadable.DIFFERENCE", BlockStateLoadable.DIFFERENCE, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z)));
    CompoundTag tag = new CompoundTag();
    tag.putInt("count", 3);
    tag.putString("name", "round trip");
    samples.add(sample("NBTLoadable.DISALLOW_STRING", NBTLoadable.DISALLOW_STRING, tag));
    samples.add(sample("NBTLoadable.ALLOW_STRING", NBTLoadable.ALLOW_STRING, tag.copy()));
    samples.add(sample("Vector3fLoadable.INSTANCE", Vector3fLoadable.INSTANCE, new Vector3f(1, 0, 2.5f)));
    samples.add(sample("DisplayContextLoadable.INSTANCE", DisplayContextLoadable.INSTANCE, ItemDisplayContext.GUI));
  }

  /** Samples for the primitive loadables */
  private static void addPrimitives(List<Sample<?>> samples) {
    samples.add(sample("BooleanLoadable.INSTANCE", BooleanLoadable.INSTANCE, true));
    samples.add(sample("CharacterLoadable.INSTANCE", CharacterLoadable.INSTANCE, 'x'));
    samples.add(sample("DoubleLoadable.ANY", DoubleLoadable.ANY, -1.5));
    samples.add(sample("DoubleLoadable.FROM_ZERO", DoubleLoadable.FROM_ZERO, 2.5));
    samples.add(sample("DoubleLoadable.PERCENT", DoubleLoadable.PERCENT, 0.25));
    samples.add(sample("FloatLoadable.ANY", FloatLoadable.ANY, -1.5f));
    samples.add(sample("FloatLoadable.FROM_ZERO", FloatLoadable.FROM_ZERO, 2.5f));
    samples.add(sample("FloatLoadable.PERCENT", FloatLoadable.PERCENT, 0.75f));
    samples.add(sample("IntLoadable.ANY_FULL", IntLoadable.ANY_FULL, Integer.MIN_VALUE));
    samples.add(sample("IntLoadable.ANY_SHORT", IntLoadable.ANY_SHORT, -300));
    samples.add(sample("IntLoadable.ANY_BYTE", IntLoadable.ANY_BYTE, -5));
    samples.add(sample("IntLoadable.FROM_MINUS_ONE", IntLoadable.FROM_MINUS_ONE, -1));
    samples.add(sample("IntLoadable.FROM_ZERO", IntLoadable.FROM_ZERO, 0));
    samples.add(sample("IntLoadable.FROM_ONE", IntLoadable.FROM_ONE, 7));
    samples.add(sample("LongLoadable.ANY", LongLoadable.ANY, Long.MAX_VALUE));
    samples.add(sample("LongLoadable.FROM_ZERO", LongLoadable.FROM_ZERO, 0L));
    samples.add(sample("LongLoadable.FROM_ONE", LongLoadable.FROM_ONE, 9L));
    samples.add(sample("StringLoadable.DEFAULT", StringLoadable.DEFAULT, "round trip"));
  }

  /** Gets every sample */
  private static List<Sample<?>> samples(GameTestHelper helper) {
    List<Sample<?>> samples = new ArrayList<>();
    addLoadables(samples, helper.getLevel().registryAccess());
    addCommon(samples);
    addPrimitives(samples);
    return samples;
  }

  /** Writes the sample to JSON and to the network, reads both back and compares the JSON each value writes */
  private static <T> void roundTrip(Sample<T> sample, TypedMap context, RegistryAccess registries) {
    Loadable<T> loadable = sample.loadable();
    JsonElement expected = loadable.serialize(sample.value());
    T fromJson = loadable.convert(expected, sample.name(), context);
    if (!expected.equals(loadable.serialize(fromJson))) {
      throw new AssertionError("JSON changed: " + expected + " became " + loadable.serialize(fromJson));
    }
    RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
    try {
      loadable.encode(buffer, sample.value());
      T fromNetwork = loadable.decode(buffer, context);
      if (buffer.isReadable()) {
        throw new AssertionError(buffer.readableBytes() + " bytes left after decoding");
      }
      if (!expected.equals(loadable.serialize(fromNetwork))) {
        throw new AssertionError("network changed: " + expected + " became " + loadable.serialize(fromNetwork));
      }
    } finally {
      buffer.release();
    }
  }

  @GameTest
  public void everyLoadableRoundTrips(GameTestHelper helper) {
    RegistryAccess registries = helper.getLevel().registryAccess();
    TypedMap context = TypedMapBuilder.builder().put(ContextKey.REGISTRIES, registries).build();
    List<String> failures = new ArrayList<>();
    for (Sample<?> sample : samples(helper)) {
      try {
        roundTrip(sample, context, registries);
      } catch (RuntimeException | AssertionError e) {
        failures.add(sample.name() + ": " + e.getMessage());
      }
    }
    helper.assertTrue(failures.isEmpty(), "round trips failed: " + String.join("; ", failures));
    helper.succeed();
  }

  @GameTest
  public void emptyValuesAreRefusedWhereRequired(GameTestHelper helper) {
    List<String> accepted = new ArrayList<>();
    checkRefused(Loadables.NON_EMPTY_FLUID, "\"minecraft:empty\"", "NON_EMPTY_FLUID", accepted);
    checkRefused(Loadables.NON_EMPTY_BLOCK, "\"minecraft:air\"", "NON_EMPTY_BLOCK", accepted);
    checkRefused(Loadables.NON_EMPTY_ITEM, "\"minecraft:air\"", "NON_EMPTY_ITEM", accepted);
    checkRefused(ItemStackLoadable.REQUIRED_ITEM, "\"minecraft:air\"", "REQUIRED_ITEM", accepted);
    checkRefused(Loadables.ROTATION, "45", "ROTATION 45", accepted);
    checkRefused(IntLoadable.FROM_MINUS_ONE, "-2", "FROM_MINUS_ONE -2", accepted);
    helper.assertTrue(accepted.isEmpty(), "accepted invalid values: " + accepted);
    helper.succeed();
  }

  /** Records the name if the loadable parses JSON it should refuse */
  private static void checkRefused(Loadable<?> loadable, String json, String name, List<String> accepted) {
    try {
      loadable.convert(JsonParser.parseString(json), name);
      accepted.add(name);
    } catch (RuntimeException expected) {
      // refused, as it should be
    }
  }

  /** Every public loadable constant in the API classes has a sample, so the round trip test covers new ones too */
  @GameTest
  public void everyLoadableConstantHasASample(GameTestHelper helper) {
    Set<Object> sampled = Collections.newSetFromMap(new IdentityHashMap<>());
    samples(helper).forEach(sample -> sampled.add(sample.loadable()));
    List<String> missing = new ArrayList<>();
    for (Class<?> holder : HOLDERS) {
      for (Field field : holder.getDeclaredFields()) {
        int modifiers = field.getModifiers();
        if (Modifier.isPublic(modifiers) && Modifier.isStatic(modifiers) && Loadable.class.isAssignableFrom(field.getType())) {
          try {
            if (!sampled.contains(field.get(null))) {
              missing.add(holder.getSimpleName() + "." + field.getName());
            }
          } catch (IllegalAccessException e) {
            missing.add(holder.getSimpleName() + "." + field.getName() + " (not readable)");
          }
        }
      }
    }
    helper.assertTrue(missing.isEmpty(), "loadables without a round trip sample: " + missing);
    helper.succeed();
  }
}
