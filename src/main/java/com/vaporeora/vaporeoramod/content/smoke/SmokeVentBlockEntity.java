package com.vaporeora.vaporeoramod.content.smoke;

import java.util.ArrayDeque;
import java.util.List;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.toxic.ToxinExposureManager;
import com.vaporeora.vaporeoramod.recipe.RoastingHazard;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Endpoint of the exhaust network. The vent stores gas as a small queue of
 * puffs and releases them into a toxic cloud at its own height, which is why a
 * tall chimney keeps the ground-level workshop safe.
 */
public class SmokeVentBlockEntity extends BlockEntity
{
    private static final int RELEASE_INTERVAL = 20;

    private static final class GasPuff
    {
        private final RoastingHazard hazard;
        private int amount;

        private GasPuff(RoastingHazard hazard, int amount)
        {
            this.hazard = hazard;
            this.amount = amount;
        }
    }

    private final ArrayDeque<GasPuff> gas = new ArrayDeque<>();
    private int totalGas;

    public SmokeVentBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.SMOKE_VENT.get(), pos, state);
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }

        if (totalGas > 0 && level.getGameTime() % RELEASE_INTERVAL == 0)
        {
            release();
        }
        updateActiveState();
    }

    /**
     * Accepts gas from a furnace. Future treatment blocks can sit next to the
     * vent and implement {@link ToxicGasSink}; they get the gas first, and only
     * the remainder reaches the cloud.
     */
    public boolean inject(RoastingHazard hazard, int amount)
    {
        if (level == null || hazard == RoastingHazard.NONE || amount <= 0)
        {
            return false;
        }

        for (Direction direction : Direction.values())
        {
            final BlockEntity neighbour = level.getBlockEntity(worldPosition.relative(direction));
            if (!(neighbour instanceof ToxicGasSink sink))
            {
                continue;
            }

            final int simulated = sink.insertToxicGas(hazard, amount, true);
            if (simulated <= 0)
            {
                continue;
            }

            final int accepted = Math.max(0, Math.min(amount, sink.insertToxicGas(hazard, amount, false)));
            amount -= accepted;
            if (amount <= 0)
            {
                setChanged();
                return true;
            }
        }

        final int space = Math.max(0, Config.SMOKE_VENT_BUFFER.get() - totalGas);
        if (space <= 0)
        {
            // The chimney is open: extra gas simply escapes into the sky.
            return true;
        }

        final int stored = Math.min(space, amount);
        final GasPuff last = gas.peekLast();
        if (last != null && last.hazard == hazard)
        {
            last.amount += stored;
        }
        else
        {
            gas.addLast(new GasPuff(hazard, stored));
        }
        totalGas += stored;
        setChanged();
        return true;
    }

    private void release()
    {
        final GasPuff head = gas.peekFirst();
        if (head == null)
        {
            return;
        }

        applyCloudExposure(head.hazard);

        int remaining = Math.max(0, Config.SMOKE_VENT_RELEASE_PER_SECOND.get());
        while (remaining > 0 && !gas.isEmpty())
        {
            final GasPuff puff = gas.peekFirst();
            final int used = Math.min(remaining, puff.amount);
            puff.amount -= used;
            totalGas -= used;
            remaining -= used;
            if (puff.amount <= 0)
            {
                gas.pollFirst();
            }
        }
        totalGas = Math.max(0, totalGas);
        setChanged();
    }

    private void applyCloudExposure(RoastingHazard hazard)
    {
        if (level == null)
        {
            return;
        }

        final AABB area = new AABB(worldPosition).inflate(Config.SMOKE_VENT_HAZARD_RADIUS.get());
        final List<Player> players = level.getEntitiesOfClass(Player.class, area);
        for (Player player : players)
        {
            if (!(player instanceof ServerPlayer serverPlayer)
                || player.isSpectator()
                || (player.isCreative() && !Config.ROASTING_FURNACE_HAZARD_AFFECTS_CREATIVE.get()))
            {
                continue;
            }
            ToxinExposureManager.expose(serverPlayer, hazard);
        }
    }

    private void updateActiveState()
    {
        if (level == null)
        {
            return;
        }

        final BlockState state = getBlockState();
        final boolean active = totalGas > 0;
        if (state.hasProperty(SmokeVentBlock.ACTIVE) && state.getValue(SmokeVentBlock.ACTIVE) != active)
        {
            level.setBlock(worldPosition, state.setValue(SmokeVentBlock.ACTIVE, active), Block.UPDATE_ALL);
        }
    }

    public Component getStatus()
    {
        if (totalGas <= 0)
        {
            return Component.translatable("message.vaporeora.smoke_vent.idle");
        }

        final GasPuff head = gas.peekFirst();
        final RoastingHazard hazard = head != null ? head.hazard : RoastingHazard.NONE;
        return Component.translatable("message.vaporeora.smoke_vent.status",
            Component.translatable("toxin.vaporeora." + hazard.getSerializedName()),
            totalGas, Config.SMOKE_VENT_BUFFER.get());
    }

    public int getTotalGas()
    {
        return totalGas;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        final ListTag list = new ListTag();
        for (GasPuff puff : gas)
        {
            final CompoundTag entry = new CompoundTag();
            entry.putString("Hazard", puff.hazard.getSerializedName());
            entry.putInt("Amount", puff.amount);
            list.add(entry);
        }
        tag.put("Gas", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        gas.clear();
        totalGas = 0;

        if (!tag.contains("Gas", Tag.TAG_LIST))
        {
            return;
        }

        final ListTag list = tag.getList("Gas", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++)
        {
            final CompoundTag entry = list.getCompound(i);
            final RoastingHazard hazard = RoastingHazard.fromName(entry.getString("Hazard"));
            final int amount = Math.max(0, entry.getInt("Amount"));
            if (hazard == RoastingHazard.NONE || amount <= 0)
            {
                continue;
            }
            gas.addLast(new GasPuff(hazard, amount));
            totalGas += amount;
        }
    }
}
