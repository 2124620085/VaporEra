package com.vaporeora.vaporeoramod.content.qol.backpack;

import java.util.List;
import com.vaporeora.vaporeoramod.content.qol.container.BackpackContents;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/**
 * Woven grass backpack. It is worn in Curios' built-in back slot and opened
 * with the B key, or opened directly by right-clicking it while held. Its
 * contents live on the item stack, so unequipping or dropping the backpack
 * preserves everything.
 */
public class WovenBackpackItem extends Item implements ICurioItem
{
    public WovenBackpackItem(Properties properties)
    {
        super(properties);
    }

    public BackpackContents getContents(ItemStack stack)
    {
        return stack.getOrDefault(ModDataComponents.BACKPACK_CONTENTS, BackpackContents.EMPTY);
    }

    @Override
    public int getMaxStackSize(ItemStack stack)
    {
        return 1;
    }

    @Override
    public boolean canEquip(SlotContext slotContext, ItemStack stack)
    {
        return "back".equals(slotContext.identifier());
    }

    /**
     * Disable Curios' automatic right-click equipping so right-click can open the
     * backpack GUI instead. The backpack is still equipped through the Curios UI.
     */
    @Override
    public boolean canEquipFromUse(SlotContext slotContext, ItemStack stack)
    {
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)
    {
        final ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer)
        {
            BackpackOpener.openFromHand(serverPlayer, hand);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        final Player player = context.getPlayer();
        if (player == null)
        {
            return InteractionResult.PASS;
        }
        final Level level = context.getLevel();
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer)
        {
            BackpackOpener.openFromHand(serverPlayer, context.getHand());
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable("tooltip.vaporeora.backpack").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.backpack.slots").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.backpack.rules").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.backpack.general",
            getContents(stack).totalGeneralWeight(),
            com.vaporeora.vaporeoramod.Config.BACKPACK_GENERAL_CAPACITY_WEIGHT.get()
        ).withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
