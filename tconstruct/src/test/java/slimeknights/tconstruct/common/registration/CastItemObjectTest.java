package slimeknights.tconstruct.common.registration;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import slimeknights.tconstruct.TConstruct;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Checks cast tags and variant order; registering real casts is covered once T-21 adds them */
class CastItemObjectTest {
  @BeforeAll
  static void setup() {
    // the object looks up the gold cast's id in the built-in item registry
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
  }

  @Test
  void tagsAndVariantsFollowUpstream() {
    CastItemObject casts = new CastItemObject(TConstruct.getResource("ingot"), Items.GOLD_INGOT, Items.SAND, Items.RED_SAND);
    assertEquals("tconstruct:casts/single_use/ingot", casts.getSingleUseTag().location().toString());
    assertEquals("tconstruct:casts/multi_use/ingot", casts.getMultiUseTag().location().toString());
    assertEquals(List.of(Items.GOLD_INGOT, Items.SAND, Items.RED_SAND), casts.values(), "gold, sand, red sand");
    assertEquals(Items.GOLD_INGOT, casts.get());
    assertEquals(Items.RED_SAND, casts.getRedSand());
  }
}
