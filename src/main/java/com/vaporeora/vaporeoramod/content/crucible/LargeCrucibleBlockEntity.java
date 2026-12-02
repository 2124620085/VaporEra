package com.vaporeora.vaporeoramod.content.crucible;

import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.content.hotblast.HotBlastStoveBlockEntity;
import com.vaporeora.vaporeoramod.content.steelmaking.ConverterLiningTier;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.Block;
import net.dries007.tfc.common.component.mold.IMold;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class LargeCrucibleBlockEntity extends BlockEntity
{
    public static final int VISUAL_CAPACITY = 16_000;
    private static final float HEATING_PER_TICK = 1.5f;
    private static final float AIR_HEAT_BONUS = 200f;
    private static final float MIN_BOOST_SUPPLY = 800f;
    private static final int MAX_AIR_TICKS = 200;
    private static final int OVERLOAD_GRACE_TICKS = 100;
    private static final int OVERLOAD_COOLDOWN_TICKS = 40;
    private static final float COOLING_OPEN_PER_TICK = 0.35f;
    private static final float COOLING_CLOSED_PER_TICK = 0.15f;
    private static final TagKey<Item> WET_CHARGE = TagKey.create(Registries.ITEM,
        ResourceLocation.fromNamespaceAndPath("vaporeora", "large_crucible_wet_charge"));
    private static final TagKey<Item> INSULATING = TagKey.create(Registries.ITEM,
        ResourceLocation.fromNamespaceAndPath("tfchotornot", "insulating"));
    private int steamCooldown;
    private float temperature;
    private final LargeCrucibleCharge charge = new LargeCrucibleCharge();
    private FluidStack visualFluid = FluidStack.EMPTY;
    private FluidStack visualOutflow = FluidStack.EMPTY;
    private boolean draining;
    private int airTicks;
    private boolean liningCharged;
    private final ItemStackHandler lining = new ItemStackHandler(1)
    {
        @Override public int getSlotLimit(int slot) { return 1; }
        @Override public boolean isItemValid(int slot, ItemStack stack)
        {
            return ConverterLiningTier.fromStack(stack) != ConverterLiningTier.NONE;
        }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    private int overloadTicks;
    private int overloadCooldown;
    private float lidProgress = -1;
    private float previousLidProgress;

    public LargeCrucibleBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.LARGE_CRUCIBLE.get(), pos, state);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, LargeCrucibleBlockEntity crucible)
    {
        if (Math.floorMod(level.getGameTime() + pos.asLong(), 10) == 0)
        {
            LargeCrucibleStructure.check(level, pos, state);
        }
        crucible.tickTemperature();
        if (crucible.steamCooldown > 0) crucible.steamCooldown--;
        if (crucible.getBlockState().getValue(LargeCrucibleBlock.FORMED))
        {
            if (Math.floorMod(level.getGameTime() + pos.asLong(), 20) == 0) crucible.checkRain();
            if (!crucible.lining.getStackInSlot(0).isEmpty() && crucible.charge.tick(level, pos, crucible.temperature))
            {
                crucible.liningCharged = false;
                crucible.setChanged();
            }
            crucible.tickOverflow();
        }
        crucible.tickDrain();
        crucible.syncContents();
    }

    static boolean isWetCharge(ItemStack stack)
    {
        return stack.is(WET_CHARGE);
    }

    int acceptWetCharge()
    {
        if (!(level instanceof ServerLevel server) || draining || !canSteam()) return 0;
        releaseSteam(server, steamMouth());
        return 1;
    }

    private void checkRain()
    {
        if (!(level instanceof ServerLevel server) || !canSteam()) return;
        final BlockPos mouth = steamMouth();
        if (server.isRainingAt(mouth) && (server.isThundering() || server.getRandom().nextFloat() < 0.2f))
        {
            releaseSteam(server, mouth);
        }
    }

    private boolean canSteam()
    {
        final BlockState state = getBlockState();
        return state.getValue(LargeCrucibleBlock.FORMED) && !state.getValue(LargeCrucibleBlock.LID_CLOSED)
            && steamCooldown == 0 && temperature >= 480f;
    }

    private BlockPos steamMouth()
    {
        return worldPosition.relative(getBlockState().getValue(LargeCrucibleBlock.FACING).getOpposite()).above(3);
    }

    private void releaseSteam(ServerLevel server, BlockPos mouth)
    {
        steamCooldown = 20;
        server.sendParticles(ParticleTypes.CLOUD, mouth.getX() + 0.5, mouth.getY(), mouth.getZ() + 0.5,
            24, 0.52, 0.55, 0.52, 0.04);
        final AABB plume = new AABB(mouth).inflate(1.0, 0, 1.0).expandTowards(0, 1.0, 0);
        for (LivingEntity entity : server.getEntitiesOfClass(LivingEntity.class, plume, LivingEntity::isAlive))
        {
            entity.hurt(server.damageSources().hotFloor(), 4f);
        }
    }

    private BlockPos receiverPos()
    {
        return worldPosition.relative(getBlockState().getValue(LargeCrucibleBlock.FACING));
    }

    String toggleDrain()
    {
        if (draining)
        {
            draining = false;
            return "message.vaporeora.large_crucible.drain_stop";
        }
        if (level == null) return "message.vaporeora.large_crucible.tap_blocked";
        if (!canOutputWithLining()) return "message.vaporeora.large_crucible.no_lining";
        final var receiver = LargeCrucibleStructure.receiver(level, receiverPos());
        if (charge.transfer(level, receiver, temperature, 16, true).isEmpty())
        {
            if (!isReceiverFull(receiver)) return "message.vaporeora.large_crucible.tap_blocked";
            splashAt(receiverPos().above());
            return "message.vaporeora.large_crucible.receiver_full";
        }
        draining = true;
        return "message.vaporeora.large_crucible.drain_start";
    }

    private void tickDrain()
    {
        FluidStack transferred = FluidStack.EMPTY;
        if (draining && canOutputWithLining() && getBlockState().getValue(LargeCrucibleBlock.FORMED))
        {
            final var receiver = LargeCrucibleStructure.receiver(level, receiverPos());
            transferred = charge.transfer(level, receiver, temperature, 16, false);
            if (!transferred.isEmpty()) onMetalOutput();
            else if (isReceiverFull(receiver)) splashAt(receiverPos().above());
        }
        if (transferred.isEmpty()) draining = false;
        final FluidStack next = transferred.isEmpty() ? FluidStack.EMPTY : transferred.copyWithAmount(1);
        if (!FluidStack.matches(next, visualOutflow))
        {
            visualOutflow = next;
            publishVisuals();
        }
    }

    private boolean isReceiverFull(IFluidHandler receiver)
    {
        if (receiver == null) return false;
        final FluidStack metal = charge.available(level, temperature);
        if (metal.isEmpty()) return false;
        for (int tank = 0; tank < receiver.getTanks(); tank++)
        {
            final FluidStack held = receiver.getFluidInTank(tank);
            if (FluidStack.isSameFluidSameComponents(held, metal) && held.getAmount() >= receiver.getTankCapacity(tank)) return true;
        }
        return false;
    }

    private void tickOverflow()
    {
        if (overloadCooldown > 0) { overloadCooldown--; setChanged(); }
        final boolean closed = getBlockState().getValue(LargeCrucibleBlock.LID_CLOSED);

        final FluidStack contents = charge.result(level);
        if (closed || contents.getAmount() < VISUAL_CAPACITY || !charge.isLiquid(contents, temperature))
        {
            if (overloadTicks != 0) { overloadTicks = 0; setChanged(); }
            return;
        }
        if (overloadTicks < OVERLOAD_GRACE_TICKS) { overloadTicks++; setChanged(); }
        if (overloadTicks >= OVERLOAD_GRACE_TICKS) splashAt(steamMouth());
    }

    private void onMetalOutput()
    {
        if (!liningCharged)
        {
            final ItemStack stack = lining.getStackInSlot(0);
            if (stack.isDamageableItem())
            {
                final int damage = stack.getDamageValue() + 1;
                if (damage >= stack.getMaxDamage()) lining.setStackInSlot(0, ItemStack.EMPTY);
                else stack.setDamageValue(damage);
            }
            liningCharged = true;
        }
        setChanged();
    }

    ItemStackHandler lining() { return lining; }

    private boolean canOutputWithLining() { return liningCharged || !lining.getStackInSlot(0).isEmpty(); }

    void dropLining(BlockPos pos)
    {
        final ItemStack stack = lining.extractItem(0, 1, false);
        if (level != null && !stack.isEmpty()) Block.popResource(level, pos, stack);
    }

    private void splashAt(BlockPos pos)
    {
        if (overloadCooldown == 0 && level instanceof ServerLevel server)
        {
            overloadCooldown = OVERLOAD_COOLDOWN_TICKS;
            emitSplash(server, pos);
            setChanged();
        }
    }

    private static void emitSplash(ServerLevel server, BlockPos pos)
    {
        server.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
            36, 0.85, 0.45, 0.85, 0.06);
        final AABB splash = new AABB(pos).inflate(1.0, 0.5, 1.0);
        for (LivingEntity entity : server.getEntitiesOfClass(LivingEntity.class, splash, LivingEntity::isAlive))
            entity.hurt(server.damageSources().hotFloor(), 5f);
    }

    LargeCrucibleCharge charge() { return charge; }

    boolean canLoad() { return !draining && !getBlockState().getValue(LargeCrucibleBlock.LID_CLOSED); }

    int returnInputs(BlockPos pos)
    {
        if (level == null) return 0;
        final int returned = charge.returnInputs(level, pos);
        if (returned > 0) setChanged();
        return returned;
    }

    boolean tap(IMold mold)
    {
        if (level == null || draining || !canOutputWithLining() || charge.tap(level, mold, temperature).isEmpty()) return false;
        onMetalOutput();
        syncContents();
        return true;
    }

    private void syncContents()
    {
        if (level == null) return;
        final FluidStack result = charge.result(level);
        final FluidStack liquid = charge.isLiquid(result, temperature) ? result : FluidStack.EMPTY;
        if (!FluidStack.matches(visualFluid, liquid))
        {
            visualFluid = liquid.copy();
            publishVisuals();
        }
    }

    private void publishVisuals()
    {
        final BlockState state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
    }

    private void tickTemperature()
    {
        final BlockState state = getBlockState();
        final HotBlastStoveBlockEntity stove = getSupplyStove();
        final float supply = getSupplyTemperature(stove);
        final int deliveredAirTicks = stove == null ? 0 : stove.getDeliveredAirTicks();
        final float target = Math.max(airTicks, deliveredAirTicks) > 0 && supply >= MIN_BOOST_SUPPLY
            ? supply + AIR_HEAT_BONUS : supply;
        if (airTicks > 0) airTicks--;
        final float cooling = state.getValue(LargeCrucibleBlock.FORMED) && state.getValue(LargeCrucibleBlock.LID_CLOSED)
            ? COOLING_CLOSED_PER_TICK : COOLING_OPEN_PER_TICK;
        final float updated = temperature < target
            ? Math.min(target, temperature + HEATING_PER_TICK)
            : Math.max(target, temperature - cooling);
        if (updated != temperature)
        {
            temperature = updated;
            setChanged();
        }
    }

    void intakeAir(int amount)
    {
        airTicks = Math.max(airTicks, Mth.clamp(amount, 0, MAX_AIR_TICKS));
    }

    float getSupplyTemperature()
    {
        return getSupplyTemperature(getSupplyStove());
    }

    private static float getSupplyTemperature(@Nullable HotBlastStoveBlockEntity stove)
    {
        final float supply = stove == null ? 0 : stove.getTemperature();
        return Float.isFinite(supply) ? Math.max(0, supply) : 0;
    }

    @Nullable
    private HotBlastStoveBlockEntity getSupplyStove()
    {
        final BlockState state = getBlockState();
        if (level == null || !state.getValue(LargeCrucibleBlock.FORMED)) return null;
        final Direction front = state.getValue(LargeCrucibleBlock.FACING);
        final BlockPos port = LargeCrucibleStructure.heatPort(worldPosition, front);
        final BlockPos source = port.relative(front.getClockWise());
        if (!level.hasChunkAt(port) || !level.hasChunkAt(source)) return null;
        final BlockState portState = level.getBlockState(port);
        if (!portState.is(ModBlocks.LARGE_CRUCIBLE_CASING.get()) || !portState.getValue(LargeCrucibleBlock.FORMED)) return null;
        return level.getBlockEntity(source) instanceof HotBlastStoveBlockEntity stove ? stove : null;
    }

    float getTemperature()
    {
        return temperature;
    }

    void burnOnContact(Player player)
    {
        if (level instanceof ServerLevel server && temperature >= 480f && !player.isCreative() && !player.isSpectator()
            && !player.getMainHandItem().is(INSULATING) && !player.getOffhandItem().is(INSULATING))
            player.hurt(server.damageSources().hotFloor(), 2f);
    }

    static void burnOnHotSurface(Level level, BlockPos pos, net.minecraft.world.entity.Entity entity)
    {
        if (level.isClientSide || !(entity instanceof Player player)) return;
        final BlockPos owner = LargeCrucibleStructure.findLidController(level, pos);
        if (owner != null && level.getBlockEntity(owner) instanceof LargeCrucibleBlockEntity crucible)
            crucible.burnOnContact(player);
    }

    Component status(Component heat)
    {
        final FluidStack contents = charge.result(level);
        final Component metal = contents.isEmpty() ? Component.translatable("message.vaporeora.large_crucible.empty")
            : contents.getFluid().getFluidType().getDescription();
        return Component.translatable("message.vaporeora.large_crucible.status", heat, metal, contents.getAmount(), charge.pendingCount())
            .append(Component.literal(" | ")).append(liningStatus())
            .append(Component.literal(" | ")).append(Component.translatable("message.vaporeora.large_crucible.overload",
                contents.getAmount() + charge.reservedAmount(), VISUAL_CAPACITY));
    }

    private Component liningStatus()
    {
        final ItemStack stack = lining.getStackInSlot(0);
        return stack.isEmpty() ? Component.translatable("message.vaporeora.large_crucible.no_lining")
            : Component.translatable("message.vaporeora.large_crucible.lining", stack.getMaxDamage() - stack.getDamageValue(), stack.getMaxDamage());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.putFloat("Temperature", temperature);
        tag.put("LiningItem", lining.getStackInSlot(0).saveOptional(registries));
        tag.putBoolean("LiningCharged", liningCharged);
        tag.putInt("OverloadTicks", overloadTicks);
        tag.putInt("OverloadCooldown", overloadCooldown);
        charge.save(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        final float saved = tag.getFloat("Temperature");
        temperature = Float.isFinite(saved) ? Math.max(0, saved) : 0;
        lining.setStackInSlot(0, ItemStack.parseOptional(registries, tag.getCompound("LiningItem")));
        liningCharged = tag.getBoolean("LiningCharged");
        overloadTicks = Mth.clamp(tag.getInt("OverloadTicks"), 0, OVERLOAD_GRACE_TICKS);
        overloadCooldown = Mth.clamp(tag.getInt("OverloadCooldown"), 0, OVERLOAD_COOLDOWN_TICKS);
        charge.load(tag, registries);
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, LargeCrucibleBlockEntity crucible)
    {
        final float target = state.getValue(LargeCrucibleBlock.LID_CLOSED) ? 1 : 0;
        if (crucible.lidProgress < 0) crucible.lidProgress = target;
        crucible.previousLidProgress = crucible.lidProgress;
        crucible.lidProgress += Mth.clamp(target - crucible.lidProgress, -0.1f, 0.1f);
    }

    public float getLidProgress(float partialTick)
    {
        if (lidProgress < 0) return getBlockState().getValue(LargeCrucibleBlock.LID_CLOSED) ? 1 : 0;
        final float progress = Mth.lerp(partialTick, previousLidProgress, lidProgress);
        return progress * progress * (3 - 2 * progress);
    }

    public FluidStack getVisualFluid()
    {
        return visualFluid;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries)
    {
        final CompoundTag tag = new CompoundTag();
        if (!visualFluid.isEmpty()) tag.put("VisualFluid", visualFluid.save(registries));
        if (!visualOutflow.isEmpty()) tag.put("VisualOutflow", visualOutflow.save(registries));
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket()
    {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries)
    {
        visualFluid = FluidStack.parseOptional(registries, tag.getCompound("VisualFluid"));
        visualOutflow = FluidStack.parseOptional(registries, tag.getCompound("VisualOutflow"));
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries)
    {
        handleUpdateTag(packet.getTag(), registries);
    }

    public FluidStack getVisualOutflow()
    {
        return visualOutflow;
    }
}
