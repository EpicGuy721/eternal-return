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

import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.util.math.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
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

	/** A quad's corners as one number, whatever their order (a card's two faces share theirs). */
	private static long cornersKey(float[] xs, float[] ys, float[] zs) {
		long key = 0;
		for (int i = 0; i < 4; i++) {
			long corner = Math.round(xs[i] * 1024.0F) * 73856093L ^ Math.round(ys[i] * 1024.0F) * 19349663L ^ Math.round(zs[i] * 1024.0F) * 83492791L;
			key += corner * 0x9E3779B97F4A7C15L ^ corner >>> 17;
		}
		return key;
	}

	/** A direction across the block no flat face of a cross runs square to (its planes lie along the diagonals). */
	private static final float REF_X = 1.0F;
	private static final float REF_Z = 0.3F;

	static final class TurnedModel extends ForwardingBakedModel {
		/** The corners of this model's cards: quads drawn twice, back to back (a cross's planes), found the first time it's drawn. */
		@Nullable
		private volatile Set<Long> cards;

		TurnedModel(BakedModel wrapped) {
			this.wrapped = wrapped;
		}

		@Override
		public boolean isVanillaAdapter() {
			return false;
		}

		private Set<Long> cards(BlockState state) {
			Set<Long> cards = this.cards;
			if (cards == null) {
				Set<Long> seen = new HashSet<>();
				cards = new HashSet<>();
				List<BakedQuad> quads = new ArrayList<>(this.wrapped.getQuads(state, null, Random.create(42L)));
				for (Direction side : Direction.values()) {
					quads.addAll(this.wrapped.getQuads(state, side, Random.create(42L)));
				}
				float[] xs = new float[4];
				float[] ys = new float[4];
				float[] zs = new float[4];
				for (BakedQuad quad : quads) {
					int[] data = quad.getVertexData();
					int stride = data.length / 4;
					for (int i = 0; i < 4; i++) {
						xs[i] = Float.intBitsToFloat(data[i * stride]);
						ys[i] = Float.intBitsToFloat(data[i * stride + 1]);
						zs[i] = Float.intBitsToFloat(data[i * stride + 2]);
					}
					long key = cornersKey(xs, ys, zs);
					if (!seen.add(key)) {
						cards.add(key);
					}
				}
				this.cards = cards;
			}
			return cards;
		}

		@Override
		public void emitBlockQuads(BlockRenderView view, BlockState state, BlockPos pos, Supplier<Random> randomSupplier, RenderContext context) {
			float angle = angle(pos);
			float sin = MathHelper.sin(angle);
			float cos = MathHelper.cos(angle);
			Set<Long> cards = cards(state);
			float[] xs = new float[4];
			float[] ys = new float[4];
			float[] zs = new float[4];
			context.pushTransform(quad -> {
				if (!cards.isEmpty()) {
					// A card (a face drawn on both sides, back to back) shows its picture the same way round from each side,
					// so a lopsided flower (lily of the valley's bells) seems to swing round to the same side for whoever
					// walks round it. Mirror one side of each card, the one whose picture runs against the fixed direction,
					// so the picture lies on the card as on paper: the bells stay put.
					float mu = 0;
					float mx = 0;
					float mz = 0;
					for (int i = 0; i < 4; i++) {
						xs[i] = quad.x(i);
						ys[i] = quad.y(i);
						zs[i] = quad.z(i);
						mu += quad.u(i) / 4.0F;
						mx += xs[i] / 4.0F;
						mz += zs[i] / 4.0F;
					}
					if (cards.contains(cornersKey(xs, ys, zs))) {
						float along = 0;
						float uMin = Float.MAX_VALUE;
						float uMax = -Float.MAX_VALUE;
						for (int i = 0; i < 4; i++) {
							float du = quad.u(i) - mu;
							along += du * ((xs[i] - mx) * REF_X + (zs[i] - mz) * REF_Z);
							uMin = Math.min(uMin, quad.u(i));
							uMax = Math.max(uMax, quad.u(i));
						}
						if (along < 0) {
							for (int i = 0; i < 4; i++) {
								quad.uv(i, uMin + uMax - quad.u(i), quad.v(i));
							}
						}
					}
				}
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
