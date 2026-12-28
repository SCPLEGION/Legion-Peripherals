package com.scplegion.peripherals.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

import com.scplegion.peripherals.Content;

public class GPUBlock extends Block implements EntityBlock {

	public GPUBlock(Properties properties) {
		super(properties.mapColor(MapColor.SNOW).sound(BlockSoundSets.METAL).strength(5));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos p_153215_, BlockState p_153216_) {
		return Content.gpuBE.get().create(p_153215_, p_153216_);
	}
}
