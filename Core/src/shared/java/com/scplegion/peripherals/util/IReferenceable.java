package com.scplegion.peripherals.util;

import com.scplegion.peripherals.api.LuaMethod;

public interface IReferenceable {

	@LuaMethod
	public Object ref();
}
