package com.vaporeora.vaporeoramod.content.charcoal;

import javax.annotation.Nullable;
import com.mojang.serialization.MapCodec;

import com.vaporeora.vaporeoramod.content.IgnitionEvents;
import net.dries007.tfc.client.particle.TFCParticles;
import net.dries007.tfc.util.Helpers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Controller block for the 3x3x2 charcoal kiln.
 *
 * The front face is the core; the structure extends behind it. Right-click
 * with an igniter to light it, right-click with anything else (or an empty
 * hand) to open the GUI. Structure checking and all burn logic live in the
 * block entity.
 */
public class CharcoalKilnBlock extends BaseEntityBlock
{
    public static final MapCodec<CharcoalKilnBlock> CODEC = simpleCodec(CharcoalKilnBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /**
     * Visual wall material. Kept in sync with the 17 shell blocks by the block
     * entity, so the core never clashes with a fire-brick shell.
     */
    public static final EnumProperty<CharcoalKilnStructure.Shell> SHELL =
        EnumProperty.create("shell", CharcoalKilnStructure.Shell.class);

    private static final VoxelShape SHAPE = Shapes.block();

    public CharcoalKilnBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(LIT, false)
            .setValue(SHELL, CharcoalKilnStructure.Shell.BRICKS));
    }

    @Override
    public MapCodec<CharcoalKilnBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, LIT, SHELL);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState()
            .setValue(FACING, context.getHorizontalDirection().getOpposite())
            .setValue(LIT, false);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation)
    {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror)
    {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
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
        return new CharcoalKilnBlockEntity(pos, state);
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
            if (blockEntity instanceof CharcoalKilnBlockEntity kiln)
            {
                kiln.serverTick();
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hitResult)
    {
        if (!(level.getBlockEntity(pos) instanceof CharcoalKilnBlockEntity kiln))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (stack.is(Items.FLINT_AND_STEEL))
        {
            if (!level.isClientSide && kiln.ignite(player))
            {
                if (!player.isCreative())
                {
                    stack.hurtAndBreak(1, player,
                        hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                }
                level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1f, 1f);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        // The TFC firestarter ignites by holding right-click. Let its item use
        // start; StartFireEvent will light the kiln when the hold completes.
        if (IgnitionEvents.isFirestarter(stack))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (!level.isClientSide)
        {
            player.openMenu(kiln);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        // Holding a firestarter must reach the item's own use (hold to ignite)
        // instead of opening the kiln GUI.
        if (IgnitionEvents.isHoldingFirestarter(player))
        {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CharcoalKilnBlockEntity kiln)
        {
            player.openMenu(kiln);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(LIT))
        {
            return;
        }

        final Direction facing = state.getValue(FACING);
        final BlockPos smokePos = CharcoalKilnStructure.smokePosition(pos, facing);

        if (random.nextInt(6) == 0)
        {
            final double x = smokePos.getX() + 0.5;
            final double y = smokePos.getY() + 0.02;
            final double z = smokePos.getZ() + 0.5;
            level.addAlwaysVisibleParticle(
                TFCParticles.SMOKES.get(3).get(),
                x + Helpers.triangle(random) * 0.35,
                y + random.nextDouble() * 0.6,
                z + Helpers.triangle(random) * 0.35,
                0.0, 0.07, 0.0
            );
        }

        if (random.nextInt(3) == 0)
        {
            final double x = pos.getX() + 0.5 + facing.getStepX() * 0.55;
            final double z = pos.getZ() + 0.5 + facing.getStepZ() * 0.55;
            level.addParticle(ParticleTypes.FLAME, x, pos.getY() + 0.35, z, 0.0, 0.01, 0.0);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston)
    {
        if (!level.isClientSide && state.getBlock() != newState.getBlock()
            && level.getBlockEntity(pos) instanceof CharcoalKilnBlockEntity kiln)
        {
            kiln.dropContents();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
