package slimeknights.mantle.util;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the tooltip line helpers in both the upstream List form and the 26.x consumer form (T-21a) */
class TranslationHelperTooltipTest {
  @Test
  void eachLineBecomesAGrayLine() {
    List<Component> lines = new ArrayList<>();
    TranslationHelper.addEachLine("one\ntwo", lines::add);
    assertEquals(List.of("one", "two"), lines.stream().map(Component::getString).toList());
    for (Component line : lines) {
      assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GRAY), line.getStyle().getColor());
    }
  }

  @Test
  void listAndConsumerFormsAgree() {
    List<Component> fromList = new ArrayList<>();
    List<Component> fromConsumer = new ArrayList<>();
    TranslationHelper.addEachLine("a\nb\nc", fromList);
    TranslationHelper.addEachLine("a\nb\nc", fromConsumer::add);
    assertEquals(fromList, fromConsumer);
  }

  @Test
  void untranslatedKeyAddsNothing() {
    // nothing loads a language in unit tests, so every key is missing and translates to itself
    List<Component> lines = new ArrayList<>();
    TranslationHelper.addOptionalTooltip("item.mantle.not_a_real_item.tooltip", lines::add);
    assertTrue(lines.isEmpty());
  }
}
