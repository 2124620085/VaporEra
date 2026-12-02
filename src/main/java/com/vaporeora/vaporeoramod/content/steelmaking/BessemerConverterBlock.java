package com.vaporeora.vaporeoramod.content.steelmaking;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.Config;
import net.dries007.tfc.client.particle.TFCParticles;
import net.dries007.tfc.common.blocks.devices.IBellowsConsumer;
import net.minecraft.core.particles.DustParticleOptions;
import org.joml.Vector3f;
import net.dries007.tfc.util.Helpers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Bessemer converter controller. The player builds a 3x3x3 steel frame around
 * this block; the block entity scans it, pulls molten cast iron from an
 * adjacent TFC crucible, blows air from an adjacent hot blast stove and taps
 * wrought iron / steel / cast iron back into a crucible.
 */
public class BessemerConverterBlock extends BaseEntityBlock implements IBellowsConsumer
{
    public static final MapCodec<BessemerConverterBlock> CODEC = simpleCodec(BessemerConverterBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** True while the 3x3x3 frame is complete and the BER draws the machine. */
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public BessemerConverterBlock(BlockBehaviour.Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(LIT, false)
            .setValue(FORMED, false));
    }

    @Override
    public MapCodec<BessemerConverterBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, LIT, FORMED);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState()
            .setValue(FACING, context.getHorizontalDirection().getOpposite())
            .setValue(LIT, false)
            .setValue(FORMED, false);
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
        // Once formed, the frame and controller are drawn as one BER model.
        return state.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos)
    {
        // The cage is visually open; do not cast a solid skylight shadow on the
        // ground or darken the vessel inside it.
        return 0;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos)
    {
        return true;
    }

    @Override
    public void intakeAir(Level level, BlockPos pos, BlockState state, int amount)
    {
        if (level.getBlockEntity(pos) instanceof BessemerConverterBlockEntity converter)
        {
            converter.intakeAir(amount);
        }
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new BessemerConverterBlockEntity(pos, state);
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
            if (blockEntity instanceof BessemerConverterBlockEntity converter)
            {
                converter.serverTick();
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BessemerConverterBlockEntity converter)
        {
            player.openMenu(converter);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BessemerConverterBlockEntity converter)
        {
            player.openMenu(converter);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(LIT))
        {
            showPortParticles(level, pos, state, random);
            return;
        }

        final Direction back = state.getValue(FACING).getOpposite();
        // The vessel mouth is one block behind the controller centre (the
        // vessel occupies the middle depth of the 3x3x3 cage), not 1.5 blocks.
        final double x = pos.getX() + 0.5 + back.getStepX();
        final double y = pos.getY() + 2.94;
        final double z = pos.getZ() + 0.5 + back.getStepZ();

        if (random.nextInt(3) == 0)
        {
            for (int i = 0; i < 1 + random.nextInt(2); i++)
            {
                level.addAlwaysVisibleParticle(
                    ParticleTypes.FLAME,
                    x + Helpers.triangle(random) * 0.25,
                    y + random.nextDouble() * 0.2,
                    z + Helpers.triangle(random) * 0.25,
                    0.0, 0.05, 0.0
                );
            }
        }

        if (random.nextInt(6) == 0)
        {
            level.addAlwaysVisibleParticle(
                TFCParticles.SMOKES.get(2).get(),
                x + Helpers.triangle(random) * 0.3,
                y + 0.4,
                z + Helpers.triangle(random) * 0.3,
                0.0, 0.06, 0.0
            );
        }
    }

    private static void showPortParticles(Level level, BlockPos pos, BlockState state, RandomSource random)
    {
        if (!Config.BESSEMER_CONVERTER_SHOW_PORT_PARTICLES.get() || random.nextInt(20) != 0)
        {
            return;
        }

        final Direction facing = state.getValue(FACING);
        final Direction left = facing.getClockWise();
        final Direction right = facing.getCounterClockWise();
        final Direction back = facing.getOpposite();

        final double inputX = pos.getX() + 0.5 + left.getStepX() * 2 + back.getStepX();
        final double inputZ = pos.getZ() + 0.5 + left.getStepZ() * 2 + back.getStepZ();
        final double outputX = pos.getX() + 0.5 + right.getStepX() * 2 + back.getStepX();
        final double outputZ = pos.getZ() + 0.5 + right.getStepZ() * 2 + back.getStepZ();
        final double y = pos.getY() + 1.5;

        level.addParticle(new DustParticleOptions(new Vector3f(0.30f, 0.80f, 1.00f), 0.8f),
            inputX, y, inputZ, 0.0, 0.0, 0.0);
        level.addParticle(new DustParticleOptions(new Vector3f(1.00f, 0.60f, 0.20f), 0.8f),
            outputX, y, outputZ, 0.0, 0.0, 0.0);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston)
    {
        if (!level.isClientSide && state.getBlock() != newState.getBlock()
            && level.getBlockEntity(pos) instanceof BessemerConverterBlockEntity converter)
        {
            converter.onControllerRemoved(state.getValue(FACING));
            converter.dropContents();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
