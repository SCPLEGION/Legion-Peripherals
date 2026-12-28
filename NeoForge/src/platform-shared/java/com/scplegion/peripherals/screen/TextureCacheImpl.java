package com.scplegion.peripherals.screen;

import java.util.concurrent.atomic.AtomicInteger;

import org.lwjgl.system.MemoryUtil;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;

import com.scplegion.peripherals.PeripheralsMod;
import com.scplegion.peripherals.block.entity.MonitorBlockEntity;

/** Only for the render thread. */
public class TextureCacheImpl implements TextureCache {
	private static final AtomicInteger NEXT_ID = new AtomicInteger();

	private final Identifier id = Identifier.fromNamespaceAndPath(PeripheralsMod.ID, "monitor/" + NEXT_ID.getAndIncrement());
	private MonitorBlockEntity be;
	private NativeImage image;
	private TextureResources texture;
	private boolean needsUpdate = true;

	public TextureCacheImpl(MonitorBlockEntity be) {
		this.be = be;
	}

	@Override
	public void invalidate() {
		needsUpdate = true;
	}

	@Override
	public void cleanup() {
		be = null;
		close();
	}

	@Override
	public Identifier getTexture() {
		if (be == null || be.screen.length == 0)return null;
		if (needsUpdate) {
			load(be.width, be.screen);
			needsUpdate = false;
		}
		return texture == null ? null : id;
	}

	private void load(int w, int[] img) {
		if (w < 1 || img.length % w != 0) {
			PeripheralsMod.LOGGER.warn("Attempting to load an invalid texture");
			return;
		}
		int h = img.length / w;

		boolean resize = image == null || image.getWidth() != w || image.getHeight() != h;
		if (resize) {
			close();
			image = new NativeImage(w, h, false);
		}
		MemoryUtil.memIntBuffer(image.pixels, img.length).put(img);
		if (resize) {
			texture = TextureResources.from2dImage(id::toString, image);
			Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
		} else
			image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture.texture());
	}

	private void close() {
		if (image == null)return;
		Minecraft.getInstance().getTextureManager().release(id);
		texture.close();
		image.close();
		texture = null;
		image = null;
	}
}
