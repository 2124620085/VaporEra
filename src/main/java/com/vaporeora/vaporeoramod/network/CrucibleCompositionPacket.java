package com.vaporeora.vaporeoramod.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CrucibleCompositionPacket(int menuId, CompoundTag contents) implements CustomPacketPayload
{
    public static final Type<CrucibleCompositionPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("vaporeora", "crucible_composition"));
    public static final StreamCodec<ByteBuf, CrucibleCompositionPacket> CODEC =
        StreamCodec.composite(ByteBufCodecs.VAR_INT, CrucibleCompositionPacket::menuId,
            ByteBufCodecs.COMPOUND_TAG, CrucibleCompositionPacket::contents, CrucibleCompositionPacket::new);

    @Override public Type<CrucibleCompositionPacket> type() { return TYPE; }
}
