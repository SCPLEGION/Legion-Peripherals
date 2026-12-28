package com.scplegion.peripherals;

import java.util.function.BiFunction;
import java.util.function.Function;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.MenuType.MenuSupplier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType.BlockEntitySupplier;

import com.mojang.serialization.Codec;

import com.scplegion.peripherals.block.CameraBlock;
import com.scplegion.peripherals.block.GPUBlock;
import com.scplegion.peripherals.block.KeyboardBlock;
import com.scplegion.peripherals.block.KeyboardDongleBlock;
import com.scplegion.peripherals.block.MonitorBlock;
import com.scplegion.peripherals.block.RedstonePortBlock;
import com.scplegion.peripherals.block.WatchDogTimerBlock;
import com.scplegion.peripherals.block.entity.CameraBlockEntity;
import com.scplegion.peripherals.block.entity.GPUBlockEntity;
import com.scplegion.peripherals.block.entity.KeyboardBlockEntity;
import com.scplegion.peripherals.block.entity.MonitorBlockEntity;
import com.scplegion.peripherals.block.entity.RedstonePortBlockEntity;
import com.scplegion.peripherals.block.entity.WatchDogTimerBlockEntity;
import com.scplegion.peripherals.item.InfoBlockItem;
import com.scplegion.peripherals.item.LaserPointerItem;
import com.scplegion.peripherals.item.PortableKeyboardItem;
import com.scplegion.peripherals.menu.KeyboardMenu;
import com.scplegion.peripherals.platform.GameObject;
import com.scplegion.peripherals.platform.GameObject.GameObjectBlockEntity;
import com.scplegion.peripherals.platform.Platform;

public class Content {
	public static final GameObject<GPUBlock> gpu = blockWithInfo("gpu", GPUBlock::new);
	public static final GameObject<MonitorBlock> monitor = blockWithInfo("monitor", MonitorBlock::new);
	public static final GameObject<WatchDogTimerBlock> wdt = blockWithInfo("wdt", WatchDogTimerBlock::new);
	public static final GameObject<RedstonePortBlock> redstonePort = blockWithInfo("redstone_port", RedstonePortBlock::new);
	public static final GameObject<KeyboardBlock> keyboard = blockWithItem("keyboard", KeyboardBlock::new);
	public static final GameObject<KeyboardDongleBlock> keyboard_dongle = blockWithItem("keyboard_dongle", KeyboardDongleBlock::new);
	public static final GameObject<CameraBlock> camera = blockWithInfo("camera", CameraBlock::new);

	public static final GameObject<Item> gpuChip = item("gpu_chip", Item::new);
	public static final GameObject<Item> gpuChipRaw = item("gpu_chip_raw", Item::new);
	public static final GameObject<LaserPointerItem> laserPointer = item("laser_pointer", LaserPointerItem::new);
	public static final GameObject<PortableKeyboardItem> portableKeyboard = item("portable_keyboard", PortableKeyboardItem::new);

	public static final GameObjectBlockEntity<GPUBlockEntity> gpuBE = blockEntity("gpu", GPUBlockEntity::new, gpu);
	public static final GameObjectBlockEntity<MonitorBlockEntity> monitorBE = blockEntity("monitor", MonitorBlockEntity::new, monitor);
	public static final GameObjectBlockEntity<WatchDogTimerBlockEntity> wdtBE = blockEntity("wdt", WatchDogTimerBlockEntity::new, wdt);
	public static final GameObjectBlockEntity<RedstonePortBlockEntity> redstonePortBE = blockEntity("redstone_port", RedstonePortBlockEntity::new, redstonePort);
	public static final GameObjectBlockEntity<KeyboardBlockEntity> keyboardBE = blockEntity("keyboard", KeyboardBlockEntity::new, keyboard, keyboard_dongle);
	public static final GameObjectBlockEntity<CameraBlockEntity> cameraBE = blockEntity("camera", CameraBlockEntity::new, camera);

	public static final GameObject<MenuType<KeyboardMenu>> keyboardMenu = menu("keyboard", KeyboardMenu::new);

	public static final GameObject<DataComponentType<BlockPos>> boundPosComponent = Platform.DATA_COMPONENT_TYPES.register("bound_pos", () -> DataComponentType.<BlockPos>builder().persistent(BlockPos.CODEC).build());
	public static final GameObject<DataComponentType<Boolean>> inUseComponent = Platform.DATA_COMPONENT_TYPES.register("in_use", () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).build());

	private static <B extends Block> GameObject<B> blockWithItem(String name, Function<Block.Properties, B> create) {
		return blockWithItem(name, create, BlockItem::new);
	}

	private static <B extends Block> GameObject<B> blockWithInfo(String name, Function<Block.Properties, B> create) {
		return blockWithItem(name, create, (b, properties) -> new InfoBlockItem(b, properties, name));
	}

	private static <B extends Block, I extends Item> GameObject<B> blockWithItem(String name, Function<Block.Properties, B> create, BiFunction<Block, Item.Properties, I> createItem) {
		GameObject<B> re = Platform.BLOCKS.register(name, () -> create.apply(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id(name)))));
		item(name, properties -> createItem.apply(re.get(), properties.useBlockDescriptionPrefix()));
		return re;
	}

	private static <I extends Item> GameObject<I> item(String name, Function<Item.Properties, I> create) {
		return Platform.ITEMS.register(name, () -> Platform.addItemToTab(create.apply(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(name))))));
	}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath(PeripheralsMod.ID, name);
	}

	@SuppressWarnings("unchecked")
	@SafeVarargs
	private static <BE extends BlockEntity> GameObjectBlockEntity<BE> blockEntity(String name, BlockEntitySupplier<? extends BE> create, GameObject<? extends Block>... blocks) {
		return (GameObjectBlockEntity<BE>) Platform.BLOCK_ENTITY.registerBE(name, create, blocks);
	}

	private static <M extends AbstractContainerMenu> GameObject<MenuType<M>> menu(String name, MenuSupplier<M> create) {
		return Platform.MENU_TYPE.register(name, () -> new MenuType<>(create, FeatureFlags.VANILLA_SET));
	}

	public static void init() {
	}
}
