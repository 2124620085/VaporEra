package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A scanned greenhouse. The interior set contains every non-shell position
 * inside the greenhouse, including crop blocks and the controller itself.
 */
public record GreenhouseArea(
    BlockPos controller,
    BoundingBox box,
    LongSet interior,
    int tier,
    GreenhouseMaterial material,
    GreenhouseClimate climate,
    GreenhouseEffects effects
)
{
    public boolean contains(BlockPos pos)
    {
        return box.isInside(pos) && interior.contains(pos.asLong());
    }

    /**
     * Crops and fruit-tree blocks may not be present in the interior set when
     * the shell was scanned before they were planted. Checking the six
     * neighbours makes the temperature lookup robust for those blocks.
     */
    public boolean containsNearby(BlockPos pos)
    {
        if (contains(pos))
        {
            return true;
        }
        for (Direction direction : Direction.values())
        {
            if (contains(pos.relative(direction)))
            {
                return true;
            }
        }
        return false;
    }
}
