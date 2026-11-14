package com.eternalreturn.blocks;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.weather.Wind;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.MapColor;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.enums.NoteBlockInstrument;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.function.BooleanBiFunction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * The wind vane and the windmill (docs/weather.md, Wind): both turn with the wind (WindBlockEntity, drawn by the client's
 * WindBlockRenderer) and give a redstone signal, checked each second like a daylight detector's. The vane's arrow points
 * into the wind, and its signal is 15 when the wind blows the way its base points (the way its placer faced), less as
 * the wind turns away, 0 from the side or behind or with no wind. The windmill's sails face its placer and spin faster
 * the harder the wind blows; its signal is the wind's strength there, 0 to 15, less where it is sheltered. Models,
 * blockstates, recipes and loot tables are written by tools/wind/build_wind.py.
 */
public final class WindBlocks {
	public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
	public static final IntProperty POWER = Properties.POWER;

	public static final Block WIND_VANE = block("wind_vane", new WindVaneBlock(AbstractBlock.Settings.create().mapColor(MapColor.IRON_GRAY)
			.instrument(NoteBlockInstrument.IRON_XYLOPHONE).strength(1.5F).sounds(BlockSoundGroup.METAL).nonOpaque()));
	public static final Block WINDMILL = block("windmill", new WindmillBlock(AbstractBlock.Settings.create().mapColor(MapColor.OAK_TAN)
			.instrument(NoteBlockInstrument.BASS).strength(1.0F).sounds(BlockSoundGroup.WOOD).nonOpaque().burnable()));
	public static final BlockEntityType<WindBlockEntity> WIND_BLOCK_ENTITY = Registry.register(Registries.BLOCK_ENTITY_TYPE, EternalReturn.id("wind"),
			BlockEntityType.Builder.create(WindBlockEntity::new, WIND_VANE, WINDMILL).build());

	private WindBlocks() {
	}

	private static Block block(String name, Block block) {
		Registry.register(Registries.BLOCK, EternalReturn.id(name), block);
		Registry.register(Registries.ITEM, EternalReturn.id(name), new BlockItem(block, new Item.Settings()));
		return block;
	}

	public static void register() {
		com.eternalreturn.weather.WindSoundEvents.register();
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.REDSTONE).register(entries -> {
			entries.addAfter(Items.DAYLIGHT_DETECTOR, WIND_VANE);
			entries.addAfter(WIND_VANE, WINDMILL);
		});
	}

	/** The way a horizontal direction points, as the wind's angle (0 east, a quarter turn south). */
	public static float angleOf(Direction direction) {
		return (float) Math.atan2(direction.getOffsetZ(), direction.getOffsetX());
	}

	/** What both blocks share: facing, a redstone signal kept up to date each second, a block entity that turns. */
	public abstract static class WindBlock extends BlockWithEntity {
		protected WindBlock(AbstractBlock.Settings settings) {
			super(settings);
			this.setDefaultState(this.stateManager.getDefaultState().with(FACING, Direction.NORTH).with(POWER, 0));
		}

		/** The signal this block gives now. */
		public abstract int power(World world, BlockPos pos, BlockState state);

		@Override
		protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
			builder.add(FACING, POWER);
		}

		@Override
		protected BlockRenderType getRenderType(BlockState state) {
			return BlockRenderType.MODEL;
		}

		@Override
		protected boolean emitsRedstonePower(BlockState state) {
			return true;
		}

		@Override
		protected int getWeakRedstonePower(BlockState state, BlockView world, BlockPos pos, Direction direction) {
			return state.get(POWER);
		}

		@Override
		protected BlockState rotate(BlockState state, BlockRotation rotation) {
			return state.with(FACING, rotation.rotate(state.get(FACING)));
		}

		@Override
		protected BlockState mirror(BlockState state, BlockMirror mirror) {
			return state.rotate(mirror.getRotation(state.get(FACING)));
		}

		@Override
		protected boolean hasSidedTransparency(BlockState state) {
			return true;
		}

		@Nullable
		@Override
		public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
			return new WindBlockEntity(pos, state);
		}

		@Nullable
		@Override
		public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
			return validateTicker(type, WIND_BLOCK_ENTITY, world.isClient ? WindBlockEntity::clientTick : WindBlockEntity::serverTick);
		}
	}

	public static final class WindVaneBlock extends WindBlock {
		public static final MapCodec<WindVaneBlock> CODEC = createCodec(WindVaneBlock::new);
		private static final VoxelShape SHAPE = VoxelShapes.union(Block.createCuboidShape(3.0, 0.0, 3.0, 13.0, 2.0, 13.0),
				Block.createCuboidShape(7.0, 2.0, 7.0, 9.0, 16.0, 9.0));

		public WindVaneBlock(AbstractBlock.Settings settings) {
			super(settings);
		}

		@Override
		protected MapCodec<? extends BlockWithEntity> getCodec() {
			return CODEC;
		}

		@Override
		protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
			return SHAPE;
		}

		@Override
		public BlockState getPlacementState(ItemPlacementContext ctx) {
			return this.getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing());
		}

		/** 15 when the wind blows the way the base points, less as it turns away, 0 from the side, behind or with no wind. */
		@Override
		public int power(World world, BlockPos pos, BlockState state) {
			if (Wind.baseSpeed(world) <= 0.001F) {
				return 0;
			}
			float off = Wind.angle(world) - angleOf(state.get(FACING));
			return MathHelper.clamp(Math.round(15.0F * Math.max(0.0F, MathHelper.cos(off))), 0, 15);
		}
	}

	public static final class WindmillBlock extends WindBlock {
		public static final MapCodec<WindmillBlock> CODEC = createCodec(WindmillBlock::new);
		private static final VoxelShape[] SHAPES = new VoxelShape[4];

		static {
			// The housing (north-facing: sails on the north side) and the post under it, turned for each facing.
			for (Direction facing : Direction.Type.HORIZONTAL) {
				VoxelShape housing = turned(facing, 5.0, 9.0, 3.0, 11.0, 15.0, 13.0);
				VoxelShape hub = turned(facing, 6.5, 10.5, 0.0, 9.5, 13.5, 3.0);
				VoxelShape post = Block.createCuboidShape(7.0, 0.0, 7.0, 9.0, 9.0, 9.0);
				SHAPES[facing.getHorizontal()] = VoxelShapes.combineAndSimplify(VoxelShapes.union(housing, hub), post, BooleanBiFunction.OR);
			}
		}

		public WindmillBlock(AbstractBlock.Settings settings) {
			super(settings);
		}

		/** A box given for a north-facing windmill, turned to face this way. */
		private static VoxelShape turned(Direction facing, double x1, double y1, double z1, double x2, double y2, double z2) {
			return switch (facing) {
				case SOUTH -> Block.createCuboidShape(16.0 - x2, y1, 16.0 - z2, 16.0 - x1, y2, 16.0 - z1);
				case EAST -> Block.createCuboidShape(16.0 - z2, y1, x1, 16.0 - z1, y2, x2);
				case WEST -> Block.createCuboidShape(z1, y1, 16.0 - x2, z2, y2, 16.0 - x1);
				default -> Block.createCuboidShape(x1, y1, z1, x2, y2, z2);
			};
		}

		@Override
		protected MapCodec<? extends BlockWithEntity> getCodec() {
			return CODEC;
		}

		@Override
		protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
			return SHAPES[state.get(FACING).getHorizontal()];
		}

		@Override
		public BlockState getPlacementState(ItemPlacementContext ctx) {
			return this.getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
		}

		/** The wind's strength here, 0 to 15, less where it is sheltered. */
		@Override
		public int power(World world, BlockPos pos, BlockState state) {
			float level = Wind.level(world, pos);
			if (level <= 0.0F) {
				return 0;
			}
			return MathHelper.clamp(Math.round(15.0F * level * Wind.exposure(world, pos)), 0, 15);
		}
	}
}
