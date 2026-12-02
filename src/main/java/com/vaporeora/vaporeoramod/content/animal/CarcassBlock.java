package com.vaporeora.vaporeoramod.content.animal;

import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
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
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.ArrayList;

/**
 * A placed animal carcass. Use a knife to cut it: each swing advances a short
 * progress bar, then one captured item pops out. When the carcass is empty the
 * block is removed. Breaking the block returns the carcass item with whatever
 * is left inside.
 *
 * <p>This follows Pyrotech's carcass block, with one important difference: the
 * contents are the final {@code LivingDropsEvent} list, so TFC loot, Firmalife
 * rennet, and this mod's own loot modifiers are all preserved automatically.</p>
 */
public class CarcassBlock extends BaseEntityBlock
{
    public static final MapCodec<CarcassBlock> CODEC = simpleCodec(CarcassBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ROTTEN = BooleanProperty.create("rotten");

    private static final VoxelShape SHAPE_Z = Shapes.box(3.0 / 16.0, 0.0, 0.0, 13.0 / 16.0, 6.0 / 16.0, 1.0);
    private static final VoxelShape SHAPE_X = Shapes.box(0.0, 0.0, 3.0 / 16.0, 1.0, 6.0 / 16.0, 13.0 / 16.0);

    public CarcassBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(ROTTEN, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, ROTTEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState()
            .setValue(FACING, context.getHorizontalDirection().getOpposite())
            .setValue(ROTTEN, CarcassItem.isRotten(context.getItemInHand()));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        if (level.getBlockEntity(pos) instanceof CarcassBlockEntity carcass && carcass.hasFullFootprint())
        {
            return CarcassGeometry.cellShape(CarcassGeometry.footprint(carcass.getSpecies(), state.getValue(FACING)),
                BlockPos.ZERO);
        }
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? SHAPE_Z : SHAPE_X;
    }

    static boolean placeWithFootprint(Level level, BlockPos anchor, BlockState state, ResourceLocation species)
    {
        final AABB bounds = CarcassGeometry.footprint(species, state.getValue(FACING));
        final List<BlockPos> parts = new ArrayList<>();
        for (BlockPos offset : footprintCells(bounds))
        {
            if (offset.equals(BlockPos.ZERO)) continue;
            final BlockPos part = anchor.offset(offset);
            if (Math.abs(offset.getX()) > CarcassPartBlock.RADIUS || offset.getY() > CarcassPartBlock.MAX_Y
                || Math.abs(offset.getZ()) > CarcassPartBlock.RADIUS || level.isOutsideBuildHeight(part)
                || !level.getWorldBorder().isWithinBounds(part) || !level.hasChunkAt(part)
                || !level.getBlockState(part).isAir())
            {
                return false;
            }
            parts.add(part);
        }
        if (!level.setBlock(anchor, state, Block.UPDATE_ALL)) return false;
        for (BlockPos part : parts)
        {
            if (!level.setBlock(part, CarcassPartBlock.at(part.subtract(anchor)), Block.UPDATE_CLIENTS))
            {
                level.removeBlock(anchor, false);
                return false;
            }
        }
        return true;
    }

    private static Iterable<BlockPos> footprintCells(AABB bounds)
    {
        return BlockPos.betweenClosed(
            (int) Math.floor(bounds.minX), 0, (int) Math.floor(bounds.minZ),
            (int) Math.ceil(bounds.maxX) - 1, (int) Math.ceil(bounds.maxY) - 1, (int) Math.ceil(bounds.maxZ) - 1);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving)
    {
        if (!level.isClientSide && !next.is(this))
        {
            final boolean initialized = level.getBlockEntity(pos) instanceof CarcassBlockEntity carcass
                && carcass.hasFullFootprint();
            final Iterable<BlockPos> cells;
            if (initialized)
            {
                final CarcassBlockEntity carcass = (CarcassBlockEntity) level.getBlockEntity(pos);
                cells = footprintCells(CarcassGeometry.footprint(carcass.getSpecies(), state.getValue(FACING)));
            }
            else
            {
                final int radius = CarcassPartBlock.RADIUS;
                cells = BlockPos.betweenClosed(new BlockPos(-radius, 0, -radius),
                    new BlockPos(radius, CarcassPartBlock.MAX_Y, radius));
            }
            for (BlockPos offset : cells)
            {
                if (offset.equals(BlockPos.ZERO)) continue;
                final BlockPos part = pos.offset(offset);
                // Complete a saved carcass's cleanup even if it straddles an unloaded chunk.
                if (!initialized && !level.hasChunkAt(part)) continue;
                final BlockState partState = level.getBlockState(part);
                if (partState.is(ModBlocks.CARCASS_PART.get()) && CarcassPartBlock.anchor(partState, part).equals(pos))
                {
                    level.removeBlock(part, false);
                }
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state)
    {
        if (level.getBlockEntity(pos) instanceof CarcassBlockEntity carcass)
        {
            return CarcassItem.preview(carcass.getSpecies());
        }
        return super.getCloneItemStack(level, pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new CarcassBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide)
        {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (be instanceof CarcassBlockEntity carcass)
            {
                carcass.serverTick();
            }
        };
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
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
        Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (!stack.is(ModTags.Items.KNIVES))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(level.getBlockEntity(pos) instanceof CarcassBlockEntity carcass))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide)
        {
            return ItemInteractionResult.SUCCESS;
        }

        if (carcass.isEmpty())
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.carcass.empty"), true);
            level.removeBlock(pos, false);
            return ItemInteractionResult.SUCCESS;
        }

        if (carcass.isLootOnly())
        {
            final ItemStack drop = carcass.peel();
            if (!drop.isEmpty())
            {
                stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                player.getInventory().placeItemBackInInventory(drop);
                level.playSound(null, pos, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.BLOCKS,
                    0.75f, 0.8f + level.random.nextFloat() * 0.4f);
            }
            return ItemInteractionResult.SUCCESS;
        }

        if (carcass.isRotten())
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.carcass.rotten_knife"), true);
            return ItemInteractionResult.SUCCESS;
        }

        if (player.getFoodData().getFoodLevel() < Config.CARCASS_MIN_HUNGER.get())
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.carcass.hungry"), true);
            return ItemInteractionResult.SUCCESS;
        }

        final boolean hadBlood = carcass.getBlood() > 0;
        carcass.butcher(Butchering.efficiency(player, Config.CARCASS_KNIFE_EFFICIENCY.get()), stack);
        stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        player.getFoodData().addExhaustion(Config.CARCASS_EXHAUSTION.get().floatValue());

        level.playSound(null, pos, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.BLOCKS,
            0.75f, 0.8f + level.random.nextFloat() * 0.4f);

        if (level instanceof ServerLevel serverLevel)
        {
            serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                8, 0.25, 0.2, 0.25, 0.02);
            if (hadBlood)
            {
                Butchering.spawnBloodParticles(serverLevel, pos);
            }
        }

        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (level.getBlockEntity(pos) instanceof CarcassBlockEntity carcass && carcass.isLootOnly())
        {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CarcassBlockEntity carcass)
        {
            if (carcass.isRotten() && !player.isShiftKeyDown())
            {
                if (level instanceof ServerLevel serverLevel)
                {
                    carcass.collapse(serverLevel);
                    serverLevel.playSound(null, pos, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.BLOCKS,
                        0.9f, 0.55f + level.random.nextFloat() * 0.15f);
                    serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                        pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5,
                        18, 0.35, 0.3, 0.35, 0.05);
                }
                level.removeBlock(pos, false);
                player.displayClientMessage(Component.translatable("message.vaporeora.carcass.collapsed"), true);
            }
            else
            {
                player.displayClientMessage(Component.translatable("message.vaporeora.carcass.status",
                    carcass.getRemainingCount(),
                    Math.round(carcass.getProgressFraction() * 100),
                    Math.round((1f - carcass.getFreshness()) * 100f),
                    Component.translatable(CarcassFreshness.stageKey(carcass.getStage()))), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params)
    {
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof CarcassBlockEntity carcass)
        {
            final ItemStack item = CarcassItem.createWithContents(
                carcass.getContents(), carcass.getBlood(), !carcass.isLootOnly());
            CarcassItem.setSpecies(item, carcass.getSpecies());
            CarcassItem.sanitizeCellarTraits(item);
            return List.of(item);
        }
        return super.getDrops(state, params);
    }
}
