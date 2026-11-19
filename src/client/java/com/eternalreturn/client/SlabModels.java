package com.eternalreturn.client;

import com.eternalreturn.blocks.MixedSlabs;
import com.eternalreturn.blocks.Slabs;
import com.eternalreturn.blocks.SnowCover;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.MeshBuilder;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.renderer.v1.model.SpriteFinder;
import net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.enums.SlabType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.Baker;
import net.minecraft.client.render.model.ModelBakeSettings;
import net.minecraft.client.render.model.UnbakedModel;
import net.minecraft.client.render.model.json.ModelOverrideList;
import net.minecraft.client.render.model.json.ModelTransformation;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.ModelIdentifier;
import net.minecraft.client.util.SpriteIdentifier;
import net.minecraft.client.render.block.BlockModels;
import net.minecraft.registry.Registries;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Vertical slabs are drawn with their slab's own model lying flat, turned on edge as the model is drawn (so any slab,
 * other mods' too, needs no model of its own, and a resource pack's slab turns with it); a mixed slab (MixedSlabs) is
 * drawn as its two halves, each with its own model. Both go through Fabric's rendering API, which Sodium also draws.
 * A pair of slabs (a double slab, flat or on edge, and a mixed slab) shows the seam between its halves (Seams).
 */
public final class SlabModels {
	private static final SpriteIdentifier STONE = new SpriteIdentifier(PlayerScreenHandler.BLOCK_ATLAS_TEXTURE, Identifier.ofVanilla("block/stone"));

	private SlabModels() {
	}

	public static void register() {
		MixedSlabs.clientPlayer = () -> MinecraftClient.getInstance().player;
		ModelLoadingPlugin.register(plugin -> {
			// Every slab's states on edge, by their model ids (their blockstate file's flat variants match them too).
			Map<ModelIdentifier, BlockState> vertical = new HashMap<>();
			// Every slab's flat pairs (a pair on edge is drawn with its flat pair's model, so it gets the seam turned).
			Set<ModelIdentifier> pairs = new HashSet<>();
			for (Block block : Registries.BLOCK) {
				if (block instanceof SlabBlock) {
					for (BlockState state : block.getStateManager().getStates()) {
						if (state.contains(Slabs.AXIS) && state.get(Slabs.AXIS) != Direction.Axis.Y) {
							vertical.put(BlockModels.getModelId(state), state);
						} else if (state.get(SlabBlock.TYPE) == SlabType.DOUBLE) {
							pairs.add(BlockModels.getModelId(state));
						}
					}
				}
			}
			plugin.modifyModelAfterBake().register((model, context) -> {
				if (model == null || context.topLevelId() == null) {
					return model;
				}
				BlockState state = vertical.get(context.topLevelId());
				if (state != null) {
					return new VerticalSlabModel(model, state);
				}
				return pairs.contains(context.topLevelId()) ? new DoubleSlabModel(model) : model;
			});
			plugin.registerBlockStateResolver(MixedSlabs.MIXED_SLAB, context -> {
				UnbakedModel mixed = new MixedSlabUnbaked();
				for (BlockState state : MixedSlabs.MIXED_SLAB.getStateManager().getStates()) {
					context.setModel(state, mixed);
				}
			});
		});
	}

	private static BakedModel modelOf(BlockState state) {
		return MinecraftClient.getInstance().getBlockRenderManager().getModel(state);
	}

	/** A point or direction turned by the quarter turn that takes a slab's bottom (down) to a side (relative to the block's middle). */
	private static float[] turned(Direction side, float x, float y, float z) {
		return switch (side) {
			case NORTH -> new float[] {x, -z, y};
			case SOUTH -> new float[] {x, z, -y};
			case WEST -> new float[] {y, -x, z};
			case EAST -> new float[] {-y, x, z};
			default -> new float[] {x, y, z};
		};
	}

	@Nullable
	private static Direction turned(Direction side, @Nullable Direction face) {
		if (face == null) {
			return null;
		}
		float[] v = turned(side, face.getOffsetX(), face.getOffsetY(), face.getOffsetZ());
		return Direction.fromVector(Math.round(v[0]), Math.round(v[1]), Math.round(v[2]));
	}

	/** The quarter turn taking a slab's bottom to a side, on every quad of a model. */
	private static RenderContext.QuadTransform turning(Direction side) {
		return quad -> {
			for (int i = 0; i < 4; i++) {
				float[] p = turned(side, quad.x(i) - 0.5F, quad.y(i) - 0.5F, quad.z(i) - 0.5F);
				quad.pos(i, p[0] + 0.5F, p[1] + 0.5F, p[2] + 0.5F);
				if (quad.hasNormal(i)) {
					float[] n = turned(side, quad.normalX(i), quad.normalY(i), quad.normalZ(i));
					quad.normal(i, n[0], n[1], n[2]);
				}
			}
			Direction nominal = turned(side, quad.nominalFace());
			quad.cullFace(turned(side, quad.cullFace()));
			quad.nominalFace(nominal);
			return true;
		};
	}

	/**
	 * A slab on edge: its slab's flat model (a single slab's bottom, or the pair) turned so the bottom faces the side it
	 * fills (a pair: west or north), its top facing the open half.
	 */
	static final class VerticalSlabModel extends ForwardingBakedModel {
		private final BlockState flat;
		private final Direction side;

		VerticalSlabModel(BakedModel wrapped, BlockState state) {
			this.wrapped = wrapped;
			boolean pair = state.get(SlabBlock.TYPE) == SlabType.DOUBLE;
			this.flat = SnowCover.bare(pair ? state : state.with(SlabBlock.TYPE, SlabType.BOTTOM)).with(Slabs.AXIS, Direction.Axis.Y);
			this.side = pair ? Direction.from(state.get(Slabs.AXIS), Direction.AxisDirection.NEGATIVE) : Slabs.side(state);
		}

		@Override
		public boolean isVanillaAdapter() {
			return false;
		}

		@Override
		public void emitBlockQuads(BlockRenderView blockView, BlockState state, BlockPos pos, Supplier<Random> randomSupplier, RenderContext context) {
			context.pushTransform(turning(this.side));
			modelOf(this.flat).emitBlockQuads(blockView, this.flat, pos, randomSupplier, context);
			context.popTransform();
		}
	}

	/** A flat pair of the same slab: its own model (the whole block's, as a rule), with the seam between the halves. */
	static final class DoubleSlabModel extends ForwardingBakedModel {
		DoubleSlabModel(BakedModel wrapped) {
			this.wrapped = wrapped;
		}

		@Override
		public boolean isVanillaAdapter() {
			return false;
		}

		@Override
		public void emitBlockQuads(BlockRenderView blockView, BlockState state, BlockPos pos, Supplier<Random> randomSupplier, RenderContext context) {
			Seams.emit(Direction.Axis.Y, context, () -> super.emitBlockQuads(blockView, state, pos, randomSupplier, context));
		}
	}

	/**
	 * The seam of a pair of slabs, as smooth stone's double slab draws it: on the faces across the join, the row of pixels
	 * just past the middle (the upper half's bottom row; on edge, the east or south half's) is drawn darker, in the
	 * face's own colours. The faces are cut along the row rather than covered (no overlay to flicker), so whatever
	 * texture a resource pack gives the slab gets the seam. Faces drawn with a slab's own texture (smooth stone's
	 * "smooth_stone_slab_side", which has its seam painted in) are left as they are.
	 */
	static final class Seams {
		/** How much darker the seam row is (smooth stone's own seam row is about three quarters as bright as the rest). */
		static final float SHADE = 0.68F;
		private static final float MIDDLE = 0.5F;
		private static final float ROW = 9.0F / 16.0F;
		private static final float EPSILON = 1.0E-4F;
		private static final ThreadLocal<MeshBuilder> BUILDERS = ThreadLocal.withInitial(() -> RendererAccess.INSTANCE.getRenderer().meshBuilder());
		private static final Map<Sprite, Boolean> PAINTED = new ConcurrentHashMap<>();
		@Nullable
		private static volatile SpriteFinder finder;
		@Nullable
		private static volatile SpriteAtlasTexture finderAtlas;

		private Seams() {
		}

		/** Runs what draws a pair (or its positive half), cutting its faces across the join along the seam row. */
		static void emit(Direction.Axis axis, RenderContext context, Runnable draw) {
			MeshBuilder builder = BUILDERS.get();
			QuadEmitter out = builder.getEmitter();
			boolean[] cut = {false};
			context.pushTransform(quad -> {
				if (!cut(quad, axis, out)) {
					return true;
				}
				cut[0] = true;
				return false;
			});
			try {
				draw.run();
			} finally {
				context.popTransform();
			}
			Mesh mesh = builder.build();
			if (cut[0]) {
				mesh.outputTo(context.getEmitter());
			}
		}

		private static int along(Direction.Axis axis) {
			return switch (axis) {
				case X -> 0;
				case Y -> 1;
				case Z -> 2;
			};
		}

		/** Writes a face crossing the seam row as its pieces (the row's darker) and says so; false leaves it as it is. */
		private static boolean cut(MutableQuadView quad, Direction.Axis axis, QuadEmitter out) {
			Direction face = quad.nominalFace();
			if (face == null || face.getAxis() == axis) {
				return false;
			}
			int a = along(axis);
			float lo = Float.MAX_VALUE;
			float hi = -Float.MAX_VALUE;
			for (int i = 0; i < 4; i++) {
				lo = Math.min(lo, quad.posByIndex(i, a));
				hi = Math.max(hi, quad.posByIndex(i, a));
			}
			if (lo > ROW - EPSILON || hi < MIDDLE + EPSILON || hi - lo < EPSILON) {
				return false;
			}
			// Each corner's partner: the corner along the same edge at the face's other end on this axis.
			int[] partner = new int[4];
			for (int i = 0; i < 4; i++) {
				float c = quad.posByIndex(i, a);
				if (Math.abs(c - lo) > EPSILON && Math.abs(c - hi) > EPSILON) {
					return false;
				}
				int next = (i + 1) % 4;
				int previous = (i + 3) % 4;
				if (Math.abs(quad.posByIndex(next, a) - c) > EPSILON) {
					partner[i] = next;
				} else if (Math.abs(quad.posByIndex(previous, a) - c) > EPSILON) {
					partner[i] = previous;
				} else {
					return false;
				}
			}
			if (painted(quad)) {
				return false;
			}
			float[] cuts = {lo, Math.max(lo, MIDDLE), Math.min(hi, ROW), hi};
			for (int p = 0; p < 3; p++) {
				float from = cuts[p];
				float to = cuts[p + 1];
				if (to - from < EPSILON) {
					continue;
				}
				quad.copyTo(out);
				for (int i = 0; i < 4; i++) {
					boolean low = Math.abs(quad.posByIndex(i, a) - lo) <= EPSILON;
					int bottom = low ? i : partner[i];
					int top = low ? partner[i] : i;
					float t = ((low ? from : to) - lo) / (hi - lo);
					out.pos(i, lerp(t, quad.x(bottom), quad.x(top)), lerp(t, quad.y(bottom), quad.y(top)), lerp(t, quad.z(bottom), quad.z(top)));
					out.uv(i, lerp(t, quad.u(bottom), quad.u(top)), lerp(t, quad.v(bottom), quad.v(top)));
					if (p == 1) {
						int c = quad.color(i);
						int r = Math.round((c >> 16 & 255) * SHADE);
						int g = Math.round((c >> 8 & 255) * SHADE);
						int b = Math.round((c & 255) * SHADE);
						out.color(i, c & 0xFF000000 | r << 16 | g << 8 | b);
					}
				}
				out.emit();
			}
			return true;
		}

		private static float lerp(float t, float from, float to) {
			return from + (to - from) * t;
		}

		/** Whether the face is drawn with a slab's own texture, which paints its seam in (smooth stone's). */
		private static boolean painted(QuadView quad) {
			SpriteAtlasTexture atlas = MinecraftClient.getInstance().getBakedModelManager().getAtlas(PlayerScreenHandler.BLOCK_ATLAS_TEXTURE);
			SpriteFinder current = finder;
			if (current == null || finderAtlas != atlas) {
				current = SpriteFinder.get(atlas);
				PAINTED.clear();
				finderAtlas = atlas;
				finder = current;
			}
			Sprite sprite = current.find(quad);
			return sprite != null && PAINTED.computeIfAbsent(sprite, s -> s.getContents().getId().getPath().contains("slab"));
		}
	}

	/** Bakes the mixed slab's model (stone's particles stand for it whole: its halves' own are used where they show). */
	static final class MixedSlabUnbaked implements UnbakedModel {
		@Override
		public Collection<Identifier> getModelDependencies() {
			return List.of();
		}

		@Override
		public void setParents(Function<Identifier, UnbakedModel> modelLoader) {
		}

		@Override
		public BakedModel bake(Baker baker, Function<SpriteIdentifier, Sprite> textureGetter, ModelBakeSettings rotationContainer) {
			return new MixedSlabModel(textureGetter.apply(STONE));
		}
	}

	/**
	 * A mixed slab: each half drawn with its own model, in its own render layer, tinted by its own colours; nothing until
	 * its halves come from the server.
	 */
	static final class MixedSlabModel implements BakedModel, FabricBakedModel {
		private final Sprite particle;

		MixedSlabModel(Sprite particle) {
			this.particle = particle;
		}

		@Override
		public boolean isVanillaAdapter() {
			return false;
		}

		@Override
		public void emitBlockQuads(BlockRenderView blockView, BlockState state, BlockPos pos, Supplier<Random> randomSupplier, RenderContext context) {
			if (!(blockView.getBlockEntityRenderData(pos) instanceof MixedSlabs.Halves halves)) {
				return;
			}
			emitHalf(blockView, MixedSlabs.half(state, halves, false), pos, randomSupplier, context);
			Seams.emit(state.get(Slabs.AXIS), context, () -> emitHalf(blockView, MixedSlabs.half(state, halves, true), pos, randomSupplier, context));
		}

		private static void emitHalf(BlockRenderView blockView, BlockState half, BlockPos pos, Supplier<Random> randomSupplier, RenderContext context) {
			RenderLayer layer = RenderLayers.getBlockLayer(half);
			BlendMode blend = layer == RenderLayer.getSolid() ? null : BlendMode.fromRenderLayer(layer);
			context.pushTransform(quad -> {
				if (quad.colorIndex() != -1) {
					tint(quad, MinecraftClient.getInstance().getBlockColors().getColor(half, blockView, pos, quad.colorIndex()));
				}
				if (blend != null) {
					quad.material(RendererAccess.INSTANCE.getRenderer().materialFinder().copyFrom(quad.material()).blendMode(blend).find());
				}
				return true;
			});
			modelOf(half).emitBlockQuads(blockView, half, pos, randomSupplier, context);
			context.popTransform();
		}

		/** A half's tint put on its quad (the renderer would tint it with the mixed slab's colours, which have none). */
		private static void tint(MutableQuadView quad, int color) {
			quad.colorIndex(-1);
			if (color == -1) {
				return;
			}
			for (int i = 0; i < 4; i++) {
				int c = quad.color(i);
				int r = (c >> 16 & 255) * (color >> 16 & 255) / 255;
				int g = (c >> 8 & 255) * (color >> 8 & 255) / 255;
				int b = (c & 255) * (color & 255) / 255;
				quad.color(i, c & 0xFF000000 | r << 16 | g << 8 | b);
			}
		}

		@Override
		public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction face, Random random) {
			return List.of();
		}

		@Override
		public boolean useAmbientOcclusion() {
			return true;
		}

		@Override
		public boolean hasDepth() {
			return false;
		}

		@Override
		public boolean isSideLit() {
			return true;
		}

		@Override
		public boolean isBuiltin() {
			return false;
		}

		@Override
		public Sprite getParticleSprite() {
			return this.particle;
		}

		@Override
		public ModelTransformation getTransformation() {
			return ModelTransformation.NONE;
		}

		@Override
		public ModelOverrideList getOverrides() {
			return ModelOverrideList.EMPTY;
		}
	}
}
