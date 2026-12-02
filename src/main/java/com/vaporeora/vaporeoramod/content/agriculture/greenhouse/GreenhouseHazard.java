package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

import com.vaporeora.vaporeoramod.content.agriculture.fertigation.FertigationTankBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.fertigation.LiquidFertilizerProfile;
import net.dries007.tfc.common.blocks.crop.ICropBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * "Burned seedlings" hazard.
 *
 * <p>If a liquid fertilizer tank containing fertilizer is placed inside a
 * valid greenhouse, the fertilizer fumes kill TFC crops in the greenhouse.
 * The player is expected to move the tank outside and feed the interior
 * through a greenhouse port.</p>
 */
public final class GreenhouseHazard
{
    /**
     * @return true if a fertilizer-containing tank was found inside the
     * greenhouse (and crops were withered this pass).
     */
    public static boolean tick(ServerLevel level, GreenhouseArea area)
    {
        boolean hazard = false;
        for (long packed : area.interior())
        {
            final BlockPos pos = BlockPos.of(packed);
            if (level.getBlockEntity(pos) instanceof FertigationTankBlockEntity tank
                && LiquidFertilizerProfile.forStack(tank.getTank().getFluid()) != null)
            {
                hazard = true;
                break;
            }
        }
        if (!hazard)
        {
            return false;
        }

        for (long packed : area.interior())
        {
            final BlockPos pos = BlockPos.of(packed);
            final BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof ICropBlock crop))
            {
                continue;
            }
            // Double crops: only trigger from the bottom part; the crop's own
            // die() handles the top part.
            if (level.getBlockState(pos.below()).getBlock() == state.getBlock())
            {
                continue;
            }
            crop.die(level, pos, state, false);
        }
        return true;
    }

    private GreenhouseHazard()
    {
    }
}
