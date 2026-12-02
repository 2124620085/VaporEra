package com.vaporeora.vaporeoramod.content.qol.bag;

import java.util.ArrayList;
import java.util.List;
import com.vaporeora.vaporeoramod.registry.ModTags;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

/**
 * Active-pickup routing for the ore and seed bags.
 *
 * <p>The item stays on the ground until the player walks into it. At that
 * moment we try the active bags first; whatever does not fit is left to the
 * vanilla pickup logic, which puts it in the player's inventory.</p>
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class BagEvents
{
    private BagEvents() {}

    @SubscribeEvent
    public static void onItemPickup(ItemEntityPickupEvent.Pre event)
    {
        final ItemEntity itemEntity = event.getItemEntity();
        final ItemStack stack = itemEntity.getItem();
        if (stack.isEmpty())
        {
            return;
        }

        // Cheap early-out: most pickups are not bag contents at all.
        if (!stack.is(ModTags.Items.ORE_BAG_CONTENTS) && !stack.is(ModTags.Items.SEED_BAG_CONTENTS))
        {
            return;
        }

        final Player player = event.getPlayer();
        final int originalCount = stack.getCount();
        ItemStack remaining = stack.copy();

        for (ItemStack bagStack : findActiveBags(player))
        {
            if (remaining.isEmpty())
            {
                break;
            }
            if (!(bagStack.getItem() instanceof BagItem bag) || !bag.getType().matches(remaining))
            {
                continue;
            }

            final BagItemHandler handler = new BagItemHandler(bagStack, bag);
            final ItemStack leftover = handler.insertAnywhere(remaining, false);
            final int inserted = remaining.getCount() - leftover.getCount();
            if (inserted > 0)
            {
                stack.shrink(inserted);
                remaining = leftover;
            }
        }

        if (stack.getCount() < originalCount)
        {
            // The bag stack's component changed; make sure the client sees it.
            player.getInventory().setChanged();
        }

        if (stack.isEmpty())
        {
            itemEntity.discard();
            event.setCanPickup(TriState.FALSE);
        }
        else if (stack.getCount() < originalCount)
        {
            // Part went into a bag; let the vanilla logic pick up the rest.
            event.setCanPickup(TriState.TRUE);
        }
    }

    /**
     * Agreed priority: held bag -> other hotbar slots -> main inventory ->
     * offhand. Bags in chests are not found and therefore do not collect.
     */
    private static List<ItemStack> findActiveBags(Player player)
    {
        final List<ItemStack> bags = new ArrayList<>();
        final Inventory inventory = player.getInventory();
        final int selected = inventory.selected;

        addIfActive(bags, inventory.getItem(selected));
        for (int i = 0; i < 9; i++)
        {
            if (i != selected)
            {
                addIfActive(bags, inventory.getItem(i));
            }
        }
        for (int i = 9; i < 36; i++)
        {
            addIfActive(bags, inventory.getItem(i));
        }
        addIfActive(bags, player.getOffhandItem());
        return bags;
    }

    private static void addIfActive(List<ItemStack> bags, ItemStack stack)
    {
        if (stack.getItem() instanceof BagItem bag && bag.isActive(stack))
        {
            bags.add(stack);
        }
    }
}
