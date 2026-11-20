package com.eternalreturn.client;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.mobs.entity.EyeballEntity;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * The eyeball: a white cube 10 pixels across (a little bigger than a player's head) with its iris painted on the front,
 * and five thin vein tendrils of three segments trailing from its back. Made in tools/models/eyeball.bbmodel (texture
 * painted by tools/mobs/paint_eyeball.py). The whole eye turns to look where its head looks (at the player it lasers),
 * bobs a pixel up and down, and its tendrils sway, faster while it charges.
 */
public class EyeballModel extends SinglePartEntityModel<EyeballEntity> {
	public static final EntityModelLayer LAYER = new EntityModelLayer(EternalReturn.id("eyeball"), "main");
	public static final Identifier TEXTURE = EternalReturn.id("textures/entity/eyeball/eyeball.png");
	/** The iris alone, drawn glowing (additively) as the laser charges. */
	public static final Identifier GLOW = EternalReturn.id("textures/entity/eyeball/eyeball_glow.png");
	/** The iris alone in its own colours, drawn faintly glowing at rest. */
	public static final Identifier GLOW_REST = EternalReturn.id("textures/entity/eyeball/eyeball_glow_rest.png");
	/** Name, pivot on the back (from the eye's middle), rest pitch and yaw in degrees, and which of the two painted sets. */
	private static final Object[][] TENDRILS = {
			{"tendril_top", 0.0F, -3.0F, 5.0F, 30.0F, 0.0F, 40},
			{"tendril_left", 3.0F, 0.0F, 5.0F, 5.0F, 30.0F, 48},
			{"tendril_right", -3.0F, 0.0F, 5.0F, 5.0F, -30.0F, 48},
			{"tendril_low_left", 1.5F, 3.0F, 5.0F, -25.0F, 15.0F, 40},
			{"tendril_low_right", -1.5F, 3.0F, 5.0F, -25.0F, -15.0F, 40}};
	/** The eye's middle, 5 pixels above the feet. */
	private static final float BODY_Y = 19.0F;
	private final ModelPart root;
	private final ModelPart body;
	/** Each tendril: root, middle and tip segments. */
	private final ModelPart[][] tendrils = new ModelPart[TENDRILS.length][];
	private final float[][] rest = new float[TENDRILS.length][];

	public EyeballModel(ModelPart root) {
		this.root = root;
		this.body = root.getChild("body");
		for (int i = 0; i < TENDRILS.length; i++) {
			String name = (String) TENDRILS[i][0];
			ModelPart base = this.body.getChild(name);
			ModelPart middle = base.getChild(name + "_2");
			this.tendrils[i] = new ModelPart[] {base, middle, middle.getChild(name + "_3")};
			this.rest[i] = new float[] {base.pitch, base.yaw};
		}
	}

	public static TexturedModelData getTexturedModelData() {
		ModelData data = new ModelData();
		ModelPartData body = data.getRoot().addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-5.0F, -5.0F, -5.0F, 10.0F, 10.0F, 10.0F),
				ModelTransform.pivot(0.0F, BODY_Y, 0.0F));
		for (Object[] tendril : TENDRILS) {
			String name = (String) tendril[0];
			int u = (Integer) tendril[6];
			ModelPartData base = body.addChild(name, ModelPartBuilder.create().uv(u, 0).cuboid(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 3.0F),
					ModelTransform.of((Float) tendril[1], (Float) tendril[2], (Float) tendril[3], (Float) tendril[4] * MathHelper.RADIANS_PER_DEGREE,
							(Float) tendril[5] * MathHelper.RADIANS_PER_DEGREE, 0.0F));
			ModelPartData middle = base.addChild(name + "_2", ModelPartBuilder.create().uv(u, 4).cuboid(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 3.0F),
					ModelTransform.pivot(0.0F, 0.0F, 3.0F));
			middle.addChild(name + "_3", ModelPartBuilder.create().uv(u, 8).cuboid(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 3.0F),
					ModelTransform.pivot(0.0F, 0.0F, 3.0F));
		}
		return TexturedModelData.of(data, 64, 32);
	}

	@Override
	public ModelPart getPart() {
		return this.root;
	}

	@Override
	public void setAngles(EyeballEntity entity, float limbAngle, float limbDistance, float animationProgress, float headYaw, float headPitch) {
		this.body.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE;
		this.body.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE;
		this.body.pivotY = BODY_Y + (entity.isAlive() ? MathHelper.sin(animationProgress * 0.1F) : 0.0F);
		// Tendrils sway like weed in a current, each a little out of step; faster and wider while it charges.
		float speed = entity.hasBeamTarget() ? 0.45F : 0.15F;
		float reach = entity.hasBeamTarget() ? 1.6F : 1.0F;
		for (int i = 0; i < this.tendrils.length; i++) {
			float t = animationProgress * speed + i * 1.7F;
			ModelPart[] segments = this.tendrils[i];
			segments[0].pitch = this.rest[i][0] + MathHelper.sin(t) * 0.12F * reach;
			segments[0].yaw = this.rest[i][1] + MathHelper.cos(t * 0.8F) * 0.12F * reach;
			segments[1].pitch = MathHelper.sin(t - 0.9F) * 0.25F * reach;
			segments[1].yaw = MathHelper.cos(t * 0.8F - 0.9F) * 0.2F * reach;
			segments[2].pitch = MathHelper.sin(t - 1.8F) * 0.35F * reach;
			segments[2].yaw = MathHelper.cos(t * 0.8F - 1.8F) * 0.3F * reach;
		}
	}
}
