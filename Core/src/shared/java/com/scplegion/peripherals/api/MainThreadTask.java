package com.scplegion.peripherals.api;

import java.util.function.Supplier;

/**
 * Return this from a Lua method to run something on the server thread. The program waits until it is done and gets the
 * result of the task.
 */
public record MainThreadTask(Supplier<Object[]> task) {
}
