package com.vaporeora.vaporeoramod.content.sawmill;

import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModRecipeTypes;
import com.vaporeora.vaporeoramod.recipe.SawmillRecipe;
import net.dries007.tfc.common.blockentities.rotation.RotationSinkBlockEntity;
import net.dries007.tfc.util.rotation.NetworkAction;
import net.dries007.tfc.util.rotation.Node;
import net.dries007.tfc.util.rotation.Rotation;
import net.dries007.tfc.util.rotation.SinkNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

public class SawmillBlockEntity extends BlockEntity implements RotationSinkBlockEntity
{
    public static final int INPUT = 0;
    public static final int BLADE = 1;
    public static final int OUTPUT = 2;
    private static final int INPUT_LIMIT = 8;
    private final SinkNode node;
    private boolean registered;
    private int progress;
    private String activeRecipe = "";
    private boolean working;
    private int visualProgress;
    private int visualDuration;
    private long visualTick;
    private final RecipeManager.CachedCheck<SingleRecipeInput, SawmillRecipe> recipes =
        RecipeManager.createCheck(ModRecipeTypes.SAWMILL.get());
    private final ItemStackHandler inventory = new ItemStackHandler(3)
    {
        @Override
        public int getSlotLimit(int slot)
        {
            return slot == BLADE ? 1 : slot == INPUT ? INPUT_LIMIT : 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            return slot == BLADE ? stack.is(ModItems.SAWMILL_BLADE.get()) : slot == INPUT && findRecipe(stack) != null;
        }

        @Override
        protected void onContentsChanged(int slot)
        {
            setChanged();
            if (level instanceof ServerLevel)
            {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    };
    private final IItemHandler feed = automation(INPUT);
    private final IItemHandler drain = automation(OUTPUT);

    public SawmillBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.SAWMILL.get(), pos, state);
        node = new SinkNode(pos, state.getValue(SawmillBlock.FACING).getOpposite()) {};
    }

    @Override
    public Node getRotationNode()
    {
        return node;
    }

    public boolean isRotating()
    {
        Rotation rotation = node.rotation();
        return rotation != null && rotation.positiveSpeed() > 0;
    }

    public void serverTick()
    {
        if (!(level instanceof ServerLevel server))
        {
            return;
        }
        BlockState state = getBlockState();
        boolean rotating = isRotating();
        if (state.getValue(SawmillBlock.POWERED) != rotating)
        {
            level.setBlock(worldPosition, state.setValue(SawmillBlock.POWERED, rotating), Block.UPDATE_CLIENTS);
        }
        ItemStack blade = inventory.getStackInSlot(BLADE);
        RecipeHolder<SawmillRecipe> recipe = findRecipe(inventory.getStackInSlot(INPUT));
        if (blade.isEmpty() || recipe == null)
        {
            setWorking(false, 0);
            resetProgress();
            return;
        }
        String recipeId = recipe.id().toString();
        if (!activeRecipe.equals(recipeId))
        {
            resetProgress();
        }
        ItemStack result = recipe.value().getResultItem(server.registryAccess());
        if (!rotating || !canStore(result))
        {
            setWorking(false, recipe.value().duration());
            return;
        }
        activeRecipe = recipeId;
        setWorking(true, recipe.value().duration());
        if (++progress < recipe.value().duration())
        {
            setChanged();
            return;
        }
        resetProgress();
        setWorking(false, 0);
        inventory.extractItem(INPUT, 1, false);
        ItemStack stored = inventory.getStackInSlot(OUTPUT);
        inventory.setStackInSlot(OUTPUT, result.copyWithCount(result.getCount() + stored.getCount()));
        ItemStack worn = blade.copy();
        worn.hurtAndBreak(1, server, null, item -> {});
        inventory.setStackInSlot(BLADE, worn.isEmpty() ? ItemStack.EMPTY : worn);
        SawmillResidue.scatter(server, worldPosition, recipe.value().residue().copy());
        server.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.WOOD_BREAK,
            net.minecraft.sounds.SoundSource.BLOCKS, 0.35f, 1.2f);
    }

    private boolean canStore(ItemStack result)
    {
        ItemStack stored = inventory.getStackInSlot(OUTPUT);
        return !result.isEmpty() && (stored.isEmpty() || ItemStack.isSameItemSameComponents(stored, result))
            && stored.getCount() + result.getCount() <= Math.min(result.getMaxStackSize(), inventory.getSlotLimit(OUTPUT));
    }

    @Nullable
    private RecipeHolder<SawmillRecipe> findRecipe(ItemStack stack)
    {
        return stack.isEmpty() || !(level instanceof ServerLevel server) ? null
            : recipes.getRecipeFor(new SingleRecipeInput(stack), server).orElse(null);
    }

    private void resetProgress()
    {
        if (progress != 0 || !activeRecipe.isEmpty())
        {
            progress = 0;
            activeRecipe = "";
            setChanged();
            syncVisual();
        }
    }

    private void setWorking(boolean value, int duration)
    {
        if (working != value || visualDuration != duration)
        {
            working = value;
            visualDuration = duration;
            syncVisual();
        }
    }

    private void syncVisual()
    {
        if (level instanceof ServerLevel)
        {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public float visualProgress(float partialTick)
    {
        if (level == null || visualDuration <= 0) return 0f;
        float elapsed = working ? Math.max(0f, level.getGameTime() - visualTick + partialTick) : 0f;
        return Math.min(1f, (visualProgress + elapsed) / visualDuration);
    }

    public ItemStack visibleStack(int slot)
    {
        return inventory.getStackInSlot(slot);
    }

    public ItemStack insert(int slot, ItemStack stack)
    {
        return inventory.insertItem(slot, stack, false);
    }

    public ItemStack take(int slot)
    {
        ItemStack removed = inventory.extractItem(slot, 64, false);
        if (!removed.isEmpty() && slot != OUTPUT)
        {
            resetProgress();
        }
        return removed;
    }

    public String status()
    {
        if (!isRotating()) return "stopped";
        if (inventory.getStackInSlot(BLADE).isEmpty()) return "no_blade";
        RecipeHolder<SawmillRecipe> recipe = findRecipe(inventory.getStackInSlot(INPUT));
        if (recipe == null || level == null) return "no_input";
        return canStore(recipe.value().getResultItem(level.registryAccess())) ? "cutting" : "blocked";
    }

    @Nullable
    public IItemHandler automationFor(@Nullable Direction side)
    {
        if (side == Direction.DOWN) return drain;
        return side != null && side.getAxis().isHorizontal() && side != getBlockState().getValue(SawmillBlock.FACING).getOpposite()
            ? feed : null;
    }

    private IItemHandler automation(int slot)
    {
        return new IItemHandler()
        {
            @Override
            public int getSlots() { return 1; }

            @Override
            public ItemStack getStackInSlot(int index) { return index == 0 ? inventory.getStackInSlot(slot).copy() : ItemStack.EMPTY; }

            @Override
            public ItemStack insertItem(int index, ItemStack stack, boolean simulate)
            {
                return index == 0 && slot == INPUT ? inventory.insertItem(slot, stack, simulate) : stack;
            }

            @Override
            public ItemStack extractItem(int index, int amount, boolean simulate)
            {
                return index == 0 && slot == OUTPUT ? inventory.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
            }

            @Override
            public int getSlotLimit(int index) { return index == 0 ? inventory.getSlotLimit(slot) : 0; }

            @Override
            public boolean isItemValid(int index, ItemStack stack)
            {
                return index == 0 && slot == INPUT && inventory.isItemValid(slot, stack);
            }
        };
    }

    public void dropContents(ServerLevel server)
    {
        for (int slot = 0; slot < inventory.getSlots(); slot++)
        {
            Block.popResource(server, worldPosition, take(slot));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries)
    {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.putBoolean("VisualWorking", working);
        tag.putInt("VisualDuration", visualDuration);
        tag.putLong("VisualTick", level == null ? 0L : level.getGameTime());
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket()
    {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.put("Inventory", inventory.serializeNBT(registries));
        tag.putInt("Progress", progress);
        tag.putString("ActiveRecipe", activeRecipe);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        if (tag.contains("Inventory"))
        {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        }
        progress = Math.max(0, tag.getInt("Progress"));
        activeRecipe = tag.getString("ActiveRecipe");
        working = tag.getBoolean("VisualWorking");
        visualProgress = progress;
        visualDuration = tag.getInt("VisualDuration");
        visualTick = tag.getLong("VisualTick");
    }

    @Override
    public void onLoad()
    {
        super.onLoad();
        if (!registered && level != null && !level.isClientSide)
        {
            performNetworkAction(NetworkAction.ADD);
            registered = true;
        }
    }

    @Override
    public void onChunkUnloaded()
    {
        unregister();
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved()
    {
        unregister();
        super.setRemoved();
    }

    private void unregister()
    {
        if (registered)
        {
            performNetworkAction(NetworkAction.REMOVE);
            registered = false;
        }
    }
}
