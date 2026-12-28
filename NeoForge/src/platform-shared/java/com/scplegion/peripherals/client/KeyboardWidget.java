package com.scplegion.peripherals.client;

import java.nio.FloatBuffer;
import java.util.BitSet;

import org.lwjgl.sdl.SDLKeycode;
import org.lwjgl.sdl.SDLMouse;
import org.lwjgl.system.MemoryStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import com.mojang.blaze3d.platform.InputConstants;

import com.scplegion.peripherals.block.entity.MonitorBlockEntity;
import com.scplegion.peripherals.cc.CCMonitor;
import com.scplegion.peripherals.network.Network;

import dan200.computercraft.client.gui.SDLInput;
import dan200.computercraft.shared.peripheral.monitor.MonitorBlock;

public class KeyboardWidget extends AbstractWidget {
	private final Minecraft mc = Minecraft.getInstance();
	private float terminateTimer = -1.0F;
	private float rebootTimer = -1.0F;
	private float shutdownTimer = -1.0F;
	private final BitSet keysDown = new BitSet(256);
	private final KeyboardScreen screen;
	private MonitorHandler monHandler;
	private boolean mouseLocked;
	private float moveX, moveY;

	public KeyboardWidget(KeyboardScreen screen) {
		super(0, 0, 0, 0, Component.empty());
		this.screen = screen;
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		int ch = event.codepoint();
		if (ch >= ' ' && ch <= '~' || ch >= 160 && ch <= 255) {
			charType((char) ch);
		}

		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_ESCAPE) {
			return false;
		} else if (Keys.MOUSE_LOCK.matches(event)) {
			setMouseLocked(!mouseLocked);
			return true;
		} else if (event.isPaste()) {
			paste();
			return true;
		}

		if ((event.modifiers() & InputConstants.MOD_CONTROL) != 0) {
			switch (event.shortcutKey()) {
			case SDLKeycode.SDLK_R:
				if (this.rebootTimer < 0.0F)this.rebootTimer = 0.0F;
				return true;
			case SDLKeycode.SDLK_S:
				if (this.shutdownTimer < 0.0F)this.shutdownTimer = 0.0F;
				return true;
			case SDLKeycode.SDLK_T:
				if (this.terminateTimer < 0.0F)this.terminateTimer = 0.0F;
				return true;
			default:
				break;
			}
		}

		int key = SDLInput.getKey(event); // The computers know the old key codes
		if (key >= 0 && this.terminateTimer < 0.0F && this.rebootTimer < 0.0F && this.shutdownTimer < 0.0F) {
			boolean repeat = this.keysDown.get(key);
			this.keysDown.set(key);
			keyDown(key, repeat);
		}

		return true;
	}

	private void paste() {
		String clipboard = mc.keyboardHandler.getClipboard();
		if (clipboard != null) {
			int newLineIndex1 = clipboard.indexOf("\r");
			int newLineIndex2 = clipboard.indexOf("\n");
			if (newLineIndex1 >= 0 && newLineIndex2 >= 0) {
				clipboard = clipboard.substring(0, Math.min(newLineIndex1, newLineIndex2));
			} else if (newLineIndex1 >= 0) {
				clipboard = clipboard.substring(0, newLineIndex1);
			} else if (newLineIndex2 >= 0) {
				clipboard = clipboard.substring(0, newLineIndex2);
			}

			clipboard = StringUtil.filterText(clipboard);
			if (!clipboard.isEmpty()) {
				if (clipboard.length() > 512) {
					clipboard = clipboard.substring(0, 512);
				}

				pasteContent(clipboard);
			}
		}
	}

	private void pasteContent(String clipboard) {
		CompoundTag tag = new CompoundTag();
		tag.putString("action", "paste");
		tag.putString("v", clipboard);
		Network.sendToContainer(tag);
	}

	private void keyDown(int key, boolean repeat) {
		CompoundTag tag = new CompoundTag();
		tag.putString("action", "keyDown");
		tag.putInt("key", key);
		tag.putBoolean("r", repeat);
		Network.sendToContainer(tag);
	}

	private void keyUp(int key) {
		CompoundTag tag = new CompoundTag();
		tag.putString("action", "keyUp");
		tag.putInt("key", key);
		Network.sendToContainer(tag);
	}

	private void charType(char ch) {
		CompoundTag tag = new CompoundTag();
		tag.putString("action", "char");
		tag.putShort("char", (short) ch);
		Network.sendToContainer(tag);
	}

	private void queueEvent(String string) {
		CompoundTag tag = new CompoundTag();
		tag.putString("action", "event");
		tag.putString("name", string);
		Network.sendToContainer(tag);
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		int key = SDLInput.getKey(event);
		if (key >= 0 && this.keysDown.get(key)) {
			this.keysDown.set(key, false);
			keyUp(key);
		}

		switch (event.shortcutKey()) {
		case SDLKeycode.SDLK_R -> this.rebootTimer = -1.0F;
		case SDLKeycode.SDLK_S -> this.shutdownTimer = -1.0F;
		case SDLKeycode.SDLK_T -> this.terminateTimer = -1.0F;
		case SDLKeycode.SDLK_LCTRL, SDLKeycode.SDLK_RCTRL -> this.terminateTimer = this.rebootTimer = this.shutdownTimer = -1.0F;
		default -> {}
		}

		return true;
	}

	private void setMouseLocked(boolean locked) {
		if (mouseLocked == locked)return;
		mouseLocked = locked;
		if (monHandler != null) {
			monHandler.onOffScreen();
			monHandler = null;
		}
		screen.setMouseLocked(locked);
		readMouse();
		moveX = moveY = 0; // Only what comes from now on
		CompoundTag tag = new CompoundTag();
		tag.putString("action", "mouseLock");
		tag.putBoolean("v", locked);
		Network.sendToContainer(tag);
	}

	/** Adds the movement since the last call, the position in the game stops at the edges of the window. */
	private void readMouse() {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			FloatBuffer x = stack.mallocFloat(1), y = stack.mallocFloat(1);
			SDLMouse.SDL_GetRelativeMouseState(x, y);
			moveX += x.get(0);
			moveY += y.get(0);
		}
	}

	private void sendMouseMove() {
		readMouse();
		int x = Math.round(moveX);
		int y = Math.round(moveY);
		if (x == 0 && y == 0)return;
		moveX -= x;
		moveY -= y;
		CompoundTag tag = new CompoundTag();
		tag.putString("action", "mouseMove");
		tag.putInt("x", x);
		tag.putInt("y", y);
		Network.sendToContainer(tag);
	}

	private void sendMouse(String action, int value) {
		CompoundTag tag = new CompoundTag();
		tag.putString("action", action);
		tag.putInt("v", value);
		Network.sendToContainer(tag);
	}

	public void update() {
		if (mouseLocked)sendMouseMove();

		if (this.terminateTimer >= 0.0F && this.terminateTimer < 0.5F && (this.terminateTimer += 0.05F) > 0.5F) {
			queueEvent("terminate");
		}

		if (this.shutdownTimer >= 0.0F && this.shutdownTimer < 0.5F && (this.shutdownTimer += 0.05F) > 0.5F) {
			queueEvent("shutdown");
		}

		if (this.rebootTimer >= 0.0F && this.rebootTimer < 0.5F && (this.rebootTimer += 0.05F) > 0.5F) {
			queueEvent("reboot");
		}

	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
		if (mouseLocked)return;
		BlockHitResult lookingAt = (BlockHitResult) mc.player.pick(32, 0f, true);
		BlockState state = mc.level.getBlockState(lookingAt.getBlockPos());
		MonitorHandler mh = monHandler;
		if (mc.level.getBlockEntity(lookingAt.getBlockPos()) instanceof MonitorBlockEntity be) {
			if (monHandler instanceof MonHandler h)h.setLookingAt(lookingAt, be);
			else mh = new MonHandler(lookingAt, be);
		} else if(state.getBlock() instanceof MonitorBlock) {
			if (monHandler instanceof CCMonitor h)h.setLookingAt(lookingAt);
			else mh = new CCMonitor(lookingAt);
		} else {
			mh = null;
		}
		if (mh != monHandler) {
			if(monHandler != null)monHandler.onOffScreen();
			monHandler = mh;
		}
	}

	/** 1: left, 2: right, 3: middle, then the others */
	private static int getButton(MouseButtonEvent event) {
		int button = SDLInput.getButton(event);
		return button > 0 ? button : event.button();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int button = getButton(event);
		if (mouseLocked)sendMouse("mouseClick", button);
		else if (monHandler != null)monHandler.mouseClick(button);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		int button = getButton(event);
		if (mouseLocked)sendMouse("mouseUp", button);
		else if (monHandler != null)monHandler.mouseRelease(button);
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double dx, double delta) {
		if (delta != 0.0D) {
			if (mouseLocked)
				sendMouse("mouseScroll", delta < 0.0D ? 1 : -1);
			else if (monHandler != null)
				monHandler.mouseScroll(delta < 0.0D ? 1 : -1);
			return true;
		} else {
			return false;
		}
	}

	@Override
	public void setFocused(boolean focused) {
		if (focused)mc.onTextInputFocusChange(this, true);
	}

	public boolean isMouseLocked() {
		return mouseLocked;
	}

	public void release() {
		for (int key = 0; key < this.keysDown.size(); ++key) {
			if (this.keysDown.get(key)) {
				keyUp(key);
			}
		}

		this.keysDown.clear();
		if (this.monHandler != null) {
			this.monHandler.onOffScreen();
			this.monHandler = null;
		}

		if (this.mouseLocked) {
			this.mouseLocked = false;
			CompoundTag tag = new CompoundTag();
			tag.putString("action", "mouseLock");
			tag.putBoolean("v", false);
			Network.sendToContainer(tag);
		}
		this.shutdownTimer = this.terminateTimer = this.rebootTimer = -1.0F;
	}

	@Override
	public boolean isMouseOver(double p_93672_, double p_93673_) {
		return true;
	}

	public Component getInfo() {
		Component lock = Component.translatable(mouseLocked ? "label.legion_peripherals.keyboard.mouse_unlock" : "label.legion_peripherals.keyboard.mouse_lock", Keys.MOUSE_LOCK.getTranslatedKeyMessage());
		return monHandler != null ? monHandler.infoComponent().copy().append("\n").append(lock) : lock;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput p_259858_) {}
}
