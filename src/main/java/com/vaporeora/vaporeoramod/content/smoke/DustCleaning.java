package com.vaporeora.vaporeoramod.content.smoke;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.toxic.ToxinExposureManager;
import com.vaporeora.vaporeoramod.recipe.DustKind;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Shared "opening a dust container is dangerous" logic for the settling
 * chamber and the large ash can. The configured dose is converted into whole
 * expose() calls (20 points each) and each call picks a kind proportionally to
 * the stored mixture.
 */
public final class DustCleaning
{
    private DustCleaning()
    {
    }

    public static void apply(Player player, int arsenic, int zinc, int iron)
    {
        if (!(player instanceof ServerPlayer serverPlayer))
        {
            return;
        }
        if (player.isCreative() && !Config.ROASTING_FURNACE_HAZARD_AFFECTS_CREATIVE.get())
        {
            return;
        }

        final int total = arsenic + zinc + iron;
        final int dose = Math.max(0, Config.SMOKE_DUST_CLEANING_DOSE.get());
        final int calls = dose / 20;
        if (total <= 0 || calls <= 0)
        {
            return;
        }

        for (int i = 0; i < calls; i++)
        {
            final int roll = serverPlayer.getRandom().nextInt(total);
            final DustKind kind;
            if (roll < arsenic)
            {
                kind = DustKind.ARSENIC;
            }
            else if (roll < arsenic + zinc)
            {
                kind = DustKind.ZINC;
            }
            else
            {
                kind = DustKind.IRON;
            }
            ToxinExposureManager.expose(serverPlayer, kind.getHazard());
        }
    }
}
