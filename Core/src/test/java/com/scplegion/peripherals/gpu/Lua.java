package com.scplegion.peripherals.gpu;

import java.util.Arrays;

import com.scplegion.peripherals.api.ITMLuaObject;
import com.scplegion.peripherals.gpu.font.FontManager;

/** Calls methods the way a Lua program does: every number arrives as a double. */
final class Lua {
	static {
		FontManager.init();
	}

	static final int RED = 0xFFFF0000, GREEN = 0xFF00FF00, BLUE = 0xFF0000FF, WHITE = 0xFFFFFFFF;

	private Lua() {}

	/** The value Lua has for a literal like 0xFFCC4C4C. */
	static double hex(int argb) {
		return argb & 0xFFFFFFFFL;
	}

	static Object[] call(Object obj, String method, Object... args) {
		Object[] a = Arrays.stream(args).map(e -> e instanceof Number n ? (Object) n.doubleValue() : e).toArray();
		return ((ITMLuaObject) obj).call(null, method, a);
	}

	static Object get(Object obj, String method, Object... args) {
		Object[] r = call(obj, method, args);
		return r == null || r.length == 0 ? null : r[0];
	}

	static GPUImpl image(VRAM vram, int w, int h) {
		return (GPUImpl) get(get(new GPUImpl(new LuaImage(vram, new com.scplegion.peripherals.util.Image(1, 1))), "newImage", w, h), "gpuDraw");
	}

	static int pixel(BaseGPU gpu, int x, int y) {
		return ((LuaImage) gpu.ctx).getImage().getRGB(x, y);
	}

	static int count(BaseGPU gpu, int argb) {
		return (int) Arrays.stream(((LuaImage) gpu.ctx).getImage().getData()).filter(c -> c == argb).count();
	}
}
