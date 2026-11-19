package com.eternalreturn.client;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.mobs.entity.UnicornSquidEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.particle.AnimatedParticle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.SquidEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.SquidEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/**
 * The unicorn squid: vanilla's squid model and vanilla's squid texture (so a resource pack's squid applies to it too),
 * with a horn on top of its head drawn from a model and texture of its own (textures/entity/squid/unicorn_horn.png,
 * painted by tools/mobs/paint_unicorn_horn.py). Also its rainbow ink particle.
 */
public class UnicornSquidRenderer extends SquidEntityRenderer<UnicornSquidEntity> {
	public static final EntityModelLayer HORN_LAYER = new EntityModelLayer(EternalReturn.id("unicorn_squid"), "horn");
	private static final Identifier HORN_TEXTURE = EternalReturn.id("textures/entity/squid/unicorn_horn.png");

	public UnicornSquidRenderer(EntityRendererFactory.Context ctx) {
		super(ctx, new SquidEntityModel<>(ctx.getPart(EntityModelLayers.SQUID)));
		ModelPart horn = ctx.getPart(HORN_LAYER).getChild("horn");
		this.addFeature(new FeatureRenderer<>(this) {
			@Override
			public void render(MatrixStack matrices, VertexConsumerProvider consumers, int light, UnicornSquidEntity squid, float limbAngle,
					float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
				if (squid.isInvisible() && !MinecraftClient.getInstance().hasOutline(squid)) {
					return;
				}
				horn.render(matrices, consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(HORN_TEXTURE)), light, LivingEntityRenderer.getOverlay(squid, 0.0F));
			}
		});
	}

	/**
	 * Three tapering boxes on the middle of the squid's head (the top of vanilla's body box, which spans y -8 to 8 about
	 * its pivot at y 8): 3 pixels across, then 2, then 1; 8 pixels tall in all.
	 */
	public static TexturedModelData getHornModelData() {
		ModelData data = new ModelData();
		ModelPartData root = data.getRoot();
		root.addChild("horn", ModelPartBuilder.create()
				.uv(0, 0).cuboid(-1.5F, -11.0F, -1.5F, 3.0F, 3.0F, 3.0F)
				.uv(12, 0).cuboid(-1.0F, -14.0F, -1.0F, 2.0F, 3.0F, 2.0F)
				.uv(20, 0).cuboid(-0.5F, -16.0F, -0.5F, 1.0F, 2.0F, 1.0F),
				ModelTransform.pivot(0.0F, 8.0F, 0.0F));
		return TexturedModelData.of(data, 32, 16);
	}

	/** Ink as a squid's (the same sprites, spread and fade), each puff one colour of the rainbow, and floatier in air. */
	public static class RainbowInkParticle extends AnimatedParticle {
		private static final int[] COLOURS = {0xB02E26, 0xF9801D, 0xFED83D, 0x80C71F, 0x3AB3DA, 0x3C44AA, 0x8932B8, 0xC74EBD};

		RainbowInkParticle(ClientWorld world, double x, double y, double z, double vx, double vy, double vz, SpriteProvider sprites) {
			super(world, x, y, z, sprites, 0.0F);
			this.velocityMultiplier = 0.92F;
			this.scale = 0.5F;
			this.setAlpha(1.0F);
			int colour = COLOURS[this.random.nextInt(COLOURS.length)];
			this.setColor((colour >> 16 & 0xFF) / 255.0F, (colour >> 8 & 0xFF) / 255.0F, (colour & 0xFF) / 255.0F);
			this.maxAge = (int) (this.scale * 12.0F / (Math.random() * 0.8F + 0.2F));
			this.setSpriteForAge(sprites);
			this.collidesWithWorld = false;
			this.velocityX = vx;
			this.velocityY = vy;
			this.velocityZ = vz;
		}

		@Override
		public void tick() {
			super.tick();
			if (!this.dead) {
				this.setSpriteForAge(this.spriteProvider);
				if (this.age > this.maxAge / 2) {
					this.setAlpha(1.0F - ((float) this.age - this.maxAge / 2) / this.maxAge);
				}
				if (this.world.getBlockState(BlockPos.ofFloored(this.x, this.y, this.z)).isAir()) {
					this.velocityY -= 0.002F;
				}
			}
		}

		public static ParticleFactory<SimpleParticleType> factory(SpriteProvider sprites) {
			return (type, world, x, y, z, vx, vy, vz) -> new RainbowInkParticle(world, x, y, z, vx, vy, vz, sprites);
		}
	}
}
