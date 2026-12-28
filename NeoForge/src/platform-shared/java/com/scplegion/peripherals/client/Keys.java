package com.scplegion.peripherals.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

import com.mojang.blaze3d.platform.InputConstants;

import com.scplegion.peripherals.PeripheralsMod;

public class Keys {
	public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(Identifier.fromNamespaceAndPath(PeripheralsMod.ID, "keys"));
	/** Only used while the keyboard is open */
	public static final KeyMapping MOUSE_LOCK = new KeyMapping("key.legion_peripherals.mouse_lock", InputConstants.Type.KEYBOARD, InputConstants.KEY_RCONTROL, CATEGORY);
}
