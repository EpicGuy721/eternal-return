package com.eternalreturn.client;

import com.eternalreturn.EternalReturn;
import net.minecraft.client.render.entity.CreeperEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.util.Identifier;

/**
 * A weeper: vanilla's creeper model, swelling and charged glow, with its own grey skin and great eye (painted by
 * tools/mobs/paint_weeper.py to the creeper's layout).
 */
public class WeeperRenderer extends CreeperEntityRenderer {
	private static final Identifier TEXTURE = EternalReturn.id("textures/entity/weeper.png");

	public WeeperRenderer(EntityRendererFactory.Context context) {
		super(context);
	}

	@Override
	public Identifier getTexture(CreeperEntity creeper) {
		return TEXTURE;
	}
}
