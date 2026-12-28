package com.scplegion.peripherals.gametest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.storage.LevelResource;

import dan200.computercraft.shared.ModRegistry;
import dan200.computercraft.shared.computer.blocks.ComputerBlockEntity;

/** Runs Lua programs on real computers. */
class Computers {
	private static final AtomicInteger NEXT_ID = new AtomicInteger((int) (System.currentTimeMillis() / 1000 % 10_000_000) * 100) /* the world is reused between runs */;
	private static final Path EXAMPLES = Path.of(System.getProperty("legion_peripherals.examples"));

	private final Path dir;

	/** Runs the code on a new computer, it has to end without an error. */
	Computers(GameTestHelper helper, BlockPos pos, String lua) {
		int id = NEXT_ID.incrementAndGet();
		dir = helper.getLevel().getServer().getWorldPath(new LevelResource("computercraft")).resolve("computer").resolve(Integer.toString(id));
		try {
			Files.createDirectories(dir);
			try (var files = Files.list(EXAMPLES)) {
				for (Path f : files.toList()) Files.copy(f, dir.resolve(f.getFileName().toString()));
			}
			Files.writeString(dir.resolve("test.lua"), "local function ready() fs.open('ready', 'w').close() end " + lua);
			Files.writeString(dir.resolve("startup.lua"), """
					local ok, err = pcall(function()
						local fn = assert(loadfile("test.lua", nil, _ENV))
						fn()
					end)
					local f = fs.open("result", "w")
					f.write(ok and "ok" or tostring(err))
					f.close()
					""");
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		helper.setBlock(pos, ModRegistry.Blocks.COMPUTER_ADVANCED.get());
		ComputerBlockEntity be = helper.getBlockEntity(pos);
		be.setComputerID(id);
		// Wait for the peripherals around the computer
		helper.runAfterDelay(3, () -> be.createServerComputer().turnOn());
	}

	void assertDone() {
		Path result = dir.resolve("result");
		String r;
		try {
			r = Files.exists(result) ? Files.readString(result) : "";
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		if (r.isEmpty())throw new GameTestAssertException("The program is still running");
		if (!r.equals("ok"))throw new GameTestAssertException(r);
	}

	/** Runs the task once the programs created a file called ready. */
	static void whenReady(GameTestHelper helper, Runnable task, Computers... computers) {
		boolean[] done = new boolean[1];
		helper.onEachTick(() -> {
			if (done[0] || !Arrays.stream(computers).allMatch(c -> c.hasFile("ready")))return;
			done[0] = true;
			task.run();
		});
	}

	void write(String name) {
		try {
			Files.writeString(dir.resolve(name), "");
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	boolean hasFile(String name) {
		return Files.exists(dir.resolve(name));
	}

	/** Runs an example that never ends for a while. */
	static String example(String name) {
		return """
				parallel.waitForAny(function()
					local fn = assert(loadfile("%s.lua", nil, _ENV))
					fn()
				end, function() sleep(2) end)
				""".formatted(name);
	}
}
