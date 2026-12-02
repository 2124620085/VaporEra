package com.vaporeora.vaporeoramod.content.qol.bag;

import java.util.List;
import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.qol.container.BagContents;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import net.dries007.tfc.common.container.ItemStackContainerProvider;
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

/**
 * Shared 16-slot filtered bag. The ore and seed bags only differ by their
 * {@link BagType}; the GUI, weight capacity and active-pickup logic are shared.
 */
public class BagItem extends Item
{
    private static final ItemStackContainerProvider BAG_PROVIDER =
        new ItemStackContainerProvider(BagMenu::create);

    private final BagType type;

    public BagItem(BagType type, Properties properties)
    {
        super(properties);
        this.type = type;
    }

    public BagType getType()
    {
        return type;
    }

    public BagContents getContents(ItemStack stack)
    {
        return stack.getOrDefault(ModDataComponents.BAG_CONTENTS, BagContents.EMPTY);
    }

    public void setContents(ItemStack stack, BagContents contents)
    {
        stack.set(ModDataComponents.BAG_CONTENTS, contents);
    }

    public boolean isActive(ItemStack stack)
    {
        return stack.getOrDefault(ModDataComponents.BAG_ACTIVE, false);
    }

    public void setActive(ItemStack stack, boolean active)
    {
        stack.set(ModDataComponents.BAG_ACTIVE, active);
    }

    @Override
    public int getMaxStackSize(ItemStack stack)
    {
        return 1;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)
    {
        final ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown())
        {
            toggle(level, player, stack);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        open(level, player, hand);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        final Player player = context.getPlayer();
        final Level level = context.getLevel();
        if (player == null)
        {
            return InteractionResult.PASS;
        }

        final ItemStack stack = context.getItemInHand();
        if (player.isShiftKeyDown())
        {
            toggle(level, player, stack);
            return InteractionResult.sidedSuccess(level.isClientSide());
        }

        open(level, player, context.getHand());
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private void open(Level level, Player player, InteractionHand hand)
    {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer)
        {
            BAG_PROVIDER.openScreen(serverPlayer, hand);
        }
    }

    private void toggle(Level level, Player player, ItemStack stack)
    {
        if (!level.isClientSide)
        {
            final boolean active = !isActive(stack);
            setActive(stack, active);
            player.displayClientMessage(Component.translatable(
                active ? "message.vaporeora.bag.active_on" : "message.vaporeora.bag.active_off",
                stack.getHoverName()
            ), true);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        final BagContents contents = getContents(stack);
        final int weight = contents.totalWeight();
        final int capacity = Config.BAG_CAPACITY_WEIGHT.get();
        tooltip.add(Component.translatable("tooltip.vaporeora.bag.capacity", weight, capacity)
            .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(isActive(stack)
            ? "tooltip.vaporeora.bag.active_on"
            : "tooltip.vaporeora.bag.active_off").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.vaporeora.bag.toggle").withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
