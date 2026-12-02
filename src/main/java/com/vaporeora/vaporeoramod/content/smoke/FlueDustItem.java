package com.vaporeora.vaporeoramod.content.smoke;

import java.util.List;

import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

/**
 * One batch of mixed flue dust exported from a settling chamber.
 *
 * The mixture is stored in the vanilla custom-data component so one item can
 * carry arsenic, zinc and iron dust together. This is deliberately a single
 * item: several furnaces running different recipes can share one chamber
 * without filling separate type slots. A future ash can / separator will read
 * this NBT and split the batch into the individual dusts.
 */
public class FlueDustItem extends Item
{
    public static final String ARSENIC = "arsenic";
    public static final String ZINC = "zinc";
    public static final String IRON = "iron";

    public FlueDustItem(Properties properties)
    {
        super(properties);
    }

    public static ItemStack create(int arsenic, int zinc, int iron)
    {
        final ItemStack stack = new ItemStack(ModItems.FLUE_DUST.get());
        setMixture(stack, arsenic, zinc, iron);
        return stack;
    }

    public static void setMixture(ItemStack stack, int arsenic, int zinc, int iron)
    {
        final CompoundTag tag = new CompoundTag();
        if (arsenic > 0)
        {
            tag.putInt(ARSENIC, arsenic);
        }
        if (zinc > 0)
        {
            tag.putInt(ZINC, zinc);
        }
        if (iron > 0)
        {
            tag.putInt(IRON, iron);
        }
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static int total(ItemStack stack)
    {
        final CompoundTag tag = mixture(stack);
        return Math.max(0, tag.getInt(ARSENIC)) + Math.max(0, tag.getInt(ZINC)) + Math.max(0, tag.getInt(IRON));
    }

    public static CompoundTag mixture(ItemStack stack)
    {
        final CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new CompoundTag() : data.copyTag();
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        final CompoundTag tag = mixture(stack);
        final int arsenic = Math.max(0, tag.getInt(ARSENIC));
        final int zinc = Math.max(0, tag.getInt(ZINC));
        final int iron = Math.max(0, tag.getInt(IRON));

        if (arsenic + zinc + iron <= 0)
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.flue_dust.empty").withStyle(ChatFormatting.GRAY));
            return;
        }

        tooltip.add(Component.translatable("tooltip.vaporeora.flue_dust.mixture", arsenic, zinc, iron)
            .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.flue_dust.later")
            .withStyle(ChatFormatting.DARK_GRAY));
    }
}
