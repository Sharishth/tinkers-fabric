package slimeknights.tconstruct;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the id and translation helpers on the entrypoint class; the entrypoint itself runs in GameTests */
class TConstructTest {
  @Test
  void idsUseTheTconstructNamespace() {
    assertEquals("tconstruct:part_builder", TConstruct.getResource("part_builder").toString());
    assertEquals("tconstruct:part_builder", TConstruct.resourceString("part_builder"));
  }

  @Test
  void translationKeysFollowUpstreamFormat() {
    assertEquals("tconstruct.mixed_case", TConstruct.prefix("Mixed_Case"), "prefix lowercases the name");
    assertEquals("item.tconstruct.pickaxe", TConstruct.makeDescriptionId("item", "pickaxe"));
    assertEquals("gui.tconstruct.part_builder.title", TConstruct.makeTranslationKey("gui", "part_builder.title"));
  }

  @Test
  void initializingBeforeMantleFailsWithAFix() {
    // JUnit boots Fabric Loader but runs no entrypoint, so Mantle never initialized here
    IllegalStateException error = assertThrows(IllegalStateException.class, () -> new TConstruct().onInitialize());
    assertTrue(error.getMessage().contains("mantle:main"), "the error names the entrypoint to use");
    assertEquals(null, TConstruct.instance, "nothing is set up when the guard trips");
  }

  @Test
  void sealRejectsClassesOutsideTinkers() {
    // this test class lives in slimeknights.tconstruct, so it counts as internal
    assertDoesNotThrow(() -> TConstruct.sealTinkersClass(this, "Base", "fix"));
    IllegalStateException error = assertThrows(IllegalStateException.class, () -> TConstruct.sealTinkersClass(new Object(), "TinkerModule", "Make your own."));
    assertTrue(error.getMessage().contains("java.lang.Object"), "the error names the offending class");
    assertTrue(error.getMessage().endsWith("Make your own."), "the error tells the addon what to do instead");
  }
}
