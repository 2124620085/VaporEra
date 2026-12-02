package com.vaporeora.vaporeoramod.content.tool.treatment;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.common.component.heat.HeatDefinition;
import net.dries007.tfc.common.items.TFCItems;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.jetbrains.annotations.Nullable;

/**
 * Classification and shared logic for the three tool treatment lines.
 *
 * <p>Only TFC metal tools and weapons are recognised. Stone and obsidian tools
 * have no TFC heat definition, so they fall out of every heat treatment.</p>
 */
public final class ToolTreatmentHelper
{
    public enum QuenchKind
    {
        NONE,
        EDGE,
        CARBON_HARDEN,
        CARBON_REHARDEN,
        CARBON_TEMPER
    }

    public static boolean isTreatableTool(ItemStack stack)
    {
        return stack.is(ItemTags.SWORDS)
            || stack.is(ItemTags.PICKAXES)
            || stack.is(ItemTags.AXES)
            || stack.is(ItemTags.SHOVELS)
            || stack.is(ItemTags.HOES)
            || stack.is(ModTags.Items.KNIVES)
            || stack.is(TFCTags.Items.TOOLS_HAMMER)
            || stack.is(TFCTags.Items.TOOLS_SAW)
            || stack.is(TFCTags.Items.TOOLS_SCYTHE)
            || stack.is(TFCTags.Items.TOOLS_PROPICK)
            || stack.is(TFCTags.Items.TOOLS_CHISEL);
    }

    public static boolean isHeatTreatable(ItemStack stack)
    {
        return isTreatableTool(stack) && HeatCapability.has(stack);
    }

    public static boolean isIronSteelTool(ItemStack stack)
    {
        return isTreatableTool(stack)
            && (stack.is(TFCTags.Items.TOOLS_WROUGHT_IRON)
            || stack.is(TFCTags.Items.TOOLS_STEEL)
            || stack.is(TFCTags.Items.TOOLS_BLACK_STEEL)
            || stack.is(TFCTags.Items.TOOLS_BLUE_STEEL)
            || stack.is(TFCTags.Items.TOOLS_RED_STEEL));
    }

    public static boolean isCopperAlloyTool(ItemStack stack)
    {
        return isTreatableTool(stack)
            && (stack.is(TFCTags.Items.TOOLS_COPPER)
            || stack.is(TFCTags.Items.TOOLS_BISMUTH_BRONZE)
            || stack.is(TFCTags.Items.TOOLS_BLACK_BRONZE)
            || stack.is(TFCTags.Items.TOOLS_BRONZE));
    }

    public static boolean isSharpTool(ItemStack stack)
    {
        return stack.is(ItemTags.SWORDS) || stack.is(ModTags.Items.KNIVES);
    }

    public static boolean isEfficiencyTool(ItemStack stack)
    {
        return isTreatableTool(stack) && !isSharpTool(stack);
    }

    public static boolean isCarburizingMaterial(ItemStack stack)
    {
        return stack.is(ModTags.Items.CARBURIZING_MATERIALS);
    }

    @Nullable
    public static ClayCoating.ClayType clayType(ItemStack stack)
    {
        if (stack.is(Items.CLAY_BALL))
        {
            return ClayCoating.ClayType.CLAY;
        }
        if (stack.is(TFCItems.FIRE_CLAY.asItem()))
        {
            return ClayCoating.ClayType.FIRE_CLAY;
        }
        if (stack.is(TFCItems.KAOLIN_CLAY.asItem()))
        {
            return ClayCoating.ClayType.KAOLIN;
        }
        return null;
    }

    @Nullable
    public static CarbonTreatment getCarbon(ItemStack stack)
    {
        return stack.get(ModDataComponents.CARBON_TREATMENT.get());
    }

    public static void setCarbon(ItemStack stack, CarbonTreatment treatment)
    {
        stack.set(ModDataComponents.CARBON_TREATMENT.get(), treatment);
    }

    @Nullable
    public static ClayCoating getClay(ItemStack stack)
    {
        return stack.get(ModDataComponents.CLAY_COATING.get());
    }

    public static void setClay(ItemStack stack, ClayCoating coating)
    {
        stack.set(ModDataComponents.CLAY_COATING.get(), coating);
    }

    public static void clearClay(ItemStack stack)
    {
        stack.remove(ModDataComponents.CLAY_COATING.get());
    }

    public static int getColdWork(ItemStack stack)
    {
        return stack.getOrDefault(ModDataComponents.COLD_WORK_LEVEL.get(), 0);
    }

    public static void setColdWork(ItemStack stack, int level)
    {
        if (level <= 0)
        {
            stack.remove(ModDataComponents.COLD_WORK_LEVEL.get());
        }
        else
        {
            stack.set(ModDataComponents.COLD_WORK_LEVEL.get(), level);
        }
    }

    public static boolean hasActiveTreatment(ItemStack stack)
    {
        final CarbonTreatment carbon = getCarbon(stack);
        return (carbon != null && carbon.active()) || getClay(stack) != null;
    }

    public static float forgingTemperature(ItemStack stack)
    {
        final HeatDefinition definition = HeatCapability.getDefinition(stack);
        return definition == null ? Float.MAX_VALUE : definition.forgingTemperature();
    }

    /**
     * Decides whether a barrel quench on this tool should advance a treatment.
     * Knife skinning/cutting traits are handled separately by the knife handler.
     */
    public static QuenchKind quenchKind(ItemStack stack, float temperature)
    {
        if (!isHeatTreatable(stack))
        {
            return QuenchKind.NONE;
        }

        final float forging = forgingTemperature(stack);
        final ClayCoating clay = getClay(stack);
        if (clay != null)
        {
            return !clay.quenched() && temperature >= forging ? QuenchKind.EDGE : QuenchKind.NONE;
        }

        final CarbonTreatment carbon = getCarbon(stack);
        if (carbon != null)
        {
            switch (carbon.stage())
            {
                case CARBURIZED:
                    return temperature >= forging ? QuenchKind.CARBON_HARDEN : QuenchKind.NONE;
                case HARDENED:
                    if (temperature >= forging)
                    {
                        return QuenchKind.CARBON_REHARDEN;
                    }
                    final float min = (float) Math.min(Config.TOOL_TEMPER_MIN_TEMPERATURE.get(),
                        Config.TOOL_TEMPER_MAX_TEMPERATURE.get());
                    final float max = (float) Math.max(Config.TOOL_TEMPER_MIN_TEMPERATURE.get(),
                        Config.TOOL_TEMPER_MAX_TEMPERATURE.get());
                    return temperature >= min && temperature <= max
                        ? QuenchKind.CARBON_TEMPER
                        : QuenchKind.NONE;
                case COMPLETE:
                default:
                    return QuenchKind.NONE;
            }
        }
        return QuenchKind.NONE;
    }

    public static int baseDurability(ItemStack stack)
    {
        if (stack.getItem() instanceof TieredItem tiered)
        {
            return tiered.getTier().getUses();
        }
        return Math.max(1, stack.getMaxDamage());
    }

    public static void applyColdWork(ItemStack stack, int newLevel)
    {
        final int base = baseDurability(stack);
        final int step = Math.max(1, Math.round(base
            * Config.TOOL_COLD_WORK_STEP_PERCENT.get().floatValue() / 100.0f));
        final int capped = Math.min(newLevel, Config.TOOL_COLD_WORK_MAX_STEPS.get());
        final int newMax = base + step * capped;
        stack.set(DataComponents.MAX_DAMAGE, newMax);
        setColdWork(stack, capped);
    }

    public static int coldWorkBonusPercent(int level)
    {
        return Math.round(Math.min(level, Config.TOOL_COLD_WORK_MAX_STEPS.get())
            * Config.TOOL_COLD_WORK_STEP_PERCENT.get().floatValue());
    }

    /** Damage the tool must have taken before the next cold-forging step is allowed. */
    public static int coldWorkRequiredDamage(ItemStack stack)
    {
        final int max = Math.max(0, stack.getMaxDamage());
        return max <= 0 ? 0 : (int) Math.ceil(max
            * Config.TOOL_COLD_WORK_REQUIRED_DAMAGE_PERCENT.get().floatValue() / 100.0);
    }

    /** Durability restored by one cold-forging step, based on the tool's current maximum. */
    public static int coldWorkRepairAmount(ItemStack stack)
    {
        final int max = Math.max(0, stack.getMaxDamage());
        final float percent = Config.TOOL_COLD_WORK_REPAIR_PERCENT.get().floatValue();
        if (max <= 0 || percent <= 0)
        {
            return 0;
        }
        return Math.max(1, Math.round(max * percent / 100.0f));
    }

    public static int getEnchantmentLevel(ItemStack stack, ResourceKey<Enchantment> key, ServerLevel level)
    {
        final Holder<Enchantment> holder = level.registryAccess()
            .lookupOrThrow(Registries.ENCHANTMENT)
            .getOrThrow(key);
        return EnchantmentHelper.getItemEnchantmentLevel(holder, stack);
    }

    public static void setEnchantmentAtLeast(ItemStack stack, ResourceKey<Enchantment> key, int level,
        ServerLevel serverLevel)
    {
        if (level <= 0)
        {
            return;
        }
        final Holder<Enchantment> holder = serverLevel.registryAccess()
            .lookupOrThrow(Registries.ENCHANTMENT)
            .getOrThrow(key);
        final int current = EnchantmentHelper.getItemEnchantmentLevel(holder, stack);
        if (level <= current)
        {
            return;
        }
        EnchantmentHelper.updateEnchantments(stack, mutable -> mutable.set(holder, level));
    }

    public static int applyUnbreaking(ItemStack stack, int level, ServerLevel serverLevel)
    {
        final int capped = Math.min(level, Config.TOOL_UNBREAKING_MAX_LEVEL.get());
        setEnchantmentAtLeast(stack, Enchantments.UNBREAKING, capped, serverLevel);
        return getEnchantmentLevel(stack, Enchantments.UNBREAKING, serverLevel);
    }

    public static int applyEdgeEnchantment(ItemStack stack, int level, ServerLevel serverLevel)
    {
        final int capped = Math.min(level, Config.TOOL_EDGE_MAX_LEVEL.get());
        if (isSharpTool(stack))
        {
            setEnchantmentAtLeast(stack, Enchantments.SHARPNESS, capped, serverLevel);
            return getEnchantmentLevel(stack, Enchantments.SHARPNESS, serverLevel);
        }
        if (isEfficiencyTool(stack))
        {
            setEnchantmentAtLeast(stack, Enchantments.EFFICIENCY, capped, serverLevel);
            return getEnchantmentLevel(stack, Enchantments.EFFICIENCY, serverLevel);
        }
        return 0;
    }

    private ToolTreatmentHelper() {}
}
