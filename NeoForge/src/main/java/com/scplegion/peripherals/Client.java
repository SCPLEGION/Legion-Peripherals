package com.scplegion.peripherals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import com.scplegion.peripherals.client.KeyboardScreen;
import com.scplegion.peripherals.client.Keys;
import com.scplegion.peripherals.client.MonitorBlockEntityRenderer;
import com.scplegion.peripherals.network.DataPacket;
import com.scplegion.peripherals.util.IDataReceiver;

public class Client {

	public static void preInit(ModContainer mc, IEventBus bus) {
		bus.addListener(Client::registerObjects);
		bus.addListener(Client::registerKeys);
		bus.addListener(Client::registerPackets);
		mc.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
	}

	private static void registerObjects(RegisterEvent e) {
		e.register(ClientRegistries.MENU_SCREEN, Content.keyboardMenu.getId(), () -> KeyboardScreen.FACTORY);
		e.register(ClientRegistries.BLOCK_ENTITY_RENDERER, Content.monitorBE.getId(), () -> MonitorBlockEntityRenderer.FACTORY);
	}

	private static void registerKeys(RegisterKeyMappingsEvent e) {
		e.registerCategory(Keys.CATEGORY);
		e.register(Keys.MOUSE_LOCK);
	}

	private static void registerPackets(RegisterClientPayloadHandlersEvent e) {
		e.register(DataPacket.ID, (packet, context) -> context.enqueueWork(() -> {
			if (Minecraft.getInstance().gui.screen() instanceof IDataReceiver r)r.receive(packet.tag());
		}));
	}
}
