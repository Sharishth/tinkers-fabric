package slimeknights.mantle.registration.deferred;

import com.mojang.brigadier.arguments.ArgumentType;
import net.fabricmc.fabric.api.command.v2.ArgumentTypeRegistry;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.commands.synchronization.SingletonArgumentInfo;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import slimeknights.mantle.registration.RegistrationHelper;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Register for command argument types.
 * WHY not a plain registry write: an argument type also needs its class mapped to its info, so the server can describe
 * the argument to clients. Vanilla's registerByClass is private in 26.3, so entries go through Fabric's
 * ArgumentTypeRegistry, which writes the registry entry and the class mapping together.
 */
@SuppressWarnings("UnusedReturnValue")
public class ArgumentTypeDeferredRegister extends DeferredRegisterWrapper<ArgumentTypeInfo<?,?>> {
  /** Typed view of the register, holding the Fabric call for each entry */
  private final ArgumentRegister arguments;

  public ArgumentTypeDeferredRegister(String modID) {
    this(new ArgumentRegister(modID), modID);
  }

  private ArgumentTypeDeferredRegister(ArgumentRegister register, String modID) {
    super(register, modID);
    this.arguments = register;
  }

  /**
   * Registers an argument type
   * @param name           Name of the argument
   * @param argumentClass  Class of the argument
   * @param supplier       Supplier to the argument info
   * @param <A>  Argument type
   * @param <T>  Argument info template type
   * @param <I>  Argument info type
   * @return  Registry object
   */
  public <A extends ArgumentType<?>,T extends ArgumentTypeInfo.Template<A>,I extends ArgumentTypeInfo<A,T>> RegistryObject<I> register(String name, Class<? super A> argumentClass, Supplier<I> supplier) {
    Identifier id = resource(name);
    return register.register(name, () -> {
      I info = supplier.get();
      // runs when the flush writes this entry, see ArgumentRegister.registerValue
      arguments.pending.put(id, () -> ArgumentTypeRegistry.registerArgumentType(id, RegistrationHelper.genericArgumentType(argumentClass), info));
      return info;
    });
  }

  /**
   * Registers a context free singleton argument
   * @param name           Name of the argument
   * @param argumentClass  Class of the argument
   * @param supplier       Supplier to the argument default
   * @param <A>  Argument type
   * @return  Registry object
   */
  public <A extends ArgumentType<?>> RegistryObject<SingletonArgumentInfo<A>> registerSingleton(String name, Class<A> argumentClass, Supplier<A> supplier) {
    return register(name, argumentClass, () -> SingletonArgumentInfo.contextFree(supplier));
  }

  /** Register that hands each entry to Fabric instead of writing the registry itself */
  private static final class ArgumentRegister extends SynchronizedDeferredRegister<ArgumentTypeInfo<?,?>> {
    /** Fabric registration for each created entry, keyed by entry id */
    private final Map<Identifier, Runnable> pending = new HashMap<>();

    private ArgumentRegister(String modId) {
      super(Registries.COMMAND_ARGUMENT_TYPE, modId);
    }

    @Override
    protected Holder.Reference<ArgumentTypeInfo<?,?>> registerValue(Registry<ArgumentTypeInfo<?,?>> registry, ResourceKey<ArgumentTypeInfo<?,?>> key, ArgumentTypeInfo<?,?> value) {
      Runnable fabricRegistration = pending.remove(key.identifier());
      if (fabricRegistration == null) {
        throw new IllegalStateException("Argument type " + key.identifier() + " has no argument class; register it with ArgumentTypeDeferredRegister.register");
      }
      fabricRegistration.run();
      return registry.get(key).orElseThrow(() -> new IllegalStateException("Fabric did not register argument type " + key.identifier()));
    }
  }
}
