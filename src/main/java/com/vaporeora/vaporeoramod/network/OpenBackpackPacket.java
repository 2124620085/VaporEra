package com.vaporeora.vaporeoramod.network;

import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client -> server: the player pressed B. The server finds the equipped
 * backpack and opens its menu.
 */
public record OpenBackpackPacket() implements CustomPacketPayload
{
    public static final Type<OpenBackpackPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "open_backpack"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenBackpackPacket> CODEC =
        StreamCodec.unit(new OpenBackpackPacket());

    @Override
    public Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }
}
