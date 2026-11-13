package com.eternalreturn.client;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.blocks.WindBlockEntity;
import com.eternalreturn.blocks.WindBlocks;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;

/**
 * Draws the turning part of a wind vane (its arrow, pointing into the wind) or a windmill (its sails, spinning), from the
 * block models block/wind_vane_arrow and block/windmill_sails (tools/wind/build_wind.py); the rest of each block is its
 * ordinary block model. Faces are shaded as the block's own would be.
 */
public final class WindBlockRenderer implements BlockEntityRenderer<WindBlockEntity> {
	private static final Identifier ARROW = EternalReturn.id("block/wind_vane_arrow");
	private static final Identifier SAILS = EternalReturn.id("block/windmill_sails");
	private static final Random RANDOM = Random.create();

	public static void register() {
		ModelLoadingPlugin.register(context -> context.addModels(ARROW, SAILS));
		BlockEntityRendererFactories.register(WindBlocks.WIND_BLOCK_ENTITY, context -> new WindBlockRenderer());
	}

	@Override
	public void render(WindBlockEntity entity, float tickDelta, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, int overlay) {
		BlockState state = entity.getCachedState();
		MinecraftClient client = MinecraftClient.getInstance();
		// Turned about the block's middle, or for the windmill about its axle, 12 pixels up.
		double pivot = state.isOf(WindBlocks.WINDMILL) ? 0.75 : 0.5;
		matrices.push();
		matrices.translate(0.5, pivot, 0.5);
		BakedModel model;
		if (state.isOf(WindBlocks.WINDMILL)) {
			model = client.getBakedModelManager().getModel(SAILS);
			// The sails model faces north, as the block model does; turned as the blockstate turns it, then spun.
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-turn(state.get(WindBlocks.FACING))));
			matrices.multiply(RotationAxis.POSITIVE_Z.rotation(MathHelper.lerp(tickDelta, entity.prevSpin, entity.spin)));
		} else {
			model = client.getBakedModelManager().getModel(ARROW);
			// The arrow model points east (the wind's angle 0); a turn by -yaw about the up axis points it at yaw.
			float yaw = entity.prevYaw + MathHelper.wrapDegrees((entity.yaw - entity.prevYaw) * MathHelper.DEGREES_PER_RADIAN)
					* MathHelper.RADIANS_PER_DEGREE * tickDelta;
			matrices.multiply(RotationAxis.POSITIVE_Y.rotation(-yaw));
		}
		matrices.translate(-0.5, -pivot, -0.5);
		VertexConsumer buffer = vertexConsumers.getBuffer(TexturedRenderLayers.getEntityCutout());
		MatrixStack.Entry entry = matrices.peek();
		for (Direction side : Direction.values()) {
			quads(entity, model, state, side, entry, buffer, light, overlay);
		}
		quads(entity, model, state, null, entry, buffer, light, overlay);
		matrices.pop();
	}

	private static void quads(WindBlockEntity entity, BakedModel model, BlockState state, Direction side, MatrixStack.Entry entry,
			VertexConsumer buffer, int light, int overlay) {
		RANDOM.setSeed(42L);
		for (BakedQuad quad : model.getQuads(state, side, RANDOM)) {
			float shade = entity.getWorld() == null ? 1.0F : entity.getWorld().getBrightness(quad.getFace(), quad.hasShade());
			buffer.quad(entry, quad, shade, shade, shade, 1.0F, light, overlay);
		}
	}

	/** The blockstate's turn for a facing (a north-facing model turned clockwise from above). */
	private static float turn(Direction facing) {
		return switch (facing) {
			case EAST -> 90.0F;
			case SOUTH -> 180.0F;
			case WEST -> 270.0F;
			default -> 0.0F;
		};
	}

	@Override
	public boolean rendersOutsideBoundingBox(WindBlockEntity entity) {
		return true;
	}
}
