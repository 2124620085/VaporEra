package com.vaporeora.vaporeoramod.network;

import com.vaporeora.vaporeoramod.vaporeora;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record TradeShopPreviewPacket(BlockPos pos) implements CustomPacketPayload
{
    public static final Type<TradeShopPreviewPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "trade_shop_preview"));
    public static final StreamCodec<ByteBuf, TradeShopPreviewPacket> CODEC =
        StreamCodec.composite(BlockPos.STREAM_CODEC, TradeShopPreviewPacket::pos, TradeShopPreviewPacket::new);

    @Override
    public Type<TradeShopPreviewPacket> type()
    {
        return TYPE;
    }
}
