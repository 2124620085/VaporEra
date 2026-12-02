package com.vaporeora.vaporeoramod.content.qol.backpack;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.qol.container.BackpackContents;
import com.vaporeora.vaporeoramod.content.qol.container.BagContents;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.component.size.IItemSize;
import net.dries007.tfc.common.component.size.ItemSizeManager;
import net.dries007.tfc.common.component.size.Size;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/**
 * Backpack inventory wrapper. It is either backed by the backpack stack in the
 * Curios back slot (B key) or by the backpack stack held in a hand (right-click);
 * every change is written back to that stack so contents always travel with it.
 */
public class BackpackItemHandler implements IItemHandlerModifiable
{
    private final @Nullable IDynamicStackHandler curiosStacks;
    private final int curioIndex;
    private final @Nullable Player heldPlayer;
    private final @Nullable InteractionHand heldHand;

    public BackpackItemHandler(@Nullable IDynamicStackHandler curiosStacks, int curioIndex)
    {
        this.curiosStacks = curiosStacks;
        this.curioIndex = curioIndex;
        this.heldPlayer = null;
        this.heldHand = null;
    }

    public BackpackItemHandler(Player heldPlayer, InteractionHand heldHand)
    {
        this.curiosStacks = null;
        this.curioIndex = -1;
        this.heldPlayer = heldPlayer;
        this.heldHand = heldHand;
    }

    public ItemStack backpack()
    {
        if (heldPlayer != null && heldHand != null)
        {
            // Do not cache this stack: inventory sync can replace it on the client.
            return heldPlayer.getItemInHand(heldHand);
        }
        if (curiosStacks == null || curioIndex < 0 || curioIndex >= curiosStacks.getSlots())
        {
            return ItemStack.EMPTY;
        }
        return curiosStacks.getStackInSlot(curioIndex);
    }

    private BackpackContents contents()
    {
        return backpack().getOrDefault(ModDataComponents.BACKPACK_CONTENTS, BackpackContents.EMPTY);
    }

    private void save(BackpackContents contents)
    {
        final ItemStack backpack = backpack();
        if (backpack.isEmpty())
        {
            return;
        }
        if (heldPlayer != null && heldHand != null)
        {
            // The held stack is the live inventory stack; mutating it in place is
            // synced back through the player's inventory/container slots.
            backpack.set(ModDataComponents.BACKPACK_CONTENTS, contents);
            return;
        }
        if (curiosStacks == null)
        {
            return;
        }
        final ItemStack updated = backpack.copy();
        updated.set(ModDataComponents.BACKPACK_CONTENTS, contents);
        curiosStacks.setStackInSlot(curioIndex, updated);
    }

    public int getGeneralWeight()
    {
        return contents().totalGeneralWeight();
    }

    public int getGeneralCapacity()
    {
        return Config.BACKPACK_GENERAL_CAPACITY_WEIGHT.get();
    }

    public static boolean isTool(ItemStack stack)
    {
        return !stack.isEmpty() && (stack.getItem() instanceof TieredItem || stack.is(ModTags.Items.BACKPACK_TOOLS));
    }

    /**
     * Any item that can store fluid, empty or filled. The fluid slot is the only
     * place in the backpack that accepts these; general slots reject them.
     */
    public static boolean isFluidContainer(ItemStack stack)
    {
        return !stack.isEmpty() && stack.getCapability(Capabilities.FluidHandler.ITEM) != null;
    }

    public static boolean isGeneral(ItemStack stack)
    {
        if (stack.isEmpty() || isTool(stack) || isFluidContainer(stack))
        {
            return false;
        }
        final IItemSize size = ItemSizeManager.get(stack);
        return size.getSize(stack).ordinal() <= Size.LARGE.ordinal()
            && size.getWeight(stack).stackSize >= 16;
    }

    @Override
    public int getSlots()
    {
        return BackpackContents.SLOTS;
    }

    @Override
    public ItemStack getStackInSlot(int slot)
    {
        return contents().get(slot);
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack)
    {
        final BackpackContents contents = contents();
        if (stack.isEmpty())
        {
            save(contents.with(slot, ItemStack.EMPTY));
        }
        else if (BackpackContents.isUniqueSlot(slot))
        {
            save(contents.with(slot, stack.copyWithCount(1)));
        }
        else
        {
            save(contents.with(slot, stack.copy()));
        }
    }

    @Override
    public int getSlotLimit(int slot)
    {
        return BackpackContents.isUniqueSlot(slot) ? 1 : 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack)
    {
        if (slot == BackpackContents.TOOL_SLOT)
        {
            return isTool(stack);
        }
        if (slot == BackpackContents.FLUID_SLOT)
        {
            return isFluidContainer(stack);
        }
        return isGeneral(stack);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate)
    {
        if (!isItemValid(slot, stack))
        {
            return stack;
        }

        final BackpackContents contents = contents();
        final ItemStack existing = contents.get(slot);
        if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, stack))
        {
            return stack;
        }

        if (BackpackContents.isUniqueSlot(slot))
        {
            if (!existing.isEmpty())
            {
                return stack;
            }
            if (!simulate)
            {
                save(contents.with(slot, stack.copyWithCount(1)));
            }
            return stack.getCount() <= 1 ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - 1);
        }

        final int perItem = BagContents.weightOf(stack);
        final int capacity = getGeneralCapacity();
        final int maxByWeight = perItem <= 0 ? stack.getCount() : Math.max(0, (capacity - contents.totalGeneralWeight()) / perItem);
        final int slotLimit = Math.min(stack.getMaxStackSize(), getSlotLimit(slot));
        final int maxInSlot = Math.max(0, slotLimit - existing.getCount());
        final int inserted = Math.min(stack.getCount(), Math.min(maxInSlot, maxByWeight));
        if (inserted <= 0)
        {
            return stack;
        }

        if (!simulate)
        {
            final ItemStack newStack = existing.isEmpty()
                ? stack.copyWithCount(inserted)
                : existing.copyWithCount(existing.getCount() + inserted);
            save(contents.with(slot, newStack));
        }
        return inserted >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - inserted);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate)
    {
        if (amount <= 0)
        {
            return ItemStack.EMPTY;
        }
        final BackpackContents contents = contents();
        final ItemStack existing = contents.get(slot);
        if (existing.isEmpty())
        {
            return ItemStack.EMPTY;
        }
        final int extracted = Math.min(amount, existing.getCount());
        final ItemStack result = existing.copyWithCount(extracted);
        if (!simulate)
        {
            save(contents.with(slot, existing.getCount() > extracted
                ? existing.copyWithCount(existing.getCount() - extracted)
                : ItemStack.EMPTY));
        }
        return result;
    }
}
