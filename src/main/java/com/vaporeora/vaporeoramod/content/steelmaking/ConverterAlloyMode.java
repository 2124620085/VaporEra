package com.vaporeora.vaporeoramod.content.steelmaking;

import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.fluids.TFCFluids;
import net.dries007.tfc.util.Metal;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/**
 * The three TFC alloy-steel families the converter can make.
 *
 * <p>Black steel uses two additions (nickel + black bronze). Blue and red
 * steel use three (black steel + one secondary + one tertiary), matching TFC's
 * {@code weak_blue_steel} and {@code weak_red_steel} alloy recipes.</p>
 */
public enum ConverterAlloyMode
{
    BLACK("black",
        ModTags.Items.NICKEL_INGOTS,
        ModTags.Items.BLACK_BRONZE_INGOTS,
        null,
        "镍", "青", "",
        Metal.HIGH_CARBON_BLACK_STEEL,
        Metal.WEAK_STEEL),
    BLUE("blue",
        ModTags.Items.BLACK_STEEL_INGOTS,
        ModTags.Items.BISMUTH_BRONZE_INGOTS,
        ModTags.Items.STERLING_SILVER_INGOTS,
        "黑", "铋", "银",
        Metal.HIGH_CARBON_BLUE_STEEL,
        Metal.WEAK_BLUE_STEEL),
    RED("red",
        ModTags.Items.BLACK_STEEL_INGOTS,
        ModTags.Items.BRASS_INGOTS,
        ModTags.Items.ROSE_GOLD_INGOTS,
        "黑", "黄", "玫",
        Metal.HIGH_CARBON_RED_STEEL,
        Metal.WEAK_RED_STEEL);

    private final String id;
    private final TagKey<Item> primaryTag;
    private final TagKey<Item> secondaryTag;
    @Nullable
    private final TagKey<Item> tertiaryTag;
    private final String primaryBadge;
    private final String secondaryBadge;
    private final String tertiaryBadge;
    private final Metal highCarbonMetal;
    private final Metal weakMetal;

    ConverterAlloyMode(String id,
                       TagKey<Item> primaryTag,
                       TagKey<Item> secondaryTag,
                       @Nullable TagKey<Item> tertiaryTag,
                       String primaryBadge,
                       String secondaryBadge,
                       String tertiaryBadge,
                       Metal highCarbonMetal,
                       Metal weakMetal)
    {
        this.id = id;
        this.primaryTag = primaryTag;
        this.secondaryTag = secondaryTag;
        this.tertiaryTag = tertiaryTag;
        this.primaryBadge = primaryBadge;
        this.secondaryBadge = secondaryBadge;
        this.tertiaryBadge = tertiaryBadge;
        this.highCarbonMetal = highCarbonMetal;
        this.weakMetal = weakMetal;
    }

    public String id()
    {
        return id;
    }

    public boolean isAdvanced()
    {
        return this != BLACK;
    }

    public boolean hasTertiary()
    {
        return tertiaryTag != null;
    }

    public boolean isPrimaryIngot(ItemStack stack)
    {
        return !stack.isEmpty() && stack.is(primaryTag);
    }

    public boolean isSecondaryIngot(ItemStack stack)
    {
        return !stack.isEmpty() && stack.is(secondaryTag);
    }

    public boolean isTertiaryIngot(ItemStack stack)
    {
        return tertiaryTag != null && !stack.isEmpty() && stack.is(tertiaryTag);
    }

    public String primaryBadge()
    {
        return primaryBadge;
    }

    public String secondaryBadge()
    {
        return secondaryBadge;
    }

    public String tertiaryBadge()
    {
        return tertiaryBadge;
    }

    public Fluid highCarbonFluid()
    {
        return TFCFluids.METALS.get(highCarbonMetal).getSource();
    }

    public Fluid weakFluid()
    {
        return TFCFluids.METALS.get(weakMetal).getSource();
    }

    public ConverterAlloyMode next()
    {
        final ConverterAlloyMode[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public String translationKey()
    {
        return "gui.vaporeora.bessemer_converter.alloy.mode." + id;
    }

    public String slotKey(String part)
    {
        return "gui.vaporeora.bessemer_converter.alloy.slot." + part + "." + id;
    }

    public String ratioLabelKey(String part)
    {
        return "gui.vaporeora.bessemer_converter.alloy." + part + "." + id;
    }

    public String tooltipRatioKey()
    {
        return "gui.vaporeora.bessemer_converter.alloy.tooltip.ratio." + id;
    }

    public String tooltipOutputKey()
    {
        return "gui.vaporeora.bessemer_converter.alloy.tooltip.output." + id;
    }

    public static ConverterAlloyMode byOrdinal(int ordinal)
    {
        final ConverterAlloyMode[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : BLACK;
    }
}
