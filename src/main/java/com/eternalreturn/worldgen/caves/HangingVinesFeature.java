package com.eternalreturn.worldgen.caves;

import com.eternalreturn.EternalReturn;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.VineBlock;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

/**
 * Vines hanging in a cave (the mossy caves): from a spot under a ceiling (or the ceiling block itself, as
 * eternalreturn:cave_surface gives it), a vine clinging to the ceiling and to the wall beside it, hanging on down that wall
 * 2 to 7 blocks, each lower vine holding to the same sides as the one above (as vines grow down). Where no wall is beside
 * the spot, a single vine on the ceiling.
 */
public class HangingVinesFeature extends Feature<DefaultFeatureConfig> {
	public static final Feature<DefaultFeatureConfig> FEATURE = Registry.register(Registries.FEATURE, EternalReturn.id("hanging_vines"), new HangingVinesFeature());

	public HangingVinesFeature() {
		super(DefaultFeatureConfig.CODEC);
	}

	public static void register() {
		// Loads the feature.
	}

	@Override
	public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
		StructureWorldAccess world = context.getWorld();
		Random random = context.getRandom();
		BlockPos pos = context.getOrigin();
		if (!world.getBlockState(pos).isAir()) {
			pos = pos.down();
		}
		if (!world.getBlockState(pos).isAir() || !VineBlock.shouldConnectTo(world, pos.up(), Direction.DOWN)) {
			return false;
		}
		BlockState vine = Blocks.VINE.getDefaultState().with(VineBlock.UP, true);
		boolean side = false;
		for (Direction direction : Direction.Type.HORIZONTAL.getShuffled(random)) {
			if (VineBlock.shouldConnectTo(world, pos.offset(direction), direction)) {
				vine = vine.with(VineBlock.getFacingProperty(direction), true);
				side = true;
				break;
			}
		}
		world.setBlockState(pos, vine, net.minecraft.block.Block.NOTIFY_LISTENERS);
		if (!side) {
			return true;
		}
		BlockState hanging = vine.with(VineBlock.UP, false);
		int length = 2 + random.nextInt(6);
		BlockPos.Mutable at = pos.mutableCopy();
		for (int i = 0; i < length; i++) {
			at.move(Direction.DOWN);
			if (!world.getBlockState(at).isAir()) {
				break;
			}
			world.setBlockState(at, hanging, net.minecraft.block.Block.NOTIFY_LISTENERS);
		}
		return true;
	}
}
