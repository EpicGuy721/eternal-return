package com.eternalreturn.client;

import net.minecraft.block.Block;
import com.eternalreturn.logic.EnchantCaps;
import com.eternalreturn.logic.EnchantLevels;
import com.eternalreturn.logic.InherentEnchantments;
import com.eternalreturn.mobs.ModEntities;
import com.eternalreturn.survival.ArmorWeight;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class EternalReturnClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(ModEntities.ZOMBIE_HOOK, ZombieHookEntityRenderer::new);
		EntityRendererRegistry.register(ModEntities.WEB, net.minecraft.client.render.entity.FlyingItemEntityRenderer::new);
		EntityRendererRegistry.register(ModEntities.DYNAMITE, net.minecraft.client.render.entity.FlyingItemEntityRenderer::new);
		ForestRendering.register();
		// Chunk sections drawn while ColorLight (optional) was still lighting them, drawn again once it is done.
		com.eternalreturn.client.compat.ColorLightRebuilds.register();
		NewMobRendering.register();
		net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(EyeballModel.LAYER, EyeballModel::getTexturedModelData);
		EntityRendererRegistry.register(com.eternalreturn.mobs.Eyeballs.EYEBALL, EyeballRenderer::new);
		HardenedBlockModels.register();
		OreVariantRendering.register();
		FrameModels.register();
		SlabModels.register();
		// Before SnowModels: a snowy flower's snow wraps the turned flower, so the snow itself isn't turned.
		FlowerModels.register();
		// After SlabModels: the snow is drawn on a vertical slab as turned.
		SnowModels.register();
		// Vanilla Backport's copper chests as full blocks when Nostalgic Tweaks draws them the old way (optional mods).
		OldCopperChests.register();
		SevenMobRendering.register();
		ClientSnow.register();
		GaleStepClient.register();
		SpearClient.register();
		SwimKeyClient.register();
		DamageNumbers.register();
		com.eternalreturn.client.weather.ClientWeather.register();
		com.eternalreturn.client.weather.WindClient.register();
		com.eternalreturn.client.climate.ClientFog.register();
		com.eternalreturn.client.personality.ClientPersonality.register();
		// Icicles and ice crystals: cross models with see-through pixels.
		net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlocks(net.minecraft.client.render.RenderLayer.getCutout(),
				com.eternalreturn.blocks.IceBlocks.ICICLE, com.eternalreturn.blocks.IceBlocks.ICE_CRYSTAL, com.eternalreturn.blocks.CactusArms.CACTUS_ARM);
		// The wood ladders (WoodVariants): cutout, as vanilla's.
		com.eternalreturn.blocks.WoodVariants.LADDERS.forEach(block -> net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(block,
				net.minecraft.client.render.RenderLayer.getCutout()));
		// The foliage (Foliage): cutout; the bush takes the grass colour (its item the plains' grass colour).
		com.eternalreturn.blocks.Foliage.all().forEach(block -> net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(block,
				net.minecraft.client.render.RenderLayer.getCutout()));
		net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.BLOCK.register((state, world, pos, tintIndex) -> world != null && pos != null
				? net.minecraft.client.color.world.BiomeColors.getGrassColor(world, pos) : net.minecraft.world.biome.GrassColors.getDefaultColor(),
				com.eternalreturn.blocks.Foliage.BUSH);
		// The flowerbeds' stems (tint 1, vanilla's pink petals stem texture) take the grass colour; the flowers keep theirs.
		net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.BLOCK.register((state, world, pos, tintIndex) -> tintIndex != 1 ? -1
				: world != null && pos != null ? net.minecraft.client.color.world.BiomeColors.getGrassColor(world, pos)
				: net.minecraft.world.biome.GrassColors.getDefaultColor(),
				com.eternalreturn.blocks.Foliage.flowerbeds().toArray(net.minecraft.block.Block[]::new));
		net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.ITEM.register((stack, tintIndex) -> tintIndex == 0
				? 0xFF000000 | net.minecraft.world.biome.GrassColors.getColor(0.5, 1.0) : -1, com.eternalreturn.blocks.Foliage.BUSH);
		// Autumn leaves (AutumnLeaves): vanilla's birch and oak leaf textures tinted gold and red, cutout like vanilla's leaves.
		net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlocks(net.minecraft.client.render.RenderLayer.getCutoutMipped(),
				com.eternalreturn.blocks.AutumnLeaves.all().toArray(Block[]::new));
		net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.BLOCK.register((state, world, pos, tintIndex) ->
				com.eternalreturn.blocks.AutumnLeaves.colour(state.getBlock(), pos), com.eternalreturn.blocks.AutumnLeaves.all().toArray(Block[]::new));
		net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.ITEM.register((stack, tintIndex) -> 0xFF000000
				| com.eternalreturn.blocks.AutumnLeaves.colour(((net.minecraft.item.BlockItem) stack.getItem()).getBlock(), null),
				com.eternalreturn.blocks.AutumnLeaves.all().toArray(Block[]::new));
		// Stone dripstone and the cave mushrooms: cutout too; the mushroom gas is drawn only by its particles.
		com.eternalreturn.blocks.StoneDripstones.all().values().forEach(block -> net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(block,
				net.minecraft.client.render.RenderLayer.getCutout()));
		net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlocks(net.minecraft.client.render.RenderLayer.getCutout(),
				com.eternalreturn.blocks.CaveMushrooms.PURPLE_MUSHROOM, com.eternalreturn.blocks.CaveMushrooms.PUFFED_PURPLE_MUSHROOM,
				com.eternalreturn.blocks.CaveMushrooms.BLUE_MUSHROOM, com.eternalreturn.blocks.CaveMushrooms.PUFFED_BLUE_MUSHROOM,
				com.eternalreturn.blocks.CaveMushrooms.GREEN_MUSHROOM);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.eternalreturn.blocks.MushroomGas.CLOUD,
				net.minecraft.client.render.entity.EmptyEntityRenderer::new);
		net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(com.eternalreturn.blocks.CopperRail.BLOCK,
				net.minecraft.client.render.RenderLayer.getCutout());
		// A bottle of milk: the potion bottle, its liquid milk white.
		net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.ITEM.register((stack, tintIndex) -> tintIndex == 0 ? 0xFF000000 | com.eternalreturn.items.Milk.COLOR : -1,
				com.eternalreturn.items.Milk.BOTTLE);
		// Dyed water cauldrons and lamps: their colour (Dyeing), or till it comes from the server, plain water (a lamp white);
		// a dyed lamp's glass, drawn over it, cut out round the frame.
		net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.BLOCK.register((state, world, pos, tintIndex) -> {
			if (world != null && pos != null && world.getBlockEntityRenderData(pos) instanceof Integer color) {
				return color;
			}
			return world != null && pos != null && state.isOf(com.eternalreturn.blocks.Dyeing.DYED_WATER_CAULDRON)
					? net.minecraft.client.color.world.BiomeColors.getWaterColor(world, pos) : 0xFFFFFF;
		}, com.eternalreturn.blocks.Dyeing.DYED_WATER_CAULDRON, com.eternalreturn.blocks.Dyeing.DYED_REDSTONE_LAMP);
		net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(com.eternalreturn.blocks.Dyeing.DYED_REDSTONE_LAMP,
				net.minecraft.client.render.RenderLayer.getCutout());
		// With Vanilla Backport (optional), its happy ghast's harness texture from vanilla's path when a resource pack has one there.
		if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("vanillabackport")) {
			VanillaBackportTextures.register();
		}
		// With ColorLight (optional), each dyed lamp's light its own colour.
		if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("colorlight")) {
			ColorLightLamps.register();
			ColorLightBrighter.register();
		}
		net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.ITEM.register((stack, tintIndex) ->
				tintIndex == 0 ? net.minecraft.component.type.DyedColorComponent.getColor(stack, -1) : -1, net.minecraft.item.Items.REDSTONE_LAMP);
		net.minecraft.client.item.ModelPredicateProviderRegistry.register(net.minecraft.item.Items.REDSTONE_LAMP, com.eternalreturn.EternalReturn.id("dyed"),
				(stack, world, entity, seed) -> stack.contains(net.minecraft.component.DataComponentTypes.DYED_COLOR) ? 1.0F : 0.0F);
		// Troughs: water tinted the biome's water colour (solid, as in a cauldron).
		Block[] troughs = com.eternalreturn.survival.Troughs.BLOCKS.toArray(Block[]::new);
		net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.BLOCK.register((state, world, pos, tintIndex) ->
				world != null && pos != null ? net.minecraft.client.color.world.BiomeColors.getWaterColor(world, pos) : 0x3F76E4, troughs);

		ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			if (lines.isEmpty() || EnchantLevels.isConcealed(stack)) {
				return;
			}
			List<Text> extra = new ArrayList<>();

			// Food: how much it heals and how fast, and its effects (Meals).
			com.eternalreturn.survival.Meals.Heal heal = com.eternalreturn.survival.Meals.enabled() ? com.eternalreturn.survival.Meals.heal(stack) : null;
			if (heal != null) {
				String hearts = String.format(java.util.Locale.ROOT, heal.health() % 2.0F == 0.0F ? "%.0f" : "%.1f", heal.health() / 2.0F);
				extra.add((heal.seconds() > 0.0F
						? Text.translatable("tooltip.eternalreturn.heals_over", hearts, String.format(java.util.Locale.ROOT, "%.0f", heal.seconds()))
						: Text.translatable("tooltip.eternalreturn.heals", hearts)).formatted(Formatting.RED));
				var food = stack.get(net.minecraft.component.DataComponentTypes.FOOD);
				if (food != null) {
					for (var effect : food.effects()) {
						MutableText line = Text.translatable(effect.effect().getTranslationKey());
						if (effect.effect().getAmplifier() > 0) {
							line.append(" ").append(Text.translatable("enchantment.level." + (effect.effect().getAmplifier() + 1)));
						}
						line.append(" (").append(net.minecraft.entity.effect.StatusEffectUtil.getDurationText(effect.effect(), 1.0F, 20.0F)).append(")");
						if (effect.probability() < 1.0F) {
							line.append(String.format(java.util.Locale.ROOT, ", %.0f%%", effect.probability() * 100.0F));
						}
						extra.add(line.formatted(effect.effect().getEffectType().value().isBeneficial() ? Formatting.BLUE : Formatting.RED));
					}
				}
			}

			int cap = EnchantCaps.capFor(stack);
			if (cap != EnchantCaps.UNCAPPED) {
				int used = EnchantCaps.pointsUsed(stack);
				extra.add(Text.translatable("tooltip.eternalreturn.capacity", used, cap)
						.formatted(used > cap ? Formatting.RED : Formatting.DARK_GRAY));
			}

			// Armor weight: how much a piece slows its wearer (ArmorWeight).
			if (stack.getItem() instanceof net.minecraft.item.ArmorItem) {
				double weight = ArmorWeight.weight(stack);
				if (weight > 0.0) {
					extra.add(Text.translatable("tooltip.eternalreturn.weight", String.format(java.util.Locale.ROOT, "%.1f", weight * 100.0)).formatted(Formatting.DARK_GRAY));
				} else if (ArmorWeight.isWeightless(stack)) {
					extra.add(Text.translatable("tooltip.eternalreturn.weightless").formatted(Formatting.DARK_GRAY));
				}
			}

			// Inherent enchantments show only in advanced tooltips (F3+H); else an enchantment the item has no more of than
			// its inherent level isn't listed.
			Map<RegistryEntry<Enchantment>, Integer> inherent = InherentEnchantments.inherentPortion(stack);
			if (!type.isAdvanced()) {
				for (Map.Entry<RegistryEntry<Enchantment>, Integer> e : inherent.entrySet()) {
					int level = stack.getEnchantments().getLevel(e.getKey());
					if (level <= e.getValue()) {
						String name = Enchantment.getName(e.getKey(), level).getString();
						for (int i = 1; i < lines.size(); i++) {
							if (lines.get(i).getString().equals(name)) {
								lines.remove(i);
								break;
							}
						}
					}
				}
			} else if (!inherent.isEmpty()) {
				MutableText names = Text.empty();
				boolean first = true;
				for (Map.Entry<RegistryEntry<Enchantment>, Integer> e : inherent.entrySet()) {
					if (!first) {
						names.append(", ");
					}
					names.append(Enchantment.getName(e.getKey(), e.getValue()));
					first = false;
				}
				extra.add(Text.translatable("tooltip.eternalreturn.inherent", names).formatted(Formatting.DARK_GRAY));
			}

			// Right under the item name, above the enchantment list.
			lines.addAll(1, extra);
		});
	}
}
