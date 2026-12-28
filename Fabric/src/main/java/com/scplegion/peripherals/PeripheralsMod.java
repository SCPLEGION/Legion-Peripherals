package com.scplegion.peripherals;

import org.slf4j.Logger;

import net.fabricmc.api.ModInitializer;

import com.mojang.logging.LogUtils;

import com.scplegion.peripherals.gpu.font.FontManager;
import com.scplegion.peripherals.network.Network;
import com.scplegion.peripherals.platform.AbstractPeripheralBlockEntity;
import com.scplegion.peripherals.platform.Platform;

import dan200.computercraft.api.peripheral.PeripheralLookup;

import fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry;
import fuzs.forgeconfigapiport.fabric.api.v6.ModConfigEvents;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;

public class PeripheralsMod implements ModInitializer {
	public static final String ID = "legion_peripherals";
	/** The id of the original mod, worlds and items created with it keep working */
	public static final String OLD_ID = "toms_peripherals";
	public static final Logger LOGGER = LogUtils.getLogger();

	@Override
	public void onInitialize() {
		Content.init();
		Platform.register();

		ConfigRegistry.INSTANCE.register(ID, ModConfig.Type.LOCAL, Config.commonSpec);
		ConfigRegistry.INSTANCE.register(ID, ModConfig.Type.SYNCED, Config.serverSpec);

		ModConfigEvents.loading(ID).register(c -> {
			LOGGER.info("Loaded Legion Peripherals config file {}", c.getFileName());
			Config.load(c.getSpec());
		});
		ModConfigEvents.reloading(ID).register(c -> {
			LOGGER.info("Legion Peripherals config just got changed on the file system!");
			Config.load(c.getSpec());
		});

		PeripheralLookup.get().registerForBlockEntities((b, side) -> {
			if (b instanceof AbstractPeripheralBlockEntity be)
				return be.getCCPeripheral();
			return null;
		}, Content.gpuBE.get(), Content.redstonePortBE.get(), Content.wdtBE.get(), Content.keyboardBE.get(), Content.cameraBE.get());
		Network.initCommon();
		FontManager.init();
	}

}
