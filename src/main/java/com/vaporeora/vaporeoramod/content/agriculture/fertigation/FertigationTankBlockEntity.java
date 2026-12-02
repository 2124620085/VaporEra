package com.vaporeora.vaporeoramod.content.agriculture.fertigation;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * Stores liquid fertilizer and exposes it as a block fluid capability.
 * The tank only accepts fluids recognized by {@link LiquidFertilizerProfile}.
 */
public class FertigationTankBlockEntity extends BlockEntity implements MenuProvider
{
    public enum Status
    {
        NO_PIPE,
        NO_FLUID,
        READY
    }

    private final FluidTank tank = new FluidTank(Config.FERTIGATION_TANK_CAPACITY.get())
    {
        @Override
        public boolean isFluidValid(FluidStack stack)
        {
            return LiquidFertilizerProfile.forStack(stack) != null;
        }

        @Override
        protected void onContentsChanged()
        {
            FertigationTankBlockEntity.this.setChanged();
        }
    };

    public FertigationTankBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.FERTIGATION_TANK.get(), pos, state);
    }

    public FluidTank getTank()
    {
        return tank;
    }

    public int getFluidAmount()
    {
        return tank.getFluidAmount();
    }

    public int getCapacity()
    {
        return tank.getCapacity();
    }

    public int getFluidPermille()
    {
        final int capacity = tank.getCapacity();
        return capacity <= 0 ? 0 : tank.getFluidAmount() * 1000 / capacity;
    }

    public Status getStatus()
    {
        if (level == null)
        {
            return Status.NO_PIPE;
        }
        boolean pipe = false;
        for (Direction direction : Direction.Plane.HORIZONTAL)
        {
            if (FertilizerNetwork.isPipeNode(level.getBlockState(worldPosition.relative(direction))))
            {
                pipe = true;
                break;
            }
        }
        if (!pipe)
        {
            return Status.NO_PIPE;
        }
        return tank.isEmpty() ? Status.NO_FLUID : Status.READY;
    }

    public void markChanged()
    {
        setChanged();
    }

    public void dropContents()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        final int amount = tank.getFluidAmount();
        if (amount <= 0)
        {
            return;
        }
        final int buckets = amount / 1000;
        for (int i = 0; i < buckets; i++)
        {
            net.minecraft.world.level.block.Block.popResource(level, worldPosition,
                new ItemStack(ModItems.LIQUID_FERTILIZER_BUCKET.get()));
        }
        tank.drain(amount, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
    }

    @Override
    public Component getDisplayName()
    {
        return Component.translatable("block.vaporeora.fertigation_tank");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player)
    {
        return new FertigationTankMenu(containerId, playerInventory, this);
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, net.minecraft.network.RegistryFriendlyByteBuf buffer)
    {
        buffer.writeBlockPos(worldPosition);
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
