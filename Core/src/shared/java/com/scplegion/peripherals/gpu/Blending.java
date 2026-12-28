package com.scplegion.peripherals.gpu;

public class Blending {
	private Blending() {}

	/** Draws an ARGB color over another one. */
	public static int over(int src, int dst) {
		int sa = src >>> 24;
		if (sa == 0xFF) return src;
		if (sa == 0) return dst;
		int da = (dst >>> 24) * (0xFF - sa) / 0xFF;
		int a = sa + da;
		return a << 24 | mix(src >> 16, sa, dst >> 16, da, a) << 16 | mix(src >> 8, sa, dst >> 8, da, a) << 8
				| mix(src, sa, dst, da, a);
	}

	private static int mix(int s, int sa, int d, int da, int a) {
		return ((s & 0xFF) * sa + (d & 0xFF) * da + a / 2) / a;
	}
}
