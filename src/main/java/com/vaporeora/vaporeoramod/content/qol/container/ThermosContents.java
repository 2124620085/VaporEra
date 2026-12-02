package com.vaporeora.vaporeoramod.content.qol.container;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.mojang.serialization.Codec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * 16 one-item slots for the thermos. Each slot keeps its own temperature
 * history, because every hot item can be at a different temperature.
 */
public record ThermosContents(List<ThermosSlot> slots)
{
    public static final int SLOTS = 16;
    public static final ThermosContents EMPTY = new ThermosContents(Collections.nCopies(SLOTS, ThermosSlot.EMPTY));

    public static final Codec<ThermosContents> CODEC =
        ThermosSlot.CODEC.listOf(SLOTS, SLOTS).xmap(ThermosContents::new, ThermosContents::slots);

    public static final StreamCodec<RegistryFriendlyByteBuf, ThermosContents> STREAM_CODEC =
        ThermosSlot.STREAM_CODEC.apply(ByteBufCodecs.list(SLOTS))
            .map(ThermosContents::new, ThermosContents::slots);

    public ThermosContents
    {
        slots = List.copyOf(slots);
    }

    public ThermosSlot get(int slot)
    {
        return slots.get(slot);
    }

    public ThermosContents with(int slot, ThermosSlot value)
    {
        final List<ThermosSlot> copy = new ArrayList<>(slots);
        copy.set(slot, value);
        return new ThermosContents(copy);
    }

    public boolean isEmpty()
    {
        for (ThermosSlot slot : slots)
        {
            if (!slot.isEmpty())
            {
                return false;
            }
        }
        return true;
    }
}
