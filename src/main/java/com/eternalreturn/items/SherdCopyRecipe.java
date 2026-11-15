package com.eternalreturn.items;

import com.eternalreturn.EternalReturn;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.SpecialCraftingRecipe;
import net.minecraft.recipe.SpecialRecipeSerializer;
import net.minecraft.recipe.book.CraftingRecipeCategory;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.world.World;

/**
 * Copying a pottery sherd in a crafting table: a sherd (item tag minecraft:decorated_pot_sherds) in the middle with a brick
 * on each of its four sides (the corners empty) makes a copy of the sherd, and the sherd stays in the grid.
 */
public class SherdCopyRecipe extends SpecialCraftingRecipe {
	public static final RecipeSerializer<SherdCopyRecipe> SERIALIZER = Registry.register(Registries.RECIPE_SERIALIZER, EternalReturn.id("pottery_sherd_copy"),
			new SpecialRecipeSerializer<>(SherdCopyRecipe::new));

	public SherdCopyRecipe(CraftingRecipeCategory category) {
		super(category);
	}

	public static void register() {
	}

	/** The slot of the sherd (the middle), or -1 unless the grid is a sherd with a brick on each side and nothing in the corners. */
	private static int disc(CraftingRecipeInput input) {
		if (input.getWidth() != 3 || input.getHeight() != 3) {
			return -1;
		}
		for (int i = 0; i < 9; i++) {
			ItemStack stack = input.getStackInSlot(i);
			boolean ok = switch (i) {
				case 4 -> stack.isIn(ItemTags.DECORATED_POT_SHERDS);
				case 1, 3, 5, 7 -> stack.isOf(Items.BRICK);
				default -> stack.isEmpty();
			};
			if (!ok) {
				return -1;
			}
		}
		return 4;
	}

	@Override
	public boolean matches(CraftingRecipeInput input, World world) {
		return disc(input) != -1;
	}

	@Override
	public ItemStack craft(CraftingRecipeInput input, RegistryWrapper.WrapperLookup lookup) {
		int disc = disc(input);
		return disc == -1 ? ItemStack.EMPTY : input.getStackInSlot(disc).copyWithCount(1);
	}

	/** The sherd stays. */
	@Override
	public DefaultedList<ItemStack> getRemainder(CraftingRecipeInput input) {
		DefaultedList<ItemStack> left = DefaultedList.ofSize(input.getSize(), ItemStack.EMPTY);
		int disc = disc(input);
		if (disc != -1) {
			left.set(disc, input.getStackInSlot(disc).copyWithCount(1));
		}
		return left;
	}

	@Override
	public boolean fits(int width, int height) {
		return width >= 3 && height >= 3;
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return SERIALIZER;
	}
}
