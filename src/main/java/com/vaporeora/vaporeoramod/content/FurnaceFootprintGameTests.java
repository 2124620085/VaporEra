package com.vaporeora.vaporeoramod.content;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.content.converting.ConvertingFurnaceBlockEntity;
import com.vaporeora.vaporeoramod.content.smelting.SmeltingFurnaceBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("vaporeora")
@PrefixGameTestTemplate(false)
public final class FurnaceFootprintGameTests
{
    @GameTest(template = "compost_tower_test")
    public static void largeFurnacePlacement(GameTestHelper helper)
    {
        verify(helper, ModBlocks.CONVERTING_FURNACE.get(), FurnaceFootprint.CONVERTING, 3);
        verify(helper, ModBlocks.SMELTING_FURNACE.get(), FurnaceFootprint.SMELTING, 4);
        helper.succeed();
    }

    @GameTest(template = "compost_tower_test")
    public static void furnaceBatchAndStructure(GameTestHelper helper)
    {
        var level = helper.getLevel();
        var core = helper.absolutePos(new BlockPos(1, 1, 1));
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        for (boolean smelting : new boolean[]{false, true})
        {
            Block block = smelting ? ModBlocks.SMELTING_FURNACE.get() : ModBlocks.CONVERTING_FURNACE.get();
            var state = block.defaultBlockState();
            level.setBlockAndUpdate(core, state);
            block.setPlacedBy(level, core, state, null, ItemStack.EMPTY);
            var entity = level.getBlockEntity(core);
            var furnace = smelting ? (SmeltingFurnaceBlockEntity) entity : null;
            var converter = smelting ? null : (ConvertingFurnaceBlockEntity) entity;
            var inventory = smelting ? furnace.getInventory() : converter.getInventory();
            var input = new ItemStack(smelting ? ModItems.BISMUTH_CALCINE.get() : ModItems.COPPER_MATTE.get(), 10);
            inventory.setStackInSlot(0, input.copy());
            Runnable tick = smelting ? furnace::serverTick : converter::serverTick;
            java.util.function.IntSupplier progress = smelting ? furnace::getProgress : converter::getProgress;
            tick.run();
            var saved = entity.saveWithoutMetadata(level.registryAccess());
            saved.putInt("Progress", 42);
            entity.loadWithComponents(saved, level.registryAccess());
            tick.run();
            helper.assertTrue(inventory.insertItem(0, input.copy(), false).isEmpty() && progress.getAsInt() == 42, "Refill reset batch");
            var menu = ((net.minecraft.world.MenuProvider) entity).createMenu(1, player.getInventory(), player);
            player.setPos(core.getX() + 3, core.getY(), core.getZ());
            helper.assertTrue(menu.stillValid(player), "Nearby menu closed");
            player.setPos(core.getX() + 10, core.getY(), core.getZ());
            helper.assertTrue(!menu.stillValid(player), "Remote menu retained");
            level.setBlockAndUpdate(core.east(), Blocks.STONE.defaultBlockState());
            tick.run();
            helper.assertTrue((smelting ? furnace.getStatus().name() : converter.getStatus().name()).equals("INCOMPLETE")
                && progress.getAsInt() == 42 && level.getBlockState(core.east()).is(Blocks.STONE), "Broken furnace did not pause");
            inventory.extractItem(0, 11, false);
            helper.assertTrue(progress.getAsInt() == 0, "Insufficient input kept progress");
            level.removeBlock(core.east(), false);
            level.destroyBlock(core, false);
        }
        helper.succeed();
    }

    @GameTest(template = "compost_tower_test")
    public static void resumesMetalDeliveryOnce(GameTestHelper helper)
    {
        var level = helper.getLevel();
        var core = helper.absolutePos(new BlockPos(1, 1, 1));
        var block = ModBlocks.SMELTING_FURNACE.get();
        var state = block.defaultBlockState();
        level.setBlockAndUpdate(core, state);
        block.setPlacedBy(level, core, state, null, ItemStack.EMPTY);
        var furnace = (SmeltingFurnaceBlockEntity) level.getBlockEntity(core);
        var saved = furnace.saveWithoutMetadata(level.registryAccess());
        saved.putString("PendingMetal", "copper");
        saved.putInt("PendingMb", 17);
        furnace.loadWithComponents(saved, level.registryAccess());
        furnace.serverTick();
        var retry = furnace.saveWithoutMetadata(level.registryAccess());
        helper.assertTrue(retry.getInt("PendingMb") == 17, "Missing crucible lost metal");
        furnace.loadWithComponents(retry, level.registryAccess());
        var outlet = core.above(4);
        level.setBlockAndUpdate(outlet, net.dries007.tfc.common.blocks.TFCBlocks.CRUCIBLE.get().defaultBlockState());
        var crucible = (net.dries007.tfc.common.blockentities.CrucibleBlockEntity) level.getBlockEntity(outlet);
        furnace.serverTick();
        furnace.serverTick();
        helper.assertTrue(crucible.getSidedFluidInventory(Direction.UP).getFluidInTank(0).getAmount() == 17
            && furnace.saveWithoutMetadata(level.registryAccess()).getInt("PendingMb") == 0, "Metal lost or duplicated");
        level.removeBlock(outlet, false);
        level.destroyBlock(core, false);
        helper.succeed();
    }

    private static void verify(GameTestHelper helper, Block block, FurnaceFootprint footprint, int height)
    {
        var level = helper.getLevel();
        BlockPos core = helper.absolutePos(new BlockPos(2, 1, 2));
        for (Direction front : Direction.Plane.HORIZONTAL)
        {
            BlockPos roof = core.above(height - 1);
            level.setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
            helper.assertTrue(!footprint.canPlace(level, core, front), "Blocked roof accepted");
            level.removeBlock(roof, false);
            helper.assertTrue(footprint.canPlace(level, core, front), "Placement blocked for " + front);
            var state = block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, front);
            level.setBlockAndUpdate(core, state);
            block.setPlacedBy(level, core, state, null, ItemStack.EMPTY);
            var climber = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            Direction side = front.getCounterClockWise();
            for (int y = 0; y < height; y++)
            {
                BlockPos rung = core.relative(side).above(y);
                BlockPos opposite = core.relative(side.getOpposite()).above(y);
                helper.assertTrue(!level.getBlockState(opposite).isLadder(level, opposite, climber), "Wrong ladder side");
                climber.setPos(rung.getX()+0.5+side.getStepX()*0.45, rung.getY(), rung.getZ()+0.5+side.getStepZ()*0.45);
                helper.assertTrue(climber.onClimbable() == (footprint == FurnaceFootprint.SMELTING), "Wrong ladder at " + rung);
                if (footprint == FurnaceFootprint.SMELTING)
                {
                    helper.assertTrue(level.noCollision(climber), "Blocked rung " + rung);
                    helper.assertTrue(!level.noCollision(climber.getBoundingBox().move(-side.getStepX()*0.05, 0, -side.getStepZ()*0.05)), "Missing ladder contact");
                }

            }
            if (footprint == FurnaceFootprint.SMELTING)
            {
                BlockPos landing = core.relative(side);
                climber.setPos(landing.getX()+0.5, core.getY()+58/16.0, landing.getZ()+0.5);
                helper.assertTrue(level.noCollision(climber) && !level.noCollision(climber.getBoundingBox().move(0,-0.01,0)), "Invalid landing");
            }
            helper.assertTrue(FurnaceFootprint.adjacentPort(level, core, Direction.UP, 1).equals(core.above(height)), "Roof outlet");
            helper.assertTrue(FurnaceFootprint.adjacentPort(level, core, front, 0).equals(core.relative(front, 2)), "Front outlet");
            for (BlockPos pos : BlockPos.betweenClosed(core.offset(-1,0,-1), roof.offset(1,0,1)))
            {
                if (!pos.equals(core) && !pos.equals(core.above()))
                    helper.assertTrue(FurnaceExtensionBlock.belongsTo(level.getBlockState(pos), pos, core), "Missing part " + pos);
            }
            level.destroyBlock(core, false);
            for (BlockPos pos : BlockPos.betweenClosed(core.offset(-1,0,-1), roof.offset(1,0,1)))
                helper.assertTrue(level.isEmptyBlock(pos), "Part left behind at " + pos);
        }
    }
}
