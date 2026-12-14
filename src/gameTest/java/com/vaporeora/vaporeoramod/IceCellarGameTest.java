package com.vaporeora.vaporeoramod;

import java.util.List;

import com.eerussianguy.firmalife.common.blockentities.DryingMatBlockEntity;
import com.eerussianguy.firmalife.common.blockentities.FoodShelfBlockEntity;
import com.eerussianguy.firmalife.common.blockentities.HangerBlockEntity;
import com.eerussianguy.firmalife.common.blocks.FLBlocks;
import com.eerussianguy.firmalife.common.items.FLFoodTraits;
import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarPreservation;
import com.vaporeora.vaporeoramod.content.animal.CarcassItem;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import net.dries007.tfc.common.blockentities.LargeVesselBlockEntity;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.wood.Wood;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.items.Food;
import net.dries007.tfc.common.items.TFCItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(vaporeora.MODID)
@PrefixGameTestTemplate(false)
public final class IceCellarGameTest
{
    @GameTest(template = "empty")
    public static void iceCellarTiers(GameTestHelper helper)
    {
        var apple = apple();
        var rack = ModFoodTraits.iceCellarTraitFor(8);
        var chest = ModFoodTraits.iceCellarContainerTraitFor(8);
        FoodCapability.applyTrait(apple, FLFoodTraits.SHELVED);
        IceCellarPreservation.normalizeStoredStack(apple, rack);
        helper.assertTrue(FoodCapability.hasTrait(apple, rack) && !FoodCapability.hasTrait(apple, FLFoodTraits.SHELVED),
            "Rack preservation bonuses stacked");
        var before = FoodCapability.get(apple);
        helper.assertTrue(!IceCellarPreservation.normalizeStoredStack(apple, rack) && FoodCapability.get(apple) == before,
            "Same tier rewrote the food clock");
        IceCellarPreservation.normalizeStoredStack(apple, chest);
        helper.assertTrue(FoodCapability.hasTrait(apple, chest) && !FoodCapability.hasTrait(apple, rack), "Wrong container tier");
        var carcass = CarcassItem.createFromDrops(List.of(apple));
        IceCellarPreservation.normalizeStoredStack(carcass, chest);
        helper.assertTrue(IceCellarPreservation.sanitizeTakenStack(carcass)
            && !IceCellarPreservation.sanitizeTakenStack(carcass), "Nested food should be cleaned once");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void iceCellarRacks(GameTestHelper helper)
    {
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var shelf = new FoodShelfBlockEntity(pos, FLBlocks.FOOD_SHELVES.get(Wood.OAK).get().defaultBlockState());
        var hanger = new HangerBlockEntity(pos, FLBlocks.HANGERS.get(Wood.OAK).get().defaultBlockState());
        var tier = ModFoodTraits.iceCellarTraitFor(8);
        for (var rack : List.of(shelf, hanger))
        {
            rack.setLevel(helper.getLevel());
            var stack = apple();
            rack.getInventory().setStackInSlot(0, stack);
            IceCellarPreservation.syncShelf(rack, tier);
            helper.assertTrue(FoodCapability.hasTrait(stack, tier), "Missing rack preservation");
            rack.updatePreservation(false);
            helper.assertTrue(!FoodCapability.hasTrait(stack, tier), "Firmalife could not remove rack preservation");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void iceCellarChestDrops(GameTestHelper helper)
    {
        var pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, Blocks.CHEST);
        var level = helper.getLevel();
        var at = helper.absolutePos(pos);
        var chest = (ChestBlockEntity) level.getBlockEntity(at);
        var tier = ModFoodTraits.iceCellarContainerTraitFor(8);
        chest.setItem(0, apple());
        IceCellarPreservation.syncContainer(chest, tier);
        helper.assertTrue(FoodCapability.hasTrait(chest.getItem(0), tier), "Missing chest preservation");
        level.destroyBlock(at, true);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(1),
            entity -> entity.getItem().is(TFCItems.FOOD.get(Food.RED_APPLE).get()));
        helper.assertTrue(drops.size() == 1 && !FoodCapability.hasTrait(drops.getFirst().getItem(), tier),
            "Chest drop retained the tier");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void iceCellarExtraction(GameTestHelper helper)
    {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var inventory = player.getInventory();
        var box = new SimpleContainer(27);
        var menu = ChestMenu.threeRows(1, inventory, box);
        var tier = ModFoodTraits.iceCellarContainerTraitFor(8);
        var cold = FoodCapability.applyTrait(apple(), tier);
        menu.setCarried(cold.copy());
        helper.assertTrue(!FoodCapability.hasTrait(menu.getCarried(), tier), "Cursor retained preservation");
        menu.setCarried(ItemStack.EMPTY);
        box.setItem(0, cold);
        menu.quickMoveStack(player, 0);
        var moved = inventory.getItem(8);
        helper.assertTrue(box.isEmpty() && moved.is(TFCItems.FOOD.get(Food.RED_APPLE).get()) && !FoodCapability.hasTrait(moved, tier),
            "Shift-click must clean the destination stack");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void iceCellarVessel(GameTestHelper helper)
    {
        var pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos.below(), Blocks.STONE);
        helper.setBlock(pos, TFCBlocks.LARGE_VESSEL.get());
        var level = helper.getLevel();
        var vessel = (LargeVesselBlockEntity) level.getBlockEntity(helper.absolutePos(pos));
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var inventory = player.getInventory();
        var menu = vessel.createMenu(1, inventory, player);
        var tier = ModFoodTraits.iceCellarContainerTraitFor(8);
        var cold = FoodCapability.applyTrait(apple(), tier);
        menu.setCarried(cold.copy());
        helper.assertTrue(!FoodCapability.hasTrait(menu.getCarried(), tier), "TFC cursor retained preservation");
        menu.setCarried(ItemStack.EMPTY);

        // Only one apple fits. The stack left in the vessel still belongs to the cellar.
        for (int i = 0; i < 36; i++) inventory.setItem(i, new ItemStack(Items.STONE));
        inventory.setItem(0, cold.copyWithCount(cold.getMaxStackSize() - 1));
        vessel.getInventory().setStackInSlot(0, cold.copyWithCount(2));
        menu.quickMoveStack(player, 0);
        var remainder = vessel.getInventory().getStackInSlot(0);
        helper.assertTrue(remainder.getCount() == 1 && FoodCapability.hasTrait(remainder, tier), "Stored remainder lost its tier");
        helper.assertTrue(inventory.getItem(0).getCount() == cold.getMaxStackSize()
            && !FoodCapability.hasTrait(inventory.getItem(0), tier), "Partial transfer retained the tier");

        vessel.ejectInventory();
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(pos)).inflate(1),
            entity -> entity.getItem().is(cold.getItem()));
        helper.assertTrue(drops.size() == 1 && !FoodCapability.hasTrait(drops.getFirst().getItem(), tier),
            "Vessel drop retained the tier");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void iceCellarDryingTimer(GameTestHelper helper)
    {
        var pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos.below(), Blocks.STONE);
        helper.setBlock(pos.above(), Blocks.STONE);
        helper.setBlock(pos, FLBlocks.DRYING_MAT.get());
        var mat = (DryingMatBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        var tier = ModFoodTraits.iceCellarContainerTraitFor(8);
        mat.getInventory().insertItem(0, FoodCapability.applyTrait(apple(), tier), false);
        mat.updateCache();
        mat.start();
        long initial = mat.getTicksLeft();
        helper.runAfterDelay(20, () -> {
            long before = mat.getTicksLeft();
            IceCellarPreservation.syncContainer(mat, tier);
            IceCellarPreservation.syncContainer(mat, tier);
            helper.assertTrue(before > 0 && before < initial && mat.getTicksLeft() == before, "Drying timer restarted");
            helper.assertTrue(!FoodCapability.hasTrait(mat.readStack(), tier), "Legacy storage bonus remained on a drying mat");
            helper.succeed();
        });
    }

    private static ItemStack apple()
    {
        return new ItemStack(TFCItems.FOOD.get(Food.RED_APPLE).get());
    }
}
