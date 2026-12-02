package slimeknights.mantle.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.Dynamic2CommandExceptionType;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import slimeknights.mantle.command.argument.RegistryTagSource;
import slimeknights.mantle.command.argument.TagSource;
import slimeknights.mantle.command.argument.TagSourceArgument;
import slimeknights.mantle.util.TranslationHelper;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Command to list all tags for an entry */
public class TagsForCommand {
  /** Tag type cannot be found */
  protected static final Dynamic2CommandExceptionType VALUE_NOT_FOUND = new Dynamic2CommandExceptionType((type, name) -> TranslationHelper.translatable("command.mantle.tags_for.not_found", type, name));
  /** Sorts tag ids by namespace, then path, like upstream's compareNamespaced */
  private static final Comparator<Identifier> NAMESPACED_ORDER = Comparator.comparing(Identifier::getNamespace).thenComparing(Identifier::getPath);
  /** Partial tick for server side ray casts */
  private static final float FULL_TICK = 1F;
  /** Extra room around the look ray when searching for entities, as vanilla's own entity pick uses */
  private static final double ENTITY_SEARCH_MARGIN = 1;

  /* Missing target errors */
  private static final Component NO_HELD_BLOCK = Component.translatable("command.mantle.tags_for.no_held_block");
  private static final Component NO_HELD_ENTITY = Component.translatable("command.mantle.tags_for.no_held_entity");
  private static final Component NO_HELD_POTION = Component.translatable("command.mantle.tags_for.no_held_potion");
  private static final Component NO_HELD_FLUID = Component.translatable("command.mantle.tags_for.no_held_fluid");
  private static final Component NO_HELD_ENCHANTMENT = Component.translatable("command.mantle.tags_for.no_held_enchantment");
  private static final Component NO_TARGETED_BLOCK = Component.translatable("command.mantle.tags_for.no_targeted_block");
  private static final Component NO_TARGETED_FLUID = Component.translatable("command.mantle.tags_for.no_targeted_fluid");
  private static final Component NO_TARGETED_ENTITY = Component.translatable("command.mantle.tags_for.no_targeted_entity");
  private static final Component NO_TARGETED_BLOCK_ENTITY = Component.translatable("command.mantle.tags_for.no_targeted_block_entity");
  /** Value has no tags */
  private static final Component NO_TAGS = Component.translatable("command.mantle.tags_for.no_tags");

  /**
   * Registers this sub command with the root command
   * @param subCommand  Command builder
   */
  public static void register(LiteralArgumentBuilder<CommandSourceStack> subCommand) {
    subCommand.requires(source -> MantleCommand.requiresDebugInfoOrOp(source, MantleCommand.PERMISSION_GAME_COMMANDS))
      // by registry ID
      .then(Commands.literal("id").then(TagSourceArgument.argument().then(TagSourceArgument.valueArgument("name").executes(TagsForCommand::runForId))))
      // held item
      .then(Commands.literal("held")
        .then(Commands.literal("item").executes(TagsForCommand::heldItem))
        .then(Commands.literal("block").executes(TagsForCommand::heldBlock))
        .then(Commands.literal("enchantment").executes(TagsForCommand::heldEnchantments))
        .then(Commands.literal("fluid").executes(TagsForCommand::heldFluid))
        .then(Commands.literal("entity").executes(TagsForCommand::heldEntity))
        .then(Commands.literal("potion").executes(TagsForCommand::heldPotion)))
      // targeted
      .then(Commands.literal("targeted")
        .then(Commands.literal("block").executes(TagsForCommand::targetedBlock))
        .then(Commands.literal("block_entity").executes(TagsForCommand::targetedTileEntity))
        .then(Commands.literal("fluid").executes(TagsForCommand::targetedFluid))
        .then(Commands.literal("entity").executes(TagsForCommand::targetedEntity)));
  }

  /**
   * Prints the final list of owning tags
   * @param context     Command context
   * @param registry    Registry to output
   * @param value       Value to print
   * @param <T>         Collection type
   * @return  Number of tags printed
   */
  private static <T> int printOwningTags(CommandContext<CommandSourceStack> context, Registry<T> registry, T value) {
    return printOwningTags(context, new RegistryTagSource<>(registry), value, registry.getKey(value));
  }

  /**
   * Prints the final list of owning tags
   * @param context     Command context
   * @param registry    Tag source
   * @param value       Value to print
   * @param key         Value key for debug
   * @param <T>         Collection type
   * @return  Number of tags printed
   */
  private static <T> int printOwningTags(CommandContext<CommandSourceStack> context, TagSource<T> registry, T value, @Nullable Identifier key) {
    return printTags(context, registry.key(), key, registry.tagsFor(value).map(TagKey::location).toList());
  }

  /**
   * Prints the owning tags of a holder.
   * WHY holders: 26.x enchantments live in a world registry, so their tags are read from the holder, not a built-in registry.
   */
  private static <T> int printOwningTags(CommandContext<CommandSourceStack> context, ResourceKey<? extends Registry<T>> registryKey, Holder<T> holder) {
    Identifier key = holder.unwrapKey().map(ResourceKey::identifier).orElse(null);
    return printTags(context, registryKey, key, holder.tags().map(TagKey::location).toList());
  }

  /** Sends the tag list for one value, sorted by namespace */
  private static int printTags(CommandContext<CommandSourceStack> context, ResourceKey<? extends Registry<?>> registryKey, @Nullable Identifier key, List<Identifier> tags) {
    MutableComponent output = TranslationHelper.translatable("command.mantle.tags_for.success", registryKey.identifier(), String.valueOf(key));
    if (tags.isEmpty()) {
      output.append("\n* ").append(NO_TAGS);
    } else {
      tags.stream()
          .sorted(NAMESPACED_ORDER)
          .forEach(tag -> output.append("\n* " + tag));
    }
    context.getSource().sendSuccess(() -> output, true);
    return tags.size();
  }

  /** Sends a message saying the target is missing */
  private static int missing(CommandSourceStack source, Component message) {
    source.sendSuccess(() -> message, true);
    return 0;
  }


  /* Standard way: by ID */

  /** Run the registry ID subcommand */
  private static int runForId(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    return runForIdGeneric(context, TagSourceArgument.get(context));
  }

  /** Runs the registry ID subcommand making generics happy */
  private static <T> int runForIdGeneric(CommandContext<CommandSourceStack> context, TagSource<T> registry) throws CommandSyntaxException {
    Identifier name = context.getArgument("name", Identifier.class);
    // first, fetch value
    T value = registry.getValue(name);
    if (value == null) {
      throw VALUE_NOT_FOUND.create(registry.key().identifier(), name);
    }
    return printOwningTags(context, registry, value, name);
  }


  /* Held item, can extract some data from the stack */

  /** Gets the main hand stack of the player running the command */
  private static ItemStack heldStack(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    return context.getSource().getPlayerOrException().getMainHandItem();
  }

  /** Item tags for held item */
  private static int heldItem(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    return printOwningTags(context, BuiltInRegistries.ITEM, heldStack(context).getItem());
  }

  /** Block tags for held item */
  private static int heldBlock(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    Block block = Block.byItem(heldStack(context).getItem());
    if (block != Blocks.AIR) {
      return printOwningTags(context, BuiltInRegistries.BLOCK, block);
    }
    return missing(context.getSource(), NO_HELD_BLOCK);
  }

  /**
   * Fluid tags for held item.
   * WHY Fabric transfer: Forge's fluid handler capability is replaced by Fabric's item fluid storage lookup.
   */
  private static int heldFluid(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    ItemStack stack = heldStack(context);
    Fluid fluid = firstFluid(FluidStorage.ITEM.find(stack, ContainerItemContext.withConstant(stack)));
    if (fluid != null) {
      return printOwningTags(context, BuiltInRegistries.FLUID, fluid);
    }
    return missing(context.getSource(), NO_HELD_FLUID);
  }

  /** Gets the fluid in the first non-empty view, or null if the storage is missing or empty */
  @Nullable
  private static Fluid firstFluid(@Nullable Storage<FluidVariant> storage) {
    if (storage == null) {
      return null;
    }
    for (StorageView<FluidVariant> view : storage.nonEmptyViews()) {
      return view.getResource().getFluid();
    }
    return null;
  }

  /** Potion tags for held item */
  private static int heldPotion(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    PotionContents contents = heldStack(context).getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
    Optional<Holder<Potion>> potion = contents.potion();
    if (potion.isPresent()) {
      return printOwningTags(context, Registries.POTION, potion.get());
    }
    return missing(context.getSource(), NO_HELD_POTION);
  }

  /** Enchantment tags for each enchantment on the held item */
  private static int heldEnchantments(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    ItemEnchantments enchantments = heldStack(context).getEnchantments();
    if (enchantments.isEmpty()) {
      return missing(context.getSource(), NO_HELD_ENCHANTMENT);
    }
    int totalTags = 0;
    // print tags for each contained enchantment
    for (Holder<Enchantment> enchantment : enchantments.keySet()) {
      totalTags += printOwningTags(context, Registries.ENCHANTMENT, enchantment);
    }
    return totalTags;
  }

  /** Entity tags for held spawn egg */
  private static int heldEntity(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    ItemStack stack = heldStack(context);
    EntityType<?> type = stack.getItem() instanceof SpawnEggItem ? SpawnEggItem.getType(stack) : null;
    if (type != null) {
      return printOwningTags(context, BuiltInRegistries.ENTITY_TYPE, type);
    }
    return missing(context.getSource(), NO_HELD_ENTITY);
  }


  /* Targeted, based on look vector */

  /**
   * Gets the block the player looks at, within block reach.
   * WHY pick: 26.3 made Item.getPlayerPOVHitResult protected; Entity.pick is the same clip from the eyes.
   */
  @Nullable
  private static BlockHitResult targetedBlockHit(Player player, boolean includeFluids) {
    HitResult hit = player.pick(player.blockInteractionRange(), FULL_TICK, includeFluids);
    if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult blockHit) {
      return blockHit;
    }
    return null;
  }

  /** Gets the tags for the block being looked at */
  private static int targetedBlock(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    CommandSourceStack source = context.getSource();
    BlockHitResult blockTrace = targetedBlockHit(source.getPlayerOrException(), false);
    if (blockTrace != null) {
      return printOwningTags(context, BuiltInRegistries.BLOCK, source.getLevel().getBlockState(blockTrace.getBlockPos()).getBlock());
    }
    return missing(source, NO_TARGETED_BLOCK);
  }

  /** Gets the tags for the fluid being looked at, either a fluid block or a block holding fluid */
  private static int targetedFluid(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    CommandSourceStack source = context.getSource();
    ServerLevel level = source.getLevel();
    BlockHitResult blockTrace = targetedBlockHit(source.getPlayerOrException(), true);
    if (blockTrace != null) {
      // first try fluid block
      FluidState fluid = level.getFluidState(blockTrace.getBlockPos());
      if (!fluid.isEmpty()) {
        return printOwningTags(context, BuiltInRegistries.FLUID, fluid.getType());
      }
      // next try fluid storage
      Fluid stored = firstFluid(FluidStorage.SIDED.find(level, blockTrace.getBlockPos(), blockTrace.getDirection()));
      if (stored != null) {
        return printOwningTags(context, BuiltInRegistries.FLUID, stored);
      }
    }
    return missing(source, NO_TARGETED_FLUID);
  }

  /** Gets the tags for the block entity being looked at */
  private static int targetedTileEntity(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    CommandSourceStack source = context.getSource();
    BlockHitResult blockTrace = targetedBlockHit(source.getPlayerOrException(), false);
    if (blockTrace != null) {
      BlockEntity be = source.getLevel().getBlockEntity(blockTrace.getBlockPos());
      if (be != null) {
        return printOwningTags(context, BuiltInRegistries.BLOCK_ENTITY_TYPE, be.getType());
      }
    }
    return missing(source, NO_TARGETED_BLOCK_ENTITY);
  }

  /**
   * Gets the tags for the entity being looked at.
   * Range is the player's entity interaction range, which replaces Forge's entity reach attribute.
   */
  private static int targetedEntity(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    CommandSourceStack source = context.getSource();
    Player player = source.getPlayerOrException();
    double range = player.entityInteractionRange();
    Vec3 start = player.getEyePosition(FULL_TICK);
    Vec3 reach = player.getViewVector(FULL_TICK).scale(range);
    // WHY inflate, not upstream's expandTowards(1, 1, 1): that grew the box only towards positive axes
    AABB bb = player.getBoundingBox().expandTowards(reach).inflate(ENTITY_SEARCH_MARGIN);
    EntityHitResult entityTrace = ProjectileUtil.getEntityHitResult(player, start, start.add(reach), bb, entity -> true, range * range);
    if (entityTrace != null) {
      return printOwningTags(context, BuiltInRegistries.ENTITY_TYPE, entityTrace.getEntity().getType());
    }
    return missing(source, NO_TARGETED_ENTITY);
  }
}
