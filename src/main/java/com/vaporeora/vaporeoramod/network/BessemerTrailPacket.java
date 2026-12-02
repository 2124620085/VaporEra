package com.vaporeora.vaporeoramod.network;

import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Full phase-diagram trajectory snapshot sent to the player when opening the
 * Bessemer converter GUI so reopening the screen restores the whole blow path.
 * Points are packed as [carbonMilli0, temp0, carbonMilli1, temp1, ...].
 */
public record BessemerTrailPacket(BlockPos pos, int[] points) implements CustomPacketPayload
{
    public static final int MAX_POINTS = 4096;

    public static final CustomPacketPayload.Type<BessemerTrailPacket> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "bessemer_trail"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BessemerTrailPacket> CODEC = new StreamCodec<>()
    {
        @Override
        public BessemerTrailPacket decode(RegistryFriendlyByteBuf buf)
        {
            final BlockPos pos = buf.readBlockPos();
            final int count = Math.max(0, Math.min(MAX_POINTS, buf.readVarInt()));
            final int[] data = new int[count];
            for (int i = 0; i < count; i++)
            {
                data[i] = buf.readVarInt();
            }
            return new BessemerTrailPacket(pos, data);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, BessemerTrailPacket packet)
        {
            buf.writeBlockPos(packet.pos);
            final int count = Math.min(MAX_POINTS, packet.points.length);
            buf.writeVarInt(count);
            for (int i = 0; i < count; i++)
            {
                buf.writeVarInt(packet.points[i]);
            }
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }
}
