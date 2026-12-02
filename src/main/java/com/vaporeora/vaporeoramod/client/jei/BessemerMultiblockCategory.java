package com.vaporeora.vaporeoramod.client.jei;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModTags;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Lightweight JEI building guide for the Bessemer converter.
 *
 * <p>GregTech's multiblock preview uses ModularUI's SchemaRenderer and an
 * in-world ghost renderer. This project does not depend on those libraries, so
 * the same information is presented as a 3D wireframe blueprint, three
 * layer-by-layer top views and the required item slots.</p>
 */
public class BessemerMultiblockCategory extends AbstractRecipeCategory<BessemerMultiblockInfo>
{
    private static final int WIDTH = 200;
    private static final int HEIGHT = 196;

    private static final int PREVIEW_CX = 68;
    private static final int PREVIEW_CY = 72;

    private final IDrawable slot;

    public BessemerMultiblockCategory(RecipeType<BessemerMultiblockInfo> type, IGuiHelper helper)
    {
        super(
            type,
            Component.translatable("jei.vaporeora.bessemer_multiblock"),
            helper.createDrawableIngredient(VanillaTypes.ITEM_STACK,
                new ItemStack(ModItems.BESSEMER_CONVERTER.get())),
            WIDTH,
            HEIGHT
        );
        this.slot = helper.getSlotDrawable();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, BessemerMultiblockInfo recipe, IFocusGroup focuses)
    {
        builder.addSlot(RecipeIngredientRole.OUTPUT, 150, 8)
            .addItemStack(new ItemStack(ModItems.BESSEMER_CONVERTER.get()))
            .setOutputSlotBackground();

        builder.addSlot(RecipeIngredientRole.INPUT, 150, 34)
            .addItemStack(new ItemStack(ModItems.BESSEMER_CONVERTER_FRAME.get(), 21))
            .setBackground(slot, -1, -1);

        builder.addSlot(RecipeIngredientRole.INPUT, 150, 60)
            .addItemStack(new ItemStack(ModItems.HOT_BLAST_STOVE.get()))
            .setBackground(slot, -1, -1);

        builder.addSlot(RecipeIngredientRole.INPUT, 150, 86)
            .addItemStack(new ItemStack(TFCBlocks.CRUCIBLE.get().asItem()))
            .setBackground(slot, -1, -1);

        builder.addSlot(RecipeIngredientRole.INPUT, 174, 34)
            .addItemStack(new ItemStack(ModItems.BESSEMER_CONVERTER_VESSEL.get()))
            .setBackground(slot, -1, -1);

        final ItemStack[] fluxes = Ingredient.of(ModTags.Items.SMELTER_FLUX).getItems();
        if (fluxes.length > 0 && !fluxes[0].isEmpty())
        {
            builder.addSlot(RecipeIngredientRole.INPUT, 150, 112)
                .addItemStack(fluxes[0])
                .setBackground(slot, -1, -1);
        }
    }

    @Override
    public void draw(BessemerMultiblockInfo recipe, IRecipeSlotsView recipeSlotsView,
                     GuiGraphics guiGraphics, double mouseX, double mouseY)
    {
        drawBlueprint(guiGraphics);

        final var font = Minecraft.getInstance().font;

        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.title"),
            8, 118, 0xFFE8D8A8, false);
        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.front"),
            8, 130, 0xFFB8A98A, false);

        // Three top views, back row at the top and front row at the bottom.
        drawLayer(guiGraphics, 8, 150, 0);
        drawLayer(guiGraphics, 48, 150, 1);
        drawLayer(guiGraphics, 88, 150, 2);

        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.layer.bottom"),
            8, 140, 0xFFE8A050, false);
        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.layer.middle"),
            48, 140, 0xFFE8A050, false);
        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.layer.top"),
            88, 140, 0xFFE8A050, false);

        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.front_mark"),
            20, 177, 0xFFB8A98A, false);
        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.front_mark"),
            60, 177, 0xFFB8A98A, false);
        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.front_mark"),
            100, 177, 0xFFB8A98A, false);

        // Slot labels.
        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.slot.controller"),
            146, 26, 0xFFB8A98A, false);
        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.slot.frame"),
            146, 52, 0xFFB8A98A, false);
        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.slot.stove"),
            146, 78, 0xFFB8A98A, false);
        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.slot.crucible"),
            146, 104, 0xFFB8A98A, false);
        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.slot.flux"),
            146, 130, 0xFFB8A98A, false);

        // Functional notes.
        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.note.stove"),
            120, 146, 0xFF8FB8D8, false);
        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.note.crucible"),
            120, 160, 0xFF8FB8D8, false);

        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.legend"),
            8, 186, 0xFF8A8078, false);
        guiGraphics.drawString(font, Component.translatable("jei.vaporeora.bessemer_multiblock.note.ports"),
            120, 186, 0xFF8FB8D8, false);
    }

    /**
     * Isometric wireframe. Frame blocks are light grey, the controller is
     * green, the vessel is blue and the open cells are yellow.
     * Depth testing is disabled so the whole blueprint stays readable.
     */
    private void drawBlueprint(GuiGraphics guiGraphics)
    {
        final PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        pose.translate(PREVIEW_CX, PREVIEW_CY, 120);
        pose.scale(15f, -15f, 15f);
        pose.mulPose(Axis.XP.rotationDegrees(28));
        pose.mulPose(Axis.YP.rotationDegrees(45));
        pose.translate(0f, -1.5f, -1f);

        final MultiBufferSource.BufferSource buffers = guiGraphics.bufferSource();
        final VertexConsumer lines = buffers.getBuffer(RenderType.lines());

        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();

        for (int y = 0; y <= 2; y++)
        {
            for (int x = -1; x <= 1; x++)
            {
                for (int z = 0; z <= 2; z++)
                {
                    final int kind = cellKind(x, y, z);
                    if (kind < 0)
                    {
                        continue;
                    }
                    final float[] color = colorFor(kind);
                    LevelRenderer.renderLineBox(pose, lines,
                        x, y, z,
                        x + 1, y + 1, z + 1,
                        color[0], color[1], color[2], color[3]);
                }
            }
        }

        buffers.endBatch(RenderType.lines());
        RenderSystem.enableDepthTest();
        pose.popPose();
    }

    private void drawLayer(GuiGraphics guiGraphics, int x, int y, int layer)
    {
        for (int row = 0; row < 3; row++)
        {
            // Top view: row 0 is the back, row 2 is the front.
            final int z = 2 - row;
            for (int col = 0; col < 3; col++)
            {
                final int worldX = col - 1;
                final int kind = cellKind(worldX, layer, z);
                final int color = layerColor(kind);
                guiGraphics.fill(x + col * 9, y + row * 9,
                    x + col * 9 + 8, y + row * 9 + 8, color);
            }
        }
    }

    /**
     * @return 0 frame, 1 controller, 2 vessel, 3 air, -1 none
     */
    private static int cellKind(int x, int y, int z)
    {
        if (x == 0 && z == 0)
        {
            return y == 0 ? 1 : 3;
        }
        if (x == 0 && z == 1)
        {
            return y == 1 ? 2 : 3;
        }
        if (x == -1 || x == 1 || z == 0 || z == 2)
        {
            return 0;
        }
        return -1;
    }

    private static float[] colorFor(int kind)
    {
        return switch (kind)
        {
            case 1 -> new float[] { 0.35f, 0.95f, 0.35f, 1.0f };
            case 2 -> new float[] { 0.35f, 0.65f, 1.0f, 1.0f };
            case 3 -> new float[] { 1.0f, 0.82f, 0.25f, 1.0f };
            default -> new float[] { 0.72f, 0.76f, 0.82f, 0.95f };
        };
    }

    private static int layerColor(int kind)
    {
        return switch (kind)
        {
            case 1 -> 0xFF5AC05A;
            case 2 -> 0xFF59A6FF;
            case 3 -> 0xFF2A2622;
            default -> 0xFF8A9098;
        };
    }
}
