package com.vaporeora.vaporeoramod.content.hammer;

import com.vaporeora.vaporeoramod.content.IgnitionEvents;
import net.dries007.tfc.common.blockentities.InventoryBlockEntity;
import net.dries007.tfc.common.blocks.ExtendedProperties;
import net.dries007.tfc.common.blocks.TripHammerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * TFC trip hammer block with the VaporEora mechanical hammer behaviour.
 *
 * The block keeps TFC's shape, facing and model. Right-clicking inserts a
 * hammer, fuel or flux directly; anything else opens the machine GUI.
 */
public class MechanicalHammerBlock extends TripHammerBlock
{
    public MechanicalHammerBlock(ExtendedProperties properties)
    {
        super(properties);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (level.getBlockEntity(pos) instanceof MechanicalHammerBlockEntity machine)
        {
            if (stack.is(Items.FLINT_AND_STEEL))
            {
                if (!level.isClientSide && machine.ignite(player))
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

            // The TFC firestarter must complete its hold; StartFireEvent lights
            // the firebox when it does.
            if (IgnitionEvents.isFirestarter(stack))
            {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }

            if (tryInsert(player, stack, machine.getInventory())
                || tryInsert(player, stack, machine.getFuelInventory())
                || tryInsert(player, stack, machine.getFluxInventory()))
            {
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }

            if (!level.isClientSide)
            {
                player.openMenu(machine);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hitResult)
    {
        if (IgnitionEvents.isHoldingFirestarter(player))
        {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof MechanicalHammerBlockEntity machine)
        {
            player.openMenu(machine);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void beforeRemove(InventoryBlockEntity<?> entity)
    {
        if (entity instanceof MechanicalHammerBlockEntity machine)
        {
            machine.dropAuxContents();
        }
        super.beforeRemove(entity);
    }

    private static boolean tryInsert(Player player, ItemStack held, ItemStackHandler handler)
    {
        if (held.isEmpty() || !handler.isItemValid(0, held))
        {
            return false;
        }
        final int room = handler.getSlotLimit(0) - handler.getStackInSlot(0).getCount();
        if (room <= 0)
        {
            return false;
        }
        final int count = Math.min(held.getCount(), room);
        final ItemStack toInsert = held.copyWithCount(count);
        final ItemStack remainder = handler.insertItem(0, toInsert, false);
        final int inserted = count - remainder.getCount();
        if (inserted <= 0)
        {
            return false;
        }
        if (!player.isCreative())
        {
            held.shrink(inserted);
        }
        if (!remainder.isEmpty())
        {
            ItemHandlerHelper.giveItemToPlayer(player, remainder);
        }
        return true;
    }
}
