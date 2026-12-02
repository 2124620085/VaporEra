package com.vaporeora.vaporeoramod.content.tool;

import java.util.List;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * Shared fuel and work-mode state for the jackhammer and chainsaw. The fuel
 * value is stored on the stack as "wood tar units" so a later diesel fuel can
 * simply map to more units without changing tool saves.
 */
public final class PoweredToolHelper
{
    public static final int MODE_OFF = 0;
    public static final int MODE_SINGLE = 1;
    public static final int MODE_AREA = 2;

    public static int getFuel(ItemStack stack)
    {
        return stack.getOrDefault(ModDataComponents.POWERED_TOOL_FUEL, 0);
    }

    public static int getMaxFuel()
    {
        return Config.POWERED_TOOL_FUEL_CAPACITY.get();
    }

    public static void setFuel(ItemStack stack, int fuel)
    {
        stack.set(ModDataComponents.POWERED_TOOL_FUEL, Mth.clamp(fuel, 0, getMaxFuel()));
    }

    public static int getMode(ItemStack stack)
    {
        return stack.getOrDefault(ModDataComponents.POWERED_TOOL_MODE, MODE_OFF);
    }

    public static void setMode(ItemStack stack, int mode)
    {
        stack.set(ModDataComponents.POWERED_TOOL_MODE, Mth.clamp(mode, MODE_OFF, MODE_AREA));
    }

    public static boolean isActive(ItemStack stack)
    {
        return getMode(stack) != MODE_OFF && getFuel(stack) > 0;
    }

    public static boolean isAreaMode(ItemStack stack)
    {
        return getMode(stack) == MODE_AREA;
    }

    public static boolean isPoweredTool(ItemStack stack)
    {
        return stack.getItem() instanceof PoweredTool;
    }

    /** A creative-tab stack starts full so the tools can be tested without a filler. */
    public static ItemStack createCreativeStack(Item item)
    {
        final ItemStack stack = new ItemStack(item);
        setFuel(stack, getMaxFuel());
        setMode(stack, MODE_OFF);
        return stack;
    }

    /**
     * Sneak-right-click cycles off -> single -> (3x3) -> off. Turning a tool on
     * with no fuel is refused so the player sees why it does not work.
     */
    public static void toggle(ItemStack stack, Player player, boolean areaCapable)
    {
        final int current = getMode(stack);
        final int next;
        if (areaCapable)
        {
            next = current == MODE_OFF ? MODE_SINGLE : current == MODE_SINGLE ? MODE_AREA : MODE_OFF;
        }
        else
        {
            next = current == MODE_OFF ? MODE_SINGLE : MODE_OFF;
        }

        if (next != MODE_OFF && getFuel(stack) <= 0)
        {
            setMode(stack, MODE_OFF);
            player.displayClientMessage(Component.translatable("message.vaporeora.powered_tool.no_fuel"), true);
            return;
        }

        setMode(stack, next);
        player.displayClientMessage(Component.translatable("message.vaporeora.powered_tool.mode", modeComponent(next)), true);
    }

    /**
     * Consumes fuel for one action. Returns false when the tool has no fuel left
     * (the caller can then cancel its special behaviour). Creative mode with the
     * config option enabled never consumes fuel.
     */
    public static boolean consumeFuel(ItemStack stack, int amount, @Nullable Player player)
    {
        if (amount <= 0)
        {
            return true;
        }
        if (player != null && player.isCreative() && Config.POWERED_TOOL_CREATIVE_INFINITE_FUEL.get())
        {
            return true;
        }

        final int fuel = getFuel(stack);
        if (fuel < amount)
        {
            setMode(stack, MODE_OFF);
            if (player != null)
            {
                player.displayClientMessage(Component.translatable("message.vaporeora.powered_tool.no_fuel"), true);
            }
            return false;
        }

        setFuel(stack, fuel - amount);
        if (getFuel(stack) <= 0)
        {
            setMode(stack, MODE_OFF);
            if (player != null)
            {
                player.displayClientMessage(Component.translatable("message.vaporeora.powered_tool.no_fuel"), true);
            }
        }
        return true;
    }

    public static void consumeForBlock(ItemStack stack, LivingEntity entity)
    {
        if (!isActive(stack))
        {
            return;
        }
        consumeFuel(stack, Config.POWERED_TOOL_FUEL_PER_BLOCK.get(), entity instanceof Player player ? player : null);
    }

    /**
     * Called from the item's damageItem hook before vanilla would break the
     * stack. At the last point of durability it replaces the tool in the
     * player's hand/inventory with the headless variant instead of letting it
     * disappear. Return 0 to suppress vanilla's break.
     */
    public static int handleDurabilityBreak(ItemStack stack, int amount, @Nullable LivingEntity entity, Item headless)
    {
        if (amount <= 0)
        {
            return amount;
        }
        final int remaining = stack.getMaxDamage() - stack.getDamageValue();
        if (amount < remaining)
        {
            return amount;
        }
        if (!(entity instanceof Player player) || player.level().isClientSide || player.hasInfiniteMaterials())
        {
            return amount;
        }
        if (!replaceInPlayer(player, stack, new ItemStack(headless)))
        {
            return amount;
        }

        // Stop callers such as TFC's tree-felling loop from continuing to use
        // the old stack after the player's hand has been replaced.
        stack.setCount(0);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 0.8F, 1.0F);
        return 0;
    }

    private static boolean replaceInPlayer(Player player, ItemStack oldStack, ItemStack replacement)
    {
        for (InteractionHand hand : InteractionHand.values())
        {
            if (player.getItemInHand(hand) == oldStack)
            {
                player.setItemInHand(hand, replacement);
                return true;
            }
        }

        final Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
        {
            if (inventory.getItem(slot) == oldStack)
            {
                inventory.setItem(slot, replacement);
                return true;
            }
        }
        return false;
    }

    /** Adds a drop to the player's inventory, leaving only the overflow on the ground. */
    public static void giveOrDrop(Player player, ItemStack stack, Level level, BlockPos pos)
    {
        if (stack.isEmpty())
        {
            return;
        }
        final ItemStack remaining = stack.copy();
        player.getInventory().add(remaining);
        if (!remaining.isEmpty())
        {
            Block.popResource(level, pos, remaining);
        }
    }

    public static void appendHoverText(ItemStack stack, List<Component> tooltip)
    {
        final int fuel = getFuel(stack);
        final int max = getMaxFuel();
        tooltip.add(Component.translatable("tooltip.vaporeora.powered_tool.fuel", fuel, max)
            .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.vaporeora.powered_tool.mode", modeComponent(getMode(stack)))
            .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.powered_tool.toggle")
            .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.powered_tool.fuel_source")
            .withStyle(ChatFormatting.DARK_GRAY));
    }

    public static Component modeComponent(int mode)
    {
        return Component.translatable(switch (mode)
        {
            case MODE_SINGLE -> "tooltip.vaporeora.powered_tool.mode.single";
            case MODE_AREA -> "tooltip.vaporeora.powered_tool.mode.area";
            default -> "tooltip.vaporeora.powered_tool.mode.off";
        });
    }

    private PoweredToolHelper()
    {
    }
}
