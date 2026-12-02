package com.vaporeora.vaporeoramod.content.food.canning;

import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.component.TFCComponents;
import net.dries007.tfc.common.component.fluid.FluidComponent;
import net.dries007.tfc.common.items.FluidContainerItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * The empty can doubles as a small packing-liquid container. Fill it with
 * water, vinegar, brine, sugar water or oil, then seal food inside it with a
 * hammer. The liquid is converted to {@link PackingLiquid} and the can loses
 * its fluid capability once sealed, so finished cans remain stackable.
 */
public class EmptyCanItem extends FluidContainerItem
{
    /** One can holds 100 mB, matching the pot fruit recipe. */
    public static final int CAPACITY = 100;
    public static final int EMPTY_STACK_SIZE = 16;

    public EmptyCanItem(Properties properties)
    {
        super(properties, () -> CAPACITY, ModTags.Fluids.CAN_PACKING, false, () -> false);
    }

    @Override
    public int getMaxStackSize(ItemStack stack)
    {
        // TFC's item-size data map can raise the item component back to 64,
        // so keep the designed 16 / 1 split explicit.
        final FluidComponent fluid = stack.get(TFCComponents.FLUID);
        return fluid == null || fluid.content().isEmpty() ? EMPTY_STACK_SIZE : 1;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)
    {
        final ItemStack stack = player.getItemInHand(hand);
        // Sneak + right-click air empties the can so the player can switch
        // from water to brine without crafting a new can.
        if (player.isShiftKeyDown())
        {
            final FluidComponent fluid = stack.get(TFCComponents.FLUID);
            if (fluid != null && !fluid.content().isEmpty())
            {
                if (!level.isClientSide)
                {
                    stack.set(TFCComponents.FLUID, FluidComponent.EMPTY);
                    player.displayClientMessage(Component.translatable("message.vaporeora.empty_can.emptied"), true);
                }
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
            }
        }
        return super.use(level, player, hand);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        // TFC adds the fluid units/capacity line when the can is filled.
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.vaporeora.empty_can").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.empty_can.empty").withStyle(ChatFormatting.DARK_GRAY));
    }
}
