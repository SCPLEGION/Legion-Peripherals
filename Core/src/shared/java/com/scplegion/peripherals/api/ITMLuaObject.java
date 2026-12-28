package com.scplegion.peripherals.api;

public interface ITMLuaObject {
	String[] getMethodNames();
	Object[] call(IComputer computer, String method, Object[] args) throws LuaException;
}