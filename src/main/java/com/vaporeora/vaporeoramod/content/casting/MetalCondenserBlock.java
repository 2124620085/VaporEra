package com.vaporeora.vaporeoramod.content.casting;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.registry.ModFluids;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.common.TFCTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Metal condenser block. An adjacent TFC crucible supplies molten metal; the
 * block manages nine molds and nine output slots. Sneak-right-click starts or
 * stops the pour, a normal right-click opens the GUI.
 */
public class MetalCondenserBlock extends BaseEntityBlock
{
    public static final MapCodec<MetalCondenserBlock> CODEC = simpleCodec(MetalCondenserBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14.5, 16);

    public MetalCondenserBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public MapCodec<MetalCondenserBlock> codec()
    {
        return CODEC;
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
        return new MetalCondenserBlockEntity(pos, state);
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
            if (blockEntity instanceof MetalCondenserBlockEntity condenser)
            {
                MetalCondenserBlockEntity.serverTick(tickLevel, pos, tickState, condenser);
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MetalCondenserBlockEntity condenser)
        {
            if (player.isShiftKeyDown())
            {
                condenser.togglePouring(player);
            }
            else
            {
                player.openMenu(condenser);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (!(level.getBlockEntity(pos) instanceof MetalCondenserBlockEntity condenser))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (player.isShiftKeyDown())
        {
            if (!level.isClientSide)
            {
                condenser.togglePouring(player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (stack.is(TFCTags.Items.USABLE_IN_MOLD_TABLE))
        {
            if (!level.isClientSide && !condenser.insertMold(stack))
            {
                player.displayClientMessage(
                    net.minecraft.network.chat.Component.translatable("message.vaporeora.metal_condenser.molds_full"),
                    true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (stack.getItem() instanceof ThermalPlateItem)
        {
            if (!level.isClientSide && !condenser.insertSubstrate(stack))
            {
                player.displayClientMessage(
                    net.minecraft.network.chat.Component.translatable("message.vaporeora.metal_condenser.substrate_occupied"),
                    true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (stack.is(Items.WATER_BUCKET) || stack.is(Items.BUCKET)
            || stack.is(ModItems.COLD_WATER_BUCKET.get()) || stack.is(ModItems.ICE_WATER_BUCKET.get()))
        {
            if (!level.isClientSide)
            {
                handleCoolantBucket(condenser, player, hand, stack);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!level.isClientSide)
        {
            player.openMenu(condenser);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void handleCoolantBucket(MetalCondenserBlockEntity condenser, Player player,
                                            InteractionHand hand, ItemStack stack)
    {
        if (stack.is(Items.WATER_BUCKET))
        {
            fillCoolant(condenser, player, hand,
                new FluidStack(Fluids.WATER, 1000), new ItemStack(Items.BUCKET));
            return;
        }
        if (stack.is(ModItems.COLD_WATER_BUCKET.get()))
        {
            fillCoolant(condenser, player, hand,
                new FluidStack(ModFluids.COLD_WATER_SOURCE.get(), 1000), new ItemStack(Items.BUCKET));
            return;
        }
        if (stack.is(ModItems.ICE_WATER_BUCKET.get()))
        {
            fillCoolant(condenser, player, hand,
                new FluidStack(ModFluids.ICE_WATER_SOURCE.get(), 1000), new ItemStack(Items.BUCKET));
            return;
        }
        if (stack.is(Items.BUCKET))
        {
            if (condenser.getCoolantOutput().getFluidAmount() >= 1000)
            {
                final FluidStack drained = condenser.getCoolantOutput().drain(1000,
                    IFluidHandler.FluidAction.SIMULATE);
                if (drained.getAmount() >= 1000)
                {
                    condenser.getCoolantOutput().drain(1000, IFluidHandler.FluidAction.EXECUTE);
                    player.setItemInHand(hand, new ItemStack(Items.WATER_BUCKET));
                    condenser.setChanged();
                }
                return;
            }
            if (condenser.getCoolantInput().getFluidAmount() >= 1000)
            {
                final int kind = condenser.getCoolantKind();
                final FluidStack drained = condenser.getCoolantInput().drain(1000,
                    IFluidHandler.FluidAction.SIMULATE);
                if (drained.getAmount() >= 1000)
                {
                    condenser.getCoolantInput().drain(1000, IFluidHandler.FluidAction.EXECUTE);
                    final ItemStack bucket = switch (kind)
                    {
                        case 2 -> new ItemStack(ModItems.COLD_WATER_BUCKET.get());
                        case 3 -> new ItemStack(ModItems.ICE_WATER_BUCKET.get());
                        default -> new ItemStack(Items.WATER_BUCKET);
                    };
                    player.setItemInHand(hand, bucket);
                    condenser.setChanged();
                }
            }
        }
    }

    private static void fillCoolant(MetalCondenserBlockEntity condenser, Player player,
                                    InteractionHand hand, FluidStack fluid, ItemStack emptyContainer)
    {
        if (condenser.getCoolantInput().fill(fluid, IFluidHandler.FluidAction.SIMULATE) >= fluid.getAmount())
        {
            condenser.getCoolantInput().fill(fluid, IFluidHandler.FluidAction.EXECUTE);
            player.setItemInHand(hand, emptyContainer);
            condenser.setChanged();
        }
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation)
    {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror)
    {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston)
    {
        if (!level.isClientSide && state.getBlock() != newState.getBlock()
            && level.getBlockEntity(pos) instanceof MetalCondenserBlockEntity condenser)
        {
            condenser.dropContents();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
