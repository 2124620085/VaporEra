package com.vaporeora.vaporeoramod.content.toxic;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class MedicineItem extends Item
{
    private final MedicineType type;

    public MedicineItem(MedicineType type, Properties properties)
    {
        super(properties);
        this.type = type;
    }

    public MedicineType getMedicineType()
    {
        return type;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)
    {
        final ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide)
        {
            return InteractionResultHolder.success(stack);
        }
        if (!(player instanceof ServerPlayer serverPlayer))
        {
            return InteractionResultHolder.pass(stack);
        }
        if (player.getCooldowns().isOnCooldown(this))
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.medicine.cooldown"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (!ToxinExposureManager.useMedicine(serverPlayer, type))
        {
            return InteractionResultHolder.fail(stack);
        }

        player.getCooldowns().addCooldown(this, type.cooldownTicks());
        player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_DRINK,
            SoundSource.PLAYERS, 0.8F, 1.0F);
        if (!player.getAbilities().instabuild)
        {
            stack.shrink(1);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable(type.tooltipKey()).withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
