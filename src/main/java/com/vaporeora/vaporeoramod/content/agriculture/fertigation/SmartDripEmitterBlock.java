package com.vaporeora.vaporeoramod.content.agriculture.fertigation;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Smart version of the drip emitter. It shares the copper pipe/nozzle model,
 * shapes and connection logic with the normal emitter, but its block entity
 * is allowed to see several fertilizer tanks and chooses a source per farmland
 * and per pulse.
 *
 * <p>The block entity type is shared; {@link DripEmitterBlock#isSmart()} tells
 * the shared block entity which dosing rule to use.</p>
 */
public class SmartDripEmitterBlock extends DripEmitterBlock
{
    public static final MapCodec<SmartDripEmitterBlock> CODEC =
        simpleCodec(SmartDripEmitterBlock::new);

    public SmartDripEmitterBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public MapCodec<SmartDripEmitterBlock> codec()
    {
        return CODEC;
    }

    @Override
    public boolean isSmart()
    {
        return true;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!level.isClientSide)
        {
            if (player.isShiftKeyDown())
            {
                final Mode mode = state.getValue(MODE).next();
                level.setBlock(pos, state.setValue(MODE, mode), Block.UPDATE_CLIENTS);
                player.displayClientMessage(Component.translatable(mode.translationKey()), true);
            }
            else if (level.getBlockEntity(pos) instanceof DripEmitterBlockEntity emitter)
            {
                final Mode mode = state.getValue(MODE);
                final DripEmitterStatus status = emitter.getStatus();
                final String statusKey = status == DripEmitterStatus.WORKING
                    ? "message.vaporeora.smart_drip_emitter.working"
                    : status.translationKey();
                player.displayClientMessage(Component.translatable(
                    "message.vaporeora.smart_drip_emitter.mode_and_status",
                    Component.translatable(mode.translationKey()),
                    Component.translatable(statusKey)), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
