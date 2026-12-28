package com.scplegion.peripherals.platform;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.BlockEntitySupplier;

import com.scplegion.peripherals.PeripheralsMod;

public class GameObject<T> {
	private final Identifier id;
	private final Supplier<? extends T> sup;
	private T value;

	private GameObject(Identifier id,Supplier<? extends T> sup) {
		this.id = id;
		this.sup = sup;
	}

	public T get() {
		return value;
	}

	protected T make() {
		value = sup.get();
		return value;
	}

	public static class GameRegistry<T> {
		protected final Registry<T> registry;
		protected List<GameObject<? extends T>> toRegister = new ArrayList<>();

		public GameRegistry(Registry<T> registry) {
			this.registry = registry;
		}

		public <I extends T> GameObject<I> register(final String name, final Supplier<? extends I> sup) {
			GameObject<I> obj = new GameObject<>(Identifier.fromNamespaceAndPath(PeripheralsMod.ID, name), sup);
			toRegister.add(obj);
			return obj;
		}

		public void runRegistration() {
			for (GameObject<? extends T> gameObject : toRegister) {
				Registry.register(registry, gameObject.getId(), gameObject.make());
				registry.addAlias(Identifier.fromNamespaceAndPath(PeripheralsMod.OLD_ID, gameObject.getId().getPath()), gameObject.getId());
			}
		}
	}

	public Identifier getId() {
		return id;
	}

	public static class GameRegistryBE extends GameRegistry<BlockEntityType<?>> {

		public GameRegistryBE(Registry<BlockEntityType<?>> registry) {
			super(registry);
		}

		@SuppressWarnings("unchecked")
		public <BE extends BlockEntity, I extends BlockEntityType<BE>> GameObjectBlockEntity<BE> registerBE(String name, BlockEntitySupplier<BE> sup, GameObject<? extends Block>... blocks) {
			GameObjectBlockEntity<BE> e = new GameObjectBlockEntity<>(name, new ArrayList<>(Arrays.asList(blocks)), sup);
			toRegister.add(e);
			return e;
		}
	}

	public static class GameObjectBlockEntity<T extends BlockEntity> extends GameObject<BlockEntityType<T>> {
		private List<GameObject<? extends Block>> blocks;

		public GameObjectBlockEntity(String name, List<GameObject<? extends Block>> blocks, BlockEntitySupplier<T> factory) {
			super(Identifier.fromNamespaceAndPath(PeripheralsMod.ID, name), () -> new BlockEntityType<>(factory, blocks.stream().map(GameObject::get).collect(Collectors.toUnmodifiableSet())));
			this.blocks = blocks;
		}

		@SuppressWarnings("unchecked")
		public void addBlocks(GameObject<? extends Block>... blocks) {
			this.blocks.addAll(Arrays.asList(blocks));
		}
	}
}
