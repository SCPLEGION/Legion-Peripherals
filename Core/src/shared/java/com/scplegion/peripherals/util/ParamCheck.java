package com.scplegion.peripherals.util;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;

import com.scplegion.peripherals.api.LuaException;
import com.scplegion.peripherals.math.MathHelper;

public class ParamCheck {
	public static void isNumber(Object[] a, int arg) throws LuaException {
		if (!(arg < a.length && a[arg] instanceof Double)) {
			throw new LuaException("Bad argument #" + (arg + 1) + ": (expected Number)");
		}
	}

	public static int optionalInt(Object[] a, int arg, int def) throws LuaException {
		if (arg < a.length && a[arg] != null) {
			return getInt(a, arg);
		} else
			return def;
	}

	/**
	 * Colors are unsigned 32 bit ARGB values in Lua, opaque ones do not fit into a signed int.
	 */
	public static int getColor(Object[] a, int arg) throws LuaException {
		isNumber(a, arg);
		return (int) ((Double) a[arg]).longValue();
	}

	public static int optionalColor(Object[] a, int arg, int def) throws LuaException {
		return arg < a.length && a[arg] != null ? getColor(a, arg) : def;
	}

	public static boolean optionalBoolean(Object[] a, int arg, boolean def) throws LuaException {
		return arg < a.length && a[arg] != null ? getBoolean(a, arg) : def;
	}

	public static int getInt(Object[] a, int arg) throws LuaException {
		isNumber(a, arg);
		return MathHelper.floor((Double) a[arg]);
	}

	public static double getDouble(Object[] a, int arg) throws LuaException {
		isNumber(a, arg);
		return (Double) a[arg];
	}

	public static String getString(Object[] a, int arg) throws LuaException {
		if (!(arg < a.length && a[arg] != null)) {
			throw new LuaException("Bad argument #" + (arg + 1) + ": (expected String)");
		}
		return a[arg].toString();
	}

	public static boolean getBoolean(Object[] a, int arg) throws LuaException {
		if (!(arg < a.length && a[arg] instanceof Boolean)) {
			throw new LuaException("Bad argument #" + (arg + 1) + ": (expected Boolean)");
		}
		return (Boolean) a[arg];
	}

	/** Numbers given as separate arguments or as one table. */
	public static IntStream ints(Object[] a, int arg) throws LuaException {
		return numbers(a, arg).mapToInt(MathHelper::floor);
	}

	/** Like ints, but the values are unsigned 32 bit numbers. */
	public static IntStream uints(Object[] a, int arg) throws LuaException {
		return numbers(a, arg).mapToInt(d -> (int) (long) d);
	}

	private static DoubleStream numbers(Object[] a, int arg) throws LuaException {
		if (a.length == arg + 1 && a[arg] instanceof Map<?, ?> table) {
			return IntStream.rangeClosed(1, table.size()).mapToDouble(i -> {
				if (table.get((double) i) instanceof Double d)
					return d;
				else
					throw new LuaException("Bad argument #" + (arg + 1) + ": (expected a list of Numbers, bad value at " + i + ")");
			});
		}
		if (arg >= a.length)return DoubleStream.empty();
		return Arrays.stream(a, arg, a.length).mapToDouble(e -> {
			if (e instanceof Double d)
				return d;
			else
				throw new LuaException("Bad argument #" + (arg + 1) + "-" + a.length + ": (expected Number)");
		});
	}

	public static int toColor(Object[] args, int start) throws LuaException {
		if (args.length == start) {
			throw new LuaException(
					"Too few arguments expected number argb or [number r/a], [number g/r], [number b/g], [number b]");
		} else if (args.length == start + 3) {
			if (args[start] instanceof Double && args[start + 1] instanceof Double
					&& args[start + 2] instanceof Double) {
				int r = MathHelper.floor((double) args[start]) & 0xFF;
				int g = MathHelper.floor((double) args[start + 1]) & 0xFF;
				int b = MathHelper.floor((double) args[start + 2]) & 0xFF;

				return 0xFF000000 | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | ((b & 0xFF) << 0);
			} else {
				throw new LuaException("bad arguments: numbers expected");
			}
		} else if (args.length == start + 4) {
			if (args[start] instanceof Double && args[start + 1] instanceof Double && args[start + 2] instanceof Double
					&& args[start + 3] instanceof Double) {
				int r = MathHelper.floor((double) args[start]) & 0xFF;
				int g = MathHelper.floor((double) args[start + 1]) & 0xFF;
				int b = MathHelper.floor((double) args[start + 2]) & 0xFF;
				int a = MathHelper.floor((double) args[start + 3]) & 0xFF;

				return ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | ((b & 0xFF) << 0);
			} else {
				throw new LuaException("bad arguments: numbers expected");
			}
		} else {
			isNumber(args, start);
			long color = ((Double) args[start]).longValue();
			return (int) color;
		}
	}
}
