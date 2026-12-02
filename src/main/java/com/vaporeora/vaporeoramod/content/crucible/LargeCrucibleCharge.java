package com.vaporeora.vaporeoramod.content.crucible;

import net.dries007.tfc.common.component.fluid.FluidContainerInfo;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.common.component.mold.IMold;
import net.dries007.tfc.common.fluids.TFCFluids;
import net.dries007.tfc.common.recipes.HeatingRecipe;
import net.dries007.tfc.util.FluidAlloy;
import net.dries007.tfc.util.Metal;
import net.dries007.tfc.util.data.FluidHeat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

final class LargeCrucibleCharge
{
    private static final FluidContainerInfo TANK = new FluidContainerInfo()
    {
        @Override public int fluidCapacity() { return LargeCrucibleBlockEntity.VISUAL_CAPACITY; }
        @Override public boolean canContainFluid(Fluid fluid) { return FluidHeat.get(fluid) != null; }
    };
    private final FluidAlloy alloy = FluidAlloy.empty();
    private final NonNullList<ItemStack> inputs = NonNullList.withSize(27, ItemStack.EMPTY);

    boolean canPlace(int slot, ItemStack stack)
    {
        final FluidStack output = potentialFluid(stack.copyWithCount(1));
        if (output.isEmpty()) return false;
        int remaining = TANK.fluidCapacity() - alloy.getAmount();
        for (int index = 0; index < inputs.size(); index++)
        {
            if (index != slot) remaining -= potentialFluid(inputs.get(index)).getAmount();
        }
        return remaining >= output.getAmount();
    }

    NonNullList<ItemStack> inputs() { return inputs; }

    CompoundTag composition() { return (CompoundTag) alloy.serializeNBT(); }

    private static FluidStack potentialFluid(ItemStack stack)
    {
        if (stack.isEmpty() || !HeatCapability.has(stack)) return FluidStack.EMPTY;
        final HeatingRecipe recipe = HeatingRecipe.getRecipe(stack);
        if (recipe == null) return FluidStack.EMPTY;
        final FluidStack output = recipe.assembleFluid(stack);
        return output.isEmpty() || !TANK.canContainFluid(output) ? FluidStack.EMPTY : output;
    }

    static boolean isCharge(ItemStack stack)
    {
        return !potentialFluid(stack.copyWithCount(1)).isEmpty();
    }

    boolean tick(Level level, BlockPos pos, float temperature)
    {
        boolean melted = false;
        for (int slot = 0; slot < inputs.size(); slot++)
        {
            final ItemStack input = inputs.get(slot);
            if (input.isEmpty()) continue;
            final var heat = HeatCapability.get(input);
            final HeatingRecipe recipe = HeatingRecipe.getRecipe(input);
            if (heat == null || recipe == null) continue;
            HeatCapability.addTemp(heat, temperature, 2f + temperature * 0.005f);
            if (!recipe.isValidTemperature(heat.getTemperature())) continue;
            final FluidStack result = recipe.assembleFluid(input);
            if (result.isEmpty() || alloy.fill(result, FluidAction.SIMULATE, TANK) != result.getAmount()) continue;
            final ItemStack residue = recipe.assembleItem(input);
            final FluidAlloy updated = alloy.copy();
            if (updated.fill(result, FluidAction.EXECUTE, TANK) != result.getAmount()) continue;
            alloy.copyFrom(updated);
            inputs.set(slot, ItemStack.EMPTY);
            if (!residue.isEmpty()) Block.popResource(level, pos.above(2), residue);
            melted = true;
        }
        return melted;
    }

    int returnInputs(Level level, BlockPos pos)
    {
        int returned = 0;
        for (int slot = 0; slot < inputs.size(); slot++)
        {
            final ItemStack input = inputs.get(slot);
            if (input.isEmpty()) continue;
            returned += input.getCount();
            inputs.set(slot, ItemStack.EMPTY);
            Block.popResource(level, pos, input);
        }
        return returned;
    }

    FluidStack result(Level level)
    {
        return alloy.getResult(level);
    }

    boolean isLiquid(FluidStack stack, float temperature)
    {
        if (stack.isEmpty()) return false;
        final FluidHeat heat = FluidHeat.get(stack.getFluid());
        return heat != null && temperature >= heat.meltTemperature();
    }

    int pendingCount()
    {
        int count = 0;
        for (ItemStack input : inputs)
        {
            count += input.getCount();
        }
        return count;
    }

    int reservedAmount()
    {
        int amount = 0;
        for (ItemStack input : inputs) amount += potentialFluid(input).getAmount();
        return amount;
    }

    FluidStack available(Level level, float temperature)
    {
        if (pendingCount() > 0) return FluidStack.EMPTY;
        final FluidStack result = result(level);
        return isLiquid(result, temperature) && result.getFluid() != TFCFluids.METALS.get(Metal.UNKNOWN).getSource()
            ? result : FluidStack.EMPTY;
    }

    FluidStack transfer(Level level, IFluidHandler receiver, float temperature, int limit, boolean simulate)
    {
        final FluidStack result = available(level, temperature);
        if (receiver == null || result.isEmpty()) return FluidStack.EMPTY;
        final FluidStack batch = result.copyWithAmount(Math.min(result.getAmount(), limit));
        final int accepted = Math.min(batch.getAmount(), receiver.fill(batch, FluidAction.SIMULATE));
        if (accepted <= 0) return FluidStack.EMPTY;
        if (simulate) return batch.copyWithAmount(accepted);
        final int filled = Math.min(accepted, receiver.fill(batch.copyWithAmount(accepted), FluidAction.EXECUTE));
        return filled > 0 ? alloy.drain(level, filled, FluidAction.EXECUTE) : FluidStack.EMPTY;
    }

    FluidStack tap(Level level, IMold mold, float temperature)
    {
        final FluidStack result = available(level, temperature);
        if (result.isEmpty()) return FluidStack.EMPTY;
        final int accepted = mold.fill(result, FluidAction.SIMULATE);
        if (accepted <= 0) return FluidStack.EMPTY;
        final int filled = mold.fill(result.copyWithAmount(accepted), FluidAction.EXECUTE);
        if (filled <= 0) return FluidStack.EMPTY;
        mold.setTemperature(temperature);
        return alloy.drain(level, filled, FluidAction.EXECUTE);
    }

    void save(CompoundTag tag, HolderLookup.Provider registries)
    {
        tag.put("Alloy", alloy.serializeNBT());
        ContainerHelper.saveAllItems(tag, inputs, registries);
    }

    void load(CompoundTag tag, HolderLookup.Provider registries)
    {
        if (tag.contains("Alloy")) alloy.deserializeNBT(tag.getCompound("Alloy"));
        inputs.clear();
        ContainerHelper.loadAllItems(tag, inputs, registries);
    }
}
