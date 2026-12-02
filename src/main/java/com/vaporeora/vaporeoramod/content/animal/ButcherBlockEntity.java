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
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;

/**
 * One-slot butcher's block. The slot holds a carcass item; its
 * {@code carcass_contents} component is the source of loot, exactly like the
 * carried item and the ground carcass. The block adds a faster cut and a chance
 * to duplicate the extracted item.
 */
public class ButcherBlockEntity extends BlockEntity
{
    private final NonNullList<ItemStack> input = NonNullList.withSize(1, ItemStack.EMPTY);
    private int currentProgress;
    private int totalProgress;
    private int syncTimer;
    private Holder<FoodTrait> cellarTrait;
    private ResourceLocation displayedSpecies;
    private boolean displayedRotten;

    public ButcherBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.BUTCHER_BLOCK.get(), pos, state);
        resetProgress();
    }

    public ItemStack getCarcass()
    {
        return input.get(0);
    }

    public void setCarcass(ItemStack stack)
    {
        CarcassItem.ensureAgingTrait(stack);
        input.set(0, stack);
        syncTimer = 0;
        cellarTrait = null;
        resetProgress();
        setChanged();
        updateFilledState();
        syncAppearance();
    }

    /**
     * The carcass ages through TFC's own food decay. This tick only keeps the
     * hidden aging trait and ice cellar contents in sync.
     */
    public void serverTick()
    {
        if (level == null || level.isClientSide || !hasCarcass())
        {
            return;
        }
        if (++syncTimer < 20)
        {
            return;
        }
        syncTimer = 0;

        final ItemStack carcass = input.get(0);
        if (CarcassItem.ensureAgingTrait(carcass))
        {
            setChanged();
        }
        syncCellarContents(carcass);
        syncAppearance();
    }

    private void syncCellarContents(ItemStack carcass)
    {
        if (level == null || !Config.CARCASS_ICE_CELLAR_SLOWS_FRESHNESS.get())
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

        if (CarcassItem.normalizeCellarTraits(carcass, trait))
        {
            setChanged();
        }
    }

    public boolean hasCarcass()
    {
        return !input.get(0).isEmpty();
    }

    public void resetProgress()
    {
        final int base = Config.CARCASS_PROGRESS.get();
        final float adjustment = (level != null ? level.random.nextFloat() : 0.5f) * 0.2f - 0.1f;
        currentProgress = Math.max(1, Math.round(base + base * adjustment));
        totalProgress = currentProgress;
        setChanged();
    }

    public ButcherResult butcher(int efficiency)
    {
        if (!hasCarcass() || CarcassItem.isRotten(getCarcass()))
        {
            return new ButcherResult(ItemStack.EMPTY, 0);
        }

        currentProgress -= efficiency;
        if (currentProgress > 0)
        {
            setChanged();
            return new ButcherResult(ItemStack.EMPTY, 0);
        }

        final ItemStack carcass = input.get(0);
        final ItemStack out = CarcassItem.extractOne(carcass);
        if (!out.isEmpty())
        {
            CarcassFreshness.stripAgingTrait(out);
            IceCellarPreservation.sanitizeTakenStack(out);
        }

        int bloodOut = 0;
        final int blood = CarcassItem.getBlood(carcass);
        if (blood > 0)
        {
            if (out.isEmpty())
            {
                // Nothing left to cut, but blood remains: release it all now.
                bloodOut = blood;
            }
            else
            {
                final int remaining = CarcassItem.getRemainingCount(carcass);
                bloodOut = remaining <= 0
                    ? blood
                    : Math.min(blood, Math.max(1, Math.round((float) blood / remaining)));
            }
            if (bloodOut > 0)
            {
                CarcassItem.setBlood(carcass, blood - bloodOut);
            }
        }

        if (CarcassItem.isEmpty(carcass))
        {
            input.set(0, ItemStack.EMPTY);
            updateFilledState();
        }
        else
        {
            resetProgress();
        }

        setChanged();
        return new ButcherResult(out, bloodOut);
    }

    public int getBlood()
    {
        return hasCarcass() ? CarcassItem.getBlood(getCarcass()) : 0;
    }

    /** One completed cut: the item that popped out and the blood that came with it. */
    public record ButcherResult(ItemStack item, int blood) {}

    public float getProgressFraction()
    {
        return totalProgress <= 0 ? 0.0f : 1.0f - (float) currentProgress / (float) totalProgress;
    }

    public int getRemainingCount()
    {
        return hasCarcass() ? CarcassItem.getRemainingCount(getCarcass()) : 0;
    }

    public ItemStack getNextItem()
    {
        return hasCarcass() ? CarcassItem.getNextItem(getCarcass()) : ItemStack.EMPTY;
    }

    private void updateFilledState()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (state.hasProperty(ButcherBlock.FILLED) && state.getValue(ButcherBlock.FILLED) != hasCarcass())
        {
            level.setBlock(worldPosition, state.setValue(ButcherBlock.FILLED, hasCarcass()), Block.UPDATE_CLIENTS);
        }
    }

    public ResourceLocation getDisplayedSpecies()
    {
        return displayedSpecies;
    }

    public boolean isDisplayedRotten()
    {
        return displayedRotten;
    }

    private void syncAppearance()
    {
        if (level == null || level.isClientSide) return;
        final ResourceLocation species = CarcassItem.getSpecies(getCarcass());
        final boolean rotten = hasCarcass() && CarcassItem.isRotten(getCarcass());
        if (!Objects.equals(species, displayedSpecies) || rotten != displayedRotten)
        {
            displayedSpecies = species;
            displayedRotten = rotten;
            final BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries)
    {
        final CompoundTag tag = new CompoundTag();
        final ResourceLocation species = CarcassItem.getSpecies(getCarcass());
        if (species != null) tag.putString("Species", species.toString());
        tag.putBoolean("Rotten", hasCarcass() && CarcassItem.isRotten(getCarcass()));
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
        displayedSpecies = tag.contains("Species") ? ResourceLocation.tryParse(tag.getString("Species")) : null;
        displayedRotten = tag.getBoolean("Rotten");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, input, registries);
        tag.putInt("CurrentProgress", currentProgress);
        tag.putInt("TotalProgress", totalProgress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        ContainerHelper.loadAllItems(tag, input, registries);
        if (hasCarcass())
        {
            CarcassItem.ensureAgingTrait(input.get(0));
        }
        cellarTrait = null;
        syncTimer = 0;
        currentProgress = tag.getInt("CurrentProgress");
        totalProgress = tag.getInt("TotalProgress");
        if (totalProgress <= 0 || currentProgress <= 0)
        {
            resetProgress();
        }
    }
}
