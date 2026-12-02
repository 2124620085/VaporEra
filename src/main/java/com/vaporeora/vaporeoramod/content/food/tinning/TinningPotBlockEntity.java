package com.vaporeora.vaporeoramod.content.food.tinning;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.blockentities.InventoryBlockEntity;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.common.component.heat.IHeat;
import net.dries007.tfc.common.component.heat.IHeatConsumer;
import net.dries007.tfc.common.fluids.TFCFluids;
import net.dries007.tfc.common.recipes.HeatingRecipe;
import net.dries007.tfc.util.Metal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A small crucible-like tin bath. Tin ingots sit in four input slots, heat up,
 * and melt into an internal 400 mB tank. The tank keeps its tin when the pot
 * cools (the metal is simply solid again); tinning is only allowed while the
 * pot is above tin's melting point.
 *
 * <p>There is no GUI. Right-clicking the block reads the status; right-clicking
 * with tin ingots inserts up to four; right-clicking with a can body consumes
 * {@code tinningPotTinPerCan} mB and returns a hot {@code tinned_can}. Holding
 * a vanilla brush in the main hand with a tinned can in the off hand and
 * right-clicking the pot starts the 32-tick wiping action.</p>
 */
public class TinningPotBlockEntity extends InventoryBlockEntity<ItemStackHandler> implements IHeatConsumer
{
    public static final int SLOTS = 4;
    private static final int TIN_MB_PER_INGOT = 100;
    private static final TagKey<Item> TIN_INGOTS = TagKey.create(Registries.ITEM,
        ResourceLocation.fromNamespaceAndPath("c", "ingots/tin"));

    private final FluidTank tank;
    private float temperature;
    private float externalTemperature;
    private int heatStabilityTicks;

    @Nullable
    private UUID wipingPlayer;
    private int wipeTicks;
    private int evaporationTicks;

    public TinningPotBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.TINNING_POT.get(), pos, state, defaultInventory(SLOTS), vaporeora.MODID);
        this.tank = new FluidTank(Config.TINNING_POT_CAPACITY.get(), fluid ->
            !fluid.isEmpty() && fluid.getFluid().isSame(TFCFluids.METALS.get(Metal.TIN).getSource()));
    }

    public static void serverTick(TinningPotBlockEntity pot)
    {
        if (!(pot.level instanceof ServerLevel serverLevel))
        {
            return;
        }
        pot.tickHeat();
        pot.tickMelting(serverLevel);
        pot.tickEvaporation(serverLevel);
        pot.tickWiping(serverLevel);
        if (serverLevel.getGameTime() % 10 == 0)
        {
            pot.markForSync();
        }
    }

    private void tickHeat()
    {
        if (heatStabilityTicks > 0)
        {
            heatStabilityTicks--;
        }
        else
        {
            externalTemperature = Math.max(0f, externalTemperature
                - (float) Config.TINNING_POT_COOL_RATE.get().doubleValue());
        }
        final float heatRate = (float) Config.TINNING_POT_HEAT_RATE.get().doubleValue();
        final float coolRate = (float) Config.TINNING_POT_COOL_RATE.get().doubleValue();
        temperature = Math.max(0f, HeatCapability.adjustTempTowards(temperature, externalTemperature, heatRate, coolRate));
    }

    /**
     * Heats each input item the same way a crucible does. Once the item reaches
     * its heating-recipe temperature (232°C for tin), it melts into the tank.
     * A full tank leaves the ingot hot but unmelted until tinning frees space.
     */
    private void tickMelting(ServerLevel serverLevel)
    {
        boolean changed = false;
        for (int i = 0; i < SLOTS; i++)
        {
            final ItemStack stack = inventory.getStackInSlot(i);
            if (stack.isEmpty())
            {
                continue;
            }
            final HeatingRecipe recipe = HeatingRecipe.getRecipe(stack);
            if (recipe == null)
            {
                continue;
            }
            final @Nullable IHeat heat = HeatCapability.get(stack);
            if (heat == null)
            {
                continue;
            }
            HeatCapability.addTemp(heat, temperature, 2f + temperature * 0.0025f);
            if (!recipe.isValidTemperature(heat.getTemperature()))
            {
                continue;
            }
            final FluidStack fluid = recipe.assembleFluid(stack);
            if (fluid.isEmpty() || tank.getFluidAmount() + fluid.getAmount() > tank.getCapacity())
            {
                continue;
            }
            if (tank.fill(fluid, IFluidHandler.FluidAction.EXECUTE) <= 0)
            {
                continue;
            }
            stack.shrink(1);
            if (stack.isEmpty())
            {
                inventory.setStackInSlot(i, ItemStack.EMPTY);
            }
            changed = true;
            serverLevel.sendParticles(ParticleTypes.SMOKE,
                worldPosition.getX() + 0.5, worldPosition.getY() + 0.4, worldPosition.getZ() + 0.5,
                2, 0.1, 0.05, 0.1, 0.01);
            serverLevel.playSound(null, worldPosition, SoundEvents.LAVA_EXTINGUISH,
                SoundSource.BLOCKS, 0.35f, 1.25f);
        }
        if (changed)
        {
            markForSync();
        }
    }

    public boolean isTinIngot(ItemStack stack)
    {
        return stack.is(TIN_INGOTS);
    }

    /**
     * Above the evaporation temperature, molten tin is slowly lost as smoke.
     * The player can stop the loss by lowering the hot blast stove valve; the
     * counter resets when the pot is back in the safe range or the tank is
     * empty.
     */
    private void tickEvaporation(ServerLevel serverLevel)
    {
        if (temperature <= Config.TINNING_POT_EVAPORATION_TEMPERATURE.get().floatValue()
            || tank.getFluidAmount() <= 0)
        {
            evaporationTicks = 0;
            return;
        }
        if (++evaporationTicks < Config.TINNING_POT_EVAPORATION_TICKS_PER_MB.get())
        {
            return;
        }
        evaporationTicks = 0;
        tank.drain(1, IFluidHandler.FluidAction.EXECUTE);
        serverLevel.sendParticles(ParticleTypes.SMOKE,
            worldPosition.getX() + 0.5, worldPosition.getY() + 0.55, worldPosition.getZ() + 0.5,
            2, 0.08, 0.05, 0.08, 0.01);
        if (serverLevel.getGameTime() % 20 == 0)
        {
            serverLevel.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH,
                SoundSource.BLOCKS, 0.35f, 1.4f);
        }
    }

    /**
     * Inserts as many tin ingots from the held stack as the four slots and the
     * remaining tank capacity allow. One right-click can therefore insert up
     * to four ingots.
     */
    public boolean insertTin(ItemStack stack, Player player)
    {
        if (!stack.is(TIN_INGOTS))
        {
            return false;
        }
        int freeSlots = 0;
        for (int i = 0; i < SLOTS; i++)
        {
            if (inventory.getStackInSlot(i).isEmpty())
            {
                freeSlots++;
            }
        }
        if (freeSlots <= 0)
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.tinning_pot.full"), true);
            return false;
        }
        final int availableMb = tank.getCapacity() - tank.getFluidAmount() - countInputs() * TIN_MB_PER_INGOT;
        final int toInsert = Math.min(stack.getCount(), Math.min(freeSlots, availableMb / TIN_MB_PER_INGOT));
        if (toInsert <= 0)
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.tinning_pot.full"), true);
            return false;
        }
        int inserted = 0;
        for (int i = 0; i < SLOTS && inserted < toInsert; i++)
        {
            if (inventory.getStackInSlot(i).isEmpty())
            {
                inventory.setStackInSlot(i, stack.copyWithCount(1));
                stack.shrink(1);
                inserted++;
            }
        }
        player.displayClientMessage(Component.translatable("message.vaporeora.tinning_pot.inserted", inserted), true);
        level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4f, 0.9f);
        markForSync();
        return true;
    }

    /**
     * Converts one can body into a hot tinned can. The 10 mB of tin is only
     * consumed when the pot is hot enough and has enough molten tin.
     */
    public boolean tinCan(ItemStack stack, Player player)
    {
        if (stack.isEmpty() || !stack.is(ModItems.CAN_BODY.get()))
        {
            return false;
        }
        if (temperature < Config.TINNING_POT_MELT_TEMPERATURE.get().floatValue())
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.tinning_pot.too_cold"), true);
            return false;
        }
        final int cost = Config.TINNING_POT_TIN_PER_CAN.get();
        if (tank.getFluidAmount() < cost)
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.tinning_pot.no_tin", cost), true);
            return false;
        }
        tank.drain(cost, IFluidHandler.FluidAction.EXECUTE);
        stack.shrink(1);
        final ItemStack tinned = new ItemStack(ModItems.TINNED_CAN.get());
        HeatCapability.setTemperature(tinned, temperature);
        player.getInventory().placeItemBackInInventory(tinned);
        player.displayClientMessage(Component.translatable("message.vaporeora.tinning_pot.tinned"), true);
        if (level instanceof ServerLevel serverLevel)
        {
            serverLevel.sendParticles(ParticleTypes.SMOKE,
                worldPosition.getX() + 0.5, worldPosition.getY() + 0.4, worldPosition.getZ() + 0.5,
                4, 0.12, 0.06, 0.12, 0.01);
            serverLevel.playSound(null, worldPosition, SoundEvents.LAVA_EXTINGUISH,
                SoundSource.BLOCKS, 0.5f, 1.4f);
        }
        markForSync();
        return true;
    }

    public void showStatus(Player player)
    {
        final float melt = Config.TINNING_POT_MELT_TEMPERATURE.get().floatValue();
        final float evaporate = Config.TINNING_POT_EVAPORATION_TEMPERATURE.get().floatValue();
        final Component state;
        if (temperature < melt)
        {
            state = Component.translatable("message.vaporeora.tinning_pot.cold");
        }
        else if (tank.getFluidAmount() > 0 && temperature > evaporate)
        {
            state = Component.translatable("message.vaporeora.tinning_pot.evaporating");
        }
        else
        {
            state = Component.translatable("message.vaporeora.tinning_pot.ready");
        }
        player.displayClientMessage(Component.translatable("message.vaporeora.tinning_pot.status",
            tank.getFluidAmount(), tank.getCapacity(), state, countInputs()), true);
    }

    public int countInputs()
    {
        int count = 0;
        for (int i = 0; i < SLOTS; i++)
        {
            if (!inventory.getStackInSlot(i).isEmpty())
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Starts the brush interaction. Only one player may use the pot at a time.
     */
    public boolean startWiping(Player player)
    {
        if (wipingPlayer != null && !wipingPlayer.equals(player.getUUID()))
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.tinning_pot.busy"), true);
            return false;
        }
        wipingPlayer = player.getUUID();
        wipeTicks = 0;
        setChanged();
        return true;
    }

    private void tickWiping(ServerLevel serverLevel)
    {
        if (wipingPlayer == null)
        {
            return;
        }
        final @Nullable ServerPlayer player = serverLevel.getServer().getPlayerList().getPlayer(wipingPlayer);
        if (player == null || !isValidWiping(player))
        {
            cancelWiping(player);
            return;
        }

        final ItemStack can = player.getOffhandItem();
        wipeTicks++;
        serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, can),
            worldPosition.getX() + 0.5, worldPosition.getY() + 0.55, worldPosition.getZ() + 0.5,
            1, 0.08, 0.04, 0.08, 0.01);
        if (wipeTicks >= 6 && (wipeTicks - 6) % 7 == 0)
        {
            serverLevel.playSound(null, worldPosition, SoundEvents.BRUSH_SAND,
                SoundSource.BLOCKS, 0.7f, 0.9f + serverLevel.random.nextFloat() * 0.2f);
        }
        if (wipeTicks >= Config.TINNING_POT_WIPE_TICKS.get())
        {
            finishWiping(player);
        }
    }

    private boolean isValidWiping(@Nullable ServerPlayer player)
    {
        if (player == null || !player.isAlive() || player.isSpectator() || !player.isUsingItem())
        {
            return false;
        }
        if (!player.getUseItem().is(Items.BRUSH) || player.getUsedItemHand() != InteractionHand.MAIN_HAND)
        {
            return false;
        }
        if (!player.getOffhandItem().is(ModItems.TINNED_CAN.get()))
        {
            return false;
        }
        if (player.distanceToSqr(Vec3.atCenterOf(worldPosition)) > 20.0)
        {
            return false;
        }
        final HitResult hit = player.pick(4.5, 0, false);
        return hit.getType() == HitResult.Type.BLOCK
            && ((BlockHitResult) hit).getBlockPos().equals(worldPosition);
    }

    private void finishWiping(ServerPlayer player)
    {
        final ItemStack offhand = player.getOffhandItem();
        if (!offhand.is(ModItems.TINNED_CAN.get()))
        {
            cancelWiping(player);
            return;
        }
        offhand.shrink(1);
        // The wiped can goes back into the backpack, as requested; the off hand
        // is left empty so the player can move the next tinned can there.
        player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.EMPTY_CAN.get()));

        final ItemStack brush = player.getMainHandItem();
        if (brush.is(Items.BRUSH))
        {
            brush.hurtAndBreak(Config.TINNING_POT_BRUSH_DAMAGE.get(), player,
                LivingEntity.getSlotForHand(InteractionHand.MAIN_HAND));
        }
        player.stopUsingItem();
        if (level instanceof ServerLevel serverLevel)
        {
            serverLevel.playSound(null, worldPosition, SoundEvents.BRUSH_SAND_COMPLETED,
                SoundSource.BLOCKS, 0.7f, 1.0f);
            serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModItems.EMPTY_CAN.get())),
                worldPosition.getX() + 0.5, worldPosition.getY() + 0.55, worldPosition.getZ() + 0.5,
                6, 0.12, 0.06, 0.12, 0.02);
        }
        player.displayClientMessage(Component.translatable("message.vaporeora.tinning_pot.wiped"), true);
        wipingPlayer = null;
        wipeTicks = 0;
        markForSync();
    }

    private void cancelWiping(@Nullable ServerPlayer player)
    {
        if (player != null)
        {
            player.stopUsingItem();
        }
        wipingPlayer = null;
        wipeTicks = 0;
        setChanged();
    }

    public FluidStack getFluid()
    {
        return tank.getFluid();
    }

    public int getCapacity()
    {
        return tank.getCapacity();
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack)
    {
        return stack.is(TIN_INGOTS);
    }

    @Override
    public int getSlotStackLimit(int slot)
    {
        return 1;
    }

    @Override
    public float getTemperature()
    {
        return temperature;
    }

    @Override
    public void setTemperature(float temperature)
    {
        externalTemperature = Math.max(0f, temperature);
        heatStabilityTicks = 5;
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider provider)
    {
        super.saveAdditional(tag, provider);
        tag.putFloat("Temperature", temperature);
        tag.putFloat("ExternalTemperature", externalTemperature);
        tag.put("Tank", tank.writeToNBT(provider, new CompoundTag()));
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider provider)
    {
        super.loadAdditional(tag, provider);
        temperature = Math.max(0f, tag.getFloat("Temperature"));
        externalTemperature = Math.max(0f, tag.getFloat("ExternalTemperature"));
        tank.readFromNBT(provider, tag.getCompound("Tank"));
    }
}
