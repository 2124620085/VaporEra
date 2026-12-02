package com.vaporeora.vaporeoramod.network;

import com.vaporeora.vaporeoramod.content.toxic.ToxinData;
import com.vaporeora.vaporeoramod.recipe.RoastingHazard;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Compact server-to-client snapshot for the pathology screen. Sent once per
 * second; the payload is a few small integer/boolean arrays.
 */
public record ToxinStatusPacket(
    int[] acute,
    int[] chronic,
    int[] stage,
    boolean[] active,
    boolean[] courseReady,
    boolean[] coursePaused
) implements CustomPacketPayload
{
    public static final CustomPacketPayload.Type<ToxinStatusPacket> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "toxin_status"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ToxinStatusPacket> CODEC = new StreamCodec<>()
    {
        @Override
        public ToxinStatusPacket decode(RegistryFriendlyByteBuf buf)
        {
            final int n = buf.readVarInt();
            final int[] acute = new int[n];
            final int[] chronic = new int[n];
            final int[] stage = new int[n];
            final boolean[] active = new boolean[n];
            final boolean[] courseReady = new boolean[n];
            final boolean[] coursePaused = new boolean[n];
            for (int i = 0; i < n; i++)
            {
                acute[i] = buf.readVarInt();
                chronic[i] = buf.readVarInt();
                stage[i] = buf.readVarInt();
            }
            for (int i = 0; i < n; i++)
            {
                active[i] = buf.readBoolean();
                courseReady[i] = buf.readBoolean();
                coursePaused[i] = buf.readBoolean();
            }
            return new ToxinStatusPacket(acute, chronic, stage, active, courseReady, coursePaused);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, ToxinStatusPacket packet)
        {
            final int n = packet.acute.length;
            buf.writeVarInt(n);
            for (int i = 0; i < n; i++)
            {
                buf.writeVarInt(packet.acute[i]);
                buf.writeVarInt(packet.chronic[i]);
                buf.writeVarInt(packet.stage[i]);
            }
            for (int i = 0; i < n; i++)
            {
                buf.writeBoolean(packet.active[i]);
                buf.writeBoolean(packet.courseReady[i]);
                buf.writeBoolean(packet.coursePaused[i]);
            }
        }
    };

    public static ToxinStatusPacket of(ServerPlayer player)
    {
        final RoastingHazard[] hazards = RoastingHazard.values();
        final int n = hazards.length;
        final int[] acute = new int[n];
        final int[] chronic = new int[n];
        final int[] stage = new int[n];
        final boolean[] active = new boolean[n];
        final boolean[] courseReady = new boolean[n];
        final boolean[] coursePaused = new boolean[n];
        final ToxinData data = ToxinData.get(player);

        for (RoastingHazard hazard : hazards)
        {
            final int i = hazard.ordinal();
            acute[i] = data.getAcute(hazard);
            chronic[i] = data.getChronic(hazard);
            stage[i] = data.getStage(hazard);
            active[i] = acute[i] > 0 || data.isSymptomActive(player, hazard);
            if (hazard.causesChronic() && chronic[i] > 0)
            {
                coursePaused[i] = data.isExposedToday(player, hazard);
                courseReady[i] = !coursePaused[i] && !data.isCourseTakenToday(player, hazard);
            }
        }

        return new ToxinStatusPacket(acute, chronic, stage, active, courseReady, coursePaused);
    }

    public static ToxinStatusPacket empty()
    {
        final int n = RoastingHazard.values().length;
        return new ToxinStatusPacket(new int[n], new int[n], new int[n],
            new boolean[n], new boolean[n], new boolean[n]);
    }

    @Override
    public Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }
}
