package com.eternalreturn.worldgen.caves;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.worldgen.terrain.CellCache;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.gen.noise.NoiseConfig;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Underground rivers (worldgen.undergroundRivers, the owner's design of 2026-11-14): rare long, low, winding tunnels with
 * a stream along a channel in their floor and dry ledges either side. The stream bed steps down one block every 4 or 5
 * blocks. Each stretch between two steps starts with a row of springs (sources) and its flowing water drops a level a block
 * after them, with the upper stretch's water spilling over each step, so it shows a current without any water having to
 * flow when the chunk loads. Each stretch feeds itself: flowing water only lasts while it reaches a spring, and a river runs
 * through many chunks, so water fed from one spring at the head drained away wherever a block update reached it with the
 * head's chunk not loaded (found in the first screenshot check). About one river in three starts under a surface river and
 * is fed by a waterfall down a shaft from its bed.
 *
 * <p>A river is planned from the world seed and its source chunk alone (like the floating islands), so the carver
 * (CaveSystemCarver, which carves its tunnel) and the water feature (CaveWaterFeature, which lays its water once every
 * neighbour is carved) see the same river in any chunk order. Like every cave, it stays within CaveBuilder.REACH of its
 * source chunk's centre.
 */
public final class UndergroundRivers {
	/** Rivers per source chunk: about one per 80 chunks, so one in every few hundred blocks of underground. */
	static final double CHANCE = 1.0 / 80.0;
	/** Water placed in a channel cell: a spring (source), falling water, or flowing water of a level. */
	public static final int SOURCE = 9;
	public static final int FALLING = 8;

	/**
	 * One river: its centreline, one sample per block, each with the stream bed's top block (the water sits on it, at
	 * bed + 1), the tunnel's half-width, the channel's half-width and the tunnel's height over its ledges.
	 */
	public record River(float[] xs, float[] zs, int[] bed, float[] halfWidth, float[] channel, float[] height, int stretch,
			boolean shaft, int minX, int maxX, int minZ, int maxZ) {
		public int length() {
			return this.xs.length;
		}

		/** The water a channel cell of sample i holds at bed + 1 (SOURCE, FALLING or a flowing level 1 to 7). */
		public int water(int i) {
			if (i < 2) {
				return SOURCE;
			}
			int j = i % this.stretch;
			return j == 0 ? SOURCE : 8 - j;
		}

		/** The flowing water over the step at sample i (at bed + 2), or 0: the upstream stretch's last level, less one. */
		public int lip(int i) {
			return i >= this.stretch && i % this.stretch == 0 ? 8 - this.stretch : 0;
		}

		public boolean touches(int x0, int z0, int x1, int z1) {
			return this.maxX >= x0 && this.minX <= x1 && this.maxZ >= z0 && this.minZ <= z1;
		}
	}

	/** The part of a river a column belongs to: its nearest sample and the distance to it. */
	public record Spot(int sample, double distance) {
	}

	private record Holder(NoiseConfig config, CellCache<River> cache) {
	}

	private static final River NONE = new River(new float[0], new float[0], new int[0], new float[0], new float[0], new float[0], 6, false, 0, -1, 0, -1);
	private static volatile Holder holder;

	private UndergroundRivers() {
	}

	/** The river that starts in this source chunk, or null. */
	@Nullable
	public static River plan(NoiseConfig config, BiomeSource biomes, int chunkX, int chunkZ) {
		Holder h = holder;
		if (h == null || h.config != config) {
			h = new Holder(config, new CellCache<>(16384));
			holder = h;
		}
		River river = h.cache.get(chunkX, chunkZ);
		if (river == null) {
			river = compute(config, biomes, chunkX, chunkZ);
			h.cache.put(chunkX, chunkZ, river);
		}
		return river == NONE ? null : river;
	}

	/** Every river whose tunnel may reach into the square x0..x1, z0..z1 (from the source chunks within reach). */
	public static List<River> near(NoiseConfig config, BiomeSource biomes, int x0, int z0, int x1, int z1) {
		List<River> rivers = new ArrayList<>(2);
		int reach = CaveBuilder.REACH / 16 + 1;
		for (int cx = (x0 >> 4) - reach; cx <= (x1 >> 4) + reach; cx++) {
			for (int cz = (z0 >> 4) - reach; cz <= (z1 >> 4) + reach; cz++) {
				River river = plan(config, biomes, cx, cz);
				if (river != null && river.touches(x0, z0, x1, z1)) {
					rivers.add(river);
				}
			}
		}
		return rivers;
	}

	/**
	 * The samples of a river that may be nearest to a column of the square x0..x1, z0..z1: those within the widest
	 * half-width of it. Empty when the river passes by.
	 */
	public static int[] candidates(River river, int x0, int z0, int x1, int z1) {
		int[] out = new int[river.length()];
		int n = 0;
		for (int i = 0; i < river.length(); i++) {
			float w = river.halfWidth[i] + 2;
			if (river.xs[i] + w >= x0 && river.xs[i] - w <= x1 + 1 && river.zs[i] + w >= z0 && river.zs[i] - w <= z1 + 1) {
				out[n++] = i;
			}
		}
		return java.util.Arrays.copyOf(out, n);
	}

	/** The nearest of the candidate samples to the middle of column x, z, if the column lies in the river's tunnel. */
	@Nullable
	public static Spot spot(River river, int[] candidates, int x, int z) {
		double best = Double.MAX_VALUE;
		int index = -1;
		for (int i : candidates) {
			double dx = x + 0.5 - river.xs[i];
			double dz = z + 0.5 - river.zs[i];
			double d = dx * dx + dz * dz;
			if (d < best) {
				best = d;
				index = i;
			}
		}
		if (index < 0) {
			return null;
		}
		double d = Math.sqrt(best);
		return d < river.halfWidth[index] ? new Spot(index, d) : null;
	}

	/** The open span of a tunnel column: {bottom, top} (inclusive). A channel column opens from the water up. */
	public static int[] span(River river, Spot spot) {
		int i = spot.sample;
		int bed = river.bed[i];
		double w = river.halfWidth[i];
		boolean channel = spot.distance < river.channel[i];
		int top = bed + 3 + (int) Math.round(river.height[i] * Math.sqrt(Math.max(0.0, 1.0 - (spot.distance / w) * (spot.distance / w))));
		return new int[]{channel ? bed + 1 : bed + 3, Math.max(top, bed + 3)};
	}

	public static boolean inChannel(River river, Spot spot) {
		return spot.distance < river.channel[spot.sample];
	}

	/** The water for a level (SOURCE, FALLING or 1 to 7). */
	public static FluidState fluid(int level) {
		if (level == SOURCE) {
			return Fluids.WATER.getStill(false);
		}
		return level == FALLING ? Fluids.WATER.getFlowing(8, true) : Fluids.WATER.getFlowing(level, false);
	}

	/** Whether column x, z is in the head's waterfall shaft (radius 1.6 round the first sample). */
	public static boolean inShaft(River river, int x, int z) {
		if (!river.shaft) {
			return false;
		}
		double dx = x + 0.5 - river.xs[0];
		double dz = z + 0.5 - river.zs[0];
		return dx * dx + dz * dz < 1.6 * 1.6;
	}

	private static River compute(NoiseConfig config, BiomeSource biomes, int chunkX, int chunkZ) {
		Random random = config.getOrCreateRandomDeriver(EternalReturn.id("underground_rivers")).split(chunkX, 0, chunkZ);
		if (random.nextDouble() >= CHANCE) {
			return NONE;
		}
		double centreX = (chunkX << 4) + 8;
		double centreZ = (chunkZ << 4) + 8;
		// The head: under a surface river if one of four spots round the source is one (it then gets a waterfall shaft),
		// else the first spot, unless that is under the sea.
		double headX = 0;
		double headZ = 0;
		boolean shaft = false;
		boolean firstUnderSea = false;
		for (int i = 0; i < 4; i++) {
			double x = centreX + (random.nextDouble() * 2 - 1) * 40;
			double z = centreZ + (random.nextDouble() * 2 - 1) * 40;
			RegistryEntry<Biome> biome = biomes.getBiome(MathHelper.floor(x) >> 2, 16, MathHelper.floor(z) >> 2, config.getMultiNoiseSampler());
			if (i == 0) {
				headX = x;
				headZ = z;
				firstUnderSea = biome.isIn(BiomeTags.IS_OCEAN) || biome.isIn(BiomeTags.IS_DEEP_OCEAN);
			}
			if (biome.isIn(BiomeTags.IS_RIVER)) {
				headX = x;
				headZ = z;
				shaft = true;
				break;
			}
		}
		if (!shaft && firstUnderSea) {
			return NONE;
		}
		int bed0 = shaft ? 18 + random.nextInt(20) : -8 + random.nextInt(44);
		int stretch = 4 + random.nextInt(2);
		int length = 110 + random.nextInt(111);
		float yaw = random.nextFloat() * CaveBuilder.TAU;
		float yawChange = 0;
		double widthPhase = random.nextDouble() * 100;
		List<float[]> samples = new ArrayList<>(length);
		double x = headX;
		double z = headZ;
		for (int i = 0; i < length; i++) {
			// Width and height wander slowly along the river.
			double wave = Math.sin(widthPhase + i * 0.045) * 0.6 + Math.sin(widthPhase * 1.7 + i * 0.11) * 0.4;
			float halfWidth = (float) (2.8 + 0.8 * wave);
			float channel = (float) (1.2 + 0.35 * wave);
			float height = (float) (3.2 + 0.9 * Math.sin(widthPhase * 0.6 + i * 0.07));
			int bed = bed0 - i / stretch;
			if (Math.abs(x - centreX) + halfWidth + 2 > CaveBuilder.REACH || Math.abs(z - centreZ) + halfWidth + 2 > CaveBuilder.REACH || bed < -48) {
				break;
			}
			samples.add(new float[]{(float) x, (float) z, bed, halfWidth, channel, height});
			x += MathHelper.cos(yaw);
			z += MathHelper.sin(yaw);
			yaw += yawChange;
			yawChange = yawChange * 0.9F + (random.nextFloat() - random.nextFloat()) * 0.035F;
		}
		if (samples.size() < 40) {
			return NONE;
		}
		int n = samples.size();
		float[] xs = new float[n];
		float[] zs = new float[n];
		int[] beds = new int[n];
		float[] widths = new float[n];
		float[] channels = new float[n];
		float[] heights = new float[n];
		int minX = Integer.MAX_VALUE;
		int maxX = Integer.MIN_VALUE;
		int minZ = Integer.MAX_VALUE;
		int maxZ = Integer.MIN_VALUE;
		for (int i = 0; i < n; i++) {
			float[] s = samples.get(i);
			xs[i] = s[0];
			zs[i] = s[1];
			beds[i] = (int) s[2];
			widths[i] = s[3];
			channels[i] = s[4];
			heights[i] = s[5];
			minX = Math.min(minX, MathHelper.floor(s[0] - s[3]) - 1);
			maxX = Math.max(maxX, MathHelper.floor(s[0] + s[3]) + 1);
			minZ = Math.min(minZ, MathHelper.floor(s[1] - s[3]) - 1);
			maxZ = Math.max(maxZ, MathHelper.floor(s[1] + s[3]) + 1);
		}
		return new River(xs, zs, beds, widths, channels, heights, stretch, shaft, minX, maxX, minZ, maxZ);
	}
}
