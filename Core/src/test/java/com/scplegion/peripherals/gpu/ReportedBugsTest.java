package com.scplegion.peripherals.gpu;

import static com.scplegion.peripherals.gpu.Lua.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.scplegion.peripherals.api.LuaException;

/** One test for every bug reported against Tom's Peripherals that lives in the GPU core. */
class ReportedBugsTest {
	private final VRAM vram = new VRAM(16 * 1024 * 1024);
	private final GPUImpl gpu = image(vram, 64, 32);

	@Test // tom5454/Toms-Peripherals#35, problem 1
	void drawTextUsesOpaqueTextColor() {
		call(gpu, "drawText", 1, 1, "I", hex(0xFFCC4C4C), -1, 2, 1);
		assertTrue(count(gpu, 0xFFCC4C4C) > 0);
		assertEquals(64 * 32, count(gpu, 0xFFCC4C4C) + count(gpu, 0), "no other colours");
	}

	@Test // #35, problem 2
	void drawTextUsesOpaqueBackgroundColor() {
		call(gpu, "drawText", 1, 1, "I", hex(0xFFCC4C4C), hex(0xFF57A64E), 1, 1);
		assertTrue(count(gpu, 0xFFCC4C4C) > 0);
		assertTrue(count(gpu, 0xFF57A64E) > 0);
	}

	@Test
	void drawTextSmartAndDrawCharUseOpaqueColors() {
		call(gpu, "drawTextSmart", 1, 1, "I", hex(RED), hex(GREEN));
		assertTrue(count(gpu, RED) > 0 && count(gpu, GREEN) > 0);
		call(gpu, "fill", 0);
		call(gpu, "drawChar", 1, 1, 40, hex(BLUE), hex(GREEN));
		assertTrue(count(gpu, BLUE) > 0 && count(gpu, GREEN) > 0);
	}

	@Test
	void whiteBackgroundIsNotMistakenForNoBackground() {
		call(gpu, "drawText", 1, 1, "I", hex(RED), hex(WHITE));
		assertTrue(count(gpu, WHITE) > 0);
		call(gpu, "fill", 0);
		call(gpu, "drawText", 1, 1, "I", hex(RED), -1);
		assertEquals(0, count(gpu, WHITE));
	}

	@Test // #46 / PR #43
	void imagePixelsAreIndexedFromOne() {
		Object img = get(gpu, "newImage", 2, 2);
		call(img, "setRGB", 1, 1, hex(RED));
		call(img, "setRGB", 2, 2, hex(GREEN));
		assertArrayEquals(new int[] { RED, 0, 0, GREEN }, ((LuaImage) img).getImage().getData());
		assertEquals(RED, get(img, "getRGB", 1, 1));
		assertThrows(LuaException.class, () -> call(img, "getRGB", 0, 1));
		assertThrows(LuaException.class, () -> call(img, "getRGB", 3, 1));
	}

	@Test // #45: one 3D window must not be able to hide its real size, a huge one must not kill the server
	void windowsAreChargedToVram() {
		VRAM small = new VRAM(64 * 1024);
		GPUImpl g = image(small, 4, 4);
		LuaException e = assertThrows(LuaException.class, () -> call(g, "createWindow", 1, 1, 100000, 100000));
		assertTrue(e.getMessage().contains("VRAM"), e.getMessage());
		assertThrows(LuaException.class, () -> call(g, "newImage", 65536, 65536));
	}

	@Test // found while checking the examples of #44
	void lightingDefaultsToFullBrightness() {
		GPU3D gl = (GPU3D) get(gpu, "createWindow3D", 1, 1, 64, 32);
		call(gl, "glFrustum", 90, 0.1, 1000);
		triangle(gl, 2);
		call(gl, "render");
		call(gl, "sync");
		assertTrue(count(gpu, RED) > 50, "red pixels: " + count(gpu, RED));
	}

	@Test // triangles crossing the near plane were projected with the unclipped vertices
	void nearPlaneClippingKeepsTheVisiblePart() {
		GPU3D gl = (GPU3D) get(gpu, "createWindow3D", 1, 1, 64, 32);
		call(gl, "glFrustum", 90, 0.1, 1000);
		call(gl, "glDirLight", 0, -1, 0);
		// A floor below the camera which starts behind it
		call(gl, "glBegin");
		double[][] v = { { -50, 1, -50 }, { 50, 1, 50 }, { -50, 1, 50 }, { -50, 1, -50 }, { 50, 1, -50 }, { 50, 1, 50 } };
		for (double[] p : v) {
			call(gl, "glVertex", p[0], p[1], p[2]);
			call(gl, "glColor", 255, 0, 0);
		}
		call(gl, "glEnd");
		call(gl, "render");
		call(gl, "sync");
		int drawn = (int) Arrays.stream(((LuaImage) gpu.ctx).getImage().getData()).filter(c -> (c & 0xFF0000) != 0).count();
		for (int x = 0; x < 64; x++)
			assertNotEquals(0, pixel(gpu, x, 28) & 0xFF0000, "floor missing at column " + x);
		assertTrue(drawn > 64 * 10 && drawn <= 64 * 18, "drawn: " + drawn);
	}

	@Test // the attributes of cut vertices were interpolated with the position of another cut
	void clippedVerticesKeepTheirColors() {
		GPU3D gl = (GPU3D) get(gpu, "createWindow3D", 1, 1, 64, 32);
		call(gl, "glFrustum", 90, 0.1, 1000);
		// The red channel grows from 0 at x = -4 to 255 at x = 4, only x = -2..2 is on the screen
		call(gl, "glBegin");
		double[][] v = { { -4, -4 }, { -4, 4 }, { 4, 4 }, { -4, -4 }, { 4, 4 }, { 4, -4 } };
		for (double[] p : v) {
			call(gl, "glVertex", p[0], p[1], 1);
			call(gl, "glColor", p[0] < 0 ? 0 : 255, 0, 0);
		}
		call(gl, "glEnd");
		call(gl, "render");
		call(gl, "sync");
		for (int y = 2; y < 30; y += 9)
			for (int x = 2; x < 62; x += 5) {
				double expected = ((x - 32) / 16d + 4) / 8 * 255;
				assertEquals(expected, (pixel(gpu, x, y) >> 16) & 0xFF, 8, "at " + x + "," + y);
			}
	}

	@Test
	void emptyAndIncompleteGlCallsReportLuaErrors() {
		GPU3D gl = (GPU3D) get(gpu, "createWindow3D", 1, 1, 8, 8);
		assertFalse(assertThrows(LuaException.class, () -> call(gl, "glPopMatrix")).getMessage().contains("Java"));
		call(gl, "glBegin");
		call(gl, "glEnd");
		triangle(gl, 2);
		assertFalse(assertThrows(LuaException.class, () -> call(gl, "render")).getMessage().contains("Java"));
	}

	static void triangle(GPU3D gl, double z) {
		call(gl, "glBegin");
		call(gl, "glVertex", -1, -1, z);
		call(gl, "glColor", 255, 0, 0);
		call(gl, "glVertex", -1, 1, z);
		call(gl, "glVertex", 1, 1, z);
		call(gl, "glEnd");
	}
}
