package com.vaporeora.vaporeoramod.network;

import com.vaporeora.vaporeoramod.client.ClientBessemerTrail;
import com.vaporeora.vaporeoramod.content.crucible.LargeCrucibleMenu;
import com.vaporeora.vaporeoramod.client.ClientBreathStatus;
import com.vaporeora.vaporeoramod.client.ClientToxinStatus;
import com.vaporeora.vaporeoramod.client.ClientTradeShopPreview;
import com.vaporeora.vaporeoramod.content.qol.backpack.BackpackOpener;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class ModNetwork
{
    private ModNetwork()
    {
    }

    public static void register(RegisterPayloadHandlersEvent event)
    {
        final var registrar = event.registrar("1");
        registrar.playToClient(CrucibleCompositionPacket.TYPE, CrucibleCompositionPacket.CODEC,
            (payload, context) -> context.enqueueWork(() -> {
                if (context.player().containerMenu instanceof LargeCrucibleMenu menu && menu.containerId == payload.menuId())
                    menu.updateComposition(payload.contents());
            }));
        registrar.playToClient(
            ToxinStatusPacket.TYPE,
            ToxinStatusPacket.CODEC,
            (payload, context) -> context.enqueueWork(() -> ClientToxinStatus.update(payload))
        );
        registrar.playToClient(
            BreathStatusPacket.TYPE,
            BreathStatusPacket.CODEC,
            (payload, context) -> context.enqueueWork(() -> ClientBreathStatus.update(payload))
        );
        registrar.playToClient(
            BessemerTrailPacket.TYPE,
            BessemerTrailPacket.CODEC,
            (payload, context) -> context.enqueueWork(() -> ClientBessemerTrail.apply(payload))
        );
        registrar.playToClient(TradeShopPreviewPacket.TYPE, TradeShopPreviewPacket.CODEC,
            (payload, context) -> context.enqueueWork(() -> ClientTradeShopPreview.start(payload.pos())));
        registrar.playToServer(
            OpenBackpackPacket.TYPE,
            OpenBackpackPacket.CODEC,
            (payload, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player)
                {
                    BackpackOpener.open(player);
                }
            })
        );
    }
}
