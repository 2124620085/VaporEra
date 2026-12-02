package com.vaporeora.vaporeoramod.content.agriculture.fertigation;

import java.util.Locale;
import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import net.dries007.tfc.client.particle.FluidParticleOption;
import net.dries007.tfc.client.particle.TFCParticles;

/**
 * A combined copper pipe segment and drip emitter. The block itself is part
 * of the fertilizer pipe network, so it connects sideways/vertically to
 * adjacent pipes and takes only one block of space. The nozzle hangs inside
 * the same block and fertilizes farmland below it.
 */
public class DripEmitterBlock extends BaseEntityBlock
{
    public static final MapCodec<DripEmitterBlock> CODEC = simpleCodec(DripEmitterBlock::new);
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    /** DRIP = downward 1x1, SPRAY = downward wide area, SIDE = adjacent crop rows. */
    public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);
    /** Which liquid fertilizer is currently in the network; drives particle color. */
    public static final EnumProperty<LiquidFertilizerKind> LIQUID =
        EnumProperty.create("liquid", LiquidFertilizerKind.class);

    public enum Mode implements StringRepresentable
    {
        DRIP,
        SPRAY,
        SIDE;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }

        public String translationKey()
        {
            return "message.vaporeora.drip_emitter.mode." + getSerializedName();
        }

        public Mode next()
        {
            return switch (this)
            {
                case DRIP -> SPRAY;
                case SPRAY -> SIDE;
                case SIDE -> DRIP;
            };
        }
    }

    private static final Direction[] HORIZONTAL = {
        Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    /** Pipe core plus a nozzle that hangs down to the bottom of the block. */
    private static final VoxelShape BASE_SHAPE = Shapes.or(
        Block.box(6, 6, 6, 10, 10, 10),   // pipe core, same as FertilizerPipeBlock
        Block.box(5, 3, 5, 11, 6, 11),    // nozzle collar
        Block.box(6, 0, 6, 10, 3, 10));   // nozzle tip
    private static final VoxelShape[] SHAPES = FertilizerConnections.buildShapes(BASE_SHAPE);
    // Like the pipe, use the full block as the selection box so right-clicking
    // anywhere near the emitter reliably targets it. Collision stays thin.
    private static final VoxelShape SELECTION_SHAPE = Block.box(0, 0, 0, 16, 16, 16);

    public DripEmitterBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(ACTIVE, false)
            .setValue(MODE, Mode.DRIP)
            .setValue(LIQUID, LiquidFertilizerKind.COMPOST)
            .setValue(FertilizerConnections.DOWN, false)
            .setValue(FertilizerConnections.UP, false)
            .setValue(FertilizerConnections.NORTH, false)
            .setValue(FertilizerConnections.SOUTH, false)
            .setValue(FertilizerConnections.WEST, false)
            .setValue(FertilizerConnections.EAST, false));
    }

    @Override
    public MapCodec<? extends DripEmitterBlock> codec()
    {
        return CODEC;
    }

    /**
     * The smart emitter subclass overrides this. The shared block entity uses
     * it to switch from the normal single-kind rule to per-farmland nutrient
     * selection.
     */
    public boolean isSmart()
    {
        return false;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(ACTIVE, MODE, LIQUID,
            FertilizerConnections.DOWN, FertilizerConnections.UP,
            FertilizerConnections.NORTH, FertilizerConnections.SOUTH,
            FertilizerConnections.WEST, FertilizerConnections.EAST);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return FertilizerConnections.withConnections(defaultBlockState(),
            context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighbourPos)
    {
        return FertilizerConnections.update(state, direction, neighbourState);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SELECTION_SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES[FertilizerConnections.mask(state)];
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new DripEmitterBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide
            ? null
            : createTickerHelper(type, ModBlockEntities.DRIP_EMITTER.get(), (lvl, pos, st, be) -> be.serverTick());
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
                final String statusKey = status == DripEmitterStatus.WORKING && mode != Mode.DRIP
                    ? "message.vaporeora.drip_emitter.working." + mode.getSerializedName()
                    : status.translationKey();
                player.displayClientMessage(Component.translatable(
                    "message.vaporeora.drip_emitter.mode_and_status",
                    Component.translatable(mode.translationKey()),
                    Component.translatable(statusKey)), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(ACTIVE))
        {
            return;
        }

        final Mode mode = state.getValue(MODE);
        // Use the liquid stored on the block state so each fertilizer type
        // gets its own client tint (green / brown / yellow / purple).
        final FluidParticleOption droplet = new FluidParticleOption(
            TFCParticles.FLUID_FALL.get(), state.getValue(LIQUID).particleFluid());
        // The nozzle tip sits at the bottom of the block, so droplets start
        // just above y=0 of this block instead of at pipe height.
        final double nozzleY = pos.getY() + 0.15;

        if (mode == Mode.SPRAY)
        {
            // Spray mode should visibly cover the whole configured area, not
            // just one stream from the nozzle. Spawn droplets at random
            // positions across the radius and let them drift/fall from there.
            final int radius = Math.max(0, Config.SPRAY_EMITTER_RADIUS.get());
            final int count = Math.max(1, Config.SPRAY_PARTICLES_PER_TICK.get());
            for (int i = 0; i < count; i++)
            {
                final double offsetX = Mth.nextDouble(random, -radius, radius);
                final double offsetZ = Mth.nextDouble(random, -radius, radius);
                level.addParticle(droplet,
                    pos.getX() + 0.5 + offsetX,
                    nozzleY,
                    pos.getZ() + 0.5 + offsetZ,
                    offsetX * 0.08,
                    -0.15,
                    offsetZ * 0.08);
            }
            // One extra droplet from the nozzle keeps the spray anchored to
            // the emitter instead of looking like isolated rain.
            level.addParticle(droplet,
                pos.getX() + 0.5 + Mth.nextDouble(random, -0.1, 0.1),
                nozzleY,
                pos.getZ() + 0.5 + Mth.nextDouble(random, -0.1, 0.1),
                Mth.nextDouble(random, -0.35, 0.35),
                -0.18,
                Mth.nextDouble(random, -0.35, 0.35));
            if (random.nextFloat() < 0.15f)
            {
                level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, SoundSource.BLOCKS,
                    0.3f + random.nextFloat() * 0.2f, 1f, false);
            }
        }
        else if (mode == Mode.SIDE)
        {
            // Side mode waters the crop rows next to the emitter. Pick one
            // horizontal side per droplet so the drips visibly land on the
            // neighbouring farmland instead of straight down.
            if (random.nextFloat() < 0.7f)
            {
                final Direction side = HORIZONTAL[random.nextInt(HORIZONTAL.length)];
                final double sideX = side.getStepX();
                final double sideZ = side.getStepZ();
                level.addParticle(droplet,
                    pos.getX() + 0.5 + sideX * 0.55 + Mth.nextDouble(random, -0.1, 0.1),
                    pos.getY() + 0.4,
                    pos.getZ() + 0.5 + sideZ * 0.55 + Mth.nextDouble(random, -0.1, 0.1),
                    sideX * 0.08,
                    -0.2,
                    sideZ * 0.08);
            }
            if (random.nextFloat() < 0.08f)
            {
                level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, SoundSource.BLOCKS,
                    0.3f + random.nextFloat() * 0.2f, 1f, false);
            }
        }
        else
        {
            if (random.nextFloat() < 0.7f)
            {
                level.addParticle(droplet,
                    pos.getX() + 0.5 + Mth.nextDouble(random, -0.15, 0.15),
                    nozzleY,
                    pos.getZ() + 0.5 + Mth.nextDouble(random, -0.15, 0.15),
                    0, -0.05, 0);
            }
            if (random.nextFloat() < 0.05f)
            {
                level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, SoundSource.BLOCKS,
                    0.35f + random.nextFloat() * 0.2f, 1f, false);
            }
        }
    }
}
