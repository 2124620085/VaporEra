package com.vaporeora.vaporeoramod.content.animal;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarControllerBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarManager;
import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarPreservation;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.dries007.tfc.common.component.food.FoodTrait;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Contents and cutting progress of a placed carcass. Loot is collected on the
 * animal's death and released one item at a time, matching Pyrotech's design:
 * the corpse itself is a block, so it has no AI, physics, or despawn timer.
 */
public class CarcassBlockEntity extends BlockEntity
{
    /** Enough slots for every distinct stack a modded animal can drop. */
    public static final int CONTENT_SLOTS = 128;

    private final NonNullList<ItemStack> items = NonNullList.withSize(CONTENT_SLOTS, ItemStack.EMPTY);
    private int blood;
    private ResourceLocation species;
    private boolean fullFootprint;
    private int currentProgress;
    private int totalProgress;
    private int tickTimer;
    private int ratSummonTimer;
    private int ratStealTimer;
    @Nullable private Holder<FoodTrait> cellarTrait;

    public CarcassBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.CARCASS.get(), pos, state);
        resetProgress();
    }

    public void resetProgress()
    {
        final int base = Config.CARCASS_PROGRESS.get();
        final float adjustment = (level != null ? level.random.nextFloat() : 0.5f) * 0.2f - 0.1f;
        currentProgress = Math.max(1, Math.round(base + base * adjustment));
        totalProgress = currentProgress;
        setChanged();
    }

    /** 0 = fresh, 1 = fully rotten, derived from the TFC food inside. */
    public float getFreshness()
    {
        return isLootOnly() ? 0f : CarcassFreshness.decayOf(items);
    }

    public CarcassFreshness.Stage getStage()
    {
        return CarcassFreshness.stage(getFreshness());
    }

    public boolean isRotten()
    {
        return CarcassFreshness.isRotten(getFreshness());
    }

    /**
     * Server tick: keep the aging trait and ice cellar traits in sync, update
     * the rotten blockstate, and let rats work on the carcass. All expensive
     * work runs once per second.
     */
    public void serverTick()
    {
        if (!(level instanceof ServerLevel serverLevel) || isLootOnly())
        {
            return;
        }
        if (++tickTimer < 20)
        {
            return;
        }
        tickTimer = 0;

        final float decay = CarcassFreshness.decayOf(items);
        final CarcassFreshness.Stage stage = CarcassFreshness.stage(decay);
        updateRottenState(stage == CarcassFreshness.Stage.ROTTEN);

        if (CarcassFreshness.applyAgingTrait(items))
        {
            setChanged();
        }
        syncCellarContents();

        if (stage == CarcassFreshness.Stage.FRESH
            || !Config.CARCASS_RAT_ATTRACTION_ENABLED.get())
        {
            return;
        }

        ratSummonTimer += 20;
        ratStealTimer += 20;
        if (ratSummonTimer >= Config.CARCASS_RAT_SUMMON_INTERVAL.get())
        {
            ratSummonTimer = 0;
            if (hasFood())
            {
                CarcassRats.trySummon(this, serverLevel);
            }
        }
        if (ratStealTimer >= Config.CARCASS_RAT_STEAL_INTERVAL.get())
        {
            ratStealTimer = 0;
            if (hasFood())
            {
                CarcassRats.trySteal(this, serverLevel);
            }
        }
    }

    private void updateRottenState(boolean rotten)
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (state.hasProperty(CarcassBlock.ROTTEN) && state.getValue(CarcassBlock.ROTTEN) != rotten)
        {
            level.setBlock(worldPosition, state.setValue(CarcassBlock.ROTTEN, rotten), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Apply or clear the ice cellar container trait on the contents. Only runs
     * when the trait tier changes, so the 128-slot scan stays cheap.
     */
    private void syncCellarContents()
    {
        if (level == null || level.isClientSide || !Config.CARCASS_ICE_CELLAR_SLOWS_FRESHNESS.get())
        {
            return;
        }

        final IceCellarControllerBlockEntity controller = IceCellarManager.get(level).controllerAt(worldPosition);
        final Holder<FoodTrait> trait = controller == null ? null : controller.getContainerPreservationTrait();
        if (Objects.equals(trait, cellarTrait))
        {
            return;
        }
        cellarTrait = trait;

        boolean changed = false;
        for (ItemStack stack : items)
        {
            if (!stack.isEmpty())
            {
                changed |= IceCellarPreservation.normalizeStoredStack(stack, trait);
            }
        }
        if (changed)
        {
            setChanged();
        }
    }

    /**
     * Advance the cut. Returns the extracted stack when the progress bar
     * completes, or {@link ItemStack#EMPTY} when the cut is still in progress.
     * The knife is used only for quenched-trait bonus drops.
     */
    public ItemStack butcher(int efficiency, ItemStack knife)
    {
        if (isLootOnly() || isEmpty() || isRotten())
        {
            return ItemStack.EMPTY;
        }

        currentProgress -= efficiency;
        if (currentProgress > 0)
        {
            setChanged();
            return ItemStack.EMPTY;
        }

        final ItemStack out = extractOne();
        if (!out.isEmpty())
        {
            CarcassFreshness.stripAgingTrait(out);
            IceCellarPreservation.sanitizeTakenStack(out);
        }
        if (isEmpty())
        {
            if (level != null && !level.isClientSide)
            {
                level.removeBlock(worldPosition, false);
            }
        }
        else
        {
            resetProgress();
        }

        if (!out.isEmpty() && level instanceof ServerLevel serverLevel)
        {
            Block.popResource(serverLevel, worldPosition, out);
            CarcassBonus.popTraitBonus(serverLevel, worldPosition, knife, out,
                CarcassBonus.meatCandidate(out, items), serverLevel.random);
        }
        setChanged();
        return out;
    }

    /** Take one original drop from a loot-only carcass without applying butchery bonuses. */
    ItemStack peel()
    {
        if (!(level instanceof ServerLevel serverLevel) || !isLootOnly())
        {
            return ItemStack.EMPTY;
        }

        final ItemStack drop = extractOne();
        if (!drop.isEmpty())
        {
            if (isEmpty())
            {
                serverLevel.removeBlock(worldPosition, false);
            }
            else
            {
                setChanged();
            }
        }
        return drop;
    }

    private ItemStack extractOne()
    {
        for (int i = 0; i < items.size(); i++)
        {
            final ItemStack stack = items.get(i);
            if (!stack.isEmpty())
            {
                final ItemStack out = stack.copyWithCount(1);
                stack.shrink(1);
                if (stack.isEmpty())
                {
                    items.set(i, ItemStack.EMPTY);
                }
                return out;
            }
        }
        return ItemStack.EMPTY;
    }

    public boolean hasFood()
    {
        for (ItemStack stack : items)
        {
            if (CarcassFreshness.isFood(stack))
            {
                return true;
            }
        }
        return false;
    }

    /** Remove one food item for a pest. Non-food parts (hide, bones) are ignored. */
    public ItemStack stealOneFood()
    {
        for (int i = 0; i < items.size(); i++)
        {
            final ItemStack stack = items.get(i);
            if (!stack.isEmpty() && CarcassFreshness.isFood(stack))
            {
                final ItemStack out = stack.copyWithCount(1);
                stack.shrink(1);
                if (stack.isEmpty())
                {
                    items.set(i, ItemStack.EMPTY);
                }
                setChanged();
                return out;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * Fully rotten carcasses come apart when handled. Every remaining stack is
     * sprayed away from the block, and TFC food is marked rotten.
     */
    public void collapse(ServerLevel serverLevel)
    {
        for (ItemStack stack : items)
        {
            if (stack.isEmpty())
            {
                continue;
            }
            final ItemStack out = stack.copy();
            CarcassFreshness.makeRotten(out);
            CarcassFreshness.stripAgingTrait(out);
            IceCellarPreservation.sanitizeTakenStack(out);
            sprayItem(serverLevel, out);
        }
        clearItems();
        blood = 0;
        setChanged();
    }

    private void sprayItem(ServerLevel serverLevel, ItemStack stack)
    {
        final double angle = serverLevel.random.nextDouble() * Math.PI * 2.0;
        final double speed = 0.12 + serverLevel.random.nextDouble() * 0.22;
        final ItemEntity item = new ItemEntity(serverLevel,
            worldPosition.getX() + 0.5,
            worldPosition.getY() + 0.35,
            worldPosition.getZ() + 0.5,
            stack);
        item.setDeltaMovement(
            Math.cos(angle) * speed,
            0.18 + serverLevel.random.nextDouble() * 0.22,
            Math.sin(angle) * speed);
        item.setDefaultPickUpDelay();
        serverLevel.addFreshEntity(item);
    }

    private void clearItems()
    {
        for (int i = 0; i < items.size(); i++)
        {
            items.set(i, ItemStack.EMPTY);
        }
    }

    public boolean isEmpty()
    {
        for (ItemStack stack : items)
        {
            if (!stack.isEmpty())
            {
                return false;
            }
        }
        return true;
    }

    public int getRemainingCount()
    {
        int count = 0;
        for (ItemStack stack : items)
        {
            count += stack.getCount();
        }
        return count;
    }

    public ItemStack getNextItem()
    {
        for (ItemStack stack : items)
        {
            if (!stack.isEmpty())
            {
                return stack.copyWithCount(1);
            }
        }
        return ItemStack.EMPTY;
    }

    public float getProgressFraction()
    {
        return totalProgress <= 0 ? 0.0f : 1.0f - (float) currentProgress / (float) totalProgress;
    }

    public ItemContainerContents getContents()
    {
        return ItemContainerContents.fromItems(items);
    }

    public void setContents(ItemContainerContents contents)
    {
        for (int i = 0; i < items.size(); i++)
        {
            items.set(i, ItemStack.EMPTY);
        }
        contents.copyInto(items);
        if (!isLootOnly())
        {
            CarcassFreshness.applyAgingTrait(items);
        }
        cellarTrait = null;
        setChanged();
    }

    public int getBlood()
    {
        return blood;
    }

    public void setBlood(int blood)
    {
        this.blood = Math.max(0, blood);
        setChanged();
    }

    public ResourceLocation getSpecies()
    {
        return species;
    }

    public boolean isLootOnly()
    {
        return CarcassItem.isLootOnly(species);
    }

    public void initializeFrom(ItemStack stack)
    {
        species = CarcassItem.getSpecies(stack);
        setContents(CarcassItem.getContents(stack));
        setBlood(CarcassItem.getBlood(stack));
        fullFootprint = species != null;
        setChanged();
        if (level != null && !level.isClientSide)
        {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public boolean hasFullFootprint()
    {
        return fullFootprint;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries)
    {
        final CompoundTag tag = new CompoundTag();
        if (species != null) tag.putString("Species", species.toString());
        tag.putBoolean("FullFootprint", fullFootprint);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket()
    {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries)
    {
        handleUpdateTag(packet.getTag(), registries);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries)
    {
        species = tag.contains("Species") ? ResourceLocation.tryParse(tag.getString("Species")) : null;
        fullFootprint = tag.getBoolean("FullFootprint");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("Blood", blood);
        if (species != null) tag.putString("Species", species.toString());
        tag.putBoolean("FullFootprint", fullFootprint);
        tag.putInt("CurrentProgress", currentProgress);
        tag.putInt("TotalProgress", totalProgress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        ContainerHelper.loadAllItems(tag, items, registries);
        blood = Math.max(0, tag.getInt("Blood"));
        species = tag.contains("Species") ? ResourceLocation.tryParse(tag.getString("Species")) : null;
        fullFootprint = tag.getBoolean("FullFootprint");
        if (!isLootOnly())
        {
            CarcassFreshness.applyAgingTrait(items);
        }
        cellarTrait = null;
        currentProgress = tag.getInt("CurrentProgress");
        totalProgress = tag.getInt("TotalProgress");
        if (totalProgress <= 0 || currentProgress <= 0)
        {
            resetProgress();
        }
    }
}
