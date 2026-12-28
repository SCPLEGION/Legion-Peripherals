package com.scplegion.peripherals.screen;

import net.minecraft.resources.ResourceLocation;

public interface TextureCache {
	void invalidate();
	void cleanup();
	ResourceLocation getTexture();
}
