package com.vaporeora.vaporeoramod.content.food.canning;

import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModRecipeSerializers;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Crafting-table sealing: one empty can, one hammer, and 1-7 identical food
 * items (one per slot, no stacks). The hammer is a catalyst and is returned;
 * the empty can and the food are consumed. The result can holds all 1-7 foods.
 */
public class CanningFillRecipe extends CustomRecipe
{
    public static final CanningFillRecipe INSTANCE = new CanningFillRecipe();
    public static final int MAX_CONTENTS = 7;

    private CanningFillRecipe()
    {
        super(CraftingBookCategory.MISC);
    }

    @Override
    public boolean matches(CraftingInput input, Level level)
    {
        // First pass: exactly one empty can, and its pre-filled liquid must be
        // supported (empty can = dry pack, still allowed).
        ItemStack emptyCan = ItemStack.EMPTY;
        for (int i = 0; i < input.size(); i++)
        {
            final ItemStack stack = input.getItem(i);
            if (!stack.isEmpty() && stack.is(ModItems.EMPTY_CAN.get()))
            {
                if (!emptyCan.isEmpty())
                {
                    return false;
                }
                emptyCan = stack;
            }
        }
        if (emptyCan.isEmpty())
        {
            return false;
        }
        final PackingLiquid liquid = CanningHelper.packingLiquidOf(emptyCan);
        if (liquid == null)
        {
            return false;
        }

        // Second pass: one hammer plus 1-7 identical single foods.
        ItemStack hammer = ItemStack.EMPTY;
        ItemStack firstFood = ItemStack.EMPTY;
        int foodCount = 0;

        for (int i = 0; i < input.size(); i++)
        {
            final ItemStack stack = input.getItem(i);
            if (stack.isEmpty() || stack.is(ModItems.EMPTY_CAN.get()))
            {
                continue;
            }
            if (stack.is(ModTags.Items.HAMMERS))
            {
                if (!hammer.isEmpty() || stack.getCount() != 1)
                {
                    return false;
                }
                hammer = stack;
            }
            else if (CanningHelper.isCannable(stack)
                && CanningHelper.hasRequiredPackingLiquid(stack, liquid)
                && stack.getCount() == 1)
            {
                if (firstFood.isEmpty())
                {
                    firstFood = stack;
                }
                else if (!FoodCapability.areStacksStackableExceptCreationDate(stack, firstFood))
                {
                    return false;
                }
                if (++foodCount > MAX_CONTENTS)
                {
                    return false;
                }
            }
            else
            {
                return false;
            }
        }

        return !hammer.isEmpty() && foodCount >= 1;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries)
    {
        ItemStack can = ItemStack.EMPTY;
        ItemStack food = ItemStack.EMPTY;
        int foodCount = 0;
        for (int i = 0; i < input.size(); i++)
        {
            final ItemStack stack = input.getItem(i);
            if (stack.isEmpty() || stack.is(ModTags.Items.HAMMERS))
            {
                continue;
            }
            if (stack.is(ModItems.EMPTY_CAN.get()))
            {
                can = stack;
                continue;
            }
            if (food.isEmpty())
            {
                food = stack;
            }
            foodCount++;
        }
        if (can.isEmpty() || food.isEmpty() || foodCount < 1)
        {
            return ItemStack.EMPTY;
        }

        final PackingLiquid liquid = CanningHelper.packingLiquidOf(can);
        if (liquid == null)
        {
            return ItemStack.EMPTY;
        }
        final CanCategory category = CanningHelper.categoryOf(food);
        if (category == null)
        {
            return ItemStack.EMPTY;
        }
        return CanningHelper.createFilledCan(
            food,
            foodCount,
            category,
            liquid,
            CanningHelper.acidOf(food, category),
            CanningHelper.isPreDried(food),
            CanningHelper.isSugared(food)
        );
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input)
    {
        final NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++)
        {
            final ItemStack stack = input.getItem(i);
            if (!stack.isEmpty() && stack.is(ModTags.Items.HAMMERS))
            {
                remaining.set(i, stack.copy());
            }
        }
        return remaining;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height)
    {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer()
    {
        return ModRecipeSerializers.CANNING_FILL.get();
    }
}
