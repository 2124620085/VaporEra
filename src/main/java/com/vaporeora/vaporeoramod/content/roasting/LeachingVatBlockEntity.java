package com.vaporeora.vaporeoramod.content.roasting;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.common.blockentities.CrucibleBlockEntity;
import net.dries007.tfc.common.fluids.TFCFluids;
import net.dries007.tfc.util.Metal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Leaching vat: dearsenized dust + water -> molten zinc + iron slag + arsenic slag.
 *
 * The vat is the small molten-zinc buffer in front of a TFC crucible. It pushes
 * zinc into an adjacent TFC crucible, which is the large heated buffer and the
 * native source for TFC casting channels/mold tables. If the zinc sits in the
 * vat too long it degrades to low-yield zinc bloom; the crucible's own heat
 * requirement handles the "keep it hot" part at the casting stage.
 */
public class LeachingVatBlockEntity extends BlockEntity implements MenuProvider
{
    public static final int SLOT_INPUT = 0;
    public static final int SLOT_IRON_SLAG = 1;
    public static final int SLOT_ARSENIC_SLAG = 2;
    public static final int SLOT_ZINC_BLOOM = 3;
    public static final int SLOT_COUNT = 4;

    private int progress;
    private long lastZincActivity;
    private long lastDegradeCheck;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOT_COUNT)
    {
        @Override
        protected void onContentsChanged(int slot)
        {
            if (slot == SLOT_INPUT)
            {
                progress = 0;
            }
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot)
        {
            return slot == SLOT_INPUT ? 16 : 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            return slot == SLOT_INPUT && stack.is(ModItems.DEARSENIZED_DUST.get());
        }
    };

    private final FluidTank waterTank = new FluidTank(Config.LEACHING_WATER_TANK.get())
    {
        @Override
        public boolean isFluidValid(FluidStack stack)
        {
            return stack.getFluid().isSame(Fluids.WATER);
        }
    };

    private final FluidTank zincTank = new FluidTank(Config.LEACHING_ZINC_TANK.get())
    {
        @Override
        public boolean isFluidValid(FluidStack stack)
        {
            return stack.getFluid().isSame(zincFluid());
        }
    };

    public LeachingVatBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.LEACHING_VAT.get(), pos, state);
    }

    public static Fluid zincFluid()
    {
        return TFCFluids.METALS.get(Metal.ZINC).getSource();
    }

    public ItemStackHandler getInventory()
    {
        return inventory;
    }

    public FluidTank getWaterTank()
    {
        return waterTank;
    }

    public FluidTank getZincTank()
    {
        return zincTank;
    }

    public int getProgress()
    {
        return progress;
    }

    public int getProcessTime()
    {
        return Math.max(20, Config.LEACHING_TIME_PER_BATCH.get());
    }

    public void markChanged()
    {
        setChanged();
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        if (level.getGameTime() % 20 == 0)
        {
            pushZincToCrucibles();
        }
        degradeZincIfStale();
        tickLeaching();
    }

    /**
     * Pushes molten zinc into the top of an adjacent TFC crucible. The crucible
     * is the large heated buffer and the block TFC casting channels recognize.
     */
    private void pushZincToCrucibles()
    {
        if (zincTank.isEmpty())
        {
            return;
        }

        int budget = Math.max(1, Config.LEACHING_ZINC_PUSH_PER_SECOND.get());
        for (Direction direction : Direction.values())
        {
            if (budget <= 0)
            {
                break;
            }
            if (!(level.getBlockEntity(worldPosition.relative(direction)) instanceof CrucibleBlockEntity crucible))
            {
                continue;
            }

            // Top is the insert-only side of a TFC crucible; this works whether
            // the vat is above, below or beside the crucible.
            final IFluidHandler handler = crucible.getSidedFluidInventory(Direction.UP);
            if (handler == null)
            {
                continue;
            }

            final int amount = Math.min(budget, zincTank.getFluidAmount());
            final int accepted = handler.fill(new FluidStack(zincFluid(), amount), IFluidHandler.FluidAction.SIMULATE);
            if (accepted <= 0)
            {
                continue;
            }

            final int filled = handler.fill(new FluidStack(zincFluid(), accepted), IFluidHandler.FluidAction.EXECUTE);
            if (filled > 0)
            {
                zincTank.drain(filled, IFluidHandler.FluidAction.EXECUTE);
                budget -= filled;
                markZincActivity();
                setChanged();
            }
        }
    }

    private void tickLeaching()
    {
        final ItemStack input = inventory.getStackInSlot(SLOT_INPUT);
        if (input.isEmpty() || !input.is(ModItems.DEARSENIZED_DUST.get()))
        {
            progress = 0;
            return;
        }

        final int total = DearsenizedDustItem.total(input);
        if (total <= 0 || waterTank.getFluidAmount() < Config.LEACHING_WATER_PER_BATCH.get())
        {
            progress = 0;
            return;
        }

        final int batch = Math.min(Math.max(1, Config.LEACHING_BATCH.get()), total);
        final Preview preview = previewLeaching(input, batch);
        if (!canAccept(SLOT_IRON_SLAG, ModItems.IRON_SLAG.get(), preview.ironSlag)
            || !canAccept(SLOT_ARSENIC_SLAG, ModItems.ARSENIC_SLAG.get(), preview.arsenicSlag))
        {
            progress = 0;
            return;
        }

        progress++;
        if (progress >= getProcessTime())
        {
            finishLeaching(input, batch, preview);
        }
    }

    private Preview previewLeaching(ItemStack input, int batch)
    {
        final CompoundTag tag = DearsenizedDustItem.mixture(input);
        final int zinc = Math.max(0, tag.getInt(DearsenizedDustItem.ZINC));
        final int iron = Math.max(0, tag.getInt(DearsenizedDustItem.IRON));
        final int arsenic = Math.max(0, tag.getInt(DearsenizedDustItem.ARSENIC));
        final int total = zinc + iron + arsenic;
        final int[] take = takeProportional(zinc, iron, arsenic, Math.min(batch, total));

        final int zincOut = Math.min(take[0],
            (int) Math.round(take[0] * Config.LEACHING_ZINC_RECOVERY.get()));
        final int ironOut = Math.min(take[1],
            (int) Math.round(take[1] * Config.LEACHING_IRON_RECOVERY.get()));
        final int arsenicOut = take[2];
        final int zincMb = zincOut * Math.max(1, Config.LEACHING_ZINC_MB_PER_UNIT.get());
        return new Preview(take[0], take[1], take[2], zincOut, ironOut, arsenicOut, zincMb);
    }

    private void finishLeaching(ItemStack input, int batch, Preview preview)
    {
        // Keep a small amount of zinc as free metal; the rest goes to the tank.
        if (preview.zincMb > 0)
        {
            final int filled = zincTank.fill(new FluidStack(zincFluid(), preview.zincMb),
                IFluidHandler.FluidAction.EXECUTE);
            if (filled > 0)
            {
                markZincActivity();
            }
        }

        addToOutput(SLOT_IRON_SLAG, ModItems.IRON_SLAG.get(), preview.ironSlag);
        addToOutput(SLOT_ARSENIC_SLAG, ModItems.ARSENIC_SLAG.get(), preview.arsenicSlag);
        waterTank.drain(Config.LEACHING_WATER_PER_BATCH.get(), IFluidHandler.FluidAction.EXECUTE);

        final CompoundTag tag = DearsenizedDustItem.mixture(input);
        final int zinc = Math.max(0, tag.getInt(DearsenizedDustItem.ZINC));
        final int iron = Math.max(0, tag.getInt(DearsenizedDustItem.IRON));
        final int arsenic = Math.max(0, tag.getInt(DearsenizedDustItem.ARSENIC));
        final int total = zinc + iron + arsenic;
        final int[] take = takeProportional(zinc, iron, arsenic, Math.min(batch, total));

        final int remainingZinc = zinc - take[0];
        final int remainingIron = iron - take[1];
        final int remainingArsenic = arsenic - take[2];
        if (remainingZinc + remainingIron + remainingArsenic <= 0)
        {
            inventory.extractItem(SLOT_INPUT, 1, false);
        }
        else
        {
            DearsenizedDustItem.setMixture(input, remainingZinc, remainingIron, remainingArsenic);
            inventory.setStackInSlot(SLOT_INPUT, input);
        }

        progress = 0;
        setChanged();
    }

    /**
     * If the vat's zinc tank is stagnant for the configured delay, it starts
     * losing zinc to low-yield zinc bloom. Any push or production resets the
     * delay, so keeping the line moving is the way to avoid the loss.
     */
    private void degradeZincIfStale()
    {
        if (level == null)
        {
            return;
        }
        if (zincTank.isEmpty())
        {
            lastZincActivity = 0;
            lastDegradeCheck = 0;
            return;
        }

        final long now = level.getGameTime();
        if (lastZincActivity == 0)
        {
            markZincActivity();
            return;
        }

        final long delay = Math.max(1, Config.LEACHING_ZINC_DEGRADE_DELAY_SECONDS.get()) * 20L;
        if (now - lastZincActivity < delay)
        {
            return;
        }

        final long interval = Math.max(1, Config.LEACHING_ZINC_DEGRADE_INTERVAL_SECONDS.get()) * 20L;
        if (now - lastDegradeCheck < interval)
        {
            return;
        }
        lastDegradeCheck = now;

        final int amount = zincTank.getFluidAmount();
        final double fraction = Config.LEACHING_ZINC_DEGRADE_FRACTION.get();
        final int degrade = Math.max(1, (int) Math.round(amount * fraction));
        final int perBloom = Math.max(1, Config.LEACHING_DEGRADED_MB_PER_BLOOM.get());
        final int powder = degrade / perBloom;
        if (powder <= 0)
        {
            return;
        }
        if (!canAccept(SLOT_ZINC_BLOOM, ModItems.ZINC_BLOOM_POWDER.get(), powder))
        {
            return;
        }

        zincTank.drain(powder * perBloom, IFluidHandler.FluidAction.EXECUTE);
        addToOutput(SLOT_ZINC_BLOOM, ModItems.ZINC_BLOOM_POWDER.get(), powder);
        setChanged();
    }

    private void markZincActivity()
    {
        if (level != null)
        {
            lastZincActivity = level.getGameTime();
            lastDegradeCheck = level.getGameTime();
        }
    }

    private boolean canAccept(int slot, Item item, int count)
    {
        if (count <= 0)
        {
            return true;
        }
        final ItemStack output = inventory.getStackInSlot(slot);
        if (output.isEmpty())
        {
            return count <= Math.min(64, new ItemStack(item).getMaxStackSize());
        }
        return output.is(item) && output.getCount() + count <= Math.min(64, output.getMaxStackSize());
    }

    private void addToOutput(int slot, Item item, int count)
    {
        if (count <= 0)
        {
            return;
        }
        final ItemStack output = inventory.getStackInSlot(slot);
        if (output.isEmpty())
        {
            inventory.setStackInSlot(slot, new ItemStack(item, count));
        }
        else
        {
            output.grow(count);
        }
    }

    private static int[] takeProportional(int zinc, int iron, int arsenic, int amount)
    {
        final int total = zinc + iron + arsenic;
        if (total <= 0 || amount <= 0)
        {
            return new int[]{0, 0, 0};
        }

        int takeZinc = (int) ((long) zinc * amount / total);
        int takeIron = (int) ((long) iron * amount / total);
        int takeArsenic = (int) ((long) arsenic * amount / total);
        int remaining = amount - takeZinc - takeIron - takeArsenic;
        while (remaining > 0)
        {
            if (takeZinc < zinc)
            {
                takeZinc++;
                remaining--;
            }
            else if (takeIron < iron)
            {
                takeIron++;
                remaining--;
            }
            else if (takeArsenic < arsenic)
            {
                takeArsenic++;
                remaining--;
            }
            else
            {
                break;
            }
        }
        return new int[]{takeZinc, takeIron, takeArsenic};
    }

    private record Preview(int zincTaken, int ironTaken, int arsenicTaken,
                           int zincOut, int ironSlag, int arsenicSlag, int zincMb)
    {
    }

    @Override
    public Component getDisplayName()
    {
        return Component.translatable("block.vaporeora.leaching_vat");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player)
    {
        return new LeachingVatMenu(containerId, playerInventory, this);
    }

    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer)
    {
        buffer.writeBlockPos(worldPosition);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.put("Inventory", inventory.serializeNBT(registries));
        tag.put("Water", waterTank.writeToNBT(registries, new CompoundTag()));
        tag.put("Zinc", zincTank.writeToNBT(registries, new CompoundTag()));
        tag.putInt("Progress", progress);
        tag.putLong("LastZincActivity", lastZincActivity);
        tag.putLong("LastDegradeCheck", lastDegradeCheck);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        waterTank.readFromNBT(registries, tag.getCompound("Water"));
        zincTank.readFromNBT(registries, tag.getCompound("Zinc"));
        progress = Math.max(0, tag.getInt("Progress"));
        lastZincActivity = tag.getLong("LastZincActivity");
        lastDegradeCheck = tag.getLong("LastDegradeCheck");
    }
}
