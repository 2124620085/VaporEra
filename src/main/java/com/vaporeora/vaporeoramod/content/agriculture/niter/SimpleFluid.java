package com.vaporeora.vaporeoramod.content.agriculture.niter;

import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;

/**
 * Small reusable flowing fluid for the niter chain (urine and niter liquor).
 * It spreads slowly like tar but is otherwise a normal source/flowing pair.
 */
public abstract class SimpleFluid extends BaseFlowingFluid
{
    protected SimpleFluid(Properties properties)
    {
        super(properties);
    }

    @Override
    public int getTickDelay(LevelReader level)
    {
        return 5;
    }

    public static class Source extends SimpleFluid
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

    public static class Flowing extends SimpleFluid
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
