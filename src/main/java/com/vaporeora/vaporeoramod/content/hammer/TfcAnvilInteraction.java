package com.vaporeora.vaporeoramod.content.hammer;

import com.vaporeora.vaporeoramod.recipe.HammerAnvilRecipe;
import com.vaporeora.vaporeoramod.registry.ModTags;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.blockentities.AnvilBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Lets TFC's anvil act as the base for VaporEora hammer-anvil recipes,
 * including kiln briquettes and hot sponge-iron blooms. TFC already renders
 * the main input slot on top of the anvil; this handler only takes over the
 * hammer hit. If the item is cold, the anvil tier is too low, or a secondary
 * workpiece is present, the event is left to TFC so welding and the native
 * anvil GUI still work.
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class TfcAnvilInteraction
{
    private TfcAnvilInteraction() {}

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event)
    {
        final Level level = event.getLevel();
        final BlockPos pos = event.getPos();
        if (!(level.getBlockEntity(pos) instanceof AnvilBlockEntity anvil))
        {
            return;
        }

        final AnvilBlockEntity.AnvilInventory inventory = anvil.getInventory();
        final ItemStack main = inventory.getStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN);
        if (main.isEmpty())
        {
            return;
        }
        // Leave welding and any other two-item anvil operation to TFC.
        if (!inventory.getStackInSlot(AnvilBlockEntity.SLOT_INPUT_SECOND).isEmpty())
        {
            return;
        }

        final Player player = event.getEntity();
        final ItemStack held = event.getItemStack();
        final InteractionHand hand = event.getHand();

        ItemStack tool = ItemStack.EMPTY;
        boolean toolFromAnvil = false;
        if (held.is(ModTags.Items.HAMMERS))
        {
            tool = held;
        }
        else if (held.isEmpty() && !player.isShiftKeyDown())
        {
            final ItemStack anvilHammer = inventory.getStackInSlot(AnvilBlockEntity.SLOT_HAMMER);
            if (anvilHammer.is(ModTags.Items.HAMMERS))
            {
                tool = anvilHammer;
                toolFromAnvil = true;
            }
        }

        if (tool.isEmpty())
        {
            return;
        }

        final HammerAnvilRecipe recipe = HammerAnvilRecipe.find(level, main, tool);
        if (recipe == null || !BloomHammering.canUse(recipe, main, anvil.getTier()))
        {
            // Let TFC handle cold or low-tier workpieces so its native anvil
            // recipes (and their messages) still work.
            return;
        }

        // Consume the interaction on both sides so TFC does not open its GUI or try welding.
        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);

        if (level.isClientSide)
        {
            return;
        }

        final BloomHammering.Strike strike = BloomHammering.strike(main, recipe, level.random);
        inventory.setStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN, strike.stack());
        for (ItemStack output : strike.outputs())
        {
            Block.popResource(level, pos.above(), output);
        }

        if (strike.roundCompleted())
        {
            if (toolFromAnvil)
            {
                damageAnvilTool(inventory, strike.toolDamage(), level, pos);
            }
            else
            {
                final EquipmentSlot slot = hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
                held.hurtAndBreak(strike.toolDamage(), player, slot);
            }
        }

        // Same sound and spark burst as TFC's native anvil forging.
        anvil.createForgingEffects();
        anvil.markForSync();
    }

    private static void damageAnvilTool(AnvilBlockEntity.AnvilInventory inventory, int amount, Level level, BlockPos pos)
    {
        final ItemStack tool = inventory.getStackInSlot(AnvilBlockEntity.SLOT_HAMMER);
        if (tool.isEmpty() || !tool.isDamageableItem())
        {
            return;
        }

        final int newDamage = tool.getDamageValue() + amount;
        if (newDamage >= tool.getMaxDamage())
        {
            inventory.setStackInSlot(AnvilBlockEntity.SLOT_HAMMER, ItemStack.EMPTY);
            level.playSound(null, pos, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 0.8f, 1.0f);
        }
        else
        {
            tool.setDamageValue(newDamage);
            inventory.setStackInSlot(AnvilBlockEntity.SLOT_HAMMER, tool);
        }
    }
}
