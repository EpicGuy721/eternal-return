package com.eternalreturn.client;

import com.eternalreturn.EternalReturn;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Vanilla Backport (optional) keeps nearly all its textures at the paths vanilla gives them in later versions, so resource
 * packs made for those versions (Golden Days) reach them. The harness on a happy ghast is the exception: it reads
 * textures/entity/ghast/harness/, where vanilla has textures/entity/equipment/happy_ghast_body/. This sends it to the
 * vanilla path whenever a pack has the texture there, and leaves Vanilla Backport's own art otherwise
 * (GhastHarnessTextureMixin).
 */
public final class VanillaBackportTextures {
	private static final String BACKPORT = "textures/entity/ghast/harness/";
	private static final String VANILLA = "textures/entity/equipment/happy_ghast_body/";
	private static final Map<Identifier, Identifier> CHOSEN = new ConcurrentHashMap<>();

	private VanillaBackportTextures() {
	}

	public static void register() {
		ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public Identifier getFabricId() {
				return EternalReturn.id("vanillabackport_textures");
			}

			@Override
			public void reload(ResourceManager manager) {
				CHOSEN.clear();
			}
		});
	}

	/** The harness texture to draw: the vanilla path's if a pack has one there, otherwise Vanilla Backport's. */
	public static Identifier harness(Identifier texture) {
		if (!texture.getPath().startsWith(BACKPORT)) {
			return texture;
		}
		return CHOSEN.computeIfAbsent(texture, original -> {
			Identifier vanilla = Identifier.of(original.getNamespace(), VANILLA + original.getPath().substring(BACKPORT.length()));
			return MinecraftClient.getInstance().getResourceManager().getResource(vanilla).isPresent() ? vanilla : original;
		});
	}
}
