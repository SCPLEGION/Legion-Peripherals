package com.scplegion.peripherals.gametest;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "legion_peripherals")
public class TestTicks {
	/** The test server does not wait between ticks, but the computers run in real time on their own thread. */
	@SubscribeEvent
	public static void onTick(ServerTickEvent.Post event) throws InterruptedException {
		Thread.sleep(5);
	}
}
