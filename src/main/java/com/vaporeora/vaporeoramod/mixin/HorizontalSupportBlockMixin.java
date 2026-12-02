package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.minesupport.TieredSupportBeamBlock;
import com.vaporeora.vaporeoramod.content.minesupport.TieredSupportBeamBlockEntity;
import com.vaporeora.vaporeoramod.content.minesupport.VanillaWoodSupportBeamBlockEntity;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.dries007.tfc.common.blocks.wood.HorizontalSupportBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Attaches a block entity to every TFC horizontal support beam.
 *
 * <p>TFC's original wood beams become the "wood" tier; our own tiered beams keep
 * using the existing {@link TieredSupportBeamBlockEntity}. This Mixin only adds
 * the two EntityBlock entry points; the project's other Mixin is
 * {@code DrinkableMixin} for the oxygen eating/drinking rules.</p>
 */
@Mixin(HorizontalSupportBlock.class)
public abstract class HorizontalSupportBlockMixin implements EntityBlock
{
    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        if ((Object) this instanceof TieredSupportBeamBlock)
        {
            return ModBlockEntities.SUPPORT_BEAM.get().create(pos, state);
        }
        return ModBlockEntities.VANILLA_WOOD_SUPPORT_BEAM.get().create(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide())
        {
            return null;
        }
        if ((Object) this instanceof TieredSupportBeamBlock)
        {
            return (tickLevel, pos, tickState, be) ->
            {
                if (be instanceof TieredSupportBeamBlockEntity entity)
                {
                    TieredSupportBeamBlockEntity.serverTick(tickLevel, pos, tickState, entity);
                }
            };
        }
        return (tickLevel, pos, tickState, be) ->
        {
            if (be instanceof VanillaWoodSupportBeamBlockEntity entity)
            {
                VanillaWoodSupportBeamBlockEntity.serverTick(tickLevel, pos, tickState, entity);
            }
        };
    }
}
