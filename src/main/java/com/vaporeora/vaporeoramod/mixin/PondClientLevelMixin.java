package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.pond.PondWaterTint;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Mixin(ClientLevel.class)
abstract class PondClientLevelMixin implements PondWaterTint.ClientView
{
    @Shadow @Final private LevelRenderer levelRenderer;
    @Unique private final Map<Long, Map<BlockPos, PondWaterTint>> vaporeora$pondSections = new ConcurrentHashMap<>();

    @Override
    public void updatePondTint(BlockPos controller, PondWaterTint previous, PondWaterTint next)
    {
        if (previous != null) vaporeora$updateTintSections(controller, previous, null);
        if (next != null) vaporeora$updateTintSections(controller, next, next);
        if (previous != null) vaporeora$dirtyTint(previous);
        if (next != null && (previous == null || !next.min().equals(previous.min()) || !next.max().equals(previous.max())))
        {
            vaporeora$dirtyTint(next);
        }
    }

    @Override
    public int pondTintAt(BlockPos pos)
    {
        final var section = vaporeora$pondSections.get(SectionPos.asLong(pos));
        if (section == null) return -1;
        for (PondWaterTint tint : section.values())
        {
            if (tint.contains(pos)) return tint.rgb();
        }
        return -1;
    }

    @Unique
    private void vaporeora$updateTintSections(BlockPos controller, PondWaterTint bounds, PondWaterTint value)
    {
        final var min = SectionPos.of(bounds.min());
        final var max = SectionPos.of(bounds.max());
        for (int x = min.x(); x <= max.x(); x++)
        {
            for (int y = min.y(); y <= max.y(); y++)
            {
                for (int z = min.z(); z <= max.z(); z++)
                {
                    final long key = SectionPos.asLong(x, y, z);
                    final var entries = new HashMap<>(vaporeora$pondSections.getOrDefault(key, Map.of()));
                    if (value == null) entries.remove(controller);
                    else entries.put(controller, value);
                    if (entries.isEmpty()) vaporeora$pondSections.remove(key);
                    else vaporeora$pondSections.put(key, Map.copyOf(entries));
                }
            }
        }
    }

    @Unique
    private void vaporeora$dirtyTint(PondWaterTint tint)
    {
        levelRenderer.setBlocksDirty(tint.min().getX(), tint.min().getY(), tint.min().getZ(),
            tint.max().getX(), tint.max().getY(), tint.max().getZ());
    }
}
