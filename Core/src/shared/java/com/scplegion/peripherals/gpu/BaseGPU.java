package com.scplegion.peripherals.gpu;

import com.scplegion.peripherals.api.LuaException;
import com.scplegion.peripherals.api.LuaMethod;
import com.scplegion.peripherals.api.TMLuaObject;
import com.scplegion.peripherals.gpu.font.Font;
import com.scplegion.peripherals.gpu.font.FontManager;
import com.scplegion.peripherals.util.Image;
import com.scplegion.peripherals.util.ParamCheck;

public class BaseGPU extends TMLuaObject {
	/** Longest line and largest radius, a computer can not be stopped while it is drawing */
	private static final int MAX_LENGTH = 1 << 20;

	public Font selectedFont = FontManager.DEF;

	public static interface GPUContext {
		void set(int x, int y, int c);

		int get(int x, int y);

		void sync() throws LuaException;

		VRAM getVRam();

		int getWidth();

		int getHeight();

		default Rect getBounds() {
			return new Rect(getWidth(), getHeight());
		}
	}

	public BaseGPU(GPUContext ctx) {
		this.ctx = ctx;
	}

	public BaseGPU() {
		this.ctx = (GPUContext) this;
	}

	protected GPUContext ctx;

	@LuaMethod
	public boolean fill(Object[] a) throws LuaException {
		int color;
		if (a.length == 0) {
			color = 0x000000;
		} else {
			color = ParamCheck.toColor(a, 0);
		}
		for (int i = 0; i < ctx.getWidth(); i++) {
			for (int j = 0; j < ctx.getHeight(); j++) {
				ctx.set(i, j, color);
			}
		}
		return true;
	}

	@LuaMethod
	public boolean filledRectangle(Object[] a) throws LuaException {
		return rectangle(a, true);
	}

	@LuaMethod
	public boolean rectangle(Object[] a) throws LuaException {
		return rectangle(a, false);
	}

	private boolean rectangle(Object[] a, boolean filled) throws LuaException {
		if (a.length < 4) {
			throw new LuaException("Too few arguments (expected x,y,width,height,[color])");
		}
		int color = a.length < 5 ? 0x000000 : ParamCheck.toColor(a, 4);
		int xStart = ParamCheck.getInt(a, 0) - 1;
		int yStart = ParamCheck.getInt(a, 1) - 1;
		long xEnd = xStart + (long) ParamCheck.getInt(a, 2);
		long yEnd = yStart + (long) ParamCheck.getInt(a, 3);
		if (xStart > ctx.getWidth() || yStart > ctx.getHeight() || (xStart < 0 && xEnd <= 0) || (yStart < 0 && yEnd <= 0))
			throw new LuaException("Out of boundary");
		xStart = Math.max(xStart, 0);
		yStart = Math.max(yStart, 0);
		int xStop = (int) Math.min(xEnd, ctx.getWidth());
		int yStop = (int) Math.min(yEnd, ctx.getHeight());
		for (int x = xStart; x < xStop; x++) {
			for (int y = yStart; y < yStop; y++) {
				if (filled || x == xStart || x == xStop - 1 || y == yStart || y == yStop - 1) ctx.set(x, y, color);
			}
		}
		return true;
	}

	@LuaMethod
	public boolean circle(Object[] a) throws LuaException {
		if (a.length < 3) {
			throw new LuaException("Too few arguments (expected x,y,radius,[color])");
		}
		int color = a.length < 4 ? 0x000000 : ParamCheck.toColor(a, 3);
		int cx = ParamCheck.getInt(a, 0) - 1;
		int cy = ParamCheck.getInt(a, 1) - 1;
		outline(getRadius(a), (x, y) -> plot(cx + x, cy + y, color));
		return true;
	}

	@LuaMethod
	public boolean filledCircle(Object[] a) throws LuaException {
		if (a.length < 3) {
			throw new LuaException("Too few arguments (expected x,y,radius,[color])");
		}
		int color = a.length < 4 ? 0x000000 : ParamCheck.toColor(a, 3);
		int cx = ParamCheck.getInt(a, 0) - 1;
		int cy = ParamCheck.getInt(a, 1) - 1;
		int radius = getRadius(a);
		// The widest outline pixel of each row, so the filled circle covers exactly the same area as the outline
		int[] half = new int[radius + 1];
		outline(radius, (x, y) -> {
			if (y >= 0) half[y] = Math.max(half[y], x);
		});
		for (int y = Math.max(-radius, -cy); y <= radius && cy + y < ctx.getHeight(); y++) {
			int w = half[Math.abs(y)];
			for (int x = Math.max(cx - w, 0); x <= cx + w && x < ctx.getWidth(); x++) {
				ctx.set(x, cy + y, color);
			}
		}
		return true;
	}

	/** Angles are in degrees: 0 points to the right and they increase clockwise. */
	@LuaMethod
	public boolean arc(Object[] a) throws LuaException {
		if (a.length < 5) {
			throw new LuaException("Too few arguments (expected x,y,radius,start angle,end angle,[color])");
		}
		int color = a.length < 6 ? 0x000000 : ParamCheck.toColor(a, 5);
		int cx = ParamCheck.getInt(a, 0) - 1;
		int cy = ParamCheck.getInt(a, 1) - 1;
		double start = ParamCheck.getDouble(a, 3);
		double end = ParamCheck.getDouble(a, 4);
		double length = end - start >= 360 ? 360 : wrapDegrees(end - start);
		outline(getRadius(a), (x, y) -> {
			if (length == 360 || wrapDegrees(Math.toDegrees(Math.atan2(y, x)) - start) <= length)
				plot(cx + x, cy + y, color);
		});
		return true;
	}

	private static double wrapDegrees(double d) {
		d %= 360;
		return d < 0 ? d + 360 : d;
	}

	private static int getRadius(Object[] a) throws LuaException {
		int radius = ParamCheck.getInt(a, 2);
		if (radius < 0) throw new LuaException("Bad argument #3: (radius is less than 0)");
		if (radius > MAX_LENGTH) throw new LuaException("Bad argument #3: (radius is too large)");
		return radius;
	}

	private interface PixelConsumer {
		void accept(int x, int y);
	}

	/** Visits every pixel of a circle around 0,0 without leaving holes. */
	private static void outline(int radius, PixelConsumer out) {
		int x = radius;
		int y = 0;
		int err = 1 - radius;
		while (x >= y) {
			out.accept(x, y);
			out.accept(-x, y);
			out.accept(x, -y);
			out.accept(-x, -y);
			out.accept(y, x);
			out.accept(-y, x);
			out.accept(y, -x);
			out.accept(-y, -x);
			y++;
			if (err < 0) err += 2 * y + 1;
			else {
				x--;
				err += 2 * (y - x) + 1;
			}
		}
	}

	private void plot(int x, int y, int color) {
		if (x >= 0 && y >= 0 && x < ctx.getWidth() && y < ctx.getHeight()) ctx.set(x, y, color);
	}

	@LuaMethod
	public boolean line(Object[] a) throws LuaException {
		int color;
		if (a.length < 4) {
			throw new LuaException("Too few arguments (expected x1,y1,x2,y2,[color])");
		}
		if (a.length < 5) {
			color = 0x000000;
		} else {
			color = ParamCheck.toColor(a, 4);
		}
		int xStart = ParamCheck.getInt(a, 0) - 1;
		int yStart = ParamCheck.getInt(a, 1) - 1;
		int xStop = ParamCheck.getInt(a, 2) - 1;
		int yStop = ParamCheck.getInt(a, 3) - 1;
		try {
			line(xStart, yStart, xStop, yStop, color);
		} catch (ArrayIndexOutOfBoundsException e) {
			throw new LuaException(e.getMessage());
		}
		return true;
	}

	@LuaMethod
	public boolean lineS(Object[] a) throws LuaException {
		int color;
		if (a.length < 4) {
			throw new LuaException("Too few arguments (expected x1,y1,x2,y2,[color])");
		}
		if (a.length < 5) {
			color = 0x000000;
		} else {
			color = ParamCheck.toColor(a, 4);
		}
		int xStart = ParamCheck.getInt(a, 0) - 1;
		int yStart = ParamCheck.getInt(a, 1) - 1;
		int xStop = ParamCheck.getInt(a, 2) - 1;
		int yStop = ParamCheck.getInt(a, 3) - 1;
		try {
			lineF(xStart, yStart, xStop, yStop, color);
		} catch (ArrayIndexOutOfBoundsException e) {
			throw new LuaException(e.getMessage());
		}
		return true;
	}

	public void lineF(int x0, int y0, int x1, int y1, int col) {
		if (x0 < 0 || x1 < 0 || x0 > ctx.getWidth() || x1 > ctx.getWidth())
			throw new ArrayIndexOutOfBoundsException("Out of bounds: x");
		if (y0 < 0 || y1 < 0 || y0 > ctx.getHeight() || y1 > ctx.getHeight())
			throw new ArrayIndexOutOfBoundsException("Out of bounds: y");
		int dx = Math.abs(x1 - x0);
		int dy = Math.abs(y1 - y0);
		int sgnX = x0 < x1 ? 1 : -1;
		int sgnY = y0 < y1 ? 1 : -1;
		int e = 0;
		for (int i = 0; i < dx + dy; i++) {
			ctx.set(x0, y0, col);
			int e1 = e + dy;
			int e2 = e - dx;
			if (Math.abs(e1) < Math.abs(e2)) {
				x0 += sgnX;
				e = e1;
			} else {
				y0 += sgnY;
				e = e2;
			}
		}
	}

	public void line(int x0, int y0, int x1, int y1, int col) {
		if (Math.max(Math.abs((long) x1 - x0), Math.abs((long) y1 - y0)) > MAX_LENGTH)
			throw new LuaException("Line is too long");
		int dx = Math.abs(x1 - x0);
		int sx = x0 < x1 ? 1 : -1;
		int dy = -Math.abs(y1 - y0);
		int sy = y0 < y1 ? 1 : -1;
		int err = dx + dy; /* error value e_xy */
		while (true) { /* loop */
			ctx.set(x0, y0, col);
			if (x0 == x1 && y0 == y1) break;
			int e2 = 2 * err;
			if (e2 >= dy) {
				err += dy; /* e_xy+e_x > 0 */
				x0 += sx;
			}
			if (e2 <= dx) { /* e_xy+e_y < 0 */
				err += dx;
				y0 += sy;
			}
		}
	}

	@LuaMethod
	public Object[] getSize() {
		return new Object[] { this.ctx.getWidth(), this.ctx.getHeight() };
	}

	@LuaMethod
	public boolean drawText(Object[] a) throws LuaException {
		if (a.length < 3) {
			throw new LuaException(
					"Too few arguments, excepted (number x,number y,String text, [number text_color], [number bg_color], [number size], [number padding])");
		}
		int x = ParamCheck.getInt(a, 0) - 1;
		int y = ParamCheck.getInt(a, 1) - 1;
		int c = ParamCheck.optionalColor(a, 3, 0xFFFFFFFF);
		boolean hasBg = hasBackground(a, 4);
		int bg = ParamCheck.optionalColor(a, 4, 0);
		int size = ParamCheck.optionalInt(a, 5, 1);
		int padding = ParamCheck.optionalInt(a, 6, 1);
		char[] chars = ParamCheck.getString(a, 2).toCharArray();
		int l = getTextLength(chars, size, padding);
		if (!hasBg) l -= padding * size; // Nothing is drawn after the last character
		if (x < 0 || (l + x) > ctx.getWidth()) {
			throw new LuaException("Out of boundary x " + x + ":" + (l + x));
		}
		if (y < 0 || (y + selectedFont.fontHeight * size) > ctx.getHeight()) {
			throw new LuaException("Out of boundary y");
		}
		int wx = x;
		for (char d : chars) {
			wx += drawGlyph(selectedFont, d, wx, y, size, padding, c, hasBg, bg);
		}
		return true;
	}

	/** -1 means no background, it is not the same as the opaque white 0xFFFFFFFF. */
	private static boolean hasBackground(Object[] a, int arg) {
		return arg < a.length && a[arg] != null && !(a[arg] instanceof Double d && d == -1);
	}

	private static int charIndex(Font font, char d) {
		int index = font.chars2.indexOf(d);
		return index == -1 ? font.UNKNOWN : index;
	}

	/** @return the distance to the next character */
	private int drawGlyph(Font font, char d, int x, int y, int size, int padding, int c, boolean hasBg, int bg) {
		int index = charIndex(font, d);
		int w = d == ' ' ? 5 : font.widths[index];
		drawGlyph(d == ' ' ? new int[font.chars[index].length] : font.chars[index], w, padding, x, y, size, c, hasBg, bg);
		return (w + padding) * size;
	}

	private void drawGlyph(int[] rows, int w, int padding, int x, int y, int size, int c, boolean hasBg, int bg) {
		for (int j = 0; j < rows.length; j++) {
			for (int k = 0; k < w + padding; k++) {
				if (k < w && (rows[j] & (1 << k)) != 0) {
					fill(x, k, y, j, size, c);
				} else if (hasBg) {
					fill(x, k, y, j, size, bg);
				}
			}
		}
	}

	@LuaMethod
	public Object[] getFont() {
		return new Object[] { selectedFont.name, selectedFont.editable() };
	}

	@LuaMethod
	public boolean setFont(Object[] a) throws LuaException {
		if (a.length > 0) {
			Font f = FontManager.getOrLoadFont(ctx.getVRam().getIntFonts(), ParamCheck.getString(a, 0));
			if (f != null) selectedFont = f;
			return true;
		} else throw new LuaException("Invalid Arguments, excepted (string font_name)");
	}

	@LuaMethod
	public int getTextLength(Object[] a) throws LuaException {
		if (a.length > 0 && a[0] != null) {
			int size = ParamCheck.optionalInt(a, 1, 1);
			int padding = ParamCheck.optionalInt(a, 2, 1);
			return getTextLength(a[0].toString().toCharArray(), size, padding);
		} else throw new LuaException("Invalid Arguments, excepted (string text, [number size], [number padding])");
	}

	@LuaMethod
	public boolean drawTextSmart(Object[] a) throws LuaException {
		if (a.length < 3) {
			throw new LuaException(
					"Too few arguments, excepted (number x,number y,String text, [number text_color], [number bg_color], [boolean force_unicode], [number size], [number padding])");
		}
		int x = ParamCheck.getInt(a, 0) - 1;
		int y = ParamCheck.getInt(a, 1) - 1;
		int c = ParamCheck.optionalColor(a, 3, 0xFFFFFFFF);
		boolean hasBg = hasBackground(a, 4);
		int bg = ParamCheck.optionalColor(a, 4, 0);
		boolean force_unicode = a.length > 5 && a[5] instanceof Boolean ? (Boolean) a[5] : false;
		int sizeIn = ParamCheck.optionalInt(a, 6, 1);
		int padding = ParamCheck.optionalInt(a, 7, 1);
		String s = ParamCheck.getString(a, 2);
		char[] chars = s.toCharArray();
		int l = getTextLength(chars, sizeIn, padding);
		if (x < 0 || (l + x) > ctx.getWidth()) {
			throw new LuaException("Out of boundary x");
		}
		if (y < 0 || (y + selectedFont.fontHeight) > ctx.getHeight()) {
			throw new LuaException("Out of boundary y");
		}
		int wx = x;
		for (char d : chars) {
			boolean ascii = !force_unicode && d < 256;
			Font font = FontManager.getOrLoadFont(ctx.getVRam().getIntFonts(),
					ascii ? "ascii" : String.format("unicode_page_%02x", d / 256));
			wx += drawGlyph(font, d, wx, y, ascii ? sizeIn * 2 : sizeIn, padding, c, hasBg, bg);
		}
		return true;
	}

	@LuaMethod
	public boolean setFontDefaultCharID(Object[] a) throws LuaException {
		if (!selectedFont.editable()) throw new LuaException("Selected font is not modifiable");
		if (a.length > 0) {
			int id = ParamCheck.getInt(a, 0) - 1;
			if (id < 0) throw new LuaException("Bad Argument #1, (too small number (" + id + ") minimum value is 1 )");
			if (id > 255)
				throw new LuaException("Bad Argument #1, (too big number (" + id + ") maximum value is 256 )");
			selectedFont.UNKNOWN = id;
			return true;
		} else {
			throw new LuaException("Invalid Arguments, excepted (number id)");
		}
	}

	@LuaMethod
	public int getFontDefaultCharID() {
		return selectedFont.UNKNOWN;
	}

	@LuaMethod
	public int addNewChar(Object[] a) throws LuaException {
		if (!selectedFont.editable()) throw new LuaException("Selected font is not modifiable");
		if (a.length > 17) {
			String c = ParamCheck.getString(a, 0);
			if (c.length() != 1) throw new LuaException("Bad Argument #1 a sigle character expected");
			int[] d = ParamCheck.ints(a, 1).toArray();
			if (d.length != 17)
				throw new LuaException("Invalid arguments, expected (string char, number width, 16 x number char_data)");
			return selectedFont.addChar(c, d);
		} else throw new LuaException("Invalid arguments, expected (string char, number width, 16 x number char_data)");
	}

	@LuaMethod
	public boolean delChar(Object[] a) throws LuaException {
		if (!selectedFont.editable()) throw new LuaException("Selected font is not modifiable");
		if (a.length > 0 && a[0] != null) {
			String c = ParamCheck.getString(a, 0);
			if (c.length() != 1) throw new LuaException("Bad Argument #1 a sigle character expected");
			selectedFont.remove(c);
			return true;
		} else throw new LuaException("Invalid arguments, expected (string char)");
	}

	@LuaMethod
	public int freeChars() {
		return selectedFont.freeChars();
	}

	@LuaMethod
	public boolean clearChars() throws LuaException {
		selectedFont.clear();
		return true;
	}

	@LuaMethod
	public boolean drawChar(Object[] a) throws LuaException {
		if (a.length < 3) {
			throw new LuaException(
					"Too few arguments, excepted (number x,number y,number char, [number text_color], [number bg_color], [number size])");
		}
		int x = ParamCheck.getInt(a, 0) - 1;
		int y = ParamCheck.getInt(a, 1) - 1;
		int index = ParamCheck.getInt(a, 2) - 1;
		int c = ParamCheck.optionalColor(a, 3, 0xFFFFFFFF);
		boolean hasBg = hasBackground(a, 4);
		int bg = ParamCheck.optionalColor(a, 4, 0);
		int size = ParamCheck.optionalInt(a, 5, 1);
		if (index == -1) index = selectedFont.UNKNOWN;
		if (index < 0 || index >= selectedFont.chars.length) throw new LuaException("Bad argument #3: (unknown character)");
		int w = selectedFont.widths[index];
		if (x < 0 || (w * size + x) > ctx.getWidth()) {
			throw new LuaException("Out of boundary x");
		}
		if (y < 0 || y >= ctx.getHeight()) {
			throw new LuaException("Out of boundary y");
		}
		drawGlyph(selectedFont.chars[index], w, 0, x, y, size, c, hasBg, bg);
		return true;
	}

	@LuaMethod
	public boolean drawBuffer(Object[] a) throws LuaException {
		if (a.length < 4) {
			throw new LuaException(
					"Too few arguments, excepted (number x,number y,number w, number scale, number... data)");
		}
		int x = ParamCheck.getInt(a, 0) - 1;
		int y = ParamCheck.getInt(a, 1) - 1;
		int w = ParamCheck.getInt(a, 2);
		int s = ParamCheck.getInt(a, 3);
		int[] d = ParamCheck.uints(a, 4).toArray();
		if (w < 1) throw new LuaException("Bad argument #3: (width is less than 1)");
		if (x < 0 || (w * (long) s + x) > ctx.getWidth()) {
			throw new LuaException("Out of boundary x");
		}
		if (y < 0 || (y + d.length / w * (long) s) > ctx.getHeight()) {
			throw new LuaException("Out of boundary y");
		}
		for (int i = 0; i < d.length; i++)
			fill(x, i % w, y, i / w, s, d[i]);
		return true;
	}

	@LuaMethod
	public boolean drawImage(Object[] a) throws LuaException {
		if (a.length < 3) {
			throw new LuaException(
					"Too few arguments, excepted (number x, number y, image ref, [boolean blend])");
		}
		int xS = ParamCheck.getInt(a, 0) - 1;
		int yS = ParamCheck.getInt(a, 1) - 1;
		if (!(ctx.getVRam().getRefMngr().getByReference(ParamCheck.getString(a, 2)) instanceof LuaImage li))
			throw new LuaException("Invalid reference");
		boolean blend = ParamCheck.optionalBoolean(a, 3, false);
		Image img = li.getImage();
		int cW = ctx.getWidth();
		int cH = ctx.getHeight();
		int iW = img.getWidth();
		int iH = img.getHeight();
		for (int x = Math.max(0, -xS);x<iW && x+xS < cW;x++) {
			for (int y = Math.max(0, -yS);y<iH && y+yS < cH;y++) {
				int c = img.getRGB(x, y);
				ctx.set(x + xS, y + yS, blend ? Blending.over(c, ctx.get(x + xS, y + yS)) : c);
			}
		}
		return true;
	}

	@LuaMethod
	public void sync() throws LuaException {
		ctx.sync();
	}

	@LuaMethod
	public Object getBounds() throws LuaException {
		return ctx.getBounds();
	}

	private void fill(int x, int ox, int y, int oy, int size, int col) {
		for (int i = 0; i < size; i++) {
			for (int j = 0; j < size; j++) {
				plot(x + (ox * size) + i, y + (oy * size) + j, col);
			}
		}
	}

	private int getTextLength(char[] chars, int size, int padding) {
		long l = 0;
		for (char d : chars) {
			l += ((d == ' ' ? 5 : selectedFont.widths[charIndex(selectedFont, d)]) + padding) * (long) size;
		}
		return (int) Math.max(Math.min(l, MAX_LENGTH), -MAX_LENGTH);
	}

	@LuaMethod
	public Object createWindow(Object[] a) throws LuaException {
		Rect r = Rect.parseRect(a);
		return new GPUWindow(new WindowGPUContext(ctx, r), this);
	}

	@LuaMethod
	public Object createWindow3D(Object[] a) throws LuaException {
		Rect r = Rect.parseRect(a);
		return new GPU3D(new WindowGPUContext(ctx, r), this);
	}

	/** @return the window or GPU this window was created from, nil if this is not a window */
	@LuaMethod
	public Object getParentWindow() {
		return null;
	}
}
