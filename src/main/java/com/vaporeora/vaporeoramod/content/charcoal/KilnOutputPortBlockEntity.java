package com.vaporeora.vaporeoramod.content.charcoal;

import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * A wall block of the charcoal kiln that exposes the kiln's outputs.
 *
 * The port owns no inventory of its own: its item handler points at the kiln's
 * three product slots and its fluid handler points at the kiln's tar buffer.
 * Active output pushes into all adjacent item/fluid containers; the controllers
 * link themselves to the port during their 20-tick structure check.
 */
public class KilnOutputPortBlockEntity extends BlockEntity
{
    private static final int PUSH_INTERVAL = 10;
    private static final int ITEM_PUSH_LIMIT = 8;
    private static final int FLUID_PUSH_LIMIT = 100;

    @Nullable
    private BlockPos controllerPos;

    private final IItemHandler itemHandler = new OutputItemHandler();
    private final IFluidHandler fluidHandler = new OutputFluidHandler();

    public KilnOutputPortBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.KILN_OUTPUT_PORT.get(), pos, state);
    }

    public void setController(BlockPos pos)
    {
        if (!pos.equals(controllerPos))
        {
            controllerPos = pos.immutable();
        }
    }

    @Nullable
    public CharcoalKilnBlockEntity getController()
    {
        if (level == null || controllerPos == null)
        {
            return null;
        }
        return level.getBlockEntity(controllerPos) instanceof CharcoalKilnBlockEntity kiln ? kiln : null;
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }

        if (getController() == null)
        {
            controllerPos = null;
            if (level.getGameTime() % 20 == 0)
            {
                findController();
            }
        }

        if (!getBlockState().getValue(KilnOutputPortBlock.ACTIVE))
        {
            return;
        }
        if (level.getGameTime() % PUSH_INTERVAL != 0)
        {
            return;
        }

        final CharcoalKilnBlockEntity kiln = getController();
        if (kiln == null)
        {
            return;
        }
        pushItems(kiln);
        pushFluid(kiln);
    }

    /**
     * Fallback for when the controller has not linked this port yet: look for a
     * kiln core whose 3x3x2 footprint contains this block.
     */
    private void findController()
    {
        for (BlockPos pos : BlockPos.betweenClosed(
            worldPosition.offset(-2, -1, -2), worldPosition.offset(2, 1, 2)))
        {
            if (level.getBlockEntity(pos) instanceof CharcoalKilnBlockEntity kiln)
            {
                final BlockState state = kiln.getBlockState();
                if (state.getBlock() instanceof CharcoalKilnBlock)
                {
                    final Direction facing = state.getValue(CharcoalKilnBlock.FACING);
                    if (CharcoalKilnStructure.positions(pos, facing).contains(worldPosition))
                    {
                        controllerPos = pos.immutable();
                        return;
                    }
                }
            }
        }
    }

    private void pushItems(CharcoalKilnBlockEntity kiln)
    {
        for (Direction direction : Direction.values())
        {
            final IItemHandler target = level.getCapability(Capabilities.ItemHandler.BLOCK,
                worldPosition.relative(direction), direction.getOpposite());
            if (target == null)
            {
                continue;
            }

            int moved = 0;
            for (int slot = 0; slot < CharcoalKilnBlockEntity.OUTPUT_SLOTS && moved < ITEM_PUSH_LIMIT; slot++)
            {
                final ItemStack stack = kiln.getInventory().getStackInSlot(CharcoalKilnBlockEntity.SLOT_CHARCOAL + slot);
                if (stack.isEmpty())
                {
                    continue;
                }
                final ItemStack toInsert = stack.copyWithCount(Math.min(stack.getCount(), ITEM_PUSH_LIMIT - moved));
                final ItemStack remainder = ItemHandlerHelper.insertItem(target, toInsert, true);
                final int count = toInsert.getCount() - remainder.getCount();
                if (count <= 0)
                {
                    continue;
                }
                final ItemStack extracted = kiln.getInventory()
                    .extractItem(CharcoalKilnBlockEntity.SLOT_CHARCOAL + slot, count, false);
                final ItemStack leftover = ItemHandlerHelper.insertItem(target, extracted, false);
                if (!leftover.isEmpty())
                {
                    // The target accepted less than the simulated amount; put
                    // the rest back so no products are lost.
                    kiln.getInventory().insertItem(CharcoalKilnBlockEntity.SLOT_CHARCOAL + slot, leftover, false);
                }
                moved += extracted.getCount() - leftover.getCount();
            }
        }
    }

    private void pushFluid(CharcoalKilnBlockEntity kiln)
    {
        for (Direction direction : Direction.values())
        {
            int available = Math.min(kiln.getTarBuffer(), FLUID_PUSH_LIMIT);
            if (available <= 0)
            {
                return;
            }
            final IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK,
                worldPosition.relative(direction), direction.getOpposite());
            if (target == null)
            {
                continue;
            }

            final FluidStack stack = new FluidStack(ModFluids.TAR_SOURCE.get(), available);
            final int accepted = target.fill(stack, IFluidHandler.FluidAction.SIMULATE);
            if (accepted <= 0)
            {
                continue;
            }
            final int drained = kiln.drainTar(accepted);
            if (drained > 0)
            {
                target.fill(new FluidStack(ModFluids.TAR_SOURCE.get(), drained),
                    IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }

    public IItemHandler getItemHandler()
    {
        return itemHandler;
    }

    public IFluidHandler getFluidHandler()
    {
        return fluidHandler;
    }

    /**
     * Extract-only view of the kiln's three product slots.
     */
    private class OutputItemHandler implements IItemHandler
    {
        @Override
        public int getSlots()
        {
            return CharcoalKilnBlockEntity.OUTPUT_SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot)
        {
            final CharcoalKilnBlockEntity kiln = getController();
            if (kiln == null || slot < 0 || slot >= getSlots())
            {
                return ItemStack.EMPTY;
            }
            return kiln.getInventory().getStackInSlot(CharcoalKilnBlockEntity.SLOT_CHARCOAL + slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate)
        {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate)
        {
            final CharcoalKilnBlockEntity kiln = getController();
            if (kiln == null || slot < 0 || slot >= getSlots() || amount <= 0)
            {
                return ItemStack.EMPTY;
            }
            return kiln.getInventory().extractItem(CharcoalKilnBlockEntity.SLOT_CHARCOAL + slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot)
        {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            return false;
        }
    }

    /**
     * Extract-only view of the kiln's internal tar buffer.
     */
    private class OutputFluidHandler implements IFluidHandler
    {
        @Override
        public int getTanks()
        {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank)
        {
            final CharcoalKilnBlockEntity kiln = getController();
            if (kiln == null || kiln.getTarBuffer() <= 0)
            {
                return FluidStack.EMPTY;
            }
            return new FluidStack(ModFluids.TAR_SOURCE.get(), kiln.getTarBuffer());
        }

        @Override
        public int getTankCapacity(int tank)
        {
            final CharcoalKilnBlockEntity kiln = getController();
            return kiln == null ? Config.CHARCOAL_KILN_TAR_BUFFER.get() : kiln.getTarCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack)
        {
            return !stack.isEmpty() && stack.getFluid() == ModFluids.TAR_SOURCE.get();
        }

        @Override
        public int fill(FluidStack resource, FluidAction action)
        {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action)
        {
            if (resource.isEmpty() || resource.getFluid() != ModFluids.TAR_SOURCE.get())
            {
                return FluidStack.EMPTY;
            }
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action)
        {
            final CharcoalKilnBlockEntity kiln = getController();
            if (kiln == null || maxDrain <= 0)
            {
                return FluidStack.EMPTY;
            }
            final int amount = Math.min(maxDrain, kiln.getTarBuffer());
            if (amount <= 0)
            {
                return FluidStack.EMPTY;
            }
            if (action.execute())
            {
                kiln.drainTar(amount);
            }
            return new FluidStack(ModFluids.TAR_SOURCE.get(), amount);
        }
    }
}
