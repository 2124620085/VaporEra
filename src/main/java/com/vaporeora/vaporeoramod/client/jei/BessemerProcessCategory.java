package com.vaporeora.vaporeoramod.client.jei;

import java.util.ArrayList;
import java.util.List;

import com.vaporeora.vaporeoramod.content.steelmaking.ConverterAlloyMode;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModTags;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.dries007.tfc.common.fluids.TFCFluids;
import net.dries007.tfc.util.Metal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;

public class BessemerProcessCategory extends AbstractRecipeCategory<BessemerProcessInfo>
{
    private static final int WIDTH = 220;
    private static final int HEIGHT = 178;
    private static final String KEY = "jei.vaporeora.bessemer_process";

    private final IDrawable slot;
    private final IDrawable arrow;

    public BessemerProcessCategory(RecipeType<BessemerProcessInfo> type, IGuiHelper helper)
    {
        super(type,
            Component.translatable(KEY),
            helper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
                new ItemStack(ModItems.BESSEMER_CONVERTER.get())),
            WIDTH, HEIGHT);
        this.slot = helper.getSlotDrawable();
        this.arrow = helper.getRecipeArrow();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, BessemerProcessInfo recipe, IFocusGroup focuses)
    {
        final BessemerProcessInfo.Stage stage = recipe.stage();
        if (stage.isBlowing())
        {
            fluidSlot(builder, RecipeIngredientRole.INPUT, 32, 30, "input_range")
                .addFluidStack(metalFluid(Metal.PIG_IRON), 1000)
                .addFluidStack(metalFluid(Metal.CAST_IRON), 1000)
                .addFluidStack(metalFluid(Metal.STEEL), 1000);
            fluidSlot(builder, RecipeIngredientRole.OUTPUT, 164, 30, "variable_output")
                .addFluidStack(metalFluid(stage.exampleOutput()), 1000);
            return;
        }

        final ConverterAlloyMode mode = stage.alloyMode();
        final TagKey<Item> primary = mode == ConverterAlloyMode.BLACK
            ? ModTags.Items.NICKEL_INGOTS : ModTags.Items.BLACK_STEEL_INGOTS;
        final TagKey<Item> secondary = switch (mode)
        {
            case BLACK -> ModTags.Items.BLACK_BRONZE_INGOTS;
            case BLUE -> ModTags.Items.BISMUTH_BRONZE_INGOTS;
            case RED -> ModTags.Items.BRASS_INGOTS;
        };
        fluidSlot(builder, RecipeIngredientRole.INPUT, 12, 30, "bath_example")
            .addFluidStack(metalFluid(Metal.STEEL), 1000);
        addIngotSlot(builder, primary, mode == ConverterAlloyMode.BLACK ? 3 : 21, 38, 30);
        addIngotSlot(builder, secondary, mode == ConverterAlloyMode.BLACK ? 3 : 5, 60, 30);
        if (mode.hasTertiary())
        {
            addIngotSlot(builder, mode == ConverterAlloyMode.BLUE
                ? ModTags.Items.STERLING_SILVER_INGOTS : ModTags.Items.ROSE_GOLD_INGOTS, 5, 82, 30);
        }

        fluidSlot(builder, RecipeIngredientRole.OUTPUT, 168, 30, "alloy_outputs_tooltip")
            .addFluidStack(mode.weakFluid(), 1000)
            .addFluidStack(mode.highCarbonFluid(), 1000);
    }

    private IRecipeSlotBuilder fluidSlot(IRecipeLayoutBuilder builder, RecipeIngredientRole role,
                                         int x, int y, String tooltipKey)
    {
        final IRecipeSlotBuilder fluid = builder.addSlot(role, x, y)
            .setFluidRenderer(1000, false, 16, 16)
            .addRichTooltipCallback((view, tooltip) -> {
                tooltip.getLines().removeIf(line -> line.left().orElse(null) instanceof Component text
                    && text.getContents() instanceof TranslatableContents contents
                    && contents.getKey().equals("jei.tooltip.liquid.amount"));
                tooltip.add(Component.translatable(KEY + "." + tooltipKey));
            });
        return role == RecipeIngredientRole.OUTPUT ? fluid.setOutputSlotBackground()
            : fluid.setBackground(this.slot, -1, -1);
    }

    private void addIngotSlot(IRecipeLayoutBuilder builder, TagKey<Item> tag, int count, int x, int y)
    {
        final List<ItemStack> stacks = new ArrayList<>();
        for (ItemStack stack : Ingredient.of(tag).getItems())
        {
            stacks.add(stack.copyWithCount(count));
        }
        builder.addSlot(RecipeIngredientRole.INPUT, x, y)
            .addItemStacks(stacks)
            .setBackground(this.slot, -1, -1);
    }

    private static Fluid metalFluid(Metal metal)
    {
        return TFCFluids.METALS.get(metal).getSource();
    }

    @Override
    public void draw(BessemerProcessInfo recipe, IRecipeSlotsView slots, GuiGraphics graphics,
                     double mouseX, double mouseY)
    {
        final Font font = Minecraft.getInstance().font;
        final BessemerProcessInfo.Stage stage = recipe.stage();
        graphics.drawString(font, Component.translatable(KEY + ".stage." + stage.id()), 8, 8, 0xFFE8D8A8, false);
        graphics.drawString(font, Component.translatable(KEY + ".defaults"), 8, 53, 0xFFB8A98A, false);

        if (stage.isBlowing())
        {
            this.arrow.draw(graphics, 96, 30);
            int row = drawText(graphics, font, "input_range", 70, 0xFFB8A98A);
            row = drawText(graphics, font, "carbon." + stage.id(), row, 0xFFE8D8A8);
            row = drawText(graphics, font, "target." + stage.id(), row, 0xFFB8E8A0);
            row = drawText(graphics, font, "variable_output", row, 0xFFB8A98A);
            drawText(graphics, font, "blow_requirements", row, 0xFFB8A98A);
            return;
        }

        this.arrow.draw(graphics, 120, 30);
        int row = drawText(graphics, font, "bath_example", 70, 0xFFE8D8A8);
        row = drawText(graphics, font, "ratio.first." + stage.id(), row, 0xFFB8E8A0);
        row = drawText(graphics, font, "ratio.second." + stage.id(), row, 0xFFB8E8A0);
        row = drawText(graphics, font, "alloy_requirements", row, 0xFFE8D8A8);
        row = drawText(graphics, font, "alloy_outputs", row, 0xFFB8A98A);
        drawText(graphics, font, "variable_output", row, 0xFFB8A98A);
    }

    private static int drawText(GuiGraphics graphics, Font font, String key, int row, int color)
    {
        for (var line : font.split(Component.translatable(KEY + "." + key), WIDTH - 16))
        {
            graphics.drawString(font, line, 8, row, color, false);
            row += font.lineHeight + 1;
        }
        return row + 2;
    }
}
