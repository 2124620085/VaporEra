package com.vaporeora.vaporeoramod.content.food.smoking;

import com.eerussianguy.firmalife.common.items.FLFoodTraits;
import com.eerussianguy.firmalife.common.recipes.SmokingRecipe;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Simple smoking oven. Nine input slots process together; each batch takes
 * 4000 ticks (half of Firmalife's 8000-tick string smoking). One wood chip
 * burns for 1200 ticks, so a full batch needs about four chips. The machine
 * reuses Firmalife's {@code firmalife:smoking} recipes, then swaps the normal
 * {@code firmalife:smoked} trait for VaporEra's {@code premium_smoked} trait.
 */
public class SmokingOvenBlockEntity extends BlockEntity implements MenuProvider
{
    public static final int INPUT_SLOTS = 9;
    public static final int FUEL_SLOT = 9;
    public static final int SLOT_COUNT = 10;

    public static final int INPUT_LIMIT = 1;
    public static final int FUEL_LIMIT = 64;

    public static final int BATCH_TIME = 4000;
    public static final int CHIP_BURN_TIME = 1200;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOT_COUNT)
    {
        @Override
        protected void onContentsChanged(int slot)
        {
            if (slot < INPUT_SLOTS)
            {
                progress = 0;
            }
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot)
        {
            return slot == FUEL_SLOT ? FUEL_LIMIT : INPUT_LIMIT;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            return slot == FUEL_SLOT ? stack.is(ModItems.WOOD_CHIPS.get()) : isInputValid(stack);
        }
    };

    private int progress;
    private int burnTime;
    private int burnDuration = CHIP_BURN_TIME;
    private boolean ignited;
    private SmokingOvenStatus status = SmokingOvenStatus.IDLE;

    public SmokingOvenBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.SMOKING_OVEN.get(), pos, state);
    }

    public static boolean isInputValid(ItemStack stack)
    {
        return !stack.isEmpty()
            && !FoodCapability.hasTrait(stack, ModFoodTraits.PREMIUM_SMOKED)
            && SmokingRecipe.getRecipe(stack) != null;
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }

        boolean anyInput = false;
        boolean validInputs = true;
        for (int i = 0; i < INPUT_SLOTS; i++)
        {
            final ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty())
            {
                anyInput = true;
                if (!isInputValid(stack))
                {
                    validInputs = false;
                    break;
                }
            }
        }

        if (!anyInput)
        {
            status = SmokingOvenStatus.IDLE;
            progress = 0;
            setLit(false);
            setChanged();
            return;
        }
        if (!validInputs)
        {
            status = SmokingOvenStatus.NO_RECIPE;
            progress = 0;
            setLit(false);
            setChanged();
            return;
        }
        if (!ignited)
        {
            status = SmokingOvenStatus.NOT_LIT;
            setLit(false);
            return;
        }

        if (burnTime <= 0 && !consumeChip())
        {
            status = SmokingOvenStatus.NO_FUEL;
            setLit(false);
            return;
        }

        if (burnTime > 0)
        {
            burnTime--;
        }
        progress++;
        status = SmokingOvenStatus.WORKING;
        setLit(true);

        if (progress >= BATCH_TIME)
        {
            finishBatch();
        }
        setChanged();
    }

    private boolean consumeChip()
    {
        final ItemStack fuel = inventory.getStackInSlot(FUEL_SLOT);
        if (fuel.is(ModItems.WOOD_CHIPS.get()))
        {
            inventory.extractItem(FUEL_SLOT, 1, false);
            burnTime = CHIP_BURN_TIME;
            burnDuration = CHIP_BURN_TIME;
            return true;
        }
        return false;
    }

    private void finishBatch()
    {
        for (int i = 0; i < INPUT_SLOTS; i++)
        {
            final ItemStack input = inventory.getStackInSlot(i);
            if (input.isEmpty())
            {
                continue;
            }
            final @Nullable SmokingRecipe recipe = SmokingRecipe.getRecipe(input);
            if (recipe == null)
            {
                continue;
            }

            final ItemStack output = recipe.assemble(input.copy());
            final int count = Math.max(1, input.getCount());
            output.setCount(Math.min(INPUT_LIMIT, Math.max(1, output.getCount()) * count));

            // Preservation traits are mutually exclusive: swap Firmalife's
            // normal smoked trait for our premium one instead of stacking.
            FoodCapability.removeTrait(output, FLFoodTraits.SMOKED);
            if (FoodCapability.has(output))
            {
                FoodCapability.applyTrait(output, ModFoodTraits.PREMIUM_SMOKED);
            }
            inventory.setStackInSlot(i, output);
        }
        progress = 0;
        status = SmokingOvenStatus.IDLE;
        setLit(false);
        setChanged();
    }

    private void setLit(boolean lit)
    {
        if (level == null)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (state.hasProperty(SmokingOvenBlock.LIT) && state.getValue(SmokingOvenBlock.LIT) != lit)
        {
            level.setBlock(worldPosition, state.setValue(SmokingOvenBlock.LIT, lit), Block.UPDATE_CLIENTS);
        }
    }

    public int getProgress()
    {
        return progress;
    }

    public int getMaxProgress()
    {
        return BATCH_TIME;
    }

    public int getBurnTime()
    {
        return burnTime;
    }

    public int getBurnDuration()
    {
        return burnDuration;
    }

    public boolean ignite(Player player)
    {
        if (ignited)
        {
            return false;
        }
        ignited = true;
        setChanged();
        return true;
    }

    public void extinguish()
    {
        if (!ignited)
        {
            return;
        }
        ignited = false;
        setLit(false);
        setChanged();
    }

    public boolean isIgnited()
    {
        return ignited;
    }

    public SmokingOvenStatus getStatus()
    {
        return status;
    }

    public ItemStackHandler getInventory()
    {
        return inventory;
    }

    @Override
    public Component getDisplayName()
    {
        return Component.translatable("block.vaporeora.smoking_oven");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player)
    {
        return new SmokingOvenMenu(containerId, playerInventory, this);
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer)
    {
        buffer.writeBlockPos(worldPosition);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.putInt("Progress", progress);
        tag.putInt("BurnTime", burnTime);
        tag.putInt("BurnDuration", burnDuration);
        tag.putBoolean("Ignited", ignited);
        tag.put("Inventory", inventory.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        progress = Math.max(0, tag.getInt("Progress"));
        burnTime = Math.max(0, tag.getInt("BurnTime"));
        burnDuration = Math.max(1, tag.getInt("BurnDuration"));
        ignited = tag.getBoolean("Ignited");
        if (tag.contains("Inventory"))
        {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        }
    }
}
