package com.vaporeora.vaporeoramod.client.jei;

import com.vaporeora.vaporeoramod.recipe.ConvertingRecipe;
import com.vaporeora.vaporeoramod.registry.ModItems;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

public class ConvertingRecipeCategory extends AbstractRecipeCategory<RecipeHolder<ConvertingRecipe>>
{
    private final IDrawable slot;
    private final IDrawable arrow;

    public ConvertingRecipeCategory(RecipeType<RecipeHolder<ConvertingRecipe>> type, IGuiHelper helper)
    {
        super(
            type,
            Component.translatable("jei.vaporeora.converting"),
            helper.createDrawableIngredient(mezz.jei.api.constants.VanillaTypes.ITEM_STACK,
                new ItemStack(ModItems.CONVERTING_FURNACE.get())),
            170,
            82
        );
        this.slot = helper.getSlotDrawable();
        this.arrow = helper.getRecipeArrow();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<ConvertingRecipe> holder, IFocusGroup focuses)
    {
        final ConvertingRecipe recipe = holder.value();

        final ItemStack input = firstItem(recipe.getIngredient(), recipe.getInputCount());
        if (!input.isEmpty())
        {
            builder.addSlot(RecipeIngredientRole.INPUT, 8, 8)
                .addItemStack(input)
                .setBackground(slot, -1, -1);
        }

        final ItemStack flux = firstItem(recipe.getFlux(), recipe.getFluxCount());
        if (!flux.isEmpty())
        {
            builder.addSlot(RecipeIngredientRole.INPUT, 30, 8)
                .addItemStack(flux)
                .setBackground(slot, -1, -1);
        }

        final ItemStack result = recipe.getResultItem();
        if (!result.isEmpty())
        {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 108, 8)
                .addItemStack(result)
                .setOutputSlotBackground();
        }

        final ItemStack slag = recipe.getSlagStack();
        if (!slag.isEmpty())
        {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 108, 30)
                .addItemStack(slag)
                .setOutputSlotBackground();
        }
    }

    private static ItemStack firstItem(net.minecraft.world.item.crafting.Ingredient ingredient, int count)
    {
        if (ingredient == null || ingredient.isEmpty())
        {
            return ItemStack.EMPTY;
        }
        final ItemStack[] items = ingredient.getItems();
        return items.length == 0 ? ItemStack.EMPTY : items[0].copyWithCount(Math.max(1, count));
    }

    @Override
    public void draw(RecipeHolder<ConvertingRecipe> holder, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY)
    {
        arrow.draw(guiGraphics, 62, 18);

        final ConvertingRecipe recipe = holder.value();
        guiGraphics.drawString(net.minecraft.client.Minecraft.getInstance().font,
            Component.translatable("jei.vaporeora.converting.temperature", (int) recipe.getTemperature()),
            8, 54, 0xFFE8D8A8, false);
        guiGraphics.drawString(net.minecraft.client.Minecraft.getInstance().font,
            Component.translatable("jei.vaporeora.converting.air." + recipe.getMinAirTier()),
            8, 66, 0xFFB8A98A, false);
        if (recipe.getGas() > 0)
        {
            guiGraphics.drawString(net.minecraft.client.Minecraft.getInstance().font,
                Component.translatable("jei.vaporeora.converting.gas",
                    Component.translatable("gui.vaporeora.hazard." + recipe.getHazard().getSerializedName()),
                    recipe.getGas(), recipe.getDustCount()),
                8, 78, 0xFFD08050, false);
        }
    }
}
