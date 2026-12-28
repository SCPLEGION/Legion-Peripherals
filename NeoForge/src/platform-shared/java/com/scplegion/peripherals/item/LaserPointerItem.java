package com.scplegion.peripherals.item;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.scplegion.peripherals.block.entity.MonitorBlockEntity;

import dan200.computercraft.shared.peripheral.monitor.MonitorBlock;

public class LaserPointerItem extends Item {
	private static final DustParticleOptions DOT = new DustParticleOptions(0xFF0000, 0.4F);

	public LaserPointerItem(Properties properties) {
		super(properties.stacksTo(1));
	}

	private static void showDot(ServerLevel world, BlockHitResult hit) {
		Vec3 pos = hit.getLocation().add(hit.getDirection().getUnitVec3().scale(0.03));
		// The first flag is the long distance one, the laser reaches further than the normal particle range
		world.sendParticles(DOT, true, false, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
	}

	@Override
	public InteractionResult use(Level world, Player player, InteractionHand hand) {
		if (!world.isClientSide()) {
			BlockHitResult lookingAt = (BlockHitResult) player.pick(32, 0f, true);
			BlockState state = world.getBlockState(lookingAt.getBlockPos());
			if (state.getBlock() instanceof MonitorBlock || world.getBlockEntity(lookingAt.getBlockPos()) instanceof MonitorBlockEntity) {
				state.useWithoutItem(world, player, lookingAt);
			}
			if (lookingAt.getType() != HitResult.Type.MISS)showDot((ServerLevel) world, lookingAt);
		}
		return InteractionResult.CONSUME;
	}
}
