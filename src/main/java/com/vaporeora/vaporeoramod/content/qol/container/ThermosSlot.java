package com.vaporeora.vaporeoramod.content.qol.container;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * One thermos slot. Besides the item, we remember the temperature and the
 * calendar tick at which it was last updated. This makes insulation work even
 * while the thermos is sitting in a chest and not receiving inventory ticks.
 */
public record ThermosSlot(ItemStack stack, float temperature, long tick)
{
    public static final ThermosSlot EMPTY = new ThermosSlot(ItemStack.EMPTY, 0f, 0L);

    public static final Codec<ThermosSlot> CODEC = RecordCodecBuilder.create(i -> i.group(
        ItemStack.OPTIONAL_CODEC.fieldOf("item").forGetter(ThermosSlot::stack),
        Codec.FLOAT.optionalFieldOf("temperature", 0f).forGetter(ThermosSlot::temperature),
        Codec.LONG.optionalFieldOf("tick", 0L).forGetter(ThermosSlot::tick)
    ).apply(i, ThermosSlot::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ThermosSlot> STREAM_CODEC = StreamCodec.composite(
        ItemStack.OPTIONAL_STREAM_CODEC, ThermosSlot::stack,
        ByteBufCodecs.FLOAT, ThermosSlot::temperature,
        ByteBufCodecs.VAR_LONG, ThermosSlot::tick,
        ThermosSlot::new);

    public ThermosSlot
    {
        stack = stack.copy();
    }

    public boolean isEmpty()
    {
        return stack.isEmpty();
    }
}
