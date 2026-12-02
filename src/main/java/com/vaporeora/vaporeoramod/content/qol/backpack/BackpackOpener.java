package com.vaporeora.vaporeoramod.content.qol.backpack;

import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * Opens the woven backpack menu. Used by the serverbound B-key packet (equipped
 * backpack) and by the item's right-click (held backpack).
 */
public final class BackpackOpener
{
    private BackpackOpener() {}

    /** B key: open the backpack equipped in the Curios back slot. */
    public static void open(ServerPlayer player)
    {
        CuriosApi.getCuriosInventory(player)
            .flatMap(handler -> handler.findFirstCurio(ModItems.WOVEN_BACKPACK.get()))
            .ifPresent(result ->
            {
                final String slotId = result.slotContext().identifier();
                final int index = result.slotContext().index();
                player.openMenu(
                    new SimpleMenuProvider(
                        (id, inventory, p) -> new BackpackMenu(id, inventory, slotId, index),
                        result.stack().getHoverName()
                    ),
                    buffer ->
                    {
                        buffer.writeBoolean(false);
                        buffer.writeUtf(slotId);
                        buffer.writeVarInt(index);
                    }
                );
            });
    }

    /** Right-click: open the backpack stack currently held in the given hand. */
    public static void openFromHand(ServerPlayer player, InteractionHand hand)
    {
        final ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof WovenBackpackItem))
        {
            return;
        }
        player.openMenu(
            new SimpleMenuProvider(
                (id, inventory, p) -> new BackpackMenu(id, inventory, hand),
                stack.getHoverName()
            ),
            buffer ->
            {
                buffer.writeBoolean(true);
                buffer.writeVarInt(hand.ordinal());
            }
        );
    }
}
