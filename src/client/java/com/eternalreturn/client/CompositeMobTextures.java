package com.eternalreturn.client;

import com.eternalreturn.EternalReturn;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.util.Optional;

/**
 * Mob textures made in game from the resource pack in use, so they always match it (whatever pack draws the
 * illagers and the blocks), redone at every resource reload:
 * - the Psyker: the pack's evoker texture (the face, shirt and legs every illager shares) with its own clothes drawn
 *   over it (textures/entity/psyker/psyker_overlay.png, transparent elsewhere);
 * - the obsidian golem: the pack's obsidian block (its first frame) laid over every face of vanilla's iron golem model,
 *   each face starting at the block's corner, at the block texture's resolution, with its face drawn over it
 *   (textures/entity/obsidian_golem/obsidian_golem_overlay.png).
 * An overlay painted at 16 pixels a block is scaled up (each pixel repeated) to a higher-resolution base.
 */
public final class CompositeMobTextures implements SimpleSynchronousResourceReloadListener {
	public static final Identifier PSYKER = EternalReturn.id("dynamic/psyker");
	public static final Identifier OBSIDIAN_GOLEM = EternalReturn.id("dynamic/obsidian_golem");
	private static final Identifier EVOKER = Identifier.ofVanilla("textures/entity/illager/evoker.png");
	private static final Identifier OBSIDIAN = Identifier.ofVanilla("textures/block/obsidian.png");
	private static final Identifier PSYKER_OVERLAY = EternalReturn.id("textures/entity/psyker/psyker_overlay.png");
	private static final Identifier GOLEM_OVERLAY = EternalReturn.id("textures/entity/obsidian_golem/obsidian_golem_overlay.png");
	/** Vanilla's iron golem model (IronGolemEntityModel): each cube's texture offset and size, on its 128x128 texture. */
	private static final int[][] GOLEM_CUBES = {
			{0, 0, 8, 10, 8}, {24, 0, 2, 4, 2}, {0, 40, 18, 12, 11}, {0, 70, 9, 5, 6}, {60, 21, 4, 30, 6}, {60, 58, 4, 30, 6}, {37, 0, 6, 16, 5}, {60, 0, 6, 16, 5}};

	public static void register() {
		ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new CompositeMobTextures());
	}

	@Override
	public Identifier getFabricId() {
		return EternalReturn.id("composite_mob_textures");
	}

	@Override
	public void reload(ResourceManager manager) {
		NativeImage psyker = psyker(manager);
		if (psyker != null) {
			MinecraftClient.getInstance().getTextureManager().registerTexture(PSYKER, new NativeImageBackedTexture(psyker));
		}
		NativeImage golem = golem(manager);
		if (golem != null) {
			MinecraftClient.getInstance().getTextureManager().registerTexture(OBSIDIAN_GOLEM, new NativeImageBackedTexture(golem));
		}
	}

	@Nullable
	private static NativeImage read(ResourceManager manager, Identifier id) {
		Optional<Resource> resource = manager.getResource(id);
		if (resource.isEmpty()) {
			return null;
		}
		try (InputStream in = resource.get().getInputStream()) {
			return NativeImage.read(in);
		} catch (Exception e) {
			EternalReturn.LOGGER.warn("Couldn't read {} for a mob texture: {}", id, e.toString());
			return null;
		}
	}

	/** Draws every opaque pixel of the overlay over the base, the overlay scaled to the base's size. */
	private static void overlay(NativeImage base, @Nullable NativeImage overlay) {
		if (overlay == null) {
			return;
		}
		for (int y = 0; y < base.getHeight(); y++) {
			for (int x = 0; x < base.getWidth(); x++) {
				int color = overlay.getColor(x * overlay.getWidth() / base.getWidth(), y * overlay.getHeight() / base.getHeight());
				if ((color >>> 24) != 0) {
					base.setColor(x, y, color);
				}
			}
		}
	}

	@Nullable
	private static NativeImage psyker(ResourceManager manager) {
		NativeImage base = read(manager, EVOKER);
		NativeImage clothes = read(manager, PSYKER_OVERLAY);
		if (base == null) {
			return clothes;
		}
		overlay(base, clothes);
		if (clothes != null) {
			clothes.close();
		}
		return base;
	}

	@Nullable
	private static NativeImage golem(ResourceManager manager) {
		NativeImage block = read(manager, OBSIDIAN);
		NativeImage face = read(manager, GOLEM_OVERLAY);
		if (block == null) {
			return face;
		}
		// An animated block texture is its frames stacked: the first square is the first frame.
		int tile = block.getWidth();
		int scale = Math.max(1, tile / 16);
		NativeImage golem = new NativeImage(128 * scale, 128 * scale, true);
		for (int[] cube : GOLEM_CUBES) {
			int u = cube[0];
			int v = cube[1];
			int w = cube[2];
			int h = cube[3];
			int d = cube[4];
			int[][] faces = {{u + d, v, w, d}, {u + d + w, v, w, d}, {u, v + d, d, h}, {u + d, v + d, w, h}, {u + d + w, v + d, d, h}, {u + 2 * d + w, v + d, w, h}};
			for (int[] f : faces) {
				for (int y = 0; y < f[3] * scale; y++) {
					for (int x = 0; x < f[2] * scale; x++) {
						golem.setColor(f[0] * scale + x, f[1] * scale + y, block.getColor(x % tile, y % Math.min(tile, block.getHeight())));
					}
				}
			}
		}
		block.close();
		overlay(golem, face);
		if (face != null) {
			face.close();
		}
		return golem;
	}
}
