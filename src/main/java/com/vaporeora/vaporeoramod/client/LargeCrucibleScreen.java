package com.vaporeora.vaporeoramod.client;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import com.daqem.uilib.client.gui.AbstractContainerScreen;
import com.vaporeora.vaporeoramod.content.crucible.LargeCrucibleMenu;
import net.dries007.tfc.util.data.FluidHeat;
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
    private static final int VISIBLE_ROWS = 2;
    private static final int COMPOSITION_X = 199;
    private CompoundTag lastSnapshot;
    private List<String> metals = List.of();
    private int scroll;

    public LargeCrucibleScreen(LargeCrucibleMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title);
        imageWidth = 310;
        imageHeight = 184;
    }

    static void drawHeadings(GuiGraphics graphics, net.minecraft.client.gui.Font font, Component title, Component inventory, int temperature)
    {
        graphics.drawString(font, title, 28, 8, 0xffead7b6, false);
        graphics.drawString(font, inventory, 28, 94, 0xffc7b69c, false);
        graphics.drawString(font, Component.translatable("gui.vaporeora.large_crucible.lining"), 220, 164, 0xffead7b6, false);
        graphics.drawString(font, Component.translatable("gui.vaporeora.large_crucible.composition"), COMPOSITION_X, 8, 0xffead7b6, false);
        graphics.drawCenteredString(font, temperature + "\u00b0C", 248, 45, 0xffffe1ab);
    }

    @Override public void startScreen() {}

    @Override public void onTickScreen(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {}

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        graphics.fill(0, 0, width, height, 0x99000000);
        CompoundTag snapshot = menu.composition();
        var id = ResourceLocation.tryParse(snapshot.getString("result"));
        var heat = id != null && BuiltInRegistries.FLUID.containsKey(id) ? FluidHeat.get(BuiltInRegistries.FLUID.get(id)) : null;
        CruciblePanel.draw(graphics, leftPos, topPos, menu.temperature(), snapshot.getInt("amount"),
            heat != null && menu.temperature() >= heat.meltTemperature());
    }
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY)
    {
        drawHeadings(graphics, font, title, playerInventoryTitle, menu.temperature());

        final CompoundTag snapshot = menu.composition();
        final CompoundTag contents = snapshot.getCompound("content");
        if (snapshot != lastSnapshot)
        {
            lastSnapshot = snapshot;
            metals = contents.getAllKeys().stream().sorted(Comparator.<String>comparingDouble(contents::getDouble)
                .reversed().thenComparing(Comparator.naturalOrder())).toList();
            scroll = Math.clamp(scroll, 0, Math.max(0, metals.size() - VISIBLE_ROWS));
        }

        final int amount = snapshot.getInt("amount");

        graphics.drawCenteredString(font, amount + " mB", 248, 91, 0xffe3b582);
        final var resultId = ResourceLocation.tryParse(snapshot.getString("result"));
        if (resultId != null && BuiltInRegistries.FLUID.containsKey(resultId))
        {
            final String resultName = BuiltInRegistries.FLUID.get(resultId).getFluidType().getDescription().getString();
            graphics.drawCenteredString(font, font.plainSubstrByWidth(resultName, 98), 248, 101, 0xffead7b6);
        }
        if (metals.size() > VISIBLE_ROWS)
        {
            int thumb = 111 + 30 * scroll / (metals.size() - VISIBLE_ROWS);
            graphics.fill(297, 111, 299, 151, 0xff384143);
            graphics.fill(297, thumb, 299, thumb + 10, 0xffe89054);
        }
        for (int index = scroll; index < Math.min(metals.size(), scroll + VISIBLE_ROWS); index++)
        {
            final String metal = metals.get(index);
            final var id = ResourceLocation.tryParse(metal);
            final String name = id == null ? metal : BuiltInRegistries.FLUID.get(id).getFluidType().getDescription().getString();
            final double volume = contents.getDouble(metal);
            final String detail = Component.translatable("tfc.tooltip.crucible_content_line", Tooltips.fluidUnits(volume),
                String.format(Locale.ROOT, "%.1f", amount > 0 ? 100 * volume / amount : 0)).getString();
            final int rowY = 111 + (index - scroll) * 21;
            int length = amount > 0 ? Math.clamp(Math.round(96 * volume / amount), 0, 96) : 0;
            graphics.fill(199, rowY + 18, 295, rowY + 20, 0xff384143);
            graphics.fill(199, rowY + 18, 199 + length, rowY + 20, index % 2 == 0 ? 0xffe89054 : 0xffacd3d7);
            graphics.drawString(font, font.plainSubstrByWidth(name, 96), COMPOSITION_X, rowY, 0xffead7b6, false);
            graphics.drawString(font, font.plainSubstrByWidth(detail, 96), COMPOSITION_X, rowY + 9, 0xffc7b69c, false);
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
