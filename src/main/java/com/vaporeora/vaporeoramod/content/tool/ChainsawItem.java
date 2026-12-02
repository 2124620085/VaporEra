package com.vaporeora.vaporeoramod.content.tool;

import java.util.List;
import java.util.function.Consumer;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.common.TFCTiers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Red-steel powered axe. It is tagged as a Minecraft axe so TFC's existing
 * felling helper treats it as an axe; ChainsawEvents charges fuel per felled
 * log. Work mode only gates block breaking, not the ordinary axe stripping
 * interaction.
 */
public class ChainsawItem extends AxeItem implements PoweredTool
{
    public ChainsawItem(Properties properties)
    {
        super(TFCTiers.RED_STEEL, properties);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state)
    {
        if (!PoweredToolHelper.isActive(stack))
        {
            return 1.0F;
        }
        return super.isCorrectToolForDrops(stack, state) ? Config.POWERED_TOOL_SPEED.get().floatValue() : 1.0F;
    }

    @Override
    public Item headlessItem()
    {
        return ModItems.HEADLESS_CHAINSAW.get();
    }

    @Override
    public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T entity, Consumer<Item> onBroken)
    {
        return PoweredToolHelper.handleDurabilityBreak(stack, amount, entity, headlessItem());
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player)
    {
        return PoweredToolHelper.isActive(player.getMainHandItem());
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity entity)
    {
        final boolean result = super.mineBlock(stack, level, state, pos, entity);
        if (!level.isClientSide && !stack.isEmpty() && super.isCorrectToolForDrops(stack, state))
        {
            PoweredToolHelper.consumeForBlock(stack, entity);
        }
        return result;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)
    {
        final ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown())
        {
            if (!level.isClientSide)
            {
                PoweredToolHelper.toggle(stack, player, false);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        final Player player = context.getPlayer();
        if (player != null && player.isShiftKeyDown())
        {
            if (!context.getLevel().isClientSide)
            {
                PoweredToolHelper.toggle(context.getItemInHand(), player, false);
            }
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        return super.useOn(context);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable("tooltip.vaporeora.chainsaw.wood")
            .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.chainsaw.felling")
            .withStyle(ChatFormatting.DARK_GRAY));
        PoweredToolHelper.appendHoverText(stack, tooltip);
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
