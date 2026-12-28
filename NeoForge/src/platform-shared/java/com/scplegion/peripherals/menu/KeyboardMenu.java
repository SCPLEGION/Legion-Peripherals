package com.scplegion.peripherals.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import com.scplegion.peripherals.Content;
import com.scplegion.peripherals.block.entity.KeyboardBlockEntity;
import com.scplegion.peripherals.block.entity.MonitorBlockEntity;
import com.scplegion.peripherals.util.IDataReceiver;

import dan200.computercraft.shared.container.InvisibleSlot;
import dan200.computercraft.shared.peripheral.monitor.MonitorBlock;

public class KeyboardMenu extends AbstractContainerMenu implements IDataReceiver {
	private KeyboardBlockEntity te;
	private Inventory inv;
	private int randomId;

	public KeyboardMenu(int id, Inventory inv) {
		super(Content.keyboardMenu.get(), id);
		this.inv = inv;
		addSlots(inv);
	}

	public KeyboardMenu(int id, Inventory inv, KeyboardBlockEntity te) {
		this(id, inv);
		this.te = te;
		randomId = (int) (Math.random() * Integer.MAX_VALUE);
		te.onKeyboardOpen(randomId);
	}

	private void addSlots(Inventory player) {
		for (int i = 0; i < 9; ++i) {
			this.addSlot(new InvisibleSlot(player, i, Slot.Section.HOTBAR));
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slot) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		return te == null ? true : te.menuStillValid(player);
	}

	@Override
	public void removed(Player p_38940_) {
		super.removed(p_38940_);
		if (te != null)
			te.onKeyboardClosed(randomId);
	}

	@Override
	public void receive(CompoundTag tag) {
		switch (tag.getStringOr("action", "")) {
		case "paste":
		{
			String text = tag.getStringOr("v", "");
			queueEvent("paste", text);
		}
		break;

		case "keyDown":
		{
			int key = tag.getIntOr("key", 0);
			boolean rep = tag.getBooleanOr("r", false);
			queueEvent("key", key, rep);
		}
		break;

		case "keyUp":
		{
			int key = tag.getIntOr("key", 0);
			queueEvent("key_up", key);
		}
		break;

		case "char":
		{
			short sh = tag.getShortOr("char", (short) 0);
			queueEvent("char", Character.toString(sh));
		}
		break;

		case "event":
			queueEvent(tag.getStringOr("name", ""));
			break;

		case "mouseLock":
			te.queueKeyboardEvent("mouse_lock", new Object[] {tag.getBooleanOr("v", false)});
			break;

		case "mouseMove":
			te.queueKeyboardEvent("mouse_move", new Object[] {tag.getIntOr("x", 0), tag.getIntOr("y", 0)});
			break;

		case "mouseClick":
			te.queueKeyboardEvent("mouse_click", new Object[] {tag.getIntOr("v", 0)});
			break;

		case "mouseUp":
			te.queueKeyboardEvent("mouse_up", new Object[] {tag.getIntOr("v", 0)});
			break;

		case "mouseScroll":
			te.queueKeyboardEvent("mouse_scroll", new Object[] {tag.getIntOr("v", 0)});
			break;

		case "clickCC":
		{
			int wx = tag.getIntOr("wx", 0);
			int wy = tag.getIntOr("wy", 0);
			int wz = tag.getIntOr("wz", 0);
			double x = tag.getDoubleOr("x", 0);
			double y = tag.getDoubleOr("y", 0);
			double z = tag.getDoubleOr("z", 0);
			byte d = tag.getByteOr("d", (byte) 0);
			Direction dir = Direction.values()[Math.abs(d) % 6];
			BlockPos pos = new BlockPos(wx, wy, wz);
			BlockHitResult hit = new BlockHitResult(new Vec3(x, y, z), dir, pos, false);
			if (te.getLevel().isLoaded(pos) && te.getBlockPos().distSqr(pos) < 64 * 64) {
				BlockState b = te.getLevel().getBlockState(pos);
				if (b.getBlock() instanceof MonitorBlock) {
					b.useWithoutItem(te.getLevel(), inv.player, hit);
				}
			}
		}
		break;

		case "monEvent":
		{
			String ev = tag.getStringOr("event", "");
			int wx = tag.getIntOr("wx", 0);
			int wy = tag.getIntOr("wy", 0);
			int wz = tag.getIntOr("wz", 0);
			int x = tag.getIntOr("x", 0);
			int y = tag.getIntOr("y", 0);
			BlockPos pos = new BlockPos(wx, wy, wz);
			Integer param = tag.contains("param") ? tag.getIntOr("param", 0) : null;
			if (te.getLevel().isLoaded(pos) && te.getBlockPos().distSqr(pos) < 64 * 64 && te.getLevel().getBlockEntity(pos) instanceof MonitorBlockEntity be) {
				be.event(ev, x, y, param);
			}
		}
		break;

		default:
			break;
		}
	}

	private void queueEvent(String event, Object... args) {
		te.queueEvent(event, args);
	}
}
