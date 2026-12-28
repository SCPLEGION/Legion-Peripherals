package com.scplegion.peripherals.gpu;

import com.scplegion.peripherals.api.LuaException;
import com.scplegion.peripherals.gpu.BaseGPU.GPUContext;
import com.scplegion.peripherals.gpu.VRAM.VRAMObject;

public class WindowGPUContext implements GPUContext, VRAMObject {
	private final GPUContext ctx;
	private final Rect rect;
	private int[][] screen;
	private boolean released;
	private Runnable recalc;

	public WindowGPUContext(GPUContext ctx, Rect rect) throws LuaException {
		this.ctx = ctx;
		this.rect = rect;
		ctx.getVRam().checkSizeEx(sizeOf(rect.getW(), rect.getH()));
		screen = new int[rect.getW()][rect.getH()];
		ctx.getVRam().alloc(this);
	}

	private static long sizeOf(int w, int h) {
		return w * (long) h * 4;
	}

	@Override
	public void set(int x, int y, int c) {
		if(x < screen.length && x >= 0 && y >= 0 && y < screen[0].length)
			screen[x][y] = c;
	}

	@Override
	public int get(int x, int y) {
		return x < screen.length && x >= 0 && y >= 0 && y < screen[0].length ? screen[x][y] : 0;
	}

	@Override
	public void sync() throws LuaException {
		if (released)throw new LuaException("Error: Use after free");
		int xs = rect.getX();
		int ys = rect.getY();
		int iw = rect.getW();
		int ih = rect.getH();
		if(screen.length != iw || screen[0].length != ih){
			if(iw < 1 || ih < 1)throw new LuaException("Invalid window size");
			ctx.getVRam().reallocEx(this, sizeOf(iw, ih));
			screen = new int[iw][ih];
			if(recalc != null)recalc.run();
			return;
		}
		int w = ctx.getWidth();
		int h = ctx.getHeight();
		for (int x = Math.max(-xs, 0);x + xs < w && x < iw;x++) {
			int[] js = screen[x];
			for (int y = Math.max(-ys, 0);y + ys < h && y < ih;y++) {
				int c = js[y];
				ctx.set(x + xs, y + ys, c);
			}
		}
	}

	@Override
	public int getWidth() {
		return rect.getW();
	}

	@Override
	public int getHeight() {
		return rect.getH();
	}

	@Override
	public VRAM getVRam() {
		return ctx.getVRam();
	}

	public int[][] getScreen() {
		return screen;
	}

	public void setRecalc(Runnable recalc) {
		this.recalc = recalc;
	}

	@Override
	public long getSize() {
		return released ? 0 : sizeOf(screen.length, screen[0].length);
	}

	@Override
	public boolean release() {
		released = true;
		screen = new int[1][0];
		return true;
	}

	public boolean isReleased() {
		return released;
	}

	public void free() {
		release();
		ctx.getVRam().free(this);
	}

	@Override
	public Rect getBounds() {
		return rect;
	}
}