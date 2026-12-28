package com.scplegion.peripherals.platform;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import com.scplegion.peripherals.api.ITMPeripheral;
import com.scplegion.peripherals.cc.CCPeripheral;

import dan200.computercraft.api.peripheral.IPeripheral;

public abstract class AbstractPeripheralBlockEntity extends BlockEntity {
	private IPeripheral peripheral;

	public AbstractPeripheralBlockEntity(BlockEntityType<?> p_155228_, BlockPos p_155229_, BlockState p_155230_) {
		super(p_155228_, p_155229_, p_155230_);
	}

	public abstract ITMPeripheral getPeripheral();

	public IPeripheral getCCPeripheral() {
		if (peripheral == null)peripheral = CCPeripheral.map(getPeripheral(), level, worldPosition);
		return peripheral;
	}
}
