package com.vaporeora.vaporeoramod.content.food.drying;

import com.eerussianguy.firmalife.common.items.FLFoodTraits;
import com.eerussianguy.firmalife.common.recipes.DryingRecipe;
import com.vaporeora.vaporeoramod.content.food.canning.CanningHelper;
import com.vaporeora.vaporeoramod.content.hotair.HotAirSource;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.component.food.FoodTraits;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Hot-air drying kiln. Nine input slots (one item each) dry together using
 * Firmalife's {@code firmalife:drying} recipes. Heat comes from an adjacent
 * {@link HotAirSource} such as the hot blast stove; the kiln never burns fuel
 * itself.
 * <p>
 * A textile (TFC high quality cloth: silk or wool) sits in a separate slot and
 * filters the smoky exhaust. One textile lasts eight TFC days of working time.
 * Without a textile the food still dries, but receives the negative
 * {@code smoke_tainted} trait instead of the good {@code dried} trait.
 */
public class DryingKilnBlockEntity extends BlockEntity implements MenuProvider
{
    public static final int INPUT_SLOTS = 9;
    public static final int TEXTILE_SLOT = 9;
    public static final int SLOT_COUNT = 10;

    public static final int INPUT_LIMIT = 1;
    public static final int TEXTILE_LIMIT = 1;

    /** Half of Firmalife's 12000-tick drying mat, matching the "upper tier" design. */
    public static final int BATCH_TIME = 6000;
    /** One TFC day is 20 real minutes = 24000 ticks; a textile lasts 8 days. */
    public static final int TEXTILE_DURABILITY = 8 * 24000;
    /** Minimum air temperature accepted from an adjacent hot-air source. */
    public static final float MIN_AIR_TEMPERATURE = 300f;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOT_COUNT)
    {
        @Override
        protected void onContentsChanged(int slot)
        {
            if (slot < INPUT_SLOTS)
            {
                progress = 0;
            }
            else if (slot == TEXTILE_SLOT)
            {
                if (getStackInSlot(TEXTILE_SLOT).isEmpty())
                {
                    textileWear = 0;
                }
                else if (textileWear <= 0)
                {
                    textileWear = TEXTILE_DURABILITY;
                }
            }
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot)
        {
            return slot == TEXTILE_SLOT ? TEXTILE_LIMIT : INPUT_LIMIT;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            return slot == TEXTILE_SLOT ? isTextile(stack) : isInputValid(stack);
        }
    };

    private int progress;
    private int textileWear;
    private boolean protectedBatch = true;
    private DryingKilnStatus status = DryingKilnStatus.IDLE;

    public DryingKilnBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.DRYING_KILN.get(), pos, state);
    }

    public static boolean isInputValid(ItemStack stack)
    {
        if (stack.isEmpty() || DryingRecipe.getRecipe(stack) == null)
        {
            return false;
        }

        // Already dried or already preserved: never process twice, and never
        // silently strip a smoked trait (the player must use the smoker).
        if (FoodCapability.hasTrait(stack, ModFoodTraits.DRIED)
            || FoodCapability.hasTrait(stack, ModFoodTraits.SMOKE_TAINTED)
            || FoodCapability.hasTrait(stack, ModFoodTraits.DEHYDRATED_PICKLED)
            || FoodCapability.hasTrait(stack, ModFoodTraits.PREMIUM_SMOKED)
            || FoodCapability.hasTrait(stack, ModFoodTraits.CANDIED)
            || FoodCapability.hasTrait(stack, FLFoodTraits.SMOKED)
            || FoodCapability.hasTrait(stack, FLFoodTraits.RANCID_SMOKED))
        {
            return false;
        }

        // The vegetable chain is dry first, then pickle. Once pickled or
        // vinegar-sealed, the food may not be dried again.
        return !FoodCapability.hasTrait(stack, FoodTraits.PICKLED)
            && !FoodCapability.hasTrait(stack, FoodTraits.PRESERVED_IN_VINEGAR);
    }

    public static boolean isTextile(ItemStack stack)
    {
        return stack.is(TFCTags.Items.HIGH_QUALITY_CLOTH);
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
            status = DryingKilnStatus.IDLE;
            progress = 0;
            protectedBatch = true;
            setActive(false);
            setChanged();
            return;
        }
        if (!validInputs)
        {
            status = DryingKilnStatus.NO_RECIPE;
            progress = 0;
            setActive(false);
            setChanged();
            return;
        }
        if (getHotAirTemperature() < MIN_AIR_TEMPERATURE)
        {
            status = DryingKilnStatus.NO_HOT_AIR;
            progress = 0;
            setActive(false);
            setChanged();
            return;
        }

        if (progress == 0)
        {
            protectedBatch = true;
        }

        if (inventory.getStackInSlot(TEXTILE_SLOT).isEmpty())
        {
            protectedBatch = false;
            status = DryingKilnStatus.NO_TEXTILE;
        }
        else
        {
            wearTextile();
            status = DryingKilnStatus.WORKING;
        }

        progress++;
        setActive(true);

        if (progress >= BATCH_TIME)
        {
            finishBatch();
        }
        setChanged();
    }

    /**
     * Scans the six neighbours for hot air. The kiln accepts air from any
     * face, and uses the real temperature rather than the coarse tier: an
     * idling hot blast stove (400°C) is already enough to dry food.
     */
    public float getHotAirTemperature()
    {
        if (level == null)
        {
            return 0f;
        }

        float best = 0f;
        for (Direction direction : Direction.values())
        {
            if (level.getBlockEntity(worldPosition.relative(direction)) instanceof HotAirSource source
                && source.canOutputTo(direction.getOpposite()))
            {
                best = Math.max(best, source.getAirTemperature());
            }
        }
        return best;
    }

    private void wearTextile()
    {
        if (textileWear <= 0)
        {
            textileWear = TEXTILE_DURABILITY;
        }

        textileWear--;
        if (textileWear > 0)
        {
            return;
        }

        // The textile is spent: consume one cloth and start the next one if any.
        inventory.extractItem(TEXTILE_SLOT, 1, false);
        textileWear = inventory.getStackInSlot(TEXTILE_SLOT).isEmpty() ? 0 : TEXTILE_DURABILITY;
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

            // The vinegar + sugar fruit preserve dries into 果脯, which is an
            // independent preservation trait and must not pick up our normal
            // dried / smoke-tainted traits.
            if (CanningHelper.isPreservedFruitForCandying(input))
            {
                final ItemStack candied = CanningHelper.createCandiedFruit(input.copy());
                candied.setCount(1);
                inventory.setStackInSlot(i, candied);
                continue;
            }

            final @Nullable DryingRecipe recipe = DryingRecipe.getRecipe(input);
            if (recipe == null)
            {
                continue;
            }

            final ItemStack output = recipe.assemble(input.copy());
            output.setCount(1);

            // Only trait-style drying (same item in and out) uses our dried /
            // tainted traits. Recipes that transform the item (soybeans ->
            // dehydrated soybeans, soy mixture -> tofu) already produce a
            // finished item and must not be polluted with extra traits.
            if (output.getItem() == input.getItem())
            {
                // Preservation traits are mutually exclusive: never stack two
                // drying traits, and never leave Firmalife's normal dried trait.
                FoodCapability.removeTrait(output, FLFoodTraits.DRIED);
                FoodCapability.removeTrait(output, FLFoodTraits.SMOKED);
                FoodCapability.removeTrait(output, FLFoodTraits.RANCID_SMOKED);

                if (FoodCapability.has(output))
                {
                    if (protectedBatch)
                    {
                        FoodCapability.applyTrait(output, ModFoodTraits.DRIED);
                    }
                    else
                    {
                        FoodCapability.applyTrait(output, ModFoodTraits.SMOKE_TAINTED);
                    }
                }
            }
            inventory.setStackInSlot(i, output);
        }

        progress = 0;
        protectedBatch = true;
        status = DryingKilnStatus.IDLE;
        setActive(false);
        setChanged();
    }

    private void setActive(boolean active)
    {
        if (level == null)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (state.hasProperty(DryingKilnBlock.ACTIVE) && state.getValue(DryingKilnBlock.ACTIVE) != active)
        {
            level.setBlock(worldPosition, state.setValue(DryingKilnBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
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

    /**
     * Wear is synced in permille: container data packets are too small for the
     * raw 192000-tick durability.
     */
    public int getTextileWearScaled()
    {
        return (int) ((long) textileWear * 1000L / TEXTILE_DURABILITY);
    }

    public int getTextileDurabilityScaled()
    {
        return 1000;
    }

    public boolean hasTextile()
    {
        return !inventory.getStackInSlot(TEXTILE_SLOT).isEmpty();
    }

    public DryingKilnStatus getStatus()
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
        return Component.translatable("block.vaporeora.drying_kiln");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player)
    {
        return new DryingKilnMenu(containerId, playerInventory, this);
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
        tag.putInt("TextileWear", textileWear);
        tag.putBoolean("ProtectedBatch", protectedBatch);
        tag.put("Inventory", inventory.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        // Load the inventory first: deserializing it fires onContentsChanged,
        // which resets progress and textile wear.
        if (tag.contains("Inventory"))
        {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        }
        progress = Math.max(0, Math.min(BATCH_TIME, tag.getInt("Progress")));
        textileWear = Math.max(0, Math.min(TEXTILE_DURABILITY, tag.getInt("TextileWear")));
        protectedBatch = !tag.contains("ProtectedBatch") || tag.getBoolean("ProtectedBatch");
    }
}
