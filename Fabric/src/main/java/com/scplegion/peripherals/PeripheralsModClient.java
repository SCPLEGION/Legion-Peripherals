package com.scplegion.peripherals;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.Registry;

import com.scplegion.peripherals.client.KeyboardScreen;
import com.scplegion.peripherals.client.Keys;
import com.scplegion.peripherals.client.MonitorBlockEntityRenderer;
import com.scplegion.peripherals.network.DataPacket;
import com.scplegion.peripherals.util.IDataReceiver;
import com.scplegion.peripherals.util.ImageIO;
import com.scplegion.peripherals.util.NativeImageIO;

public class PeripheralsModClient implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, Content.monitorBE.getId(), MonitorBlockEntityRenderer.FACTORY);
		Registry.register(BuiltInClientRegistries.MENU_SCREEN, Content.keyboardMenu.getId(), KeyboardScreen.FACTORY);
		KeyMappingHelper.registerKeyMapping(Keys.MOUSE_LOCK);
		ImageIO.handler = new NativeImageIO();

		ClientPlayNetworking.registerGlobalReceiver(DataPacket.ID, (p, c) -> {
			if (Minecraft.getInstance().gui.screen() instanceof IDataReceiver d)d.receive(p.tag());
		});
	}
}
