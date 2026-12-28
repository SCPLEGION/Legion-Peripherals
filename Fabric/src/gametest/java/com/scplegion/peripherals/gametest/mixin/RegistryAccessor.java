package com.scplegion.peripherals.gametest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.core.WritableRegistry;
import net.minecraft.resources.RegistryLoadTask;

@Mixin(RegistryLoadTask.class)
interface RegistryAccessor {
	@Accessor("registry")
	WritableRegistry<?> registry();
}
