package com.eternalreturn.blocks;

import com.eternalreturn.EternalReturn;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CactusBlock;
import net.minecraft.block.Fertilizable;
import net.minecraft.block.FlowerbedBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The owner's foliage: cheery, hopeful and fairy wildflowers and clovers (flowerbeds of 1 to 4 like pink petals, each
 * flower standing on crossed stems as newer Minecraft's wildflowers do, the stems tinted with the grass colour),
 * the bush (grass-tinted) and the red shrub (forest undergrowth: on grass and dirt, bone meal spreads one beside it),
 * short and tall dry grass (on sand, terracotta and dirt like a dead bush; bone meal grows short into tall, and tall
 * spreads short beside it; replaceable, only shears keep them), and the cactus flower (on top of a cactus, a cactus
 * arm or sand; a full-grown cactus now and then flowers by itself, CactusShapeGrowthMixin). Pink petals take the
 * owner's texture. No world generation (the owner's choice for now). Resources from tools/foliage/build_foliage.py.
 */
public final class Foliage {
	public static final Block CHEERY_WILDFLOWERS = block("cheery_wildflowers",
			new FlowerbedBlock(AbstractBlock.Settings.copy(Blocks.PINK_PETALS).mapColor(MapColor.RED)));
	public static final Block HOPEFUL_WILDFLOWERS = block("hopeful_wildflowers",
			new FlowerbedBlock(AbstractBlock.Settings.copy(Blocks.PINK_PETALS).mapColor(MapColor.YELLOW)));
	public static final Block FAIRY_WILDFLOWERS = block("fairy_wildflowers",
			new FlowerbedBlock(AbstractBlock.Settings.copy(Blocks.PINK_PETALS).mapColor(MapColor.PURPLE)));
	public static final Block CLOVERS = block("clovers",
			new FlowerbedBlock(AbstractBlock.Settings.copy(Blocks.PINK_PETALS).mapColor(MapColor.DARK_GREEN).sounds(BlockSoundGroup.GRASS)));
	public static final Block BUSH = block("bush", new SpreadingPlantBlock(shrub(MapColor.DARK_GREEN)));
	public static final Block RED_SHRUB = block("red_shrub", new SpreadingPlantBlock(shrub(MapColor.RED)));
	public static final Block SHORT_DRY_GRASS = block("short_dry_grass",
			new ShortDryGrassBlock(AbstractBlock.Settings.copy(Blocks.SHORT_GRASS).mapColor(MapColor.PALE_YELLOW)));
	public static final Block TALL_DRY_GRASS = block("tall_dry_grass",
			new TallDryGrassBlock(AbstractBlock.Settings.copy(Blocks.SHORT_GRASS).mapColor(MapColor.PALE_YELLOW)));
	public static final Block CACTUS_FLOWER = block("cactus_flower", new CactusFlowerBlock(AbstractBlock.Settings.create().mapColor(MapColor.PINK)
			.noCollision().breakInstantly().sounds(BlockSoundGroup.GRASS).pistonBehavior(PistonBehavior.DESTROY)));

	/** Of every random tick of a full-grown cactus's top, the share that flowers (about once in 45 minutes). */
	public static final int CACTUS_FLOWER_CHANCE = 40;

	private Foliage() {
	}

	private static AbstractBlock.Settings shrub(MapColor color) {
		return AbstractBlock.Settings.create().mapColor(color).noCollision().breakInstantly().sounds(BlockSoundGroup.GRASS)
				.offset(AbstractBlock.OffsetType.XZ).burnable().pistonBehavior(PistonBehavior.DESTROY);
	}

	private static Block block(String id, Block block) {
		Registry.register(Registries.BLOCK, EternalReturn.id(id), block);
		Registry.register(Registries.ITEM, EternalReturn.id(id), new BlockItem(block, new Item.Settings()));
		return block;
	}

	/** The flowerbeds, whose stems take the grass colour. */
	public static List<Block> flowerbeds() {
		return List.of(CHEERY_WILDFLOWERS, HOPEFUL_WILDFLOWERS, FAIRY_WILDFLOWERS, CLOVERS);
	}

	public static List<Block> all() {
		return List.of(CHEERY_WILDFLOWERS, HOPEFUL_WILDFLOWERS, FAIRY_WILDFLOWERS, CLOVERS, BUSH, RED_SHRUB, SHORT_DRY_GRASS, TALL_DRY_GRASS, CACTUS_FLOWER);
	}

	public static void register() {
		for (Block block : all()) {
			FlammableBlockRegistry.getDefaultInstance().add(block, 60, 100);
			CompostingChanceRegistry.INSTANCE.add(block, 0.3F);
		}
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.NATURAL).register(entries -> {
			entries.addAfter(Items.PINK_PETALS, CHEERY_WILDFLOWERS, HOPEFUL_WILDFLOWERS, FAIRY_WILDFLOWERS, CLOVERS);
			entries.addAfter(Items.DEAD_BUSH, BUSH, RED_SHRUB, SHORT_DRY_GRASS, TALL_DRY_GRASS);
			entries.addAfter(Items.CACTUS, CACTUS_FLOWER);
		});
	}

	/** Free spots beside a plant (the 8 around it, a block up or down) where another of this block could stand. */
	static List<BlockPos> spotsBeside(WorldView world, BlockPos pos, BlockState plant) {
		List<BlockPos> spots = new ArrayList<>();
		for (BlockPos spot : BlockPos.iterate(pos.add(-1, -1, -1), pos.add(1, 1, 1))) {
			if ((spot.getX() != pos.getX() || spot.getZ() != pos.getZ()) && world.isAir(spot) && plant.canPlaceAt(world, spot)) {
				spots.add(spot.toImmutable());
			}
		}
		return spots;
	}

	/** Bone meal plants one more of {@code plant} on a free spot beside {@code pos}; false if there is none. */
	static boolean spread(ServerWorld world, Random random, BlockPos pos, BlockState plant) {
		List<BlockPos> spots = spotsBeside(world, pos, plant);
		if (spots.isEmpty()) {
			return false;
		}
		world.setBlockState(spots.get(random.nextInt(spots.size())), plant, Block.NOTIFY_ALL);
		return true;
	}

	/** The bush and the red shrub: on grass and dirt; bone meal spreads one beside it. */
	public static class SpreadingPlantBlock extends PlantBlock implements Fertilizable {
		public static final MapCodec<SpreadingPlantBlock> CODEC = createCodec(SpreadingPlantBlock::new);
		private static final VoxelShape SHAPE = Block.createCuboidShape(1, 0, 1, 15, 13, 15);

		public SpreadingPlantBlock(Settings settings) {
			super(settings);
		}

		@Override
		protected MapCodec<? extends PlantBlock> getCodec() {
			return CODEC;
		}

		@Override
		protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
			Vec3d offset = state.getModelOffset(world, pos);
			return SHAPE.offset(offset.x, offset.y, offset.z);
		}

		@Override
		public boolean isFertilizable(WorldView world, BlockPos pos, BlockState state) {
			return !spotsBeside(world, pos, this.getDefaultState()).isEmpty();
		}

		@Override
		public boolean canGrow(World world, Random random, BlockPos pos, BlockState state) {
			return true;
		}

		@Override
		public void grow(ServerWorld world, Random random, BlockPos pos, BlockState state) {
			spread(world, random, pos, this.getDefaultState());
		}
	}

	/** Dry grass stands where a dead bush does: sand, terracotta, dirt. */
	public abstract static class DryGrassBlock extends PlantBlock implements Fertilizable {
		protected DryGrassBlock(Settings settings) {
			super(settings);
		}

		@Override
		protected boolean canPlantOnTop(BlockState floor, BlockView world, BlockPos pos) {
			return floor.isIn(BlockTags.DEAD_BUSH_MAY_PLACE_ON);
		}

		@Override
		public boolean canGrow(World world, Random random, BlockPos pos, BlockState state) {
			return true;
		}
	}

	/** Short dry grass: bone meal grows it into tall dry grass. */
	public static class ShortDryGrassBlock extends DryGrassBlock {
		public static final MapCodec<ShortDryGrassBlock> CODEC = createCodec(ShortDryGrassBlock::new);
		private static final VoxelShape SHAPE = Block.createCuboidShape(2, 0, 2, 14, 10, 14);

		public ShortDryGrassBlock(Settings settings) {
			super(settings);
		}

		@Override
		protected MapCodec<? extends PlantBlock> getCodec() {
			return CODEC;
		}

		@Override
		protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
			Vec3d offset = state.getModelOffset(world, pos);
			return SHAPE.offset(offset.x, offset.y, offset.z);
		}

		@Override
		public boolean isFertilizable(WorldView world, BlockPos pos, BlockState state) {
			return true;
		}

		@Override
		public void grow(ServerWorld world, Random random, BlockPos pos, BlockState state) {
			world.setBlockState(pos, TALL_DRY_GRASS.getDefaultState(), Block.NOTIFY_ALL);
		}
	}

	/** Tall dry grass: bone meal spreads short dry grass beside it. */
	public static class TallDryGrassBlock extends DryGrassBlock {
		public static final MapCodec<TallDryGrassBlock> CODEC = createCodec(TallDryGrassBlock::new);
		private static final VoxelShape SHAPE = Block.createCuboidShape(1, 0, 1, 15, 16, 15);

		public TallDryGrassBlock(Settings settings) {
			super(settings);
		}

		@Override
		protected MapCodec<? extends PlantBlock> getCodec() {
			return CODEC;
		}

		@Override
		protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
			Vec3d offset = state.getModelOffset(world, pos);
			return SHAPE.offset(offset.x, offset.y, offset.z);
		}

		@Override
		public boolean isFertilizable(WorldView world, BlockPos pos, BlockState state) {
			return !spotsBeside(world, pos, SHORT_DRY_GRASS.getDefaultState()).isEmpty();
		}

		@Override
		public void grow(ServerWorld world, Random random, BlockPos pos, BlockState state) {
			spread(world, random, pos, SHORT_DRY_GRASS.getDefaultState());
		}
	}

	/** The cactus flower: on top of a cactus, a cactus arm or sand; goes when what holds it does. */
	public static class CactusFlowerBlock extends PlantBlock {
		public static final MapCodec<CactusFlowerBlock> CODEC = createCodec(CactusFlowerBlock::new);
		private static final VoxelShape SHAPE = Block.createCuboidShape(2, 0, 2, 14, 12, 14);

		public CactusFlowerBlock(Settings settings) {
			super(settings);
		}

		@Override
		protected MapCodec<? extends PlantBlock> getCodec() {
			return CODEC;
		}

		@Override
		protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
			return SHAPE;
		}

		@Override
		protected boolean canPlantOnTop(BlockState floor, BlockView world, BlockPos pos) {
			return floor.isOf(Blocks.CACTUS) || CactusArms.isArm(floor) || floor.isIn(BlockTags.SAND);
		}
	}

	/**
	 * A random tick of a cactus: the top of one that has grown all it will (3 high, or its whole shape in a biome with a
	 * cactus shape) now and then flowers. True if it did.
	 */
	public static boolean flowerCactus(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		if (random.nextInt(CACTUS_FLOWER_CHANCE) != 0 || !world.isAir(pos.up()) || !fullGrown(world, pos)) {
			return false;
		}
		BlockState flower = CACTUS_FLOWER.getDefaultState();
		if (!flower.canPlaceAt(world, pos.up())) {
			return false;
		}
		world.setBlockState(pos.up(), flower, Block.NOTIFY_ALL);
		return true;
	}

	private static boolean fullGrown(ServerWorld world, BlockPos top) {
		com.eternalreturn.worldgen.cactus.CactusShapes.Entry entry = com.eternalreturn.worldgen.cactus.CactusShapes.entryFor(world.getBiome(top));
		if (entry != null) {
			@Nullable BlockPos root = com.eternalreturn.worldgen.cactus.CactusShapes.root(world, top);
			return root != null && com.eternalreturn.worldgen.cactus.CactusShapes.next(world, root, entry.shape()) == null;
		}
		int height = 1;
		while (world.getBlockState(top.down(height)).getBlock() instanceof CactusBlock) {
			height++;
		}
		return height >= 3;
	}
}
