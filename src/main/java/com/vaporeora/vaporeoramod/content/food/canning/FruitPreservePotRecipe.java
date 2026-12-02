package com.vaporeora.vaporeoramod.content.food.canning;

import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import com.vaporeora.vaporeoramod.registry.ModRecipeSerializers;
import net.dries007.tfc.common.blockentities.IPotInventory;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.recipes.PotRecipe;
import net.dries007.tfc.common.recipes.outputs.PotOutput;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * Fruit preserve pot recipe: 4 fruits + 1 sweetener + 100 mB vinegar.
 * Every fruit in the pot becomes the same fruit carrying HIGH_ACID + SUGARED.
 * The sweetener slot is consumed and produces nothing; the recipe is
 * order-independent because it scans the pot slots instead of relying on
 * copy_input output order.
 */
public class FruitPreservePotRecipe extends PotRecipe
{
    public static final MapCodec<FruitPreservePotRecipe> CODEC =
        PotRecipe.CODEC.xmap(FruitPreservePotRecipe::new, recipe -> recipe);

    public static final StreamCodec<RegistryFriendlyByteBuf, FruitPreservePotRecipe> STREAM_CODEC =
        PotRecipe.STREAM_CODEC.map(FruitPreservePotRecipe::new, recipe -> recipe);

    public FruitPreservePotRecipe(PotRecipe base)
    {
        super(base);
    }

    @Override
    public PotOutput getOutput(IPotInventory inventory)
    {
        final List<ItemStack> outputs = new ArrayList<>(4);
        for (int i = inventory.inputStart(); i <= inventory.inputEnd(); i++)
        {
            final ItemStack stack = inventory.getStackInSlot(i);
            if (stack.isEmpty() || CanningHelper.categoryOf(stack) != CanCategory.FRUIT)
            {
                continue;
            }
            final ItemStack preserved = stack.copy();
            preserved.setCount(1);
            CanningHelper.stripAllPreservationTraits(preserved);
            FoodCapability.applyTrait(preserved, ModFoodTraits.HIGH_ACID);
            FoodCapability.applyTrait(preserved, ModFoodTraits.SUGARED);
            outputs.add(preserved);
        }
        return new PreserveOutput(List.copyOf(outputs), getFluidIngredient().amount());
    }

    @Override
    public RecipeSerializer<?> getSerializer()
    {
        return ModRecipeSerializers.FRUIT_PRESERVE.get();
    }

    private record PreserveOutput(List<ItemStack> items, int fluidAmount) implements PotOutput
    {
        @Override
        public void onFinish(IPotInventory inventory)
        {
            for (int i = 0; i < items.size(); i++)
            {
                inventory.setStackInSlot(inventory.inputStart() + i, items.get(i).copy());
            }
            // Consume only the recipe's 100 mB of vinegar; leave any excess.
            final FluidStack fluid = inventory.getFluidInTank(0);
            if (!fluid.isEmpty())
            {
                final FluidStack toDrain = fluid.copy();
                toDrain.setAmount(Math.min(toDrain.getAmount(), fluidAmount));
                inventory.drain(toDrain, IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }
}
