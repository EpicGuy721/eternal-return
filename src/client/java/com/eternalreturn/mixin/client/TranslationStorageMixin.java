package com.eternalreturn.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.resource.language.TranslationStorage;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.Language;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Names this mod gives other mods' blocks and items (assets/eternalreturn/lang_overrides/<language>.json), read after every
 * language file: each mod's resources are their own pack, ordered by mod id, so a line in our own language file loses to a
 * mod named after "eternalreturn" (Vanilla Backport's wildflowers, here bushy wildflowers).
 */
@Mixin(TranslationStorage.class)
public abstract class TranslationStorageMixin {
	@ModifyArg(method = "load(Lnet/minecraft/resource/ResourceManager;Ljava/util/List;Z)Lnet/minecraft/client/resource/language/TranslationStorage;",
			at = @At(value = "INVOKE", target = "Lcom/google/common/collect/ImmutableMap;copyOf(Ljava/util/Map;)Lcom/google/common/collect/ImmutableMap;"))
	private static Map<String, String> eternalreturn$overrides(Map<String, String> translations,
			@Local(argsOnly = true) ResourceManager manager, @Local(argsOnly = true) List<String> languages) {
		for (String language : languages) {
			Identifier id = Identifier.of("eternalreturn", String.format(Locale.ROOT, "lang_overrides/%s.json", language));
			for (Resource resource : manager.getAllResources(id)) {
				try (InputStream in = resource.getInputStream()) {
					Language.load(in, translations::put);
				} catch (Exception ignored) {
				}
			}
		}
		translations.remove("_comment");
		return translations;
	}
}
