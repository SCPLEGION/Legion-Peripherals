package com.scplegion.peripherals.jade;

import net.minecraft.resources.Identifier;

import com.scplegion.peripherals.PeripheralsMod;
import com.scplegion.peripherals.block.WatchDogTimerBlock;
import com.scplegion.peripherals.block.entity.WatchDogTimerBlockEntity;

import dan200.computercraft.shared.peripheral.modem.wired.CableBlock;
import dan200.computercraft.shared.peripheral.modem.wired.CableBlockEntity;
import dan200.computercraft.shared.peripheral.modem.wired.WiredModemFullBlock;
import dan200.computercraft.shared.peripheral.modem.wired.WiredModemFullBlockEntity;

import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin
public class JadePlugin implements IWailaPlugin {
	public static final Identifier WATCH_DOG_TIMER = Identifier.fromNamespaceAndPath(PeripheralsMod.ID, "wdt_info");
	public static final Identifier MODEM_INFO = Identifier.fromNamespaceAndPath(PeripheralsMod.ID, "modem_info");
	public static final Identifier FULL_MODEM_INFO = Identifier.fromNamespaceAndPath(PeripheralsMod.ID, "full_modem_info");

	@Override
	public void register(IWailaCommonRegistration registration) {
		registration.registerBlockDataProvider(WatchDogTimerProvider.INSTANCE, WatchDogTimerBlockEntity.class);
		registration.registerBlockDataProvider(ModemProvider.INSTANCE, CableBlockEntity.class);
		registration.registerBlockDataProvider(FullModemProvider.INSTANCE, WiredModemFullBlockEntity.class);
	}

	@Override
	public void registerClient(IWailaClientRegistration registration) {
		registration.registerBlockComponent(WatchDogTimerProvider.Tooltip.INSTANCE, WatchDogTimerBlock.class);
		registration.registerBlockComponent(ModemProvider.Tooltip.INSTANCE, CableBlock.class);
		registration.registerBlockComponent(FullModemProvider.Tooltip.INSTANCE, WiredModemFullBlock.class);
	}
}
