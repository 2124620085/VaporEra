package com.vaporeora.vaporeoramod.content.agriculture.pest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarPreservation;
import com.vaporeora.vaporeoramod.registry.ModMobEffects;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.blocks.devices.SealableDeviceBlock;
import net.dries007.tfc.common.entities.TFCEntities;
import net.dries007.tfc.common.entities.ai.TFCBrain;
import net.dries007.tfc.common.entities.ai.prey.PestAi;
import net.dries007.tfc.common.entities.prey.Pest;
import net.dries007.tfc.util.Helpers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.items.IItemHandler;

/** One saved wave per failed batch. Only the wave can remove food for its rats. */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class CompostRatRaid extends SavedData
{
    private static final String WAVE_ID = "vaporeora_compost_raid";
    private static final Factory<CompostRatRaid> FACTORY =
        new Factory<>(CompostRatRaid::new, (tag, registries) -> new CompostRatRaid(tag));
    private static final int SPAWN_DELAY = 40;
    private static final int SPAWN_RADIUS = 15;
    private static final int SCAN_INTERVAL = 40;
    private static final int TARGET_TIMEOUT = 180;
    private static final double REACH_SQ = 2.5 * 2.5;
    private static final Direction[] SIDES = Direction.values();
    private static final int[] SPAWN_HEIGHTS = {0, 1, -1, 2, -2, 3, -3};

    private final Map<UUID, Wave> waves = new HashMap<>();

    private CompostRatRaid() {}

    CompostRatRaid(CompoundTag tag)
    {
        for (Tag value : tag.getList("waves", Tag.TAG_COMPOUND))
        {
            final CompoundTag entry = (CompoundTag) value;
            final Wave wave = new Wave(BlockPos.of(entry.getLong("origin")), entry.getLong("spawn"),
                entry.getLong("expires"), entry.getInt("cap"));
            wave.spawned = entry.getBoolean("spawned");
            for (Tag thief : entry.getList("thieves", Tag.TAG_COMPOUND))
            {
                wave.thieves.add(((CompoundTag) thief).getUUID("rat"));
            }
            waves.put(entry.getUUID("id"), wave);
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries)
    {
        final ListTag list = new ListTag();
        waves.forEach((id, wave) -> {
            final CompoundTag entry = new CompoundTag();
            entry.putUUID("id", id);
            entry.putLong("origin", wave.origin.asLong());
            entry.putLong("spawn", wave.spawnAt);
            entry.putLong("expires", wave.expiresAt);
            entry.putBoolean("spawned", wave.spawned);
            entry.putInt("cap", wave.cap);
            final ListTag thieves = new ListTag();
            for (UUID rat : wave.thieves)
            {
                final CompoundTag thief = new CompoundTag();
                thief.putUUID("rat", rat);
                thieves.add(thief);
            }
            entry.put("thieves", thieves);
            list.add(entry);
        });
        tag.put("waves", list);
        return tag;
    }

    static CompostRatRaid get(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(FACTORY, "vaporeora_compost_rat_raids");
    }

    public static void schedule(ServerLevel level, BlockPos origin)
    {
        if (Config.COMPOST_TOWER_RAT_RAID_ENABLED.get())
        {
            enqueue(level, origin, Config.COMPOST_TOWER_RAT_THEFT_CAP.get(), Config.COMPOST_TOWER_RAT_LIFETIME_TICKS.get());
        }
    }

    static UUID enqueue(ServerLevel level, BlockPos origin, int cap, int lifetime)
    {
        final CompostRatRaid data = get(level);
        final UUID id = UUID.randomUUID();
        final long spawnAt = level.getGameTime() + SPAWN_DELAY;
        data.waves.put(id, new Wave(origin.immutable(), spawnAt, spawnAt + lifetime, cap));
        data.setDirty();
        return id;
    }

    public static boolean isRaidRat(Pest pest)
    {
        return pest.getPersistentData().hasUUID(WAVE_ID);
    }

    static UUID waveId(Pest pest)
    {
        return pest.getPersistentData().getUUID(WAVE_ID);
    }

    static void markRat(Pest pest, UUID waveId)
    {
        pest.getPersistentData().putUUID(WAVE_ID, waveId);
    }

    @SubscribeEvent
    public static void trackRat(EntityJoinLevelEvent event)
    {
        if (event.getEntity() instanceof Pest pest && event.getLevel() instanceof ServerLevel level && isRaidRat(pest))
        {
            final Wave wave = get(level).waves.get(waveId(pest));
            if (wave == null || level.getGameTime() >= wave.expiresAt || !Config.COMPOST_TOWER_RAT_RAID_ENABLED.get())
            {
                event.setCanceled(true);
            }
            else
            {
                wave.rats.add(pest.getUUID());
            }
        }
    }

    @SubscribeEvent
    public static void tickLevel(LevelTickEvent.Post event)
    {
        if (event.getLevel() instanceof ServerLevel level)
        {
            get(level).tickWaves(level);
        }
    }

    private void tickWaves(ServerLevel level)
    {
        final long now = level.getGameTime();
        final var iterator = waves.entrySet().iterator();
        while (iterator.hasNext())
        {
            final var entry = iterator.next();
            final Wave wave = entry.getValue();
            if (now >= wave.expiresAt || !Config.COMPOST_TOWER_RAT_RAID_ENABLED.get())
            {
                for (UUID rat : wave.rats)
                {
                    if (level.getEntity(rat) instanceof Pest pest && pest.isAlive())
                    {
                        pest.discard();
                    }
                }
                iterator.remove();
                setDirty();
            }
            else if (!wave.spawned && now >= wave.spawnAt && level.isLoaded(wave.origin))
            {
                wave.spawned = true;
                setDirty();
                spawnWave(level, entry.getKey(), wave.origin);
            }
        }
    }

    private static void spawnWave(ServerLevel level, UUID waveId, BlockPos origin)
    {
        final int min = Config.COMPOST_TOWER_RAT_COUNT_MIN.get();
        final int max = Config.COMPOST_TOWER_RAT_COUNT_MAX.get();
        final int count = Math.min(min, max) + level.random.nextInt(Math.abs(max - min) + 1);
        final var type = Helpers.choosePest(level, origin).orElse(TFCEntities.RAT.get());
        int spawned = 0;
        for (int i = 0; i < count; i++)
        {
            if (type.create(level) instanceof Pest pest && spawnRat(level, origin, waveId, pest))
            {
                spawned++;
            }
        }
        if (spawned > 0)
        {
            final Vec3 center = Vec3.atCenterOf(origin);
            final long seed = level.random.nextLong();
            final var sound = new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.FOX_SCREECH),
                SoundSource.HOSTILE, center.x, center.y, center.z, 0.8f, 1.45f, seed);
            for (var player : level.players())
            {
                if (player.distanceToSqr(center) <= 32 * 32)
                {
                    player.displayClientMessage(Component.translatable("message.vaporeora.compost_tower.rat_raid"), true);
                    player.connection.send(sound);
                }
            }
        }
    }

    private static boolean spawnRat(ServerLevel level, BlockPos origin, UUID waveId, Pest pest)
    {
        for (int attempt = 0; attempt < 48; attempt++)
        {
            final int radius = attempt < 24 ? 5 : SPAWN_RADIUS;
            final int dx = level.random.nextIntBetweenInclusive(-radius, radius);
            final int dz = level.random.nextIntBetweenInclusive(-radius, radius);
            for (int dy : SPAWN_HEIGHTS)
            {
                final BlockPos feet = origin.offset(dx, dy, dz);
                if (feet.equals(origin) || feet.distSqr(origin) > SPAWN_RADIUS * SPAWN_RADIUS
                    || !level.isLoaded(feet) || !level.getWorldBorder().isWithinBounds(feet)
                    || !level.getBlockState(feet).isAir()
                    || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP))
                {
                    continue;
                }
                pest.moveTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, level.random.nextFloat() * 360f, 0f);
                if (!level.noCollision(pest))
                {
                    continue;
                }
                markRat(pest, waveId);
                EventHooks.finalizeMobSpawn(pest, level, level.getCurrentDifficultyAt(feet), MobSpawnType.EVENT, null);
                pest.setPersistenceRequired();
                return level.addFreshEntity(pest);
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void tickRat(EntityTickEvent.Post event)
    {
        if (event.getEntity() instanceof Pest pest && pest.level() instanceof ServerLevel level && isRaidRat(pest) && pest.isAlive())
        {
            final CompostRatRaid data = get(level);
            final Wave wave = data.waves.get(waveId(pest));
            final long now = level.getGameTime();
            if (wave == null || now >= wave.expiresAt || !Config.COMPOST_TOWER_RAT_RAID_ENABLED.get())
            {
                pest.discard();
            }
            else
            {
                data.seekFood(level, wave, pest, now);
            }
        }
    }

    private void seekFood(ServerLevel level, Wave wave, Pest pest, long now)
    {
        final var smellMemory = TFCBrain.SMELLY_POS.get();
        final BlockPos smell = pest.getBrain().getMemory(smellMemory)
            .filter(pos -> pos.dimension().equals(level.dimension())).map(GlobalPos::pos).orElse(null);
        if (pest.hasEffect(ModMobEffects.RAT_POISON))
        {
            return;
        }
        if (smell != null && level.isLoaded(smell)
            && level.getBlockEntity(smell) instanceof RatBaitStationBlockEntity station
            && Config.RAT_BAIT_STATION_ENABLED.get() && station.getBait() > 0)
        {
            // The bait station owns the smell for as long as bait remains.
            wave.routes.remove(pest.getUUID());
            return;
        }

        if (wave.thieves.size() >= wave.cap || wave.thieves.contains(pest.getUUID()))
        {
            wave.routes.remove(pest.getUUID());
            clearSmell(pest, smell);
            stayNearTower(pest, wave.origin, now);
            return;
        }
        if (!pest.getMainHandItem().isEmpty() || pest.getBrain().hasMemoryValue(MemoryModuleType.AVOID_TARGET)
            || pest.getBrain().hasMemoryValue(MemoryModuleType.IS_PANICKING))
        {
            return;
        }

        final Route route = wave.routes.computeIfAbsent(pest.getUUID(), id -> new Route());
        if (route.target != null && now < route.deadline)
        {
            final BlockPos target = route.target;
            final Vec3 center = Vec3.atCenterOf(target);
            final boolean withinReach = pest.distanceToSqr(center) <= REACH_SQ;
            if (withinReach && canReachFood(level, pest, target))
            {
                final ItemStack stolen = takeFood(level, target, false);
                if (!stolen.isEmpty())
                {
                    wave.thieves.add(pest.getUUID());
                    wave.routes.remove(pest.getUUID());
                    setDirty();
                    clearSmell(pest, smell);
                    IceCellarPreservation.sanitizeTakenStack(stolen);
                    pest.setItemSlot(EquipmentSlot.MAINHAND, stolen);
                    return;
                }
            }
            else if (level.isLoaded(target) && (now % 20 != 0 || !takeFood(level, target, true).isEmpty()))
            {
                if (!target.equals(smell))
                {
                    clearSmell(pest, smell);
                    PestAi.setSmelledPos(pest, target);
                }
                return;
            }
        }
        if (route.target != null)
        {
            route.retryAfter.put(route.target, now + TARGET_TIMEOUT);
            route.target = null;
        }
        clearSmell(pest, smell);
        if (now < route.nextSearch)
        {
            return;
        }
        route.nextSearch = now + 20;
        route.retryAfter.values().removeIf(until -> until <= now);
        if (now >= wave.nextScan)
        {
            wave.targets = scanFood(level, wave.origin, Config.COMPOST_TOWER_RAT_SEARCH_RADIUS.get());
            wave.nextScan = now + SCAN_INTERVAL;
        }
        route.target = wave.targets.stream()
            .filter(candidate -> !route.retryAfter.containsKey(candidate))
            .sorted(Comparator.comparingDouble(candidate -> pest.distanceToSqr(Vec3.atCenterOf(candidate))))
            .filter(candidate -> !takeFood(level, candidate, true).isEmpty())
            .findFirst().orElse(null);
        if (route.target != null)
        {
            route.deadline = now + TARGET_TIMEOUT;
            PestAi.setSmelledPos(pest, route.target);
        }
        else
        {
            stayNearTower(pest, wave.origin, now);
        }
    }

    private static void stayNearTower(Pest pest, BlockPos origin, long now)
    {
        if (now % 20 == 0 && pest.getMainHandItem().isEmpty()
            && !pest.getBrain().hasMemoryValue(MemoryModuleType.AVOID_TARGET)
            && !pest.getBrain().hasMemoryValue(MemoryModuleType.IS_PANICKING)
            && pest.blockPosition().distSqr(origin) > SPAWN_RADIUS * SPAWN_RADIUS)
        {
            BehaviorUtils.setWalkAndLookTargetMemories(pest, origin, 1f, 5);
        }
    }

    private static void clearSmell(Pest pest, BlockPos smell)
    {
        if (smell != null)
        {
            pest.getBrain().eraseMemory(TFCBrain.SMELLY_POS.get());
            pest.getBrain().getMemory(MemoryModuleType.WALK_TARGET)
                .filter(walk -> walk.getTarget().currentBlockPosition().equals(smell))
                .ifPresent(walk -> {
                    pest.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
                    pest.getNavigation().stop();
                });
        }
    }

    static List<BlockPos> scanFood(ServerLevel level, BlockPos origin, int radius)
    {
        final List<BlockPos> targets = new ArrayList<>();
        for (int x = (origin.getX() - radius) >> 4; x <= (origin.getX() + radius) >> 4; x++)
        {
            for (int z = (origin.getZ() - radius) >> 4; z <= (origin.getZ() + radius) >> 4; z++)
            {
                final var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null)
                {
                    continue;
                }
                for (BlockPos pos : List.copyOf(chunk.getBlockEntities().keySet()))
                {
                    if (pos.distSqr(origin) <= radius * radius && !takeFood(level, pos, true).isEmpty())
                    {
                        targets.add(pos.immutable());
                    }
                }
            }
        }
        return targets;
    }

    static boolean canReachFood(ServerLevel level, Pest pest, BlockPos target)
    {
        if (!level.isLoaded(target))
        {
            return false;
        }
        final BlockHitResult hit = level.clip(new ClipContext(pest.getEyePosition(), Vec3.atCenterOf(target),
            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, pest));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(target);
    }

    static ItemStack takeFood(ServerLevel level, BlockPos pos, boolean simulate)
    {
        if (!level.isLoaded(pos))
        {
            return ItemStack.EMPTY;
        }
        final var block = level.getBlockEntity(pos);
        if (block == null || block instanceof RandomizableContainerBlockEntity loot && loot.getLootTable() != null)
        {
            return ItemStack.EMPTY;
        }
        final var state = block.getBlockState();
        if (state.hasProperty(SealableDeviceBlock.SEALED) && state.getValue(SealableDeviceBlock.SEALED))
        {
            return ItemStack.EMPTY;
        }
        // A double chest capability can look up the adjoining block entity.
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
            && !level.isLoaded(pos.relative(ChestBlock.getConnectedDirection(state))))
        {
            return ItemStack.EMPTY;
        }
        final ItemStack unsided = takeFood(level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null), simulate);
        if (!unsided.isEmpty())
        {
            return unsided;
        }
        for (Direction side : SIDES)
        {
            final ItemStack stack = takeFood(level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side), simulate);
            if (!stack.isEmpty())
            {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack takeFood(IItemHandler inventory, boolean simulate)
    {
        if (inventory != null)
        {
            for (int slot = 0; slot < inventory.getSlots(); slot++)
            {
                if (inventory.getStackInSlot(slot).is(Tags.Items.FOODS))
                {
                    final ItemStack extracted = inventory.extractItem(slot, 1, true);
                    if (extracted.is(Tags.Items.FOODS))
                    {
                        return simulate ? extracted : inventory.extractItem(slot, 1, false);
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static final class Wave
    {
        final BlockPos origin;
        final long spawnAt;
        final long expiresAt;
        final int cap;
        final Set<UUID> rats = new HashSet<>();
        final Set<UUID> thieves = new HashSet<>();
        final Map<UUID, Route> routes = new HashMap<>();
        boolean spawned;
        long nextScan;
        List<BlockPos> targets = List.of();

        Wave(BlockPos origin, long spawnAt, long expiresAt, int cap)
        {
            this.origin = origin;
            this.spawnAt = spawnAt;
            this.expiresAt = expiresAt;
            this.cap = cap;
        }
    }

    private static final class Route
    {
        final Map<BlockPos, Long> retryAfter = new HashMap<>();
        BlockPos target;
        long deadline;
        long nextSearch;
    }
}
