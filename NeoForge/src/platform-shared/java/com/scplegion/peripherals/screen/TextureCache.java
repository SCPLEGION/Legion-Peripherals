package com.scplegion.peripherals.screen;

import net.minecraft.resources.Identifier;

public interface TextureCache {
	void invalidate();
	void cleanup();
	Identifier getTexture();
}
