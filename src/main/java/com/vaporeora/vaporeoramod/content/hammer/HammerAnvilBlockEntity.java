package com.vaporeora.vaporeoramod.content.hammer;

import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.recipe.HammerAnvilRecipe;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

public class HammerAnvilBlockEntity extends BlockEntity
{
    private final ItemStackHandler inventory = new ItemStackHandler(1)
    {
        @Override
        public int getSlotLimit(int slot)
        {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot)
        {
            setChanged();
        }
    };

    public HammerAnvilBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.HAMMER_ANVIL.get(), pos, state);
    }

    public boolean isEmpty()
    {
        return inventory.getStackInSlot(0).isEmpty();
    }

    public ItemStack getStoredItem()
    {
        return inventory.getStackInSlot(0);
    }

    public boolean insert(ItemStack stack)
    {
        if (!isEmpty())
        {
            return false;
        }
        final ItemStack placed = stack.copyWithCount(1);
        inventory.setStackInSlot(0, placed);
        stack.shrink(1);
        sync();
        return true;
    }

    public ItemStack extract()
    {
        final ItemStack stored = inventory.getStackInSlot(0);
        inventory.setStackInSlot(0, ItemStack.EMPTY);
        sync();
        return stored;
    }

    private void sync()
    {
        setChanged();
        if (level != null)
        {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    public HammerAnvilRecipe getRecipe(ItemStack tool)
    {
        if (level == null)
        {
            return null;
        }
        return HammerAnvilRecipe.find(level, inventory.getStackInSlot(0), tool);
    }

    /**
     * Applies one hammer hit to the stored bloom. The caller is responsible
     * for routing the returned drops and damaging the tool when a round is
     * completed.
     */
    @Nullable
    public BloomHammering.Strike strikeWithTool(ItemStack tool)
    {
        if (level == null || level.isClientSide || tool.isEmpty() || isEmpty())
        {
            return null;
        }
        final HammerAnvilRecipe recipe = getRecipe(tool);
        if (recipe == null)
        {
            return null;
        }

        final ItemStack input = inventory.getStackInSlot(0);
        if (!BloomHammering.canUse(recipe, input, 0))
        {
            return null;
        }

        final BloomHammering.Strike strike = BloomHammering.strike(input, recipe, level.random);
        inventory.setStackInSlot(0, strike.stack());
        sync();
        return strike;
    }

    public void dropContents()
    {
        if (level == null)
        {
            return;
        }
        final ItemStack stored = inventory.getStackInSlot(0);
        if (!stored.isEmpty())
        {
            Block.popResource(level, worldPosition, stored);
        }
        inventory.setStackInSlot(0, ItemStack.EMPTY);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries)
    {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket()
    {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.put("Inventory", inventory.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        if (tag.contains("Inventory"))
        {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        }
    }
}
