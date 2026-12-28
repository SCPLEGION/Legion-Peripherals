package com.scplegion.peripherals.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;

import com.scplegion.peripherals.menu.KeyboardMenu;

public class KeyboardScreen extends Screen implements MenuAccess<KeyboardMenu> {
	public static final MenuScreens.ScreenConstructor<KeyboardMenu, KeyboardScreen> FACTORY = KeyboardScreen::new;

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
		grabMouse();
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

	/** The mouse turns the player while this screen is open. */
	private void grabMouse() {
		this.minecraft.mouseHandler.grabMouse(); // Closes the screen
		this.minecraft.gui.screen = this;
		KeyMapping.releaseAll();
	}

	/**
	 * The mouse normally turns the player while this screen is open. When it is locked the cursor stays hidden, but the
	 * movement goes to the computer.
	 */
	void setMouseLocked(boolean locked) {
		if (locked) {
			this.minecraft.mouseHandler.releaseMouse();
			Window window = this.minecraft.getWindow();
			InputConstants.grabMouse(window, window.getScreenWidth() / 2.0, window.getScreenHeight() / 2.0);
		} else {
			grabMouse();
			this.minecraft.onTextInputFocusChange(this.keyHandler, true); // Closing the screen has stopped it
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
			Window window = this.minecraft.getWindow();
			InputConstants.releaseMouse(window, window.getScreenWidth() / 2.0, window.getScreenHeight() / 2.0);
		}
		super.removed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public final boolean keyPressed(KeyEvent event) {
		return event.key() == InputConstants.KEY_TAB && this.getFocused() != null && this.getFocused() == this.keyHandler
				? this.getFocused().keyPressed(event)
						: super.keyPressed(event);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		Font font = this.minecraft.font;
		List<FormattedCharSequence> lines = new ArrayList<>();
		int w = (int) (this.width * 0.8D);
		lines.addAll(font.split(Component.translatable("label.legion_peripherals.keyboard.open"), w));
		lines.addAll(font.split(keyHandler.getInfo(), w));
		int y = 10;

		for (Iterator<FormattedCharSequence> var8 = lines.iterator(); var8.hasNext(); y += 9) {
			FormattedCharSequence line = var8.next();
			graphics.text(font, line, this.width / 2 - this.minecraft.font.width(line) / 2, y, 0xFFFFFFFF, true);
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
	}
}
