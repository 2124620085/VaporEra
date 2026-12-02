package com.vaporeora.vaporeoramod.client.jei;

import com.eerussianguy.firmalife.compat.jei.FLJEIPlugin;
import com.vaporeora.vaporeoramod.recipe.ConvertingRecipe;
import com.vaporeora.vaporeoramod.recipe.HammerAnvilRecipe;
import com.vaporeora.vaporeoramod.recipe.RoastingRecipe;
import com.vaporeora.vaporeoramod.recipe.SlagRecyclingRecipe;
import com.vaporeora.vaporeoramod.recipe.SmeltingRecipe;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModRecipeTypes;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.TFCTags;
import net.minecraft.world.item.crafting.Ingredient;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * JEI display for VaporEra's custom recipe types. TFC's own JEI plugin already
 * displays tfc:heating recipes, so only roasting and hammer-anvil need entries here.
 */
@JeiPlugin
public final class VaporEoraJeiPlugin implements IModPlugin
{
    public static final RecipeType<RecipeHolder<RoastingRecipe>> ROASTING =
        RecipeType.createRecipeHolderType(ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "roasting"));

    public static final RecipeType<RecipeHolder<HammerAnvilRecipe>> HAMMER_ANVIL =
        RecipeType.createRecipeHolderType(ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "hammer_anvil"));

    public static final RecipeType<RecipeHolder<SmeltingRecipe>> SMELTING =
        RecipeType.createRecipeHolderType(ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "smelting"));

    public static final RecipeType<RecipeHolder<ConvertingRecipe>> CONVERTING =
        RecipeType.createRecipeHolderType(ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "converting"));

    public static final RecipeType<RecipeHolder<SlagRecyclingRecipe>> SLAG_RECYCLING =
        RecipeType.createRecipeHolderType(ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "slag_recycling"));

    public static final RecipeType<BessemerMultiblockInfo> BESSEMER_MULTIBLOCK =
        RecipeType.create(vaporeora.MODID, "bessemer_multiblock", BessemerMultiblockInfo.class);

    public static final RecipeType<BessemerProcessInfo> BESSEMER_PROCESS =
        RecipeType.create(vaporeora.MODID, "bessemer_process", BessemerProcessInfo.class);

    @Override
    public ResourceLocation getPluginUid()
    {
        return ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration)
    {
        final IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
            new RoastingRecipeCategory(ROASTING, gui),
            new HammerAnvilRecipeCategory(HAMMER_ANVIL, gui),
            new SmeltingRecipeCategory(SMELTING, gui),
            new ConvertingRecipeCategory(CONVERTING, gui),
            new SlagRecyclingRecipeCategory(SLAG_RECYCLING, gui),
            new BessemerMultiblockCategory(BESSEMER_MULTIBLOCK, gui),
            new BessemerProcessCategory(BESSEMER_PROCESS, gui)
        );
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration)
    {
        final var level = Minecraft.getInstance().level;
        if (level == null)
        {
            return;
        }

        final var manager = level.getRecipeManager();
        registration.addRecipes(ROASTING, manager.getAllRecipesFor(ModRecipeTypes.ROASTING.get()));
        registration.addRecipes(HAMMER_ANVIL, manager.getAllRecipesFor(ModRecipeTypes.HAMMER_ANVIL.get()));
        registration.addRecipes(SMELTING, manager.getAllRecipesFor(ModRecipeTypes.SMELTING.get()));
        registration.addRecipes(CONVERTING, manager.getAllRecipesFor(ModRecipeTypes.CONVERTING.get()));
        registration.addRecipes(SLAG_RECYCLING, manager.getAllRecipesFor(ModRecipeTypes.SLAG_RECYCLING.get()));
        registration.addRecipes(BESSEMER_MULTIBLOCK, java.util.List.of(new BessemerMultiblockInfo()));
        registration.addRecipes(BESSEMER_PROCESS, java.util.Arrays.stream(BessemerProcessInfo.Stage.values())
            .map(BessemerProcessInfo::new).toList());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration)
    {
        registration.addRecipeCatalyst(new ItemStack(ModItems.ROASTING_FURNACE.get()), ROASTING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.HAMMER_ANVIL.get()), HAMMER_ANVIL);
        registration.addRecipeCatalyst(new ItemStack(ModItems.SMELTING_FURNACE.get()), SMELTING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.CONVERTING_FURNACE.get()), CONVERTING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.SMELTING_FURNACE.get()), SLAG_RECYCLING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.BESSEMER_CONVERTER.get()), BESSEMER_MULTIBLOCK);
        registration.addRecipeCatalyst(new ItemStack(ModItems.BESSEMER_CONVERTER.get()), BESSEMER_PROCESS);
        registration.addRecipeCatalyst(new ItemStack(ModItems.BESSEMER_CONVERTER_FRAME.get()), BESSEMER_MULTIBLOCK);
        registration.addRecipeCatalyst(new ItemStack(ModItems.BESSEMER_CONVERTER_VESSEL.get()), BESSEMER_MULTIBLOCK);
        registration.addRecipeCatalyst(new ItemStack(ModItems.SMOKING_OVEN.get()), FLJEIPlugin.SMOKING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.DRYING_KILN.get()), FLJEIPlugin.DRYING);
        for (final ItemStack anvil : Ingredient.of(TFCTags.Items.ANVILS).getItems())
        {
            registration.addRecipeCatalyst(anvil, HAMMER_ANVIL);
        }
    }
}
