package com.vaporeora.vaporeoramod.content.sawmill;

import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

public class StonePowderPileBlockEntity extends BlockEntity
{
    private static final ResourceLocation FLUX_ID = ResourceLocation.fromNamespaceAndPath("tfc", "powder/flux");
    private int stonePowder;
    private int flux;

    public StonePowderPileBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.STONE_POWDER_PILE.get(), pos, state);
    }

    static Item fluxItem()
    {
        return BuiltInRegistries.ITEM.get(FLUX_ID);
    }

    int size()
    {
        return stonePowder + flux;
    }

    boolean add(ItemStack stack)
    {
        if (size() >= SawmillPileBlock.MAX_LAYERS) return false;
        if (stack.is(ModItems.STONE_POWDER.get())) stonePowder++;
        else if (stack.is(fluxItem())) flux++;
        else return false;
        setChanged();
        return true;
    }

    List<ItemStack> contents()
    {
        List<ItemStack> drops = new ArrayList<>(2);
        if (stonePowder > 0) drops.add(new ItemStack(ModItems.STONE_POWDER.get(), stonePowder));
        if (flux > 0) drops.add(new ItemStack(fluxItem(), flux));
        return drops;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.putInt("StonePowder", stonePowder);
        tag.putInt("Flux", flux);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        stonePowder = Mth.clamp(tag.getInt("StonePowder"), 0, SawmillPileBlock.MAX_LAYERS);
        flux = Mth.clamp(tag.getInt("Flux"), 0, SawmillPileBlock.MAX_LAYERS - stonePowder);
    }
}
