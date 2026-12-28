package com.scplegion.peripherals.api;

import com.scplegion.peripherals.util.IReferenceable;
import com.scplegion.peripherals.util.ReferenceManager;

public class ReferenceableLuaObject extends TMLuaObject implements IReferenceable {
	private final String ref;

	public ReferenceableLuaObject(ReferenceManager mngr) {
		ref = mngr.createReference(this);
	}

	@LuaMethod
	@Override
	public Object ref() {
		return ref;
	}
}