package com.vaporeora.vaporeoramod.content.roasting;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;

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
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * Leaching vat block. Empty hand opens the GUI; a water container fills the
 * water tank; a TFC vessel or other fluid container can take molten zinc out
 * manually. A TFC crucible next to the vat can also be filled automatically.
 */
public class LeachingVatBlock extends BaseEntityBlock
{
    public static final MapCodec<LeachingVatBlock> CODEC = simpleCodec(LeachingVatBlock::new);

    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

    public LeachingVatBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public MapCodec<LeachingVatBlock> codec()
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
        return new LeachingVatBlockEntity(pos, state);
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
            if (blockEntity instanceof LeachingVatBlockEntity vat)
            {
                vat.serverTick();
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof LeachingVatBlockEntity vat)
        {
            player.openMenu(vat);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof LeachingVatBlockEntity vat))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        // Vanilla water bucket: fill the water tank and return the empty bucket.
        if (stack.is(Items.WATER_BUCKET))
        {
            final int accepted = vat.getWaterTank().fill(new FluidStack(Fluids.WATER, 1000),
                IFluidHandler.FluidAction.SIMULATE);
            if (accepted >= 1000)
            {
                vat.getWaterTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
                player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                vat.markChanged();
                return ItemInteractionResult.sidedSuccess(false);
            }
        }

        // Generic fluid container: first try to add water, then try to take zinc.
        final IFluidHandlerItem container = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (container != null)
        {
            final FluidStack contained = container.drain(1000, IFluidHandler.FluidAction.SIMULATE);
            if (!contained.isEmpty() && contained.getFluid().isSame(Fluids.WATER))
            {
                final int accepted = vat.getWaterTank().fill(contained, IFluidHandler.FluidAction.SIMULATE);
                if (accepted > 0)
                {
                    final FluidStack drained = container.drain(accepted, IFluidHandler.FluidAction.EXECUTE);
                    if (!drained.isEmpty())
                    {
                        vat.getWaterTank().fill(drained, IFluidHandler.FluidAction.EXECUTE);
                        player.setItemInHand(hand, container.getContainer());
                        vat.markChanged();
                        return ItemInteractionResult.sidedSuccess(false);
                    }
                }
            }

            if (!vat.getZincTank().isEmpty())
            {
                final FluidStack zinc = new FluidStack(LeachingVatBlockEntity.zincFluid(),
                    vat.getZincTank().getFluidAmount());
                final int accepted = container.fill(zinc, IFluidHandler.FluidAction.SIMULATE);
                if (accepted > 0)
                {
                    final int filled = container.fill(new FluidStack(LeachingVatBlockEntity.zincFluid(), accepted),
                        IFluidHandler.FluidAction.EXECUTE);
                    if (filled > 0)
                    {
                        vat.getZincTank().drain(filled, IFluidHandler.FluidAction.EXECUTE);
                        player.setItemInHand(hand, container.getContainer());
                        vat.markChanged();
                        return ItemInteractionResult.sidedSuccess(false);
                    }
                }
            }
        }

        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
}
