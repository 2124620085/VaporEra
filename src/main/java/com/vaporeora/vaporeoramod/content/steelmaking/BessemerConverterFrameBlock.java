package com.vaporeora.vaporeoramod.content.steelmaking;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Steel frame block for the converter. It has no block entity; the controller
 * scans the ring of these blocks.
 *
 * <p>When the frame is complete the controller sets {@link #FORMED}; the block
 * model is then hidden and the controller's BER draws the whole cage and the
 * vessel. The collision shape stays a full cube, which is fine for a sealed
 * industrial machine.</p>
 */
public class BessemerConverterFrameBlock extends Block
{
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public BessemerConverterFrameBlock(BlockBehaviour.Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FORMED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return state.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos)
    {
        return 0;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos)
    {
        return true;
    }
}
