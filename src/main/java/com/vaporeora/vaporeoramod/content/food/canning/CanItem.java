package com.vaporeora.vaporeoramod.content.food.canning;

import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * One of the five generic filled cans. The can is not edible; right-clicking
 * opens it and returns the food plus an empty can. The mirrored TFC food
 * component supplies nutrition and trait lines, while this class adds the
 * contents/score/safe-window lines.
 */
public class CanItem extends Item
{
    private final CanCategory category;

    public CanItem(CanCategory category, Properties properties)
    {
        super(properties);
        this.category = category;
    }

    public CanCategory getCategory()
    {
        return category;
    }

    @Override
    public int getMaxStackSize(ItemStack stack)
    {
        // TFC's item size manager can override the default MAX_STACK_SIZE
        // component, so keep the designed can limit explicit.
        return 8;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)
    {
        final ItemStack stack = player.getItemInHand(hand);
        final CanContents data = stack.get(ModDataComponents.CAN_CONTENTS.get());
        if (data == null || data.isEmpty())
        {
            return InteractionResultHolder.pass(stack);
        }
        // A knife in the offhand is required to open a can.
        if (!player.getOffhandItem().is(ModTags.Items.KNIVES))
        {
            if (!level.isClientSide)
            {
                player.displayClientMessage(Component.translatable("message.vaporeora.can.need_knife"), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (level.isClientSide)
        {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        CanningHelper.openCan(level, player, stack, data);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected)
    {
        // Materialize the failure state lazily; chests stay lazy until opened.
        if (level.isClientSide || (level.getGameTime() & 19L) != 0L)
        {
            return;
        }
        final CanContents data = stack.get(ModDataComponents.CAN_CONTENTS.get());
        if (data == null || data.isEmpty() || data.permanent() || data.spoilage() != Spoilage.NONE)
        {
            return;
        }
        final long now = Calendars.get().getTicks();
        if (now <= data.safeUntil())
        {
            return;
        }
        final Spoilage spoilage = data.spoilageAt(now);
        stack.set(ModDataComponents.CAN_CONTENTS.get(), data.withSpoilage(spoilage));
        final var trait = CanningHelper.spoilageTrait(spoilage);
        if (trait != null)
        {
            FoodCapability.applyTrait(stack, trait);
            // applyTrait recalculates the creation date, so re-hide the expiry.
            FoodCapability.setInvisibleNonDecaying(stack);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        final CanContents data = stack.get(ModDataComponents.CAN_CONTENTS.get());
        if (data == null || data.isEmpty())
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.can.empty").withStyle(ChatFormatting.GRAY));
            return;
        }

        tooltip.add(Component.translatable("tooltip.vaporeora.can.contents",
                data.food().getHoverName(), data.food().getCount())
            .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.can.liquid", data.liquid().displayName())
            .withStyle(data.liquid() == PackingLiquid.NONE ? ChatFormatting.DARK_GRAY : ChatFormatting.AQUA));

        final int score = (data.sterilized() ? 1 : 0) + (data.vacuum() ? 1 : 0);
        final int required = data.acid().requiredTraits();
        final ChatFormatting scoreColor = score >= required ? ChatFormatting.GOLD : ChatFormatting.GRAY;
        tooltip.add(Component.translatable("tooltip.vaporeora.can.score", score, required).withStyle(scoreColor));

        if (!data.sterilized())
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.can.unsterilized").withStyle(ChatFormatting.RED));
        }
        if (category.isFruit())
        {
            tooltip.add(Component.translatable(data.preDried()
                    ? "tooltip.vaporeora.can.pre_dried"
                    : "tooltip.vaporeora.can.not_pre_dried")
                .withStyle(data.preDried() ? ChatFormatting.GRAY : ChatFormatting.RED));
        }

        final long now = Calendars.CLIENT.getTicks();
        if (data.permanent())
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.can.permanent").withStyle(ChatFormatting.GOLD));
        }
        else
        {
            final Spoilage spoilage = data.spoilageAt(now);
            if (spoilage == Spoilage.BOTULISM)
            {
                if (!FoodCapability.hasTrait(stack, ModFoodTraits.BOTULISM))
                {
                    tooltip.add(Component.translatable("tooltip.vaporeora.can.spoiled.botulism")
                        .withStyle(ChatFormatting.RED));
                }
            }
            else if (spoilage == Spoilage.BULGING)
            {
                if (!FoodCapability.hasTrait(stack, ModFoodTraits.BULGING))
                {
                    tooltip.add(Component.translatable("tooltip.vaporeora.can.spoiled.bulging")
                        .withStyle(ChatFormatting.RED));
                }
            }
            else
            {
                final long remaining = Math.max(0L, data.safeUntil() - now);
                tooltip.add(Component.translatable("tooltip.vaporeora.can.safe",
                        Calendars.CLIENT.getTimeDelta(remaining))
                    .withStyle(ChatFormatting.DARK_GREEN));
            }
        }

        tooltip.add(Component.translatable(data.metal() == CanMetal.TIN
                ? "tooltip.vaporeora.can.metal.tin"
                : "tooltip.vaporeora.can.metal.zinc")
            .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.can.open").withStyle(ChatFormatting.DARK_GRAY));

        super.appendHoverText(stack, context, tooltip, flag);
    }
}
