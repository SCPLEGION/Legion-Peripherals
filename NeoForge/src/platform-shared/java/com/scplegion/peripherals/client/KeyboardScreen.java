package com.scplegion.peripherals.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

import com.mojang.blaze3d.platform.InputConstants;

import com.scplegion.peripherals.menu.KeyboardMenu;

public class KeyboardScreen extends Screen implements MenuAccess<KeyboardMenu> {
	private final KeyboardMenu menu;
	private KeyboardWidget keyHandler;

	public KeyboardScreen(KeyboardMenu menu, Inventory inv, Component p_96550_) {
		super(p_96550_);
		this.menu = menu;
	}

	@Override
	public KeyboardMenu getMenu() {
		return menu;
	}

	@Override
	protected void init() {
		if (this.keyHandler != null)this.keyHandler.release();
		this.minecraft.mouseHandler.grabMouse(); // Closes the screen
		this.minecraft.screen = this;
		KeyMapping.releaseAll();
		super.init();
		this.keyHandler = this.addRenderableWidget(new KeyboardWidget(this));
		this.setFocused(this.keyHandler);
	}

	@Override
	public final void tick() {
		super.tick();
		this.keyHandler.update();
	}

	@Override
	public boolean mouseScrolled(double d, double e, double f, double g) {
		return super.mouseScrolled(d, e, f, g);
	}

	@Override
	public void mouseMoved(double x, double y) {
		this.keyHandler.onMouseMoved(x, y);
	}

	/**
	 * The mouse normally turns the player while this screen is open. When it is locked the cursor stays hidden, but the
	 * movement goes to the computer.
	 */
	void setMouseLocked(boolean locked) {
		if (locked) {
			long window = this.minecraft.getWindow().getWindow();
			this.minecraft.mouseHandler.releaseMouse();
			InputConstants.grabOrReleaseMouse(window, InputConstants.CURSOR_DISABLED, this.minecraft.mouseHandler.xpos(), this.minecraft.mouseHandler.ypos());
			this.minecraft.mouseHandler.setIgnoreFirstMove();
		} else {
			this.minecraft.mouseHandler.grabMouse();
			this.minecraft.screen = this;
			KeyMapping.releaseAll();
		}
	}

	@Override
	public void onClose() {
		this.keyHandler.release();
		this.minecraft.player.closeContainer();
		super.onClose();
	}

	/** Also called when something else closes the screen, for example the death of the player. */
	@Override
	public void removed() {
		if (this.keyHandler != null && this.keyHandler.isMouseLocked()) {
			this.keyHandler.release();
			InputConstants.grabOrReleaseMouse(this.minecraft.getWindow().getWindow(), InputConstants.CURSOR_NORMAL, this.minecraft.mouseHandler.xpos(), this.minecraft.mouseHandler.ypos());
		}
		super.removed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public final boolean keyPressed(int key, int scancode, int modifiers) {
		return key == 258 && this.getFocused() != null && this.getFocused() == this.keyHandler
				? this.getFocused().keyPressed(key, scancode, modifiers)
						: super.keyPressed(key, scancode, modifiers);
	}

	@Override
	public void render(GuiGraphics transform, int mouseX, int mouseY, float partialTicks) {
		super.render(transform, mouseX, mouseY, partialTicks);
		Font font = this.minecraft.font;
		List<FormattedCharSequence> lines = new ArrayList<>();
		int w = (int) (this.width * 0.8D);
		lines.addAll(font.split(Component.translatable("label.legion_peripherals.keyboard.open"), w));
		lines.addAll(font.split(keyHandler.getInfo(), w));
		int y = 10;

		for (Iterator<FormattedCharSequence> var8 = lines.iterator(); var8.hasNext(); y += 9) {
			FormattedCharSequence line = var8.next();
			transform.drawString(font, line, this.width / 2 - this.minecraft.font.width(line) / 2, y, 16777215, true);
		}
	}

	@Override
	public void renderBackground(GuiGraphics p_283688_, int p_296369_, int p_296477_, float p_294317_) {
	}
}
