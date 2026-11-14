package com.eternalreturn.worldgen.terrain;

import com.eternalreturn.config.EternalReturnConfig;
import com.eternalreturn.worldgen.caves.CaveSystemCarver;
import com.eternalreturn.worldgen.caves.CaveWorlds;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.noise.SimplexNoiseSampler;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.gen.chunk.NoiseChunkGenerator;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * Reshapes Eternal Return terrain where Moderner Beta works out each terrain column's height (its depth
 * and scale, from the biomes around; ModernerBetaHeightMixin). Two changes, Eternal Return worlds only:
 * <ul>
 * <li>Deep oceans: the sea floor steps down away from the coast. A shelf at about y 30 for some 40
 * to 50 blocks, a steep slope (45 to 60 degrees at its steepest, 24 to 44 blocks wide) to about y 0, and
 * further out (about 175 blocks from land) another such slope to about y -30. The distance to land comes from the biome map (a distance field per 256-block region),
 * and both edges wander with noise.</li>
 * <li>Sinkholes: very rarely the ground (mostly the sea floor) drops into a pit about 100 blocks across down to
 * the bottom of the world, which the generator floods from sea level down, as 1.18 and 1.19 sometimes did.</li>
 * </ul>
 * Because the change is made where the generator gets its column heights, the height maps, the cave
 * carver's water checks and the map tool all see it. Other worlds never change.
 */
public final class TerrainShape {
	/** Ground height for a column depth: y = 68 + 34 * depth (the preset's base size and vertical stretch). */
	static double yForDepth(double depth) {
		return 68.0 + 34.0 * depth;
	}

	static float depthForY(double y) {
		return (float) ((y - 68.0) / 34.0);
	}

	public static final double SHELF_Y = 30;
	public static final double MIDDLE_Y = 0;
	public static final double DEEP_Y = -30;
	/** Blocks from land where the shelf ends, and where the second drop is (each plus or minus some noise): the middle of each drop. */
	public static final double SHELF_EDGE = 60;
	public static final double DEEP_EDGE = 175;
	/**
	 * How wide each drop is, in blocks, from its top to its foot: between these two, varying along the coast with noise.
	 * A 30-block drop over 24 blocks is about 60 degrees at its steepest, over 44 blocks about 45 (it was 10 to 12 blocks,
	 * a wall).
	 */
	public static final double DROP_WIDTH_MIN = 24;
	public static final double DROP_WIDTH_MAX = 44;
	/**
	 * Sinkholes: one chance per square of this many blocks. 324 since 2026-11-10 (the owner: about ten times as many as with
	 * the first 1,024, each one a blue hole).
	 */
	public static final int SINKHOLE_CELL = 324;
	/** The widest a sinkhole is planned (plannedSinkhole: 42 to this). */
	static final int MAX_SINKHOLE_RADIUS = 58;
	public static final double SINKHOLE_CHANCE = 0.35;
	/** Most sinkholes are in the sea: one planned on land is kept only this often (never on a river or beach). */
	public static final double SINKHOLE_LAND_CHANCE = 0.2;
	public static final double SINKHOLE_FLOOR_Y = -58;
	/** Terrain scale (ruggedness) inside a sinkhole. */
	private static final float SINKHOLE_SCALE = 0.3F;

	/** In noise columns (4 blocks): a region of the distance field, its sample step, and how far beyond it land is looked for. */
	private static final int REGION = 64;
	private static final int STEP = 2;
	private static final int MARGIN = 25;
	private static final int GRID = REGION / STEP + 2 * MARGIN;
	private static final float FAR = 10_000;

	private TerrainShape() {
	}

	/** One per Moderner Beta chunk provider. */
	public static final class State {
		final boolean eternalReturn;
		final long seed;
		final MethodHandle biomeAt;
		/** Whether biomeAt takes (x, y, z), a biome provider's, rather than a chunk provider's (x, z). */
		final boolean threeArgs;
		final SimplexNoiseSampler noise;
		// Shared by the world generation threads without locks (CellCache); a region field is 27 KB, so 256 of them.
		final CellCache<float[]> regions = new CellCache<>(256);
		final CellCache<List<Sinkhole>> sinkholes = new CellCache<>(1024);
		// Whether each biome column lies in a blue hole: asked for every block height of every column as chunks generate.
		final CellCache<Boolean> blueHoles = new CellCache<>(8192);
		final Object provider;

		private State(Object provider) {
			this.provider = provider;
			boolean eternalReturn = false;
			long seed = 0;
			MethodHandle biomeAt = null;
			try {
				Class<?> base = provider.getClass();
				while (base != null && !base.getName().endsWith(".ChunkProvider")) {
					base = base.getSuperclass();
				}
				if (base != null) {
					Field generator = base.getDeclaredField("chunkGenerator");
					generator.setAccessible(true);
					Field seedField = base.getDeclaredField("seed");
					seedField.setAccessible(true);
					seed = seedField.getLong(provider);
					eternalReturn = generator.get(provider) instanceof NoiseChunkGenerator noise && CaveWorlds.usesEternalReturnSettings(noise);
					biomeAt = MethodHandles.publicLookup().findVirtual(provider.getClass(), "getExtendedBiomeId",
							MethodType.methodType(Class.forName("mod.bluestaggo.modernerbeta.util.ExtendedIdentifier", false, provider.getClass().getClassLoader()), int.class, int.class));
				}
			} catch (ReflectiveOperationException | RuntimeException e) {
				eternalReturn = false;
			}
			this.eternalReturn = eternalReturn && biomeAt != null;
			this.seed = seed;
			this.biomeAt = biomeAt;
			this.threeArgs = false;
			this.noise = new SimplexNoiseSampler(Random.create(CaveSystemCarver.mix(seed, 0x0CEA4L)));
		}

		private State(Object provider, long seed, MethodHandle biomeAt, boolean eternalReturn) {
			this.provider = provider;
			this.seed = seed;
			this.biomeAt = biomeAt;
			this.threeArgs = true;
			this.eternalReturn = eternalReturn && biomeAt != null;
			this.noise = new SimplexNoiseSampler(Random.create(CaveSystemCarver.mix(seed, 0x0CEA4L)));
		}

		public static State of(Object provider) {
			return new State(provider);
		}

		/**
		 * The same from Moderner Beta's biome provider (its seed and its height biomes, which the chunk provider's come from),
		 * for the biomes worked out from the terrain's plan (blue holes, the coastal sea sub-biomes: ModernerBetaCoastalMixin):
		 * the biomes are made before any terrain, so they can't wait for the chunk provider's. An Eternal Return world's when
		 * the provider can make any of this mod's biomes.
		 */
		public static State ofBiomeProvider(Object provider) {
			long seed = 0;
			MethodHandle biomeAt = null;
			boolean eternalReturn = false;
			try {
				for (Class<?> c = provider.getClass(); c != null; c = c.getSuperclass()) {
					try {
						Field field = c.getDeclaredField("seed");
						if (field.getType() == long.class) {
							field.setAccessible(true);
							seed = field.getLong(provider);
							break;
						}
					} catch (NoSuchFieldException e) {
						// Up a class.
					}
				}
				biomeAt = MethodHandles.publicLookup().findVirtual(provider.getClass(), "getExtendedBiomeId",
						MethodType.methodType(Class.forName("mod.bluestaggo.modernerbeta.util.ExtendedIdentifier", false, provider.getClass().getClassLoader()), int.class, int.class, int.class));
				Object biomes = provider.getClass().getMethod("getBiomes").invoke(provider);
				if (biomes instanceof java.util.Set<?> set) {
					for (Object entry : set) {
						if (entry instanceof net.minecraft.registry.entry.RegistryEntry<?> e
								&& e.getKey().map(key -> key.getValue().getNamespace().equals(com.eternalreturn.EternalReturn.MOD_ID)).orElse(false)) {
							eternalReturn = true;
							break;
						}
					}
				}
			} catch (ReflectiveOperationException | RuntimeException e) {
				eternalReturn = false;
			}
			return new State(provider, seed, biomeAt, eternalReturn);
		}

		public boolean eternalReturn() {
			return this.eternalReturn;
		}

		/** The biome id (with its height variant) Moderner Beta uses for heights at this noise column. */
		String biome(int noiseX, int noiseZ) {
			try {
				return String.valueOf(this.threeArgs ? this.biomeAt.invoke(this.provider, noiseX, 0, noiseZ) : this.biomeAt.invoke(this.provider, noiseX, noiseZ));
			} catch (Throwable e) {
				return "";
			}
		}
	}

	/**
	 * Blocks from this 4-block column (biome coordinates) to the nearest land, or -1 outside an Eternal Return world. For the
	 * coastal sea sub-biomes (BiomeVariants.Variant.coastal; ModernerBetaCoastalMixin).
	 */
	public static double coastDistanceAt(State state, int quartX, int quartZ) {
		return state == null || !state.eternalReturn ? -1 : coastDistance(state, quartX, quartZ);
	}

	/**
	 * Whether this biome column (its centre block) lies in a blue hole, within BLUE_HOLE_RIM of a sinkhole's edge; false
	 * outside an Eternal Return world. Remembered per column, as the biome lookups ask it again for every block height.
	 */
	public static boolean inBlueHole(State state, int quartX, int quartZ) {
		if (state == null || !state.eternalReturn) {
			return false;
		}
		Boolean cached = state.blueHoles.get(quartX, quartZ);
		if (cached == null) {
			cached = !Double.isNaN(sinkholeEdgeOffset(state, quartX * 4 + 2, quartZ * 4 + 2));
			state.blueHoles.put(quartX, quartZ, cached);
		}
		return cached;
	}

	/** How far beyond a sinkhole's edge its blue hole (the biome) reaches: the rim, ringed with coral. */
	public static final int BLUE_HOLE_RIM = 12;

	/**
	 * How far this block column lies from the edge of the nearest sinkhole (negative inside it), or NaN where no sinkhole is
	 * within its rim (BLUE_HOLE_RIM) or the world isn't an Eternal Return one. For the blue holes
	 * (ModernerBetaCoastalMixin, OceanFeature's blue_hole_rim).
	 */
	public static double sinkholeEdgeOffset(State state, int blockX, int blockZ) {
		if (state == null || !state.eternalReturn) {
			return Double.NaN;
		}
		int cellX = Math.floorDiv(blockX, SINKHOLE_CELL);
		int cellZ = Math.floorDiv(blockZ, SINKHOLE_CELL);
		// A neighbouring cell's hole can only reach this far into this cell: its centre lies at least 64 blocks inside its own.
		int reach = (int) Math.ceil(MAX_SINKHOLE_RADIUS * 1.1) + BLUE_HOLE_RIM - 64;
		int inX = Math.floorMod(blockX, SINKHOLE_CELL);
		int inZ = Math.floorMod(blockZ, SINKHOLE_CELL);
		int fromX = inX < reach ? -1 : 0;
		int toX = inX >= SINKHOLE_CELL - reach ? 1 : 0;
		int fromZ = inZ < reach ? -1 : 0;
		int toZ = inZ >= SINKHOLE_CELL - reach ? 1 : 0;
		double best = Double.NaN;
		for (int dx = fromX; dx <= toX; dx++) {
			for (int dz = fromZ; dz <= toZ; dz++) {
				for (Sinkhole hole : sinkholes(state, cellX + dx, cellZ + dz)) {
					double ox = blockX + 0.5 - hole.x();
					double oz = blockZ + 0.5 - hole.z();
					double r = Math.sqrt(ox * ox + oz * oz);
					if (r > hole.radius() * 1.1 + BLUE_HOLE_RIM) {
						continue;
					}
					double offset = r - edge(state, hole, ox, oz);
					if (offset <= BLUE_HOLE_RIM && (Double.isNaN(best) || offset < best)) {
						best = offset;
					}
				}
			}
		}
		return best;
	}

	/** A sinkhole's edge in the direction of this offset from its centre: its radius, wobbling round it. */
	private static double edge(State state, Sinkhole hole, double ox, double oz) {
		double angle = Math.atan2(oz, ox);
		double wobble = state.noise.sample(Math.cos(angle) * 1.3 + (hole.seed() & 1023), Math.sin(angle) * 1.3 + ((hole.seed() >> 10) & 1023));
		return hole.radius() * (0.85 + 0.25 * wobble);
	}

	/** A sinkhole: centre in blocks, radius in blocks; onLand: whether it is kept if its centre lies on land. */
	public record Sinkhole(int x, int z, int radius, long seed, boolean onLand) {
	}

	static boolean isOcean(String biome) {
		return biome.contains("ocean");
	}

	/** Land for the distance to the coast: anything that isn't an ocean (rivers, beaches and shores included). */
	static boolean isLandForCoast(String biome) {
		return !isOcean(biome);
	}

	/** Reshapes a column's depth and scale (column[0], column[1]) in place. */
	public static void reshape(State state, int noiseX, int noiseZ, float[] column) {
		if (!state.eternalReturn) {
			return;
		}
		EternalReturnConfig.WorldgenTweaks worldgen = EternalReturnConfig.get().worldgen;
		if (worldgen.deepOceans && isOcean(state.biome(noiseX, noiseZ))) {
			column[0] = Math.min(column[0], oceanDepth(state, noiseX, noiseZ, column[0]));
		}
		if (worldgen.sinkholes) {
			sinkhole(state, noiseX, noiseZ, column);
		}
	}

	// ------------------------------------------------------------------ deep oceans

	/** Half a drop's width for a noise value in -1..1. */
	private static double dropHalfWidth(double noise) {
		return MathHelper.lerp((noise + 1) * 0.5, DROP_WIDTH_MIN, DROP_WIDTH_MAX) * 0.5;
	}

	private static float oceanDepth(State state, int noiseX, int noiseZ, float depth) {
		double distance = coastDistance(state, noiseX, noiseZ);
		double x = noiseX * 4.0;
		double z = noiseZ * 4.0;
		double shelfEdge = SHELF_EDGE + 14 * state.noise.sample(x / 160.0, z / 160.0);
		double deepEdge = DEEP_EDGE + 35 * state.noise.sample(x / 260.0 + 91.3, z / 260.0 - 17.7);
		// Half the width of each drop: steeper in some stretches of coast, gentler in others.
		double shelfHalf = dropHalfWidth(state.noise.sample(x / 120.0 - 40.1, z / 120.0 + 63.7));
		double deepHalf = dropHalfWidth(state.noise.sample(x / 140.0 + 12.9, z / 140.0 + 88.4));
		double y = yForDepth(depth);
		// Down from the coast to the shelf, then two steep slopes.
		y = MathHelper.lerp(smoothstep(2, 26, distance), y, Math.min(y, SHELF_Y));
		y = MathHelper.lerp(smoothstep(shelfEdge - shelfHalf, shelfEdge + shelfHalf, distance), y, Math.min(y, MIDDLE_Y));
		y = MathHelper.lerp(smoothstep(deepEdge - deepHalf, deepEdge + deepHalf, distance), y, Math.min(y, DEEP_Y));
		return depthForY(y);
	}

	/** Blocks from this noise column to the nearest land, from the region's distance field (bilinear between samples). */
	public static double coastDistance(State state, int noiseX, int noiseZ) {
		int regionX = Math.floorDiv(noiseX, REGION);
		int regionZ = Math.floorDiv(noiseZ, REGION);
		float[] field = region(state, regionX, regionZ);
		double gx = (noiseX - regionX * REGION) / (double) STEP + MARGIN;
		double gz = (noiseZ - regionZ * REGION) / (double) STEP + MARGIN;
		int x0 = (int) Math.floor(gx);
		int z0 = (int) Math.floor(gz);
		double fx = gx - x0;
		double fz = gz - z0;
		double a = field[x0 * GRID + z0];
		double b = field[(x0 + 1) * GRID + z0];
		double c = field[x0 * GRID + z0 + 1];
		double d = field[(x0 + 1) * GRID + z0 + 1];
		return MathHelper.lerp(fz, MathHelper.lerp(fx, a, b), MathHelper.lerp(fx, c, d));
	}

	private static float[] region(State state, int regionX, int regionZ) {
		float[] cached = state.regions.get(regionX, regionZ);
		if (cached != null) {
			return cached;
		}
		float[] field = new float[GRID * GRID];
		int originX = regionX * REGION - MARGIN * STEP;
		int originZ = regionZ * REGION - MARGIN * STEP;
		for (int i = 0; i < GRID; i++) {
			for (int j = 0; j < GRID; j++) {
				field[i * GRID + j] = isLandForCoast(state.biome(originX + i * STEP, originZ + j * STEP)) ? 0 : FAR;
			}
		}
		// Two-pass chamfer distance (steps of 1 and the square root of 2 samples), then into blocks.
		float diagonal = (float) Math.sqrt(2);
		for (int i = 0; i < GRID; i++) {
			for (int j = 0; j < GRID; j++) {
				float v = field[i * GRID + j];
				if (i > 0) v = Math.min(v, field[(i - 1) * GRID + j] + 1);
				if (j > 0) v = Math.min(v, field[i * GRID + j - 1] + 1);
				if (i > 0 && j > 0) v = Math.min(v, field[(i - 1) * GRID + j - 1] + diagonal);
				if (i > 0 && j < GRID - 1) v = Math.min(v, field[(i - 1) * GRID + j + 1] + diagonal);
				field[i * GRID + j] = v;
			}
		}
		for (int i = GRID - 1; i >= 0; i--) {
			for (int j = GRID - 1; j >= 0; j--) {
				float v = field[i * GRID + j];
				if (i < GRID - 1) v = Math.min(v, field[(i + 1) * GRID + j] + 1);
				if (j < GRID - 1) v = Math.min(v, field[i * GRID + j + 1] + 1);
				if (i < GRID - 1 && j < GRID - 1) v = Math.min(v, field[(i + 1) * GRID + j + 1] + diagonal);
				if (i < GRID - 1 && j > 0) v = Math.min(v, field[(i + 1) * GRID + j - 1] + diagonal);
				field[i * GRID + j] = v;
			}
		}
		float blocksPerSample = STEP * 4;
		for (int i = 0; i < field.length; i++) {
			field[i] = Math.min(field[i] * blocksPerSample, FAR);
		}
		state.regions.put(regionX, regionZ, field);
		return field;
	}

	// ------------------------------------------------------------------ sinkholes

	/** The sinkhole planned in a square of SINKHOLE_CELL blocks, before checking it lies on land: from the world seed alone. */
	public static Sinkhole plannedSinkhole(long worldSeed, int cellX, int cellZ) {
		Random random = Random.create(CaveSystemCarver.mix(CaveSystemCarver.mix(worldSeed, 0x51CC401EL), ((long) cellX << 32) ^ (cellZ & 0xFFFFFFFFL)));
		if (random.nextDouble() >= SINKHOLE_CHANCE) {
			return null;
		}
		int margin = 64;
		int x = cellX * SINKHOLE_CELL + margin + random.nextInt(SINKHOLE_CELL - 2 * margin);
		int z = cellZ * SINKHOLE_CELL + margin + random.nextInt(SINKHOLE_CELL - 2 * margin);
		int radius = 42 + random.nextInt(MAX_SINKHOLE_RADIUS - 42 + 1);
		long seed = random.nextLong();
		return new Sinkhole(x, z, radius, seed, random.nextDouble() < SINKHOLE_LAND_CHANCE);
	}

	/** The sinkholes of a cell: in the sea, or (onLand) on land, never with their centre on a river or beach. */
	private static List<Sinkhole> sinkholes(State state, int cellX, int cellZ) {
		List<Sinkhole> cached = state.sinkholes.get(cellX, cellZ);
		if (cached != null) {
			return cached;
		}
		List<Sinkhole> found = new ArrayList<>();
		Sinkhole planned = plannedSinkhole(state.seed, cellX, cellZ);
		if (planned != null) {
			String biome = state.biome(planned.x() >> 2, planned.z() >> 2);
			if (keeps(planned, biome)) {
				found.add(planned);
			}
		}
		state.sinkholes.put(cellX, cellZ, List.copyOf(found));
		return found;
	}

	/** Whether a planned sinkhole whose centre lies in this biome is made. */
	public static boolean keeps(Sinkhole hole, String biome) {
		if (biome.contains("river") || biome.contains("beach") || biome.contains("shore")) {
			return false;
		}
		return isOcean(biome) || hole.onLand();
	}

	/** Inside a sinkhole the ground drops to its floor, and the terrain noise calms (so the floor isn't propped up by it). */
	private static void sinkhole(State state, int noiseX, int noiseZ, float[] column) {
		double x = noiseX * 4.0;
		double z = noiseZ * 4.0;
		int cellX = Math.floorDiv((int) x, SINKHOLE_CELL);
		int cellZ = Math.floorDiv((int) z, SINKHOLE_CELL);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				for (Sinkhole hole : sinkholes(state, cellX + dx, cellZ + dz)) {
					double ox = x - hole.x();
					double oz = z - hole.z();
					double r = Math.sqrt(ox * ox + oz * oz);
					if (r > hole.radius() * 1.4) {
						continue;
					}
					double edge = edge(state, hole, ox, oz);
					double inside = 1.0 - smoothstep(edge - Math.min(6, edge * 0.5), edge, r);
					if (inside > 0) {
						column[0] = (float) MathHelper.lerp(inside, column[0], Math.min(column[0], depthForY(SINKHOLE_FLOOR_Y)));
						column[1] = (float) MathHelper.lerp(inside, column[1], Math.min(column[1], SINKHOLE_SCALE));
					}
				}
			}
		}
	}

	static double smoothstep(double edge0, double edge1, double x) {
		double t = MathHelper.clamp((x - edge0) / (edge1 - edge0), 0.0, 1.0);
		return t * t * (3 - 2 * t);
	}
}
