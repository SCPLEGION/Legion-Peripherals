package com.scplegion.peripherals.jade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import com.scplegion.peripherals.block.entity.WatchDogTimerBlockEntity;
import com.scplegion.peripherals.util.InfoUtil;

import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public enum WatchDogTimerProvider implements IServerDataProvider<BlockAccessor> {
	INSTANCE;

	@Override
	public Identifier getUid() {
		return JadePlugin.WATCH_DOG_TIMER;
	}

	@Override
	public void appendServerData(CompoundTag data, BlockAccessor accessor) {
		WatchDogTimerBlockEntity be = (WatchDogTimerBlockEntity) accessor.getBlockEntity();
		data.putBoolean("en", be.isEnabled());
		data.putInt("limit", be.getTimeLimit());
		data.putInt("timer", be.getTimer());
	}

	/** The part that draws the tooltip, only used on the client */
	public enum Tooltip implements IBlockComponentProvider {
		INSTANCE;

		@Override
		public Identifier getUid() {
			return JadePlugin.WATCH_DOG_TIMER;
		}

		@Override
		public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
			boolean en = accessor.getServerData().getBooleanOr("en", false);
			int limit = accessor.getServerData().getIntOr("limit", 0);
			int timer = accessor.getServerData().getIntOr("timer", 0);
			tooltip.add(en ? Component.translatable("label.legion_peripherals.wdt.enabled") : Component.translatable("label.legion_peripherals.wdt.disabled"));

			tooltip.add(Component.translatable("label.legion_peripherals.wdt.timeLimit", InfoUtil.ticksToElapsedTime(limit)));
			tooltip.add(Component.translatable("label.legion_peripherals.wdt.timer", InfoUtil.ticksToElapsedTime(timer)));
		}
	}
}
