package com.eternalreturn.worldgen.caves;

import com.eternalreturn.EternalReturn;
import net.minecraft.world.gen.noise.NoiseConfig;

/**
 * The subterranean seas (worldgen.subterraneanSeas, the owner's choice of 2026-11-14: "a deep water table"). The world is
 * cut into regions round points on a jittered grid of CELL blocks (each column belongs to the nearest point); about a third
 * of the regions are flooded, each with its own water level between y -50 and -28, and every cave below that level there is
 * full of water (the lava at the bottom too), so the deepest caves join into one wide sea. Where a flooded region meets a
 * drier or lower one, the higher side keeps a rock wall a few blocks thick up to its level, so the water stands flat
 * instead of pouring out across the border. From the world seed alone, so every chunk agrees.
 */
public final class WaterTable {
	static final int CELL = 384;
	static final double FLOODED = 0.34;
	static final int MIN_LEVEL = -50;
	static final int MAX_LEVEL = -28;
	/** Half the wall's thickness: columns of the higher region within this of the border are walled. */
	static final double WALL = 2.0;
	/** No water table. */
	public static final int DRY = Integer.MIN_VALUE;

	/** A column's water level (DRY for none) and how high its wall reaches (DRY for no wall). */
	public record Column(int level, int wall) {
	}

	private WaterTable() {
	}

	/** The water level and wall of column x, z. */
	public static Column column(NoiseConfig config, int x, int z) {
		int cellX = Math.floorDiv(x, CELL);
		int cellZ = Math.floorDiv(z, CELL);
		double best = Double.MAX_VALUE;
		double second = Double.MAX_VALUE;
		long bestPoint = 0;
		long secondPoint = 0;
		double[] bestXZ = new double[2];
		double[] secondXZ = new double[2];
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				long seed = pointSeed(config, cellX + dx, cellZ + dz);
				double px = (cellX + dx) * (double) CELL + unit(seed, 1) * CELL;
				double pz = (cellZ + dz) * (double) CELL + unit(seed, 2) * CELL;
				double d = (px - x - 0.5) * (px - x - 0.5) + (pz - z - 0.5) * (pz - z - 0.5);
				if (d < best) {
					second = best;
					secondPoint = bestPoint;
					secondXZ[0] = bestXZ[0];
					secondXZ[1] = bestXZ[1];
					best = d;
					bestPoint = seed;
					bestXZ[0] = px;
					bestXZ[1] = pz;
				} else if (d < second) {
					second = d;
					secondPoint = seed;
					secondXZ[0] = px;
					secondXZ[1] = pz;
				}
			}
		}
		int level = level(bestPoint);
		if (level == DRY) {
			return new Column(DRY, DRY);
		}
		int other = level(secondPoint);
		if (other >= level) {
			return new Column(level, DRY);
		}
		// Distance to the border between the two regions (the perpendicular bisector of their points).
		double gap = Math.sqrt((bestXZ[0] - secondXZ[0]) * (bestXZ[0] - secondXZ[0]) + (bestXZ[1] - secondXZ[1]) * (bestXZ[1] - secondXZ[1]));
		double toBorder = (second - best) / (2 * Math.max(gap, 1e-6));
		return new Column(level, toBorder < WALL ? level : DRY);
	}

	/** The water level of a region's point, or DRY. */
	private static int level(long seed) {
		if (unit(seed, 3) >= FLOODED) {
			return DRY;
		}
		return MIN_LEVEL + (int) (unit(seed, 4) * (MAX_LEVEL - MIN_LEVEL + 1));
	}

	private static long pointSeed(NoiseConfig config, int cellX, int cellZ) {
		return config.getOrCreateRandomDeriver(EternalReturn.id("water_table")).split(cellX, 0, cellZ).nextLong();
	}

	/** A fixed number in [0, 1) from a seed and a salt. */
	private static double unit(long seed, int salt) {
		long h = CaveSystemCarver.mix(seed, salt);
		return (h >>> 11) / (double) (1L << 53);
	}
}
