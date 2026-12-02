package com.vaporeora.vaporeoramod.content.steelmaking;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 3x3x3 open steel frame around the controller.
 *
 * Local coordinates:
 * <ul>
 *     <li>x = -1..1 to the right of the controller</li>
 *     <li>back = 0..2 away from the controller's front face</li>
 *     <li>y = 0..2 above the controller</li>
 * </ul>
 *
 * The frame is a perimeter cage: a base ring, two side walls, a back wall and
 * a top ring. The middle centre holds the vessel; the front opening and
 * the cells above and below the vessel stay clear for the pour animation.
 */
public final class BessemerConverterStructure
{
    public static boolean isValid(Level level, BlockPos controller, Direction facing)
    {
        final Direction right = facing.getCounterClockWise();
        final Direction back = facing.getOpposite();

        for (int y = 0; y <= 2; y++)
        {
            for (int x = -1; x <= 1; x++)
            {
                for (int b = 0; b <= 2; b++)
                {
                    final boolean perimeter = x == -1 || x == 1 || b == 0 || b == 2;
                    if (!perimeter)
                    {
                        continue;
                    }

                    // Front centre: the controller at the base, air above it.
                    if (x == 0 && b == 0)
                    {
                        if (y > 0 && !level.getBlockState(offset(controller, right, back, x, y, b)).isAir())
                        {
                            return false;
                        }
                        continue;
                    }

                    final BlockPos pos = offset(controller, right, back, x, y, b);
                    if (!level.getBlockState(pos).is(ModBlocks.BESSEMER_CONVERTER_FRAME.get()))
                    {
                        return false;
                    }
                }
            }
        }

        if (!level.getBlockState(offset(controller, right, back, 0, 1, 1)).is(ModBlocks.BESSEMER_CONVERTER_VESSEL.get())
            || !level.getBlockState(offset(controller, right, back, 0, 2, 1)).isAir())
        {
            return false;
        }

        // The vessel's bottom swings into the centre-bottom cell when it pours;
        // keep it clear so the 55-degree pose does not clip a frame block.
        final BlockPos bottomCentre = offset(controller, right, back, 0, 0, 1);
        if (!level.getBlockState(bottomCentre).isAir())
        {
            return false;
        }

        return true;
    }

    /**
     * Hides (or restores) the frame, vessel and controller models once the
     * machine is formed. The BER then draws the cage and the animated vessel.
     */
    public static void setFormed(Level level, BlockPos controller, Direction facing, boolean formed)
    {
        final Direction right = facing.getCounterClockWise();
        final Direction back = facing.getOpposite();

        for (int y = 0; y <= 2; y++)
        {
            for (int x = -1; x <= 1; x++)
            {
                for (int b = 0; b <= 2; b++)
                {
                    final boolean perimeter = x == -1 || x == 1 || b == 0 || b == 2;
                    if (!perimeter || (x == 0 && b == 0 && y > 0))
                    {
                        continue;
                    }

                    final BlockPos pos = offset(controller, right, back, x, y, b);
                    final BlockState state = level.getBlockState(pos);
                    if (state.is(ModBlocks.BESSEMER_CONVERTER_FRAME.get())
                        && state.getValue(BessemerConverterFrameBlock.FORMED) != formed)
                    {
                        level.setBlock(pos, state.setValue(BessemerConverterFrameBlock.FORMED, formed),
                            Block.UPDATE_CLIENTS);
                    }
                }
            }
        }

        final BlockPos vessel = offset(controller, right, back, 0, 1, 1);
        final BlockState vesselState = level.getBlockState(vessel);
        if (vesselState.is(ModBlocks.BESSEMER_CONVERTER_VESSEL.get())
            && vesselState.getValue(BessemerConverterFrameBlock.FORMED) != formed)
        {
            level.setBlock(vessel, vesselState.setValue(BessemerConverterFrameBlock.FORMED, formed), Block.UPDATE_CLIENTS);
        }

        final BlockState controllerState = level.getBlockState(controller);
        if (controllerState.is(ModBlocks.BESSEMER_CONVERTER.get())
            && controllerState.getValue(BessemerConverterBlock.FORMED) != formed)
        {
            level.setBlock(controller, controllerState.setValue(BessemerConverterBlock.FORMED, formed),
                Block.UPDATE_CLIENTS);
        }
    }

    private static BlockPos offset(BlockPos controller, Direction right, Direction back, int x, int y, int b)
    {
        return controller.offset(
            right.getStepX() * x + back.getStepX() * b,
            y,
            right.getStepZ() * x + back.getStepZ() * b
        );
    }

    private BessemerConverterStructure()
    {
    }
}
