package com.vaporeora.vaporeoramod.content.breath;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Hand-cranked fan. Right-click with an empty hand to start a short burst of
 * fresh air. It is a portable emergency/camp device, not a replacement for a
 * real ventilation network.
 */
public class HandFanBlock extends BaseEntityBlock
{
    public static final MapCodec<HandFanBlock> CODEC = simpleCodec(HandFanBlock::new);
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final BooleanProperty HAS_CYLINDER = BooleanProperty.create("has_cylinder");

    private static final VoxelShape SHAPE = Shapes.or(
        Block.box(2, 0, 2, 14, 3, 14),
        Block.box(5, 3, 5, 11, 10, 11),
        Block.box(3, 10, 3, 13, 12, 13),
        Block.box(12, 3, 6, 15, 5, 10)
    );

    public HandFanBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(ACTIVE, false)
            .setValue(HAS_CYLINDER, false));
    }

    @Override
    public MapCodec<HandFanBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(ACTIVE, HAS_CYLINDER);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new HandFanBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide)
        {
            return null;
        }
        return (tickLevel, pos, tickState, blockEntity) ->
        {
            if (blockEntity instanceof HandFanBlockEntity fan)
            {
                fan.serverTick();
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
        Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (!(stack.getItem() instanceof GasCylinderItem))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide
            && player instanceof ServerPlayer serverPlayer
            && level.getBlockEntity(pos) instanceof HandFanBlockEntity fan)
        {
            fan.insertCylinder(stack);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (!level.isClientSide
            && player instanceof ServerPlayer serverPlayer
            && level.getBlockEntity(pos) instanceof HandFanBlockEntity fan)
        {
            if (fan.hasCylinder() && player.isShiftKeyDown())
            {
                final ItemStack removed = fan.removeCylinder();
                if (!removed.isEmpty())
                {
                    if (!player.getInventory().add(removed))
                    {
                        player.drop(removed, false);
                    }
                }
            }
            else if (fan.hasCylinder())
            {
                fan.startPump(serverPlayer);
            }
            else
            {
                fan.activateOrStatus(serverPlayer);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (!level.isClientSide
            && level.getBlockEntity(pos) instanceof HandFanBlockEntity fan
            && fan.hasCylinder())
        {
            // The cylinder is contained, not part of the block; return it to
            // the player instead of leaving it inside the broken fan.
            final ItemStack cylinder = fan.removeCylinder();
            if (!cylinder.isEmpty() && !player.getInventory().add(cylinder))
            {
                player.drop(cylinder, false);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(ACTIVE) || random.nextInt(3) != 0)
        {
            return;
        }
        final double x = pos.getX() + 0.5;
        final double y = pos.getY() + 0.75;
        final double z = pos.getZ() + 0.5;
        level.addParticle(ParticleTypes.CLOUD,
            x + (random.nextDouble() - 0.5) * 0.5,
            y + random.nextDouble() * 0.2,
            z + (random.nextDouble() - 0.5) * 0.5,
            0.0, 0.02 + random.nextDouble() * 0.02, 0.0);
    }
}
