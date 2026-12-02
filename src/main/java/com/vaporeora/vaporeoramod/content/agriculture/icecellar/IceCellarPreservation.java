package com.vaporeora.vaporeoramod.content.agriculture.icecellar;

import java.util.Set;

import com.eerussianguy.firmalife.common.blockentities.ClimateReceiver;
import com.eerussianguy.firmalife.common.blockentities.FoodShelfBlockEntity;
import com.eerussianguy.firmalife.common.items.FLFoodTraits;
import com.vaporeora.vaporeoramod.content.animal.CarcassItem;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import net.dries007.tfc.common.blockentities.InventoryBlockEntity;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.component.food.FoodTrait;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Applies the ice cellar preservation tier to Firmalife food shelves and
 * hangers. The tier replaces Firmalife's own shelved/hung trait rather than
 * stacking with it, and is removed as soon as the food leaves the rack.
 */
public final class IceCellarPreservation
{
    private static final Set<Holder<FoodTrait>> FIRMALIFE_RACK_TRAITS = Set.of(
        FLFoodTraits.SHELVED,
        FLFoodTraits.SHELVED_2,
        FLFoodTraits.SHELVED_3,
        FLFoodTraits.HUNG,
        FLFoodTraits.HUNG_2,
        FLFoodTraits.HUNG_3
    );

    private IceCellarPreservation()
    {
    }

    public static Holder<FoodTrait> traitFor(Level level, BlockPos pos)
    {
        if (level.isClientSide)
        {
            return null;
        }
        final IceCellarControllerBlockEntity controller = IceCellarManager.get(level).controllerAt(pos);
        return controller == null ? null : controller.getPreservationTrait();
    }

    public static void syncShelf(FoodShelfBlockEntity shelf, Holder<FoodTrait> trait)
    {
        final ItemStackHandler inventory;
        try
        {
            inventory = (ItemStackHandler) shelf.getInventory();
        }
        catch (ClassCastException ignored)
        {
            return;
        }

        boolean changed = false;
        for (int slot = 0; slot < inventory.getSlots(); slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty() || FoodCapability.get(stack) == null)
            {
                continue;
            }

            changed |= removeIceCellarTraits(stack);
            if (trait != null)
            {
                for (Holder<FoodTrait> firmalifeTrait : FIRMALIFE_RACK_TRAITS)
                {
                    if (FoodCapability.hasTrait(stack, firmalifeTrait))
                    {
                        FoodCapability.removeTrait(stack, firmalifeTrait);
                        changed = true;
                    }
                }
                if (!FoodCapability.hasTrait(stack, trait))
                {
                    FoodCapability.applyTrait(stack, trait);
                    changed = true;
                }
            }
        }

        if (changed)
        {
            shelf.markForSync();
        }
    }

    public static void clearShelf(FoodShelfBlockEntity shelf)
    {
        syncShelf(shelf, null);
    }

    /**
     * Applies the reduced (75%) ice cellar tier to a normal container such as
     * a chest, barrel, or vessel. Racks are handled by {@link #syncShelf}.
     */
    public static void syncContainer(BlockEntity blockEntity, Holder<FoodTrait> trait)
    {
        if (blockEntity instanceof FoodShelfBlockEntity || blockEntity instanceof ClimateReceiver)
        {
            return;
        }

        if (blockEntity instanceof InventoryBlockEntity<?> inventoryBlock)
        {
            final IItemHandlerModifiable inventory = inventoryBlock.getInventory();
            boolean changed = false;
            for (int slot = 0; slot < inventory.getSlots(); slot++)
            {
                final ItemStack stack = inventory.getStackInSlot(slot);
                if (normalizeContainerStack(stack, trait))
                {
                    inventory.setStackInSlot(slot, stack);
                    changed = true;
                }
            }
            if (changed)
            {
                inventoryBlock.setChanged();
            }
        }
        else if (blockEntity instanceof Container container)
        {
            boolean changed = false;
            for (int slot = 0; slot < container.getContainerSize(); slot++)
            {
                final ItemStack stack = container.getItem(slot);
                if (normalizeContainerStack(stack, trait))
                {
                    container.setItem(slot, stack);
                    changed = true;
                }
            }
            if (changed)
            {
                container.setChanged();
            }
        }
    }

    public static void clearContainer(BlockEntity blockEntity)
    {
        syncContainer(blockEntity, null);
    }

    /**
     * Apply or clear the reduced container preservation trait on a single stack.
     * Used by containers whose contents are not exposed as a vanilla
     * {@link Container}, such as a carcass holding its loot in a data component.
     */
    public static boolean normalizeStoredStack(ItemStack stack, Holder<FoodTrait> trait)
    {
        return normalizeContainerStack(stack, trait);
    }

    private static boolean normalizeContainerStack(ItemStack stack, Holder<FoodTrait> trait)
    {
        if (stack.isEmpty())
        {
            return false;
        }

        // A carcass is not a TFC food itself; preserve the food inside it.
        if (CarcassItem.isCarcass(stack))
        {
            return CarcassItem.normalizeCellarTraits(stack, trait);
        }

        if (FoodCapability.get(stack) == null)
        {
            return false;
        }

        boolean changed = removeIceCellarTraits(stack);
        if (trait != null)
        {
            for (Holder<FoodTrait> firmalifeTrait : FIRMALIFE_RACK_TRAITS)
            {
                if (FoodCapability.hasTrait(stack, firmalifeTrait))
                {
                    FoodCapability.removeTrait(stack, firmalifeTrait);
                    changed = true;
                }
            }
            if (!FoodCapability.hasTrait(stack, trait))
            {
                FoodCapability.applyTrait(stack, trait);
                changed = true;
            }
        }
        return changed;
    }

    /**
     * Removes every ice cellar trait (full rack tier and reduced container
     * tier) from a stack. Used on extraction and block drops.
     */
    public static boolean sanitizeTakenStack(ItemStack stack)
    {
        return removeIceCellarTraits(stack);
    }

    public static void sanitizeInventory(InventoryBlockEntity<?> inventoryBlock)
    {
        final IItemHandlerModifiable inventory = inventoryBlock.getInventory();
        boolean changed = false;
        for (int slot = 0; slot < inventory.getSlots(); slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty())
            {
                changed |= removeIceCellarTraits(stack);
            }
        }
        if (changed)
        {
            inventoryBlock.setChanged();
        }
    }

    public static void sanitizeContainer(Container container)
    {
        boolean changed = false;
        for (int slot = 0; slot < container.getContainerSize(); slot++)
        {
            final ItemStack stack = container.getItem(slot);
            if (!stack.isEmpty())
            {
                changed |= removeIceCellarTraits(stack);
            }
        }
        if (changed)
        {
            container.setChanged();
        }
    }

    private static boolean removeIceCellarTraits(ItemStack stack)
    {
        boolean changed = false;
        if (CarcassItem.isCarcass(stack))
        {
            changed |= CarcassItem.sanitizeCellarTraits(stack);
        }
        for (Holder<FoodTrait> trait : ModFoodTraits.ICE_CELLAR_TRAIT_SET)
        {
            if (FoodCapability.hasTrait(stack, trait))
            {
                FoodCapability.removeTrait(stack, trait);
                changed = true;
            }
        }
        for (Holder<FoodTrait> trait : ModFoodTraits.ICE_CELLAR_CONTAINER_TRAIT_SET)
        {
            if (FoodCapability.hasTrait(stack, trait))
            {
                FoodCapability.removeTrait(stack, trait);
                changed = true;
            }
        }
        return changed;
    }
}
