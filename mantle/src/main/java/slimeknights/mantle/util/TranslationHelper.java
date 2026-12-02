package slimeknights.mantle.util;

import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Helpers for translation keys and tooltips.
 * Uses vanilla's {@link Language}, which replaces Forge's ForgeI18n; on a dedicated server it only knows English.
 */
@SuppressWarnings("WeakerAccess")
public final class TranslationHelper {
  private TranslationHelper() {}

  /** Formats numbers with thousands separators and up to two decimals, such as {@code 1,234.5} */
  public static final DecimalFormat COMMA_FORMAT = new DecimalFormat("#,###,###.##", DecimalFormatSymbols.getInstance(Locale.US));

  /**
   * Makes a translation argument that can be sent to players.
   * WHY: 26.x only encodes text, numbers, booleans and components as translation arguments; any other object (an
   * Identifier, a Path) makes the server skip the whole chat packet, so the player never sees the message (A-008).
   * @param arg  Argument as given to the message
   * @return  The argument itself if it encodes, ids through vanilla's translationArg, anything else as text
   */
  public static Object translationArg(@Nullable Object arg) {
    if (arg instanceof Component || arg instanceof String || arg instanceof Number || arg instanceof Boolean) {
      return arg;
    }
    if (arg instanceof Identifier id) {
      return Component.translationArg(id);
    }
    return String.valueOf(arg);
  }

  /** Converts every argument with {@link #translationArg(Object)} */
  public static Object[] translationArgs(@Nullable Object... args) {
    Object[] converted = new Object[args.length];
    for (int i = 0; i < args.length; i++) {
      converted[i] = translationArg(args[i]);
    }
    return converted;
  }

  /** Makes a translated message whose arguments can be sent to players, see {@link #translationArg(Object)} */
  public static MutableComponent translatable(String key, @Nullable Object... args) {
    return Component.translatable(key, translationArgs(args));
  }

  /** Checks if the current language has the key */
  public static boolean canTranslate(String key) {
    return Language.getInstance().has(key);
  }

  /** Checks if a translation attempt produced text, since a missing key translates to itself */
  public static boolean canTranslate(String key, String attempted) {
    return !key.equals(attempted);
  }

  /** Adds the stack's {@code <description id>.tooltip} lines when translated */
  public static void addOptionalTooltip(ItemStack stack, List<Component> tooltip) {
    addOptionalTooltip(stack, (Consumer<Component>) tooltip::add);
  }

  /**
   * Adds the stack's {@code <description id>.tooltip} lines when translated.
   * Takes the line consumer 26.x passes to {@code Item.appendHoverText}.
   */
  public static void addOptionalTooltip(ItemStack stack, Consumer<Component> tooltip) {
    addOptionalTooltip(stack.getItem().getDescriptionId() + ".tooltip", tooltip);
  }

  /** Adds the key's translated lines when translated */
  public static void addOptionalTooltip(String key, List<Component> tooltip) {
    addOptionalTooltip(key, (Consumer<Component>) tooltip::add);
  }

  /** Adds the key's translated lines when translated, to a 26.x tooltip line consumer */
  public static void addOptionalTooltip(String key, Consumer<Component> tooltip) {
    String translated = Language.getInstance().getOrDefault(key);
    if (canTranslate(key, translated)) {
      addEachLine(translated, tooltip);
    }
  }

  /** Adds each line of the text as a gray tooltip line */
  public static void addEachLine(String text, List<Component> tooltip) {
    addEachLine(text, (Consumer<Component>) tooltip::add);
  }

  /** Adds each line of the text as a gray tooltip line, to a 26.x tooltip line consumer */
  public static void addEachLine(String text, Consumer<Component> tooltip) {
    for (String line : text.split("\n")) {
      tooltip.accept(Component.literal(line).withStyle(ChatFormatting.GRAY));
    }
  }

  /** Replaces escaped {@code \n} sequences with real newlines */
  public static @Nullable String convertNewlines(@Nullable String line) {
    if (line == null) {
      return null;
    }
    return line.replace("\\n", "\n");
  }
}
