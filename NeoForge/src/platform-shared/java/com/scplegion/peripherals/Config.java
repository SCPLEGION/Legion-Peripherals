package com.scplegion.peripherals;

import org.apache.commons.lang3.tuple.Pair;

import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

public class Config {
	public static class Server {
		public IntValue maxScreenSize;
		public IntValue maxVRAMSize;
		public IntValue maxMonitorResolution;
		public IntValue maxCameraResolution;
		public IntValue maxCameraDistance;

		private Server(ModConfigSpec.Builder builder) {
			maxScreenSize = builder.comment("Max Screen Size").translation("config.legion_peripherals.maxScreenSize").
					defineInRange("maxScreenSize", 16, 1, 64);

			maxVRAMSize = builder.comment("Maximum VRAM Size in GPU peripherals").translation("config.legion_peripherals.maxVRAMSize").
					defineInRange("maxVRAMSize", 16 * 1024 * 1024, 16384, Integer.MAX_VALUE);

			maxMonitorResolution = builder.comment("Maximum pixels per monitor block, the limit of gpu.setSize",
					"Every change of a monitor sends all of its pixels to the players nearby, and the amount of data grows with the square of this value").
					translation("config.legion_peripherals.maxMonitorResolution").
					defineInRange("maxMonitorResolution", 64, 16, 256);

			maxCameraResolution = builder.comment("Maximum width and height of the pictures taken by cameras").
					translation("config.legion_peripherals.maxCameraResolution").
					defineInRange("maxCameraResolution", 256, 16, 1024);

			maxCameraDistance = builder.comment("How many blocks far the cameras can see, unloaded chunks are never loaded by them").
					translation("config.legion_peripherals.maxCameraDistance").
					defineInRange("maxCameraDistance", 64, 8, 256);
		}
	}

	public static class Common {

		public Common(ModConfigSpec.Builder builder) {
			builder.comment("IMPORTANT NOTICE:",
					"THIS IS ONLY THE COMMON CONFIG. It does not contain all the values adjustable for Legion Peripherals",
					"The settings have been moved to legion_peripherals-server.toml",
					"That file is PER WORLD, meaning you have to go into 'saves/<world name>/serverconfig' to adjust it. Those changes will then only apply for THAT WORLD.",
					"You can then take that config file and put it in the 'defaultconfigs' folder to make it apply automatically to all NEW worlds you generate FROM THERE ON.",
					"This may appear confusing to many of you, but it is a new sensible way to handle configuration, because the server configuration is synced when playing multiplayer.").
			define("importantInfo", true);
		}
	}

	static final ModConfigSpec commonSpec;
	public static final Common COMMON;
	static {
		final Pair<Common, ModConfigSpec> specPair = new ModConfigSpec.Builder().configure(Common::new);
		commonSpec = specPair.getRight();
		COMMON = specPair.getLeft();
	}

	static final ModConfigSpec serverSpec;
	public static final Server SERVER;
	static {
		final Pair<Server, ModConfigSpec> specPair = new ModConfigSpec.Builder().configure(Server::new);
		serverSpec = specPair.getRight();
		SERVER = specPair.getLeft();
	}

	public static int maxScreenSize = 16, maxVRAMSize = 16 * 1024 * 1024, maxMonitorResolution = 64, maxCameraResolution = 256, maxCameraDistance = 64;

	/** The class of the config itself is in a different package on every loader. */
	public static void load(IConfigSpec spec) {
		if (spec == serverSpec) {
			maxScreenSize = SERVER.maxScreenSize.get();
			maxVRAMSize = SERVER.maxVRAMSize.get();
			maxMonitorResolution = SERVER.maxMonitorResolution.get();
			maxCameraResolution = SERVER.maxCameraResolution.get();
			maxCameraDistance = SERVER.maxCameraDistance.get();
		}
	}
}
