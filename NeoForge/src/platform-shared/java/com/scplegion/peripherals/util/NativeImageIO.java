package com.scplegion.peripherals.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;

import org.lwjgl.stb.STBIWriteCallback;
import org.lwjgl.stb.STBImage;
import org.lwjgl.stb.STBImageWrite;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;

import com.scplegion.peripherals.math.Vec2i;

public class NativeImageIO implements IImageIO {

	@Override
	public Image read(InputStream f) throws IOException {
		try(NativeImage ni = NativeImage.read(f)) {
			Image i = new Image(ni.getWidth(), ni.getHeight());
			for(int y = 0;y<ni.getHeight();y++) {
				for(int x = 0;x<ni.getWidth();x++) {
					i.setRGB(x, y, ni.getPixel(x, y));
				}
			}
			return i;
		}
	}

	@Override
	public Vec2i getSize(InputStream din) throws IOException {
		ByteBuffer byteBufferIn = null;
		try (MemoryStack memorystack = MemoryStack.stackPush()) {
			byteBufferIn = TextureUtil.readResource(din);
			((Buffer)byteBufferIn).rewind();
			IntBuffer intbuffer = memorystack.mallocInt(1);
			IntBuffer intbuffer1 = memorystack.mallocInt(1);
			IntBuffer intbuffer2 = memorystack.mallocInt(1);
			if(!STBImage.stbi_info_from_memory(byteBufferIn, intbuffer, intbuffer1, intbuffer2)) {
				throw new IOException("Could not load image: " + STBImage.stbi_failure_reason());
			}
			return new Vec2i(intbuffer.get(0), intbuffer1.get(0));
		} finally {
			MemoryUtil.memFree(byteBufferIn);
		}
	}

	@Override
	public void write(Image img, OutputStream f) throws IOException {
		try (NativeImage ni = createFromBufferedImage(img)) {
			// The buffer is only valid inside of the callback
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			STBIWriteCallback writer = STBIWriteCallback.create((context, data, size) -> {
				byte[] bytes = new byte[size];
				STBIWriteCallback.getData(data, size).get(bytes);
				out.writeBytes(bytes);
			});
			try {
				if (STBImageWrite.nstbi_write_png_to_func(writer.address(), 0, ni.getWidth(), ni.getHeight(), 4, ni.pixels, 0) == 0)
					throw new IOException("Could not write image");
			} finally {
				writer.free();
			}
			out.writeTo(f);
		}
	}

	public static NativeImage createFromBufferedImage(Image texture) {
		NativeImage ni = new NativeImage(texture.getWidth(), texture.getHeight(), false);
		for(int y = 0;y<texture.getHeight();y++) {
			for(int x = 0;x<texture.getWidth();x++) {
				ni.setPixel(x, y, texture.getRGB(x, y));
			}
		}
		return ni;
	}
}
