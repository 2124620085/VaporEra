package com.vaporeora.vaporeoramod.content.trade;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/** Per-dimension index of player-placed shops, including locations outside loaded chunks. */
final class TradePostLocations extends SavedData
{
    private static final int SEARCH_RADIUS = 128;
    private static final Factory<TradePostLocations> FACTORY =
        new Factory<>(TradePostLocations::new, (tag, registries) -> new TradePostLocations(tag));

    private final Map<BlockPos, UUID> owners = new HashMap<>();

    private TradePostLocations() {}

    private TradePostLocations(CompoundTag tag)
    {
        for (Tag entry : tag.getList("shops", Tag.TAG_COMPOUND))
        {
            final CompoundTag shop = (CompoundTag) entry;
            if (shop.hasUUID("owner") && shop.contains("pos", Tag.TAG_LONG))
                owners.put(BlockPos.of(shop.getLong("pos")), shop.getUUID("owner"));
        }
    }

    static TradePostLocations get(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(FACTORY, "vaporeora_trade_post_locations");
    }

    void place(BlockPos pos, UUID owner)
    {
        if (!owner.equals(owners.put(pos.immutable(), owner))) setDirty();
    }

    void remove(BlockPos pos)
    {
        if (owners.remove(pos) != null) setDirty();
    }

    boolean canManage(BlockPos pos, UUID player)
    {
        final UUID owner = owners.get(pos);
        return owner == null || owner.equals(player);
    }

    boolean hasNearbyShop(ServerPlayer player)
    {
        final var level = player.serverLevel();
        final var center = player.blockPosition();
        for (var shop : owners.entrySet())
        {
            if (shop.getValue().equals(player.getUUID()) && inRange(center, shop.getKey())) return true;
        }

        // Old saves and command-placed shops have no owner and count as shared when loaded.
        final var chunks = level.getChunkSource();
        for (int x = (center.getX() - SEARCH_RADIUS) >> 4; x <= (center.getX() + SEARCH_RADIUS) >> 4; x++)
        {
            for (int z = (center.getZ() - SEARCH_RADIUS) >> 4; z <= (center.getZ() + SEARCH_RADIUS) >> 4; z++)
            {
                final var chunk = chunks.getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockPos pos : chunk.getBlockEntitiesPos())
                {
                    if (inRange(center, pos) && !owners.containsKey(pos)
                        && chunk.getBlockState(pos).getBlock() instanceof TradePostBlock) return true;
                }
            }
        }
        return false;
    }

    private static boolean inRange(BlockPos center, BlockPos shop)
    {
        return center.distSqr(shop) <= SEARCH_RADIUS * SEARCH_RADIUS;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries)
    {
        final var shops = new ListTag();
        owners.forEach((pos, owner) -> {
            final var shop = new CompoundTag();
            shop.putLong("pos", pos.asLong());
            shop.putUUID("owner", owner);
            shops.add(shop);
        });
        tag.put("shops", shops);
        return tag;
    }
}
