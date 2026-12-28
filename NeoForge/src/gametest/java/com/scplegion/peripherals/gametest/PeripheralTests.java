package com.scplegion.peripherals.gametest;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueInput;

import com.mojang.datafixers.DSL;
import com.mojang.serialization.Dynamic;

import com.scplegion.peripherals.Config;
import com.scplegion.peripherals.Content;
import com.scplegion.peripherals.block.entity.CameraBlockEntity;
import com.scplegion.peripherals.block.entity.GPUBlockEntity;
import com.scplegion.peripherals.block.entity.KeyboardBlockEntity;
import com.scplegion.peripherals.block.entity.MonitorBlockEntity;
import com.scplegion.peripherals.block.entity.WatchDogTimerBlockEntity;
import com.scplegion.peripherals.menu.KeyboardMenu;

public class PeripheralTests {
	private static final String FIND = "local gpu = assert(peripheral.find('tm_gpu'), 'no gpu')\n";

	/** A wall facing south, so columns go to +x. */
	private static void wall(GameTestHelper h, BlockPos corner, int columns, int rows, Direction facing) {
		for (int x = 0; x < columns; x++)
			for (int y = 0; y < rows; y++)
				h.setBlock(corner.relative(facing.getCounterClockWise(), x).above(y), Content.monitor.get().defaultBlockState().setValue(BlockStateProperties.FACING, facing));
	}

	/** ARGB color of a pixel of a monitor, counted from its top left corner. */
	private static int pixel(GameTestHelper h, BlockPos pos, int x, int y) {
		MonitorBlockEntity m = h.getBlockEntity(pos, MonitorBlockEntity.class);
		if (m.screen.length == 0)throw Computers.fail(h, "Monitor at " + pos + " is empty");
		return Integer.reverseBytes(m.screen[y * m.width + x]) >>> 8;
	}

	private static void assertPixel(GameTestHelper h, BlockPos pos, int x, int y, int color) {
		int c = pixel(h, pos, x, y);
		if (c != color)throw Computers.fail(h, "%s at %d,%d is %06x instead of %06x".formatted(pos, x, y, c, color));
	}

	/** Runs a program on a wall of 3x2 monitors. */
	private static Computers run(GameTestHelper h, String lua) {
		wall(h, new BlockPos(4, 2, 4), 3, 2, Direction.SOUTH);
		h.setBlock(new BlockPos(3, 2, 4), Content.gpu.get());
		return new Computers(h, new BlockPos(2, 2, 4), lua);
	}

	@Test // #28
	public static void refreshSizeWaitsForTheResult(GameTestHelper h) {
		Computers c = run(h, FIND + """
				gpu.refreshSize()
				local w, h, cols, rows, size = gpu.getSize()
				assert(w == 48 and h == 32 and cols == 3 and rows == 2 and size == 16, table.concat({w, h, cols, rows, size}, " "))
				""");
		h.succeedWhen(c::assertDone);
	}

	@Test // #24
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

	@Test // #24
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

	/** Called after every test that changes the config. */
	static void restoreConfig() {
		Config.maxVRAMSize = Config.SERVER.maxVRAMSize.get();
		Config.maxMonitorResolution = Config.SERVER.maxMonitorResolution.get();
		Config.maxScreenSize = Config.SERVER.maxScreenSize.get();
		Config.maxCameraDistance = Config.SERVER.maxCameraDistance.get();
	}

	@Test(changesConfig = true) // #45, #13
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

	@Test(changesConfig = true)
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

	@Test // #35
	public static void textColors(GameTestHelper h) {
		Computers c = run(h, FIND + """
				gpu.refreshSize()
				gpu.fill(0)
				gpu.drawText(1, 1, "II", 0xFFCC4C4C, 0xFF57A64E, 1, 1)
				gpu.sync()
				""");
		h.succeedWhen(() -> {
			c.assertNotFailed();
			Set<Integer> colors = new HashSet<>();
			for (int x = 0; x < 8; x++) for (int y = 0; y < 8; y++) colors.add(pixel(h, new BlockPos(4, 3, 4), x, y));
			if (!colors.equals(Set.of(0xCC4C4C, 0x57A64E)))throw Computers.fail(h, "Colors: " + colors.stream().map(Integer::toHexString).toList());
		});
	}

	@Test // #30: Lua side of nil and object results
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

	@Test // #37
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

	@Test // #37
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

	@Test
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
			GPUBlockEntity gpu = h.getBlockEntity(new BlockPos(3, 2, 4), GPUBlockEntity.class);
			gpu.monitorClick(h.getBlockEntity(new BlockPos(4, 2, 4), MonitorBlockEntity.class), 3, 5, false);
		}, a, b);
		h.succeedWhen(() -> {
			a.assertDone();
			b.assertDone();
		});
	}

	@Test // #36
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
			KeyboardMenu menu = new KeyboardMenu(1, player.getInventory(), h.getBlockEntity(new BlockPos(3, 2, 4), KeyboardBlockEntity.class));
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

	@Test // #15
	public static void laserPointerWorksOnAnyBlock(GameTestHelper h) {
		h.setBlock(new BlockPos(4, 2, 4), Blocks.STONE);
		Player player = h.makeMockPlayer(GameType.CREATIVE);
		ItemStack stack = new ItemStack(Content.laserPointer.get());
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		player.snapTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 3, 1)));
		stack.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
		h.succeed();
	}

	/** Converts data that was saved by Minecraft 1.21.1. */
	private static Dynamic<Tag> upgrade(DSL.TypeReference type, CompoundTag data) {
		return DataFixers.getDataFixer().update(type, new Dynamic<>(NbtOps.INSTANCE, data), 3955, SharedConstants.getCurrentVersion().dataVersion().version());
	}

	@Test
	public static void oldWorldsKeepTheirBlocks(GameTestHelper h) {
		for (Block b : BuiltInRegistries.BLOCK) {
			Identifier id = BuiltInRegistries.BLOCK.getKey(b);
			if (!id.getNamespace().equals("legion_peripherals"))continue;
			Identifier old = Identifier.fromNamespaceAndPath("toms_peripherals", id.getPath());
			CompoundTag state = new CompoundTag();
			state.putString("Name", old.toString());
			// This is how chunks are loaded
			if (BlockState.CODEC.parse(upgrade(References.BLOCK_STATE, state)).result().map(BlockState::getBlock).orElse(null) != b)throw Computers.fail(h, "Block " + old);
			CompoundTag item = new CompoundTag();
			item.putString("id", old.toString());
			item.putInt("count", 1);
			var ops = h.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
			if (ItemStack.CODEC.parse(ops, upgrade(References.ITEM_STACK, item).getValue()).result().filter(s -> s.is(b.asItem())).isEmpty())throw Computers.fail(h, "Item " + old);
		}
		for (String be : Arrays.asList("gpu", "monitor", "wdt", "redstone_port", "keyboard")) {
			CompoundTag tag = new CompoundTag();
			tag.putString("id", "toms_peripherals:" + be);
			String id = upgrade(References.BLOCK_ENTITY, tag).get("id").asString("");
			if (!BuiltInRegistries.BLOCK_ENTITY_TYPE.getOptional(Identifier.parse(id)).isPresent())throw Computers.fail(h, "Block entity " + id);
		}
		h.succeed();
	}

	/** The camera at 4,3,2 looks south. A wall is in front of it: yellow at the top, blue on the left and red on the right side. */
	private static void cameraRoom(GameTestHelper h) {
		h.setBlock(new BlockPos(4, 3, 2), Content.camera.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
		for (int x = 0; x <= 8; x++)
			for (int y = 1; y <= 6; y++)
				h.setBlock(new BlockPos(x, y, 6), y >= 4 ? Blocks.CONCRETE.pick(DyeColor.YELLOW) : x >= 5 ? Blocks.CONCRETE.pick(DyeColor.BLUE) : Blocks.CONCRETE.pick(DyeColor.RED));
	}

	private static final String CAMERA = """
			local cam = assert(peripheral.find('tm_camera'), 'no camera')
			local function rgb(c) return math.floor(c / 65536), math.floor(c / 256) % 256, c % 256 end
			local function name(c)
				local r, g, b = rgb(c)
				if r > 2 * g and r > 2 * b then return "red" end
				if b > 2 * r and b > 2 * g then return "blue" end
				if r > 2 * b and g > 2 * b then return "yellow" end
				return ("%06x"):format(c)
			end
			local function expect(got, want) if got ~= want then error("expected " .. want .. ", got " .. got, 2) end end
			""";

	@Test // #16
	public static void cameraTakesPictures(GameTestHelper h) {
		cameraRoom(h);
		Computers c = new Computers(h, new BlockPos(4, 2, 2), CAMERA + """
				local p = cam.takePicture(8, 6, 60)
				expect(#p, 48)
				expect(name(p[1]), "yellow")
				expect(name(p[8]), "yellow")
				expect(name(p[41]), "blue")
				expect(name(p[43]), "blue") -- the edge is left of the center, between 43 and 44
				expect(name(p[44]), "red")
				expect(name(p[45]), "red")
				expect(name(p[48]), "red")

				cam.setRotation(30, -20) -- to the right and down
				local yaw, pitch = cam.getRotation()
				assert(math.abs(yaw - 30) < 0.01 and math.abs(pitch + 20) < 0.01, yaw .. " " .. pitch)
				expect(name(cam.takePicture(1, 1)[1]), "red")
				cam.setRotation(-30, -20)
				expect(name(cam.takePicture(1, 1)[1]), "blue")
				cam.setRotation(30, 20)
				expect(name(cam.takePicture(1, 1)[1]), "yellow")

				assert(not pcall(cam.takePicture, 0, 1))
				assert(not pcall(cam.takePicture, cam.getMaxResolution() + 1, 1))
				assert(not pcall(cam.takePicture, 1, 1, 180))
				assert(not pcall(cam.takePicture))
				""");
		h.succeedWhen(c::assertDone);
	}

	@Test // #16
	public static void cameraSeesThroughGlassAndWater(GameTestHelper h) {
		cameraRoom(h);
		h.setBlock(new BlockPos(3, 3, 4), Blocks.GLASS);
		h.setBlock(new BlockPos(4, 3, 4), Blocks.STAINED_GLASS.pick(DyeColor.BLUE));
		h.setBlock(new BlockPos(5, 3, 4), Blocks.STONE_SLAB); // The upper half is empty
		Computers c = new Computers(h, new BlockPos(4, 2, 2), CAMERA + """
				cam.setRotation(26, 0)
				expect(name(cam.takePicture(1, 1)[1]), "red") -- glass
				cam.setRotation(-20, -4)
				local r, g, b = rgb(cam.takePicture(1, 1)[1])
				assert(r == g and g == b, "slab " .. r .. " " .. g .. " " .. b)
				cam.setRotation(-20, 3)
				expect(name(cam.takePicture(1, 1)[1]), "blue") -- above the slab
				cam.setRotation(10, 0)
				r, g, b = rgb(cam.takePicture(1, 1)[1])
				assert(b > g and r > g, "stained glass " .. r .. " " .. g .. " " .. b)
				""");
		h.succeedWhen(c::assertDone);
	}

	@Test // #16
	public static void cameraSeesEntities(GameTestHelper h) {
		cameraRoom(h);
		h.setBlock(new BlockPos(4, 2, 4), Blocks.STONE);
		h.spawnWithNoFreeWill(EntityTypes.SLIME, new BlockPos(4, 3, 4)).setSize(1, true);
		Computers c = new Computers(h, new BlockPos(4, 2, 2), CAMERA + """
				cam.setRotation(0, -8)
				local r, g, b = rgb(cam.takePicture(1, 1)[1])
				assert(g > r and g > b, r .. " " .. g .. " " .. b)
				""");
		h.succeedWhen(c::assertDone);
	}

	/** Number of loaded chunks up to 256 blocks to the north. */
	private static int loadedChunks(GameTestHelper h) {
		ChunkPos c = ChunkPos.containing(h.absolutePos(new BlockPos(4, 3, 2)));
		int n = 0;
		for (int x = -16; x <= 16; x++)
			for (int z = -16; z <= 0; z++)
				if (h.getLevel().getChunkSource().getChunkNow(c.x() + x, c.z() + z) != null)n++;
		return n;
	}

	@Test(changesConfig = true) // #16
	public static void bigPicturesDoNotLoadChunks(GameTestHelper h) {
		Config.maxCameraDistance = 256;
		cameraRoom(h);
		// Looks at the sky, the slowest case
		Computers c = new Computers(h, new BlockPos(4, 2, 2), CAMERA + """
				cam.setRotation(180, 10)
				local size = cam.getMaxResolution()
				expect(#cam.takePicture(size, size), size * size)
				""");
		int loaded = loadedChunks(h);
		if (loaded > 400)throw Computers.fail(h, "Too many chunks are loaded for this test: " + loaded);
		h.succeedWhen(() -> {
			c.assertDone();
			int now = loadedChunks(h);
			if (now > loaded)throw Computers.fail(h, "Loaded " + (now - loaded) + " chunks");
		});
	}

	@Test // #16
	public static void picturesCanBecomeImages(GameTestHelper h) {
		cameraRoom(h);
		h.setBlock(new BlockPos(5, 2, 2), Content.gpu.get());
		Computers c = new Computers(h, new BlockPos(4, 2, 2), CAMERA + FIND + """
				local p = cam.takePicture(30, 20)
				local img = gpu.imageFromBuffer(30, p)
				expect(img.getWidth(), 30)
				expect(img.getHeight(), 20)
				expect(img.getRGB(1, 1), p[1])
				expect(img.getRGB(30, 20), p[600])
				img.free()
				""");
		h.succeedWhen(c::assertDone);
	}

	@Test
	public static void exampleCamera(GameTestHelper h) {
		h.setBlock(new BlockPos(2, 3, 4), Content.camera.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
		h.setBlock(new BlockPos(2, 3, 6), Blocks.CONCRETE.pick(DyeColor.RED));
		example(h, "camera");
	}

	/** Blocks placed by commands and structures used to be full of water. */
	@Test
	public static void blocksAreDryByDefault(GameTestHelper h) {
		for (Block b : BuiltInRegistries.BLOCK) {
			if (BuiltInRegistries.BLOCK.getKey(b).getNamespace().equals("legion_peripherals") && !b.defaultBlockState().getFluidState().isEmpty())
				throw Computers.fail(h, b + " is waterlogged");
		}
		h.succeed();
	}

	@Test
	public static void redstonePort(GameTestHelper h) {
		h.setBlock(new BlockPos(3, 2, 4), Content.redstonePort.get());
		h.setBlock(new BlockPos(3, 3, 4), Blocks.REDSTONE_LAMP);
		Computers c = new Computers(h, new BlockPos(2, 2, 4), """
				local port = assert(peripheral.find("tm_rsPort"), "no port")
				assert(port.getAnalogInput("east") == 0)
				ready()
				while port.getAnalogInput("east") == 0 do sleep(0.05) end
				assert(port.getAnalogInput("east") == 15 and port.getAnalogInput("north") == 0)
				port.setOutput("up", true)
				""");
		Computers.whenReady(h, () -> h.setBlock(new BlockPos(4, 2, 4), Blocks.REDSTONE_BLOCK), c);
		h.succeedWhen(() -> {
			c.assertDone();
			h.assertBlockProperty(new BlockPos(3, 3, 4), BlockStateProperties.LIT, true);
		});
	}

	/** Copies the saved data of a block to a new one. */
	private static void copy(GameTestHelper h, BlockPos from, BlockPos to, CompoundTag tag) {
		h.setBlock(to, h.getBlockState(from));
		h.getBlockEntity(to, BlockEntity.class).loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), tag));
	}

	@Test
	public static void settingsAreSaved(GameTestHelper h) {
		BlockPos camera = new BlockPos(4, 3, 2), timer = new BlockPos(4, 2, 1), camera2 = camera.above(2), timer2 = camera.above(3);
		h.setBlock(camera, Content.camera.get());
		h.setBlock(timer, Content.wdt.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
		Computers c = new Computers(h, new BlockPos(4, 2, 2), """
				peripheral.find("tm_camera").setRotation(12.5, -40)
				local timer = peripheral.find("tm_wdt")
				timer.setTimeout(12345)
				timer.setEnabled(true)
				""");
		h.succeedWhen(() -> {
			c.assertDone();
			var registries = h.getLevel().registryAccess();
			CompoundTag saved = h.getBlockEntity(camera, CameraBlockEntity.class).saveCustomOnly(registries);
			copy(h, camera, camera2, saved);
			copy(h, timer, timer2, h.getBlockEntity(timer, WatchDogTimerBlockEntity.class).saveCustomOnly(registries));
			CameraBlockEntity cam = h.getBlockEntity(camera2, CameraBlockEntity.class);
			if (saved.getFloatOr("yaw", 0) != 12.5F || !cam.saveCustomOnly(registries).equals(saved))throw Computers.fail(h, "Camera: " + saved);
			WatchDogTimerBlockEntity wdt = h.getBlockEntity(timer2, WatchDogTimerBlockEntity.class);
			if (!wdt.isEnabled() || wdt.getTimeLimit() != 12345)throw Computers.fail(h, "Timer: " + wdt.isEnabled() + " " + wdt.getTimeLimit());
		});
	}

	@Test
	public static void clientsGetThePicture(GameTestHelper h) {
		Computers c = run(h, FIND + "gpu.refreshSize() gpu.fill(0x123456) gpu.filledRectangle(18, 18, 1, 1, 0xFF0000) gpu.sync()");
		BlockPos pos = new BlockPos(5, 2, 4), pos2 = new BlockPos(5, 6, 4);
		h.succeedWhen(() -> {
			c.assertDone();
			assertPixel(h, pos, 1, 1, 0xFF0000);
			copy(h, pos, pos2, h.getBlockEntity(pos, MonitorBlockEntity.class).getUpdateTag(h.getLevel().registryAccess()));
			assertPixel(h, pos2, 1, 1, 0xFF0000);
			assertPixel(h, pos2, 2, 1, 0x123456);
		});
	}

	/** The game only logs broken files. */
	@Test
	public static void everythingCanBeCraftedAndDropsItself(GameTestHelper h) {
		Set<String> results = new HashSet<>();
		for (var recipe : h.getLevel().getServer().getRecipeManager().getRecipes()) {
			Identifier id = recipe.id().identifier();
			if (id.getNamespace().equals("legion_peripherals"))results.add(id.getPath());
		}
		results.remove("redstone_relay"); // Belongs to ComputerCraft
		Set<String> items = new HashSet<>();
		for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
			if (id.getNamespace().equals("legion_peripherals"))items.add(id.getPath());
		}
		if (!results.equals(items))throw Computers.fail(h, "Recipes: " + results + ", items: " + items);
		for (Block b : BuiltInRegistries.BLOCK) {
			if (!BuiltInRegistries.BLOCK.getKey(b).getNamespace().equals("legion_peripherals"))continue;
			var drops = Block.getDrops(b.defaultBlockState(), h.getLevel(), h.absolutePos(BlockPos.ZERO), null, null, ItemStack.EMPTY);
			if (drops.size() != 1 || !drops.get(0).is(b.asItem()))throw Computers.fail(h, b + " drops " + drops);
		}
		h.succeed();
	}

	private static void example(GameTestHelper h, String name) {
		Computers c = run(h, Computers.example(name));
		h.succeedWhen(() -> {
			c.assertNotFailed();
			Set<Integer> colors = new HashSet<>();
			for (int i = 0; i < 6; i++) {
				MonitorBlockEntity m = h.getBlockEntity(new BlockPos(4 + i % 3, 2 + i / 3, 4), MonitorBlockEntity.class);
				for (int p : m.screen) colors.add(p);
			}
			if (colors.size() < 2)throw Computers.fail(h, name + " did not draw anything");
			c.stopExample();
			c.assertDone();
		});
	}

	// #44
	@Test public static void exampleCube3d(GameTestHelper h) { example(h, "cube3d"); }
	@Test public static void exampleCubeTex(GameTestHelper h) { example(h, "cubeTex"); }
	@Test public static void exampleShapes(GameTestHelper h) { example(h, "shapes"); }
	@Test public static void exampleRoom3d(GameTestHelper h) { example(h, "room3d"); }
	@Test public static void exampleMouseLook(GameTestHelper h) { example(h, "mouseLook"); }
	@Test public static void exampleTermEmu(GameTestHelper h) { example(h, "termEmuTest"); }

	@Test
	public static void exampleCubeTexImg(GameTestHelper h) {
		Computers c = run(h, Computers.example("cubeTexImg"));
		h.succeedWhen(() -> {
			c.assertDone();
			if (!c.hasFile("image.png"))throw Computers.fail(h, "image.png was not saved");
		});
	}

	private static void clickExample(GameTestHelper h, String name) {
		Computers c = run(h, Computers.example(name));
		// The top left pixel, the 3x3 rectangle around it used to crash gpuDraw
		h.onEachTick(() -> h.getBlockEntity(new BlockPos(3, 2, 4), GPUBlockEntity.class).monitorClick(h.getBlockEntity(new BlockPos(4, 3, 4), MonitorBlockEntity.class), 0, 0, false));
		h.succeedWhen(() -> {
			c.assertNotFailed();
			assertPixel(h, new BlockPos(4, 3, 4), 1, 1, 0xFFFFFF);
			c.stopExample();
			c.assertDone();
		});
	}

	@Test public static void exampleGpuDraw(GameTestHelper h) { clickExample(h, "gpuDraw"); }
	@Test public static void exampleGpuCursor(GameTestHelper h) { clickExample(h, "gpuCursor"); }
}
