package com.vaporeora.vaporeoramod.content.agriculture.icecellar;

import java.util.Set;

import com.eerussianguy.firmalife.common.blockentities.ClimateReceiver;
import com.eerussianguy.firmalife.common.blockentities.FoodShelfBlockEntity;
import com.eerussianguy.firmalife.common.blockentities.SimpleItemRecipeBlockEntity;
import com.eerussianguy.firmalife.common.items.FLFoodTraits;
import com.vaporeora.vaporeoramod.content.animal.CarcassItem;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import net.dries007.tfc.common.blockentities.InventoryBlockEntity;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.component.food.FoodTrait;
import net.dries007.tfc.common.component.food.IFood;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

/**
 * Keeps a single storage bonus on food in racks, containers and carcasses.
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

    @Nullable
    public static Holder<FoodTrait> traitFor(Level level, BlockPos pos)
    {
        if (level.isClientSide)
        {
            return null;
        }
        final IceCellarControllerBlockEntity controller = IceCellarManager.get(level).controllerAt(pos);
        return controller == null ? null : controller.getPreservationTrait();
    }

    public static void syncShelf(FoodShelfBlockEntity shelf, @Nullable Holder<FoodTrait> trait)
    {
        // Firmalife shelves and hangers each hold a single stack.
        if (normalizeStoredStack(shelf.getInventory().getStackInSlot(0), trait))
        {
            shelf.markForSync();
        }
    }

    public static void clearShelf(FoodShelfBlockEntity shelf)
    {
        syncShelf(shelf, null);
    }

    /** Normal containers receive the reduced tier. Racks are handled by syncShelf. */
    public static void syncContainer(BlockEntity blockEntity, @Nullable Holder<FoodTrait> trait)
    {
        if (blockEntity instanceof ClimateReceiver)
        {
            return;
        }

        if (blockEntity instanceof SimpleItemRecipeBlockEntity<?> processor)
        {
            // readStack() returns a copy. Clean legacy traits in place so the slot callback
            // does not restart a drying or smoking operation.
            if (sanitizeTakenStack(processor.getInventory().getStackInSlot(0)))
            {
                processor.markForSync();
            }
        }
        else if (blockEntity instanceof InventoryBlockEntity<?> inventoryBlock)
        {
            if (syncInventory(inventoryBlock.getInventory(), trait))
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
                if (normalizeStoredStack(stack, trait))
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

    private static boolean syncInventory(IItemHandlerModifiable inventory, @Nullable Holder<FoodTrait> trait)
    {
        boolean changed = false;
        for (int slot = 0; slot < inventory.getSlots(); slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (normalizeStoredStack(stack, trait))
            {
                inventory.setStackInSlot(slot, stack);
                changed = true;
            }
        }
        return changed;
    }

    public static boolean sanitizeTakenStack(ItemStack stack)
    {
        return normalizeStoredStack(stack, null);
    }

    /** Keep the correct tier in place. Removing and reapplying it changes TFC's food clock. */
    public static boolean normalizeStoredStack(ItemStack stack, @Nullable Holder<FoodTrait> trait)
    {
        if (stack.isEmpty())
        {
            return false;
        }
        if (CarcassItem.isCarcass(stack))
        {
            return CarcassItem.normalizeCellarTraits(stack, trait);
        }

        final IFood food = FoodCapability.get(stack);
        if (food == null || (trait != null && food.getTraits().size() == 1 && food.hasTrait(trait)))
        {
            return false;
        }

        boolean changed = false;
        if (!food.getTraits().isEmpty())
        {
            changed |= removeOtherTraits(stack, food, ModFoodTraits.ICE_CELLAR_TRAIT_SET, trait);
            changed |= removeOtherTraits(stack, food, ModFoodTraits.ICE_CELLAR_CONTAINER_TRAIT_SET, trait);
            if (trait != null)
            {
                changed |= removeOtherTraits(stack, food, FIRMALIFE_RACK_TRAITS, trait);
            }
        }

        if (trait != null && !food.hasTrait(trait) && !food.isRotten())
        {
            FoodCapability.applyTrait(stack, trait);
            changed |= FoodCapability.hasTrait(stack, trait);
        }
        return changed;
    }

    private static boolean removeOtherTraits(ItemStack stack, IFood food, Set<? extends Holder<FoodTrait>> traits,
                                             @Nullable Holder<FoodTrait> keep)
    {
        boolean changed = false;
        for (Holder<FoodTrait> candidate : traits)
        {
            if ((keep == null || keep.value() != candidate.value()) && food.hasTrait(candidate))
            {
                FoodCapability.removeTrait(stack, candidate);
                changed = true;
            }
        }
        return changed;
    }
}
