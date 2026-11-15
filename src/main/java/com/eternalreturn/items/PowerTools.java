package com.eternalreturn.items;

import com.eternalreturn.EternalReturn;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.LeavesBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.MiningToolItem;
import net.minecraft.item.ToolMaterial;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.LootTables;
import net.minecraft.loot.entry.EmptyEntry;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.loot.function.SetDamageLootFunction;
import net.minecraft.loot.provider.number.ConstantLootNumberProvider;
import net.minecraft.loot.provider.number.UniformLootNumberProvider;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The drill and the chainsaw, in iron and diamond. Each breaks many blocks at once:
 * <ul>
 * <li>the drill (block tag eternalreturn:mineable/drill: what a pickaxe or a shovel mines) breaks the 3x3 square lying
 * flat against the face you mine, leaving out blocks much harder than the one you hit (more than 1.5 harder: no obsidian
 * from stone), blocks it can't mine, unbreakable ones and blocks holding something (chests, spawners, furnaces);</li>
 * <li>the chainsaw (an axe's blocks) fells a whole tree from one log: every log joined to it, sideways and corner to corner
 * too, up to MAX_LOGS, as long as the logs touch natural leaves (so a log house comes down a log at a time).</li>
 * </ul>
 * Sneaking breaks just the one block. Only the block aimed at wears the tool (a point each time), not the others it
 * takes with it. They mine a little slower than a
 * pickaxe or axe of their material (iron 4, diamond 6), so Haste speeds them up as it does any tool. They can't be
 * enchanted (no enchantability, in no enchantable tag, so no table, anvil or book takes). Crafted, and found in dungeon,
 * mineshaft and stronghold chests (the diamond ones far rarer).
 */
public final class PowerTools {
	/** The most logs a chainsaw fells at once. */
	public static final int MAX_LOGS = 512;
	/** Blocks beside the one drilled are left out when harder than it by more than this. */
	public static final float HARDER_BY = 1.5F;
	public static final TagKey<Block> DRILL_MINEABLE = TagKey.of(RegistryKeys.BLOCK, EternalReturn.id("mineable/drill"));

	public enum Material implements ToolMaterial {
		IRON(BlockTags.INCORRECT_FOR_IRON_TOOL, 1000, 4.0F, 2.0F, Items.IRON_INGOT),
		DIAMOND(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 5000, 6.0F, 3.0F, Items.DIAMOND);

		private final TagKey<Block> incorrect;
		private final int durability;
		private final float speed;
		private final float damage;
		private final Item repair;

		Material(TagKey<Block> incorrect, int durability, float speed, float damage, Item repair) {
			this.incorrect = incorrect;
			this.durability = durability;
			this.speed = speed;
			this.damage = damage;
			this.repair = repair;
		}

		@Override
		public int getDurability() {
			return this.durability;
		}

		@Override
		public float getMiningSpeedMultiplier() {
			return this.speed;
		}

		@Override
		public float getAttackDamage() {
			return this.damage;
		}

		@Override
		public TagKey<Block> getInverseTag() {
			return this.incorrect;
		}

		@Override
		public int getEnchantability() {
			return 0;
		}

		@Override
		public Ingredient getRepairIngredient() {
			return Ingredient.ofItems(this.repair);
		}
	}

	public enum Kind {
		DRILL, CHAINSAW
	}

	public static final Item IRON_DRILL = register("iron_drill", Kind.DRILL, Material.IRON, 1.0F, -2.8F);
	public static final Item DIAMOND_DRILL = register("diamond_drill", Kind.DRILL, Material.DIAMOND, 1.0F, -2.8F);
	public static final Item IRON_CHAINSAW = register("iron_chainsaw", Kind.CHAINSAW, Material.IRON, 6.0F, -3.1F);
	public static final Item DIAMOND_CHAINSAW = register("diamond_chainsaw", Kind.CHAINSAW, Material.DIAMOND, 5.0F, -3.0F);
	public static final List<Item> ALL = List.of(IRON_DRILL, DIAMOND_DRILL, IRON_CHAINSAW, DIAMOND_CHAINSAW);

	/** The face each player last started or finished mining on (PowerToolFaceMixin), for the drill's square. */
	private static final java.util.Map<ServerPlayerEntity, Direction> FACES = new java.util.WeakHashMap<>();

	public static void mining(ServerPlayerEntity player, Direction face) {
		FACES.put(player, face);
	}

	/** Set while breaking the extra blocks, so they don't set off more of their own. */
	private static final ThreadLocal<Boolean> BREAKING = ThreadLocal.withInitial(() -> false);

	/** Chests that may hold one, and the chance of an iron one and of a diamond one in each. */
	private static final List<RegistryKey<LootTable>> CHESTS = List.of(LootTables.SIMPLE_DUNGEON_CHEST, LootTables.ABANDONED_MINESHAFT_CHEST,
			LootTables.STRONGHOLD_CORRIDOR_CHEST, LootTables.STRONGHOLD_CROSSING_CHEST, LootTables.STRONGHOLD_LIBRARY_CHEST);
	public static final float IRON_CHANCE = 0.08F;
	public static final float DIAMOND_CHANCE = 0.01F;

	private PowerTools() {
	}

	private static Item register(String id, Kind kind, Material material, float damage, float speed) {
		return Registry.register(Registries.ITEM, EternalReturn.id(id), new PowerToolItem(kind, material,
				new Item.Settings().attributeModifiers(MiningToolItem.createAttributeModifiers(material, damage, speed))));
	}

	public static void register() {
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> {
			entries.addAfter(Items.IRON_HOE, IRON_DRILL, IRON_CHAINSAW);
			entries.addAfter(Items.DIAMOND_HOE, DIAMOND_DRILL, DIAMOND_CHAINSAW);
		});
		// One roll in each chest: an iron drill or chainsaw IRON_CHANCE of the time, a diamond one DIAMOND_CHANCE, worn.
		int scale = 1000;
		int iron = Math.round(IRON_CHANCE * scale / 2);
		int diamond = Math.round(DIAMOND_CHANCE * scale / 2);
		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			if (!source.isBuiltin() || !CHESTS.contains(key)) {
				return;
			}
			LootPool.Builder pool = LootPool.builder().rolls(ConstantLootNumberProvider.create(1.0F))
					.with(EmptyEntry.builder().weight(scale - 2 * iron - 2 * diamond));
			for (Item item : List.of(IRON_DRILL, IRON_CHAINSAW, DIAMOND_DRILL, DIAMOND_CHAINSAW)) {
				pool.with(ItemEntry.builder(item).weight(((PowerToolItem) item).material == Material.IRON ? iron : diamond)
						.apply(SetDamageLootFunction.builder(UniformLootNumberProvider.create(0.3F, 0.9F))));
			}
			table.pool(pool);
		});
	}

	public static class PowerToolItem extends MiningToolItem {
		public final Kind kind;
		public final Material material;

		public PowerToolItem(Kind kind, Material material, Item.Settings settings) {
			super(material, kind == Kind.DRILL ? DRILL_MINEABLE : BlockTags.AXE_MINEABLE, settings);
			this.kind = kind;
			this.material = material;
		}

		@Override
		public boolean isEnchantable(ItemStack stack) {
			return false;
		}

		@Override
		public int getEnchantability() {
			return 0;
		}

		@Override
		public boolean postMine(ItemStack stack, World world, BlockState state, BlockPos pos, LivingEntity miner) {
			if (BREAKING.get()) {
				// One of the extra blocks: no wear (only the block aimed at wears the tool).
				return true;
			}
			boolean result = super.postMine(stack, world, state, pos, miner);
			if (!world.isClient && miner instanceof ServerPlayerEntity player && !player.isSneaking() && !BREAKING.get()) {
				List<BlockPos> more = this.kind == Kind.DRILL ? drillArea(player, world, state, pos, stack) : tree(world, state, pos);
				BREAKING.set(true);
				try {
					for (BlockPos at : more) {
						if (player.getMainHandStack() != stack || stack.isEmpty()) {
							break;
						}
						player.interactionManager.tryBreakBlock(at);
					}
				} finally {
					BREAKING.set(false);
				}
			}
			return result;
		}
	}

	/** The other eight blocks of the 3x3 square flat against the face the player mined, that the drill may take. */
	public static List<BlockPos> drillArea(ServerPlayerEntity player, World world, BlockState mined, BlockPos pos, ItemStack drill) {
		Direction face = minedFace(player, pos);
		Direction.Axis axis = face.getAxis();
		float hardness = mined.getHardness(world, pos);
		List<BlockPos> area = new ArrayList<>();
		for (int a = -1; a <= 1; a++) {
			for (int b = -1; b <= 1; b++) {
				if (a == 0 && b == 0) {
					continue;
				}
				BlockPos at = switch (axis) {
					case X -> pos.add(0, a, b);
					case Y -> pos.add(a, 0, b);
					case Z -> pos.add(a, b, 0);
				};
				if (drills(world, at, hardness, drill)) {
					area.add(at);
				}
			}
		}
		return area;
	}

	/** Whether the drill takes this neighbour of a block of the given hardness. */
	public static boolean drills(World world, BlockPos at, float hardness, ItemStack drill) {
		BlockState state = world.getBlockState(at);
		float its = state.getHardness(world, at);
		return !state.isAir() && its >= 0.0F && its <= hardness + HARDER_BY && state.isIn(DRILL_MINEABLE) && drill.isSuitableFor(state)
				&& !state.hasBlockEntity();
	}

	/** The face of the block the player mined: as their game reported it, else the side facing their eyes. */
	public static Direction minedFace(ServerPlayerEntity player, BlockPos pos) {
		Direction face = FACES.get(player);
		if (face != null) {
			return face;
		}
		net.minecraft.util.math.Vec3d eyes = player.getEyePos();
		net.minecraft.util.math.Vec3d centre = net.minecraft.util.math.Vec3d.ofCenter(pos);
		net.minecraft.util.math.Vec3d look = eyes.subtract(centre);
		return Direction.getFacing(look.x, look.y, look.z);
	}

	/**
	 * The rest of the tree a log belongs to: every log joined to it (sides, edges and corners), nearest first, up to
	 * MAX_LOGS; none if they touch no natural leaves (not a tree).
	 */
	public static List<BlockPos> tree(World world, BlockState mined, BlockPos pos) {
		if (!mined.isIn(BlockTags.LOGS)) {
			return List.of();
		}
		Set<BlockPos> seen = new HashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		List<BlockPos> logs = new ArrayList<>();
		seen.add(pos);
		queue.add(pos);
		boolean leaves = false;
		while (!queue.isEmpty() && logs.size() < MAX_LOGS) {
			BlockPos at = queue.poll();
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = -1; dy <= 1; dy++) {
					for (int dz = -1; dz <= 1; dz++) {
						BlockPos next = at.add(dx, dy, dz);
						if (!seen.add(next)) {
							continue;
						}
						BlockState state = world.getBlockState(next);
						if (state.isIn(BlockTags.LOGS)) {
							logs.add(next);
							queue.add(next);
						} else if (state.getBlock() instanceof LeavesBlock && !state.get(LeavesBlock.PERSISTENT)) {
							leaves = true;
						}
					}
				}
			}
		}
		if (!leaves) {
			return List.of();
		}
		logs.sort(Comparator.comparingDouble(log -> log.getSquaredDistance(pos)));
		return logs.size() > MAX_LOGS ? logs.subList(0, MAX_LOGS) : logs;
	}
}
