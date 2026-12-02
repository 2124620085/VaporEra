package com.vaporeora.vaporeoramod.content.crucible;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class LargeCrucibleLidBlock extends Block
{
    static final int OWNER_CHECK_INTERVAL = 40;
    private static final VoxelShape PLATE = box(0, 12.7, 0, 16, 15, 16);

    public LargeCrucibleLidBlock(Properties properties) { super(properties); }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.Entity entity)
    {
        super.stepOn(level, pos, state, entity);
        LargeCrucibleBlockEntity.burnOnHotSurface(level, pos, entity);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return PLATE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        return hit.getDirection() == Direction.UP ? LargeCruciblePartBlock.useLid(level, pos, player) : InteractionResult.PASS;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        boolean unloaded = false;
        for (Direction facing : Direction.Plane.HORIZONTAL)
        {
            final BlockPos owner = pos.below(2).relative(facing);
            if (!level.hasChunkAt(owner)) { unloaded = true; continue; }
            final BlockState controller = level.getBlockState(owner);
            if (controller.is(ModBlocks.LARGE_CRUCIBLE.get()) && controller.getValue(LargeCrucibleBlock.FACING) == facing
                && controller.getValue(LargeCrucibleBlock.FORMED) && controller.getValue(LargeCrucibleBlock.LID_CLOSED))
            {
                level.scheduleTick(pos, this, OWNER_CHECK_INTERVAL);
                return;
            }
        }
        if (unloaded) level.scheduleTick(pos, this, OWNER_CHECK_INTERVAL);
        else level.removeBlock(pos, false);
    }
}
