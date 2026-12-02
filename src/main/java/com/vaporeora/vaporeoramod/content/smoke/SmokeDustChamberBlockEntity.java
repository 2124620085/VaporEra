package com.vaporeora.vaporeoramod.content.smoke;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.recipe.DustKind;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * In-line dust settling chamber.
 *
 * The chamber stores one mixed dust buffer instead of separate type slots, so
 * several furnaces running different recipes can share it without blocking each
 * other. Emptying it produces a single NBT-tagged {@code flue_dust} item; the
 * future ash can / separator will split that batch into individual dusts.
 */
public class SmokeDustChamberBlockEntity extends BlockEntity
{
    private int arsenic;
    private int zinc;
    private int iron;

    public SmokeDustChamberBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.SMOKE_DUST_CHAMBER.get(), pos, state);
    }

    public int getCapacity()
    {
        return Math.max(1, Config.SMOKE_DUST_CHAMBER_CAPACITY.get());
    }

    public int getTotalDust()
    {
        return arsenic + zinc + iron;
    }

    public int getDust(DustKind kind)
    {
        return switch (kind)
        {
            case ARSENIC -> arsenic;
            case ZINC -> zinc;
            case IRON -> iron;
            default -> 0;
        };
    }

    public boolean isEmpty()
    {
        return getTotalDust() <= 0;
    }

    public boolean isFull()
    {
        return getTotalDust() >= getCapacity();
    }

    /**
     * Adds dust captured from the flue gas. Excess dust is not accepted, which
     * leaves it in the gas stream for the vent to release.
     */
    public int receiveDust(DustKind kind, int amount)
    {
        if (kind == null || kind.isNone() || amount <= 0)
        {
            return 0;
        }
        final int space = Math.max(0, getCapacity() - getTotalDust());
        final int accepted = Math.min(space, amount);
        if (accepted <= 0)
        {
            return 0;
        }

        switch (kind)
        {
            case ARSENIC -> arsenic += accepted;
            case ZINC -> zinc += accepted;
            case IRON -> iron += accepted;
            default -> {
                return 0;
            }
        }
        setChanged();
        return accepted;
    }

    /**
     * Removes up to {@code amount} of one dust kind. Used by an adjacent ash
     * can to pull dust out of the chamber automatically.
     */
    public int takeDust(DustKind kind, int amount)
    {
        if (kind == null || amount <= 0)
        {
            return 0;
        }
        final int removed = Math.min(amount, getDust(kind));
        if (removed <= 0)
        {
            return 0;
        }
        switch (kind)
        {
            case ARSENIC -> arsenic -= removed;
            case ZINC -> zinc -= removed;
            case IRON -> iron -= removed;
            default -> {
                return 0;
            }
        }
        setChanged();
        return removed;
    }

    /**
     * Empties the chamber into one NBT dust item. The caller is responsible for
     * putting the stack into an inventory or dropping it.
     */
    public ItemStack createDustStack()
    {
        if (isEmpty())
        {
            return ItemStack.EMPTY;
        }
        final ItemStack stack = FlueDustItem.create(arsenic, zinc, iron);
        arsenic = 0;
        zinc = 0;
        iron = 0;
        setChanged();
        return stack;
    }

    public Component getStatus()
    {
        if (isEmpty())
        {
            return Component.translatable("message.vaporeora.smoke_dust_chamber.empty");
        }
        return Component.translatable("message.vaporeora.smoke_dust_chamber.status",
            getTotalDust(), getCapacity(), arsenic, zinc, iron);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.putInt("DustArsenic", arsenic);
        tag.putInt("DustZinc", zinc);
        tag.putInt("DustIron", iron);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        arsenic = Math.max(0, tag.getInt("DustArsenic"));
        zinc = Math.max(0, tag.getInt("DustZinc"));
        iron = Math.max(0, tag.getInt("DustIron"));
    }
}
