package com.vaporeora.vaporeoramod.content.breath;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("vaporeora")
@PrefixGameTestTemplate(false)
public final class BreathGameTests
{
    @GameTest(template = "algae_pond_test")
    public static void surfaceWithFeetInWater(GameTestHelper helper)
    {
        final var water = net.minecraft.world.level.block.Blocks.WATER;
        helper.setBlock(2, 1, 2, water);
        helper.setBlock(2, 2, 2, water);
        final var pos = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
        final var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        final DiveState dive = new DiveState();
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.baseTick();
        final float oxygen = dive.advance(600, 1200, DiveState.submerged(player), 4, 16);
        helper.assertTrue(oxygen == 596, "Submerged eyes must drain");
        player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
        player.baseTick();
        helper.assertTrue(player.isInWater(), "Feet must remain wet");
        helper.assertTrue(dive.advance(oxygen, 1200, DiveState.submerged(player), 4, 16) == 612,
            "First exposed tick must recover");
        helper.succeed();
    }

    @GameTest(template = "algae_pond_test")
    public static void diveAndSurface(GameTestHelper helper)
    {
        final DiveState dive = new DiveState();
        float oxygen = 1200;
        for (int tick = 1; tick <= 340; tick++)
        {
            oxygen = dive.advance(oxygen, 1200, true, 4, 16);
            helper.assertTrue(oxygen == Math.max(0, 1200 - tick * 4), "Dive reserve " + tick);
            helper.assertTrue(dive.damageDue() == (tick == 320 || tick == 340), "Drowning " + tick);
        }
        for (int tick = 1; tick <= 76; tick++)
        {
            oxygen = dive.advance(oxygen, 1200, false, 0, 16);
            helper.assertTrue(!dive.damageDue() && oxygen == Math.min(1200, tick * 16), "Surface " + tick);
        }
        helper.succeed();
    }
}
