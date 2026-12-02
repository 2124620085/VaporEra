package com.vaporeora.vaporeoramod.client;

import com.vaporeora.vaporeoramod.content.steelmaking.BessemerConverterBlockEntity;
import com.vaporeora.vaporeoramod.network.BessemerTrailPacket;
import net.minecraft.client.Minecraft;

/**
 * Client-only handler for {@link BessemerTrailPacket} so {@code ModNetwork}
 * never references {@code Minecraft} directly on a dedicated server.
 */
public final class ClientBessemerTrail
{
    private ClientBessemerTrail()
    {
    }

    public static void apply(BessemerTrailPacket payload)
    {
        final var level = Minecraft.getInstance().level;
        if (level != null
            && level.getBlockEntity(payload.pos()) instanceof BessemerConverterBlockEntity converter)
        {
            converter.setClientTrail(payload.points());
        }
    }
}
