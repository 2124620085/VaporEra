package com.vaporeora.vaporeoramod.content.charcoal;

import javax.annotation.Nullable;
import com.mojang.serialization.MapCodec;

import com.vaporeora.vaporeoramod.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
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

/**
 * Output port for the 3x3x2 charcoal kiln.
 *
 * It can replace any of the 17 wall blocks. It exposes the kiln's three product
 * slots as an item handler and the internal tar buffer as a fluid handler, so
 * chests, hoppers, pipes and barrels can pull from it. When active it also
 * pushes items and tar into every adjacent container that has the matching
 * capability. Right-clicking with a hammer toggles active output; when off the
 * port is passive and only external extraction works.
 */
public class KilnOutputPortBlock extends BaseEntityBlock
{
    public static final MapCodec<KilnOutputPortBlock> CODEC = simpleCodec(KilnOutputPortBlock::new);
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public KilnOutputPortBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, true));
    }

    @Override
    public MapCodec<KilnOutputPortBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(ACTIVE);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState();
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
        return new KilnOutputPortBlockEntity(pos, state);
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
            if (blockEntity instanceof KilnOutputPortBlockEntity port)
            {
                port.serverTick();
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (stack.is(ModTags.Items.HAMMERS))
        {
            if (!level.isClientSide)
            {
                final boolean active = !state.getValue(ACTIVE);
                level.setBlock(pos, state.setValue(ACTIVE, active), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS,
                    0.6f, active ? 1.1f : 0.9f);
                sendStatus(player, active);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hitResult)
    {
        if (!level.isClientSide)
        {
            sendStatus(player, state.getValue(ACTIVE));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void sendStatus(Player player, boolean active)
    {
        player.displayClientMessage(Component.translatable(active
            ? "message.vaporeora.kiln_output_port.active"
            : "message.vaporeora.kiln_output_port.passive"), true);
    }
}
