package com.scplegion.peripherals.gametest;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;

import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;

import com.mojang.serialization.MapCodec;

/** Finds the methods with a Test annotation. */
public class TestList {
	private static final int MAX_TICKS = 1500;

	public record Entry(Identifier id, GameTestInstance test) {}

	/** Tests in the same environment run at the same time. */
	public static List<Entry> create(BiFunction<Identifier, TestEnvironmentDefinition<?>, Holder<TestEnvironmentDefinition<?>>> registerEnvironment) {
		Holder<TestEnvironmentDefinition<?>> shared = registerEnvironment.apply(id("shared"), new Environment(false));
		List<Entry> tests = new ArrayList<>();
		for (Method m : PeripheralTests.class.getDeclaredMethods()) {
			Test a = m.getAnnotation(Test.class);
			if (a == null)continue;
			Identifier id = id(m.getName().toLowerCase(Locale.ROOT));
			var env = a.changesConfig() ? registerEnvironment.apply(id, new Environment(true)) : shared;
			tests.add(new Entry(id, new MethodTest(m, new TestData<>(env, id("empty"), MAX_TICKS, 0, true))));
		}
		return tests;
	}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath("legion_peripherals", name);
	}

	private record Environment(boolean restoreConfig) implements TestEnvironmentDefinition<Unit> {

		@Override
		public Unit setup(ServerLevel level) {
			return Unit.INSTANCE;
		}

		@Override
		public void teardown(ServerLevel level, Unit saved) {
			if (restoreConfig)PeripheralTests.restoreConfig();
		}

		@Override
		public MapCodec<Environment> codec() {
			return MapCodec.unit(this);
		}
	}

	private static class MethodTest extends GameTestInstance {
		private final Method method;

		private MethodTest(Method method, TestData<Holder<TestEnvironmentDefinition<?>>> info) {
			super(info);
			this.method = method;
		}

		@Override
		public void run(GameTestHelper helper) {
			try {
				method.invoke(null, helper);
			} catch (InvocationTargetException e) {
				if (e.getCause() instanceof RuntimeException r)throw r;
				throw new RuntimeException(e.getCause());
			} catch (IllegalAccessException e) {
				throw new RuntimeException(e);
			}
		}

		@Override
		public MapCodec<MethodTest> codec() {
			return MapCodec.unit(this);
		}

		@Override
		protected MutableComponent typeDescription() {
			return Component.literal(method.getName());
		}
	}
}
