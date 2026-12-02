package com.vaporeora.vaporeoramod.content.charcoal;

import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;

/**
 * Wood tar. Behaves like a viscous fluid: it spreads like water, but at half
 * the speed. The source/flowing pair follows the same pattern as TFC's simple
 * fluids.
 */
public abstract class TarFluid extends BaseFlowingFluid
{
    protected TarFluid(Properties properties)
    {
        super(properties);
    }

    @Override
    public int getTickDelay(LevelReader level)
    {
        return 10;
    }

    public static class Source extends TarFluid
    {
        public Source(Properties properties)
        {
            super(properties);
        }

        @Override
        public boolean isSource(FluidState state)
        {
            return true;
        }

        @Override
        public int getAmount(FluidState state)
        {
            return 8;
        }
    }

    public static class Flowing extends TarFluid
    {
        public Flowing(Properties properties)
        {
            super(properties);
        }

        @Override
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder)
        {
            super.createFluidStateDefinition(builder.add(LEVEL));
        }

        @Override
        public boolean isSource(FluidState state)
        {
            return false;
        }

        @Override
        public int getAmount(FluidState state)
        {
            return state.getValue(LEVEL);
        }
    }
}
