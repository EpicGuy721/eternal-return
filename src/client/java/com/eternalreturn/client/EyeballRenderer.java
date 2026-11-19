package com.eternalreturn.client;

import com.eternalreturn.mobs.entity.EyeballEntity;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * The eyeball (EyeballModel) and its laser, drawn as the guardian's beam is (GuardianBeam) from its iris to its target,
 * deep violet when it locks on and burning red when it fires. Its iris glows faintly blue in the dark, and burning red as
 * it charges (EyeballModel.GLOW_REST and GLOW, drawn like a spider's eyes). It dies its own way: instead of toppling over, it spins
 * faster and faster as it squashes flat, then pops (EyeballEntity.updatePostDeath).
 */
public class EyeballRenderer extends MobEntityRenderer<EyeballEntity, EyeballModel> {
	public EyeballRenderer(EntityRendererFactory.Context ctx) {
		super(ctx, new EyeballModel(ctx.getPart(EyeballModel.LAYER)), 0.3F);
		this.addFeature(new Glow(this));
	}

	@Override
	public Identifier getTexture(EyeballEntity entity) {
		return EyeballModel.TEXTURE;
	}

	@Override
	protected void setupTransforms(EyeballEntity entity, MatrixStack matrices, float animationProgress, float bodyYaw, float tickDelta, float scale) {
		if (entity.deathTime <= 0) {
			super.setupTransforms(entity, matrices, animationProgress, bodyYaw, tickDelta, scale);
			return;
		}
		float dying = MathHelper.clamp((entity.deathTime + tickDelta - 1.0F) / (EyeballEntity.DEATH_TICKS - 1), 0.0F, 1.0F);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - bodyYaw + dying * dying * 720.0F));
		matrices.scale(1.0F + dying * 0.35F, 1.0F - dying * 0.6F, 1.0F + dying * 0.35F);
	}

	@Override
	public boolean shouldRender(EyeballEntity entity, Frustum frustum, double x, double y, double z) {
		if (super.shouldRender(entity, frustum, x, y, z)) {
			return true;
		}
		LivingEntity target = entity.getBeamTarget();
		return target != null && GuardianBeam.visible(entity, target, frustum);
	}

	@Override
	public void render(EyeballEntity entity, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		super.render(entity, yaw, tickDelta, matrices, consumers, light);
		LivingEntity target = entity.getBeamTarget();
		if (target == null || !entity.isAlive()) {
			return;
		}
		float heat = entity.getBeamProgress(tickDelta);
		heat *= heat;
		GuardianBeam.draw(entity, target, entity.getBeamTicks() + tickDelta, tickDelta, 90 + (int) (heat * 165.0F), 30 + (int) (heat * 40.0F),
				170 - (int) (heat * 120.0F), matrices, consumers);
	}

	/** The iris's glow: faintly, in its own blue, at rest; burning red, brighter and brighter, as the beam charges. */
	static class Glow extends FeatureRenderer<EyeballEntity, EyeballModel> {
		private static final RenderLayer CHARGE = RenderLayer.getEyes(EyeballModel.GLOW);
		private static final RenderLayer REST = RenderLayer.getEyes(EyeballModel.GLOW_REST);

		Glow(FeatureRendererContext<EyeballEntity, EyeballModel> context) {
			super(context);
		}

		@Override
		public void render(MatrixStack matrices, VertexConsumerProvider consumers, int light, EyeballEntity entity, float limbAngle, float limbDistance,
				float tickDelta, float animationProgress, float headYaw, float headPitch) {
			if (!entity.isAlive()) {
				return;
			}
			boolean charging = entity.hasBeamTarget();
			float glow = charging ? 0.2F + 0.8F * entity.getBeamProgress(tickDelta) : 0.35F;
			int value = (int) (glow * 255.0F);
			this.getContextModel().render(matrices, consumers.getBuffer(charging ? CHARGE : REST), 0xF00000, OverlayTexture.DEFAULT_UV,
					ColorHelper.Argb.getArgb(255, value, value, value));
		}
	}
}
