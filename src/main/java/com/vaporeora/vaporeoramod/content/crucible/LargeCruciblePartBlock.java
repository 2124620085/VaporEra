package com.vaporeora.vaporeoramod.content.crucible;

import java.util.Locale;

import net.dries007.tfc.common.blocks.devices.IBellowsConsumer;
import net.dries007.tfc.common.component.heat.Heat;
import net.dries007.tfc.common.component.mold.IMold;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class LargeCruciblePartBlock extends Block implements IBellowsConsumer, EntityBlock
{
    static final int OWNER_CHECK_INTERVAL = 200;
    private static final VoxelShape BASIN = Shapes.or(box(0, 8, 0, 16, 10, 16),
        box(0, 10, 0, 2, 14, 16), box(14, 10, 0, 16, 14, 16),
        box(2, 10, 0, 14, 14, 2), box(2, 10, 14, 14, 14, 16),
        box(0, 0, 0, 4, 8, 4), box(12, 0, 0, 16, 8, 4),
        box(0, 0, 12, 4, 8, 16), box(12, 0, 12, 16, 8, 16));

    private final boolean basin;

    public LargeCruciblePartBlock(Properties properties, boolean basin)
    {
        super(properties);
        this.basin = basin;
        registerDefaultState(stateDefinition.any().setValue(LargeCrucibleBlock.FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(LargeCrucibleBlock.FORMED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return !basin && state.getValue(LargeCrucibleBlock.FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return basin ? new LargeCrucibleBasinBlockEntity(pos, state) : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return basin ? BASIN : Shapes.block();
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.Entity entity)
    {
        super.stepOn(level, pos, state, entity);
        if (!basin && state.getValue(LargeCrucibleBlock.FORMED)) LargeCrucibleBlockEntity.burnOnHotSurface(level, pos, entity);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
        Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (basin)
        {
            final IMold mold = stack.getCount() == 1 ? IMold.get(stack) : null;
            if (mold == null || !(level.getBlockEntity(pos) instanceof LargeCrucibleBasinBlockEntity receiver))
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (!level.isClientSide && !receiver.fillMold(mold))
                player.displayClientMessage(Component.translatable("message.vaporeora.large_crucible.tap_blocked"), true);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!state.getValue(LargeCrucibleBlock.FORMED)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        final boolean wetCharge = LargeCrucibleBlockEntity.isWetCharge(stack);
        if (hit.getDirection() == Direction.UP && wetCharge)
        {
            final BlockPos controller = LargeCrucibleStructure.findLidController(level, pos);
            if (controller == null || !(level.getBlockEntity(controller) instanceof LargeCrucibleBlockEntity crucible))
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (!level.isClientSide)
            {
                final int consumed = crucible.acceptWetCharge();
                if (!player.getAbilities().instabuild) stack.shrink(consumed);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (hit.getDirection().getAxis().isHorizontal() && stack.getCount() == 1)
        {
            final IMold mold = IMold.get(stack);
            final LargeCrucibleBlockEntity crucible = mold == null ? null : LargeCrucibleStructure.findTapOwner(level, pos, hit.getDirection());
            if (crucible != null)
            {
                if (!level.isClientSide && !crucible.tap(mold))
                    player.displayClientMessage(Component.translatable("message.vaporeora.large_crucible.tap_blocked"), true);
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (basin || !state.getValue(LargeCrucibleBlock.FORMED)) return InteractionResult.PASS;
        if (hit.getDirection().getAxis().isHorizontal())
        {
            final LargeCrucibleBlockEntity crucible = LargeCrucibleStructure.findTapOwner(level, pos, hit.getDirection());
            if (crucible == null) return InteractionResult.PASS;
            if (!level.isClientSide)
            {
                if (player.isShiftKeyDown())
                {
                    player.displayClientMessage(Component.translatable(crucible.toggleDrain()), true);
                    return InteractionResult.CONSUME;
                }
                final Heat heat = Heat.getHeat(crucible.getTemperature());
                final Component reading = heat == null ? Component.translatable("message.vaporeora.large_crucible.cold")
                    : Component.translatable("tfc.enum.heat." + heat.name().toLowerCase(Locale.ROOT)).withStyle(heat.getColor());
                player.displayClientMessage(crucible.status(reading), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (hit.getDirection() != Direction.UP) return InteractionResult.PASS;
        return useLid(level, pos, player);
    }

    static InteractionResult useLid(Level level, BlockPos pos, Player player)
    {
        final BlockPos controller = LargeCrucibleStructure.findLidController(level, pos);
        if (controller == null) return InteractionResult.PASS;
        if (!level.isClientSide)
        {
            final BlockState controllerState = level.getBlockState(controller);
            if (player.isShiftKeyDown())
            {
                final boolean closed = !controllerState.getValue(LargeCrucibleBlock.LID_CLOSED);
                if (LargeCrucibleStructure.syncLid(level, controller, controllerState.getValue(LargeCrucibleBlock.FACING), closed))
                    level.setBlock(controller, controllerState.setValue(LargeCrucibleBlock.LID_CLOSED, closed), UPDATE_CLIENTS);
            }
            else if (player instanceof ServerPlayer server && level.getBlockEntity(controller) instanceof LargeCrucibleBlockEntity crucible)
            {
                server.openMenu(new SimpleMenuProvider((id, inventory, ignored) -> new LargeCrucibleMenu(id, inventory, crucible),
                    Component.translatable("gui.vaporeora.large_crucible.title")), buffer -> buffer.writeBlockPos(controller));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public boolean canAcceptAir(Level level, BlockPos pos, BlockState state)
    {
        return !basin && state.getValue(LargeCrucibleBlock.FORMED) && LargeCrucibleStructure.findAirPortOwner(level, pos) != null;
    }

    @Override
    public void intakeAir(Level level, BlockPos pos, BlockState state, int amount)
    {
        if (level.isClientSide || basin || !state.getValue(LargeCrucibleBlock.FORMED)) return;
        final LargeCrucibleBlockEntity crucible = LargeCrucibleStructure.findAirPortOwner(level, pos);
        if (crucible != null) crucible.intakeAir(amount);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(LargeCrucibleBlock.FORMED)) return;
        if (LargeCrucibleStructure.mayHaveOwner(level, pos, basin))
        {
            level.scheduleTick(pos, this, OWNER_CHECK_INTERVAL);
        }
        else
        {
            level.setBlock(pos, state.setValue(LargeCrucibleBlock.FORMED, false), UPDATE_CLIENTS);
        }
    }
}
