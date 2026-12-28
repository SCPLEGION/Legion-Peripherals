package com.scplegion.peripherals.item;

import org.joml.Vector3f;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.scplegion.peripherals.block.entity.MonitorBlockEntity;

import dan200.computercraft.shared.peripheral.monitor.MonitorBlock;

public class LaserPointerItem extends Item {
	private static final DustParticleOptions DOT = new DustParticleOptions(new Vector3f(1, 0, 0), 0.4F);

	public LaserPointerItem() {
		super(new Item.Properties().stacksTo(1));
	}

	private static void showDot(ServerLevel world, BlockHitResult hit) {
		Vec3 pos = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.03));
		for (ServerPlayer pl : world.players()) {
			// The long distance flag is needed, the laser reaches further than the normal particle range
			world.sendParticles(pl, DOT, true, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
		}
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level world, Player player, InteractionHand hand) {
		if (!world.isClientSide) {
			BlockHitResult lookingAt = (BlockHitResult) player.pick(32, 0f, true);
			BlockState state = world.getBlockState(lookingAt.getBlockPos());
			if (state.getBlock() instanceof MonitorBlock || world.getBlockEntity(lookingAt.getBlockPos()) instanceof MonitorBlockEntity) {
				state.useWithoutItem(world, player, lookingAt);
			}
			if (lookingAt.getType() != HitResult.Type.MISS)showDot((ServerLevel) world, lookingAt);
		}
		return InteractionResultHolder.consume(player.getItemInHand(hand));
	}
}
