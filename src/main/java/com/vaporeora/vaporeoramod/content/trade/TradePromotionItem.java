package com.vaporeora.vaporeoramod.content.trade;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class TradePromotionItem extends Item
{
    private final boolean permit;

    public TradePromotionItem(Properties properties, boolean permit)
    {
        super(properties);
        this.permit = permit;
    }

    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level,
        net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand)
    {
        final var stack = player.getItemInHand(hand);
        if (permit || !player.isShiftKeyDown()) return net.minecraft.world.InteractionResultHolder.pass(stack);
        if (player instanceof net.minecraft.server.level.ServerPlayer server)
            TradePromotion.callCamp(server, stack);
        return net.minecraft.world.InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        final var promotion = TradePromotion.read(stack);
        if (promotion == null) return;
        final var shop = promotion.shop();
        tooltip.add(Component.translatable("trade.vaporeora.promotion.shop",
            Component.translatable("block.vaporeora." + promotion.target().getSerializedName() + "_trade_post"),
            shop.getX(), shop.getY(), shop.getZ()));
        if (!permit)
        {
            final var marker = promotion.rendezvous();
            tooltip.add(Component.translatable("trade.vaporeora.promotion.rendezvous", marker.getX(), marker.getZ()));
            tooltip.add(Component.translatable("trade.vaporeora.promotion.fallback"));
        }
    }
}
