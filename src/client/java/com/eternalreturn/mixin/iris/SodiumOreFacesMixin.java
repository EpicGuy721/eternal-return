package com.eternalreturn.mixin.iris;

import com.eternalreturn.client.compat.ShaderOreFaces;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
import net.caffeinemc.mods.sodium.client.render.frapi.mesh.MutableQuadViewImpl;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Under an Iris shader pack, this mod's two-layer ores give their host stone faces shader id 0 and keep the ore's id
 * on the ore spot faces, so a pack's ore glow and coloured light only see the spots (ShaderOreFaces); and the snow
 * logged in a block (a snowy plant) gets snow layers' id, so it lies still while a pack waves the plant. Applied only
 * when Sodium and Iris are installed and the methods are still there (IrisMixinPlugin).
 */
@Mixin(value = BlockRenderer.class, remap = false)
public abstract class SodiumOreFacesMixin {
	@Unique
	private boolean eternalreturn$twoLayer;

	@Unique
	private boolean eternalreturn$snowy;

	@Inject(method = "renderModel", at = @At("HEAD"), remap = false)
	private void eternalreturn$startBlock(BakedModel model, BlockState state, BlockPos pos, BlockPos origin, CallbackInfo ci) {
		this.eternalreturn$twoLayer = ShaderOreFaces.isTwoLayer(state.getBlock());
		this.eternalreturn$snowy = com.eternalreturn.blocks.SnowCover.marked(state);
	}

	@Inject(method = "renderModel", at = @At("TAIL"), remap = false)
	private void eternalreturn$endBlock(BakedModel model, BlockState state, BlockPos pos, BlockPos origin, CallbackInfo ci) {
		if (this.eternalreturn$twoLayer || this.eternalreturn$snowy) {
			ShaderOreFaces.restore(this);
			this.eternalreturn$twoLayer = false;
			this.eternalreturn$snowy = false;
		}
	}

	@Inject(method = "bufferQuad", at = @At("HEAD"), remap = false)
	private void eternalreturn$face(MutableQuadViewImpl quad, float[] brightness, Material material, CallbackInfo ci) {
		if (this.eternalreturn$snowy) {
			if (ShaderOreFaces.isSnow(quad.cachedSprite())) {
				ShaderOreFaces.override(this, ShaderOreFaces.snowId());
			} else {
				ShaderOreFaces.restore(this);
			}
			return;
		}
		if (!this.eternalreturn$twoLayer) {
			return;
		}
		if (ShaderOreFaces.isOreSpots(quad.cachedSprite())) {
			ShaderOreFaces.restore(this);
		} else {
			ShaderOreFaces.override(this, 0);
		}
	}
}
