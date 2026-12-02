package slimeknights.tconstruct.shared;

import slimeknights.tconstruct.common.TinkerModule;

/**
 * Registers Tinkers' entity attributes.
 * WHY a module: upstream registered this class on the event bus without extending TinkerModule;
 * extending it here gives the attributes the same construction order and {@link #commonSetup()} hook.
 */
public final class TinkerAttributes extends TinkerModule {
  // TODO(T-21): registry entries of this module, without behaviour
}
