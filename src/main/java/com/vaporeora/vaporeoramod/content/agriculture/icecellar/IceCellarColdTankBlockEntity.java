package com.vaporeora.vaporeoramod.content.agriculture.icecellar;

import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModFluids;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * Ice cellar cold water tank. Stores cold water or ice water and consumes it
 * when the adjacent controller asks for cooling. Recovered normal water goes
 * into the output tank and must be drained by the player.
 */
public class IceCellarColdTankBlockEntity extends BlockEntity
{
    private final FluidTank inputTank = new FluidTank(Config.ICE_CELLAR_COLD_TANK_INPUT_CAPACITY.get())
    {
        @Override
        public boolean isFluidValid(FluidStack stack)
        {
            return isColdWater(stack.getFluid()) || isIceWater(stack.getFluid());
        }

        @Override
        protected void onContentsChanged()
        {
            setChanged();
        }
    };

    private final FluidTank outputTank = new FluidTank(Config.ICE_CELLAR_COLD_TANK_OUTPUT_CAPACITY.get())
    {
        @Override
        public boolean isFluidValid(FluidStack stack)
        {
            return stack.getFluid().isSame(Fluids.WATER);
        }

        @Override
        protected void onContentsChanged()
        {
            setChanged();
        }
    };

    private double mbAccumulator;
    private double recoveryAccumulator;
    private long lastCoolTick = Long.MIN_VALUE;

    public IceCellarColdTankBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.ICE_CELLAR_COLD_TANK.get(), pos, state);
    }

    /**
     * @return degrees of cooling actually applied this second.
     */
    public float coolCellar(float currentTemperature, float targetTemperature)
    {
        if (level == null || currentTemperature <= targetTemperature)
        {
            return 0.0f;
        }

        final float coolingPerSecond = coolingPerSecond();
        if (coolingPerSecond <= 0.0f)
        {
            return 0.0f;
        }

        final float scale = Mth.clamp((currentTemperature - targetTemperature) / 2.0f, 0.1f, 1.0f);
        final double mbPerSecond = Config.ICE_CELLAR_COLD_TANK_MB_PER_SECOND.get();
        mbAccumulator += mbPerSecond * scale;
        int mb = (int) Math.floor(mbAccumulator);
        if (mb <= 0)
        {
            return 0.0f;
        }
        mb = Math.min(mb, inputTank.getFluidAmount());
        if (mb <= 0)
        {
            mbAccumulator = 0.0;
            return 0.0f;
        }

        recoveryAccumulator += mb * Config.ICE_CELLAR_COLD_TANK_RECOVERY_RATE.get();
        final int recovered = Math.max(0, (int) Math.floor(recoveryAccumulator));
        if (recovered > 0 && outputTank.fill(new FluidStack(Fluids.WATER, recovered), IFluidHandler.FluidAction.SIMULATE) < recovered)
        {
            return 0.0f; // output full; hold the cold water
        }

        final FluidStack drained = inputTank.drain(mb, IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty())
        {
            return 0.0f;
        }
        mbAccumulator -= drained.getAmount();
        if (recovered > 0)
        {
            outputTank.fill(new FluidStack(Fluids.WATER, recovered), IFluidHandler.FluidAction.EXECUTE);
            recoveryAccumulator -= recovered;
        }

        lastCoolTick = level.getGameTime();
        setChanged();
        final float actual = coolingPerSecond * (drained.getAmount() / (float) mbPerSecond);
        return Math.max(0.0f, actual);
    }

    public float coolingPerSecond()
    {
        final Fluid fluid = inputTank.getFluid().getFluid();
        if (isIceWater(fluid))
        {
            return (float) (double) Config.ICE_CELLAR_ICE_WATER_COOLING_PER_SECOND.get();
        }
        if (isColdWater(fluid))
        {
            return (float) (double) Config.ICE_CELLAR_COLD_WATER_COOLING_PER_SECOND.get();
        }
        return 0.0f;
    }

    public boolean isActive()
    {
        return level != null && lastCoolTick != Long.MIN_VALUE && level.getGameTime() - lastCoolTick <= 40;
    }

    @Nullable
    private IceCellarControllerBlockEntity controller()
    {
        if (level == null)
        {
            return null;
        }
        for (Direction direction : Direction.values())
        {
            final BlockEntity blockEntity = level.getBlockEntity(worldPosition.relative(direction));
            if (blockEntity instanceof IceCellarControllerBlockEntity controller && controller.isValid())
            {
                return controller;
            }
        }
        return null;
    }

    public Component statusComponent()
    {
        final boolean connected = controller() != null;
        final Component fluidName = inputTank.isEmpty()
            ? Component.translatable("message.vaporeora.ice_cellar.cold_tank.empty")
            : inputTank.getFluid().getHoverName();
        return Component.translatable(
            "message.vaporeora.ice_cellar.cold_tank.status",
            connected ? Component.translatable("message.vaporeora.ice_cellar.connected")
                : Component.translatable("message.vaporeora.ice_cellar.not_connected"),
            fluidName,
            inputTank.getFluidAmount(),
            inputTank.getCapacity(),
            outputTank.getFluidAmount(),
            outputTank.getCapacity(),
            isActive() ? Component.translatable("message.vaporeora.ice_cellar.running")
                : Component.translatable("message.vaporeora.ice_cellar.idle")
        ).withStyle(connected ? ChatFormatting.AQUA : ChatFormatting.GRAY);
    }

    public FluidTank getInputTank()
    {
        return inputTank;
    }

    public FluidTank getOutputTank()
    {
        return outputTank;
    }

    public void markChanged()
    {
        setChanged();
    }

    public static boolean isColdWater(Fluid fluid)
    {
        return fluid.isSame(ModFluids.COLD_WATER_SOURCE.get());
    }

    public static boolean isIceWater(Fluid fluid)
    {
        return fluid.isSame(ModFluids.ICE_WATER_SOURCE.get());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.put("InputTank", inputTank.writeToNBT(registries, new CompoundTag()));
        tag.put("OutputTank", outputTank.writeToNBT(registries, new CompoundTag()));
        tag.putDouble("MbAccumulator", mbAccumulator);
        tag.putDouble("RecoveryAccumulator", recoveryAccumulator);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        if (tag.contains("InputTank"))
        {
            inputTank.readFromNBT(registries, tag.getCompound("InputTank"));
        }
        if (tag.contains("OutputTank"))
        {
            outputTank.readFromNBT(registries, tag.getCompound("OutputTank"));
        }
        mbAccumulator = tag.getDouble("MbAccumulator");
        recoveryAccumulator = tag.getDouble("RecoveryAccumulator");
    }
}
