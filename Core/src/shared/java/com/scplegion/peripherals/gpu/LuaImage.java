package com.scplegion.peripherals.gpu;

import java.io.IOException;

import com.scplegion.peripherals.api.LuaException;
import com.scplegion.peripherals.api.LuaMethod;
import com.scplegion.peripherals.api.ReferenceableLuaObject;
import com.scplegion.peripherals.gpu.BaseGPU.GPUContext;
import com.scplegion.peripherals.gpu.VRAM.VRAMObject;
import com.scplegion.peripherals.util.Image;
import com.scplegion.peripherals.util.ImageIO;
import com.scplegion.peripherals.util.ParamCheck;

public class LuaImage extends ReferenceableLuaObject implements GPUContext, VRAMObject {
	private final VRAM vram;
	private Image image;

	public LuaImage(VRAM vram, Image image) {
		super(vram.getRefMngr());
		this.vram = vram;
		this.image = image;
	}

	@Override
	@LuaMethod
	public int getWidth() {
		if (image == null)throw new LuaException("Error: Use after free");
		return image.getWidth();
	}

	@Override
	@LuaMethod
	public int getHeight() {
		if (image == null)throw new LuaException("Error: Use after free");
		return image.getHeight();
	}

	@LuaMethod
	public Object[] getAsBuffer() {
		if (image == null)throw new LuaException("Error: Use after free");
		Object[] a = new Object[image.getWidth() * image.getHeight()];
		int[] d = image.getData();
		for (int i = 0; i < d.length; i++) {
			a[i] = d[i];
		}
		return a;
	}

	@Override
	@LuaMethod
	public Object ref() {
		if (image == null)throw new LuaException("Error: Use after free");
		return super.ref();
	}

	@Override
	public void set(int x, int y, int c) {
		if (image == null)throw new LuaException("Error: Use after free");
		if (x < 0 || y < 0 || x >= image.getWidth() || y >= image.getHeight())throw new LuaException("Out of boundary");
		image.setRGB(x, y, c);
	}

	@Override
	public int get(int x, int y) {
		return getImage().getRGB(x, y);
	}

	@Override
	public void sync() {}

	@LuaMethod
	public Object gpuDraw() throws LuaException {
		if (image == null)throw new LuaException("Error: Use after free");
		return new GPUImpl(this);
	}

	@Override
	public VRAM getVRam() {
		return vram;
	}

	@Override
	public long getSize() {
		Image i = image;
		return i == null ? 0 : i.getWidth() * (long) i.getHeight() * 4;
	}

	@Override
	public boolean release() {
		if (image != null)vram.getRefMngr().remove(this);
		image = null;
		return true;
	}

	public Image getImage() throws LuaException {
		if (image == null)throw new LuaException("Error: Use after free");
		return image;
	}

	@LuaMethod
	public void free() throws LuaException {
		if (image == null)return;
		release();
		vram.free(this);
	}

	@LuaMethod
	public Object[] saveImage() throws LuaException {
		if (image == null)throw new LuaException("Error: Use after free");
		LuaByteBuffer buf = new LuaByteBuffer(vram);
		try {
			ImageIO.write(image, buf.asOutputStream());
		} catch (IOException e) {
			throw new LuaException(e.getMessage());
		}
		return new Object[] {buf};
	}

	@LuaMethod
	public void setRGB(Object[] a) throws LuaException {
		if (image == null)throw new LuaException("Error: Use after free");
		int x = ParamCheck.getInt(a, 0) - 1;
		int y = ParamCheck.getInt(a, 1) - 1;
		checkBounds(x, y);
		int rgb = ParamCheck.toColor(a, 2);
		image.setRGB(x, y, rgb);
	}

	@LuaMethod
	public int getRGB(Object[] a) throws LuaException {
		if (image == null)throw new LuaException("Error: Use after free");
		int x = ParamCheck.getInt(a, 0) - 1;
		int y = ParamCheck.getInt(a, 1) - 1;
		checkBounds(x, y);
		return image.getRGB(x, y);
	}

	private void checkBounds(int x, int y) throws LuaException {
		if (x < 0 || y < 0 || x >= image.getWidth() || y >= image.getHeight())
			throw new LuaException("Out of boundary: " + (x + 1) + "," + (y + 1));
	}
}