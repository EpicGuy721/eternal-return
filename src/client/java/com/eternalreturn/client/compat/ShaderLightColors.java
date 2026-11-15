package com.eternalreturn.client.compat;

import java.util.ArrayList;
import java.util.List;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import me.mrhikmen.colorlight.client.config.BlockSettings;
import me.mrhikmen.colorlight.client.core.light.registry.ColorLightBlockRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RedstoneTorchBlock;
import net.minecraft.registry.Registries;

/**
 * Complementary's coloured lighting (the owner's shader pack, with its own coloured light on) colours light by block id
 * from a fixed table, and every light block it doesn't know (all of this mod's, and modded ones in general) gets its
 * warm white default: green mushrooms glowed white. ColorLight already knows each light block's colour (the owner's
 * hand-picked ones included), so a light block the pack doesn't know, or a vanilla one the owner recoloured in
 * ColorLight whose colour in the pack is far from it, borrows the id of the pack's light block that comes closest in
 * colour (and in strength: bright lights borrow bright ones, dim lights dim ones such as amethyst). Every other block the
 * pack knows keeps its own handling (fire, lanterns, candles...). Ores keep their vanilla ore's id (IrisOreHostMixin),
 * fluids their own.
 *
 * <p>The candidates' colours were measured with Complementary Reimagined r5.9.3 and Euphoria Patches, so this runs
 * only for that pack. Borrowing an id also borrows how the pack draws the block's
 * surface (a glowing mushroom drawn as a verdant froglight glows all over).
 */
public final class ShaderLightColors {
	private record Candidate(BlockState state, float r, float g, float b, boolean bright) {
	}

	private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("eternalreturn");

	private ShaderLightColors() {
	}

	/**
	 * The pack's light blocks and the colour of the light each casts, measured in game (2026-11-12: each alone on a
	 * white floor in the dark, the owner's settings, the colour of the light on the floor). The pack's coloured candles
	 * and glow lichen all cast the same warm light there, so they are left out.
	 */
	private static List<Candidate> candidates() {
		List<Candidate> list = new ArrayList<>();
		list.add(new Candidate(Blocks.TORCH.getDefaultState(), 0.586F, 0.306F, 0.108F, true));
		list.add(new Candidate(Blocks.SOUL_TORCH.getDefaultState(), 0.113F, 0.437F, 0.450F, true));
		list.add(new Candidate(Blocks.GLOWSTONE.getDefaultState(), 0.492F, 0.332F, 0.176F, true));
		list.add(new Candidate(Blocks.SEA_LANTERN.getDefaultState(), 0.300F, 0.340F, 0.370F, true));
		list.add(new Candidate(Blocks.END_ROD.getDefaultState(), 0.338F, 0.335F, 0.327F, true));
		list.add(new Candidate(Blocks.OCHRE_FROGLIGHT.getDefaultState(), 0.439F, 0.374F, 0.188F, true));
		list.add(new Candidate(Blocks.VERDANT_FROGLIGHT.getDefaultState(), 0.274F, 0.464F, 0.262F, true));
		list.add(new Candidate(Blocks.PEARLESCENT_FROGLIGHT.getDefaultState(), 0.408F, 0.246F, 0.346F, true));
		list.add(new Candidate(Blocks.BEACON.getDefaultState(), 0.208F, 0.370F, 0.422F, true));
		list.add(new Candidate(Blocks.SHROOMLIGHT.getDefaultState(), 0.623F, 0.294F, 0.083F, true));
		list.add(new Candidate(Blocks.LANTERN.getDefaultState(), 0.554F, 0.309F, 0.137F, true));
		list.add(new Candidate(Blocks.CRYING_OBSIDIAN.getDefaultState(), 0.383F, 0.125F, 0.492F, true));
		list.add(new Candidate(Blocks.REDSTONE_TORCH.getDefaultState().with(RedstoneTorchBlock.LIT, true), 0.803F, 0.089F, 0.108F, false));
		list.add(new Candidate(Blocks.AMETHYST_CLUSTER.getDefaultState(), 0.373F, 0.220F, 0.407F, false));
		list.add(new Candidate(Blocks.ENCHANTING_TABLE.getDefaultState(), 0.178F, 0.423F, 0.400F, false));
		list.add(new Candidate(Blocks.GLOW_LICHEN.getDefaultState(), 0.290F, 0.370F, 0.340F, false));
		return list;
	}

	/** Colour of the light the pack casts from light blocks it doesn't know (measured: near white). */
	private static final float[] DEFAULT = {0.340F, 0.340F, 0.320F};

	/** Angle between two colours' directions, 0 (same hue and saturation) to about 1.57. */
	private static double angle(float r1, float g1, float b1, float r2, float g2, float b2) {
		double dot = r1 * r2 + g1 * g2 + b1 * b2;
		double len = Math.sqrt((r1 * r1 + g1 * g1 + b1 * b1) * (double) (r2 * r2 + g2 * g2 + b2 * b2));
		return len <= 0 ? Math.PI : Math.acos(Math.max(-1.0, Math.min(1.0, dot / len)));
	}

	/** Gives light blocks the id of the pack's light block nearest their ColorLight colour (in {@code copy}). */
	public static void apply(Object2IntMap<BlockState> ids, Object2IntMap<BlockState> copy) {
		if (!FabricLoader.getInstance().isModLoaded("colorlight")) {
			return;
		}
		List<Candidate> candidates = new ArrayList<>();
		for (Candidate candidate : candidates()) {
			if (ids.containsKey(candidate.state())) {
				candidates.add(candidate);
			}
		}
		if (candidates.isEmpty()) {
			return;
		}
		java.util.Map<String, String> chosen = new java.util.TreeMap<>();
		java.util.Set<String> uncoloured = new java.util.TreeSet<>();
		for (Block block : Registries.BLOCK) {
			String path = Registries.BLOCK.getId(block).getPath();
			if (path.endsWith("_ore") || !block.getDefaultState().getFluidState().isEmpty()) {
				continue;
			}
			BlockSettings settings = ColorLightBlockRegistry.get(block);
			if (settings == null || !settings.enable) {
				for (BlockState state : block.getStateManager().getStates()) {
					if (state.getLuminance() > 0 && !ids.containsKey(state)) {
						uncoloured.add(Registries.BLOCK.getId(block).toString());
						break;
					}
				}
				continue;
			}
			float r = settings.r / 255.0F;
			float g = settings.g / 255.0F;
			float b = settings.b / 255.0F;
			for (BlockState state : block.getStateManager().getStates()) {
				int luminance = state.getLuminance();
				if (luminance <= 0) {
					continue;
				}
				// The colour the pack gives this state now. A block the pack doesn't know gets its default. A block it
				// knows keeps the pack's own handling unless the owner recoloured it in ColorLight and it is one of
				// the candidates, whose colour is known here.
				float[] now = DEFAULT;
				if (ids.containsKey(state)) {
					if (!settings.edit) {
						continue;
					}
					int id = ids.getInt(state);
					now = null;
					for (Candidate candidate : candidates) {
						if (ids.getInt(candidate.state()) == id) {
							now = new float[] {candidate.r(), candidate.g(), candidate.b()};
							break;
						}
					}
					if (now == null) {
						continue;
					}
				}
				double nowAngle = angle(r, g, b, now[0], now[1], now[2]);
				if (nowAngle < 0.30) {
					continue;
				}
				boolean bright = luminance >= 8;
				Candidate best = null;
				double bestScore = Double.MAX_VALUE;
				for (Candidate candidate : candidates) {
					double score = angle(r, g, b, candidate.r(), candidate.g(), candidate.b()) + (candidate.bright() == bright ? 0.0 : 0.1);
					if (score < bestScore) {
						bestScore = score;
						best = candidate;
					}
				}
				if (best != null && angle(r, g, b, best.r(), best.g(), best.b()) < nowAngle - 0.08) {
					copy.put(state, ids.getInt(best.state()));
					chosen.put(Registries.BLOCK.getId(block).toString(), Registries.BLOCK.getId(best.state().getBlock()).getPath());
				}
			}
		}
		LOGGER.info("Eternal Return: shader pack light colours from ColorLight: {}", chosen);
		if (!uncoloured.isEmpty()) {
			// Light blocks neither the pack nor ColorLight knows: they keep the pack's near-white default.
			LOGGER.info("Eternal Return: light blocks with no shader pack light colour: {}", uncoloured);
		}
	}
}
