package com.vaporeora.vaporeoramod.content.agriculture.icecellar;

import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ice cellar dryer. Burns coal or charcoal to pull moisture out of the cellar.
 * It only runs when the adjacent controller asks for drying, and the effect is
 * weaker when the cellar temperature is only slightly above the target.
 */
public class IceCellarDryerBlockEntity extends BlockEntity
{
    private static final int MAX_FUEL = 64;

    private ItemStack fuel = ItemStack.EMPTY;
    private int burnTicks;
    private long lastDryTick = Long.MIN_VALUE;

    public IceCellarDryerBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.ICE_CELLAR_DRYER.get(), pos, state);
    }

    public static boolean isFuel(ItemStack stack)
    {
        return !stack.isEmpty() && (stack.is(Items.COAL) || stack.is(Items.CHARCOAL) || stack.is(ItemTags.COALS));
    }

    /**
     * @return humidity percentage points removed this second.
     */
    public float dryCellar(float currentHumidity, float targetHumidity)
    {
        if (level == null || currentHumidity <= targetHumidity)
        {
            return 0.0f;
        }

        if (burnTicks < 20)
        {
            if (!consumeFuel())
            {
                return 0.0f;
            }
            burnTicks += Config.ICE_CELLAR_DRYER_BURN_TICKS_PER_FUEL.get();
        }

        burnTicks -= 20;
        final float scale = Mth.clamp((currentHumidity - targetHumidity) / 10.0f, 0.1f, 1.0f);
        final float dried = (float) (double) Config.ICE_CELLAR_DRYER_HUMIDITY_PER_SECOND.get() * scale;
        lastDryTick = level.getGameTime();
        setChanged();
        return Math.max(0.0f, dried);
    }

    public boolean insertFuel(ItemStack stack)
    {
        if (!isFuel(stack))
        {
            return false;
        }
        if (fuel.isEmpty())
        {
            fuel = stack.copyWithCount(1);
            setChanged();
            return true;
        }
        if (ItemStack.isSameItemSameComponents(fuel, stack) && fuel.getCount() < MAX_FUEL)
        {
            fuel.grow(1);
            setChanged();
            return true;
        }
        return false;
    }

    public ItemStack extractFuel()
    {
        if (fuel.isEmpty())
        {
            return ItemStack.EMPTY;
        }
        final ItemStack result = fuel.split(1);
        setChanged();
        return result;
    }

    private boolean consumeFuel()
    {
        if (fuel.isEmpty())
        {
            return false;
        }
        fuel.shrink(1);
        setChanged();
        return true;
    }

    public boolean isActive()
    {
        return level != null && lastDryTick != Long.MIN_VALUE && level.getGameTime() - lastDryTick <= 40;
    }

    public int getFuelCount()
    {
        return fuel.getCount();
    }

    public int getBurnSeconds()
    {
        return Math.max(0, burnTicks / 20);
    }

    @Nullable
    private IceCellarControllerBlockEntity controller()
    {
        if (level == null)
        {
            return null;
        }
        for (Direction direction : Direction.values())
        {
            final BlockEntity blockEntity = level.getBlockEntity(worldPosition.relative(direction));
            if (blockEntity instanceof IceCellarControllerBlockEntity controller && controller.isValid())
            {
                return controller;
            }
        }
        return null;
    }

    public Component statusComponent()
    {
        final boolean connected = controller() != null;
        return Component.translatable(
            "message.vaporeora.ice_cellar.dryer.status",
            connected ? Component.translatable("message.vaporeora.ice_cellar.connected")
                : Component.translatable("message.vaporeora.ice_cellar.not_connected"),
            getFuelCount(),
            getBurnSeconds(),
            isActive() ? Component.translatable("message.vaporeora.ice_cellar.running")
                : Component.translatable("message.vaporeora.ice_cellar.idle")
        ).withStyle(connected ? ChatFormatting.AQUA : ChatFormatting.GRAY);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.put("Fuel", fuel.saveOptional(registries));
        tag.putInt("BurnTicks", burnTicks);
        tag.putLong("LastDryTick", lastDryTick);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        fuel = ItemStack.parseOptional(registries, tag.getCompound("Fuel"));
        burnTicks = Math.max(0, tag.getInt("BurnTicks"));
        lastDryTick = tag.contains("LastDryTick") ? tag.getLong("LastDryTick") : Long.MIN_VALUE;
    }
}
