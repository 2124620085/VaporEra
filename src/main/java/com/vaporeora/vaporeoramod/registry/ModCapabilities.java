package com.vaporeora.vaporeoramod.registry;

import com.vaporeora.vaporeoramod.content.agriculture.fertigation.FertigationTankBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.fertigation.LiquidFertilizerProfile;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseManager;
import com.vaporeora.vaporeoramod.content.food.canning.EmptyCanItem;
import net.dries007.tfc.common.capabilities.BlockCapabilities;
import net.dries007.tfc.common.component.fluid.FluidContainerHandler;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerPartBlock;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public final class ModCapabilities
{
    public static void register(RegisterCapabilitiesEvent event)
    {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.SAWMILL.get(),
            (sawmill, side) -> sawmill.automationFor(side));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.LARGE_CRUCIBLE_BASIN.get(),
            (basin, side) -> basin.tank());
        // The empty can is a small packing-liquid container. TFC only registers
        // its own jugs/buckets, so the can needs its own item capability.
        event.registerItem(Capabilities.FluidHandler.ITEM,
            (stack, context) -> stack.getItem() instanceof EmptyCanItem can
                ? new FluidContainerHandler(stack, can.containerInfo())
                : null,
            ModItems.EMPTY_CAN.get());

        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.KILN_OUTPUT_PORT.get(),
            (be, side) -> be.getItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.KILN_OUTPUT_PORT.get(),
            (be, side) -> be.getFluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.METAL_CONDENSER.get(),
            (be, side) -> be.getInventory());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.METAL_CONDENSER.get(),
            (be, side) -> be.getFluidHandler(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.SMELTING_FURNACE.get(),
            (be, side) -> be.getInventory());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.HOT_BLAST_STOVE.get(),
            (be, side) -> be.getInventory());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.RETORT.get(),
            (be, side) -> be.getInventory());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.BESSEMER_CONVERTER.get(),
            (be, side) -> be.getInventory());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.BESSEMER_CONVERTER.get(),
            (be, side) -> be.getFluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.RETORT.get(),
            (be, side) -> be.getWaterTank());
        // The retort receives heat from the hot blast stove below (or any other
        // TFC heat source) through TFC's block heat capability.
        event.registerBlockEntity(BlockCapabilities.HEAT, ModBlockEntities.RETORT.get(),
            (be, side) -> be);
        // The tinning pot also receives heat from any TFC heat source below it.
        event.registerBlockEntity(BlockCapabilities.HEAT, ModBlockEntities.TINNING_POT.get(),
            (be, side) -> be);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.FERTIGATION_TANK.get(),
            (be, side) -> be.getTank());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.OIL_FILLER.get(),
            (be, side) -> be.getInventory());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.OIL_FILLER.get(),
            (be, side) -> be.getTank());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.COMPOST_TOWER.get(),
            (tower, side) -> tower.waterTank());
        event.registerBlock(Capabilities.FluidHandler.BLOCK,
            (level, pos, state, be, side) -> level.getBlockEntity(CompostTowerPartBlock.owner(state, pos))
                instanceof CompostTowerBlockEntity tower ? tower.waterTank() : null, ModBlocks.COMPOST_TOWER_PART.get());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.FIREBOX.get(),
            (be, side) -> be.getWaterTank());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.GREENHOUSE_CONTROLLER.get(),
            (be, side) -> be instanceof com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseControllerBlockEntity controller
                && controller.isElectric()
                ? controller.getEnergyStorage()
                : null);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.CREATIVE_ENERGY.get(),
            (be, side) -> ((com.vaporeora.vaporeoramod.content.energy.CreativeEnergyBlockEntity) be).getEnergyStorage());

        // The greenhouse port is a wall block with no block entity. It is a
        // pass-through: the inside pipe network sees the fluid handler of a
        // liquid fertilizer tank placed OUTSIDE the greenhouse. A tank placed
        // inside is deliberately not connected (and triggers the burn hazard).
        event.registerBlock(Capabilities.FluidHandler.BLOCK,
            (level, pos, state, blockEntity, context) ->
            {
                if (!(level instanceof ServerLevel serverLevel))
                {
                    return null;
                }
                final GreenhouseManager manager = GreenhouseManager.get(serverLevel);
                for (Direction direction : Direction.values())
                {
                    final BlockPos neighbor = pos.relative(direction);
                    if (manager.areaAtNearby(neighbor) != null)
                    {
                        continue; // inside the greenhouse; never a source
                    }

                    final BlockEntity adjacent = serverLevel.getBlockEntity(neighbor);
                    if (adjacent instanceof FertigationTankBlockEntity tank)
                    {
                        return tank.getTank();
                    }

                    final IFluidHandler handler = serverLevel.getCapability(
                        Capabilities.FluidHandler.BLOCK, neighbor, direction.getOpposite());
                    if (handler != null
                        && LiquidFertilizerProfile.forStack(handler.getFluidInTank(0)) != null)
                    {
                        return handler;
                    }
                }
                return null;
            },
            ModBlocks.GREENHOUSE_PORT.get());
    }

    private ModCapabilities() {}
}
