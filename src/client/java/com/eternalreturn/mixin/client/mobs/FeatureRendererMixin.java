package com.eternalreturn.mixin.client.mobs;

import com.eternalreturn.client.LoungeRendering;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A lounging monster's second layers sit with it (LoungeRendering). The layers drawn with a model of their own (a drowned's
 * outer layer, a stray's, bogged's or parched's clothes, a slime's outside) pose that model afresh before drawing it, so
 * the sitting pose given to the mob's main model never reached them: the layer stood up out of the sitting body. The
 * sitting pose is given to that model too, right after it is posed. Armour already copies the main model's pose.
 */
@Mixin(FeatureRenderer.class)
public abstract class FeatureRendererMixin {
	@Inject(method = "render(Lnet/minecraft/client/render/entity/model/EntityModel;Lnet/minecraft/client/render/entity/model/EntityModel;Lnet/minecraft/util/Identifier;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/entity/LivingEntity;FFFFFFI)V",
			at = @At(value = "INVOKE", shift = At.Shift.AFTER,
					target = "Lnet/minecraft/client/render/entity/model/EntityModel;setAngles(Lnet/minecraft/entity/Entity;FFFFF)V"))
	private static <T extends LivingEntity> void eternalreturn$layerSitsToo(EntityModel<T> contextModel, EntityModel<T> model, Identifier texture,
			MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, T entity, float limbAngle, float limbDistance, float age, float headYaw,
			float headPitch, float tickDelta, int color, CallbackInfo ci) {
		LoungeRendering.pose(entity, model, age);
	}
}
