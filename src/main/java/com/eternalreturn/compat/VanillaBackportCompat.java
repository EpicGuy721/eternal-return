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
 * are left out as recipes load (RecipeManagerMixin), with those for features of other drops whose ingredients are still
 * about. Each mod's data is its own pack, ordered by name, so a data pack of ours can't sit above Vanilla Backport's.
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
		// Features of other drops, left off, that could still be made: straw beds from hay, leaf litter from leaves, netherite
		// horse armor (and the netherite spear and nautilus armor, whose bases are off).
		names.addAll(List.of("straw_bed", "leaf_litter", "netherite_horse_armor_smithing", "netherite_spear_smithing",
				"netherite_nautilus_armor_smithing"));
		Set<Identifier> ids = new HashSet<>();
		names.forEach(name -> ids.add(Identifier.ofVanilla(name)));
		DROPPED_RECIPES = Set.copyOf(ids);
	}

	private VanillaBackportCompat() {
	}

	public static boolean loaded() {
		return FabricLoader.getInstance().isModLoaded("vanillabackport");
	}
}
