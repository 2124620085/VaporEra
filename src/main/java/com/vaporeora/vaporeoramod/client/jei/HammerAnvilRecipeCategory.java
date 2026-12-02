package com.vaporeora.vaporeoramod.client.jei;

import com.vaporeora.vaporeoramod.recipe.HammerAnvilRecipe;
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

public class HammerAnvilRecipeCategory extends AbstractRecipeCategory<RecipeHolder<HammerAnvilRecipe>>
{
    private final IDrawable slot;
    private final IDrawable arrow;

    public HammerAnvilRecipeCategory(RecipeType<RecipeHolder<HammerAnvilRecipe>> type, IGuiHelper helper)
    {
        super(
            type,
            Component.translatable("jei.vaporeora.hammer_anvil"),
            helper.createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(ModItems.HAMMER_ANVIL.get())),
            130,
            86
        );
        this.slot = helper.getSlotDrawable();
        this.arrow = helper.getRecipeArrow();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<HammerAnvilRecipe> holder, IFocusGroup focuses)
    {
        final HammerAnvilRecipe recipe = holder.value();

        final var inputSlot = builder.addSlot(RecipeIngredientRole.INPUT, 10, 22)
            .addIngredients(recipe.getIngredients().get(0))
            .setBackground(slot, -1, -1);

        if (recipe.getMinTemperature() > 0f)
        {
            inputSlot.addRichTooltipCallback((view, tooltip) -> tooltip.add(
                Component.translatable("jei.vaporeora.hammer_anvil.temperature",
                    Math.round(recipe.getMinTemperature()))));
        }
        if (recipe.getMinAnvilTier() > 0)
        {
            inputSlot.addRichTooltipCallback((view, tooltip) -> tooltip.add(
                Component.translatable("jei.vaporeora.hammer_anvil.tier", recipe.getMinAnvilTier())));
        }

        builder.addSlot(RecipeIngredientRole.CATALYST, 32, 22)
            .addIngredients(recipe.getIngredients().get(1))
            .setBackground(slot, -1, -1);

        builder.addSlot(RecipeIngredientRole.OUTPUT, 90, 6)
            .addItemStack(recipe.getResult())
            .setOutputSlotBackground();

        if (!recipe.getBonusResult().isEmpty())
        {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 90, 26)
                .addItemStack(recipe.getBonusResult())
                .setOutputSlotBackground()
                .addRichTooltipCallback((view, tooltip) -> tooltip.add(
                    Component.translatable("jei.vaporeora.chance", Math.round(recipe.getBonusChance() * 100f))));
        }

        final ItemStack roundByproduct = recipe.getRoundByproduct();
        final boolean hasByproduct = !recipe.getByproduct().isEmpty();

        if (hasByproduct)
        {
            final var byproductSlot = builder.addSlot(RecipeIngredientRole.OUTPUT, 90, 46)
                .addItemStack(recipe.getByproduct())
                .setOutputSlotBackground();
            if (recipe.getByproductChance() < 1f)
            {
                byproductSlot.addRichTooltipCallback((view, tooltip) -> tooltip.add(
                    Component.translatable("jei.vaporeora.chance", Math.round(recipe.getByproductChance() * 100f))));
            }
        }

        if (!roundByproduct.isEmpty())
        {
            final var roundSlot = builder.addSlot(RecipeIngredientRole.OUTPUT, hasByproduct ? 110 : 90, 46)
                .addItemStack(roundByproduct)
                .setOutputSlotBackground();
            roundSlot.addRichTooltipCallback((view, tooltip) -> tooltip.add(
                Component.translatable("jei.vaporeora.hammer_anvil.round_byproduct",
                    Math.round(recipe.getRoundByproductChance() * 100f))));
        }
    }

    @Override
    public void draw(RecipeHolder<HammerAnvilRecipe> holder, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY)
    {
        arrow.draw(guiGraphics, 56, 22);

        final HammerAnvilRecipe recipe = holder.value();
        if (recipe.getRounds() > 1 || recipe.getHits() > 1)
        {
            final Component text = Component.translatable("jei.vaporeora.hammer_anvil.rounds",
                recipe.getHits(), recipe.getRounds());
            final var font = net.minecraft.client.Minecraft.getInstance().font;
            final int width = font.width(text);
            guiGraphics.drawString(font, text, Math.max(2, (130 - width) / 2), 72, 0xFFE8D8A8, false);
        }
    }
}
