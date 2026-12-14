package com.vaporeora.vaporeoramod;

import com.vaporeora.vaporeoramod.content.smelting.SmelterSlagItem;
import com.vaporeora.vaporeoramod.content.steelmaking.BessemerConverterBlockEntity;
import com.vaporeora.vaporeoramod.content.steelmaking.BessemerConverterMenu;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.blockentities.CrucibleBlockEntity;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.vaporeora.vaporeoramod.content.steelmaking.BessemerConverterBlockEntity.*;

@GameTestHolder(vaporeora.MODID)
@PrefixGameTestTemplate(false)
public final class BessemerConverterGameTest
{
    @GameTest(template = "empty")
    public static void liningLock(GameTestHelper helper)
    {
        var furnace = hotConverter(helper);
        var items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, furnace.getBlockPos(), null);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var menu = new BessemerConverterMenu(1, player.getInventory(), furnace);
        helper.assertTrue(menu.canTap(), "Tapping a molten charge should not require air");
        furnace.intakeAir(100);
        helper.assertTrue(furnace.startBlow(), "Blow should start");
        reload(helper, furnace);
        helper.assertTrue(furnace.isBlowing() && !menu.canTap(), "Reload lost the active blow");
        helper.assertTrue(!furnace.startBlow(), "A second start must not reset the blow");
        helper.assertTrue(items.extractItem(SLOT_LINING, 1, false).isEmpty(), "Pipe removed lining while blowing");
        furnace.stopBlow();
        var lining = items.extractItem(SLOT_LINING, 1, false);
        helper.assertTrue(!lining.isEmpty() && !menu.canTap() && !furnace.tap(), "Unlined tap accepted");
        helper.assertTrue(items.insertItem(SLOT_LINING, lining, false).isEmpty(), "Idle lining replacement failed");
        helper.assertTrue(furnace.tap(), "Lined tap rejected");
        helper.assertTrue(items.extractItem(SLOT_LINING, 1, true).isEmpty(), "Pipe could extract lining during tilt");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tapOnce(GameTestHelper helper)
    {
        var furnace = hotConverter(helper);
        int uses = furnace.getLiningRemainingUses();
        helper.assertTrue(furnace.tap() && !furnace.tap(), "Duplicate tap accepted");
        helper.runAfterDelay(29, () -> assertUntapped(helper, furnace, uses));
        helper.runAfterDelay(30, () -> {
            furnace.serverTick();
            helper.assertTrue(furnace.getInputAmount() == 0 && furnace.getOutputAmount() > 0, "No transfer at tick 30");
            helper.assertTrue(furnace.getLiningRemainingUses() == uses - 1, "Incorrect wear at transfer");
            reload(helper, furnace);
            helper.assertTrue(!furnace.isTapping(), "Reload retained a completed pour");
        });
        helper.runAfterDelay(31, () -> {
            int output = furnace.getOutputAmount();
            reload(helper, furnace);
            helper.assertTrue(!furnace.isTapping() && !furnace.tap(), "Empty charge tapped again");
            helper.assertTrue(output > 0 && furnace.getOutputAmount() == output
                && furnace.getLiningRemainingUses() == uses - 1, "Output or wear changed on reload");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void reloadBeforeTransfer(GameTestHelper helper)
    {
        var furnace = hotConverter(helper);
        int uses = furnace.getLiningRemainingUses();
        helper.assertTrue(furnace.tap(), "Tap rejected");
        helper.runAfterDelay(29, () -> reload(helper, furnace));
        helper.runAfterDelay(31, () -> {
            assertUntapped(helper, furnace, uses);
            helper.assertTrue(furnace.tap(), "Cancelled pour could not restart");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void breakFrameBeforeTransfer(GameTestHelper helper)
    {
        var furnace = hotConverter(helper);
        int uses = furnace.getLiningRemainingUses();
        helper.assertTrue(furnace.tap(), "Tap rejected");
        helper.runAfterDelay(29, () -> helper.getLevel().removeBlock(furnace.getBlockPos().east(), false));
        helper.runAfterDelay(31, () -> {
            assertUntapped(helper, furnace, uses);
            helper.assertTrue(!furnace.isFormed() && !furnace.isTapping(), "Invalid structure still pouring");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void finishStirAfterReload(GameTestHelper helper)
    {
        var furnace = hotConverter(helper);
        var registries = helper.getLevel().registryAccess();
        var tag = furnace.saveWithoutMetadata(registries);
        tag.putFloat("Carbon", 0.5f);
        furnace.loadWithComponents(tag, registries);
        furnace.intakeAir(200);
        var items = furnace.getInventory();
        var nickel = BuiltInRegistries.ITEM.getTag(ModTags.Items.NICKEL_INGOTS).orElseThrow().get(0);
        var bronze = BuiltInRegistries.ITEM.getTag(ModTags.Items.BLACK_BRONZE_INGOTS).orElseThrow().get(0);
        items.setStackInSlot(SLOT_ALLOY_PRIMARY, new ItemStack(nickel, 3));
        items.setStackInSlot(SLOT_ALLOY_SECONDARY, new ItemStack(bronze, 3));
        helper.assertTrue(furnace.startAlloying(), "Stir rejected");
        furnace.serverTick();
        reload(helper, furnace);
        helper.assertTrue(furnace.isAlloying() && !furnace.startBlow() && !furnace.tap(), "Stir lost on reload");
        helper.assertTrue(items.extractItem(SLOT_LINING, 1, false).isEmpty(), "Lining removed during stir");
        for (int i = 1; i < Config.BESSEMER_CONVERTER_ALLOY_TICKS.get(); i++) furnace.serverTick();
        helper.assertTrue(furnace.isAlloyed() && !furnace.isAlloying(), "Stir did not finish on schedule");
        helper.assertTrue(items.getStackInSlot(SLOT_ALLOY_PRIMARY).isEmpty()
            && items.getStackInSlot(SLOT_ALLOY_SECONDARY).isEmpty(), "Alloy additions were not consumed");
        helper.assertTrue(furnace.tap(), "Alloyed batch could not be tapped");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void regrowthKeepsRemainder(GameTestHelper helper)
    {
        var furnace = hotConverter(helper);
        var level = helper.getLevel();
        var outlet = furnace.getBlockPos().west(2).south();
        level.setBlockAndUpdate(outlet, TFCBlocks.CRUCIBLE.get().defaultBlockState());
        int uses = furnace.getLiningRemainingUses();
        furnace.getInventory().setStackInSlot(SLOT_BLUEPRINT, new ItemStack(ModItems.MASTER_ALLOY_BLUEPRINT.get()));
        var tag = furnace.saveWithoutMetadata(level.registryAccess());
        tag.putBoolean("RegrowthSelected", true);
        tag.putFloat("Carbon", 1.8f);
        tag.putFloat("Temperature", 1300);
        furnace.loadWithComponents(tag, level.registryAccess());
        furnace.getInventory().setStackInSlot(SLOT_ALLOY_PRIMARY, new ItemStack(ModItems.WOOTZ_FRAGMENT.get()));
        helper.assertTrue(furnace.startAlloying(), "Regrowth rejected");
        helper.runAfterDelay(29, () -> assertUntapped(helper, furnace, uses));
        helper.runAfterDelay(31, () -> {
            var crucible = (CrucibleBlockEntity) level.getBlockEntity(outlet);
            int fragments = 0;
            for (int i = CrucibleBlockEntity.SLOT_INPUT_START; i <= CrucibleBlockEntity.SLOT_INPUT_END; i++)
            {
                var stack = crucible.getInventory().getStackInSlot(i);
                if (stack.is(ModItems.WOOTZ_FRAGMENT.get())) fragments += stack.getCount();
            }
            helper.assertTrue(fragments == 2 && furnace.getInventory().getStackInSlot(SLOT_ALLOY_PRIMARY).isEmpty(),
                "Expected one seed to produce two fragments");
            helper.assertTrue(furnace.getInputAmount() == 500 && furnace.getOutputAmount() == 0
                && furnace.hasComposition() && furnace.getLiningRemainingUses() == uses - 1, "Incorrect remainder or wear");
        });
        helper.runAfterDelay(62, () -> helper.assertTrue(furnace.getVisualPhase() == VISUAL_TAP_RETURN, "No return phase"));
        helper.runAfterDelay(102, () -> {
            helper.assertTrue(!furnace.isTapping() && furnace.getInputAmount() == 500
                && furnace.getLiningRemainingUses() == uses - 1, "Regrowth settled twice");
            level.removeBlock(outlet, false);
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void lostLiningBeforeTransfer(GameTestHelper helper)
    {
        var furnace = hotConverter(helper);
        helper.assertTrue(furnace.tap(), "Tap rejected");
        // Simulate an out-of-band inventory edit bypassing ordinary pipe access.
        helper.runAfterDelay(29, () -> furnace.getInventory().setStackInSlot(SLOT_LINING, ItemStack.EMPTY));
        helper.runAfterDelay(31, () -> {
            helper.assertTrue(furnace.getInputAmount() == 1000 && furnace.getOutputAmount() == 0,
                "Transferred without a lining");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void frozenCharge(GameTestHelper helper)
    {
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var level = helper.getLevel();
        level.setBlockAndUpdate(pos, ModBlocks.BESSEMER_CONVERTER.get().defaultBlockState());
        var furnace = (BessemerConverterBlockEntity) level.getBlockEntity(pos);
        var pipe = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        for (int amount : new int[] {1, 4, 5, 6, 1000})
        {
            int filled = pipe.fill(new FluidStack(castIronFluid(), amount), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == amount, "Small fills must remain possible");
            furnace.serverTick();
            var slag = furnace.getInventory().extractItem(SLOT_SLAG, 5, false);
            helper.assertTrue(furnace.getInputAmount() == 0, "Frozen charge remained in the tank");
            helper.assertTrue(amount < 6 ? slag.isEmpty() : slag.getCount() == 5
                && SmelterSlagItem.metalMb(slag) == (amount == 6 ? 1 : 160), "Incorrect recovery for " + amount);
        }
        helper.succeed();
    }

    private static BessemerConverterBlockEntity hotConverter(GameTestHelper helper)
    {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 0));
        for (int y = 0; y < 3; y++)
        {
            for (int x = -1; x <= 1; x++)
            {
                for (int z = 0; z < 3; z++)
                {
                    if (x != 0 || z == 2)
                        level.setBlockAndUpdate(pos.offset(x, y, z), ModBlocks.BESSEMER_CONVERTER_FRAME.get().defaultBlockState());
                }
            }
        }
        level.setBlockAndUpdate(pos.south().above(), ModBlocks.BESSEMER_CONVERTER_VESSEL.get().defaultBlockState());
        level.setBlockAndUpdate(pos, ModBlocks.BESSEMER_CONVERTER.get().defaultBlockState());
        var furnace = (BessemerConverterBlockEntity) level.getBlockEntity(pos);
        var tag = furnace.saveWithoutMetadata(level.registryAccess());
        tag.putFloat("Temperature", 1600);
        furnace.loadWithComponents(tag, level.registryAccess());
        furnace.getInventory().setStackInSlot(SLOT_LINING, new ItemStack(ModItems.BASIC_CONVERTER_LINING.get()));
        furnace.getFluidHandler().fill(new FluidStack(castIronFluid(), 1000), IFluidHandler.FluidAction.EXECUTE);
        furnace.serverTick();
        helper.assertTrue(furnace.isFormed() && furnace.hasComposition(), "Test frame did not form");
        return furnace;
    }

    private static void assertUntapped(GameTestHelper helper, BessemerConverterBlockEntity furnace, int uses)
    {
        helper.assertTrue(furnace.getInputAmount() == 1000 && furnace.getOutputAmount() == 0
            && furnace.getLiningRemainingUses() == uses, "Unexpected transfer or lining wear");
    }

    private static void reload(GameTestHelper helper, BessemerConverterBlockEntity furnace)
    {
        var registries = helper.getLevel().registryAccess();
        furnace.loadWithComponents(furnace.saveWithoutMetadata(registries), registries);
    }
}
