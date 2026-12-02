package com.vaporeora.vaporeoramod.content.hammer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Hammering state stored on a bloom-like item (kiln briquette, sponge iron
 * bloom). Keeping it on the item stack makes the same logic work on TFC
 * anvils, the VaporEora hammer anvil and the mechanical hammer, without
 * touching TFC's anvil block entity.
 */
public record BloomProgress(int integrity, int maxIntegrity, int progress, int hitsPerRound)
{
    public static final Codec<BloomProgress> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.INT.fieldOf("integrity").forGetter(BloomProgress::integrity),
        Codec.INT.fieldOf("max_integrity").forGetter(BloomProgress::maxIntegrity),
        Codec.INT.fieldOf("progress").forGetter(BloomProgress::progress),
        Codec.INT.fieldOf("hits_per_round").forGetter(BloomProgress::hitsPerRound)
    ).apply(instance, BloomProgress::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, BloomProgress> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, BloomProgress::integrity,
        ByteBufCodecs.VAR_INT, BloomProgress::maxIntegrity,
        ByteBufCodecs.VAR_INT, BloomProgress::progress,
        ByteBufCodecs.VAR_INT, BloomProgress::hitsPerRound,
        BloomProgress::new);

    public static final BloomProgress EMPTY = new BloomProgress(0, 0, 0, 1);

    public BloomProgress
    {
        integrity = Math.max(0, integrity);
        maxIntegrity = Math.max(0, maxIntegrity);
        progress = Math.max(0, progress);
        hitsPerRound = Math.max(1, hitsPerRound);
    }
}
