package com.vaporeora.vaporeoramod.content.hammer;

import javax.annotation.Nullable;
import com.mojang.serialization.MapCodec;

import com.vaporeora.vaporeoramod.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Early-game manual hammer anvil. Place a kiln briquette on it, then hit it
 * with a hammer to break it into a fragment and a byproduct powder.
 */
public class HammerAnvilBlock extends BaseEntityBlock
{
    public static final MapCodec<HammerAnvilBlock> CODEC = simpleCodec(HammerAnvilBlock::new);

    public HammerAnvilBlock(BlockBehaviour.Properties properties)
    {
        super(properties);
    }

    @Override
    public MapCodec<HammerAnvilBlock> codec()
    {
        return CODEC;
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
        return new HammerAnvilBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (!(level.getBlockEntity(pos) instanceof HammerAnvilBlockEntity anvil))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (stack.is(ModTags.Items.HAMMERS))
        {
            if (!level.isClientSide)
            {
                final BloomHammering.Strike strike = anvil.strikeWithTool(stack);
                if (strike != null)
                {
                    for (ItemStack output : strike.outputs())
                    {
                        Block.popResource(level, pos.above(), output);
                    }

                    if (strike.roundCompleted())
                    {
                        final EquipmentSlot toolSlot = hand == InteractionHand.MAIN_HAND
                            ? EquipmentSlot.MAINHAND
                            : EquipmentSlot.OFFHAND;
                        stack.hurtAndBreak(strike.toolDamage(), player, toolSlot);
                    }
                    BloomHammering.playHitEffects(level, pos);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (stack.is(ModTags.Items.KILN_BRIQUETTES))
        {
            if (!level.isClientSide && anvil.insert(stack))
            {
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 1.0f);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof HammerAnvilBlockEntity anvil && !anvil.isEmpty())
        {
            final ItemStack extracted = anvil.extract();
            if (!player.getInventory().add(extracted))
            {
                Block.popResource(level, pos.above(), extracted);
            }
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 1.0f);
            return InteractionResult.sidedSuccess(false);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston)
    {
        if (!level.isClientSide
            && state.getBlock() != newState.getBlock()
            && level.getBlockEntity(pos) instanceof HammerAnvilBlockEntity anvil)
        {
            anvil.dropContents();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
