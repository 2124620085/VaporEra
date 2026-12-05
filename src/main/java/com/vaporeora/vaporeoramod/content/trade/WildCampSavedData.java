package com.vaporeora.vaporeoramod.content.trade;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import com.vaporeora.vaporeoramod.registry.ModEntities;
import net.dries007.tfc.util.calendar.Calendars;
import net.dries007.tfc.common.blockentities.AbstractFirepitBlockEntity;
import net.dries007.tfc.common.blockentities.FirepitBlockEntity;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.devices.FirepitBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

/** Per-dimension records for camps whose generated blocks still need cleanup. */
final class WildCampSavedData extends SavedData
{
    private static final Factory<WildCampSavedData> FACTORY = new Factory<>(WildCampSavedData::new, WildCampSavedData::new);
    private static final Comparator<BlockPos> TOP_DOWN = Comparator.<BlockPos>comparingInt(BlockPos::getY).reversed();
    private final Map<UUID, Camp> camps = new HashMap<>();

    private record Camp(long day, UUID merchant, boolean closed, Map<BlockPos, BlockState> blocks) {}

    private WildCampSavedData() {}

    private WildCampSavedData(CompoundTag tag, HolderLookup.Provider registries)
    {
        final var blockLookup = registries.lookupOrThrow(Registries.BLOCK);
        for (Tag entry : tag.getList("camps", Tag.TAG_COMPOUND))
        {
            final CompoundTag camp = (CompoundTag) entry;
            if (!camp.hasUUID("owner")) continue;
            final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
            for (Tag blockEntry : camp.getList("blocks", Tag.TAG_COMPOUND))
            {
                final CompoundTag block = (CompoundTag) blockEntry;
                if (!block.contains("pos", Tag.TAG_LONG)) continue;
                final BlockState state = NbtUtils.readBlockState(blockLookup, block.getCompound("state"));
                if (!state.isAir()) blocks.put(BlockPos.of(block.getLong("pos")), state);
            }
            if (!blocks.isEmpty()) camps.put(camp.getUUID("owner"), new Camp(camp.getLong("day"),
                camp.hasUUID("merchant") ? camp.getUUID("merchant") : null, camp.getBoolean("closed"), blocks));
        }
    }

    static WildCampSavedData get(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(FACTORY, "vaporeora_wild_camps");
    }

    static boolean build(ServerPlayer player, BlockPos center, long day)
    {
        final ServerLevel level = player.serverLevel();
        final UUID owner = player.getUUID();
        for (ServerLevel dimension : level.getServer().getAllLevels())
        {
            if (!get(dimension).removeCamp(dimension, owner)) return false;
        }
        return build(level, owner, center, day, false);
    }

    static boolean build(ServerLevel level, UUID owner, BlockPos center, long day, boolean promotion)
    {
        final var data = get(level);
        if (!data.place(level, owner, center, day)) return false;
        final var merchant = ModEntities.MERCHANT.get().create(level);
        if (merchant != null && merchant.bindWild(level, owner, center, day) && level.addFreshEntity(merchant))
        {
            merchant.setPromotionCamp(promotion);
            final var camp = data.camps.get(owner);
            data.camps.put(owner, new Camp(day, merchant.getUUID(), false, camp.blocks()));
            data.setDirty();
            merchant.tendCampFire(level);
            merchant.startWildCaravan(level);
            return true;
        }
        data.removeCamp(level, owner);
        return false;
    }

    boolean hasCamp(UUID owner)
    {
        return camps.containsKey(owner);
    }

    boolean place(ServerLevel level, UUID owner, BlockPos center, long day)
    {
        if (camps.containsKey(owner)) return false;
        final var site = WildCampSite.inspect(level, center);
        if (site == null) return false;
        final var layout = new LinkedHashMap<>(site.foundation());
        layout.putAll(WildCampLayout.blocksAt(site.center()));
        final Map<BlockPos, BlockState> placed = new LinkedHashMap<>();
        for (var entry : layout.entrySet())
        {
            final BlockPos pos = entry.getKey();
            final BlockState state = entry.getValue();
            if (level.setBlock(pos, state, Block.UPDATE_ALL) && level.getBlockState(pos).is(state.getBlock()))
                placed.put(pos, level.getBlockState(pos));
            else
            {
                // Roll back only blocks placed by this attempt.
                removeLoadedBlocks(level, placed);
                return false;
            }
        }
        placed.replaceAll((pos, state) -> level.getBlockState(pos));
        camps.put(owner, new Camp(day, null, false, placed));
        emitSmoke(level, center);
        setDirty();
        return true;
    }

    private static void emitSmoke(ServerLevel level, BlockPos center)
    {
        final double x = center.getX() + 0.5;
        final double z = center.getZ() + 0.5;
        for (int y = 3; y <= 15; y += 2)
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,
                x, center.getY() + y, z, 3, 0.35, 0.2, 0.35, 0.01);
    }

    void clearExpired(ServerLevel level)
    {
        if (camps.isEmpty()) return;
        final var calendar = Calendars.get(level);
        clearExpired(level, calendar.getTotalCalendarDays(), calendar.getHourOfDay());
    }

    void clearExpired(ServerLevel level, long day, int hour)
    {
        for (UUID owner : new ArrayList<>(camps.keySet()))
        {
            final Camp camp = camps.get(owner);
            if (camp.closed() || camp.day() < day || camp.day() == day && hour >= 21) removeCamp(level, owner);
        }
    }

    boolean ownsMerchant(UUID owner, UUID merchant, long day)
    {
        final Camp camp = camps.get(owner);
        return camp != null && !camp.closed() && camp.day() == day && merchant.equals(camp.merchant());
    }

    void merchantRemoved(UUID owner, UUID merchant)
    {
        final Camp camp = camps.get(owner);
        if (camp != null && !camp.closed() && merchant.equals(camp.merchant()))
        {
            camps.put(owner, new Camp(camp.day(), merchant, true, camp.blocks()));
            setDirty();
        }
    }

    boolean removeCamp(ServerLevel level, UUID owner)
    {
        final Camp camp = camps.get(owner);
        if (camp == null) return true;
        if (camp.merchant() != null)
        {
            merchantRemoved(owner, camp.merchant());
            if (level.getEntity(camp.merchant()) instanceof MerchantEntity merchant) merchant.closeWild(level);
        }
        final var blocks = camp.blocks();
        if (removeLoadedBlocks(level, blocks)) setDirty();
        if (!blocks.isEmpty()) return false;
        camps.remove(owner);
        setDirty();
        return true;
    }

    private static boolean removeLoadedBlocks(ServerLevel level, Map<BlockPos, BlockState> blocks)
    {
        boolean changed = false;
        // Work downwards so a player's block above a camp block keeps its support.
        for (BlockPos pos : blocks.keySet().stream().sorted(TOP_DOWN).toList())
        {
            final var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) continue;
            final var current = chunk.getBlockState(pos);
            final BlockState placed = blocks.get(pos);
            if (matchesCampBlock(current, placed) && chunk.getBlockState(pos.above()).isAir())
            {
                final var entity = chunk.getBlockEntity(pos);
                if (!hasContents(entity))
                {
                    if (entity instanceof FirepitBlockEntity fire)
                        for (int slot = AbstractFirepitBlockEntity.SLOT_FUEL_CONSUME; slot <= AbstractFirepitBlockEntity.SLOT_FUEL_INPUT; slot++)
                            fire.getInventory().setStackInSlot(slot, ItemStack.EMPTY);
                    if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)) continue;
                }
            }
            blocks.remove(pos);
            changed = true;
        }
        return changed;
    }

    private static boolean matchesCampBlock(BlockState current, BlockState placed)
    {
        return current == placed || (current.is(TFCBlocks.FIREPIT.get()) && placed.is(current.getBlock())
            && current.setValue(FirepitBlock.LIT, placed.getValue(FirepitBlock.LIT)) == placed);
    }

    private static boolean hasContents(BlockEntity entity)
    {
        if (entity instanceof FirepitBlockEntity fire)
        {
            for (int slot = 0; slot < fire.getInventory().getSlots(); slot++)
            {
                final ItemStack stack = fire.getInventory().getStackInSlot(slot);
                if (!stack.isEmpty() && (slot > AbstractFirepitBlockEntity.SLOT_FUEL_INPUT
                    || !MerchantEntity.isCampFirewood(stack))) return true;
            }
            return false;
        }
        if (entity instanceof CampfireBlockEntity campfire)
            return campfire.getItems().stream().anyMatch(stack -> !stack.isEmpty());
        return entity != null;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries)
    {
        final ListTag entries = new ListTag();
        camps.forEach((owner, camp) -> {
            final CompoundTag entry = new CompoundTag();
            entry.putUUID("owner", owner);
            entry.putLong("day", camp.day());
            if (camp.merchant() != null) entry.putUUID("merchant", camp.merchant());
            if (camp.closed()) entry.putBoolean("closed", true);
            final ListTag blocks = new ListTag();
            camp.blocks().forEach((pos, state) -> {
                final CompoundTag block = new CompoundTag();
                block.putLong("pos", pos.asLong());
                block.put("state", NbtUtils.writeBlockState(state));
                blocks.add(block);
            });
            entry.put("blocks", blocks);
            entries.add(entry);
        });
        tag.put("camps", entries);
        return tag;
    }
}
