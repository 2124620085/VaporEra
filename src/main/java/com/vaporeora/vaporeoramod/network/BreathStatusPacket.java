package com.vaporeora.vaporeoramod.network;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.breath.AshCanAir;
import com.vaporeora.vaporeoramod.content.breath.BreathData;
import com.vaporeora.vaporeoramod.content.breath.BreathEnvironment;
import com.vaporeora.vaporeoramod.content.breath.BreathManager;
import com.vaporeora.vaporeoramod.content.breath.RespiratorItem;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Small server-to-client breath snapshot, sent once per second. The HUD and
 * the pathology page both read it; no client-side simulation is needed.
 */
public record BreathStatusPacket(
    int oxygen,
    int maxOxygen,
    int environment,
    boolean freshAir,
    int respiratorAir,
    int respiratorMax
) implements CustomPacketPayload
{
    public static final CustomPacketPayload.Type<BreathStatusPacket> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "breath_status"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BreathStatusPacket> CODEC = new StreamCodec<>()
    {
        @Override
        public BreathStatusPacket decode(RegistryFriendlyByteBuf buf)
        {
            return new BreathStatusPacket(
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readVarInt()
            );
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, BreathStatusPacket packet)
        {
            buf.writeVarInt(packet.oxygen);
            buf.writeVarInt(packet.maxOxygen);
            buf.writeVarInt(packet.environment);
            buf.writeBoolean(packet.freshAir);
            buf.writeVarInt(packet.respiratorAir);
            buf.writeVarInt(packet.respiratorMax);
        }
    };

    public static BreathStatusPacket of(ServerPlayer player)
    {
        if (!Config.OXYGEN_ENABLED.get() || !BreathManager.appliesTo(player))
        {
            return empty();
        }
        if ((player.isCreative() || player.isSpectator()) && !Config.OXYGEN_AFFECTS_CREATIVE.get())
        {
            return empty();
        }

        final AshCanAir.Effect ashEffect = AshCanAir.effectFor(player);
        final int max = Math.max(1, Math.round(Config.BREATH_MAX.get() * ashEffect.maxBreathMultiplier()));
        final BreathData data = BreathData.get(player);
        final int oxygen = (int) Math.round(Math.max(0.0F, Math.min(max, data.getOxygen(max))));
        final BreathEnvironment environment = BreathManager.environmentFor(player);
        final ItemStack respirator = BreathManager.findRespirator(player);
        final int respiratorAir = RespiratorItem.getAir(respirator);
        final int respiratorMax = respirator.isEmpty() ? 0 : RespiratorItem.MAX_AIR;

        return new BreathStatusPacket(oxygen, max, environment.ordinal(),
            BreathManager.isFreshAir(player), respiratorAir, respiratorMax);
    }

    public static BreathStatusPacket empty()
    {
        return new BreathStatusPacket(0, 0, BreathEnvironment.SAFE.ordinal(), false, 0, 0);
    }

    @Override
    public Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }
}
