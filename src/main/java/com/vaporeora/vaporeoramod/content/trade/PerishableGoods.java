package com.vaporeora.vaporeoramod.content.trade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Calendar days are stored so same-day goods can stack. */
public record PerishableGoods(long producedDay, int lifetimeDays)
{
    public static final Codec<PerishableGoods> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.LONG.fieldOf("produced_day").forGetter(PerishableGoods::producedDay),
        Codec.intRange(1, Integer.MAX_VALUE).fieldOf("lifetime_days").forGetter(PerishableGoods::lifetimeDays)
    ).apply(instance, PerishableGoods::new));

    public static final StreamCodec<ByteBuf, PerishableGoods> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public boolean isExpired(long today)
    {
        return remainingDays(today) == 0;
    }

    public long remainingDays(long today)
    {
        if (today <= producedDay)
        {
            return lifetimeDays;
        }
        final long age = today - producedDay;
        return age < 0 || age >= lifetimeDays ? 0 : lifetimeDays - age;
    }
}
