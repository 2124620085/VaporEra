package com.vaporeora.vaporeoramod.content.fuel;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.tool.PoweredToolHelper;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Simple no-GUI filling station. It holds exactly one powered tool and one wood
 * tar tank, and slowly transfers tar into the tool every tick. Right-clicking
 * with a tool inserts it; sneak-right-clicking empty-handed takes it back.
 */
public class OilFillerBlockEntity extends BlockEntity
{
    private final ItemStackHandler inventory = new ItemStackHandler(1)
    {
        @Override
        protected void onContentsChanged(int slot)
        {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            return PoweredToolHelper.isPoweredTool(stack);
        }

        @Override
        public int getSlotLimit(int slot)
        {
            return 1;
        }
    };

    private final FluidTank tank = new FluidTank(Config.OIL_FILLER_TANK_CAPACITY.get())
    {
        @Override
        public boolean isFluidValid(FluidStack stack)
        {
            return stack.getFluid().is(ModTags.Fluids.TOOL_FUEL);
        }

        @Override
        protected void onContentsChanged()
        {
            setChanged();
        }
    };

    public OilFillerBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.OIL_FILLER.get(), pos, state);
    }

    public ItemStackHandler getInventory()
    {
        return inventory;
    }

    public FluidTank getTank()
    {
        return tank;
    }

    public boolean tryInsertTool(Player player, ItemStack stack)
    {
        if (!PoweredToolHelper.isPoweredTool(stack))
        {
            return false;
        }
        if (!inventory.getStackInSlot(0).isEmpty())
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.oil_filler.busy"), true);
            return false;
        }

        inventory.setStackInSlot(0, stack.copyWithCount(1));
        stack.shrink(1);
        player.displayClientMessage(Component.translatable("message.vaporeora.oil_filler.inserted"), true);
        return true;
    }

    public boolean tryExtractTool(Player player)
    {
        final ItemStack tool = inventory.extractItem(0, 1, false);
        if (tool.isEmpty())
        {
            return false;
        }
        if (!player.getInventory().add(tool))
        {
            player.drop(tool, false);
        }
        player.displayClientMessage(Component.translatable("message.vaporeora.oil_filler.extracted"), true);
        return true;
    }

    public void serverTick()
    {
        final ItemStack tool = inventory.getStackInSlot(0);
        if (tool.isEmpty() || tank.getFluidAmount() <= 0)
        {
            return;
        }

        final int fuel = PoweredToolHelper.getFuel(tool);
        final int max = PoweredToolHelper.getMaxFuel();
        if (fuel >= max)
        {
            return;
        }

        final int amount = Math.min(
            Config.OIL_FILLER_FILL_PER_TICK.get(),
            Math.min(tank.getFluidAmount(), max - fuel)
        );
        if (amount <= 0)
        {
            return;
        }

        tank.drain(amount, IFluidHandler.FluidAction.EXECUTE);
        PoweredToolHelper.setFuel(tool, fuel + amount);
        setChanged();
    }

    public Component getStatus()
    {
        final ItemStack tool = inventory.getStackInSlot(0);
        final Component toolText = tool.isEmpty()
            ? Component.translatable("message.vaporeora.oil_filler.no_tool")
            : Component.translatable(
                "message.vaporeora.oil_filler.tool",
                PoweredToolHelper.getFuel(tool),
                PoweredToolHelper.getMaxFuel()
            );
        return Component.translatable(
            "message.vaporeora.oil_filler.status",
            tank.getFluidAmount(),
            tank.getCapacity(),
            toolText
        );
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.put("Inventory", inventory.serializeNBT(registries));
        tag.put("Tank", tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        tank.readFromNBT(registries, tag.getCompound("Tank"));
    }
}
