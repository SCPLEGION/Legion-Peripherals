package com.scplegion.peripherals.block.entity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.TickTask;
import net.minecraft.world.level.block.state.BlockState;

import com.scplegion.peripherals.Config;
import com.scplegion.peripherals.Content;
import com.scplegion.peripherals.api.IComputer;
import com.scplegion.peripherals.api.ITMPeripheral;
import com.scplegion.peripherals.api.LuaException;
import com.scplegion.peripherals.api.LuaMethod;
import com.scplegion.peripherals.api.MainThreadTask;
import com.scplegion.peripherals.gpu.BaseGPU.GPUContext;
import com.scplegion.peripherals.gpu.GPUImpl;
import com.scplegion.peripherals.gpu.VRAM;
import com.scplegion.peripherals.gpu.VRAM.VRAMObject;
import com.scplegion.peripherals.math.Vec2i;
import com.scplegion.peripherals.platform.AbstractPeripheralBlockEntity;
import com.scplegion.peripherals.platform.Platform;
import com.scplegion.peripherals.util.ParamCheck;

public class GPUBlockEntity extends AbstractPeripheralBlockEntity {
	private static final int MAX_WALK = 64;
	private GPUPeripheral peripheral;

	public GPUBlockEntity(BlockPos p_155229_, BlockState p_155230_) {
		super(Content.gpuBE.get(), p_155229_, p_155230_);
	}

	/** The size and content of the screen, replaced as a whole because multiple threads use it. */
	private record Frame(int columns, int rows, int size, int[][] pixels) {
		private Frame(int columns, int rows, int size) {
			this(columns, rows, size, new int[columns * size][rows * size]);
		}

		private static long bytes(int columns, int rows, int size) {
			return columns * (long) size * rows * size * 4;
		}
	}

	/** The lowest monitor of a column. */
	private record Column(BlockPos pos, Direction facing) {}

	private class GPUPeripheral implements ITMPeripheral, GPUContext, VRAMObject {
		private static final int TOO_BIG = 1, NO_VRAM = 2;
		/** These can fix the errors above, so they have to work */
		private static final Set<String> ALWAYS_ALLOWED = Set.of("refreshSize", "setSize", "setWrapCorners", "clearVRAM", "getMaxMemory", "getUsedMemory", "listMethods");

		private List<List<MonitorBlockEntity>> monitors;
		private final List<IComputer> computers = new CopyOnWriteArrayList<>();
		private int syncState = 0;

		private volatile Frame frame = new Frame(0, 0, 16);
		private volatile List<Object> walls = Collections.emptyList();
		private volatile boolean wrapCorners;
		private volatile int error = 0;

		private GPUImpl impl = new GPUExt(this);
		private VRAM vram = new VRAM(() -> Config.maxVRAMSize);

		public GPUPeripheral() {
			vram.alloc(this);
		}

		@Override
		public String getType() {
			return "tm_gpu";
		}

		@Override
		public String[] getMethodNames() {
			return impl.getMethodNames();
		}

		@Override
		public Object[] call(IComputer computer, String method, Object[] args) throws LuaException {
			if (error != 0 && !ALWAYS_ALLOWED.contains(method)) {
				throw new LuaException(error == TOO_BIG ? "Attached screen too big, call refreshSize after making it smaller"
						: "Not enough VRAM for screen buffer, call refreshSize after lowering the resolution using setSize");
			}
			try {
				return impl.callInt(computer, method, args);
			} catch (NoSuchMethodException e) {
				throw new LuaException("No such method");
			}
		}

		@Override
		public void attach(IComputer computer) {
			computers.add(computer);
		}

		@Override
		public void detach(IComputer computer) {
			computers.remove(computer);
		}

		@Override
		public void set(int x, int y, int c) {
			int[][] px = frame.pixels;
			if (x < 0 || x >= px.length || y < 0 || y >= px[x].length)throw new LuaException("Out of boundary");
			px[x][y] = Integer.reverseBytes(c) >> 8 | 0xFF000000;
		}

		@Override
		public int get(int x, int y) {
			int[][] px = frame.pixels;
			if (x < 0 || x >= px.length || y < 0 || y >= px[x].length)return 0;
			return Integer.reverseBytes(px[x][y]) >>> 8 | 0xFF000000;
		}

		/** @return false if there is not enough VRAM */
		private synchronized boolean resize(int columns, int rows, int size) {
			if (!vram.realloc(this, Frame.bytes(columns, rows, size)))return false;
			frame = new Frame(columns, rows, size);
			return true;
		}

		@Override
		public void sync() {
			boolean exec = false;
			synchronized (this) {
				if (syncState == 0) {
					syncState = 1;
					exec = true;
				} else {
					syncState = 2;
				}
			}
			if (exec) {
				Platform.getServer().execute(this::sync0);
			}
		}

		private void sync0() {
			int index1 = 0;
			List<List<MonitorBlockEntity>> monitors = getMonitors(false);
			Frame f = frame;
			for (List<MonitorBlockEntity> cMonList : monitors) {
				int index2 = cMonList.size() - 1;
				for (MonitorBlockEntity mon : cMonList) {
					var s = mon.screen;
					mon.screen = separateIntArray(f.pixels, index1, index2, f.size);
					mon.width = f.size;
					if (!Arrays.equals(s, mon.screen))
						mon.sync();
					index2--;
				}
				index1++;
			}
			boolean exec = false;
			synchronized (this) {
				if (syncState != 1) {
					syncState = 1;
					exec = true;
				} else {
					syncState = 0;
				}
			}
			if (exec) {
				Platform.getServer().schedule(new TickTask(Platform.getServer().getTickCount() + 1, this::sync0));
			}
		}

		private Column findMonitor() {
			Column first = null;
			for (Direction f : Direction.values()) {
				if (f.getAxis() == Axis.Y)continue;
				Column c = getColumn(worldPosition.relative(f));
				if (c == null)continue;
				// In the corner of a room the GPU touches the end of one wall and the start of the next one
				if (!wrapCorners || walk(c, -1, 0).equals(c))return c;
				if (first == null)first = c;
			}
			if (first != null)return first;
			// Above or below the screen, there is no reason to require the bottom left monitor here
			for (Direction f : List.of(Direction.UP, Direction.DOWN)) {
				Column c = getColumn(worldPosition.relative(f));
				if (c != null)return walk(walk(c, 0, -1), -1, 0);
			}
			return null;
		}

		private Column getColumn(BlockPos pos) {
			return level.getBlockEntity(pos) instanceof MonitorBlockEntity m ? new Column(pos, m.getDirection()) : null;
		}

		private MonitorBlockEntity getMonitor(BlockPos pos, Direction facing) {
			return level.getBlockEntity(pos) instanceof MonitorBlockEntity m && m.getDirection() == facing ? m : null;
		}

		/** Goes to the last monitor in a direction. */
		private Column walk(Column c, int x, int y) {
			for (int i = 0;i < MAX_WALK;i++) {
				BlockPos next = MonitorBlockEntity.getOffset(c.pos, x, y, c.facing);
				if (getMonitor(next, c.facing) == null)break;
				c = new Column(next, c.facing);
			}
			return c;
		}

		/** The monitor to the right, or the one around the corner if that is enabled. */
		private Column next(Column c) {
			BlockPos right = MonitorBlockEntity.getOffset(c.pos, 1, 0, c.facing);
			if (getMonitor(right, c.facing) != null)return new Column(right, c.facing);
			if (!wrapCorners || c.facing.getAxis() == Axis.Y)return null;
			Direction toRight = c.facing.getCounterClockWise();
			// The corner of a room
			BlockPos inner = right.relative(c.facing);
			if (getMonitor(inner, toRight.getOpposite()) != null)return new Column(inner, toRight.getOpposite());
			// The corner of a pillar, with the other side starting right behind this monitor or one block further out
			for (BlockPos outer : List.of(c.pos.relative(c.facing.getOpposite()), right.relative(c.facing.getOpposite()))) {
				if (getMonitor(outer, toRight) != null)return new Column(outer, toRight);
			}
			return null;
		}

		private int getHeight(Column c) {
			int h = 0;
			while (h <= Config.maxScreenSize && getMonitor(MonitorBlockEntity.getOffset(c.pos, 0, h, c.facing), c.facing) != null)h++;
			return h;
		}

		private List<List<MonitorBlockEntity>> connectMonitors() {
			error = 0;
			List<Column> columns = new ArrayList<>();
			// A closed room ends where it started
			for (Column c = findMonitor();c != null && !columns.contains(c) && columns.size() <= Config.maxScreenSize;c = next(c)) {
				columns.add(c);
			}
			int maxX = columns.size();
			int maxY = columns.stream().mapToInt(this::getHeight).min().orElse(0);
			for (int y = 1, h = maxX == 0 ? 0 : getHeight(columns.get(0));y < h;y++) {
				int x = 0;
				while (x < maxX && getMonitor(MonitorBlockEntity.getOffset(columns.get(x).pos, 0, y, columns.get(x).facing), columns.get(x).facing) != null)x++;
				maxX = x;
			}
			if (maxX > Config.maxScreenSize || maxY > Config.maxScreenSize)error = TOO_BIG;
			else if (frame.columns != maxX || frame.rows != maxY) {
				if (!resize(maxX, maxY, frame.size))error = NO_VRAM;
			}
			if (error != 0) {
				resize(0, 0, frame.size);
				walls = Collections.emptyList();
				return Collections.emptyList();
			}
			List<List<MonitorBlockEntity>> mons = new ArrayList<>();
			for (Column c : columns.subList(0, maxX)) {
				List<MonitorBlockEntity> cM = new ArrayList<>();
				for (int y = 0;y < maxY;y++) {
					cM.add(getMonitor(MonitorBlockEntity.getOffset(c.pos, 0, y, c.facing), c.facing).connect(worldPosition));
				}
				mons.add(cM);
			}
			List<Object> walls = new ArrayList<>();
			for (int start = 0, x = 1;x <= maxX;x++) {
				if (x < maxX && columns.get(x).facing == columns.get(start).facing)continue;
				walls.add(Map.of("column", start + 1, "columns", x - start, "facing", columns.get(start).facing.getSerializedName()));
				start = x;
			}
			this.walls = walls;
			return mons;
		}

		public static int[] separateIntArray(int[][] in, int index1, int index2, int size) {
			int[] ret = new int[size * size];
			try {
				int indexStart1 = index1 * size;
				int indexStart2 = index2 * size;
				int indexEnd1 = ((index1 + 1) * size);
				int indexEnd2 = ((index2 + 1) * size);
				int i2 = 0;
				for (int x = indexStart1;x < indexEnd1;x++) {
					int i1 = 0;
					for (int y = indexStart2;y < indexEnd2;y++) {
						ret[i1 * size + i2] = in[x][y];
						i1++;
					}
					i2++;
				}
			} catch (Exception e) {}
			return ret;
		}

		private void monitorPos(MonitorBlockEntity pos, int x, int y, Consumer<Vec2i> v) {
			int index1 = 0;
			List<List<MonitorBlockEntity>> monitors = getMonitors(false);
			int size = frame.size;
			for (List<MonitorBlockEntity> cMonList : monitors) {
				int index2 = cMonList.size() - 1;
				for (MonitorBlockEntity mon : cMonList) {
					if (mon != null && mon == pos) {
						int xP = x + (size * index1);
						int yP = y + (size * index2);
						v.accept(new Vec2i(xP + 1, yP + 1));
						return;
					}
					index2--;
				}
				index1++;
			}
		}

		public void monitorClick(MonitorBlockEntity pos, int x, int y, boolean soft) {
			monitorPos(pos, x, y, p -> this.queueEvent("tm_monitor_touch", new Object[]{p.x, p.y, soft}));
		}

		public void monitorEvent(MonitorBlockEntity pos, String ev, int x, int y, Integer param) {
			monitorPos(pos, x, y, p -> this.queueEvent("tm_monitor_" + ev, new Object[] {p.x, p.y, param}));
		}

		public void queueEvent(String event, Object[] args) {
			for (IComputer c : computers) {
				// Every computer needs its own array, the event is processed later
				Object[] a = new Object[args.length + 1];
				System.arraycopy(args, 0, a, 1, args.length);
				a[0] = c.getAttachmentName();
				c.queueEvent(event, a);
			}
		}

		private List<List<MonitorBlockEntity>> getMonitors(boolean forceRefresh) {
			if (monitors == null || forceRefresh) {
				monitors = connectMonitors();
			}
			return monitors;
		}

		@Override
		public int getWidth() {
			return frame.pixels.length;
		}

		@Override
		public int getHeight() {
			return frame.rows * frame.size;
		}

		@Override
		public VRAM getVRam() {
			return vram;
		}

		@Override
		public long getSize() {
			Frame f = frame;
			return Frame.bytes(f.columns, f.rows, f.size);
		}
	}

	public static class GPUExt extends GPUImpl {
		private GPUPeripheral gpu;

		public GPUExt(GPUPeripheral ctx) {
			super(ctx);
			this.gpu = ctx;
		}

		@LuaMethod
		public void setSize(Object[] a) throws LuaException {
			int s = ParamCheck.getInt(a, 0);
			if (s < 16)
				throw new LuaException("Bad Argument #1, (too small number (" + s + ") minimum value is 16 )");
			if (s > Config.maxMonitorResolution)
				throw new LuaException("Bad Argument #1, (too big number (" + s + ") maximum value is " + Config.maxMonitorResolution + " )");

			Frame f = gpu.frame;
			if (!gpu.resize(f.columns, f.rows, s))throw new LuaException("Realloc failed: Out of VRAM");
		}

		/** Scans the world for the connected monitors, this has to happen on the server thread. */
		@LuaMethod
		public Object refreshSize() {
			return new MainThreadTask(() -> {
				gpu.getMonitors(true);
				return new Object[0];
			});
		}

		/** Lets the screen continue around the corners of the wall, takes effect on the next refreshSize. */
		@LuaMethod
		public void setWrapCorners(Object[] a) throws LuaException {
			gpu.wrapCorners = ParamCheck.getBoolean(a, 0);
		}

		/** Lists the flat parts of the screen from left to right. */
		@LuaMethod
		public Object[] getWalls() {
			return new Object[] {gpu.walls};
		}

		@Override
		@LuaMethod
		public Object[] getSize() {
			Frame f = gpu.frame;
			return new Object[]{f.columns * f.size, f.rows * f.size, f.columns, f.rows, f.size};
		}
	}

	@Override
	public GPUPeripheral getPeripheral() {
		if (peripheral == null)peripheral = new GPUPeripheral();
		return peripheral;
	}

	public void monitorClick(MonitorBlockEntity be, int x, int y, boolean soft) {
		getPeripheral().monitorClick(be, x, y, soft);
	}

	public void monitorEvent(MonitorBlockEntity be, String ev, int x, int y, Integer param) {
		getPeripheral().monitorEvent(be, ev, x, y, param);
	}
}
