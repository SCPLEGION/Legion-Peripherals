package com.scplegion.peripherals.block;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.redstone.Orientation;

import com.scplegion.peripherals.Content;
import com.scplegion.peripherals.block.entity.RedstonePortBlockEntity;
import com.scplegion.peripherals.util.TickerUtil;

import dan200.computercraft.shared.common.IBundledRedstoneBlock;

public class RedstonePortBlock extends Block implements EntityBlock, IBundledRedstoneBlock {

	public RedstonePortBlock(Properties properties) {
		super(properties.mapColor(MapColor.COLOR_RED).sound(BlockSoundSets.METAL).strength(5).isRedstoneConductor((a, b, c) -> false));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos p_153215_, BlockState p_153216_) {
		return Content.redstonePortBE.get().create(p_153215_, p_153216_);
	}

	@Override
	protected void neighborChanged(BlockState state, Level world, BlockPos pos, Block neighbourBlock, @Nullable Orientation orientation, boolean isMoving) {
		if (world.getBlockEntity(pos) instanceof RedstonePortBlockEntity te) te.neighborChanged();
	}

	@Override
	protected boolean shouldRedstoneWireConnectTo(BlockState state, BlockGetter level, BlockPos pos, @Nullable Direction direction) {
		return true;
	}

	@Override
	public boolean isSignalSource(BlockState state) {
		return true;
	}

	@Override
	public int getDirectSignal(BlockState state, BlockGetter world, BlockPos pos, Direction incomingSide) {
		var entity = world.getBlockEntity(pos);
		if (!(entity instanceof RedstonePortBlockEntity te)) return 0;
		return te.getExternalRedstoneOutput(incomingSide.getOpposite());
	}

	@Override
	public int getSignal(BlockState state, BlockGetter world, BlockPos pos, Direction incomingSide) {
		return getDirectSignal(state, world, pos, incomingSide);
	}

	@Override
	public int getBundledRedstoneOutput(Level world, BlockPos pos, Direction side) {
		var entity = world.getBlockEntity(pos);
		if (!(entity instanceof RedstonePortBlockEntity te)) return 0;
		return te.getExternalBundledRedstoneOutput(side);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level world, BlockState state,
			BlockEntityType<T> type) {
		return TickerUtil.createTicker(world, false, true);
	}
}
