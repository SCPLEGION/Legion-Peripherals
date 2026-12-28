package com.scplegion.peripherals.gametest.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.fabricmc.fabric.impl.gametest.FabricGameTestModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.RegistryLoadTask;
import net.minecraft.resources.ResourceKey;

import com.scplegion.peripherals.gametest.TestList;

/** Fabric only knows its own annotation, but the tests are shared with NeoForge. */
@Mixin(FabricGameTestModInitializer.class)
class RegisterTestsMixin {

	@Inject(method = "registerDynamicEntries", at = @At("TAIL"))
	private static void registerTests(List<RegistryLoadTask<?>> tasks, CallbackInfo ci) {
		Registry<TestEnvironmentDefinition<?>> environments = find(tasks, Registries.TEST_ENVIRONMENT);
		Registry<GameTestInstance> tests = find(tasks, Registries.TEST_INSTANCE);
		TestList.create((id, env) -> Registry.registerForHolder(environments, id, env)).forEach(t -> Registry.register(tests, t.id(), t.test()));
	}

	@SuppressWarnings("unchecked")
	private static <T> Registry<T> find(List<RegistryLoadTask<?>> tasks, ResourceKey<Registry<T>> key) {
		for (RegistryLoadTask<?> t : tasks) {
			Registry<?> r = ((RegistryAccessor) t).registry();
			if (r.key() == key)return (Registry<T>) r;
		}
		throw new IllegalStateException("Missing registry " + key);
	}
}
