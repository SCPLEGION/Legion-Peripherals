package com.scplegion.peripherals.gpu;

import static com.scplegion.peripherals.gpu.Lua.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.scplegion.peripherals.api.LuaException;

/** The features requested in the issues of Tom's Peripherals. */
class FeaturesTest {
	private final VRAM vram = new VRAM(16 * 1024 * 1024);
	private final GPUImpl gpu = image(vram, 32, 32);

	private String art(int w, int h) {
		StringBuilder b = new StringBuilder();
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) b.append(pixel(gpu, x, y) == RED ? '#' : '.');
			b.append('\n');
		}
		return b.toString();
	}

	@Test // #38
	void circle() {
		call(gpu, "circle", 4, 4, 3, hex(RED));
		assertEquals("""
				..###..
				.#...#.
				#.....#
				#.....#
				#.....#
				.#...#.
				..###..
				""", art(7, 7));
		call(gpu, "circle", 20, 20, 0, hex(RED));
		assertEquals(RED, pixel(gpu, 19, 19));
	}

	@Test // #38
	void filledCircle() {
		call(gpu, "filledCircle", 4, 4, 3, hex(RED));
		assertEquals("""
				..###..
				.#####.
				#######
				#######
				#######
				.#####.
				..###..
				""", art(7, 7));
	}

	@Test // #38: "it has many holes in the circle"
	void filledCirclesHaveNoHolesAndMatchTheOutline() {
		for (int r = 0; r < 15; r++) {
			GPUImpl a = image(vram, 32, 32), b = image(vram, 32, 32);
			call(a, "filledCircle", 16, 16, r, hex(RED));
			call(b, "filledCircle", 16, 16, r, hex(RED));
			call(b, "circle", 16, 16, r, hex(RED));
			assertEquals(count(a, RED), count(b, RED), "outline outside of the filled circle, r=" + r);
			for (int y = 0; y < 32; y++) {
				int changes = 0;
				for (int x = 1; x < 32; x++) if (pixel(a, x, y) != pixel(a, x - 1, y)) changes++;
				assertTrue(changes == 0 || changes == 2, "hole in row " + y + ", r=" + r);
			}
		}
	}

	@Test
	void circlesAreClipped() {
		call(gpu, "circle", -5, -5, 20, hex(RED));
		call(gpu, "filledCircle", 40, 40, 15, hex(RED));
		call(gpu, "arc", 40, 1, 15, 0, 360, hex(RED));
		assertTrue(count(gpu, RED) > 0);
		assertThrows(LuaException.class, () -> call(gpu, "circle", 1, 1, -1));
		assertThrows(LuaException.class, () -> call(gpu, "circle", 1, 1, 1e9));
	}

	@Test // #38, "a function that draws an arc would probably have more uses"
	void arc() {
		call(gpu, "arc", 4, 4, 3, 0, 90, hex(RED));
		assertEquals("""
				.......
				.......
				.......
				......#
				......#
				.....#.
				...##..
				""", art(7, 7));
		call(gpu, "fill", 0);
		call(gpu, "arc", 4, 4, 3, 270, 0, hex(RED)); // crosses zero
		assertEquals("""
				...##..
				.....#.
				......#
				......#
				.......
				.......
				.......
				""", art(7, 7));
		call(gpu, "fill", 0);
		call(gpu, "arc", 4, 4, 3, -90, 270, hex(RED));
		assertEquals(16, count(gpu, RED), "full circle");
	}

	@Test // #30
	void parentWindows() {
		Object w1 = get(gpu, "createWindow", 5, 6, 20, 20);
		Object w2 = get(w1, "createWindow", 3, 4, 10, 10);
		Object w3 = get(w2, "createWindow3D", 1, 1, 4, 4);
		assertSame(w2, get(w3, "getParentWindow"));
		assertSame(w1, get(w2, "getParentWindow"));
		assertSame(gpu, get(w1, "getParentWindow"));
		assertNull(get(gpu, "getParentWindow"));
	}

	@Test // #34
	void clearVram() {
		double before = ((Number) get(gpu, "getUsedMemory")).doubleValue();
		Object img = get(gpu, "newImage", 100, 100);
		Object buf = get(gpu, "newBuffer", 1000);
		Object win = get(gpu, "createWindow", 1, 1, 10, 10);
		Object gl = get(gpu, "createWindow3D", 1, 1, 10, 10);
		assertTrue(((Number) get(gpu, "getUsedMemory")).doubleValue() >= before + 40000 + 1000 + 400 + 400);
		VRAM.VRAMObject screen = () -> 64;
		vram.alloc(screen);
		call(gl, "clear");
		vram.clear();
		assertEquals(64, vram.getUsedMemory());
		assertTrue(assertThrows(LuaException.class, () -> call(img, "getWidth")).getMessage().contains("free"));
		assertTrue(assertThrows(LuaException.class, () -> call(buf, "length")).getMessage().contains("free"));
		call(win, "fill", hex(RED));
		assertTrue(assertThrows(LuaException.class, () -> call(win, "sync")).getMessage().contains("free"));
		assertTrue(assertThrows(LuaException.class, () -> call(gl, "render")).getMessage().contains("free"));
	}

	@Test // #34
	void singleObjectsCanBeFreed() {
		long before = vram.getUsedMemory();
		for (int i = 0; i < 1000; i++) { // 1000 * 128k does not fit into 16M
			Object win = get(gpu, "createWindow", 1, 1, 256, 128);
			call(win, "free");
			Object gl = get(gpu, "createWindow3D", 1, 1, 128, 128);
			call(gl, "glFrustum", 90, 0.1, 100);
			call(gl, "render");
			call(gl, "glBindTexture", get(gl, "glGenTextures"));
			call(gl, "glTexImage", 1, 0, 0, 0);
			call(gl, "free");
			call(get(gpu, "newImage", 256, 128), "free");
		}
		assertEquals(before, vram.getUsedMemory());
	}

	@Test // #9
	void drawImageWithTransparency() {
		Object img = get(gpu, "imageFromBuffer", 3, 0x00FFFFFF, hex(0x80FF0000), hex(GREEN));
		call(gpu, "fill", hex(BLUE));
		call(gpu, "drawImage", 1, 1, get(img, "ref"), true);
		assertEquals(BLUE, pixel(gpu, 0, 0));
		assertEquals(0xFF80007F, pixel(gpu, 1, 0));
		assertEquals(GREEN, pixel(gpu, 2, 0));
		call(gpu, "drawImage", 1, 2, get(img, "ref"));
		assertEquals(0x00FFFFFF, pixel(gpu, 0, 1), "copies without the flag");
	}

	@Test // #9
	void texturesWithTransparency() {
		GPU3D gl = (GPU3D) get(gpu, "createWindow3D", 1, 1, 32, 32);
		call(gl, "glFrustum", 90, 0.1, 100);
		call(gl, "glEnable", GLConstants.GL_BLEND);
		// A transparent triangle in front of a red one, added first
		call(gl, "glEnable", GLConstants.GL_TEXTURE_2D);
		call(gl, "glBindTexture", get(gl, "glGenTextures"));
		call(gl, "glTexImage", 1, 0x00FFFFFF);
		ReportedBugsTest.triangle(gl, 1);
		call(gl, "glDisable", GLConstants.GL_TEXTURE_2D);
		ReportedBugsTest.triangle(gl, 2);
		call(gl, "render");
		call(gl, "sync");
		int visible = count(gpu, RED);
		assertTrue(visible > 20, "red pixels: " + visible);

		// Without blending the closer one hides it
		call(gl, "clear");
		call(gl, "glDisable", GLConstants.GL_BLEND);
		call(gl, "glEnable", GLConstants.GL_TEXTURE_2D);
		ReportedBugsTest.triangle(gl, 1);
		call(gl, "glDisable", GLConstants.GL_TEXTURE_2D);
		ReportedBugsTest.triangle(gl, 2);
		call(gl, "render");
		call(gl, "sync");
		assertEquals(0, count(gpu, RED));
	}

	@Test
	void vramLimitFollowsTheConfig() {
		long[] limit = { 1000 };
		VRAM v = new VRAM(() -> limit[0]);
		assertFalse(v.checkSize(2000));
		limit[0] = 3000;
		assertTrue(v.checkSize(2000));
		assertEquals(3000, v.getMaxMemory());
	}

	@Test
	void rectanglesAreClipped() {
		call(gpu, "filledRectangle", 0, 0, 3, 3, hex(RED)); // gpuDraw.lua crashed when clicking the edge of the screen
		assertEquals(4, count(gpu, RED));
		call(gpu, "filledRectangle", 31, 31, 1e12, 1e12, hex(GREEN));
		assertEquals(4, count(gpu, GREEN));
		assertThrows(LuaException.class, () -> call(gpu, "filledRectangle", -5, 1, 3, 3));
		assertThrows(LuaException.class, () -> call(gpu, "filledRectangle", 50, 1, 3, 3));
	}

	@Test
	void constantsAreListed() {
		var c = Arrays.asList(call(get(gpu, "createWindow3D", 1, 1, 2, 2), "getConstants"));
		assertTrue(c.containsAll(Arrays.asList("GL_TRIANGLES", "GL_TEXTURE_2D", "GL_BLEND", 0xBE2)), c.toString());
	}

	@Test
	void unknownFontsStayUnknown() {
		for (int i = 0; i < 2; i++)
			assertEquals("Font file not found", assertThrows(LuaException.class, () -> call(gpu, "setFont", "nope")).getMessage());
		call(gpu, "drawText", 1, 1, "ok");
	}

	@Test // Big pictures do not fit into the arguments of a function
	void pixelsAsTable() {
		java.util.Map<Object, Object> table = new java.util.HashMap<>();
		for (int i = 1; i <= 6; i++) table.put((double) i, hex(0xFF000000 | i));
		call(gpu, "drawBuffer", 2, 1, 3, 1, table);
		assertEquals(0xFF000001, pixel(gpu, 1, 0));
		assertEquals(0xFF000006, pixel(gpu, 3, 1));
		Object img = get(gpu, "imageFromBuffer", 2, table);
		assertEquals(3, get(img, "getHeight"));
		table.remove(2.0);
		assertThrows(LuaException.class, () -> call(gpu, "drawBuffer", 1, 1, 3, 1, table));
	}
}
