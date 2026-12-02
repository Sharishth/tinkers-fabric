/**
 * Mantle mixins, listed in mantle.mixins.json; each calls into Mantle code where Fabric has no event (D-08).
 * Never reference these classes from other code.
 * WHY: 26.x ships JSpecify instead of jsr305 and MethodsReturnNonnullByDefault (D-16).
 */
@NullMarked
package slimeknights.mantle.mixin;

import org.jspecify.annotations.NullMarked;
