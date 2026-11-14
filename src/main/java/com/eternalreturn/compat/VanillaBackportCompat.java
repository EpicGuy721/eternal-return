package com.eternalreturn.compat;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Identifier;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Vanilla Backport (optional, in the owner's pack): its Copper Age blocks, copper golem and happy ghast are kept, the rest of
 * it is switched off in its config (README, compatibility notes; tools/compat/config). Its blocks are registered whatever the
 * config says, and its plain recipes stay: where they make things Eternal Return already has from the same ingredients
 * (wool and concrete stairs and slabs, the pale oak wood set) the crafting grid would hand out one or the other, so they
 * are left out as recipes load (RecipeManagerMixin). Each mod's data is its own pack, ordered by name, so a data pack of
 * ours can't sit above Vanilla Backport's. Its items that can't be had in Eternal Return are left out of the creative
 * menu (KEPT lists those that can).
 */
public final class VanillaBackportCompat {
	private static final List<String> COLOURS = List.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
			"light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");

	/** Vanilla Backport's recipes (all in the minecraft namespace) left out. */
	public static final Set<Identifier> DROPPED_RECIPES;

	static {
		Set<String> names = new HashSet<>();
		for (String c : COLOURS) {
			// Eternal Return's own wool and concrete stairs and slabs (tools/blocks/build_blocks.py).
			names.addAll(List.of(c + "_wool_slab", c + "_wool_stairs", "dye_" + c + "_wool_slab", "dye_" + c + "_wool_stairs",
					c + "_concrete_slab", c + "_concrete_stairs",
					c + "_concrete_slab_from_" + c + "_concrete_stonecutting", c + "_concrete_stairs_from_" + c + "_concrete_stonecutting"));
		}
		// Eternal Return's own pale oak wood set (tools/woods/build_woods.py); its pale oak shelf is made from ours instead
		// (eternalreturn:pale_oak_shelf).
		names.addAll(List.of("pale_oak_planks", "pale_oak_wood", "stripped_pale_oak_wood", "pale_oak_slab", "pale_oak_stairs",
				"pale_oak_fence", "pale_oak_fence_gate", "pale_oak_door", "pale_oak_trapdoor", "pale_oak_button",
				"pale_oak_pressure_plate", "pale_oak_sign", "pale_oak_hanging_sign", "pale_oak_boat", "pale_oak_chest_boat",
				"pale_oak_shelf"));
		// Netherite gear is crafted from netherite ingots here, not upgraded at the smithing table: Vanilla Backport's netherite
		// horse armor is made like ours (eternalreturn:netherite_horse_armor); its netherite spear and nautilus armor are off.
		names.addAll(List.of("netherite_horse_armor_smithing", "netherite_spear_smithing", "netherite_nautilus_armor_smithing"));
		Set<Identifier> ids = new HashSet<>();
		names.forEach(name -> ids.add(Identifier.ofVanilla(name)));
		DROPPED_RECIPES = Set.copyOf(ids);
	}

	/** Vanilla Backport's items (in the minecraft namespace, not vanilla's own) that can be had in Eternal Return. */
	public static final Set<Identifier> KEPT_ITEMS;

	static {
		Set<String> names = new HashSet<>();
		for (String stage : List.of("", "exposed_", "weathered_", "oxidized_")) {
			for (String wax : List.of("", "waxed_")) {
				for (String thing : List.of("copper_chest", "copper_golem_statue", "copper_bars", "copper_chain", "copper_lantern")) {
					names.add(wax + stage + thing);
				}
				if (!stage.isEmpty() || !wax.isEmpty()) {
					names.add(wax + stage + "lightning_rod");
				}
			}
		}
		for (String wood : List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson",
				"warped", "pale_oak")) {
			names.add(wood + "_shelf");
		}
		for (String c : COLOURS) {
			names.add(c + "_harness");
		}
		names.addAll(List.of("copper_torch", "copper_nugget", "copper_golem_spawn_egg", "happy_ghast_spawn_egg", "dried_ghast",
				"straw_bed", "leaf_litter", "netherite_horse_armor", "wildflowers", "shelf_mushroom"));
		Set<Identifier> ids = new HashSet<>();
		names.forEach(name -> ids.add(Identifier.ofVanilla(name)));
		KEPT_ITEMS = Set.copyOf(ids);
	}

	/** Vanilla items Vanilla Backport puts in the creative menu that nothing makes here (bundles: its bundle recipe is off). */
	private static final Set<Identifier> HIDDEN_VANILLA = Set.of(Identifier.ofVanilla("bundle"));

	private VanillaBackportCompat() {
	}

	/** Leaves Vanilla Backport's items that can't be had in Eternal Return out of every creative menu tab. */
	public static void register() {
		if (!loaded()) {
			return;
		}
		Set<net.minecraft.item.Item> vanilla = new HashSet<>();
		for (java.lang.reflect.Field field : net.minecraft.item.Items.class.getFields()) {
			if (java.lang.reflect.Modifier.isStatic(field.getModifiers()) && net.minecraft.item.Item.class.isAssignableFrom(field.getType())) {
				try {
					vanilla.add((net.minecraft.item.Item) field.get(null));
				} catch (IllegalAccessException ignored) {
				}
			}
		}
		java.util.function.Predicate<net.minecraft.item.ItemStack> hidden = stack -> {
			Identifier id = net.minecraft.registry.Registries.ITEM.getId(stack.getItem());
			return id.getNamespace().equals("minecraft") && (!vanilla.contains(stack.getItem()) && !KEPT_ITEMS.contains(id) || HIDDEN_VANILLA.contains(id));
		};
		net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents.MODIFY_ENTRIES_ALL.register((group, entries) -> {
			entries.getDisplayStacks().removeIf(hidden);
			entries.getSearchTabStacks().removeIf(hidden);
		});
	}

	public static boolean loaded() {
		return FabricLoader.getInstance().isModLoaded("vanillabackport");
	}
}
