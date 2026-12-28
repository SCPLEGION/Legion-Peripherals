package com.scplegion.peripherals.client;

import org.lwjgl.glfw.GLFW;

import net.minecraft.client.KeyMapping;

import com.mojang.blaze3d.platform.InputConstants;

public class Keys {
	/** Only used while the keyboard is open */
	public static final KeyMapping MOUSE_LOCK = new KeyMapping("key.legion_peripherals.mouse_lock", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_CONTROL, "key.categories.legion_peripherals");
}
