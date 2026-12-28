package com.scplegion.peripherals.client;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import com.scplegion.peripherals.block.entity.MonitorBlockEntity;
import com.scplegion.peripherals.screen.TextureCacheImpl;

public class MonitorBlockEntityRenderer implements BlockEntityRenderer<MonitorBlockEntity, MonitorBlockEntityRenderer.State> {
	public static final BlockEntityRendererProvider<MonitorBlockEntity, State> FACTORY = ctx -> new MonitorBlockEntityRenderer();

	public static class State extends BlockEntityRenderState {
		private @Nullable Identifier texture;
		private Direction facing = Direction.NORTH;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(MonitorBlockEntity te, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(te, state, partialTicks, cameraPosition, breakProgress);
		state.texture = null;
		if (te.screen.length == 0)return;
		if (te.clientCache == null)te.clientCache = new TextureCacheImpl(te);
		state.texture = te.clientCache.getTexture();
		state.facing = te.getDirection();
	}

	@Override
	public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.texture == null)return;
		stack.pushPose();
		stack.translate(0.5F, 0.5F, 0.5F);
		if (state.facing.getAxis() != Direction.Axis.Y)
			stack.rotateDegrees(Axis.YP, -state.facing.toYRot());
		else
			stack.rotateDegrees(Axis.XP, -state.facing.getStepY() * 90);
		stack.translate(-0.5F, -0.5F, -0.5F);
		int light = state.lightCoords;
		collector.submitCustomGeometry(stack, RenderTypes.entityTranslucent(state.texture), (pose, buf) -> {
			vertex(pose, buf, 1, 1, light);
			vertex(pose, buf, 0, 1, light);
			vertex(pose, buf, 0, 0, light);
			vertex(pose, buf, 1, 0, light);
		});
		stack.popPose();
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer buf, int x, int y, int light) {
		buf.addVertex(pose, x, y, 1.001F).setColor(0xFFFFFFFF).setUv(x, 1 - y).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, 1);
	}
}
