package com.vaporeora.vaporeoramod.content.crucible;

import com.vaporeora.vaporeoramod.network.CrucibleCompositionPacket;
import com.vaporeora.vaporeoramod.registry.ModMenus;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.network.PacketDistributor;

public final class LargeCrucibleMenu extends AbstractContainerMenu
{
    private static final int INPUTS = 27;
    private static final int PLAYER_START = INPUTS + 1;
    public static final int LINING_X = 198;
    public static final int LINING_Y = 160;
    private final LargeCrucibleBlockEntity crucible;
    private final Player player;
    private final DataSlot temperature = DataSlot.standalone();
    private CompoundTag composition = new CompoundTag();

    public LargeCrucibleMenu(int id, Inventory inventory, FriendlyByteBuf buffer)
    {
        this(id, inventory, inventory.player.level().getBlockEntity(buffer.readBlockPos()) instanceof LargeCrucibleBlockEntity owner ? owner : null);
    }

    public LargeCrucibleMenu(int id, Inventory inventory, LargeCrucibleBlockEntity crucible)
    {
        super(ModMenus.LARGE_CRUCIBLE.get(), id);
        this.player = inventory.player;
        this.crucible = crucible;
        final boolean client = player.level().isClientSide;
        final ItemStackHandler inputs = new ItemStackHandler(client || crucible == null
            ? net.minecraft.core.NonNullList.withSize(INPUTS, ItemStack.EMPTY) : crucible.charge().inputs())
        {
            @Override public int getSlotLimit(int slot) { return 1; }
            @Override public boolean isItemValid(int slot, ItemStack stack)
            {
                return client ? LargeCrucibleCharge.isCharge(stack)
                    : crucible != null && crucible.canLoad() && crucible.charge().canPlace(slot, stack);
            }
            @Override protected void onContentsChanged(int slot)
            {
                if (!client && crucible != null) crucible.setChanged();
            }
        };
        for (int slot = 0; slot < INPUTS; slot++)
            addSlot(new SlotItemHandler(inputs, slot, 28 + slot % 9 * 18, 25 + slot / 9 * 18));
        addSlot(new SlotItemHandler(client || crucible == null ? new ItemStackHandler(1) : crucible.lining(), 0, LINING_X, LINING_Y)
        {
            @Override public int getMaxStackSize() { return 1; }
            @Override public int getMaxStackSize(ItemStack stack) { return 1; }
            @Override public boolean mayPlace(ItemStack stack)
            {
                return stack.getItem() instanceof com.vaporeora.vaporeoramod.content.steelmaking.ConverterLiningItem;
            }
        });
        for (int slot = 0; slot < 27; slot++)
            addSlot(new Slot(inventory, slot + 9, 28 + slot % 9 * 18, 104 + slot / 9 * 18));
        for (int slot = 0; slot < 9; slot++) addSlot(new Slot(inventory, slot, 28 + slot * 18, 162));
        addDataSlot(temperature);
    }

    @Override public boolean stillValid(Player player)
    {
        return crucible != null && player.level().getBlockEntity(crucible.getBlockPos()) == crucible
            && crucible.getBlockState().getValue(LargeCrucibleBlock.FORMED)
            && player.distanceToSqr(crucible.getBlockPos().getCenter()) <= 64;
    }

    @Override public ItemStack quickMoveStack(Player player, int index)
    {
        final Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        final ItemStack stack = slot.getItem();
        final ItemStack original = stack.copy();
        if (!(index < PLAYER_START ? moveItemStackTo(stack, PLAYER_START, slots.size(), true)
            : slots.get(INPUTS).mayPlace(stack) ? moveItemStackTo(stack, INPUTS, PLAYER_START, false)
            : moveItemStackTo(stack, 0, INPUTS, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }

    @Override public void broadcastChanges()
    {
        if (crucible != null && player instanceof ServerPlayer server)
        {
            temperature.set(Math.round(crucible.getTemperature()));
            final CompoundTag next = crucible.charge().composition();
            final var result = crucible.charge().result(player.level());
            if (!result.isEmpty()) next.putString("result", net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(result.getFluid()).toString());
            if (!next.equals(composition))
            {
                composition = next;
                PacketDistributor.sendToPlayer(server, new CrucibleCompositionPacket(containerId, next));
            }
        }
        super.broadcastChanges();
    }

    public int temperature() { return temperature.get(); }
    public CompoundTag composition() { return composition; }
    public void updateComposition(CompoundTag composition) { this.composition = composition; }
}
