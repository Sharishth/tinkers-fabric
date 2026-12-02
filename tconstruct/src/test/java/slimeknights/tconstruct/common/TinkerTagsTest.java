package slimeknights.tconstruct.common;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBiomeTags;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalFluidTags;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.tags.TagKey;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks Tinkers tag keys (T-22a): convention paths match Fabric's, namespaces and ids are sane */
class TinkerTagsTest {
  /** Namespaces a Tinkers tag key may use: its own, common, and the two compat mods upstream targets */
  private static final Set<String> NAMESPACES = Set.of("tconstruct", "c", "ceramics", "create");

  @Test
  void conventionTagsUseFabricIds() {
    // where Fabric defines the idea, Tinkers must name the same tag or nothing fills it
    assertEquals(ConventionalBlockTags.PLAYER_WORKSTATIONS_CRAFTING_TABLES, TinkerTags.Blocks.WORKBENCHES);
    assertEquals(ConventionalItemTags.PLAYER_WORKSTATIONS_CRAFTING_TABLES, TinkerTags.Items.WORKBENCHES);
    assertEquals(ConventionalBlockTags.BUDDING_BLOCKS, TinkerTags.Blocks.BUDDING);
    assertEquals(ConventionalBiomeTags.NO_DEFAULT_MONSTERS, TinkerTags.Biomes.NO_DEFAULT_MONSTERS);
    assertEquals(ConventionalItemTags.HIDDEN_FROM_RECIPE_VIEWERS, TinkerTags.Items.HIDDEN_IN_RECIPE_VIEWERS);
    assertEquals(ConventionalFluidTags.HIDDEN_FROM_RECIPE_VIEWERS, TinkerTags.Fluids.HIDDEN_IN_RECIPE_VIEWERS);
  }

  @Test
  void localTagsKeepUpstreamPaths() {
    assertEquals("tconstruct:slimy_grass", TinkerTags.Blocks.SLIMY_GRASS.location().toString());
    assertEquals("tconstruct:enderbark/roots", TinkerTags.Items.ENDERBARK_ROOTS.location().toString());
    assertEquals("c:ores/cobalt", TinkerTags.Blocks.ORES_COBALT.location().toString());
    assertEquals("tconstruct:modifiable/melee/sword", TinkerTags.Items.SWORD.location().toString());
  }

  @Test
  void everyKeyUsesAKnownNamespaceAndIsUniquePerClass() throws IllegalAccessException {
    List<String> problems = new ArrayList<>();
    int keys = 0;
    for (Class<?> holder : TinkerTags.class.getDeclaredClasses()) {
      Map<TagKey<?>, String> seen = new HashMap<>();
      for (Field field : holder.getDeclaredFields()) {
        if (!Modifier.isStatic(field.getModifiers()) || !TagKey.class.isAssignableFrom(field.getType())) {
          continue;
        }
        TagKey<?> key = (TagKey<?>) field.get(null);
        keys++;
        if (!NAMESPACES.contains(key.location().getNamespace())) {
          problems.add(holder.getSimpleName() + "." + field.getName() + " uses " + key.location());
        }
        String previous = seen.put(key, field.getName());
        if (previous != null) {
          problems.add(holder.getSimpleName() + "." + field.getName() + " duplicates " + previous);
        }
      }
    }
    assertTrue(problems.isEmpty(), String.join("\n", problems));
    // upstream has 403 keys; minus modifier/material keys (later) and the deprecated ones not ported
    assertTrue(keys > 300, "found only " + keys + " keys");
  }

  @Test
  void tagsAreNotLoadedWithoutAWorld() {
    // the flag flips on Fabric's TAGS_LOADED, which no unit test fires
    assertFalse(TinkerTags.isTagsLoaded());
  }
}
