package com.eternalreturn.client;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.mobs.SevenMobs;
import com.eternalreturn.mobs.entity.BleeperEntity;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.block.Blocks;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.ZombieBaseEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.ZombieEntityModel;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.EnergySwirlOverlayFeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/** Models and renderers of the seven mobs (SevenMobs); their parts come from GeneratedMobModels. */
public final class SevenMobRendering {
	public static final EntityModelLayer BLEEPER = new EntityModelLayer(EternalReturn.id("bleeper"), "main");
	public static final EntityModelLayer BLEEPER_CHARGE = new EntityModelLayer(EternalReturn.id("bleeper"), "charge");

	private SevenMobRendering() {
	}

	public static void register() {
		EntityModelLayerRegistry.registerModelLayer(BLEEPER, () -> GeneratedMobModels.bleeper(0.0F));
		EntityModelLayerRegistry.registerModelLayer(BLEEPER_CHARGE, () -> GeneratedMobModels.bleeper(2.0F));
		EntityRendererRegistry.register(SevenMobs.BLEEPER, BleeperRenderer::new);
		EntityRendererRegistry.register(SevenMobs.SPAWNERHEAD, SpawnerheadRenderer::new);
	}

	/** The Bleeper: a creeper's four legs and body, drawn tall; it walks as a creeper does. */
	public static class BleeperModel extends SinglePartEntityModel<BleeperEntity> {
		private final ModelPart root;
		private final ModelPart head;
		private final ModelPart rightHindLeg;
		private final ModelPart leftHindLeg;
		private final ModelPart rightFrontLeg;
		private final ModelPart leftFrontLeg;

		public BleeperModel(ModelPart root) {
			this.root = root;
			this.head = root.getChild("head");
			this.rightHindLeg = root.getChild("right_hind_leg");
			this.leftHindLeg = root.getChild("left_hind_leg");
			this.rightFrontLeg = root.getChild("right_front_leg");
			this.leftFrontLeg = root.getChild("left_front_leg");
		}

		@Override
		public ModelPart getPart() {
			return this.root;
		}

		@Override
		public void setAngles(BleeperEntity entity, float limbAngle, float limbDistance, float animationProgress, float headYaw, float headPitch) {
			this.head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
			this.head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
			// Longer legs take slower steps.
			float swing = limbAngle * 0.5F;
			this.leftHindLeg.pitch = MathHelper.cos(swing) * 1.1F * limbDistance;
			this.rightHindLeg.pitch = MathHelper.cos(swing + MathHelper.PI) * 1.1F * limbDistance;
			this.leftFrontLeg.pitch = MathHelper.cos(swing + MathHelper.PI) * 1.1F * limbDistance;
			this.rightFrontLeg.pitch = MathHelper.cos(swing) * 1.1F * limbDistance;
		}
	}

	/** Swells and flashes white on its fuse as a creeper does; a charged one wears the creeper's energy swirl. */
	static class BleeperRenderer extends MobEntityRenderer<BleeperEntity, BleeperModel> {
		private static final Identifier TEXTURE = EternalReturn.id("textures/entity/bleeper/bleeper.png");
		private static final Identifier SWIRL = Identifier.ofVanilla("textures/entity/creeper/creeper_armor.png");

		BleeperRenderer(EntityRendererFactory.Context ctx) {
			super(ctx, new BleeperModel(ctx.getPart(BLEEPER)), 0.5F);
			BleeperModel charge = new BleeperModel(ctx.getPart(BLEEPER_CHARGE));
			this.addFeature(new EnergySwirlOverlayFeatureRenderer<>(this) {
				@Override
				protected float getEnergySwirlX(float partialAge) {
					return partialAge * 0.01F;
				}

				@Override
				protected Identifier getEnergySwirlTexture() {
					return SWIRL;
				}

				@Override
				protected EntityModel<BleeperEntity> getEnergySwirlModel() {
					return charge;
				}
			});
		}

		@Override
		protected void scale(BleeperEntity entity, MatrixStack matrices, float tickDelta) {
			float g = entity.getClientFuseTime(tickDelta);
			float h = 1.0F + MathHelper.sin(g * 100.0F) * g * 0.01F;
			g = MathHelper.clamp(g, 0.0F, 1.0F);
			g *= g;
			g *= g;
			matrices.scale((1.0F + g * 0.4F) * h, (1.0F + g * 0.1F) / h, (1.0F + g * 0.4F) * h);
		}

		@Override
		protected float getAnimationCounter(BleeperEntity entity, float tickDelta) {
			float g = entity.getClientFuseTime(tickDelta);
			return (int) (g * 10.0F) % 2 == 0 ? 0.0F : MathHelper.clamp(g, 0.5F, 1.0F);
		}

		@Override
		public Identifier getTexture(BleeperEntity entity) {
			return TEXTURE;
		}
	}

	/**
	 * The Spawnerhead: a grimlock's body (its texture) with no head of its own; a monster spawner block (the game's own
	 * model, so resource packs draw it) sits on its neck, turning and nodding as a head would.
	 */
	static class SpawnerheadRenderer extends ZombieBaseEntityRenderer<ZombieEntity, ZombieEntityModel<ZombieEntity>> {
		private static final Identifier TEXTURE = EternalReturn.id("textures/entity/zombie/grimlock.png");

		SpawnerheadRenderer(EntityRendererFactory.Context ctx) {
			super(ctx, new ZombieEntityModel<>(ctx.getPart(EntityModelLayers.ZOMBIE)), new ZombieEntityModel<>(ctx.getPart(EntityModelLayers.ZOMBIE_INNER_ARMOR)),
					new ZombieEntityModel<>(ctx.getPart(EntityModelLayers.ZOMBIE_OUTER_ARMOR)));
			BlockRenderManager blocks = ctx.getBlockRenderManager();
			this.addFeature(new FeatureRenderer<>(this) {
				@Override
				public void render(MatrixStack matrices, VertexConsumerProvider consumers, int light, ZombieEntity entity, float limbAngle, float limbDistance,
						float tickDelta, float animationProgress, float headYaw, float headPitch) {
					if (entity.isInvisible()) {
						return;
					}
					matrices.push();
					this.getContextModel().getHead().rotate(matrices);
					matrices.translate(0.0F, -0.3125F, 0.0F);
					matrices.scale(0.625F, -0.625F, -0.625F);
					matrices.translate(-0.5F, -0.5F, -0.5F);
					blocks.renderBlockAsEntity(Blocks.SPAWNER.getDefaultState(), matrices, consumers, light, LivingEntityRenderer.getOverlay(entity, 0.0F));
					matrices.pop();
				}
			});
		}

		@Override
		public void render(ZombieEntity entity, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
			this.getModel().head.visible = false;
			this.getModel().hat.visible = false;
			super.render(entity, yaw, tickDelta, matrices, consumers, light);
		}

		@Override
		public Identifier getTexture(ZombieEntity entity) {
			return TEXTURE;
		}
	}
}
