package com.scplegion.peripherals.item;

import java.util.function.Consumer;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import com.scplegion.peripherals.client.ClientUtil;

/** A block with a description in its tooltip. */
public class InfoBlockItem extends BlockItem {
	private final String info;

	public InfoBlockItem(Block block, Properties properties, String info) {
		super(block, properties);
		this.info = info;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		ClientUtil.tooltip(info, tooltip);
	}
}
