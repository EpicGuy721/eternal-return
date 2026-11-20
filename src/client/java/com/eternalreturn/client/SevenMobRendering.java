package com.eternalreturn.client;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.mobs.SevenMobs;
import com.eternalreturn.mobs.entity.AngelEntity;
import com.eternalreturn.mobs.entity.BleeperEntity;
import com.eternalreturn.mobs.entity.ValkyrieEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.model.ModelWithArms;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.Arm;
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
	public static final EntityModelLayer VALKYRIE = new EntityModelLayer(EternalReturn.id("valkyrie"), "main");
	public static final EntityModelLayer ANGEL_WINGS = new EntityModelLayer(EternalReturn.id("angel"), "wings");
	public static final EntityModelLayer ROBOT = new EntityModelLayer(EternalReturn.id("robot"), "main");
	public static final EntityModelLayer ROBOT_FIELD = new EntityModelLayer(EternalReturn.id("robot"), "field");

	private SevenMobRendering() {
	}

	public static void register() {
		CompositeMobTextures.register();
		EntityModelLayerRegistry.registerModelLayer(BLEEPER, () -> GeneratedMobModels.bleeper(0.0F));
		EntityModelLayerRegistry.registerModelLayer(BLEEPER_CHARGE, () -> GeneratedMobModels.bleeper(2.0F));
		EntityRendererRegistry.register(SevenMobs.BLEEPER, BleeperRenderer::new);
		EntityRendererRegistry.register(SevenMobs.SPAWNERHEAD, SpawnerheadRenderer::new);
		EntityModelLayerRegistry.registerModelLayer(VALKYRIE, () -> GeneratedMobModels.valkyrie(0.0F));
		EntityRendererRegistry.register(SevenMobs.VALKYRIE, ValkyrieRenderer::new);
		EntityModelLayerRegistry.registerModelLayer(ANGEL_WINGS, () -> GeneratedMobModels.angelWings(0.0F));
		EntityRendererRegistry.register(SevenMobs.ANGEL, AngelRenderer::new);
		EntityRendererRegistry.register(SevenMobs.OBSIDIAN_GOLEM, ObsidianGolemRenderer::new);
		EntityRendererRegistry.register(SevenMobs.PSYKER, PsykerRenderer::new);
		EntityModelLayerRegistry.registerModelLayer(ROBOT, () -> GeneratedMobModels.robot(0.0F));
		EntityModelLayerRegistry.registerModelLayer(ROBOT_FIELD, () -> GeneratedMobModels.robot(1.5F));
		EntityRendererRegistry.register(SevenMobs.ROBOT, RobotRenderer::new);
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

	/**
	 * The Valkyrie: head, robe, arms, wings beating (faster in a dive, the wings swept back). Both hands hold the mace
	 * forward; diving, she lifts it over her head to bring it down.
	 */
	public static class ValkyrieModel extends SinglePartEntityModel<ValkyrieEntity> implements ModelWithArms {
		private final ModelPart root;
		private final ModelPart head;
		private final ModelPart skirt;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart rightWing;
		private final ModelPart leftWing;

		public ValkyrieModel(ModelPart root) {
			this.root = root;
			this.head = root.getChild("head");
			this.skirt = root.getChild("skirt");
			this.rightArm = root.getChild("right_arm");
			this.leftArm = root.getChild("left_arm");
			this.rightWing = root.getChild("right_wing");
			this.leftWing = root.getChild("left_wing");
		}

		@Override
		public ModelPart getPart() {
			return this.root;
		}

		@Override
		public void setAngles(ValkyrieEntity entity, float limbAngle, float limbDistance, float animationProgress, float headYaw, float headPitch) {
			this.head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
			this.head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
			boolean diving = entity.isDiving();
			float beat = MathHelper.cos(animationProgress * (diving ? 1.4F : 0.6F)) * (diving ? 0.15F : 0.45F);
			// Spread out sideways and a little back; diving, swept back along the body.
			float sweep = diving ? 1.2F : 0.45F;
			this.rightWing.yaw = sweep + beat;
			this.leftWing.yaw = -sweep - beat;
			this.rightWing.pitch = this.leftWing.pitch = diving ? 0.3F : 0.1F;
			this.skirt.pitch = diving ? -0.35F : 0.1F + MathHelper.cos(animationProgress * 0.1F) * 0.05F;
			if (diving) {
				this.rightArm.pitch = this.leftArm.pitch = -MathHelper.PI + 0.3F;
				this.rightArm.yaw = -0.15F;
				this.leftArm.yaw = 0.15F;
			} else {
				this.rightArm.pitch = this.leftArm.pitch = -0.9F + MathHelper.cos(animationProgress * 0.1F) * 0.05F;
				this.rightArm.yaw = 0.35F;
				this.leftArm.yaw = -0.35F;
			}
		}

		@Override
		public void setArmAngle(Arm arm, MatrixStack matrices) {
			(arm == Arm.LEFT ? this.leftArm : this.rightArm).rotate(matrices);
		}
	}

	static class ValkyrieRenderer extends MobEntityRenderer<ValkyrieEntity, ValkyrieModel> {
		private static final Identifier TEXTURE = EternalReturn.id("textures/entity/valkyrie/valkyrie.png");

		ValkyrieRenderer(EntityRendererFactory.Context ctx) {
			super(ctx, new ValkyrieModel(ctx.getPart(VALKYRIE)), 0.4F);
			this.addFeature(new HeldItemFeatureRenderer<>(this, ctx.getHeldItemRenderer()));
		}

		@Override
		public Identifier getTexture(ValkyrieEntity entity) {
			return TEXTURE;
		}
	}

	/**
	 * The Angel: the player model (its skin in the player layout) and its sword in hand, wings at its back (beating while
	 * it flies, folded more on the ground) and a halo over its head, drawn at full brightness.
	 */
	static class AngelRenderer extends BipedEntityRenderer<AngelEntity, PlayerEntityModel<AngelEntity>> {
		private static final Identifier TEXTURE = EternalReturn.id("textures/entity/angel/angel.png");
		private static final Identifier WINGS = EternalReturn.id("textures/entity/angel/angel_wings.png");

		AngelRenderer(EntityRendererFactory.Context ctx) {
			super(ctx, new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER), false), 0.5F);
			ModelPart wings = ctx.getPart(ANGEL_WINGS);
			ModelPart rightWing = wings.getChild("right_wing");
			ModelPart leftWing = wings.getChild("left_wing");
			ModelPart halo = wings.getChild("halo");
			float rightYaw = rightWing.yaw;
			float leftYaw = leftWing.yaw;
			this.addFeature(new FeatureRenderer<>(this) {
				@Override
				public void render(MatrixStack matrices, VertexConsumerProvider consumers, int light, AngelEntity entity, float limbAngle, float limbDistance,
						float tickDelta, float animationProgress, float headYaw, float headPitch) {
					if (entity.isInvisible()) {
						return;
					}
					var buffer = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(WINGS));
					int overlay = LivingEntityRenderer.getOverlay(entity, 0.0F);
					boolean flying = !entity.isOnGround();
					float beat = MathHelper.cos(animationProgress * (flying ? 0.5F : 0.12F)) * (flying ? 0.45F : 0.08F);
					rightWing.yaw = rightYaw - (flying ? 0.35F : -0.25F) - beat;
					leftWing.yaw = leftYaw + (flying ? 0.35F : -0.25F) + beat;
					matrices.push();
					this.getContextModel().body.rotate(matrices);
					rightWing.render(matrices, buffer, light, overlay);
					leftWing.render(matrices, buffer, light, overlay);
					matrices.pop();
					matrices.push();
					this.getContextModel().head.rotate(matrices);
					halo.render(matrices, buffer, LightmapTextureManager.MAX_LIGHT_COORDINATE, overlay);
					matrices.pop();
				}
			});
		}

		@Override
		public Identifier getTexture(AngelEntity entity) {
			return TEXTURE;
		}
	}

	/**
	 * The obsidian golem: the iron golem's model, animations and cracks as it is hurt, made of the resource pack's own
	 * obsidian with its face drawn on (CompositeMobTextures); its eyes glow.
	 */
	static class ObsidianGolemRenderer extends net.minecraft.client.render.entity.IronGolemEntityRenderer {
		private static final RenderLayer EYES = RenderLayer.getEyes(EternalReturn.id("textures/entity/obsidian_golem/obsidian_golem_eyes.png"));

		ObsidianGolemRenderer(EntityRendererFactory.Context ctx) {
			super(ctx);
			this.addFeature(new net.minecraft.client.render.entity.feature.EyesFeatureRenderer<>(this) {
				@Override
				public RenderLayer getEyesTexture() {
					return EYES;
				}
			});
		}

		@Override
		public Identifier getTexture(net.minecraft.entity.passive.IronGolemEntity entity) {
			return CompositeMobTextures.OBSIDIAN_GOLEM;
		}
	}

	/**
	 * The Psyker: the illager model with the evoker's poses (arms raised as it casts), drawn on the resource pack's own
	 * evoker (so its face and build match every other illager) in its violet robe and hood (CompositeMobTextures).
	 */
	static class PsykerRenderer extends net.minecraft.client.render.entity.EvokerEntityRenderer<com.eternalreturn.mobs.entity.PsykerEntity> {
		PsykerRenderer(EntityRendererFactory.Context ctx) {
			super(ctx);
			// Its hood is the model's hat layer, which the illager model hides unless asked (as the illusioner's renderer does).
			this.model.getHat().visible = true;
		}

		@Override
		public Identifier getTexture(com.eternalreturn.mobs.entity.PsykerEntity entity) {
			return CompositeMobTextures.PSYKER;
		}
	}

	/** The Robot: stiff steps from the hip, the blaster held out along its gaze while it fights. */
	public static class RobotModel extends SinglePartEntityModel<com.eternalreturn.mobs.entity.RobotEntity> implements ModelWithArms {
		private final ModelPart root;
		private final ModelPart head;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private final ModelPart rightLeg;
		private final ModelPart leftLeg;

		public RobotModel(ModelPart root) {
			this.root = root;
			this.head = root.getChild("head");
			this.rightArm = root.getChild("right_arm");
			this.leftArm = root.getChild("left_arm");
			this.rightLeg = root.getChild("right_leg");
			this.leftLeg = root.getChild("left_leg");
		}

		@Override
		public ModelPart getPart() {
			return this.root;
		}

		@Override
		public void setAngles(com.eternalreturn.mobs.entity.RobotEntity entity, float limbAngle, float limbDistance, float animationProgress, float headYaw,
				float headPitch) {
			this.head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
			this.head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
			float step = MathHelper.cos(limbAngle * 0.6662F) * 0.9F * limbDistance;
			this.rightLeg.pitch = step;
			this.leftLeg.pitch = -step;
			this.leftArm.pitch = step * 0.6F;
			this.leftArm.yaw = 0.0F;
			if (entity.isAttacking()) {
				this.rightArm.pitch = -MathHelper.HALF_PI + this.head.pitch;
				this.rightArm.yaw = this.head.yaw - 0.1F;
			} else {
				this.rightArm.pitch = -step * 0.6F;
				this.rightArm.yaw = 0.0F;
			}
		}

		@Override
		public void setArmAngle(Arm arm, MatrixStack matrices) {
			(arm == Arm.LEFT ? this.leftArm : this.rightArm).rotate(matrices);
		}
	}

	/** The Robot, its blaster in hand, and its force field (the charged creeper's swirl, round the robot's shape) while it is up. */
	static class RobotRenderer extends MobEntityRenderer<com.eternalreturn.mobs.entity.RobotEntity, RobotModel> {
		private static final Identifier TEXTURE = EternalReturn.id("textures/entity/robot/robot.png");
		private static final Identifier FIELD = Identifier.ofVanilla("textures/entity/creeper/creeper_armor.png");

		RobotRenderer(EntityRendererFactory.Context ctx) {
			super(ctx, new RobotModel(ctx.getPart(ROBOT)), 0.5F);
			this.addFeature(new HeldItemFeatureRenderer<>(this, ctx.getHeldItemRenderer()));
			RobotModel field = new RobotModel(ctx.getPart(ROBOT_FIELD));
			this.addFeature(new EnergySwirlOverlayFeatureRenderer<>(this) {
				@Override
				protected float getEnergySwirlX(float partialAge) {
					return partialAge * 0.02F;
				}

				@Override
				protected Identifier getEnergySwirlTexture() {
					return FIELD;
				}

				@Override
				protected EntityModel<com.eternalreturn.mobs.entity.RobotEntity> getEnergySwirlModel() {
					return field;
				}
			});
		}

		@Override
		public Identifier getTexture(com.eternalreturn.mobs.entity.RobotEntity entity) {
			return TEXTURE;
		}
	}
}
