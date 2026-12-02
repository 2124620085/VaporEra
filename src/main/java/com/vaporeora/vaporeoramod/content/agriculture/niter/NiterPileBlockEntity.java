package com.vaporeora.vaporeoramod.content.agriculture.niter;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Temporary niter pile made from niter mix. Each right-click adds one of eight
 * layers; once full it settles for a few seconds and turns into a niter field.
 */
public class NiterPileBlockEntity extends BlockEntity
{
    public static final int MAX_LAYERS = 8;

    private int layers = 1;
    private int settleTicks;

    public NiterPileBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.NITER_PILE.get(), pos, state);
    }

    public int getLayers()
    {
        return layers;
    }

    public boolean isFull()
    {
        return layers >= MAX_LAYERS;
    }

    public boolean isSettling()
    {
        return settleTicks > 0;
    }

    /**
     * @return true if a layer was added; false when the pile is already full.
     */
    public boolean addLayer()
    {
        if (isFull())
        {
            return false;
        }
        layers++;
        if (layers >= MAX_LAYERS)
        {
            settleTicks = Math.max(20, Config.NITER_PILE_SETTLE_TICKS.get());
        }
        if (level != null)
        {
            final BlockState state = getBlockState();
            if (state.hasProperty(NiterPileBlock.STAGE))
            {
                level.setBlockAndUpdate(worldPosition, state.setValue(NiterPileBlock.STAGE, layers));
            }
            level.playSound(null, worldPosition, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 1f, 1f);
        }
        setChanged();
        return true;
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide || settleTicks <= 0)
        {
            return;
        }
        settleTicks--;
        if (settleTicks <= 0)
        {
            finishSettling();
            return;
        }
        if (settleTicks % 20 == 0)
        {
            setChanged();
        }
    }

    private void finishSettling()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (!(state.getBlock() instanceof NiterPileBlock))
        {
            return;
        }
        level.setBlockAndUpdate(worldPosition, ModBlocks.NITER_FIELD.get().defaultBlockState());
        level.playSound(null, worldPosition, SoundEvents.COMPOSTER_READY, SoundSource.BLOCKS, 1f, 1f);
    }

    public Component getStatus()
    {
        if (settleTicks > 0)
        {
            return Component.translatable("message.vaporeora.niter_pile.settling",
                Math.max(1, (settleTicks + 19) / 20));
        }
        return Component.translatable("message.vaporeora.niter_pile.layers", layers, MAX_LAYERS);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        if (tag.contains("Layers"))
        {
            layers = Math.max(1, Math.min(MAX_LAYERS, tag.getInt("Layers")));
        }
        else
        {
            // Compatibility with old piles: use their visual stage as a layer
            // count. The old hay/ash/nitrogen contents are intentionally dropped.
            final BlockState state = getBlockState();
            layers = state.hasProperty(NiterPileBlock.STAGE)
                ? Math.max(1, Math.min(MAX_LAYERS, state.getValue(NiterPileBlock.STAGE)))
                : 1;
        }
        settleTicks = Math.max(0, tag.getInt("SettleTicks"));
        if (layers >= MAX_LAYERS && settleTicks <= 0)
        {
            settleTicks = Math.max(20, Config.NITER_PILE_SETTLE_TICKS.get());
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.putInt("Layers", layers);
        tag.putInt("SettleTicks", settleTicks);
    }
}
