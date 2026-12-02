package com.vaporeora.vaporeoramod.content.smoke;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.recipe.DustKind;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Large-capacity dust storage placed next to a settling chamber.
 *
 * The can pulls dust out of adjacent chambers once per second, so a furnace can
 * run for a long time without the chamber filling and halving its speed. It
 * holds the same mixed NBT buffer as the chamber and exports one NBT dust batch.
 *
 * Storing a lot of dust is not free: the fuller the can, the lower the nearby
 * player's maximum breath and the slower breath recovery becomes.
 */
public class AshCanBlockEntity extends BlockEntity
{
    private static final int TRANSFER_INTERVAL = 20;

    private int arsenic;
    private int zinc;
    private int iron;

    public AshCanBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.ASH_CAN.get(), pos, state);
    }

    public int getCapacity()
    {
        return Math.max(1, Config.ASH_CAN_CAPACITY.get());
    }

    public int getTotalDust()
    {
        return arsenic + zinc + iron;
    }

    public float getFillFraction()
    {
        return Mth.clamp(getTotalDust() / (float) getCapacity(), 0.0F, 1.0F);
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
            return Component.translatable("message.vaporeora.ash_can.empty");
        }
        final int penaltyPercent = Math.round(
            getFillFraction() * Config.ASH_CAN_MAX_BREATH_PENALTY.get().floatValue() * 100.0F);
        return Component.translatable("message.vaporeora.ash_can.status",
            getTotalDust(), getCapacity(), arsenic, zinc, iron, penaltyPercent);
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        if (level.getGameTime() % TRANSFER_INTERVAL != 0 || isFull())
        {
            return;
        }

        int budget = Math.max(0, Config.ASH_CAN_TRANSFER_PER_SECOND.get());
        for (Direction direction : Direction.values())
        {
            if (budget <= 0)
            {
                break;
            }
            if (level.getBlockEntity(worldPosition.relative(direction)) instanceof SmokeDustChamberBlockEntity chamber)
            {
                budget -= transferFrom(chamber, budget);
            }
        }
    }

    /**
     * Moves up to {@code budget} units out of the chamber while preserving the
     * mixture proportions as closely as integer division allows.
     */
    private int transferFrom(SmokeDustChamberBlockEntity chamber, int budget)
    {
        final int total = chamber.getTotalDust();
        final int space = Math.max(0, getCapacity() - getTotalDust());
        final int toMove = Math.min(Math.min(budget, total), space);
        if (toMove <= 0)
        {
            return 0;
        }

        int moved = 0;
        for (DustKind kind : DustKind.STORED)
        {
            if (moved >= toMove)
            {
                break;
            }
            final int share = (int) Math.min(toMove - moved, (long) chamber.getDust(kind) * toMove / total);
            if (share > 0)
            {
                final int taken = chamber.takeDust(kind, share);
                receiveDust(kind, taken);
                moved += taken;
            }
        }

        // Integer division can leave a couple of units behind; move those too.
        for (DustKind kind : DustKind.STORED)
        {
            if (moved >= toMove)
            {
                break;
            }
            final int taken = chamber.takeDust(kind, toMove - moved);
            receiveDust(kind, taken);
            moved += taken;
        }
        return moved;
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
