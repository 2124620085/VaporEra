package com.vaporeora.vaporeoramod.client;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import com.daqem.uilib.client.gui.AbstractContainerScreen;
import com.vaporeora.vaporeoramod.content.crucible.LargeCrucibleMenu;
import net.dries007.tfc.common.component.heat.Heat;
import net.dries007.tfc.config.TFCConfig;
import net.dries007.tfc.util.tooltip.Tooltips;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class LargeCrucibleScreen extends AbstractContainerScreen<LargeCrucibleMenu>
{
    private static final ResourceLocation TFC_CRUCIBLE = ResourceLocation.fromNamespaceAndPath("tfc", "textures/gui/crucible.png");
    private static final int VISIBLE_ROWS = 6;
    private static final int COMPOSITION_X = 194;
    private CompoundTag lastSnapshot;
    private List<String> metals = List.of();
    private int scroll;

    public LargeCrucibleScreen(LargeCrucibleMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title);
        imageWidth = 310;
        imageHeight = 184;
        titleLabelX = 28;
        inventoryLabelX = 28;
        inventoryLabelY = 93;
    }

    @Override public void startScreen() {}

    @Override public void onTickScreen(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {}

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        graphics.fill(0, 0, width, height, 0x99000000);
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff292624);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight, 0xffa46e46);
        graphics.renderOutline(leftPos + 3, topPos + 3, imageWidth - 6, imageHeight - 6, 0xff51423a);
        graphics.fill(leftPos + 7, topPos + 88, leftPos + imageWidth - 7, topPos + 89, 0xff51423a);
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
            {
                drawSlot(graphics, 28 + col * 18, 25 + row * 18);
                drawSlot(graphics, 28 + col * 18, 104 + row * 18);
            }
        for (int col = 0; col < 9; col++) drawSlot(graphics, 28 + col * 18, 162);
        drawSlot(graphics, LargeCrucibleMenu.LINING_X, LargeCrucibleMenu.LINING_Y);
        graphics.fill(leftPos + 10, topPos + 24, leftPos + 19, topPos + 82, 0xff100e0d);
        graphics.renderOutline(leftPos + 10, topPos + 24, 9, 58, 0xff987153);
        graphics.fillGradient(leftPos + 12, topPos + 26, leftPos + 17, topPos + 80, 0xfff2d28a, 0xff532b24);
        final int heat = Math.clamp(Heat.scaleTemperatureForGui(menu.temperature()), 0, 51);
        graphics.blit(TFC_CRUCIBLE, leftPos + 7, topPos + 76 - heat, 176, 0, 15, 5);
        graphics.fill(leftPos + COMPOSITION_X - 2, topPos + 22, leftPos + imageWidth - 7, topPos + 153, 0xff211f1d);
        graphics.renderOutline(leftPos + COMPOSITION_X - 2, topPos + 22, imageWidth - COMPOSITION_X - 5, 131, 0xff72543e);
    }

    private void drawSlot(GuiGraphics graphics, int x, int y)
    {
        final int left = leftPos + x - 1;
        final int top = topPos + y - 1;
        graphics.fill(left, top, left + 18, top + 18, 0xff946347);
        graphics.fill(left, top, left + 17, top + 17, 0xff181411);
        graphics.fill(left + 1, top + 1, left + 17, top + 17, 0xff423831);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY)
    {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0xffead7b6, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xffc7b69c, false);
        graphics.drawString(font, Component.translatable("gui.vaporeora.large_crucible.lining"), 220, 164, 0xffead7b6, false);
        final CompoundTag snapshot = menu.composition();
        final CompoundTag contents = snapshot.getCompound("content");
        if (snapshot != lastSnapshot)
        {
            lastSnapshot = snapshot;
            metals = contents.getAllKeys().stream().sorted(Comparator.<String>comparingDouble(contents::getDouble)
                .reversed().thenComparing(Comparator.naturalOrder())).toList();
            scroll = Math.clamp(scroll, 0, Math.max(0, metals.size() - VISIBLE_ROWS));
        }

        graphics.drawString(font, Component.translatable("gui.vaporeora.large_crucible.composition"), COMPOSITION_X, 8, 0xffead7b6, false);
        final int amount = snapshot.getInt("amount");
        graphics.drawString(font, amount + " mB", COMPOSITION_X + 3, 25, 0xffe3b582, false);
        final var resultId = ResourceLocation.tryParse(snapshot.getString("result"));
        if (resultId != null && BuiltInRegistries.FLUID.containsKey(resultId))
        {
            final String resultName = BuiltInRegistries.FLUID.get(resultId).getFluidType().getDescription().getString();
            graphics.drawString(font, font.plainSubstrByWidth(resultName, 102), COMPOSITION_X + 3, 35, 0xffead7b6, false);
        }
        for (int index = scroll; index < Math.min(metals.size(), scroll + VISIBLE_ROWS); index++)
        {
            final String metal = metals.get(index);
            final var id = ResourceLocation.tryParse(metal);
            final String name = id == null ? metal : BuiltInRegistries.FLUID.get(id).getFluidType().getDescription().getString();
            final double volume = contents.getDouble(metal);
            final String detail = Component.translatable("tfc.tooltip.crucible_content_line", Tooltips.fluidUnits(volume),
                String.format(Locale.ROOT, "%.1f", amount > 0 ? 100 * volume / amount : 0)).getString();
            final int rowY = 45 + (index - scroll) * 17;
            graphics.drawString(font, font.plainSubstrByWidth(name, 102), COMPOSITION_X + 3, rowY, 0xffead7b6, false);
            graphics.drawString(font, font.plainSubstrByWidth(detail, 102), COMPOSITION_X + 3, rowY + 9, 0xffc7b69c, false);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if (isHovering(COMPOSITION_X, 22, imageWidth - COMPOSITION_X, 131, mouseX, mouseY))
        {
            scroll = Math.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, metals.size() - VISIBLE_ROWS));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(7, 25, 15, 56, mouseX, mouseY))
        {
            final var heat = TFCConfig.CLIENT.heatTooltipStyle.get().formatColored(menu.temperature());
            graphics.renderTooltip(font, heat != null ? heat : Component.translatable("message.vaporeora.large_crucible.cold"), mouseX, mouseY);
        }
    }
}
