package com.eternalreturn.client;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FlowerBlock;
import net.minecraft.block.TallFlowerBlock;
import net.minecraft.client.render.block.BlockModels;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.util.ModelIdentifier;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Flowers drawn turned about their middle by an angle picked from their column, so a field of them doesn't stand in rows of
 * identical crosses. Wraps whatever model the flower has (resource packs' too); vanilla's sideways offset is still added by
 * the renderer after the turn. Both halves of a tall flower share their column's angle. Sunflowers keep facing east.
 */
public final class FlowerModels {
	private FlowerModels() {
	}

	/** Whether a block's model is turned: single-block flowers (any mod's) and tall flowers but the sunflower. */
	static boolean turns(Block block) {
		return block instanceof FlowerBlock || block instanceof TallFlowerBlock && block != Blocks.SUNFLOWER;
	}

	public static void register() {
		ModelLoadingPlugin.register(plugin -> {
			Set<ModelIdentifier> flowers = new HashSet<>();
			for (Block block : Registries.BLOCK) {
				if (turns(block)) {
					for (BlockState state : block.getStateManager().getStates()) {
						flowers.add(BlockModels.getModelId(state));
					}
				}
			}
			plugin.modifyModelAfterBake().register((model, context) -> model == null || context.topLevelId() == null || !flowers.contains(context.topLevelId())
					? model : new TurnedModel(model));
		});
	}

	/** The most a flower is turned either way from vanilla's diagonal cross: 22.5°, halfway to the block grid. */
	private static final float MOST = MathHelper.PI / 8.0F;

	/**
	 * A column's angle, in radians (the same every frame and after reloads). Kept within {@link #MOST} of vanilla's diagonal:
	 * a cross turned onto the block grid shows one of its planes edge-on (a thin flat card) to someone looking along the
	 * rows, and that flat look flips from plane to plane as they walk round it.
	 */
	static float angle(BlockPos pos) {
		long hash = MathHelper.hashCode(pos.getX(), 0, pos.getZ());
		// Different bits from the ones vanilla's offset uses, so the turn doesn't follow the shift.
		int bits = (int) (hash >>> 24) & 0xFFFF;
		return (bits / 65535.0F * 2.0F - 1.0F) * MOST;
	}

	static final class TurnedModel extends ForwardingBakedModel {
		TurnedModel(BakedModel wrapped) {
			this.wrapped = wrapped;
		}

		@Override
		public boolean isVanillaAdapter() {
			return false;
		}

		@Override
		public void emitBlockQuads(BlockRenderView view, BlockState state, BlockPos pos, Supplier<Random> randomSupplier, RenderContext context) {
			float angle = angle(pos);
			float sin = MathHelper.sin(angle);
			float cos = MathHelper.cos(angle);
			context.pushTransform(quad -> {
				for (int i = 0; i < 4; i++) {
					float x = quad.x(i) - 0.5F;
					float z = quad.z(i) - 0.5F;
					quad.pos(i, 0.5F + x * cos - z * sin, quad.y(i), 0.5F + x * sin + z * cos);
					if (quad.hasNormal(i)) {
						float nx = quad.normalX(i);
						float nz = quad.normalZ(i);
						quad.normal(i, nx * cos - nz * sin, quad.normalY(i), nx * sin + nz * cos);
					}
				}
				// A turned face no longer lines up with the block's side: never hide it for a neighbour.
				quad.cullFace(null);
				return true;
			});
			this.wrapped.emitBlockQuads(view, state, pos, randomSupplier, context);
			context.popTransform();
		}
	}
}
