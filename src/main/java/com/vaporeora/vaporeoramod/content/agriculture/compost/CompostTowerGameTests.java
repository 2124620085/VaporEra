package com.vaporeora.vaporeoramod.content.agriculture.compost;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.Config;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.wood.Wood;
import net.dries007.tfc.util.rotation.Node;
import net.dries007.tfc.util.rotation.RotationNetworkManager;
import net.dries007.tfc.util.rotation.SourceNode;
import net.dries007.tfc.util.data.Fertilizer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.RandomSource;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("vaporeora")
@PrefixGameTestTemplate(false)
public final class CompostTowerGameTests
{
    private static final BlockPos BASE = new BlockPos(1, 1, 1);

    @GameTest(template = "compost_tower_test")
    public static void linkedHalvesAndDrops(GameTestHelper helper)
    {
        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.setBlock(BASE.below(), Blocks.STONE);
        helper.setBlock(BASE.above(), Blocks.STONE);
        helper.assertTrue(!placeItem(helper, player), "Tower must reject obstructed headroom");
        helper.assertBlockPresent(Blocks.AIR, BASE);
        helper.setBlock(BASE.above(), Blocks.AIR);
        BlockPos corner = BASE.offset(1, 4, 1);
        helper.setBlock(corner, Blocks.STONE);
        helper.assertTrue(!placeItem(helper, player), "Occupied upper corner must prevent placement");
        helper.assertBlockPresent(Blocks.AIR, BASE);
        helper.setBlock(corner, Blocks.AIR);
        final CompostTowerBlockEntity tower = placeTower(helper, player);
        tower.inventory().insertItem(CompostTowerBlockEntity.RAW_START, new ItemStack(ModItems.FISH_MEAL.get()), false);

        for (BlockPos cell : BlockPos.betweenClosed(BASE.offset(-1, 0, -1), corner))
        {
            if (cell.equals(BASE)) continue;
            BlockPos absolute = helper.absolutePos(cell);
            var state = helper.getLevel().getBlockState(absolute);
            helper.assertTrue(state.getBlock() instanceof CompostTowerPartBlock &&
                CompostTowerPartBlock.owner(state, absolute).equals(helper.absolutePos(BASE)), "Invalid part at " + cell);
        }
        helper.getLevel().destroyBlock(helper.absolutePos(corner), true);
        for (BlockPos cell : BlockPos.betweenClosed(BASE.offset(-1, 0, -1), corner))
            helper.assertBlockPresent(Blocks.AIR, cell);
        helper.assertBlockPresent(Blocks.AIR, BASE);
        helper.assertBlockPresent(Blocks.AIR, BASE.above());
        helper.assertItemEntityCountIs(ModItems.COMPOST_TOWER.get(), BASE, 2, 1);
        helper.assertItemEntityCountIs(ModItems.FISH_MEAL.get(), BASE, 2, 1);

        placeTower(helper, player);
        helper.getLevel().destroyBlock(helper.absolutePos(BASE), true);
        helper.assertBlockPresent(Blocks.AIR, BASE.above());
        helper.assertItemEntityCountIs(ModItems.COMPOST_TOWER.get(), BASE, 2, 2);
        helper.succeed();
    }

    @GameTest(template = "compost_tower_test")
    public static void slotsAndWater(GameTestHelper helper)
    {
        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        final CompostTowerBlockEntity tower = placeTower(helper, player);
        final CompostTowerMenu menu = new CompostTowerMenu(1, player.getInventory(), tower);
        helper.assertTrue(menu.slots.size() == 53, "Expected 17 machine and 36 player slots");

        player.getInventory().setItem(9, new ItemStack(BuiltInRegistries.ITEM.get(
            ResourceLocation.fromNamespaceAndPath("tfc", "plant/poppy")), 16));
        menu.quickMoveStack(player, 17);
        player.getInventory().setItem(9, new ItemStack(Items.PAPER, 17));
        menu.quickMoveStack(player, 17);
        helper.assertTrue(player.getInventory().getItem(9).getCount() == 1, "Bed must stop at 32 items");
        for (int slot = 0; slot < CompostTowerBlockEntity.BED_SLOTS; slot++)
        {
            helper.assertTrue(tower.inventory().getStackInSlot(slot).getCount() == 4, "Expected four items per bed slot");
        }
        player.getInventory().setItem(9, new ItemStack(Items.CHARCOAL, 17));
        menu.quickMoveStack(player, 17);
        helper.assertTrue(tower.inventory().getStackInSlot(CompostTowerBlockEntity.FUEL_SLOT).getCount() == 16,
            "Expected the TFC fuel in the firebox slot");
        player.getInventory().setItem(9, new ItemStack(ModItems.FISH_MEAL.get(), 5));
        menu.quickMoveStack(player, 17);
        helper.assertTrue(player.getInventory().getItem(9).getCount() == 1, "Additives must stop at one item per slot");
        for (int slot = CompostTowerBlockEntity.RAW_START; slot < CompostTowerBlockEntity.OUTPUT_START; slot++)
        {
            helper.assertTrue(tower.inventory().getStackInSlot(slot).getCount() == 1, "Missing additive");
        }
        final int output = CompostTowerBlockEntity.OUTPUT_START;
        helper.assertTrue(!menu.getSlot(output).mayPlace(new ItemStack(ModItems.CURED_COMPOST.get())), "Output must reject insertion");
        tower.inventory().setStackInSlot(output, new ItemStack(ModItems.CURED_COMPOST.get(), 8));
        menu.quickMoveStack(player, output);
        helper.assertTrue(tower.inventory().getStackInSlot(output).isEmpty(), "Output must allow shift extraction");

        final IFluidHandler pipe = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
            helper.absolutePos(BASE), Direction.NORTH);
        helper.assertTrue(pipe != null, "Missing pipe connection");
        helper.assertTrue(pipe.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE) == 0, "Tank must reject lava");
        final BlockPos top = helper.absolutePos(BASE.above());
        final ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        player.setItemInHand(InteractionHand.MAIN_HAND, bucket);
        helper.getLevel().getBlockState(top).useItemOn(bucket, helper.getLevel(), player, InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(top), Direction.UP, top, false));
        helper.assertTrue(tower.waterAmount() == 1000 && player.getMainHandItem().is(Items.BUCKET),
            "Using a water bucket on the top must fill the tank and return an empty bucket");
        helper.assertTrue(pipe.fill(new FluidStack(Fluids.WATER, 5000), IFluidHandler.FluidAction.EXECUTE) == 3000,
            "Tank limit must be 4000 mB");
        final CompostTowerBlockEntity copy = new CompostTowerBlockEntity(tower.getBlockPos(), tower.getBlockState());
        copy.loadWithComponents(tower.saveWithoutMetadata(helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
        helper.assertTrue(copy.waterAmount() == 4000, "Water must survive save and load");
        helper.assertTrue(copy.inventory().getStackInSlot(CompostTowerBlockEntity.RAW_START).getCount() == 1,
            "Inventory must survive save and load");
        helper.succeed();
    }

    @GameTest(template = "compost_tower_test")
    public static void fermentationControls(GameTestHelper helper)
    {
        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        final CompostTowerBlockEntity tower = placeTower(helper, player);
        helper.assertTrue(!tower.startBatch(0), "Empty tower must reject start");
        loadBed(tower);
        helper.assertTrue(!tower.startBatch(0), "Dry tower must reject start");
        tower.waterTank().fill(new FluidStack(Fluids.WATER, 1010), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(tower.startBatch(0) && tower.waterAmount() == 10, "Start must consume 1000 mB");
        helper.assertTrue(tower.bedCount(true) == 0 && tower.bedCount(false) == 0, "Start must consume the bed");
        helper.assertTrue(!tower.startBatch(0), "Running batch must reject a second start");
        forcePlan(helper, tower);

        tower.tickFermentation(0);
        helper.assertTrue(tower.status() == CompostTowerStatus.TEMPERATURE_PAUSED && tower.temperatureDisplay() == 10,
            "Cold temperature must pause fermentation");
        final ItemStack hoe = new ItemStack(Items.IRON_HOE);
        player.setItemInHand(InteractionHand.MAIN_HAND, hoe);
        final BlockPos top = helper.absolutePos(BASE.above());
        final BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(top), Direction.UP, top, false);
        final int turnSequence = tower.turnSequence();
        CompostTowerBlock.useTowerItem(hoe, helper.getLevel(), top.below(), player, InteractionHand.MAIN_HAND);
        helper.getLevel().getBlockState(top).useItemOn(hoe, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(hoe.getDamageValue() == 1 && tower.moistureDisplay() == 65 && tower.temperatureDisplay() == 16,
            "Turning must heat, dry and damage the tool once during cooldown");
        helper.assertTrue(tower.turnSequence() == turnSequence + 1, "Only a successful turn should trigger the animation");

        helper.assertTrue(!tower.toggleFirebox(), "Empty firebox must reject ignition");
        tower.inventory().insertItem(CompostTowerBlockEntity.FUEL_SLOT, new ItemStack(Items.CHARCOAL), false);
        helper.assertTrue(tower.toggleFirebox() && tower.toggleSpray(), "Ready controls should switch on");
        tower.tickFermentation(0);
        helper.assertTrue(tower.getBlockState().getValue(CompostTowerBlock.LIT) && tower.waterAmount() == 5,
            "Firebox must light and spray must consume water");
        final CompoundTag saved = tower.saveWithoutMetadata(helper.getLevel().registryAccess());
        tower.loadWithComponents(saved, helper.getLevel().registryAccess());
        helper.assertTrue(tower.fireboxEnabled() && tower.sprayEnabled() && !tower.tryTurn(),
            "Reload must preserve switches and turn cooldown");
        tower.tickFermentation(0);
        tower.tickFermentation(0);
        helper.assertTrue(!tower.sprayEnabled() && tower.waterAmount() == 0, "Spray must switch off when dry");

        helper.assertTrue(tower.toggleFirebox() && !tower.getBlockState().getValue(CompostTowerBlock.LIT),
            "Switching off must clear light immediately");
        helper.assertTrue(tower.toggleFirebox(), "Remaining fuel must allow restart");
        for (int tick = 0; tick < 10_000 && tower.status() != CompostTowerStatus.FAILED; tick++)
        {
            tower.tickFermentation(0);
        }
        helper.assertTrue(tower.status() == CompostTowerStatus.FAILED, "A compacted batch must fail");
        final ItemStack spoiled = tower.inventory().getStackInSlot(CompostTowerBlockEntity.OUTPUT_START);
        helper.assertTrue(spoiled.is(ModItems.ROTTEN_COMPOST.get()) && spoiled.getCount() == 3,
            "A compacted batch must produce three rotten compost");
        helper.succeed();
    }

    @GameTest(template = "compost_tower_test")
    public static void fermentationOutputWaits(GameTestHelper helper)
    {
        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        final CompostTowerBlockEntity tower = placeTower(helper, player);
        loadBed(tower);
        tower.inventory().insertItem(CompostTowerBlockEntity.RAW_START, new ItemStack(ModItems.FISH_MEAL.get()), false);
        tower.waterTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        final int output = CompostTowerBlockEntity.OUTPUT_START;
        for (int slot = output; slot < CompostTowerBlockEntity.FUEL_SLOT; slot++)
        {
            tower.inventory().setStackInSlot(slot, new ItemStack(ModItems.CURED_COMPOST.get(), 16));
        }
        helper.assertTrue(tower.startBatch(28), "A full output must not block startup");
        forcePlan(helper, tower);
        helper.assertTrue(tower.inventory().getStackInSlot(CompostTowerBlockEntity.RAW_START).isEmpty(),
            "Start must consume loaded additives");
        for (int tick = 0; tick < 30_000 && tower.status() != CompostTowerStatus.OUTPUT_FULL; tick++)
        {
            if (tick % 2_000 == 0)
            {
                tower.tryTurn();
            }
            tower.tickFermentation(28);
        }
        helper.assertTrue(tower.status() == CompostTowerStatus.OUTPUT_FULL && tower.progressPercent() == 100,
            "A finished batch must wait with its output intact");
        final CompoundTag saved = tower.saveWithoutMetadata(helper.getLevel().registryAccess());
        tower.loadWithComponents(saved, helper.getLevel().registryAccess());
        tower.inventory().setStackInSlot(output, ItemStack.EMPTY);
        tower.serverTick();
        tower.serverTick();
        final ItemStack produced = tower.inventory().getStackInSlot(output);
        helper.assertTrue(produced.is(ModItems.FISH_COMPOST.get()) && produced.getCount() == 8,
            "Room after reload must release exactly eight fish compost once");
        helper.succeed();
    }

    @GameTest(template = "compost_tower_test")
    public static void enrichedAlgaeSplitAndSpoilCompost(GameTestHelper helper)
    {
        final CompostTowerBlockEntity tower = placeTower(helper, helper.makeMockPlayer(GameType.SURVIVAL));
        final var level = helper.getLevel();
        final int start = CompostTowerBlockEntity.RAW_START;
        final var mud = new ItemStack(ModItems.PHOSPHORUS_ALGAE_MUD.get());
        final var powder = new ItemStack(ModItems.DRIED_ALGAE_POWDER.get());
        helper.assertTrue(Fertilizer.get(powder) == null && CompostRaw.fromStack(powder) == CompostRaw.ALGAE,
            "Dried algae powder must be an algae additive without direct fertilizer data");
        final var mat = new ItemStack(ModItems.PHOSPHORUS_ALGAE.get());
        loadBed(tower);
        tower.waterTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        tower.serverTick();
        helper.assertTrue(tower.inventory().insertItem(start, mud, false).isEmpty()
            && tower.inventory().insertItem(start + 1, mat, false).isEmpty(), "Both algae products must fit as additives");
        helper.assertTrue(tower.startBatch(28), "An algae batch must start");
        var saved = tower.saveWithoutMetadata(level.registryAccess());
        var batch = saved.getCompound("Fermentation");
        final int ticks = batch.getInt("BatchTicks");
        final int expected = Math.min(64, Math.round(1.25f * Config.COMPOST_TOWER_BASE_OUTPUT.get()));
        helper.assertTrue(ticks == Math.round(0.75f * Config.COMPOST_TOWER_BATCH_TICKS.get())
            && batch.getList("CrisisPlan", Tag.TAG_COMPOUND).size() <= 1
            && tower.currentOutput() == expected, "Algae must speed up the batch, raise its output and limit crises");
        batch.putDouble("Progress", ticks);
        batch.putInt("CrisisIndex", batch.getList("CrisisPlan", Tag.TAG_COMPOUND).size());
        tower.loadWithComponents(saved, level.registryAccess());
        tower.serverTick();
        final int output = CompostTowerBlockEntity.OUTPUT_START;
        final ItemStack mudFertilizer = tower.inventory().getStackInSlot(output);
        final ItemStack matFertilizer = tower.inventory().getStackInSlot(output + 1);
        helper.assertTrue(mudFertilizer.is(ModItems.PHOSPHORUS_ALGAE_FERTILIZER.get())
            && matFertilizer.is(ModItems.PHOSPHORUS_ALGAE_MAT_FERTILIZER.get())
            && mudFertilizer.getCount() == (expected + 1) / 2 && matFertilizer.getCount() == expected / 2,
            "A tied and reloaded batch must split into both types of fertilizer");
        helper.assertTrue(Fertilizer.get(matFertilizer).phosphorus() > Fertilizer.get(mudFertilizer).phosphorus()
            && Fertilizer.get(new ItemStack(ModItems.POTASSIUM_ALGAE_MAT_FERTILIZER.get())).potassium()
                > Fertilizer.get(new ItemStack(ModItems.POTASSIUM_ALGAE_FERTILIZER.get())).potassium(),
            "Mat fertilizers must have stronger matching nutrient values");
        helper.assertTrue(Fertilizer.get(new ItemStack(ModItems.PHOSPHORUS_ALGAE.get())).phosphorus()
                > Fertilizer.get(mudFertilizer).phosphorus()
            && Fertilizer.get(new ItemStack(ModItems.POTASSIUM_ALGAE.get())).potassium()
                > Fertilizer.get(new ItemStack(ModItems.POTASSIUM_ALGAE_FERTILIZER.get())).potassium(),
            "Directly applied algae mats must be more nutrient-dense than mud fertilizer");

        loadBed(tower);
        tower.waterTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        for (int slot = start; slot < start + 3; slot++) tower.inventory().insertItem(slot, mud.copy(), false);
        helper.assertTrue(tower.inventory().insertItem(start + 3, new ItemStack(ModItems.FLOC_ALGAE.get()), false).isEmpty()
            && tower.startBatch(28), "One harmful mat must be accepted in a batch with a healthy majority");
        saved = tower.saveWithoutMetadata(level.registryAccess());
        batch = saved.getCompound("Fermentation");
        batch.putDouble("Progress", batch.getInt("BatchTicks"));
        tower.loadWithComponents(saved, level.registryAccess());
        tower.serverTick();
        helper.assertTrue(tower.inventory().getStackInSlot(output + 2).is(ModItems.ROTTEN_COMPOST.get()),
            "Even minority harmful algae must turn the whole batch into rotten compost");
        helper.succeed();
    }

    @GameTest(template = "compost_tower_test")
    public static void hiddenPlanPersists(GameTestHelper helper)
    {
        final CompostTowerBlockEntity tower = placeTower(helper, helper.makeMockPlayer(GameType.SURVIVAL));
        loadBed(tower);
        tower.waterTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        tower.serverTick();
        final CompoundTag saved = tower.saveWithoutMetadata(helper.getLevel().registryAccess());
        final CompoundTag fermentation = saved.getCompound("Fermentation");
        helper.assertTrue(fermentation.getBoolean("PlanPrepared") && tower.visibleCrisis() == null,
            "A ready tower must prepare a hidden plan");
        tower.loadWithComponents(saved, helper.getLevel().registryAccess());
        tower.inventory().setStackInSlot(CompostTowerBlockEntity.RAW_START, new ItemStack(ModItems.MANURE.get()));
        tower.serverTick();
        CompoundTag current = tower.saveWithoutMetadata(helper.getLevel().registryAccess()).getCompound("Fermentation");
        helper.assertTrue(current.equals(fermentation), "Changing an additive must not reroll the plan");
        for (int slot = 0; slot < CompostTowerBlockEntity.BED_SLOTS; slot++)
        {
            tower.inventory().setStackInSlot(slot, ItemStack.EMPTY);
        }
        current = tower.saveWithoutMetadata(helper.getLevel().registryAccess()).getCompound("Fermentation");
        helper.assertTrue(!current.getBoolean("PlanPrepared"), "Removing the entire bed must clear the plan");

        final RandomSource random = RandomSource.create(83);
        int seenCounts = 0;
        for (int roll = 0; roll < 64; roll++)
        {
            final var plan = CompostCrisisState.roll(random, 10, 24000);
            int seenTypes = 0;
            for (CompostCrisisState crisis : plan)
            {
                final int type = 1 << crisis.type().ordinal();
                helper.assertTrue((seenTypes & type) == 0 && crisis.remaining() >= 4800 && crisis.remaining() <= 7200,
                    "Crisis draws must be unique and within the tolerance range");
                seenTypes |= type;
            }
            seenCounts |= 1 << plan.size();
        }
        helper.assertTrue(seenCounts == 15, "All four possible crisis counts must occur");
        helper.succeed();
    }

    @GameTest(template = "compost_tower_test")
    public static void crisisWarningToleranceAndFailure(GameTestHelper helper)
    {
        final CompostTowerBlockEntity tower = placeTower(helper, helper.makeMockPlayer(GameType.SURVIVAL));
        loadBed(tower);
        tower.waterTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(tower.startBatch(0), "Expected a running batch");
        final CompoundTag saved = forcePlan(helper, tower, CompostCrisis.COLD_SNAP);
        final CompoundTag fermentation = saved.getCompound("Fermentation");
        fermentation.putInt("BatchTicks", 400);
        fermentation.putInt("PendingOutput", 12);
        tower.loadWithComponents(saved, helper.getLevel().registryAccess());
        helper.assertTrue(tower.visibleCrisis() == null, "Crisis must remain hidden before warning");
        for (int tick = 0; tick < 199; tick++) tower.tickFermentation(0);
        final CompostCrisisState warning = tower.visibleCrisis();
        helper.assertTrue(warning != null && warning.warningTicks() == 1 && warning.remaining() == 8
                && tower.temperatureDisplay() > 10 && tower.progressPercent() > 0,
            "Warning must reveal the crisis and advance the batch without push or cost");
        tower.tickFermentation(0);
        tower.tickFermentation(0);
        helper.assertTrue(warning.influencing() && warning.remaining() == 7 && warning.remainingPercent() == 87,
            "Unsafe impact ticks must consume tolerance and shrink the bar");
        warning.advanceImpact(55);
        helper.assertTrue(warning.remainingPercent() == 87, "Returning to range must pause tolerance loss");
        final CompoundTag midway = tower.saveWithoutMetadata(helper.getLevel().registryAccess());
        tower.loadWithComponents(midway, helper.getLevel().registryAccess());
        helper.assertTrue(tower.visibleCrisis().remaining() == 7, "Reload must preserve spent tolerance");
        for (int slot = CompostTowerBlockEntity.OUTPUT_START; slot < CompostTowerBlockEntity.FUEL_SLOT; slot++)
        {
            tower.inventory().setStackInSlot(slot, new ItemStack(ModItems.CURED_COMPOST.get()));
        }
        for (int tick = 0; tick < 7; tick++) tower.tickFermentation(0);
        tower.serverTick();
        helper.assertTrue(tower.status() == CompostTowerStatus.FAILED && tower.currentOutput() == 0,
            "Tolerance exhaustion must discard the accumulated reward");
        for (int slot = CompostTowerBlockEntity.OUTPUT_START; slot < CompostTowerBlockEntity.FUEL_SLOT; slot++)
        {
            final ItemStack stored = tower.inventory().getStackInSlot(slot);
            helper.assertTrue(stored.is(ModItems.CURED_COMPOST.get()) && stored.getCount() == 1,
                "A failed batch must preserve existing output when all slots are occupied");
        }
        helper.assertItemEntityCountIs(ModItems.ROTTEN_COMPOST.get(), BASE.north(2), 2, 3);
        helper.succeed();
    }

    @GameTest(template = "compost_tower_test")
    public static void queuedCrisesAndSplitOutput(GameTestHelper helper)
    {
        final CompostTowerBlockEntity tower = placeTower(helper, helper.makeMockPlayer(GameType.SURVIVAL));
        loadBed(tower);
        tower.waterTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        for (int slot = 0; slot < 4; slot++)
        {
            tower.inventory().setStackInSlot(CompostTowerBlockEntity.RAW_START + slot,
                new ItemStack(slot < 2 ? ModItems.FISH_MEAL.get() : ModItems.FEATHER_MEAL.get()));
        }
        helper.assertTrue(tower.startBatch(40), "Expected a running batch");
        final CompoundTag saved = forcePlan(helper, tower, CompostCrisis.COMPACTION, CompostCrisis.COLD_SNAP, CompostCrisis.HEAT_WAVE);
        final CompoundTag fermentation = saved.getCompound("Fermentation");
        fermentation.putInt("BatchTicks", 1);
        tower.loadWithComponents(saved, helper.getLevel().registryAccess());

        final int output = CompostTowerBlockEntity.OUTPUT_START;
        for (int slot = output + 1; slot < CompostTowerBlockEntity.FUEL_SLOT; slot++)
        {
            tower.inventory().setStackInSlot(slot, new ItemStack(ModItems.CURED_COMPOST.get(), 16));
        }
        tower.tickFermentation(40);
        helper.assertTrue(tower.progressPercent() == 100 && tower.currentOutput() == 8,
            "Progress may max out before crises are resolved");
        for (int tick = 1; tick < 300; tick++) tower.tickFermentation(40);
        helper.assertTrue(tower.currentOutput() == 12 && tower.visibleCrisis() == null,
            "First crisis must award four and hide the next");
        for (int tick = 0; tick < 1999; tick++) tower.tickFermentation(40);
        helper.assertTrue(tower.visibleCrisis() == null, "Crisis gap must last 2000 ticks");
        tower.tickFermentation(40);
        helper.assertTrue(tower.visibleCrisis() != null && tower.visibleCrisis().type() == CompostCrisis.COLD_SNAP,
            "The next queued crisis must reveal after the gap");
        for (int tick = 1; tick < 300; tick++) tower.tickFermentation(40);
        helper.assertTrue(tower.currentOutput() == 14, "Second crisis must award two");
        for (int tick = 0; tick < 2299; tick++) tower.tickFermentation(40);
        helper.assertTrue(tower.status() == CompostTowerStatus.OUTPUT_FULL && tower.currentOutput() == 15
                && tower.inventory().getStackInSlot(output).isEmpty(),
            "All crises must finish before the whole split output can be stored");
        tower.inventory().setStackInSlot(output + 1, ItemStack.EMPTY);
        tower.serverTick();
        final ItemStack first = tower.inventory().getStackInSlot(output);
        final ItemStack second = tower.inventory().getStackInSlot(output + 1);
        helper.assertTrue(first.is(ModItems.FISH_COMPOST.get()) && first.getCount() == 8
                && second.is(ModItems.FEATHER_COMPOST.get()) && second.getCount() == 7,
            "Two tied additives must divide 15 into 8 fish and 7 feather compost");
        helper.succeed();
    }

    @GameTest(template = "compost_tower_test", timeoutTicks = 60)
    public static void poweredBatchAndShaftLifecycle(GameTestHelper helper)
    {
        final CompostTowerBlockEntity tower = placeTower(helper, helper.makeMockPlayer(GameType.SURVIVAL));
        final var level = helper.getLevel();
        final var portPos = BASE.above(4);
        final var axlePos = portPos.above();
        final var axle = TFCBlocks.WOODS.get(Wood.OAK).get(Wood.BlockType.AXLE).get();
        final var network = RotationNetworkManager.get(level);
        level.removeBlockEntity(helper.absolutePos(portPos));
        tower.serverTick();
        helper.assertTrue(network.getNode(helper.absolutePos(portPos)) != null,
            "An existing tower without saved port data must gain a power port");
        final var source = new SourceNode(helper.absolutePos(axlePos.above()), Node.ofAxis(Direction.Axis.Y), Direction.UP, 0.05f) {};
        helper.assertTrue(network.addSource(source), "Test source must connect");
        helper.setBlock(axlePos, axle.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        helper.startSequence()
            .thenIdle(2)
            .thenExecute(() -> {
                helper.assertTrue(!tower.isPowered(), "A horizontal top axle must not connect");
                helper.setBlock(axlePos, Blocks.AIR);
                helper.setBlock(axlePos, axle.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
            })
            .thenIdle(2)
            .thenExecute(() -> {
                try
                {
                    verifyPoweredBatch(helper, tower, portPos, axlePos, network, source);
                }
                finally
                {
                    network.remove(source);
                }
            })
            .thenSucceed();
    }

    private static void verifyPoweredBatch(GameTestHelper helper, CompostTowerBlockEntity tower, BlockPos portPos,
        BlockPos axlePos, RotationNetworkManager network, SourceNode source)
    {
        final var level = helper.getLevel();
        helper.assertTrue(tower.isPowered(), "A rotating vertical TFC axle must power the tower");
        CompostTowerPowerPort port = helper.getBlockEntity(portPos);
        helper.assertTrue(port.hasShaftModel() && Math.abs(Math.sin(port.shaftAngle(1) - port.shaftAngle(0))) > 0.04,
            "Shaft angle must interpolate with axle speed");

        final int turnInterval = Config.COMPOST_TOWER_POWER_TURN_INTERVAL.get();
        loadBed(tower);
        tower.waterTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        tower.inventory().setStackInSlot(2, new ItemStack(Items.PAPER, 4));
        tower.inventory().setStackInSlot(3, new ItemStack(Items.PAPER, 4));
        helper.assertTrue(!tower.canStart() && !tower.startBatch(30) && tower.waterAmount() == 1000,
            "An 8/24 powered bed must not start or consume water");
        tower.inventory().setStackInSlot(2, tower.inventory().getStackInSlot(0).copy());
        tower.serverTick();
        final var initialPlan = fermentation(helper, tower);
        source.rotation().setSpeed(0);
        helper.assertTrue(!tower.isPowered(), "A stationary connected shaft must count as unpowered");
        tower.serverTick();
        source.rotation().setSpeed(-0.05f);
        tower.serverTick();
        final var restoredPlan = fermentation(helper, tower);
        helper.assertTrue(tower.isPowered() && initialPlan.getLong("PlanSeed") == restoredPlan.getLong("PlanSeed")
                && initialPlan.getList("CrisisPlan", Tag.TAG_COMPOUND).equals(restoredPlan.getList("CrisisPlan", Tag.TAG_COMPOUND)),
            "Both directions should work and restarting the shaft must restore the original powered plan");
        helper.assertTrue(tower.canStart() && tower.startBatch(30), "A 12/20 powered bed must start");
        helper.assertTrue(!tower.tryTurn(), "Manual turning must be unavailable while the shaft runs");

        final var rolled = fermentation(helper, tower);
        final var plan = rolled.getList("CrisisPlan", Tag.TAG_COMPOUND);
        helper.assertTrue(rolled.getBoolean("PlannedPowered") && plan.size() <= 1, "Powered starts roll at most one crisis");
        if (!plan.isEmpty())
        {
            final String type = plan.getCompound(0).getString("Type");
            helper.assertTrue(type.equals("HEAT_WAVE") || type.equals("DROUGHT"), "Incorrect powered crisis");
        }
        final var saved = forcePlan(helper, tower, CompostCrisis.HEAT_WAVE);
        final var state = saved.getCompound("Fermentation");
        state.putInt("PoweredTurnTicks", turnInterval - 1);
        state.putDouble("Compaction", 40);
        tower.loadWithComponents(saved, level.registryAccess());
        final int turnSequence = tower.turnSequence();
        tower.tickFermentation(30);
        final var turned = fermentation(helper, tower);
        helper.assertTrue(turned.getDouble("Compaction") == 0 && turned.getInt("PoweredTurnTicks") == 0,
            "Reload must retain automatic turn timing and turning must clear compaction");
        helper.assertTrue(tower.turnSequence() == turnSequence + 1, "Automatic turning must also trigger the animation");
        final double poweredTemperature = 40 + Config.COMPOST_TOWER_POWERED_HEAT.get() * 0.8 * (1 - 10.0 / 120) * 0.8
            - 10 * Config.COMPOST_TOWER_POWERED_LOSS.get();
        helper.assertTrue(Math.abs(turned.getDouble("Temperature") - poweredTemperature) < 0.0001
                && Math.abs(turned.getDouble("Moisture") - 69.9975) < 0.0001,
            "Powered thermal coefficients must apply without manual turning heat or moisture changes");
        tower.tickFermentation(30);
        final var reference = fermentation(helper, tower);
        helper.assertTrue(reference.getDouble("PoweredTurnTicks") == 1 && tower.fermentationSpeedPercent() == 150,
            "Reference rotation must advance the turn counter at 1x and fermentation at 1.5x");

        source.rotation().setSpeed(0.025f);
        tower.tickFermentation(30);
        final var slow = fermentation(helper, tower);
        helper.assertTrue(slow.getDouble("PoweredTurnTicks") == 1.5
                && slow.getDouble("Progress") == reference.getDouble("Progress") + 1.25,
            "Half reference speed must advance turns at 0.5x and fermentation at 1.25x");
        final var fractionalSave = tower.saveWithoutMetadata(level.registryAccess());
        tower.loadWithComponents(fractionalSave, level.registryAccess());
        source.rotation().setSpeed(-0.10f);
        tower.tickFermentation(30);
        final var powered = fermentation(helper, tower);
        helper.assertTrue(powered.getDouble("PoweredTurnTicks") == 3.5
                && powered.getDouble("Progress") == slow.getDouble("Progress") + 2,
            "Fast reversed rotation must double both rates and preserve fractional progress after reload");

        float beforeDisconnect = port.shaftAngle(0.5f);
        helper.setBlock(axlePos, Blocks.AIR);
        helper.assertTrue(port.shaftAngle(1) == beforeDisconnect, "Shaft must hold position after disconnect");
        helper.assertTrue(!tower.isPowered(), "Breaking the shaft must disconnect immediately");
        tower.tickFermentation(30);
        final var stopped = fermentation(helper, tower);
        final double expected = powered.getDouble("Temperature") + Config.COMPOST_TOWER_BASE_HEAT.get()
            * 0.8 * (1 - Math.abs(powered.getDouble("Moisture") - 60) / 120) * (1 - powered.getDouble("Compaction") / 200)
            - (powered.getDouble("Temperature") - 30) * Config.COMPOST_TOWER_BASE_LOSS.get();
        helper.assertTrue(stopped.getDouble("PoweredTurnTicks") == 3.5
                && stopped.getDouble("Progress") == powered.getDouble("Progress") + 1
                && Math.abs(stopped.getDouble("Temperature") - expected) < 0.0001,
            "The counter must pause and the tower must use unpowered thermal coefficients");
        helper.assertTrue(stopped.getBoolean("PlannedPowered") && tower.visibleCrisis().type() == CompostCrisis.HEAT_WAVE,
            "Disconnecting must preserve the batch rules and crisis");
        helper.assertTrue(tower.tryTurn(), "Manual turning must resume after disconnection");

        final var completion = tower.saveWithoutMetadata(level.registryAccess());
        final var finishing = completion.getCompound("Fermentation");
        finishing.putInt("PendingOutput", 11);
        finishing.putInt("Progress", finishing.getInt("BatchTicks"));
        final var crisis = finishing.getList("CrisisPlan", Tag.TAG_COMPOUND).getCompound(0);
        crisis.putInt("Warning", 0);
        crisis.putInt("Stable", Config.COMPOST_TOWER_CRISIS_STABLE_TICKS.get() - 1);
        tower.loadWithComponents(completion, level.registryAccess());
        tower.tickFermentation(30);
        helper.assertTrue(tower.inventory().getStackInSlot(CompostTowerBlockEntity.OUTPUT_START).getCount() == 12,
            "The powered output cap must survive disconnection and reload");

        level.destroyBlock(helper.absolutePos(BASE), false);
        helper.assertTrue(network.getNode(helper.absolutePos(portPos)) == null, "Removing the tower must unregister its sink");
    }

    private static CompoundTag fermentation(GameTestHelper helper, CompostTowerBlockEntity tower)
    {
        return tower.saveWithoutMetadata(helper.getLevel().registryAccess()).getCompound("Fermentation");
    }

    private static CompoundTag forcePlan(GameTestHelper helper, CompostTowerBlockEntity tower, CompostCrisis... types)
    {
        final CompoundTag saved = tower.saveWithoutMetadata(helper.getLevel().registryAccess());
        final ListTag plan = new ListTag();
        for (CompostCrisis type : types)
        {
            final CompoundTag crisis = new CompoundTag();
            crisis.putString("Type", type.name());
            crisis.putInt("Tolerance", 8);
            crisis.putInt("Remaining", 8);
            plan.add(crisis);
        }
        saved.getCompound("Fermentation").put("CrisisPlan", plan);
        tower.loadWithComponents(saved, helper.getLevel().registryAccess());
        return saved;
    }

    private static void loadBed(CompostTowerBlockEntity tower)
    {
        for (int slot = 0; slot < CompostTowerBlockEntity.BED_SLOTS; slot++)
        {
            final ItemStack stack = slot < 4
                ? new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tfc", "plant/poppy")), 4)
                : new ItemStack(Items.PAPER, 4);
            tower.inventory().insertItem(slot, stack, false);
        }
    }

    @GameTest(template = "compost_tower_test")
    public static void orientationsAndLegacyTower(GameTestHelper helper)
    {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.setBlock(BASE.below(), Blocks.STONE);
        var level = helper.getLevel();
        for (Direction back : Direction.Plane.HORIZONTAL)
        {
            helper.assertTrue(placeItem(helper, player, back.toYRot()), "Placement failed for " + back);
            helper.assertBlockPresent(ModBlocks.COMPOST_TOWER_TOP.get(), BASE.above(4));
            helper.assertBlockPresent(ModBlocks.COMPOST_TOWER_PART.get(), BASE.relative(back));
            Direction left = back.getClockWise();
            BlockPos corner = helper.absolutePos(BASE.relative(back).relative(left));
            for (int y = 0; y < 5; y++)
            {
                BlockPos rung = corner.above(y);
                player.setPos(rung.getX() + 0.5 + (back.getStepX() + left.getStepX()) * 0.16,
                    rung.getY(), rung.getZ() + 0.5 + (back.getStepZ() + left.getStepZ()) * 0.16);
                helper.assertTrue(level.noCollision(player), "Ladder obstructed at " + rung);
                helper.assertTrue(player.onClimbable() == (y < 4), "Wrong ladder height at " + rung);
                BlockPos wall = rung.relative(left.getOpposite());
                helper.assertTrue(!level.getBlockState(wall).isLadder(level, wall, player), "Rear wall climbable");
            }
            var side = helper.absolutePos(BASE.relative(back.getClockWise()));
            CompostTowerBlockEntity tower = helper.getBlockEntity(BASE);
            helper.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK, side, back.getClockWise())
                == tower.waterTank(), "Outer water connection must share the core tank");
            level.destroyBlock(helper.absolutePos(BASE), false);
        }
        helper.setBlock(BASE, ModBlocks.COMPOST_TOWER.get());
        helper.setBlock(BASE.above(), ModBlocks.COMPOST_TOWER_TOP.get());
        helper.setBlock(BASE.east(), Blocks.STONE);
        helper.assertTrue(level.getBlockEntity(helper.absolutePos(BASE.above())) instanceof CompostTowerPowerPort,
            "Legacy upper port missing");
        level.destroyBlock(helper.absolutePos(BASE.above()), false);
        helper.assertBlockPresent(Blocks.AIR, BASE);
        helper.assertBlockPresent(Blocks.STONE, BASE.east());
        helper.succeed();
    }

    @GameTest(template = "compost_tower_test")
    public static void migrateCompostPort(GameTestHelper helper)
    {
        var tower = placeTower(helper, helper.makeMockPlayer(GameType.SURVIVAL));
        var top = BASE.above(4);
        var rear = BASE.south();
        helper.setBlock(top, ModBlocks.COMPOST_TOWER_PART.get().defaultBlockState()
            .setValue(CompostTowerPartBlock.PART, CompostTowerPartBlock.PORT));
        helper.setBlock(rear, ModBlocks.COMPOST_TOWER_TOP.get().defaultBlockState()
            .setValue(CompostTowerPartBlock.PART, CompostTowerPartBlock.REAR));
        tower.serverTick();
        helper.assertBlockPresent(ModBlocks.COMPOST_TOWER_TOP.get(), top);
        helper.assertBlockPresent(ModBlocks.COMPOST_TOWER_PART.get(), rear);
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(BASE)) == tower,
            "Port migration must keep the original controller");
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(rear)) == null,
            "Rear port must not survive migration");
        helper.succeed();
    }

    private static boolean placeItem(GameTestHelper helper, Player player)
    {
        return placeItem(helper, player, 0);
    }

    private static boolean placeItem(GameTestHelper helper, Player player, float yaw)
    {
        player.setYRot(yaw);
        final BlockPos floor = helper.absolutePos(BASE.below());
        final ItemStack held = new ItemStack(ModItems.COMPOST_TOWER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        final BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false);
        return ModItems.COMPOST_TOWER.get().place(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, held, hit))
            .consumesAction();
    }

    private static CompostTowerBlockEntity placeTower(GameTestHelper helper, Player player)
    {
        helper.setBlock(BASE.below(), Blocks.STONE);
        helper.assertTrue(placeItem(helper, player), "Tower item could not be placed");
        helper.assertBlockPresent(ModBlocks.COMPOST_TOWER.get(), BASE);
        helper.assertBlockPresent(ModBlocks.COMPOST_TOWER_PART.get(), BASE.above());
        return helper.getBlockEntity(BASE);
    }
}
