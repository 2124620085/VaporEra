package com.vaporeora.vaporeoramod.content.agriculture.compost;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.agriculture.niter.FluidContainerHelper;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.blockentities.rotation.RotationSinkBlockEntity;
import net.dries007.tfc.common.entities.ai.prey.PestAi;
import net.dries007.tfc.common.entities.prey.Pest;
import net.dries007.tfc.util.Helpers;
import net.dries007.tfc.util.data.Fuel;
import net.dries007.tfc.util.rotation.NetworkAction;
import net.dries007.tfc.util.rotation.Node;
import net.dries007.tfc.util.rotation.Rotation;
import net.dries007.tfc.util.rotation.SinkNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Two-block-tall high-temperature compost tower.
 *
 * <p>The machine is batch based: 32 organic items, optional additives, water,
 * and fuel are loaded; the firebox holds 60°C; the batch reaches 50% and waits
 * for one turn (hoe/shovel, or a powered axle at the back); then it finishes
 * and outputs three compost items. Missing fuel or water pauses the batch;
 * missing the turn window for a full day spoils it into rotten compost, and
 * the longer it waits the more likely it is to attract pests.</p>
 */
public class CompostTowerBlockEntity extends BlockEntity implements MenuProvider, RotationSinkBlockEntity
{
    public static final int SLOT_FUEL = 0;
    public static final int SLOT_GREEN = 1;
    public static final int SLOT_BROWN = 2;
    public static final int SLOT_ADDITIVE_1 = 3;
    public static final int SLOT_ADDITIVE_2 = 4;
    public static final int SLOT_ADDITIVE_3 = 5;
    public static final int SLOT_ADDITIVE_4 = 6;
    public static final int SLOT_OUTPUT = 7;
    public static final int SLOT_COUNT = 8;

    public static final int MIN_ORGANIC = 8;
    public static final int TOTAL_ORGANIC = 32;
    public static final int MAX_ADDITIVES = 4;
    public static final int OUTPUT_LIMIT = 16;

    private static final float AMBIENT_TEMPERATURE = 20f;
    private static final float MIN_WORK_TEMPERATURE = 40f;
    private static final float TARGET_TEMPERATURE = 60f;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOT_COUNT)
    {
        @Override
        protected void onContentsChanged(int slot)
        {
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot)
        {
            return switch (slot)
            {
                case SLOT_FUEL -> 16;
                case SLOT_GREEN, SLOT_BROWN -> TOTAL_ORGANIC;
                case SLOT_ADDITIVE_1, SLOT_ADDITIVE_2, SLOT_ADDITIVE_3, SLOT_ADDITIVE_4 -> MAX_ADDITIVES;
                default -> OUTPUT_LIMIT;
            };
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            return switch (slot)
            {
                case SLOT_FUEL -> Fuel.get(stack) != null;
                case SLOT_GREEN -> isGreen(stack);
                case SLOT_BROWN -> isBrown(stack);
                case SLOT_ADDITIVE_1, SLOT_ADDITIVE_2, SLOT_ADDITIVE_3, SLOT_ADDITIVE_4 ->
                    CompostAdditive.of(stack) != null;
                default -> false;
            };
        }
    };

    private final FluidTank waterTank = new FluidTank(Config.COMPOST_TOWER_WATER_CAPACITY.get())
    {
        @Override
        public boolean isFluidValid(FluidStack stack)
        {
            return stack.getFluid().isSame(Fluids.WATER);
        }

        @Override
        protected void onContentsChanged()
        {
            CompostTowerBlockEntity.this.setChanged();
        }
    };

    private final SinkNode node;

    private boolean lit;
    private int burnTicks;
    private int burnDuration;
    private float temperature = AMBIENT_TEMPERATURE;
    private float progress;
    private boolean turned;
    private int turnWait;
    private int ratTheftTicks;
    private boolean spoiled;
    private ItemStack batchOutput = ItemStack.EMPTY;

    public CompostTowerBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.COMPOST_TOWER.get(), pos, state);
        // The axle connects to the back of the lower half, opposite the facing.
        this.node = new SinkNode(pos, state.getValue(CompostTowerBlock.FACING).getOpposite())
        {
            @Override
            public String toString()
            {
                return "CompostTower[pos=" + pos() + "]";
            }
        };
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }

        tickTemperature();

        if (batchOutput.isEmpty())
        {
            if (lit && temperature >= MIN_WORK_TEMPERATURE)
            {
                tryStartBatch();
            }
        }
        else
        {
            tickBatch();
        }

        if (level.getGameTime() % 20 == 0)
        {
            ensureTopMarker();
            syncLitState();
            setChanged();
        }
    }

    private void tickTemperature()
    {
        if (lit)
        {
            if (burnTicks > 0)
            {
                burnTicks--;
                temperature = Math.min(TARGET_TEMPERATURE, temperature + 1f);
            }
            else if (consumeFuel())
            {
                temperature = Math.min(TARGET_TEMPERATURE, temperature + 1f);
            }
            else
            {
                lit = false;
            }
        }
        else
        {
            temperature = Math.max(AMBIENT_TEMPERATURE, temperature - 0.5f);
        }
    }

    private void tickBatch()
    {
        final float max = maxTicks();
        final float half = max / 2f;

        if (spoiled)
        {
            progress = max;
            tryOutput();
            return;
        }

        if (temperature < MIN_WORK_TEMPERATURE)
        {
            setChanged();
            return;
        }

        final boolean powered = isPowered();
        final float speed = (temperature >= 55f ? 1f : 0.5f)
            * (powered ? Config.COMPOST_TOWER_POWERED_SPEED_MULTIPLIER.get().floatValue() : 1f);

        if (!turned)
        {
            if (progress < half)
            {
                progress = Math.min(half, progress + speed);
            }
            else if (powered)
            {
                turned = true;
                turnWait = 0;
                ratTheftTicks = 0;
            }
            else
            {
                turnWait++;
                trySpawnRats();
                tickRatTheft();
                if (turnWait > Config.COMPOST_TOWER_TURN_GRACE_TICKS.get())
                {
                    spoil();
                }
            }
        }
        else
        {
            progress = Math.min(max, progress + speed);
            if (progress >= max)
            {
                tryOutput();
            }
        }
    }

    /**
     * Rolls for a pest while an unpowered tower sits at 50% waiting for its
     * turn. The chance ramps linearly from zero at 50% progress to
     * {@code compostTowerRatMaxChance} when the spoil timer runs out.
     */
    private void trySpawnRats()
    {
        if (!Config.COMPOST_TOWER_RAT_INFESTATION.get())
        {
            return;
        }
        final int grace = Config.COMPOST_TOWER_TURN_GRACE_TICKS.get();
        final int interval = Math.max(1, Config.COMPOST_TOWER_RAT_CHECK_INTERVAL.get());
        if (grace <= 0 || turnWait <= 0 || turnWait % interval != 0)
        {
            return;
        }
        final float risk = Mth.clamp(turnWait / (float) grace, 0f, 1f);
        final float chance = (float) (Config.COMPOST_TOWER_RAT_MAX_CHANCE.get().doubleValue() * risk);
        if (chance <= 0f || level == null || level.random.nextFloat() >= chance)
        {
            return;
        }
        if (level instanceof ServerLevel serverLevel)
        {
            spawnPest(serverLevel);
        }
    }

    private void spawnPest(ServerLevel serverLevel)
    {
        final int maxNearby = Config.COMPOST_TOWER_RAT_MAX_NEARBY.get();
        if (maxNearby > 0
            && serverLevel.getEntitiesOfClass(Pest.class, new AABB(worldPosition).inflate(40d)).size() >= maxNearby)
        {
            return;
        }
        Helpers.choosePest(serverLevel, worldPosition).ifPresent(type -> {
            final Entity entity = type.create(serverLevel);
            if (!(entity instanceof PathfinderMob mob))
            {
                return;
            }
            final Vec3 spawnPos = LandRandomPos.getPos(mob, 15, 5);
            if (spawnPos == null)
            {
                return;
            }
            mob.moveTo(spawnPos);
            EventHooks.finalizeMobSpawn(mob, serverLevel,
                serverLevel.getCurrentDifficultyAt(BlockPos.containing(spawnPos)), MobSpawnType.EVENT, null);
            serverLevel.addFreshEntity(mob);
            if (mob instanceof Pest pest)
            {
                // Make the pest path to the tower and treat its inventory as food.
                PestAi.setSmelledPos(pest, worldPosition);
            }
            // TFC's feast behavior requires the pest to stand inside the
            // container block, which a full-height tower does not allow. Give
            // the rat a few seconds to arrive, then take one edible item.
            ratTheftTicks = 100;
            notifyNearbyPlayers(serverLevel);
        });
    }

    private void tickRatTheft()
    {
        if (ratTheftTicks <= 0)
        {
            return;
        }
        if (--ratTheftTicks > 0 || !(level instanceof ServerLevel serverLevel))
        {
            return;
        }
        if (!Config.COMPOST_TOWER_RAT_INFESTATION.get()
            || serverLevel.getEntitiesOfClass(Pest.class, new AABB(worldPosition).inflate(16d)).isEmpty())
        {
            return;
        }
        // A rat reached the tower: steal one edible item from the machine.
        for (int slot = 0; slot < inventory.getSlots(); slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty() && stack.is(Tags.Items.FOODS))
            {
                final ItemStack stolen = inventory.extractItem(slot, 1, false);
                if (!stolen.isEmpty())
                {
                    final double x = worldPosition.getX() + 0.5;
                    final double y = worldPosition.getY() + 1.5;
                    final double z = worldPosition.getZ() + 0.5;
                    serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stolen),
                        x, y, z, 10, 0.25, 0.25, 0.25, 0.02);
                    serverLevel.playSound(null, worldPosition, SoundEvents.GENERIC_EAT,
                        SoundSource.BLOCKS, 0.7f, 1.15f);
                    setChanged();
                }
                return;
            }
        }
    }

    private void notifyNearbyPlayers(ServerLevel serverLevel)
    {
        final Component message = Component.translatable("message.vaporeora.compost_tower.rats");
        final double x = worldPosition.getX() + 0.5;
        final double y = worldPosition.getY() + 0.5;
        final double z = worldPosition.getZ() + 0.5;
        for (Player player : serverLevel.players())
        {
            if (player.distanceToSqr(x, y, z) <= 32d * 32d)
            {
                player.displayClientMessage(message, true);
            }
        }
    }

    private void tryStartBatch()
    {
        if (!batchOutput.isEmpty() || !hasMaterials())
        {
            return;
        }
        if (waterTank.getFluidAmount() < waterPerBatch())
        {
            return;
        }
        if (!canOutput(previewOutput()))
        {
            return;
        }
        startBatch();
    }

    private void startBatch()
    {
        final int green = inventory.getStackInSlot(SLOT_GREEN).getCount();
        final int brown = inventory.getStackInSlot(SLOT_BROWN).getCount();

        // Consume 32 total, keeping at least 8 of each side. A 24/8 or 8/24
        // split is legal, so the recipe is much looser than the tumbler's
        // green/brown difference rule.
        int takeBrown = Mth.clamp(Math.round(TOTAL_ORGANIC * brown / (float) (green + brown)),
            MIN_ORGANIC, TOTAL_ORGANIC - MIN_ORGANIC);
        int takeGreen = TOTAL_ORGANIC - takeBrown;
        if (takeGreen > green)
        {
            takeGreen = green;
            takeBrown = TOTAL_ORGANIC - takeGreen;
        }
        if (takeBrown > brown)
        {
            takeBrown = brown;
            takeGreen = TOTAL_ORGANIC - takeBrown;
        }
        if (takeGreen < MIN_ORGANIC || takeBrown < MIN_ORGANIC
            || takeGreen > green || takeBrown > brown)
        {
            return;
        }

        inventory.extractItem(SLOT_GREEN, takeGreen, false);
        inventory.extractItem(SLOT_BROWN, takeBrown, false);

        final List<ItemStack> additives = consumeAdditives();
        batchOutput = new ItemStack(CompostAdditive.chooseOutput(additives), outputCount());
        waterTank.drain(waterPerBatch(), IFluidHandler.FluidAction.EXECUTE);

        progress = 0f;
        turned = false;
        turnWait = 0;
        ratTheftTicks = 0;
        spoiled = false;
        setChanged();
    }

    private List<ItemStack> consumeAdditives()
    {
        final List<ItemStack> used = new ArrayList<>(MAX_ADDITIVES);
        int remaining = MAX_ADDITIVES;
        for (int slot = SLOT_ADDITIVE_1; slot <= SLOT_ADDITIVE_4 && remaining > 0; slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty())
            {
                continue;
            }
            final int take = Math.min(remaining, stack.getCount());
            final ItemStack extracted = inventory.extractItem(slot, take, false);
            for (int i = 0; i < extracted.getCount(); i++)
            {
                used.add(extracted.copyWithCount(1));
            }
            remaining -= take;
        }
        return used;
    }

    private List<ItemStack> additiveStacks()
    {
        final List<ItemStack> stacks = new ArrayList<>(MAX_ADDITIVES);
        for (int slot = SLOT_ADDITIVE_1; slot <= SLOT_ADDITIVE_4 && stacks.size() < MAX_ADDITIVES; slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty())
            {
                continue;
            }
            final int count = Math.min(stack.getCount(), MAX_ADDITIVES - stacks.size());
            for (int i = 0; i < count; i++)
            {
                stacks.add(stack.copyWithCount(1));
            }
        }
        return stacks;
    }

    private ItemStack previewOutput()
    {
        return new ItemStack(CompostAdditive.chooseOutput(additiveStacks()), outputCount());
    }

    private boolean canOutput(ItemStack output)
    {
        if (output.isEmpty())
        {
            return true;
        }
        final ItemStack current = inventory.getStackInSlot(SLOT_OUTPUT);
        if (current.isEmpty())
        {
            return true;
        }
        if (!ItemStack.isSameItemSameComponents(current, output))
        {
            return false;
        }
        return current.getCount() + output.getCount() <= Math.min(OUTPUT_LIMIT, current.getMaxStackSize());
    }

    private void tryOutput()
    {
        if (batchOutput.isEmpty() || !canOutput(batchOutput))
        {
            return;
        }
        final ItemStack current = inventory.getStackInSlot(SLOT_OUTPUT);
        if (current.isEmpty())
        {
            inventory.setStackInSlot(SLOT_OUTPUT, batchOutput.copy());
        }
        else
        {
            current.grow(batchOutput.getCount());
        }
        batchOutput = ItemStack.EMPTY;
        progress = 0f;
        turned = false;
        turnWait = 0;
        ratTheftTicks = 0;
        spoiled = false;
        setChanged();
    }

    private void spoil()
    {
        spoiled = true;
        progress = maxTicks();
        ratTheftTicks = 0;
        batchOutput = new ItemStack(ModItems.ROTTEN_COMPOST.get(), outputCount());
        setChanged();
        tryOutput();
    }

    private boolean consumeFuel()
    {
        final ItemStack stack = inventory.getStackInSlot(SLOT_FUEL);
        final Fuel fuel = Fuel.get(stack);
        if (fuel == null)
        {
            return false;
        }
        inventory.extractItem(SLOT_FUEL, 1, false);
        burnTicks = Math.max(1, fuel.duration() * Config.COMPOST_TOWER_FUEL_MULTIPLIER.get());
        burnDuration = burnTicks;
        setChanged();
        return true;
    }

    public boolean ignite(Player player)
    {
        if (lit)
        {
            message(player, "message.vaporeora.compost_tower.already_lit");
            return false;
        }
        if (batchOutput.isEmpty())
        {
            if (!hasMaterials())
            {
                message(player, "message.vaporeora.compost_tower.need_materials");
                return false;
            }
            if (waterTank.getFluidAmount() < waterPerBatch())
            {
                message(player, "message.vaporeora.compost_tower.need_water");
                return false;
            }
            if (!canOutput(previewOutput()))
            {
                message(player, "message.vaporeora.compost_tower.output_full");
                return false;
            }
        }
        if (!hasFuel())
        {
            message(player, "message.vaporeora.compost_tower.need_fuel");
            return false;
        }
        lit = true;
        consumeFuel();
        setChanged();
        return true;
    }

    public boolean tryTurn(Player player)
    {
        if (batchOutput.isEmpty())
        {
            message(player, "message.vaporeora.compost_tower.no_batch");
            return false;
        }
        if (spoiled)
        {
            message(player, "message.vaporeora.compost_tower.spoiled");
            return false;
        }
        if (turned)
        {
            message(player, "message.vaporeora.compost_tower.already_turned");
            return false;
        }
        if (progress < maxTicks() / 2f)
        {
            message(player, "message.vaporeora.compost_tower.turn_early");
            return false;
        }
        turned = true;
        turnWait = 0;
        ratTheftTicks = 0;
        setChanged();
        return true;
    }

    public boolean fillWater(Player player, InteractionHand hand, ItemStack stack)
    {
        if (waterTank.getFluidAmount() + 1000 > waterTank.getCapacity())
        {
            return false;
        }
        if (!FluidContainerHelper.drain(player, hand, stack, Fluids.WATER, 1000))
        {
            return false;
        }
        waterTank.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        setChanged();
        return true;
    }

    public boolean hasMaterials()
    {
        final int green = inventory.getStackInSlot(SLOT_GREEN).getCount();
        final int brown = inventory.getStackInSlot(SLOT_BROWN).getCount();
        return green >= MIN_ORGANIC && brown >= MIN_ORGANIC && green + brown >= TOTAL_ORGANIC;
    }

    public boolean hasFuel()
    {
        return Fuel.get(inventory.getStackInSlot(SLOT_FUEL)) != null;
    }

    public boolean isPowered()
    {
        final Rotation rotation = node.rotation();
        return rotation != null
            && rotation.positiveSpeed() >= Config.COMPOST_TOWER_MIN_ROTATION_SPEED.get().floatValue();
    }

    public CompostTowerStatus getStatus()
    {
        if (!batchOutput.isEmpty())
        {
            if (progress >= maxTicks() && !canOutput(batchOutput))
            {
                return CompostTowerStatus.OUTPUT_FULL;
            }
            if (spoiled)
            {
                return CompostTowerStatus.SPOILED;
            }
            if (!lit)
            {
                return CompostTowerStatus.NEED_FUEL;
            }
            if (temperature < MIN_WORK_TEMPERATURE)
            {
                return CompostTowerStatus.TOO_COLD;
            }
            if (progress >= maxTicks() / 2f && !turned)
            {
                return CompostTowerStatus.NEED_TURN;
            }
            if (progress < maxTicks() / 2f && temperature < TARGET_TEMPERATURE)
            {
                return CompostTowerStatus.HEATING;
            }
            return CompostTowerStatus.FERMENTING;
        }

        if (!hasMaterials())
        {
            return CompostTowerStatus.NEED_MATERIALS;
        }
        if (waterTank.getFluidAmount() < waterPerBatch())
        {
            return CompostTowerStatus.NEED_WATER;
        }
        if (!canOutput(previewOutput()))
        {
            return CompostTowerStatus.OUTPUT_FULL;
        }
        if (!lit)
        {
            return hasFuel() ? CompostTowerStatus.IDLE : CompostTowerStatus.NEED_FUEL;
        }
        return CompostTowerStatus.HEATING;
    }

    public int getProgressPermille()
    {
        if (batchOutput.isEmpty())
        {
            return 0;
        }
        return Math.min(1000, Math.max(0, Math.round(progress * 1000f / maxTicks())));
    }

    /**
     * Linear 0-1000 danger meter for the unturned batch. 1000 means the batch
     * is at the end of its turn grace period and is about to spoil.
     */
    public int getRatRiskPermille()
    {
        final int grace = Config.COMPOST_TOWER_TURN_GRACE_TICKS.get();
        if (grace <= 0 || batchOutput.isEmpty() || spoiled || turned || progress < maxTicks() / 2f)
        {
            return 0;
        }
        return Math.min(1000, Math.max(0, Math.round(turnWait * 1000f / grace)));
    }

    public int getTemperature()
    {
        return Math.round(temperature);
    }

    public int getBurnPermille()
    {
        return burnDuration <= 0 ? 0 : Math.min(1000, Math.max(0, burnTicks * 1000 / burnDuration));
    }

    public int getWaterAmount()
    {
        return waterTank.getFluidAmount();
    }

    public int getWaterPermille()
    {
        final int capacity = waterTank.getCapacity();
        return capacity <= 0 ? 0 : Math.min(1000, waterTank.getFluidAmount() * 1000 / capacity);
    }

    public int getWaterCapacity()
    {
        return waterTank.getCapacity();
    }

    public boolean isLit()
    {
        return lit;
    }

    public boolean isTurned()
    {
        return turned;
    }

    public ItemStackHandler getInventory()
    {
        return inventory;
    }

    public FluidTank getWaterTank()
    {
        return waterTank;
    }

    private int waterPerBatch()
    {
        return Math.max(0, Config.COMPOST_TOWER_WATER_PER_BATCH.get());
    }

    private int outputCount()
    {
        return Math.max(1, Config.COMPOST_TOWER_OUTPUT_COUNT.get());
    }

    private float maxTicks()
    {
        return Math.max(20, Config.COMPOST_TOWER_BATCH_TICKS.get());
    }

    private static boolean isGreen(ItemStack stack)
    {
        return stack.is(TFCTags.Items.COMPOST_GREENS)
            || stack.is(TFCTags.Items.COMPOST_GREENS_LOW)
            || stack.is(TFCTags.Items.COMPOST_GREENS_MEDIUM)
            || stack.is(TFCTags.Items.COMPOST_GREENS_HIGH);
    }

    private static boolean isBrown(ItemStack stack)
    {
        return stack.is(TFCTags.Items.COMPOST_BROWNS)
            || stack.is(TFCTags.Items.COMPOST_BROWNS_LOW)
            || stack.is(TFCTags.Items.COMPOST_BROWNS_MEDIUM)
            || stack.is(TFCTags.Items.COMPOST_BROWNS_HIGH);
    }

    private void syncLitState()
    {
        if (level == null)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (state.hasProperty(CompostTowerBlock.LIT) && state.getValue(CompostTowerBlock.LIT) != lit)
        {
            level.setBlock(worldPosition, state.setValue(CompostTowerBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }

    private void ensureTopMarker()
    {
        if (level != null && level.getBlockState(worldPosition.above()).isAir())
        {
            level.setBlock(worldPosition.above(), ModBlocks.COMPOST_TOWER_TOP.get().defaultBlockState(),
                Block.UPDATE_ALL);
        }
    }

    private static void message(Player player, String key)
    {
        player.displayClientMessage(Component.translatable(key), true);
    }

    @Override
    public Component getDisplayName()
    {
        return Component.translatable("block.vaporeora.compost_tower");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player)
    {
        return new CompostTowerMenu(containerId, playerInventory, this);
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer)
    {
        buffer.writeBlockPos(worldPosition);
    }

    @Override
    public Node getRotationNode()
    {
        return node;
    }

    @Override
    public void onLoad()
    {
        super.onLoad();
        if (level != null && !level.isClientSide)
        {
            performNetworkAction(NetworkAction.ADD);
        }
    }

    @Override
    public void onChunkUnloaded()
    {
        if (level != null && !level.isClientSide)
        {
            performNetworkAction(NetworkAction.REMOVE);
        }
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved()
    {
        if (level != null && !level.isClientSide)
        {
            performNetworkAction(NetworkAction.REMOVE);
        }
        super.setRemoved();
    }

    public void dropContents()
    {
        if (level == null)
        {
            return;
        }
        for (int slot = 0; slot < inventory.getSlots(); slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty())
            {
                Block.popResource(level, worldPosition, stack);
                inventory.setStackInSlot(slot, ItemStack.EMPTY);
            }
        }
        // A batch that has not reached the end has not earned its output yet.
        if (!batchOutput.isEmpty() && progress >= maxTicks())
        {
            Block.popResource(level, worldPosition, batchOutput);
        }
        batchOutput = ItemStack.EMPTY;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.put("Inventory", inventory.serializeNBT(registries));
        tag.put("Water", waterTank.writeToNBT(registries, new CompoundTag()));
        tag.putBoolean("Lit", lit);
        tag.putInt("BurnTicks", burnTicks);
        tag.putInt("BurnDuration", burnDuration);
        tag.putFloat("Temperature", temperature);
        tag.putFloat("Progress", progress);
        tag.putBoolean("Turned", turned);
        tag.putInt("TurnWait", turnWait);
        tag.putInt("RatTheftTicks", ratTheftTicks);
        tag.putBoolean("Spoiled", spoiled);
        tag.put("BatchOutput", batchOutput.saveOptional(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        waterTank.readFromNBT(registries, tag.getCompound("Water"));
        lit = tag.getBoolean("Lit");
        burnTicks = Math.max(0, tag.getInt("BurnTicks"));
        burnDuration = Math.max(0, tag.getInt("BurnDuration"));
        temperature = Mth.clamp(tag.getFloat("Temperature"), AMBIENT_TEMPERATURE, TARGET_TEMPERATURE);
        progress = Math.max(0f, Math.min(maxTicks(), tag.getFloat("Progress")));
        turned = tag.getBoolean("Turned");
        turnWait = Math.max(0, tag.getInt("TurnWait"));
        ratTheftTicks = Math.max(0, tag.getInt("RatTheftTicks"));
        spoiled = tag.getBoolean("Spoiled");
        batchOutput = ItemStack.parseOptional(registries, tag.getCompound("BatchOutput"));
    }
}
