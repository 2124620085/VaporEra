package com.vaporeora.vaporeoramod.content.crucible;

import java.util.ArrayList;
import java.util.List;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.dries007.tfc.common.blocks.devices.BellowsBlock;
import net.dries007.tfc.common.fluids.TFCFluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

final class LargeCrucibleStructure
{
    private record Cell(int right, int height, int back, boolean air, boolean basin) {}

    private static final List<Cell> CELLS = createLayout();
    private static final Cell HEAT_PORT = new Cell(1, 0, 1, false, false);

    static BlockPos lidPos(BlockPos controller, Direction front)
    {
        return controller.relative(front.getOpposite()).above(2);
    }

    static boolean syncLid(Level level, BlockPos controller, Direction front, boolean closed)
    {
        final BlockPos pos = lidPos(controller, front);
        if (!level.hasChunkAt(pos)) return false;
        final BlockState current = level.getBlockState(pos);
        final Block plate = ModBlocks.LARGE_CRUCIBLE_LID_COLLISION.get();
        if (!closed) return !current.is(plate) || level.removeBlock(pos, false);
        if (current.is(plate)) return true;
        if (!current.isAir() || !level.setBlock(pos, plate.defaultBlockState(), Block.UPDATE_ALL)) return false;
        level.scheduleTick(pos, plate, LargeCrucibleLidBlock.OWNER_CHECK_INTERVAL);
        return true;
    }

    static BlockPos heatPort(BlockPos controller, Direction front)
    {
        return position(controller, front, HEAT_PORT);
    }

    static IFluidHandler receiver(Level level, BlockPos pos)
    {
        return level.hasChunkAt(pos) ? level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP) : null;
    }

    private static boolean acceptsMetal(Level level, BlockPos pos)
    {
        final IFluidHandler handler = receiver(level, pos);
        if (handler == null) return false;
        for (var metal : TFCFluids.METALS.values())
        {
            final FluidStack probe = new FluidStack(metal.getSource(), 1);
            for (int tank = 0; tank < handler.getTanks(); tank++)
            {
                if (handler.isFluidValid(tank, probe)) return true;
            }
        }
        return false;
    }

    static LargeCrucibleBlockEntity findTapOwner(Level level, BlockPos tap, Direction front)
    {
        return findFormedController(level, tap.below(), front);
    }

    static LargeCrucibleBlockEntity findAirPortOwner(Level level, BlockPos port)
    {
        for (Direction outside : Direction.Plane.HORIZONTAL)
        {
            final Direction front = outside.getCounterClockWise();
            final BlockPos bellows = port.relative(outside);
            if (!level.hasChunkAt(bellows)) continue;
            final BlockState state = level.getBlockState(bellows);
            if (!(state.getBlock() instanceof BellowsBlock) || state.getValue(BellowsBlock.FACING) != outside.getOpposite()) continue;
            final LargeCrucibleBlockEntity owner = findFormedController(level, port.relative(outside.getOpposite()), front);
            if (owner != null) return owner;
        }
        return null;
    }

    private static LargeCrucibleBlockEntity findFormedController(Level level, BlockPos controller, Direction front)
    {
        if (!level.hasChunkAt(controller)) return null;
        final BlockState state = level.getBlockState(controller);
        return state.is(ModBlocks.LARGE_CRUCIBLE.get()) && state.getValue(LargeCrucibleBlock.FACING) == front
            && state.getValue(LargeCrucibleBlock.FORMED)
            && level.getBlockEntity(controller) instanceof LargeCrucibleBlockEntity crucible ? crucible : null;
    }

    private static List<Cell> createLayout()
    {
        final List<Cell> cells = new ArrayList<>();
        for (int height = 0; height < 3; height++)
        {
            for (int right = -1; right <= 1; right++)
            {
                for (int back = 0; back <= 2; back++)
                {
                    if (height == 0 && right == 0 && back == 0) continue;
                    cells.add(new Cell(right, height, back, height > 0 && right == 0 && back == 1, false));
                }
            }
        }
        cells.add(new Cell(0, 0, -1, false, true));
        return List.copyOf(cells);
    }

    private static BlockPos position(BlockPos controller, Direction front, Cell cell)
    {
        return controller.relative(front.getClockWise(), cell.right()).above(cell.height())
            .relative(front.getOpposite(), cell.back());
    }

    private static boolean matchesPart(BlockState state, Cell cell)
    {
        return state.is(cell.basin() ? ModBlocks.LARGE_CRUCIBLE_BASIN.get() : ModBlocks.LARGE_CRUCIBLE_CASING.get());
    }

    static void check(Level level, BlockPos controller, BlockState controllerState)
    {
        final Direction front = controllerState.getValue(LargeCrucibleBlock.FACING);
        final boolean formed = controllerState.getValue(LargeCrucibleBlock.FORMED);
        boolean incomplete = false;
        boolean unloaded = false;
        for (Cell cell : CELLS)
        {
            final BlockPos pos = position(controller, front, cell);
            if (!level.hasChunkAt(pos))
            {
                unloaded = true;
                continue;
            }
            final BlockState state = level.getBlockState(pos);
            if (cell.basin())
            {
                if (!acceptsMetal(level, pos)) incomplete = true;
                continue;
            }
            final boolean lid = cell.air() && cell.height() == 2 && formed && controllerState.getValue(LargeCrucibleBlock.LID_CLOSED)
                && state.is(ModBlocks.LARGE_CRUCIBLE_LID_COLLISION.get());
            if (cell.air() ? !state.isAir() && !lid : !matchesPart(state, cell) || state.getValue(LargeCrucibleBlock.FORMED) != formed)
            {
                incomplete = true;
            }
        }
        if (formed && incomplete || !formed && !incomplete && !unloaded)
        {
            level.setBlock(controller, controllerState.setValue(LargeCrucibleBlock.FORMED, !formed), Block.UPDATE_CLIENTS);
            setParts(level, controller, front, !formed);
        }
        else if (formed && !unloaded)
        {
            syncLid(level, controller, front, controllerState.getValue(LargeCrucibleBlock.LID_CLOSED));
        }
    }

    static void setParts(Level level, BlockPos controller, Direction front, boolean formed)
    {
        syncLid(level, controller, front, formed && level.getBlockState(controller).is(ModBlocks.LARGE_CRUCIBLE.get())
            && level.getBlockState(controller).getValue(LargeCrucibleBlock.LID_CLOSED));
        for (Cell cell : CELLS)
        {
            if (cell.air()) continue;
            final BlockPos pos = position(controller, front, cell);
            if (!level.hasChunkAt(pos)) continue;
            final BlockState state = level.getBlockState(pos);
            if (matchesPart(state, cell) && state.getValue(LargeCrucibleBlock.FORMED) != formed)
            {
                level.setBlock(pos, state.setValue(LargeCrucibleBlock.FORMED, formed), Block.UPDATE_CLIENTS);
                if (formed) level.scheduleTick(pos, state.getBlock(), LargeCruciblePartBlock.OWNER_CHECK_INTERVAL);
            }
        }
    }

    static boolean mayHaveOwner(Level level, BlockPos part, boolean basin)
    {
        for (Direction front : Direction.Plane.HORIZONTAL)
        {
            for (Cell cell : CELLS)
            {
                if (cell.air() || cell.basin() != basin) continue;
                final BlockPos controller = part.relative(front.getClockWise(), -cell.right()).below(cell.height())
                    .relative(front, cell.back());
                if (!level.hasChunkAt(controller)) return true;
                final BlockState state = level.getBlockState(controller);
                if (state.is(ModBlocks.LARGE_CRUCIBLE.get()) && state.getValue(LargeCrucibleBlock.FACING) == front
                    && state.getValue(LargeCrucibleBlock.FORMED)) return true;
            }
        }
        return false;
    }

    static BlockPos findLidController(Level level, BlockPos surface)
    {
        for (Direction front : Direction.Plane.HORIZONTAL)
        {
            for (Cell cell : CELLS)
            {
                if ((cell.air() && !level.getBlockState(surface).is(ModBlocks.LARGE_CRUCIBLE_LID_COLLISION.get())) || cell.basin() || (cell.height() != 2
                    && !(cell.height() == 0 && cell.right() == 0 && cell.back() == 1))) continue;
                final BlockPos controller = surface.relative(front.getClockWise(), -cell.right()).below(cell.height())
                    .relative(front, cell.back());
                if (!level.hasChunkAt(controller)) continue;
                final BlockState state = level.getBlockState(controller);
                if (state.is(ModBlocks.LARGE_CRUCIBLE.get()) && state.getValue(LargeCrucibleBlock.FACING) == front
                    && state.getValue(LargeCrucibleBlock.FORMED)) return controller;
            }
        }
        return null;
    }

    private LargeCrucibleStructure() {}
}
