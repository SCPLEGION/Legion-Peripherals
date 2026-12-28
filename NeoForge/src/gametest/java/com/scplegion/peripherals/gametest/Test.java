package com.scplegion.peripherals.gametest;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** An in-game test, a static method with a GameTestHelper as the only parameter. */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
@interface Test {
	/** The test runs alone and the config is restored after it. */
	boolean changesConfig() default false;
}
