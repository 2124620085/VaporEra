package com.vaporeora.vaporeoramod.client.jei;

import com.vaporeora.vaporeoramod.recipe.RoastingRecipe;
import com.vaporeora.vaporeoramod.registry.ModItems;
import mezz.jei.api.constants.VanillaTypes;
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

public class RoastingRecipeCategory extends AbstractRecipeCategory<RecipeHolder<RoastingRecipe>>
{
    private final IDrawable slot;
    private final IDrawable arrow;

    public RoastingRecipeCategory(RecipeType<RecipeHolder<RoastingRecipe>> type, IGuiHelper helper)
    {
        super(
            type,
            Component.translatable("jei.vaporeora.roasting"),
            helper.createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(ModItems.ROASTING_FURNACE.get())),
            120,
            60
        );
        this.slot = helper.getSlotDrawable();
        this.arrow = helper.getRecipeArrow();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<RoastingRecipe> holder, IFocusGroup focuses)
    {
        final RoastingRecipe recipe = holder.value();

        builder.addSlot(RecipeIngredientRole.INPUT, 10, 22)
            .addIngredients(recipe.getIngredients().get(0))
            .setBackground(slot, -1, -1);

        builder.addSlot(RecipeIngredientRole.OUTPUT, 80, 12)
            .addItemStack(recipe.getResult())
            .setOutputSlotBackground();

        if (!recipe.getSecondaryResult().isEmpty())
        {
            final var secondarySlot = builder.addSlot(RecipeIngredientRole.OUTPUT, 80, 34)
                .addItemStack(recipe.getSecondaryResult())
                .setOutputSlotBackground();
            if (recipe.getSecondaryChance() < 1f)
            {
                secondarySlot.addRichTooltipCallback((view, tooltip) -> tooltip.add(
                    Component.translatable("jei.vaporeora.chance", Math.round(recipe.getSecondaryChance() * 100f))));
            }
        }
    }

    @Override
    public void draw(RecipeHolder<RoastingRecipe> holder, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY)
    {
        arrow.draw(guiGraphics, 45, 22);
    }
}
