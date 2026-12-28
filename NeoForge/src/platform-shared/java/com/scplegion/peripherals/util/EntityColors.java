package com.scplegion.peripherals.util;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.MapColor;

/** The game has no list of entity colors that the server can use, these are the main colors of the spawn eggs. */
public class EntityColors {
	private static final int DEFAULT = 0xB0A080;
	private static final Map<String, Integer> COLORS = new HashMap<>();
	static {
		String colors = """
			allay=00daff armadillo=ad716d axolotl=fbc1e3 bat=4c3e30
			bee=edc343 blaze=f6b201 bogged=8a9c72 breeze=af94df
			camel=fcc369 cat=efc88e cave_spider=0c424e chicken=a1a1a1
			cod=c1a76a cow=443626 creeper=0da70b dolphin=223b4d
			donkey=534539 drowned=8ff1d7 elder_guardian=ceccba ender_dragon=1c1c1c
			enderman=161616 endermite=161616 evoker=959b9b fox=d5b69f
			frog=d07444 ghast=f9f9f9 glow_squid=095656 goat=a5947c
			guardian=5a8272 hoglin=c66e55 horse=c09e7d husk=797061
			iron_golem=dbcdc2 llama=c09e7d magma_cube=340000 mooshroom=a00f10
			mule=1b0200 ocelot=efde7d panda=e7e7e7 parrot=0da70b
			phantom=43518a pig=f0a5a2 piglin=995f40 piglin_brute=592a10
			pillager=532f36 polar_bear=eeeede pufferfish=f6b201 rabbit=995f40
			ravager=757470 salmon=a00f10 sheep=e7e7e7 shulker=946794
			silverfish=6e6e6e skeleton=c1c1c1 skeleton_horse=68684f slime=51a03e
			sniffer=871e09 snow_golem=d9f2f2 spider=342d27 squid=223b4d
			stray=617677 strider=9c3436 tadpole=6d533d trader_llama=eaa430
			tropical_fish=ef6915 turtle=e7e7e7 vex=7a90a4 villager=563c33
			vindicator=959b9b wandering_trader=456296 warden=0f4649 witch=340000
			wither=141414 wither_skeleton=141414 wolf=d7d3d3 zoglin=c66e55
			zombie=00afaf zombie_horse=315234 zombie_villager=563c33 zombified_piglin=ea9393
			""";
		for (String c : colors.trim().split("\\s+")) {
			int i = c.indexOf('=');
			COLORS.put("minecraft:" + c.substring(0, i), Integer.parseInt(c.substring(i + 1), 16));
		}
	}

	public static int get(Entity e) {
		if (e instanceof Player)return 0x3C6EFF;
		if (e instanceof ItemEntity i) {
			MapColor c = Block.byItem(i.getItem().getItem()).defaultMapColor();
			if (c.col != 0)return c.col;
		}
		Integer c = COLORS.get(EntityType.getKey(e.getType()).toString());
		if (c != null)return c;
		return switch (e.getType().getCategory()) {
		case MONSTER -> 0x606060;
		case WATER_CREATURE, WATER_AMBIENT, UNDERGROUND_WATER_CREATURE, AXOLOTLS -> 0x5090B0;
		default -> DEFAULT;
		};
	}
}
