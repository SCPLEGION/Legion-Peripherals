package com.scplegion.peripherals.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BeaconBeamBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

/**
 * Draws a picture of the world on the server, where no textures are available: blocks have the color they have on maps,
 * entities are boxes. Has to be used on the server thread.
 */
public class CameraRenderer {
	private static final int MAX_ENTITIES = 64;

	private final ServerLevel level;
	private final LoadedChunks world;
	private final BlockPos camera;
	private final Vec3 origin, forward, right, up;
	private final int width, height, distance;
	private final List<Object> pixels;
	private final int sky;
	private final List<Box> entities = new ArrayList<>();
	private int next;

	private record Box(AABB box, int color) {}

	/** Rotations are in degrees and work like the rotation of an entity. */
	public CameraRenderer(ServerLevel level, BlockPos camera, float yRot, float xRot, int width, int height, double fov, int distance) {
		this.level = level;
		this.world = new LoadedChunks(level);
		this.camera = camera;
		this.origin = Vec3.atCenterOf(camera);
		this.width = width;
		this.height = height;
		this.distance = distance;
		this.pixels = new ArrayList<>(width * height);
		double scale = Math.tan(Math.toRadians(fov / 2));
		forward = Vec3.directionFromRotation(xRot, yRot);
		Vec3 r = Vec3.directionFromRotation(0, yRot + 90);
		right = r.scale(scale * width / height);
		up = r.cross(forward).scale(scale);
		sky = skyColor();

		level.getEntities((Entity) null, new AABB(camera).inflate(distance), e -> !e.isInvisible() && !e.isSpectator()).stream().
		sorted(Comparator.comparingDouble(e -> e.distanceToSqr(origin))).limit(MAX_ENTITIES).
		forEach(e -> entities.add(new Box(e.getBoundingBox(), shade(entityColor(e), light(e.blockPosition())))));
	}

	/** Returns true if the picture is done, false if the time is up. */
	public boolean render(long maxTimeNs) {
		long end = System.nanoTime() + maxTimeNs;
		int size = width * height;
		world.reset(); // Chunks can be unloaded between two calls
		while (next < size) {
			double u = 2 * (next % width + 0.5) / width - 1;
			double v = 1 - 2 * (next / width + 0.5) / height;
			pixels.add(trace(forward.add(right.scale(u)).add(up.scale(v)).normalize()));
			next++;
			if ((next & 15) == 0 && System.nanoTime() > end)break;
		}
		return next >= size;
	}

	/** RGB colors, row by row. */
	public List<Object> getPixels() {
		return pixels;
	}

	private int trace(Vec3 dir) {
		Vec3 end = origin.add(dir.scale(distance));

		int entityColor = 0;
		double entityDist = Double.MAX_VALUE;
		for (Box b : entities) {
			Optional<Vec3> hit = b.box.clip(origin, end);
			if (hit.isEmpty())continue;
			double d = hit.get().distanceTo(origin);
			if (d < entityDist) {
				entityDist = d;
				entityColor = shade(b.color, faceShade(faceOf(b.box, hit.get())));
			}
		}

		// Walk through the blocks on the way
		int x = camera.getX(), y = camera.getY(), z = camera.getZ();
		int sx = Mth.sign(dir.x), sy = Mth.sign(dir.y), sz = Mth.sign(dir.z);
		double dx = sx == 0 ? Double.MAX_VALUE : Math.abs(1 / dir.x);
		double dy = sy == 0 ? Double.MAX_VALUE : Math.abs(1 / dir.y);
		double dz = sz == 0 ? Double.MAX_VALUE : Math.abs(1 / dir.z);
		// The origin is the center of a block
		double tx = dx / 2, ty = dy / 2, tz = dz / 2;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		Tint tint = new Tint();
		Block previous = Blocks.AIR;
		boolean inWater = false;

		while (true) {
			double t;
			Direction face;
			if (tx <= ty && tx <= tz) {
				t = tx;
				tx += dx;
				x += sx;
				face = sx > 0 ? Direction.WEST : Direction.EAST;
			} else if (ty <= tz) {
				t = ty;
				ty += dy;
				y += sy;
				face = sy > 0 ? Direction.DOWN : Direction.UP;
			} else {
				t = tz;
				tz += dz;
				z += sz;
				face = sz > 0 ? Direction.NORTH : Direction.SOUTH;
			}
			if (t >= entityDist)return tint.over(fog(entityColor, entityDist));
			if (t > distance || y < level.getMinBuildHeight() && sy <= 0 || y >= level.getMaxBuildHeight() && sy >= 0)
				return tint.over(entityDist < distance ? fog(entityColor, entityDist) : sky);

			pos.set(x, y, z);
			BlockState state = world.getBlockState(pos);
			if (state.isAir()) {
				previous = Blocks.AIR;
				inWater = false;
				continue;
			}

			FluidState fluid = state.getFluidState();
			if (fluid.is(FluidTags.LAVA))return tint.over(fog(0xFF7010, t));
			if (fluid.is(FluidTags.WATER)) {
				tint.add(shade(level.getBiome(pos).value().getWaterColor(), light(pos)), inWater ? 0.06F : 0.4F);
				inWater = true;
			} else
				inWater = false;

			Block block = state.getBlock();
			Block before = previous;
			previous = block;
			if (state.getRenderShape() == RenderShape.INVISIBLE)continue;

			int color = state.getMapColor(world, pos).col;
			if (color == 0) { // Blocks that are not on maps
				if (state.getLightEmission() == 0)continue;
				color = 0xFFD080; // Torches
			}
			if (block instanceof HalfTransparentBlock || block instanceof BeaconBeamBlock) {
				if (block != before)tint.add(shade(color, light(pos)), 0.35F);
				continue;
			}

			float light;
			if (state.isSolidRender(world, pos)) {
				light = light(pos.move(face));
			} else {
				BlockHitResult hit = state.getShape(world, pos).clip(origin, end, pos);
				if (hit == null)continue;
				t = hit.getLocation().distanceTo(origin);
				if (t >= entityDist)return tint.over(fog(entityColor, entityDist));
				light = light(pos);
				face = hit.getDirection();
				light = Math.max(light, light(pos.move(face)));
			}
			if (state.getLightEmission() > 0)light = 1;
			return tint.over(fog(shade(color, light * faceShade(face)), t));
		}
	}

	private float light(BlockPos pos) {
		float l = Mth.clamp(level.getLightEngine().getRawBrightness(pos, level.getSkyDarken()), 0, 15) / 15F;
		return Mth.lerp(Math.max(level.dimensionType().ambientLight(), 0.05F), l / (4 - 3 * l), 1);
	}

	private int fog(int color, double dist) {
		float f = (float) Mth.clamp((dist / distance - 0.6) / 0.4, 0, 1);
		return Mth.color(
				Mth.lerp(f, (color >> 16 & 255) / 255F, (sky >> 16 & 255) / 255F),
				Mth.lerp(f, (color >> 8 & 255) / 255F, (sky >> 8 & 255) / 255F),
				Mth.lerp(f, (color & 255) / 255F, (sky & 255) / 255F));
	}

	private int skyColor() {
		var biome = level.getBiome(camera).value();
		if (!level.dimensionType().hasSkyLight())return shade(biome.getFogColor(), level.dimensionType().ambientLight() > 0 ? 1 : 0.15F);
		return shade(biome.getSkyColor(), Mth.clamp(Mth.cos(level.getTimeOfDay(1) * Mth.TWO_PI) * 2 + 0.5F, 0.02F, 1));
	}

	private static int entityColor(Entity e) {
		if (e instanceof Player)return 0x3C6EFF;
		if (e instanceof ItemEntity i && Block.byItem(i.getItem().getItem()).defaultMapColor().col != 0)
			return Block.byItem(i.getItem().getItem()).defaultMapColor().col;
		SpawnEggItem egg = SpawnEggItem.byId(e.getType());
		return egg != null ? egg.getColor(0) & 0xFFFFFF : 0xB0A080;
	}

	private static Direction faceOf(AABB box, Vec3 hit) {
		Vec3 c = box.getCenter();
		return Direction.getNearest((hit.x - c.x) / box.getXsize(), (hit.y - c.y) / box.getYsize(), (hit.z - c.z) / box.getZsize());
	}

	private static float faceShade(Direction face) {
		return switch (face) {
		case UP -> 1;
		case DOWN -> 0.5F;
		case NORTH, SOUTH -> 0.8F;
		case WEST, EAST -> 0.6F;
		};
	}

	private static int shade(int color, float f) {
		return (int) ((color >> 16 & 255) * f) << 16 | (int) ((color >> 8 & 255) * f) << 8 | (int) ((color & 255) * f);
	}

	/** Transparent layers in front of something. */
	private static class Tint {
		private float r, g, b, rest = 1;

		private void add(int color, float alpha) {
			float a = rest * alpha;
			r += a * (color >> 16 & 255);
			g += a * (color >> 8 & 255);
			b += a * (color & 255);
			rest -= a;
		}

		private int over(int color) {
			return (int) (r + rest * (color >> 16 & 255)) << 16 | (int) (g + rest * (color >> 8 & 255)) << 8 | (int) (b + rest * (color & 255));
		}
	}

	/** Everything that is not loaded is air. */
	private static class LoadedChunks implements BlockGetter {
		private final ServerLevel level;
		private final Long2ObjectMap<LevelChunk> chunks = new Long2ObjectOpenHashMap<>();
		private long lastPos = ChunkPos.INVALID_CHUNK_POS;
		private LevelChunk last;

		private LoadedChunks(ServerLevel level) {
			this.level = level;
		}

		private void reset() {
			chunks.clear();
			lastPos = ChunkPos.INVALID_CHUNK_POS;
			last = null;
		}

		private LevelChunk chunk(BlockPos pos) {
			long p = ChunkPos.asLong(pos);
			if (p != lastPos) {
				lastPos = p;
				if (!chunks.containsKey(p))chunks.put(p, level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4));
				last = chunks.get(p);
			}
			return last;
		}

		@Override
		public BlockState getBlockState(BlockPos pos) {
			LevelChunk c = chunk(pos);
			return c == null ? Blocks.AIR.defaultBlockState() : c.getBlockState(pos);
		}

		@Override
		public FluidState getFluidState(BlockPos pos) {
			return getBlockState(pos).getFluidState();
		}

		@Override
		public BlockEntity getBlockEntity(BlockPos pos) {
			LevelChunk c = chunk(pos);
			return c == null ? null : c.getBlockEntity(pos);
		}

		@Override
		public int getHeight() {
			return level.getHeight();
		}

		@Override
		public int getMinBuildHeight() {
			return level.getMinBuildHeight();
		}
	}
}
