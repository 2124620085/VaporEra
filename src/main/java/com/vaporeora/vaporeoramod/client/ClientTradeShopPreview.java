package com.vaporeora.vaporeoramod.client;

import com.vaporeora.vaporeoramod.content.trade.TradePostBlock;
import com.vaporeora.vaporeoramod.content.trade.TradeShopLayout;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = vaporeora.MODID, value = Dist.CLIENT)
public final class ClientTradeShopPreview
{
    private static final int DURATION = 12 * 20;
    private static final int REFRESH_INTERVAL = 8;
    private static final double[] CORNERS = {0.08, 0.92};
    private static final DustParticleOptions FLOOR = dust(1.0f, 0.73f, 0.23f);
    private static final DustParticleOptions ROOF = dust(0.33f, 0.78f, 1.0f);
    private static final DustParticleOptions FIXTURE = dust(0.38f, 1.0f, 0.55f);
    private static final DustParticleOptions BLOCKED_ENTRY = dust(1.0f, 0.32f, 0.24f);

    private record Preview(ClientLevel level, BlockPos core, BlockState shop, long started) {}
    private static Preview preview;

    private ClientTradeShopPreview() {}

    public static void start(BlockPos core)
    {
        final ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !level.hasChunkAt(core)) return;
        final BlockState shop = level.getBlockState(core);
        if (!(shop.getBlock() instanceof TradePostBlock)) return;
        preview = new Preview(level, core, shop, level.getGameTime());
        render(preview);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event)
    {
        if (preview == null) return;
        final var minecraft = Minecraft.getInstance();
        final var level = preview.level();
        if (minecraft.level != level || minecraft.player == null
            || !preview.core().closerToCenterThan(minecraft.player.position(), 20)
            || !level.hasChunkAt(preview.core()) || level.getBlockState(preview.core()) != preview.shop())
        {
            preview = null;
            return;
        }

        final long elapsed = level.getGameTime() - preview.started();
        if (elapsed >= DURATION) preview = null;
        else if (elapsed > 0 && elapsed % REFRESH_INTERVAL == 0) render(preview);
    }

    private static void render(Preview active)
    {
        TradeShopLayout.previewMissing(active.level(), active.core(), active.shop(), (pos, kind) -> {
            final DustParticleOptions particle = switch (kind)
            {
                case FLOOR -> FLOOR;
                case ROOF -> ROOF;
                case ENTRY -> BLOCKED_ENTRY;
                default -> FIXTURE;
            };
            for (double x : CORNERS)
                for (double y : CORNERS)
                    for (double z : CORNERS)
                        active.level().addParticle(particle,
                            pos.getX() + x, pos.getY() + y + 0.09, pos.getZ() + z, 0, 0, 0);
        });
    }

    private static DustParticleOptions dust(float red, float green, float blue)
    {
        return new DustParticleOptions(new Vector3f(red, green, blue), 1.1f);
    }
}
