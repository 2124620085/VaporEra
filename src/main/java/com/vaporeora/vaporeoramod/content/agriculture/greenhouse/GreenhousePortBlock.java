package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

import net.minecraft.world.level.block.Block;

/**
 * A universal wall port. It is accepted by {@link GreenhouseShellScanner} as a
 * valid shell block. The block fluid capability registered in ModCapabilities
 * exposes a liquid fertilizer tank placed OUTSIDE the greenhouse to the inside
 * irrigation pipe network. A tank placed inside is not connected and triggers
 * {@link GreenhouseHazard}.
 */
public class GreenhousePortBlock extends Block
{
    public GreenhousePortBlock(Properties properties)
    {
        super(properties);
    }
}
