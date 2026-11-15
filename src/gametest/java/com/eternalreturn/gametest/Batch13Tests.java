package com.eternalreturn.gametest;

import com.eternalreturn.EternalReturn;
import com.eternalreturn.blocks.TerracottaBlocks;
import com.eternalreturn.blocks.WoodVariants;
import com.eternalreturn.config.EternalReturnConfig;
import com.eternalreturn.items.BowCharge;
import com.eternalreturn.items.CaveMaps;
import com.eternalreturn.items.PowerTools;
import com.eternalreturn.items.Speargun;
import com.eternalreturn.survival.ArmorWeight;
import com.eternalreturn.villager.BiomeMaps;
import com.eternalreturn.worldgen.Dungeons;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BeehiveBlockEntity;
import net.minecraft.block.MapColor;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.passive.BeeEntity;
import net.minecraft.entity.passive.HorseEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.FilledMapItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.map.MapState;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.LootTables;
import net.minecraft.recipe.CraftingRecipe;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.util.math.random.Random;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.VillagerProfession;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Feature batch 13 (flat runs): the sharpness variants Anti-Aerial and Aberration Slayer; Multishot, Piercing and Quick
 * Charge on bows and Power on crossbows; no slime chunks and slimes from dungeon spawners; armor weight's knockback cut for
 * players and mobs (not horses); falling beehives; terracotta bricks and tiles with their stairs, slabs and walls; wood
 * bookshelves and ladders; the drill and the chainsaw; cave maps; and that a one-biome world's cartographer sells no biome
 * map (their maps are checked in an Eternal Return world, Batch13WorldTests).
 */
public class Batch13Tests implements FabricGameTest {
	public static final String BATCH = "batch13";

	private static void floor(TestContext ctx, Block block) {
		for (int x = 0; x <= 7; x++) {
			for (int z = 0; z <= 7; z++) {
				ctx.setBlockState(x, 0, z, block);
			}
		}
	}

	private static <T extends MobEntity> T still(TestContext ctx, EntityType<T> type, BlockPos pos) {
		T mob = ctx.spawnEntity(type, pos);
		mob.setAiDisabled(true);
		return mob;
	}

	private static RegistryEntry<Enchantment> enchantment(ServerWorld world, Identifier id) {
		return world.getRegistryManager().get(RegistryKeys.ENCHANTMENT).getEntry(id).orElseThrow();
	}

	private static Optional<RecipeEntry<CraftingRecipe>> craft(ServerWorld world, int width, int height, Item... items) {
		List<ItemStack> stacks = new ArrayList<>();
		for (Item item : items) {
			stacks.add(item == null ? ItemStack.EMPTY : new ItemStack(item));
		}
		return world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, CraftingRecipeInput.create(width, height, stacks), world);
	}

	private static ItemStack result(ServerWorld world, int width, int height, Item... items) {
		return craft(world, width, height, items).map(r -> r.value().getResult(world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	// ---------- enchantments ----------

	/** Anti-Aerial hits flying mobs harder, Aberration Slayer End mobs; up to V, and every sharpness variant goes with every other. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH)
	public void sharpnessVariants(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		floor(ctx, Blocks.STONE);
		RegistryEntry<Enchantment> antiAerial = enchantment(world, EternalReturn.id("anti_aerial"));
		RegistryEntry<Enchantment> aberration = enchantment(world, EternalReturn.id("aberration_slayer"));
		ctx.assertTrue(antiAerial.value().getMaxLevel() == 5 && aberration.value().getMaxLevel() == 5, "both go to V");
		for (Item weapon : List.of(Items.IRON_SWORD, Items.IRON_AXE)) {
			ctx.assertTrue(antiAerial.value().isSupportedItem(new ItemStack(weapon)) && aberration.value().isSupportedItem(new ItemStack(weapon)),
					"on " + weapon);
		}
		DamageSource source = world.getDamageSources().generic();
		ItemStack aerial = new ItemStack(Items.IRON_SWORD);
		aerial.addEnchantment(antiAerial, 5);
		ItemStack slayer = new ItemStack(Items.IRON_SWORD);
		slayer.addEnchantment(aberration, 5);
		for (EntityType<? extends MobEntity> type : List.of(EntityType.PHANTOM, EntityType.GHAST, EntityType.BAT, EntityType.BLAZE)) {
			MobEntity flier = still(ctx, type, new BlockPos(3, 2, 3));
			ctx.assertTrue(EnchantmentHelper.getDamage(world, aerial, flier, source, 6.0F) == 18.5F, "Anti-Aerial V: +12.5 on a " + type.getUntranslatedName());
			ctx.assertTrue(EnchantmentHelper.getDamage(world, slayer, flier, source, 6.0F) == 6.0F, "Aberration Slayer nothing on a " + type.getUntranslatedName());
			flier.discard();
		}
		for (EntityType<? extends MobEntity> type : List.of(EntityType.ENDERMAN, EntityType.ENDERMITE, EntityType.SHULKER)) {
			MobEntity ender = still(ctx, type, new BlockPos(3, 1, 3));
			ctx.assertTrue(EnchantmentHelper.getDamage(world, slayer, ender, source, 6.0F) == 18.5F, "Aberration Slayer V: +12.5 on a " + type.getUntranslatedName());
			ctx.assertTrue(EnchantmentHelper.getDamage(world, aerial, ender, source, 6.0F) == 6.0F, "Anti-Aerial nothing on a " + type.getUntranslatedName());
			ender.discard();
		}
		ZombieEntity zombie = still(ctx, EntityType.ZOMBIE, new BlockPos(3, 1, 3));
		ctx.assertTrue(EnchantmentHelper.getDamage(world, aerial, zombie, source, 6.0F) == 6.0F
				&& EnchantmentHelper.getDamage(world, slayer, zombie, source, 6.0F) == 6.0F, "neither on a zombie");
		zombie.discard();
		List<RegistryEntry<Enchantment>> variants = new ArrayList<>();
		for (String id : List.of("minecraft:sharpness", "minecraft:smite", "minecraft:bane_of_arthropods", "eternalreturn:cubism", "eternalreturn:anti_aerial",
				"eternalreturn:aberration_slayer")) {
			variants.add(enchantment(world, Identifier.of(id)));
		}
		for (RegistryEntry<Enchantment> a : variants) {
			for (RegistryEntry<Enchantment> b : variants) {
				if (a != b) {
					ctx.assertTrue(Enchantment.canBeCombined(a, b), a.getIdAsString() + " goes with " + b.getIdAsString());
				}
			}
		}
		ctx.complete();
	}

	/** Multishot, Piercing and Quick Charge go on bows (and work there), Power on crossbows and the speargun (its harpoons too). */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH)
	public void bowAndCrossbowEnchantments(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		floor(ctx, Blocks.STONE);
		RegistryEntry<Enchantment> multishot = enchantment(world, Identifier.ofVanilla("multishot"));
		RegistryEntry<Enchantment> piercing = enchantment(world, Identifier.ofVanilla("piercing"));
		RegistryEntry<Enchantment> quickCharge = enchantment(world, Identifier.ofVanilla("quick_charge"));
		RegistryEntry<Enchantment> power = enchantment(world, Identifier.ofVanilla("power"));
		ItemStack bow = new ItemStack(Items.BOW);
		for (RegistryEntry<Enchantment> e : List.of(multishot, piercing, quickCharge, power)) {
			ctx.assertTrue(e.value().isSupportedItem(bow) && e.value().isSupportedItem(new ItemStack(Items.CROSSBOW))
					&& e.value().isSupportedItem(new ItemStack(Speargun.SPEARGUN)), e.getIdAsString() + " on bows, crossbows and the speargun");
		}
		ctx.assertTrue(!Enchantment.canBeCombined(multishot, piercing), "Multishot and Piercing still rule each other out");
		ctx.assertTrue(Speargun.HARPOON.isIn(TagKey.of(RegistryKeys.ENTITY_TYPE, EternalReturn.id("power_projectiles"))), "Power strengthens harpoons");
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(4, 1, 4));
		try {
			ctx.assertTrue(BowCharge.drawTicks(bow, player) == 20.0F, "a plain bow draws in a second");
			ItemStack quick = new ItemStack(Items.BOW);
			quick.addEnchantment(quickCharge, 1);
			ctx.assertTrue(BowCharge.drawTicks(quick, player) == 15.0F, "Quick Charge I: three quarters of a second, " + BowCharge.drawTicks(quick, player));
			ctx.assertTrue(BowCharge.scaledUseTicks(quick, player, 15) == 20, "so 15 ticks of drawing is a full draw");
			ItemStack many = new ItemStack(Items.BOW);
			many.addEnchantment(multishot, 1);
			ctx.assertTrue(EnchantmentHelper.getProjectileCount(world, many, player, 1) == 3, "Multishot: a bow shoots three arrows");
			ItemStack pierce = new ItemStack(Items.BOW);
			pierce.addEnchantment(piercing, 4);
			ctx.assertTrue(EnchantmentHelper.getProjectilePiercing(world, pierce, new ItemStack(Items.ARROW)) == 4, "Piercing IV: through four");
		} finally {
			FishingTests.disconnect(player);
		}
		ctx.complete();
	}

	// ---------- slimes ----------

	/** No slime chunks: slimes never spawn naturally in one (they do again with mobs.slimeChunks on); spawners still raise them. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = "batch13_slimes")
	public void noSlimeChunks(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		ChunkPos here = new ChunkPos(ctx.getAbsolutePos(BlockPos.ORIGIN));
		ChunkPos slimy = null;
		for (int r = 0; r < 40 && slimy == null; r++) {
			for (int dx = -r; dx <= r && slimy == null; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (ChunkRandom.getSlimeRandom(here.x + dx, here.z + dz, world.getSeed(), 987234911L).nextInt(10) == 0) {
						slimy = new ChunkPos(here.x + dx, here.z + dz);
						break;
					}
				}
			}
		}
		ctx.assertTrue(slimy != null, "no slime chunk nearby");
		world.setChunkForced(slimy.x, slimy.z, true);
		BlockPos spot = new BlockPos(slimy.getStartX() + 8, Math.min(30, world.getBottomY() + 20), slimy.getStartZ() + 8);
		world.setBlockState(spot.down(), Blocks.STONE.getDefaultState());
		world.setBlockState(spot, Blocks.AIR.getDefaultState());
		world.setBlockState(spot.up(), Blocks.AIR.getDefaultState());
		Random random = Random.create(13);
		EternalReturnConfig.MobTweaks mobs = EternalReturnConfig.get().mobs;
		int natural = 0;
		int before = 0;
		try {
			for (int i = 0; i < 400; i++) {
				natural += SlimeEntity.canSpawn(EntityType.SLIME, world, SpawnReason.NATURAL, spot, random) ? 1 : 0;
			}
			mobs.slimeChunks = true;
			for (int i = 0; i < 400; i++) {
				before += SlimeEntity.canSpawn(EntityType.SLIME, world, SpawnReason.NATURAL, spot, random) ? 1 : 0;
			}
		} finally {
			mobs.slimeChunks = false;
			world.setChunkForced(slimy.x, slimy.z, false);
		}
		ctx.assertTrue(natural == 0, "slimes spawned in a slime chunk " + natural + " times in 400");
		ctx.assertTrue(before > 0, "with slime chunks back on they do (else this proves nothing)");
		ctx.assertTrue(SlimeEntity.canSpawn(EntityType.SLIME, world, SpawnReason.SPAWNER, spot, random), "a spawner still raises them");
		ctx.complete();
	}

	/** An Eternal Return overworld dungeon's spawner raises slimes a fifth of the time; vanilla's (no style) are left to vanilla. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH)
	public void dungeonSlimes(TestContext ctx) {
		Random random = Random.create(5);
		int slimes = 0;
		int draws = 2000;
		try {
			Dungeons.end(Dungeons.Style.STONE_BRICKS);
			for (int i = 0; i < draws; i++) {
				slimes += Dungeons.spawnerMob(random) == EntityType.SLIME ? 1 : 0;
			}
			Dungeons.end(Dungeons.Style.NETHER_BRICKS);
			for (int i = 0; i < 200; i++) {
				ctx.assertTrue(Dungeons.spawnerMob(random) != EntityType.SLIME, "no slimes in Nether dungeons");
			}
		} finally {
			Dungeons.end(null);
		}
		ctx.assertTrue(Dungeons.spawnerMob(random) == null, "outside Eternal Return dungeons the mob is vanilla's pick");
		ctx.assertTrue(slimes > draws * 0.15 && slimes < draws * 0.25, "about a fifth slimes: " + slimes + " of " + draws);
		ctx.complete();
	}

	// ---------- armor weight ----------

	/** Armor weight cuts knockback by the same share as speed, for players and mobs; mobs in armor are slower; horses aren't. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH)
	public void heavyArmorSteadies(TestContext ctx) {
		floor(ctx, Blocks.STONE);
		ZombieEntity zombie = still(ctx, EntityType.ZOMBIE, new BlockPos(2, 1, 2));
		double speed = zombie.getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED);
		double knockback = zombie.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE);
		zombie.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		zombie.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		zombie.equipStack(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
		zombie.equipStack(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
		ArmorWeight.update(zombie);
		double heavySpeed = zombie.getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED);
		double heavyKnockback = zombie.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE);
		ctx.assertTrue(Math.abs(heavySpeed - speed * 0.7) < 1e-6, "full diamond: a zombie 30% slower, " + speed + " -> " + heavySpeed);
		ctx.assertTrue(Math.abs(heavyKnockback - knockback - 0.3) < 1e-6, "and 30% steadier, " + knockback + " -> " + heavyKnockback);
		zombie.equipStack(EquipmentSlot.CHEST, ItemStack.EMPTY);
		ArmorWeight.update(zombie);
		ctx.assertTrue(Math.abs(zombie.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE) - knockback - 0.18) < 1e-6,
				"without the chestplate (40% of the set) 18%");
		HorseEntity horse = still(ctx, EntityType.HORSE, new BlockPos(5, 1, 5));
		double horseSpeed = horse.getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED);
		horse.equipStack(EquipmentSlot.BODY, new ItemStack(Items.DIAMOND_HORSE_ARMOR));
		ArmorWeight.update(horse);
		ctx.assertTrue(horse.getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED) == horseSpeed
				&& horse.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE) == 0.0, "a horse in armor is neither slower nor steadier");
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(4, 1, 1));
		try {
			player.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
			ArmorWeight.update(player);
			ctx.assertTrue(Math.abs(player.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE) - 0.06) < 1e-6,
					"an iron chestplate steadies a player 6%: " + player.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE));
		} finally {
			FishingTests.disconnect(player);
		}
		ctx.complete();
	}

	// ---------- beehives ----------

	/** A beehive left with nothing beside it falls, breaks where it lands (dropping itself) and lets its bees out; one held from the side stays. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH, tickLimit = 200)
	public void beehivesFall(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		floor(ctx, Blocks.STONE);
		ctx.setBlockState(2, 5, 2, Blocks.STONE);
		ctx.setBlockState(2, 4, 2, Blocks.BEEHIVE);
		ctx.setBlockState(6, 3, 5, Blocks.STONE);
		ctx.setBlockState(5, 3, 5, Blocks.BEE_NEST);
		BlockPos hive = ctx.getAbsolutePos(new BlockPos(2, 4, 2));
		BeeEntity bee = ctx.spawnEntity(EntityType.BEE, new BlockPos(2, 2, 2));
		if (world.getBlockEntity(hive) instanceof BeehiveBlockEntity entity) {
			entity.tryEnterHive(bee);
		}
		ctx.assertTrue(bee.isRemoved(), "the bee went into the hive");
		ctx.runAtTick(5, () -> {
			ctx.assertTrue(ctx.getBlockState(new BlockPos(2, 4, 2)).isOf(Blocks.BEEHIVE) && ctx.getBlockState(new BlockPos(5, 3, 5)).isOf(Blocks.BEE_NEST),
					"held hives stay");
			ctx.setBlockState(2, 5, 2, Blocks.AIR);
			ctx.setBlockState(5, 4, 5, Blocks.GLASS);
			ctx.setBlockState(5, 4, 5, Blocks.AIR);
		});
		ctx.runAtTick(80, () -> {
			Box area = new Box(ctx.getAbsolutePos(new BlockPos(-1, 0, -1))).union(new Box(ctx.getAbsolutePos(new BlockPos(9, 8, 9))));
			ctx.assertTrue(ctx.getBlockState(new BlockPos(5, 3, 5)).isOf(Blocks.BEE_NEST), "the nest held from the side is still there");
			for (int y = 1; y <= 5; y++) {
				ctx.assertTrue(!ctx.getBlockState(new BlockPos(2, y, 2)).isOf(Blocks.BEEHIVE), "the loose hive fell and broke (still at y " + y + ")");
			}
			List<ItemEntity> drops = world.getEntitiesByClass(ItemEntity.class, area, item -> item.getStack().isOf(Items.BEEHIVE));
			ctx.assertTrue(drops.size() == 1, "it dropped itself: " + drops.size());
			ctx.assertTrue(!world.getEntitiesByClass(BeeEntity.class, area, b -> true).isEmpty(), "its bee came out");
			world.getEntitiesByClass(BeeEntity.class, area, b -> true).forEach(BeeEntity::discard);
			drops.forEach(ItemEntity::discard);
			ctx.complete();
		});
	}

	// ---------- blocks ----------

	/** Terracotta bricks and tiles in 17 colours, stairs, slabs and walls of all three, wood bookshelves and ladders, and their recipes. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH)
	public void terracottaBookshelvesAndLadders(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		ctx.assertTrue(TerracottaBlocks.COLORS.size() == 17, "17 colours of terracotta");
		for (TerracottaBlocks.Colour colour : TerracottaBlocks.COLORS) {
			ctx.assertTrue(colour.all().size() == 11, "terracotta stairs, slab, wall; bricks and theirs; tiles and theirs");
			for (Block block : colour.all()) {
				BlockState state = block.getDefaultState();
				ctx.assertTrue(state.isIn(BlockTags.PICKAXE_MINEABLE) && state.isIn(BlockTags.TERRACOTTA), block + " is a pickaxe's terracotta");
				ctx.assertTrue(block.getHardness() == colour.terracotta().getHardness(), block + " as hard as terracotta");
			}
			ItemStack bricks = result(world, 2, 2, colour.terracotta().asItem(), colour.terracotta().asItem(), colour.terracotta().asItem(), colour.terracotta().asItem());
			ctx.assertTrue(bricks.isOf(colour.bricks().asItem()) && bricks.getCount() == 4, "four terracotta, four bricks: " + bricks);
			ItemStack tiles = result(world, 2, 2, colour.bricks().asItem(), colour.bricks().asItem(), colour.bricks().asItem(), colour.bricks().asItem());
			ctx.assertTrue(tiles.isOf(colour.tiles().asItem()) && tiles.getCount() == 4, "four bricks, four tiles: " + tiles);
		}
		Block wall = Registries.BLOCK.get(EternalReturn.id("red_terracotta_tile_wall"));
		ctx.assertTrue(wall.getDefaultState().isIn(BlockTags.WALLS), "terracotta walls are walls");
		ctx.assertTrue(Registries.BLOCK.get(EternalReturn.id("terracotta_brick_slab")).getDefaultState().isIn(BlockTags.SLABS), "and slabs slabs");

		ItemStack ladders = result(world, 3, 3, Items.STICK, null, Items.STICK, Items.STICK, Items.OAK_PLANKS, Items.STICK, Items.STICK, null, Items.STICK);
		ctx.assertTrue(ladders.isOf(Items.LADDER) && ladders.getCount() == 16, "six sticks round an oak plank: 16 ladders, " + ladders);
		ctx.assertTrue(craft(world, 3, 3, Items.STICK, null, Items.STICK, Items.STICK, Items.STICK, Items.STICK, Items.STICK, null, Items.STICK).isEmpty(),
				"seven sticks make nothing now");
		ItemStack shelf = result(world, 3, 3, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.BOOK, Items.BOOK, Items.BOOK, Items.OAK_PLANKS,
				Items.OAK_PLANKS, Items.OAK_PLANKS);
		ctx.assertTrue(shelf.isOf(Items.BOOKSHELF), "oak planks and books: vanilla's bookshelf");
		ctx.assertTrue(WoodVariants.BOOKSHELVES.size() == 12 && WoodVariants.LADDERS.size() == 12, "12 woods");
		for (int i = 0; i < WoodVariants.BOOKSHELVES.size(); i++) {
			Block bookshelf = WoodVariants.BOOKSHELVES.get(i);
			Block ladder = WoodVariants.LADDERS.get(i);
			String wood = Registries.BLOCK.getId(bookshelf).getPath().replace("_bookshelf", "");
			Item planks = Registries.ITEM.get(wood.equals("maple") || wood.equals("pale_oak") || wood.equals("azalea") ? EternalReturn.id(wood + "_planks")
					: Identifier.ofVanilla(wood + "_planks"));
			ctx.assertTrue(planks != Items.AIR, "planks of " + wood);
			ctx.assertTrue(bookshelf.getDefaultState().isIn(BlockTags.ENCHANTMENT_POWER_PROVIDER) && bookshelf.getDefaultState().isIn(BlockTags.AXE_MINEABLE),
					wood + " bookshelf powers enchanting, axe-mined");
			ctx.assertTrue(ladder.getDefaultState().isIn(BlockTags.CLIMBABLE) && ladder.getDefaultState().isIn(BlockTags.AXE_MINEABLE), wood + " ladder climbs");
			ItemStack woodShelf = result(world, 3, 3, planks, planks, planks, Items.BOOK, Items.BOOK, Items.BOOK, planks, planks, planks);
			ctx.assertTrue(woodShelf.isOf(bookshelf.asItem()), wood + " planks make the " + wood + " bookshelf: " + woodShelf);
			ItemStack woodLadders = result(world, 3, 3, Items.STICK, null, Items.STICK, Items.STICK, planks, Items.STICK, Items.STICK, null, Items.STICK);
			ctx.assertTrue(woodLadders.isOf(ladder.asItem()) && woodLadders.getCount() == 16, "16 " + wood + " ladders: " + woodLadders);
		}
		ctx.complete();
	}

	// ---------- the drill and the chainsaw ----------

	/** The drill takes the 3x3 against the face mined (not much harder blocks), the chainsaw a whole tree; sneaking takes one block. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH, tickLimit = 100)
	public void drillAndChainsaw(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		floor(ctx, Blocks.STONE);
		for (int x = 1; x <= 3; x++) {
			for (int y = 1; y <= 3; y++) {
				ctx.setBlockState(x, y, 5, Blocks.STONE);
			}
		}
		ctx.setBlockState(1, 3, 5, Blocks.OBSIDIAN);
		ctx.setBlockState(3, 1, 5, Blocks.DIRT);
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(2, 1, 2));
		try {
			ItemStack drill = new ItemStack(PowerTools.IRON_DRILL);
			player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, drill);
			PowerTools.mining(player, Direction.NORTH);
			player.interactionManager.tryBreakBlock(ctx.getAbsolutePos(new BlockPos(2, 2, 5)));
			int left = 0;
			for (int x = 1; x <= 3; x++) {
				for (int y = 1; y <= 3; y++) {
					left += ctx.getBlockState(new BlockPos(x, y, 5)).isAir() ? 0 : 1;
				}
			}
			ctx.assertTrue(left == 1 && ctx.getBlockState(new BlockPos(1, 3, 5)).isOf(Blocks.OBSIDIAN), "the drill took the square but the obsidian: " + left + " left");
			ctx.assertTrue(drill.getDamage() == 1, "only the block aimed at wears the drill: " + drill.getDamage());

			ctx.setBlockState(5, 1, 1, Blocks.STONE);
			ctx.setBlockState(5, 2, 1, Blocks.STONE);
			player.setSneaking(true);
			PowerTools.mining(player, Direction.NORTH);
			player.interactionManager.tryBreakBlock(ctx.getAbsolutePos(new BlockPos(5, 1, 1)));
			player.setSneaking(false);
			ctx.assertTrue(ctx.getBlockState(new BlockPos(5, 2, 1)).isOf(Blocks.STONE), "sneaking, just the one block");

			// A tree: a trunk with a branch, natural leaves on top. And a pillar of logs with no leaves (not a tree).
			for (int y = 1; y <= 5; y++) {
				ctx.setBlockState(6, y, 6, Blocks.OAK_LOG);
				ctx.setBlockState(1, y, 1, Blocks.OAK_LOG);
			}
			ctx.setBlockState(5, 5, 7, Blocks.OAK_LOG);
			ctx.setBlockState(6, 6, 6, Blocks.OAK_LEAVES);
			ItemStack chainsaw = new ItemStack(PowerTools.DIAMOND_CHAINSAW);
			player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, chainsaw);
			player.interactionManager.tryBreakBlock(ctx.getAbsolutePos(new BlockPos(6, 1, 6)));
			for (int y = 1; y <= 5; y++) {
				ctx.assertTrue(!ctx.getBlockState(new BlockPos(6, y, 6)).isOf(Blocks.OAK_LOG), "the chainsaw felled the trunk (log left at y " + y + ")");
			}
			ctx.assertTrue(!ctx.getBlockState(new BlockPos(5, 5, 7)).isOf(Blocks.OAK_LOG), "and the branch, corner to corner");
			ctx.assertTrue(chainsaw.getDamage() == 1, "only the log cut wears the chainsaw: " + chainsaw.getDamage());
			player.interactionManager.tryBreakBlock(ctx.getAbsolutePos(new BlockPos(1, 1, 1)));
			ctx.assertTrue(ctx.getBlockState(new BlockPos(1, 2, 1)).isOf(Blocks.OAK_LOG), "a pillar without leaves isn't a tree: one log");

			// Haste speeds both up; neither takes an enchantment.
			float plain = player.getBlockBreakingSpeed(Blocks.OAK_LOG.getDefaultState());
			player.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 200, 1));
			ctx.assertTrue(player.getBlockBreakingSpeed(Blocks.OAK_LOG.getDefaultState()) > plain, "Haste speeds up the chainsaw");
			player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new ItemStack(PowerTools.DIAMOND_DRILL));
			float hasted = player.getBlockBreakingSpeed(Blocks.STONE.getDefaultState());
			player.removeStatusEffect(StatusEffects.HASTE);
			ctx.assertTrue(hasted > player.getBlockBreakingSpeed(Blocks.STONE.getDefaultState()), "and the drill");
		} finally {
			FishingTests.disconnect(player);
		}
		for (Item tool : PowerTools.ALL) {
			ItemStack stack = new ItemStack(tool);
			ctx.assertTrue(!stack.isEnchantable() && tool.getEnchantability() == 0, tool + " can't be enchanted");
			for (RegistryEntry<Enchantment> e : world.getRegistryManager().get(RegistryKeys.ENCHANTMENT).streamEntries().map(e -> (RegistryEntry<Enchantment>) e).toList()) {
				ctx.assertTrue(!e.value().isAcceptableItem(stack), e.getIdAsString() + " doesn't go on " + tool);
			}
		}
		ctx.assertTrue(PowerTools.IRON_DRILL.getDefaultStack().isSuitableFor(Blocks.DIRT.getDefaultState())
				&& PowerTools.IRON_DRILL.getDefaultStack().isSuitableFor(Blocks.IRON_ORE.getDefaultState())
				&& !PowerTools.IRON_DRILL.getDefaultStack().isSuitableFor(Blocks.OBSIDIAN.getDefaultState())
				&& PowerTools.DIAMOND_DRILL.getDefaultStack().isSuitableFor(Blocks.OBSIDIAN.getDefaultState()), "the drill: pickaxe and shovel blocks, by tier");
		ctx.assertTrue(!result(world, 3, 3, null, Items.IRON_INGOT, null, Items.IRON_INGOT, Items.IRON_BLOCK, Items.IRON_INGOT, null, Items.REDSTONE_BLOCK, null).isEmpty(),
				"the iron drill is crafted");
		ctx.complete();
	}

	/** Drills and chainsaws turn up in dungeon, mineshaft and stronghold chests, the diamond ones far rarer. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH, tickLimit = 400)
	public void powerToolLoot(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		for (RegistryKey<LootTable> key : List.of(LootTables.SIMPLE_DUNGEON_CHEST, LootTables.ABANDONED_MINESHAFT_CHEST, LootTables.STRONGHOLD_CORRIDOR_CHEST)) {
			LootTable table = world.getServer().getReloadableRegistries().getLootTable(key);
			int iron = 0;
			int diamond = 0;
			for (int i = 0; i < 3000; i++) {
				var params = new net.minecraft.loot.context.LootContextParameterSet.Builder(world)
						.add(net.minecraft.loot.context.LootContextParameters.ORIGIN, net.minecraft.util.math.Vec3d.ofCenter(ctx.getAbsolutePos(BlockPos.ORIGIN)))
						.build(net.minecraft.loot.context.LootContextTypes.CHEST);
				for (ItemStack stack : table.generateLoot(params)) {
					iron += stack.isOf(PowerTools.IRON_DRILL) || stack.isOf(PowerTools.IRON_CHAINSAW) ? 1 : 0;
					diamond += stack.isOf(PowerTools.DIAMOND_DRILL) || stack.isOf(PowerTools.DIAMOND_CHAINSAW) ? 1 : 0;
					if (stack.getItem() instanceof PowerTools.PowerToolItem) {
						ctx.assertTrue(stack.getDamage() > 0, "found worn");
					}
				}
			}
			ctx.assertTrue(iron > 150 && iron < 350, key.getValue() + ": an iron one in about 8% of chests, " + iron + " in 3000");
			ctx.assertTrue(diamond > 5 && diamond < iron / 4, key.getValue() + ": diamond ones far rarer, " + diamond);
		}
		ctx.complete();
	}

	// ---------- maps ----------

	/**
	 * A cave map draws as TMCW's do, and shows the dark caves too: under a roof, an unlit cave shows dark, a torch lights it to
	 * its floor's own colour and shows as a bright yellow dot; rock (here a pillar) is black.
	 */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH, tickLimit = 300)
	public void caveMapMapsTheCave(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		floor(ctx, Blocks.STONE);
		for (int x = 0; x <= 7; x++) {
			for (int z = 0; z <= 7; z++) {
				ctx.setBlockState(x, 1, z, Blocks.STONE);
				ctx.setBlockState(x, 5, z, Blocks.STONE);
			}
		}
		// A pillar of rock, up past the test's ceiling (the flat test world lies below sea level, so open air anywhere counts as cave).
		for (int y = 2; y <= 40; y++) {
			ctx.setBlockState(1, y, 1, Blocks.STONE);
		}
		ServerPlayerEntity player = FishingTests.survivalPlayer(ctx, new BlockPos(4, 2, 4));
		player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new ItemStack(CaveMaps.CAVE_MAP));
		ItemStack map = CaveMaps.CAVE_MAP.use(world, player, net.minecraft.util.Hand.MAIN_HAND).getValue();
		ctx.assertTrue(map.isOf(Items.FILLED_MAP) && CaveMaps.isCaveMap(map), "using it makes a filled cave map: " + map);
		player.getInventory().selectedSlot = 0;
		player.getInventory().setStack(0, map);
		MapState state = FilledMapItem.getMapState(map, world);
		ctx.assertTrue(state != null, "it has a map");
		java.util.function.Function<BlockPos, Integer> colour = rel -> {
			BlockPos at = ctx.getAbsolutePos(rel);
			return (state.colors[(at.getX() - state.centerX + 64) + (at.getZ() - state.centerZ + 64) * 128] & 0xFF) >> 2;
		};
		java.util.function.Function<BlockPos, Byte> pixel = rel -> {
			BlockPos at = ctx.getAbsolutePos(rel);
			return state.colors[(at.getX() - state.centerX + 64) + (at.getZ() - state.centerZ + 64) * 128];
		};
		ctx.runAtEveryTick(() -> map.inventoryTick(world, player, 0, true));
		ctx.runAtTick(40, () -> {
			ctx.assertTrue(pixel.apply(new BlockPos(6, 2, 6)) == MapColor.STONE_GRAY.getRenderColorByte(MapColor.Brightness.LOWEST),
					"an unlit cave shows dark: " + pixel.apply(new BlockPos(6, 2, 6)));
			ctx.assertTrue(colour.apply(new BlockPos(1, 2, 1)) == MapColor.BLACK.id, "solid rock is black: " + pixel.apply(new BlockPos(1, 2, 1)));
			ctx.setBlockState(5, 2, 5, Blocks.TORCH);
		});
		ctx.runAtTick(120, () -> {
			try {
				ctx.assertTrue(colour.apply(new BlockPos(6, 2, 6)) == MapColor.STONE_GRAY.id, "lit by the torch, its stone floor: " + colour.apply(new BlockPos(6, 2, 6)));
				ctx.assertTrue(colour.apply(new BlockPos(6, 2, 6)) == MapColor.STONE_GRAY.id
						&& pixel.apply(new BlockPos(6, 2, 6)) != MapColor.STONE_GRAY.getRenderColorByte(MapColor.Brightness.LOWEST), "no longer dark");
				ctx.assertTrue(pixel.apply(new BlockPos(5, 2, 5)) == MapColor.YELLOW.getRenderColorByte(MapColor.Brightness.HIGH), "the torch a bright yellow dot");
				ctx.assertTrue(colour.apply(new BlockPos(1, 2, 1)) == MapColor.BLACK.id, "solid rock stays black");
			} finally {
				FishingTests.disconnect(player);
			}
			ctx.complete();
		});
	}

	/** Flowers, carpets and torches between an enchanting table and its bookshelves don't block them; a full block still does. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH)
	public void plantsAndCarpetsLetBookshelvesThrough(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		floor(ctx, Blocks.STONE);
		BlockPos table = ctx.getAbsolutePos(new BlockPos(3, 1, 3));
		ctx.setBlockState(3, 1, 3, Blocks.ENCHANTING_TABLE);
		List<Block> between = List.of(Blocks.POPPY, Blocks.WHITE_CARPET, Blocks.TORCH, Blocks.COBBLESTONE);
		BlockPos[] offsets = {new BlockPos(2, 0, 0), new BlockPos(-2, 0, 0), new BlockPos(0, 0, 2), new BlockPos(0, 0, -2)};
		for (int i = 0; i < 4; i++) {
			BlockPos shelf = table.add(offsets[i]);
			world.setBlockState(shelf, Blocks.BOOKSHELF.getDefaultState());
			world.setBlockState(table.add(offsets[i].getX() / 2, 0, offsets[i].getZ() / 2), between.get(i).getDefaultState());
			boolean reaches = net.minecraft.block.EnchantingTableBlock.canAccessPowerProvider(world, table, offsets[i]);
			ctx.assertTrue(reaches == (between.get(i) != Blocks.COBBLESTONE), between.get(i) + " between: power " + (reaches ? "reaches" : "blocked"));
		}
		ctx.complete();
	}

	/** A pottery sherd ringed by four bricks (sides only) copies itself; the sherd stays in the grid. */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH)
	public void sherdsCopyWithBricks(TestContext ctx) {
		ServerWorld world = ctx.getWorld();
		List<ItemStack> grid = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
		for (int i : new int[]{1, 3, 5, 7}) {
			grid.set(i, new ItemStack(Items.BRICK));
		}
		grid.set(4, new ItemStack(Items.SKULL_POTTERY_SHERD));
		CraftingRecipeInput input = CraftingRecipeInput.create(3, 3, grid);
		var recipe = world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, input, world);
		ctx.assertTrue(recipe.isPresent(), "four bricks round a sherd is a recipe");
		ItemStack copy = recipe.get().value().craft(input, world.getRegistryManager());
		ctx.assertTrue(copy.isOf(Items.SKULL_POTTERY_SHERD) && copy.getCount() == 1, "it makes a copy: " + copy);
		ctx.assertTrue(recipe.get().value().getRemainder(input).get(4).isOf(Items.SKULL_POTTERY_SHERD), "and the sherd stays");
		grid.set(0, new ItemStack(Items.BRICK));
		ctx.assertTrue(world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, CraftingRecipeInput.create(3, 3, grid), world)
				.map(r -> !r.value().craft(CraftingRecipeInput.create(3, 3, grid), world.getRegistryManager()).isOf(Items.SKULL_POTTERY_SHERD)).orElse(true),
				"a brick in a corner breaks it");
		ctx.complete();
	}

	/** In a world of one biome a cartographer has no biome to sell a map to (the maps themselves: Batch13WorldTests). */
	@GameTest(templateName = EMPTY_STRUCTURE, batchId = BATCH)
	public void noBiomeMapInOneBiome(TestContext ctx) {
		VillagerEntity villager = ctx.spawnEntity(EntityType.VILLAGER, new BlockPos(3, 1, 3));
		villager.setVillagerData(villager.getVillagerData().withProfession(VillagerProfession.CARTOGRAPHER));
		ServerWorld world = ctx.getWorld();
		boolean oneBiome = world.getChunkManager().getChunkGenerator().getBiomeSource().getBiomes().size() == 1;
		TradeOffer offer = new BiomeMaps.Factory(12).create(villager, Random.create(1));
		ctx.assertTrue(!oneBiome || offer == null, "nothing to sell in a one-biome world");
		villager.discard();
		ctx.complete();
	}
}
