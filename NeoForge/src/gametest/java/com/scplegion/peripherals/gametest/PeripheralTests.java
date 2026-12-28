package com.scplegion.peripherals.gametest;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import com.scplegion.peripherals.Config;
import com.scplegion.peripherals.Content;
import com.scplegion.peripherals.block.entity.GPUBlockEntity;
import com.scplegion.peripherals.block.entity.KeyboardBlockEntity;
import com.scplegion.peripherals.block.entity.MonitorBlockEntity;
import com.scplegion.peripherals.menu.KeyboardMenu;

@GameTestHolder("legion_peripherals")
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = "legion_peripherals")
public class PeripheralTests {
	/** The test server does not wait between ticks, but the computers run in real time on their own thread. */
	@SubscribeEvent
	public static void onTick(ServerTickEvent.Post event) throws InterruptedException {
		Thread.sleep(5);
	}

	private static final String FIND = "local gpu = assert(peripheral.find('tm_gpu'), 'no gpu')\n";

	/** A wall facing south, so columns go to +x. */
	private static void wall(GameTestHelper h, BlockPos corner, int columns, int rows, Direction facing) {
		for (int x = 0; x < columns; x++)
			for (int y = 0; y < rows; y++)
				h.setBlock(corner.relative(facing.getCounterClockWise(), x).above(y), Content.monitor.get().defaultBlockState().setValue(BlockStateProperties.FACING, facing));
	}

	/** ARGB color of a pixel of a monitor, counted from its top left corner. */
	private static int pixel(GameTestHelper h, BlockPos pos, int x, int y) {
		MonitorBlockEntity m = h.getBlockEntity(pos);
		if (m.screen.length == 0)throw new GameTestAssertException("Monitor at " + pos + " is empty");
		return Integer.reverseBytes(m.screen[y * m.width + x]) >>> 8;
	}

	private static void assertPixel(GameTestHelper h, BlockPos pos, int x, int y, int color) {
		int c = pixel(h, pos, x, y);
		if (c != color)throw new GameTestAssertException("%s at %d,%d is %06x instead of %06x".formatted(pos, x, y, c, color));
	}

	/** Runs a program on a wall of 3x2 monitors. */
	private static Computers run(GameTestHelper h, String lua) {
		wall(h, new BlockPos(4, 2, 4), 3, 2, Direction.SOUTH);
		h.setBlock(new BlockPos(3, 2, 4), Content.gpu.get());
		return new Computers(h, new BlockPos(2, 2, 4), lua);
	}

	@GameTest(template = "empty", timeoutTicks = 1500) // #28
	public static void refreshSizeWaitsForTheResult(GameTestHelper h) {
		Computers c = run(h, FIND + """
				gpu.refreshSize()
				local w, h, cols, rows, size = gpu.getSize()
				assert(w == 48 and h == 32 and cols == 3 and rows == 2 and size == 16, table.concat({w, h, cols, rows, size}, " "))
				""");
		h.succeedWhen(c::assertDone);
	}

	@GameTest(template = "empty", timeoutTicks = 1500) // #24
	public static void gpuBelowTheScreen(GameTestHelper h) {
		wall(h, new BlockPos(4, 3, 4), 3, 2, Direction.SOUTH);
		h.setBlock(new BlockPos(5, 2, 4), Content.gpu.get());
		Computers c = new Computers(h, new BlockPos(5, 1, 4), FIND + """
				gpu.refreshSize()
				local w, h = gpu.getSize()
				assert(w == 48 and h == 32, w .. "x" .. h)
				gpu.fill(0x112233)
				gpu.filledRectangle(1, 1, 1, 1, 0xFF0000)
				gpu.sync()
				""");
		h.succeedWhen(() -> {
			c.assertDone();
			assertPixel(h, new BlockPos(4, 4, 4), 0, 0, 0xFF0000);
			assertPixel(h, new BlockPos(6, 3, 4), 15, 15, 0x112233);
		});
	}

	@GameTest(template = "empty", timeoutTicks = 1500) // #24
	public static void gpuAboveTheScreen(GameTestHelper h) {
		wall(h, new BlockPos(4, 2, 4), 3, 2, Direction.SOUTH);
		h.setBlock(new BlockPos(6, 4, 4), Content.gpu.get());
		Computers c = new Computers(h, new BlockPos(6, 5, 4), FIND + """
				gpu.refreshSize()
				local w, h = gpu.getSize()
				assert(w == 48 and h == 32, w .. "x" .. h)
				""");
		h.succeedWhen(c::assertDone);
	}

	@AfterBatch(batch = "config")
	public static void restoreConfig(ServerLevel level) {
		Config.maxVRAMSize = Config.SERVER.maxVRAMSize.get();
		Config.maxMonitorResolution = Config.SERVER.maxMonitorResolution.get();
		Config.maxScreenSize = Config.SERVER.maxScreenSize.get();
	}

	@AfterBatch(batch = "too_big")
	public static void restoreConfig2(ServerLevel level) {
		restoreConfig(level);
	}

	@GameTest(template = "empty", timeoutTicks = 1500, batch = "config") // #45, #13
	public static void configIsUsed(GameTestHelper h) {
		Config.maxVRAMSize = 32 * 1024 * 1024;
		Config.maxMonitorResolution = 128;
		Computers c = run(h, FIND + """
				gpu.refreshSize()
				assert(gpu.getMaxMemory() == 32 * 1024 * 1024, gpu.getMaxMemory())
				gpu.setSize(128)
				local w, h = gpu.getSize()
				assert(w == 384 and h == 256, w .. "x" .. h)
				assert(not pcall(gpu.setSize, 129))
				-- Would not have fit into the old hardcoded limit
				gpu.newImage(2048, 2048).free()
				local img = gpu.newImage(2048, 2048)
				assert(gpu.getUsedMemory() > 16 * 1024 * 1024)
				-- #34
				gpu.clearVRAM()
				assert(gpu.getUsedMemory() == w * h * 4, gpu.getUsedMemory())
				assert(not pcall(img.getWidth))
				""");
		h.succeedWhen(c::assertDone);
	}

	@GameTest(template = "empty", timeoutTicks = 1500, batch = "too_big")
	public static void recoversFromATooBigScreen(GameTestHelper h) {
		Config.maxScreenSize = 2;
		Computers c = run(h, FIND + """
				gpu.refreshSize()
				assert(not pcall(gpu.fill, 0))
				ready()
				while not fs.exists("fixed") do sleep(0.05) end
				gpu.refreshSize()
				gpu.fill(0x123456)
				gpu.sync()
				""");
		Computers.whenReady(h, () -> {
			h.setBlock(new BlockPos(6, 2, 4), Blocks.AIR);
			h.setBlock(new BlockPos(6, 3, 4), Blocks.AIR);
			c.write("fixed");
		}, c);
		h.succeedWhen(() -> {
			c.assertDone();
			assertPixel(h, new BlockPos(5, 2, 4), 3, 3, 0x123456);
		});
	}

	@GameTest(template = "empty", timeoutTicks = 1500) // #35
	public static void textColors(GameTestHelper h) {
		Computers c = run(h, FIND + """
				gpu.refreshSize()
				gpu.fill(0)
				gpu.drawText(1, 1, "II", 0xFFCC4C4C, 0xFF57A64E, 1, 1)
				gpu.sync()
				""");
		h.succeedWhen(() -> {
			c.assertDone();
			Set<Integer> colors = new HashSet<>();
			for (int x = 0; x < 8; x++) for (int y = 0; y < 8; y++) colors.add(pixel(h, new BlockPos(4, 3, 4), x, y));
			if (!colors.equals(Set.of(0xCC4C4C, 0x57A64E)))throw new GameTestAssertException("Colors: " + colors.stream().map(Integer::toHexString).toList());
		});
	}

	@GameTest(template = "empty", timeoutTicks = 1500) // #30: Lua side of nil and object results
	public static void parentWindows(GameTestHelper h) {
		Computers c = run(h, FIND + """
				gpu.refreshSize()
				local window = gpu.createWindow(3, 4, 20, 20).createWindow(5, 6, 5, 5)
				local x, y = 0, 0
				while window do
					local b = window.getBounds()
					x, y = x + b.getX(), y + b.getY()
					window = window.getParentWindow()
				end
				assert(x == 6 and y == 8, x .. "," .. y)
				""");
		h.succeedWhen(c::assertDone);
	}

	@GameTest(template = "empty", timeoutTicks = 1500) // #37
	public static void roomOfMonitors(GameTestHelper h) {
		// The inside of a room, 3 monitors on every side
		wall(h, new BlockPos(4, 2, 3), 3, 2, Direction.SOUTH);
		wall(h, new BlockPos(7, 2, 4), 3, 2, Direction.WEST);
		wall(h, new BlockPos(6, 2, 7), 3, 2, Direction.NORTH);
		wall(h, new BlockPos(3, 2, 6), 3, 2, Direction.EAST);
		h.setBlock(new BlockPos(3, 2, 3), Content.gpu.get());
		Computers c = new Computers(h, new BlockPos(2, 2, 3), FIND + """
				gpu.refreshSize()
				assert(select(3, gpu.getSize()) == 1, "corners are ignored by default")
				gpu.setWrapCorners(true)
				gpu.refreshSize()
				local w, h, cols, rows = gpu.getSize()
				assert(w == 192 and h == 32, w .. "x" .. h)
				local walls = {}
				for i, v in ipairs(gpu.getWalls()) do walls[i] = v.facing .. v.column .. "+" .. v.columns end
				walls = table.concat(walls, " ")
				assert(walls == "south1+3 west4+3 north7+3 east10+3", walls)
				for i = 0, 3 do gpu.filledRectangle(i * 48 + 1, 1, 48, 32, 0x400000 + i) end
				gpu.sync()
				""");
		h.succeedWhen(() -> {
			c.assertDone();
			assertPixel(h, new BlockPos(6, 2, 3), 15, 0, 0x400000);
			assertPixel(h, new BlockPos(7, 2, 4), 0, 0, 0x400001);
			assertPixel(h, new BlockPos(4, 3, 7), 15, 0, 0x400002);
			assertPixel(h, new BlockPos(3, 3, 6), 0, 0, 0x400003);
		});
	}

	@GameTest(template = "empty", timeoutTicks = 1500) // #37
	public static void pillarOfMonitors(GameTestHelper h) {
		wall(h, new BlockPos(4, 2, 7), 2, 2, Direction.SOUTH);
		wall(h, new BlockPos(5, 2, 6), 2, 2, Direction.EAST);
		h.setBlock(new BlockPos(3, 2, 7), Content.gpu.get());
		Computers c = new Computers(h, new BlockPos(2, 2, 7), FIND + """
				gpu.setWrapCorners(true)
				gpu.refreshSize()
				local walls = gpu.getWalls()
				assert(#walls == 2 and walls[2].facing == "east" and walls[2].columns == 2, #walls)
				""");
		h.succeedWhen(c::assertDone);
	}

	@GameTest(template = "empty", timeoutTicks = 1500)
	public static void everyComputerGetsItsOwnEvent(GameTestHelper h) {
		wall(h, new BlockPos(4, 2, 4), 1, 1, Direction.SOUTH);
		h.setBlock(new BlockPos(3, 2, 4), Content.gpu.get());
		String lua = FIND + """
				gpu.refreshSize()
				gpu.sync()
				ready()
				local _, side, x, y = os.pullEvent("tm_monitor_touch")
				assert(side == peripheral.getName(gpu) and x == 4 and y == 6, side .. x .. y)
				""";
		Computers a = new Computers(h, new BlockPos(2, 2, 4), lua);
		Computers b = new Computers(h, new BlockPos(3, 1, 4), lua);
		Computers.whenReady(h, () -> {
			GPUBlockEntity gpu = h.getBlockEntity(new BlockPos(3, 2, 4));
			gpu.monitorClick(h.getBlockEntity(new BlockPos(4, 2, 4)), 3, 5, false);
		}, a, b);
		h.succeedWhen(() -> {
			a.assertDone();
			b.assertDone();
		});
	}

	@GameTest(template = "empty", timeoutTicks = 1500) // #36
	public static void lockedMouseEvents(GameTestHelper h) {
		h.setBlock(new BlockPos(3, 2, 4), Content.keyboard.get());
		Computers c = new Computers(h, new BlockPos(2, 2, 4), """
				-- Relative movement has no native event, so it has to keep the prefix
				peripheral.find("tm_keyboard").setFireNativeEvents(true)
				local function expect(name, ...)
					local e = { os.pullEvent("tm_keyboard_" .. name) }
					for i, v in ipairs({ ... }) do assert(e[i + 2] == v, name .. " " .. tostring(e[i + 2])) end
				end
				ready()
				expect("mouse_lock", true)
				expect("mouse_move", 12, -7)
				expect("mouse_click", 2)
				expect("mouse_up", 2)
				expect("mouse_scroll", -1)
				expect("mouse_lock", false)
				""");
		Player player = h.makeMockPlayer(GameType.CREATIVE);
		Computers.whenReady(h, () -> {
			KeyboardMenu menu = new KeyboardMenu(1, player.getInventory(), h.<KeyboardBlockEntity>getBlockEntity(new BlockPos(3, 2, 4)));
			menu.receive(tag("mouseLock", t -> t.putBoolean("v", true)));
			menu.receive(tag("mouseMove", t -> {
				t.putInt("x", 12);
				t.putInt("y", -7);
			}));
			menu.receive(tag("mouseClick", t -> t.putInt("v", 2)));
			menu.receive(tag("mouseUp", t -> t.putInt("v", 2)));
			menu.receive(tag("mouseScroll", t -> t.putInt("v", -1)));
			menu.receive(tag("mouseLock", t -> t.putBoolean("v", false)));
		}, c);
		h.succeedWhen(c::assertDone);
	}

	private static CompoundTag tag(String action, java.util.function.Consumer<CompoundTag> data) {
		CompoundTag t = new CompoundTag();
		t.putString("action", action);
		data.accept(t);
		return t;
	}

	@GameTest(template = "empty", timeoutTicks = 1500) // #15
	public static void laserPointerWorksOnAnyBlock(GameTestHelper h) {
		h.setBlock(new BlockPos(4, 2, 4), Blocks.STONE);
		Player player = h.makeMockPlayer(GameType.CREATIVE);
		ItemStack stack = new ItemStack(Content.laserPointer.get());
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		player.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 3, 1)));
		stack.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
		h.succeed();
	}

	@GameTest(template = "empty", timeoutTicks = 1500)
	public static void oldWorldsKeepTheirBlocks(GameTestHelper h) {
		var blocks = h.getLevel().holderLookup(Registries.BLOCK);
		for (Block b : BuiltInRegistries.BLOCK) {
			ResourceLocation id = BuiltInRegistries.BLOCK.getKey(b);
			if (!id.getNamespace().equals("legion_peripherals"))continue;
			ResourceLocation old = ResourceLocation.fromNamespaceAndPath("toms_peripherals", id.getPath());
			CompoundTag state = new CompoundTag();
			state.putString("Name", old.toString());
			if (NbtUtils.readBlockState(blocks, state).getBlock() != b)throw new GameTestAssertException("Block " + old);
			CompoundTag item = new CompoundTag();
			item.putString("id", old.toString());
			item.putInt("count", 1);
			if (!ItemStack.parseOptional(h.getLevel().registryAccess(), item).is(b.asItem()))throw new GameTestAssertException("Item " + old);
		}
		for (String be : Arrays.asList("gpu", "monitor", "wdt", "redstone_port", "keyboard")) {
			if (!BuiltInRegistries.BLOCK_ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath("toms_peripherals", be)).isPresent())
				throw new GameTestAssertException("Block entity " + be);
		}
		h.succeed();
	}

	private static void example(GameTestHelper h, String name) {
		Computers c = run(h, Computers.example(name));
		h.succeedWhen(() -> {
			c.assertDone();
			Set<Integer> colors = new HashSet<>();
			for (int i = 0; i < 6; i++) {
				MonitorBlockEntity m = h.getBlockEntity(new BlockPos(4 + i % 3, 2 + i / 3, 4));
				for (int p : m.screen) colors.add(p);
			}
			if (colors.size() < 2)throw new GameTestAssertException(name + " did not draw anything");
		});
	}

	// #44
	@GameTest(template = "empty", timeoutTicks = 1500) public static void exampleCube3d(GameTestHelper h) { example(h, "cube3d"); }
	@GameTest(template = "empty", timeoutTicks = 1500) public static void exampleCubeTex(GameTestHelper h) { example(h, "cubeTex"); }
	@GameTest(template = "empty", timeoutTicks = 1500) public static void exampleShapes(GameTestHelper h) { example(h, "shapes"); }
	@GameTest(template = "empty", timeoutTicks = 1500) public static void exampleRoom3d(GameTestHelper h) { example(h, "room3d"); }
	@GameTest(template = "empty", timeoutTicks = 1500) public static void exampleMouseLook(GameTestHelper h) { example(h, "mouseLook"); }
	@GameTest(template = "empty", timeoutTicks = 1500) public static void exampleTermEmu(GameTestHelper h) { example(h, "termEmuTest"); }

	@GameTest(template = "empty", timeoutTicks = 1500)
	public static void exampleCubeTexImg(GameTestHelper h) {
		Computers c = run(h, Computers.example("cubeTexImg"));
		h.succeedWhen(() -> {
			c.assertDone();
			if (!c.hasFile("image.png"))throw new GameTestAssertException("image.png was not saved");
		});
	}

	private static void clickExample(GameTestHelper h, String name) {
		Computers c = run(h, Computers.example(name));
		// The top left pixel, the 3x3 rectangle around it used to crash gpuDraw
		h.onEachTick(() -> h.<GPUBlockEntity>getBlockEntity(new BlockPos(3, 2, 4)).monitorClick(h.getBlockEntity(new BlockPos(4, 3, 4)), 0, 0, false));
		h.succeedWhen(() -> {
			c.assertDone();
			assertPixel(h, new BlockPos(4, 3, 4), 1, 1, 0xFFFFFF);
		});
	}

	@GameTest(template = "empty", timeoutTicks = 1500) public static void exampleGpuDraw(GameTestHelper h) { clickExample(h, "gpuDraw"); }
	@GameTest(template = "empty", timeoutTicks = 1500) public static void exampleGpuCursor(GameTestHelper h) { clickExample(h, "gpuCursor"); }
}
