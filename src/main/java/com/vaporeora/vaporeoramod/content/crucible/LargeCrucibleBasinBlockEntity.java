package com.vaporeora.vaporeoramod.content.crucible;

import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.dries007.tfc.common.component.mold.IMold;
import net.dries007.tfc.util.data.FluidHeat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public final class LargeCrucibleBasinBlockEntity extends BlockEntity
{
    private final FluidTank tank = new FluidTank(1000, fluid -> FluidHeat.get(fluid.getFluid()) != null)
    {
        @Override
        protected void onContentsChanged()
        {
            setChanged();
        }
    };

    public LargeCrucibleBasinBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.LARGE_CRUCIBLE_BASIN.get(), pos, state);
    }

    public FluidTank tank()
    {
        return tank;
    }

    boolean fillMold(IMold mold)
    {
        final var fluid = tank.getFluid();
        final var heat = FluidHeat.get(fluid.getFluid());
        if (fluid.isEmpty() || heat == null) return false;
        final int accepted = mold.fill(fluid, FluidAction.SIMULATE);
        if (accepted <= 0) return false;
        final int filled = mold.fill(fluid.copyWithAmount(accepted), FluidAction.EXECUTE);
        if (filled <= 0) return false;
        mold.setTemperature(heat.meltTemperature() + 1);
        tank.drain(filled, FluidAction.EXECUTE);
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.put("Tank", tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag.getCompound("Tank"));
    }
}
