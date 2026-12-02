package com.vaporeora.vaporeoramod.content.qol.thermos;

import java.util.List;
import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.qol.container.ThermosContents;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import net.dries007.tfc.common.container.ItemStackContainerProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Portable 16-slot insulated container for hot metalworking items. It only
 * accepts items with a TFC heat component and rejects food, because food
 * preservation is a separate design topic.
 */
public class ThermosItem extends Item
{
    private static final ItemStackContainerProvider THERMOS_PROVIDER =
        new ItemStackContainerProvider(ThermosMenu::create);

    public ThermosItem(Properties properties)
    {
        super(properties);
    }

    public ThermosContents getContents(ItemStack stack)
    {
        return stack.getOrDefault(ModDataComponents.THERMOS_CONTENTS, ThermosContents.EMPTY);
    }

    @Override
    public int getMaxStackSize(ItemStack stack)
    {
        return 1;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)
    {
        open(level, player, hand);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        final Player player = context.getPlayer();
        if (player == null)
        {
            return InteractionResult.PASS;
        }
        open(context.getLevel(), player, context.getHand());
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
    }

    private void open(Level level, Player player, InteractionHand hand)
    {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer)
        {
            THERMOS_PROVIDER.openScreen(serverPlayer, hand);
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected)
    {
        if (!level.isClientSide && level.getGameTime() % 20 == 0)
        {
            ThermosHeat.refreshAll(stack);
            if (entity instanceof Player player)
            {
                player.getInventory().setChanged();
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable("tooltip.vaporeora.thermos.insulation",
            Math.round(Config.THERMOS_INSULATION.get() * 100)).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.vaporeora.thermos.filter").withStyle(ChatFormatting.GRAY));
        final ThermosContents contents = getContents(stack);
        int used = 0;
        for (int i = 0; i < ThermosContents.SLOTS; i++)
        {
            if (!contents.get(i).isEmpty())
            {
                used++;
            }
        }
        tooltip.add(Component.translatable("tooltip.vaporeora.thermos.slots", used, ThermosContents.SLOTS)
            .withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
