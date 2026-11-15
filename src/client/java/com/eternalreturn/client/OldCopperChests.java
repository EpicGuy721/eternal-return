package com.eternalreturn.client;

import com.eternalreturn.EternalReturn;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.AbstractChestBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.render.model.json.ModelVariant;
import net.minecraft.client.render.model.json.WeightedUnbakedModel;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Identifier;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Vanilla Backport's copper chests (optional) as full blocks, the way Nostalgic Tweaks draws its own old chests. Nostalgic
 * Tweaks stops drawing a modded chest's block entity when the chest is in its "old mod chests" list (the owner's config);
 * this gives those chests full-block models (tools/chests/build_copper_chests.py: the stage's chest faces, its copper block
 * on top), and their items the same model, so a held chest, waxed or not, shows its own copper. Golden Days has
 * full-block copper chest textures at the same vanilla paths and replaces ours when it is on.
 */
public final class OldCopperChests {
	private static final List<String> STAGES = List.of("copper", "exposed", "weathered", "oxidized");

	private OldCopperChests() {
	}

	public static void register() {
		if (!FabricLoader.getInstance().isModLoaded("vanillabackport") || !FabricLoader.getInstance().isModLoaded("nostalgic_tweaks")) {
			return;
		}
		ModelLoadingPlugin.register(plugin -> {
			Map<Identifier, Identifier> items = new HashMap<>();
			for (String stage : STAGES) {
				String chest = stage.equals("copper") ? "copper_chest" : stage + "_copper_chest";
				for (String id : List.of(chest, "waxed_" + chest)) {
					Identifier key = Identifier.ofVanilla(id);
					if (!Registries.BLOCK.containsId(key)) {
						continue;
					}
					Block block = Registries.BLOCK.get(key);
					if (!isOld(block)) {
						continue;
					}
					plugin.registerBlockStateResolver(block, context -> {
						for (BlockState state : block.getStateManager().getStates()) {
							if (!state.contains(Properties.HORIZONTAL_FACING)) {
								continue;
							}
							ChestType type = state.contains(Properties.CHEST_TYPE) ? state.get(Properties.CHEST_TYPE) : ChestType.SINGLE;
							String suffix = switch (type) {
								case LEFT -> "_left";
								case RIGHT -> "_right";
								default -> "";
							};
							Identifier model = EternalReturn.id("block/old_copper_chest/" + stage + suffix);
							int y = switch (state.get(Properties.HORIZONTAL_FACING)) {
								case EAST -> 90;
								case SOUTH -> 180;
								case WEST -> 270;
								default -> 0;
							};
							context.getOrLoadModel(model);
							context.setModel(state, new WeightedUnbakedModel(List.of(new ModelVariant(model,
									net.minecraft.client.render.model.ModelRotation.get(0, y).getRotation(), false, 1))));
						}
					});
					items.put(Identifier.ofVanilla("item/" + id), EternalReturn.id("block/old_copper_chest/" + stage));
				}
			}
			plugin.modifyModelOnLoad().register((model, context) -> {
				Identifier id = context.resourceId();
				Identifier replacement = id == null ? null : items.get(id);
				return replacement == null ? model : context.getOrLoadModel(replacement);
			});
		});
	}

	private static final MethodHandle IS_OLD_STATE = findIsOldState();

	private static MethodHandle findIsOldState() {
		if (!FabricLoader.getInstance().isModLoaded("nostalgic_tweaks")) {
			return null;
		}
		try {
			return MethodHandles.publicLookup().findStatic(Class.forName("mod.adrenix.nostalgic.helper.candy.block.ChestHelper"), "isOld",
					MethodType.methodType(boolean.class, BlockState.class));
		} catch (ReflectiveOperationException | RuntimeException e) {
			EternalReturn.LOGGER.warn("Eternal Return: couldn't find Nostalgic Tweaks' old chest check; Better Block Entities may draw "
					+ "a second chest over its old chests", e);
			return null;
		}
	}

	/**
	 * Whether Nostalgic Tweaks draws this chest (any chest or ender chest, modded ones included) as its old full block, as
	 * it is set now. Such a chest is a plain block model in the terrain, so nothing else should draw it
	 * (BetterBlockEntitiesSignMixin).
	 */
	public static boolean isOldChest(BlockState state) {
		if (IS_OLD_STATE == null || !(state.getBlock() instanceof AbstractChestBlock<?>)) {
			return false;
		}
		try {
			return (boolean) IS_OLD_STATE.invokeExact(state);
		} catch (Throwable e) {
			return false;
		}
	}

	/** Whether Nostalgic Tweaks draws this chest the old way (ChestHelper.isOld, read by reflection). */
	private static boolean isOld(Block block) {
		try {
			Method method = Class.forName("mod.adrenix.nostalgic.helper.candy.block.ChestHelper").getMethod("isOld", Block.class);
			return (boolean) method.invoke(null, block);
		} catch (ReflectiveOperationException | RuntimeException e) {
			EternalReturn.LOGGER.warn("Eternal Return: couldn't ask Nostalgic Tweaks whether {} is an old chest", Registries.BLOCK.getId(block), e);
			return false;
		}
	}
}
