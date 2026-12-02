package com.vaporeora.vaporeoramod.content.roasting;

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
 * Flue dust after the de-arsenic roast. The remaining zinc, iron and residual
 * arsenic are stored in the custom-data component so the leaching vat can
 * process one batch without separate item variants.
 */
public class DearsenizedDustItem extends Item
{
    public static final String ARSENIC = "arsenic";
    public static final String ZINC = "zinc";
    public static final String IRON = "iron";

    public DearsenizedDustItem(Properties properties)
    {
        super(properties);
    }

    public static ItemStack create(int zinc, int iron, int arsenic)
    {
        final ItemStack stack = new ItemStack(ModItems.DEARSENIZED_DUST.get());
        setMixture(stack, zinc, iron, arsenic);
        return stack;
    }

    public static void setMixture(ItemStack stack, int zinc, int iron, int arsenic)
    {
        final CompoundTag tag = new CompoundTag();
        if (zinc > 0)
        {
            tag.putInt(ZINC, zinc);
        }
        if (iron > 0)
        {
            tag.putInt(IRON, iron);
        }
        if (arsenic > 0)
        {
            tag.putInt(ARSENIC, arsenic);
        }
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static CompoundTag mixture(ItemStack stack)
    {
        final CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new CompoundTag() : data.copyTag();
    }

    public static int total(ItemStack stack)
    {
        final CompoundTag tag = mixture(stack);
        return Math.max(0, tag.getInt(ZINC)) + Math.max(0, tag.getInt(IRON)) + Math.max(0, tag.getInt(ARSENIC));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        final CompoundTag tag = mixture(stack);
        final int zinc = Math.max(0, tag.getInt(ZINC));
        final int iron = Math.max(0, tag.getInt(IRON));
        final int arsenic = Math.max(0, tag.getInt(ARSENIC));

        if (zinc + iron + arsenic <= 0)
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.dearsenized_dust.empty").withStyle(ChatFormatting.GRAY));
            return;
        }

        tooltip.add(Component.translatable("tooltip.vaporeora.dearsenized_dust.mixture", zinc, iron, arsenic)
            .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.dearsenized_dust.later")
            .withStyle(ChatFormatting.DARK_GRAY));
    }
}
