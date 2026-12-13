package com.vaporeora.vaporeoramod;

import com.eerussianguy.firmalife.common.items.FLFoodTraits;
import com.eerussianguy.firmalife.common.items.FLItems;
import com.eerussianguy.firmalife.common.recipes.DryingRecipe;
import com.eerussianguy.firmalife.common.recipes.FLRecipeTypes;
import com.eerussianguy.firmalife.common.util.FLFruit;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.items.Food;
import net.dries007.tfc.common.items.TFCItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(vaporeora.MODID)
@PrefixGameTestTemplate(false)
public final class FruitDryingGameTest
{
    @GameTest(template = "empty")
    public static void fruitDrying(GameTestHelper helper)
    {
        var recipes = helper.getLevel().getRecipeManager().getAllRecipesFor(FLRecipeTypes.DRYING.get());
        var apple = new ItemStack(TFCItems.FOOD.get(Food.RED_APPLE).get());
        var pineapple = new ItemStack(FLItems.FRUITS.get(FLFruit.PINEAPPLE).get());
        helper.assertTrue(FoodCapability.hasTrait(dry(apple), FLFoodTraits.DRIED), "Plain apple should dry");
        helper.assertTrue(dry(pineapple).is(FLItems.PINEAPPLE_FIBER.get()), "Plain pineapple should yield fiber");

        for (var item : BuiltInRegistries.ITEM.getTag(ModTags.Items.FOODS_FRUIT).orElseThrow())
        {
            var fruit = new ItemStack(item);
            if (!FoodCapability.has(fruit)) continue;

            FoodCapability.applyTrait(fruit, ModFoodTraits.SUGARED);
            long matches = recipes.stream().filter(r -> r.value().matches(fruit)).count();
            helper.assertTrue(matches == 1, "Expected one drying recipe for sugared " + fruit + ", got " + matches);
            var candy = dry(fruit);
            helper.assertTrue(candy.is(fruit.getItem()) && FoodCapability.hasTrait(candy, ModFoodTraits.CANDIED)
                && !FoodCapability.hasTrait(candy, ModFoodTraits.SUGARED), "Incorrect candied fruit " + fruit);
            helper.assertTrue(DryingRecipe.getRecipe(candy) == null, "Can dry candied fruit again " + candy);
        }

        // Opened preserves can retain a drying trait. It must not extend the lifetime of candied fruit.
        FoodCapability.applyTrait(apple, ModFoodTraits.SUGARED);
        var plain = dry(apple);
        FoodCapability.applyTrait(apple, FLFoodTraits.DRIED);
        FoodCapability.applyTrait(apple, ModFoodTraits.iceCellarContainerTraitFor(8.0));
        var preserved = dry(apple);
        float expected = FoodCapability.get(plain).getDecayDateModifier();
        helper.assertTrue(Math.abs(FoodCapability.get(preserved).getDecayDateModifier() - expected) < 1e-6f,
            "Candied fruit retained preservation bonuses");
        helper.succeed();
    }

    private static ItemStack dry(ItemStack input)
    {
        var recipe = DryingRecipe.getRecipe(input);
        if (recipe == null) throw new IllegalStateException("No drying recipe for " + input);
        return recipe.assemble(input);
    }
}
