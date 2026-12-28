package com.scplegion.peripherals.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

import com.scplegion.peripherals.Config;
import com.scplegion.peripherals.Content;
import com.scplegion.peripherals.api.LuaException;
import com.scplegion.peripherals.api.LuaMethod;
import com.scplegion.peripherals.api.MainThreadTask;
import com.scplegion.peripherals.api.ObjectWrapper;
import com.scplegion.peripherals.api.TMLuaObject;
import com.scplegion.peripherals.block.CameraBlock;
import com.scplegion.peripherals.platform.AbstractPeripheralBlockEntity;
import com.scplegion.peripherals.util.CameraRenderer;
import com.scplegion.peripherals.util.ParamCheck;

public class CameraBlockEntity extends AbstractPeripheralBlockEntity {
	/** Time spent on a picture at once, the rest is done in the next ticks. */
	private static final long SLICE_NS = 2_000_000;

	private ObjectWrapper peripheral;
	/** Degrees, relative to the front of the block. Positive values turn right and up. */
	private volatile float yaw, pitch;

	public CameraBlockEntity(BlockPos pos, BlockState state) {
		super(Content.cameraBE.get(), pos, state);
	}

	@Override
	public ObjectWrapper getPeripheral() {
		if (peripheral == null)peripheral = new ObjectWrapper("tm_camera", new Camera());
		return peripheral;
	}

	@Override
	protected void loadAdditional(CompoundTag tag, Provider provider) {
		super.loadAdditional(tag, provider);
		yaw = tag.getFloat("yaw");
		pitch = tag.getFloat("pitch");
	}

	@Override
	protected void saveAdditional(CompoundTag tag, Provider provider) {
		super.saveAdditional(tag, provider);
		tag.putFloat("yaw", yaw);
		tag.putFloat("pitch", pitch);
	}

	private Object[] render(CameraRenderer picture) {
		if (isRemoved())throw new LuaException("The camera was removed");
		if (!picture.render(SLICE_NS))return new Object[] {new MainThreadTask(() -> render(picture))};
		return new Object[] {picture.getPixels()};
	}

	public class Camera extends TMLuaObject {

		/** Returns the colors of all pixels, row by row from the top left corner. */
		@LuaMethod
		public Object takePicture(Object[] a) throws LuaException {
			int w = ParamCheck.getInt(a, 0);
			int h = ParamCheck.getInt(a, 1);
			double fov = a.length > 2 && a[2] != null ? ParamCheck.getDouble(a, 2) : 70;
			int max = Config.maxCameraResolution;
			if (w < 1 || h < 1 || w > max || h > max)
				throw new LuaException("Picture size out of bounds, expected 1-" + max);
			if (!(fov >= 1 && fov <= 170))
				throw new LuaException("Bad argument #3: field of view out of bounds, expected 1-170");
			return new MainThreadTask(() -> {
				if (isRemoved() || !(level instanceof ServerLevel l))throw new LuaException("The camera was removed");
				return render(new CameraRenderer(l, worldPosition, getBlockState().getValue(CameraBlock.FACING).toYRot() + yaw, -pitch, w, h, fov, Config.maxCameraDistance));
			});
		}

		@LuaMethod
		public Object setRotation(Object[] a) throws LuaException {
			double y = ParamCheck.getDouble(a, 0);
			double p = ParamCheck.getDouble(a, 1);
			if (!Double.isFinite(y) || !Double.isFinite(p))throw new LuaException("Bad arguments: expected finite numbers");
			return new MainThreadTask(() -> {
				yaw = (float) Mth.wrapDegrees(y);
				pitch = (float) Mth.clamp(p, -90, 90);
				setChanged();
				return new Object[0];
			});
		}

		@LuaMethod
		public Object[] getRotation() {
			return new Object[] {yaw, pitch};
		}

		@LuaMethod
		public int getMaxResolution() {
			return Config.maxCameraResolution;
		}

		@LuaMethod
		public int getMaxDistance() {
			return Config.maxCameraDistance;
		}
	}
}
