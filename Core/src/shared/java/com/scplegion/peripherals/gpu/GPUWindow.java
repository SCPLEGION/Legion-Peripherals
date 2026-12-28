package com.scplegion.peripherals.gpu;

import com.scplegion.peripherals.api.LuaMethod;

public class GPUWindow extends BaseGPU {
	private final WindowGPUContext window;
	private final BaseGPU parent;

	public GPUWindow(WindowGPUContext window, BaseGPU parent) {
		super(window);
		this.window = window;
		this.parent = parent;
	}

	@Override
	@LuaMethod
	public Object getParentWindow() {
		return parent;
	}

	@LuaMethod
	public void free() {
		window.free();
	}
}
