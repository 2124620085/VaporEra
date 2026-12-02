package com.vaporeora.vaporeoramod.content.hotblast;

import java.util.Iterator;
import java.util.List;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.items.TFCItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/**
 * Firmalife's stovetop pot drops a plain TFC ceramic pot. When it was placed on
 * our hot blast stove, return the dedicated "wind heat pot" item instead.
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class HotBlastPotEvents
{
    private static final ResourceLocation FIRMALIFE_STOVETOP_POT =
        ResourceLocation.fromNamespaceAndPath("firmalife", "stovetop_pot");

    private HotBlastPotEvents() {}

    @SubscribeEvent
    public static void onBlockDrops(BlockDropsEvent event)
    {
        final Block potBlock = BuiltInRegistries.BLOCK.get(FIRMALIFE_STOVETOP_POT);
        if (potBlock == null || !event.getState().is(potBlock))
        {
            return;
        }

        final BlockPos pos = event.getPos();
        if (!event.getLevel().getBlockState(pos.below()).is(ModBlocks.HOT_BLAST_STOVE.get()))
        {
            return;
        }

        final List<ItemEntity> drops = event.getDrops();
        boolean replaced = false;
        for (Iterator<ItemEntity> iterator = drops.iterator(); iterator.hasNext();)
        {
            final ItemEntity drop = iterator.next();
            if (drop.getItem().is(TFCItems.POT.get()))
            {
                iterator.remove();
                replaced = true;
            }
        }

        if (replaced)
        {
            drops.add(new ItemEntity(
                event.getLevel(),
                pos.getX() + 0.5,
                pos.getY() + 0.5,
                pos.getZ() + 0.5,
                new ItemStack(ModItems.WIND_HEAT_POT.get())
            ));
        }
    }
}
