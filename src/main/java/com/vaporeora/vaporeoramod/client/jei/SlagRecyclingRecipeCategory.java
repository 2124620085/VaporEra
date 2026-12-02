package com.vaporeora.vaporeoramod.client.jei;

import com.vaporeora.vaporeoramod.content.smelting.SlagMetals;
import com.vaporeora.vaporeoramod.content.smelting.SmelterSlagItem;
import com.vaporeora.vaporeoramod.recipe.SlagRecyclingRecipe;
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
import net.minecraft.world.level.material.Fluid;

/**
 * JEI display for slag recycling. The actual metal depends on the slag's NBT,
 * so the category shows a copper slag example and explains the rule in text.
 */
public class SlagRecyclingRecipeCategory extends AbstractRecipeCategory<RecipeHolder<SlagRecyclingRecipe>>
{
    private final IDrawable slot;
    private final IDrawable arrow;

    public SlagRecyclingRecipeCategory(RecipeType<RecipeHolder<SlagRecyclingRecipe>> type, IGuiHelper helper)
    {
        super(
            type,
            Component.translatable("jei.vaporeora.slag_recycling"),
            helper.createDrawableIngredient(mezz.jei.api.constants.VanillaTypes.ITEM_STACK,
                new ItemStack(ModItems.SMELTING_FURNACE.get())),
            150,
            80
        );
        this.slot = helper.getSlotDrawable();
        this.arrow = helper.getRecipeArrow();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<SlagRecyclingRecipe> holder, IFocusGroup focuses)
    {
        final SlagRecyclingRecipe recipe = holder.value();

        final ItemStack slag = SmelterSlagItem.create("copper", 20, "matte", recipe.getInputCount());
        builder.addSlot(RecipeIngredientRole.INPUT, 8, 8)
            .addItemStack(slag)
            .setBackground(slot, -1, -1);

        final ItemStack reductant = firstItem(recipe.getReductant(), recipe.getReductantCount());
        if (!reductant.isEmpty())
        {
            builder.addSlot(RecipeIngredientRole.INPUT, 8, 30)
                .addItemStack(reductant)
                .setBackground(slot, -1, -1);
        }

        final ItemStack flux = firstItem(recipe.getFlux(), recipe.getFluxCount());
        if (!flux.isEmpty())
        {
            builder.addSlot(RecipeIngredientRole.INPUT, 30, 30)
                .addItemStack(flux)
                .setBackground(slot, -1, -1);
        }

        final Fluid fluid = SlagMetals.fluid("copper");
        if (fluid != null)
        {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 108, 8)
                .addFluidStack(fluid, 100)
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
    public void draw(RecipeHolder<SlagRecyclingRecipe> holder, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY)
    {
        arrow.draw(guiGraphics, 62, 18);

        final SlagRecyclingRecipe recipe = holder.value();
        guiGraphics.drawString(net.minecraft.client.Minecraft.getInstance().font,
            Component.translatable("jei.vaporeora.slag_recycling.note"), 8, 54, 0xFFE8D8A8, false);
        guiGraphics.drawString(net.minecraft.client.Minecraft.getInstance().font,
            Component.translatable("jei.vaporeora.slag_recycling.temperature", (int) recipe.getTemperature()),
            8, 66, 0xFFB8A98A, false);
    }
}
