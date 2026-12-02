package com.vaporeora.vaporeoramod.content.hotblast;

import javax.annotation.Nullable;
import com.mojang.serialization.MapCodec;

import com.vaporeora.vaporeoramod.content.IgnitionEvents;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.common.blocks.devices.IBellowsConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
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

public class HotBlastStoveBlock extends BaseEntityBlock implements IBellowsConsumer
{
    public static final MapCodec<HotBlastStoveBlock> CODEC = simpleCodec(HotBlastStoveBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public HotBlastStoveBlock(BlockBehaviour.Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    public MapCodec<HotBlastStoveBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, LIT);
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
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new HotBlastStoveBlockEntity(pos, state);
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
            if (blockEntity instanceof HotBlastStoveBlockEntity stove)
            {
                stove.serverTick();
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (!(level.getBlockEntity(pos) instanceof HotBlastStoveBlockEntity stove))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (stack.is(ModItems.WIND_HEAT_POT.get()))
        {
            return placePot(stack, level, pos, player, hitResult);
        }

        if (stack.is(Items.FLINT_AND_STEEL))
        {
            if (!level.isClientSide && tryIgnite(level, pos, player))
            {
                if (!player.isCreative())
                {
                    stack.hurtAndBreak(1, player,
                        hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        // Let the TFC firestarter's hold-to-use complete; StartFireEvent lights
        // the stove instead of placing a fire block.
        if (IgnitionEvents.isFirestarter(stack))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (HotBlastStoveBlockEntity.isFuel(stack))
        {
            if (!level.isClientSide)
            {
                if (stove.insertFuel(player, stack))
                {
                    level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 1.0f);
                    player.displayClientMessage(Component.translatable("message.vaporeora.hot_blast_stove.fuel_inserted"), true);
                }
                else
                {
                    player.displayClientMessage(Component.translatable("message.vaporeora.hot_blast_stove.fuel_full"), true);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (HotBlastStoveBlockEntity.isMeltable(stack))
        {
            if (!level.isClientSide)
            {
                if (stove.insertMelt(player, stack))
                {
                    level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 1.2f);
                    player.displayClientMessage(Component.translatable("message.vaporeora.hot_blast_stove.melt_inserted"), true);
                }
                else
                {
                    player.displayClientMessage(Component.translatable("message.vaporeora.hot_blast_stove.melt_full"), true);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        // Let block items place normally above/side of the stove instead of
        // swallowing the click into the GUI.
        if (stack.getItem() instanceof BlockItem)
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        // Any other item opens the valve / fuel / melting trough GUI.
        if (!level.isClientSide)
        {
            player.openMenu(stove);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (IgnitionEvents.isHoldingFirestarter(player))
        {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof HotBlastStoveBlockEntity stove)
        {
            if (player.isShiftKeyDown())
            {
                // Quick status without a precise temperature number.
                player.displayClientMessage(stove.getStatusMessage(), true);
            }
            else
            {
                player.openMenu(stove);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Shared ignition path for flint and steel and for the firestarter's
     * StartFireEvent. Returns true only when the stove actually lit.
     */
    public static boolean tryIgnite(Level level, BlockPos pos, @Nullable Player player)
    {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof HotBlastStoveBlockEntity stove))
        {
            return false;
        }
        if (stove.isLit())
        {
            message(player, "message.vaporeora.hot_blast_stove.already_lit");
            return false;
        }
        if (!stove.ignite())
        {
            message(player, "message.vaporeora.hot_blast_stove.need_fuel");
            return false;
        }
        level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1f, 1f);
        message(player, "message.vaporeora.hot_blast_stove.ignited");
        return true;
    }

    private static void message(@Nullable Player player, String key)
    {
        if (player != null)
        {
            player.displayClientMessage(Component.translatable(key), true);
        }
    }

    /**
     * Places the Firmalife stovetop pot above the stove. The pot is looked up by
     * registry name so Firmalife stays an optional runtime dependency.
     */
    private static ItemInteractionResult placePot(ItemStack stack, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (hitResult.getDirection() != Direction.UP)
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        final BlockPos above = pos.above();
        if (!level.getBlockState(above).isAir())
        {
            if (!level.isClientSide)
            {
                player.displayClientMessage(Component.translatable("message.vaporeora.hot_blast_stove.pot_blocked"), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        final Block potBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("firmalife", "stovetop_pot"));
        if (potBlock == null)
        {
            if (!level.isClientSide)
            {
                player.displayClientMessage(Component.translatable("message.vaporeora.hot_blast_stove.firmalife_missing"), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!level.isClientSide)
        {
            level.setBlockAndUpdate(above, potBlock.defaultBlockState());
            if (!player.isCreative())
            {
                stack.shrink(1);
            }
            level.playSound(null, above, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(LIT))
        {
            return;
        }

        final double x = pos.getX() + 0.5;
        final double z = pos.getZ() + 0.5;
        final Direction facing = state.getValue(FACING);
        final double flameX = x + facing.getStepX() * 0.53;
        final double flameZ = z + facing.getStepZ() * 0.53;

        if (random.nextDouble() < 0.4)
        {
            level.addParticle(ParticleTypes.SMOKE,
                x + (random.nextDouble() - 0.5) * 0.4,
                pos.getY() + 1.0,
                z + (random.nextDouble() - 0.5) * 0.4,
                0.0, 0.02, 0.0);
        }
        if (random.nextDouble() < 0.25)
        {
            level.addParticle(ParticleTypes.FLAME,
                flameX + (random.nextDouble() - 0.5) * 0.3,
                pos.getY() + 0.52,
                flameZ + (random.nextDouble() - 0.5) * 0.3,
                0.0, 0.01, 0.0);
        }
    }

    @Override
    public void intakeAir(Level level, BlockPos pos, BlockState state, int amount)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof HotBlastStoveBlockEntity stove)
        {
            stove.intakeAir(amount);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston)
    {
        if (!level.isClientSide
            && state.getBlock() != newState.getBlock()
            && level.getBlockEntity(pos) instanceof HotBlastStoveBlockEntity stove)
        {
            stove.dropContents();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
