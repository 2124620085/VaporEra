package com.vaporeora.vaporeoramod.content.smelting;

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
 * One batch of smelting slag.
 *
 * The metal type and its recoverable value live in the vanilla custom-data
 * component, so one item can represent iron, copper, bismuth or mixed slag.
 * A future slag reprocessing step can read these keys instead of adding a new
 * item for every metal.
 */
public class SmelterSlagItem extends Item
{
    public static final String METAL = "metal";
    public static final String METAL_MB = "metal_mb";
    public static final String SOURCE = "source";

    public SmelterSlagItem(Properties properties)
    {
        super(properties);
    }

    public static ItemStack create(String metal, int metalMb, String source)
    {
        return create(metal, metalMb, source, 1);
    }

    public static ItemStack create(String metal, int metalMb, String source, int count)
    {
        final ItemStack stack = new ItemStack(ModItems.SMELTER_SLAG.get(), Math.max(1, count));
        setData(stack, metal, metalMb, source);
        return stack;
    }

    public static void setData(ItemStack stack, String metal, int metalMb, String source)
    {
        final CompoundTag tag = new CompoundTag();
        if (metal != null && !metal.isBlank())
        {
            tag.putString(METAL, metal);
        }
        if (metalMb > 0)
        {
            tag.putInt(METAL_MB, metalMb);
        }
        if (source != null && !source.isBlank())
        {
            tag.putString(SOURCE, source);
        }
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static CompoundTag data(ItemStack stack)
    {
        final CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new CompoundTag() : data.copyTag();
    }

    public static String metal(ItemStack stack)
    {
        return data(stack).getString(METAL);
    }

    public static int metalMb(ItemStack stack)
    {
        return Math.max(0, data(stack).getInt(METAL_MB));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        final CompoundTag tag = data(stack);
        final String metal = tag.getString(METAL);
        final int metalMb = Math.max(0, tag.getInt(METAL_MB));
        final String source = tag.getString(SOURCE);

        final Component metalName = metal.isEmpty()
            ? Component.translatable("tooltip.vaporeora.smelter_slag.mixed")
            : metalName(metal);

        if (metalMb > 0)
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.smelter_slag", metalName, metalMb)
                .withStyle(ChatFormatting.GRAY));
        }
        else
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.smelter_slag.empty", metalName)
                .withStyle(ChatFormatting.GRAY));
        }

        if (!source.isEmpty())
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.smelter_slag.source." + source)
                .withStyle(ChatFormatting.DARK_GRAY));
        }

        if (metalMb > 0 && SlagMetals.isRecyclable(metal))
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.smelter_slag.recycle")
                .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /**
     * TFC's own metal keys use names like cast_iron/wrought_iron and do not
     * contain a plain "iron" key. Use our own small mapping so the slag tooltip
     * never shows a raw translation key.
     */
    private static Component metalName(String metal)
    {
        return switch (metal)
        {
            case "iron", "copper", "nickel", "tin", "bismuth", "zinc", "gold", "silver", "mixed" ->
                Component.translatable("tooltip.vaporeora.metal." + metal);
            default -> Component.literal(metal);
        };
    }
}
