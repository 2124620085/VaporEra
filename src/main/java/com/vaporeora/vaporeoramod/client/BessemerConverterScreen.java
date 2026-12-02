package com.vaporeora.vaporeoramod.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

import com.daqem.uilib.client.gui.AbstractContainerScreen;
import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.client.gui.CarbonRulerRenderer;
import com.vaporeora.vaporeoramod.client.gui.PhaseDiagram;
import com.vaporeora.vaporeoramod.client.gui.PhaseDiagramRenderer;
import com.vaporeora.vaporeoramod.client.gui.PhaseRegion;
import com.vaporeora.vaporeoramod.content.steelmaking.BessemerConverterBlockEntity;
import com.vaporeora.vaporeoramod.content.steelmaking.BessemerConverterMenu;
import com.vaporeora.vaporeoramod.content.steelmaking.BessemerConverterStatus;
import com.vaporeora.vaporeoramod.content.steelmaking.ConverterAlloyMode;
import com.vaporeora.vaporeoramod.content.steelmaking.ConverterAlloyStatus;
import com.vaporeora.vaporeoramod.content.steelmaking.ConverterLiningTier;
import com.vaporeora.vaporeoramod.content.steelmaking.DephosphorizerStatus;
import com.vaporeora.vaporeoramod.content.steelmaking.FragmentRegrowth;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * P3a + P3b Bessemer converter GUI:
 * - Left: live Fe-Fe3C phase diagram + carbon ruler + persistent server trail
 * - Right top: 5 slots (P, S, Si, Mn, Slag)
 * - Right middle: input/output tanks, C/T/Si/Mn/P/S/status, blow progress & buttons
 * - Bottom left: refractory lining slot + durability bar
 * - Bottom center: player inventory
 * - Bottom right: carburizer slot + "+C" recarburize button
 */
public class BessemerConverterScreen extends AbstractContainerScreen<BessemerConverterMenu>
{
    private static final int TRAIL_MAX_POINTS = 1200;
    private static final int COPPER = 0xFFB48157;
    private static final int BLUEPRINT_BLUE = 0xFF729FC7;
    private static final int MUTED_TEXT = 0xFFB8A98A;

    private static final int TANK_W = 10;
    private static final int TANK_H = 50;
    private static final int INPUT_TANK_X = 148;
    private static final int OUTPUT_TANK_X = 240;
    private static final int TANK_Y = 42;

    private static final int PROGRESS_X = 162;
    private static final int PROGRESS_Y = 101;
    private static final int PROGRESS_W = 70;
    private static final int PROGRESS_H = 4;

    private static final int BLOW_X = 149;
    private static final int TAP_X = 199;
    private static final int BUTTON_Y = 108;
    private static final int BUTTON_W = 48;
    private static final int BUTTON_H = 14;

    private static final int CARB_BTN_X = 221;
    private static final int CARB_BTN_Y = 172;
    private static final int CARB_BTN_W = 26;
    private static final int CARB_BTN_H = 14;

    private static final int ALLOY_MODE_BTN_X = 255;
    private static final int ALLOY_MODE_BTN_Y = 19;
    private static final int ALLOY_MODE_BTN_W = 58;
    private static final int ALLOY_MODE_BTN_H = 12;
    private static final int ALLOY_BTN_X = ALLOY_MODE_BTN_X;
    private static final int ALLOY_BTN_Y = 63;
    private static final int ALLOY_BTN_W = ALLOY_MODE_BTN_W;
    private static final int ALLOY_BTN_H = 14;
    private static final int ALLOY_BAR_X = ALLOY_MODE_BTN_X;
    private static final int ALLOY_BAR_W = ALLOY_MODE_BTN_W;
    private static final int ALLOY_BAR_H = 3;
    private static final int ALLOY_ROW_STEEL = 100;
    private static final int ALLOY_ROW_PRIMARY = 114;
    private static final int ALLOY_ROW_SECONDARY = 128;
    private static final int ALLOY_ROW_TERTIARY = 142;
    private static final int ALLOY_CARBON_Y = 164;
    private static final int ALLOY_TARGET_Y = 174;
    private static final int ALLOY_TARGET_VALUE_Y = 184;
    private static final int ALLOY_STATUS_Y = 200;

    private static final int LINING_BAR_X = 10;
    private static final int LINING_BAR_Y = 170;
    private static final int LINING_BAR_W = 26;
    private static final int LINING_BAR_H = 4;

    private static final int CHART_X = 6;
    private static final int CHART_Y = 16;
    private static final int CHART_W = 136;
    private static final int CHART_H = 114;

    private static final int MAIN_X = 30;
    private static final int MAIN_Y = 26;
    private static final int MAIN_W = 106;
    private static final int MAIN_H = 62;

    private static final int RULER_X = 30;
    private static final int RULER_Y = 100;
    private static final int RULER_W = 106;
    private static final int RULER_H = 18;

    private static final int DATA_X = 162;
    private static final int DATA_Y = 42;
    private static final int DATA_LINE = 10;

    private static final String[] TOP_SLOT_BADGES = {"P", "S", "Si", "Mn", "渣"};
    private static final String[] TOP_SLOT_TOOLTIPS = {
        "gui.vaporeora.bessemer_converter.slot.phosphorus",
        "gui.vaporeora.bessemer_converter.slot.sulfur",
        "gui.vaporeora.bessemer_converter.slot.silicon",
        "gui.vaporeora.bessemer_converter.slot.manganese",
        "gui.vaporeora.bessemer_converter.slot.slag"
    };

    private final PhaseDiagramRenderer mainDiagram = new PhaseDiagramRenderer(
        MAIN_W, MAIN_H, 5.0, 600, 1750, 1.0, 200);
    private final Deque<PhaseDiagramRenderer.Point> trail = new ArrayDeque<>();

    private long lastTrailTick = Long.MIN_VALUE;
    private int lastTrailVersion = -1;

    public BessemerConverterScreen(BessemerConverterMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title);
        this.imageWidth = 320;
        this.imageHeight = 220;
        this.titleLabelY = 4;
        this.inventoryLabelX = 47;
        this.inventoryLabelY = 134;
    }

    @Override
    public void startScreen()
    {
        // Background is built in init() so it follows leftPos/topPos.
    }

    @Override
    public void onTickScreen(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
    {
        if (this.minecraft == null || this.minecraft.level == null)
        {
            return;
        }

        final int trailVersion = this.menu.getTrailVersion();
        if (trailVersion != this.lastTrailVersion)
        {
            this.lastTrailVersion = trailVersion;
            this.trail.clear();
            final int[] data = this.menu.getTrailData();
            for (int i = 0; i + 1 < data.length; i += 2)
            {
                this.trail.addLast(new PhaseDiagramRenderer.Point(data[i] / 1000f, data[i + 1]));
            }
            while (this.trail.size() > TRAIL_MAX_POINTS)
            {
                this.trail.removeFirst();
            }
            this.lastTrailTick = this.minecraft.level.getGameTime();
        }

        if (!this.menu.hasComposition())
        {
            this.trail.clear();
            this.lastTrailTick = this.minecraft.level.getGameTime();
            return;
        }

        final float carbonNow = this.menu.getCarbonMilli() / 1000f;
        final int tempNow = this.menu.getTemperature();
        final PhaseDiagramRenderer.Point last = this.trail.peekLast();
        final boolean jumped = last != null && Math.abs(carbonNow - last.carbon()) >= 0.05f;

        final long gameTime = this.minecraft.level.getGameTime();
        if (!jumped && (gameTime == this.lastTrailTick || gameTime % 10 != 0))
        {
            return;
        }
        this.lastTrailTick = gameTime;
        if (last != null
            && Math.round(last.carbon() * 1000f) == this.menu.getCarbonMilli()
            && last.temperature() == tempNow)
        {
            return;
        }
        this.trail.addLast(new PhaseDiagramRenderer.Point(carbonNow, tempNow));
        while (this.trail.size() > TRAIL_MAX_POINTS)
        {
            this.trail.removeFirst();
        }
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
    {
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTick);

        final int x = this.leftPos;
        final int y = this.topPos;
        final int capacity = this.menu.getTankCapacity();
        drawChassis(guiGraphics, x, y);

        // Top 5 slot badges (item icon renders above them when occupied).
        for (int i = 0; i < BessemerConverterMenu.ADDITIVE_SLOT_X.length; i++)
        {
            drawSlotBadge(guiGraphics, x + BessemerConverterMenu.ADDITIVE_SLOT_X[i],
                y + BessemerConverterMenu.TOP_SLOT_Y, TOP_SLOT_BADGES[i], i);
        }
        drawSlotBadge(guiGraphics, x + BessemerConverterMenu.SLAG_SLOT_X,
            y + BessemerConverterMenu.TOP_SLOT_Y, TOP_SLOT_BADGES[4], BessemerConverterBlockEntity.SLOT_SLAG);
        drawSlotBadge(guiGraphics, x + BessemerConverterMenu.LINING_SLOT_X,
            y + BessemerConverterMenu.LINING_SLOT_Y, "衬", BessemerConverterBlockEntity.SLOT_LINING);
        drawSlotBadge(guiGraphics, x + BessemerConverterMenu.CARBURIZER_SLOT_X,
            y + BessemerConverterMenu.CARBURIZER_SLOT_Y, "碳", BessemerConverterBlockEntity.SLOT_CARBURIZER);
        final ConverterAlloyMode alloyMode = this.menu.getAlloyMode();
        drawSlotBadge(guiGraphics, x + BessemerConverterMenu.ALLOY_PRIMARY_SLOT_X,
            y + BessemerConverterMenu.ALLOY_PRIMARY_SLOT_Y, menu.isRegrowthSelected() ? "+" : menu.isMasterModeSelected() ? "1" : alloyMode.primaryBadge(),
            BessemerConverterBlockEntity.SLOT_ALLOY_PRIMARY);
        drawSlotBadge(guiGraphics, x + BessemerConverterMenu.ALLOY_SECONDARY_SLOT_X,
            y + BessemerConverterMenu.ALLOY_SECONDARY_SLOT_Y, menu.isRegrowthSelected() ? "" : menu.isMasterModeSelected() ? "2" : alloyMode.secondaryBadge(),
            BessemerConverterBlockEntity.SLOT_ALLOY_SECONDARY);
        if (!menu.isRegrowthSelected() && (alloyMode.hasTertiary() || menu.isMasterModeSelected()))
        {
            drawSlotBadge(guiGraphics, x + BessemerConverterMenu.ALLOY_TERTIARY_SLOT_X,
                y + BessemerConverterMenu.ALLOY_TERTIARY_SLOT_Y, menu.isMasterModeSelected() ? "3" : alloyMode.tertiaryBadge(),
                BessemerConverterBlockEntity.SLOT_ALLOY_TERTIARY);
        }

        // Input tank.
        guiGraphics.fill(x + INPUT_TANK_X, y + TANK_Y,
            x + INPUT_TANK_X + TANK_W, y + TANK_Y + TANK_H, 0xFF241F1B);
        final int input = this.menu.getInputAmount();
        final int inputHeight = capacity <= 0 ? 0 : Math.min(TANK_H, input * TANK_H / capacity);
        if (inputHeight > 0)
        {
            guiGraphics.fill(x + INPUT_TANK_X + 1, y + TANK_Y + TANK_H - inputHeight + 1,
                x + INPUT_TANK_X + TANK_W - 1, y + TANK_Y + TANK_H - 1, 0xFFC06030);
            guiGraphics.fill(x + INPUT_TANK_X + 1, y + TANK_Y + TANK_H - inputHeight + 1,
                x + INPUT_TANK_X + 3, y + TANK_Y + TANK_H - 1, 0xFFE89858);
        }

        // Output tank.
        guiGraphics.fill(x + OUTPUT_TANK_X, y + TANK_Y,
            x + OUTPUT_TANK_X + TANK_W, y + TANK_Y + TANK_H, 0xFF241F1B);
        final int output = this.menu.getOutputAmount();
        final int outputHeight = capacity <= 0 ? 0 : Math.min(TANK_H, output * TANK_H / capacity);
        if (outputHeight > 0)
        {
            guiGraphics.fill(x + OUTPUT_TANK_X + 1, y + TANK_Y + TANK_H - outputHeight + 1,
                x + OUTPUT_TANK_X + TANK_W - 1, y + TANK_Y + TANK_H - 1, outputColor(this.menu.getOutputFluidId()));
            guiGraphics.fill(x + OUTPUT_TANK_X + 1, y + TANK_Y + TANK_H - outputHeight + 1,
                x + OUTPUT_TANK_X + 3, y + TANK_Y + TANK_H - 1, 0x80FFFFFF);
        }

        // Blow / alloy progress.
        guiGraphics.fill(x + PROGRESS_X, y + PROGRESS_Y,
            x + PROGRESS_X + PROGRESS_W, y + PROGRESS_Y + PROGRESS_H, 0xFF241F1B);
        final int progress = Math.min(PROGRESS_W, this.menu.getBlowProgress() * PROGRESS_W / 1000);
        if (progress > 0)
        {
            final boolean alloyProgress = this.menu.isAlloying();
            guiGraphics.fill(x + PROGRESS_X + 1, y + PROGRESS_Y + 1,
                x + PROGRESS_X + 1 + progress, y + PROGRESS_Y + PROGRESS_H - 1,
                alloyProgress ? 0xFF4A6A90 : 0xFFB86A2A);
            guiGraphics.fill(x + PROGRESS_X + 1, y + PROGRESS_Y + 1,
                x + PROGRESS_X + 1 + progress, y + PROGRESS_Y + 2,
                alloyProgress ? 0xFF90B8E0 : 0xFFE8A050);
        }

        // Controls.
        final boolean blowing = this.menu.isBlowing();
        final boolean ready = this.menu.getStatus() == BessemerConverterStatus.READY;
        final boolean alloyed = this.menu.getStatus() == BessemerConverterStatus.ALLOYED;
        drawButton(guiGraphics, x + BLOW_X, y + BUTTON_Y, BUTTON_W, BUTTON_H,
            Component.translatable(blowing
                ? "gui.vaporeora.bessemer_converter.stop"
                : "gui.vaporeora.bessemer_converter.blow"),
            blowing || ready);
        drawButton(guiGraphics, x + TAP_X, y + BUTTON_Y, BUTTON_W, BUTTON_H,
            Component.translatable("gui.vaporeora.bessemer_converter.tap"),
            (ready || alloyed) && !blowing);

        // Lining durability bar.
        final int liningMax = this.menu.getLiningMaxUses();
        final int liningRem = this.menu.getLiningRemainingUses();
        guiGraphics.fill(x + LINING_BAR_X, y + LINING_BAR_Y,
            x + LINING_BAR_X + LINING_BAR_W, y + LINING_BAR_Y + LINING_BAR_H, 0xFF241F1B);
        if (liningMax > 0 && liningRem > 0)
        {
            final int fillW = Math.max(1, Math.min(LINING_BAR_W - 2,
                liningRem * (LINING_BAR_W - 2) / liningMax));
            final ConverterLiningTier lining = ConverterLiningTier.byId(this.menu.getLiningTierId());
            final int barColor = lining.isBasic() ? 0xFF70C878 : 0xFFD0A050;
            guiGraphics.fill(x + LINING_BAR_X + 1, y + LINING_BAR_Y + 1,
                x + LINING_BAR_X + 1 + fillW, y + LINING_BAR_Y + LINING_BAR_H - 1, barColor);
        }

        // Carburize button. Before alloying it can only fill up to the steel
        // band maximum, so the player cannot push carbon past the alloy gate.
        // After alloying the dilution is already applied, so it is the correct
        // way to reach the 0.80-1.20% high-carbon band.
        final int carbonCapMilli = menu.isRegrowthSelected() ? Math.round(FragmentRegrowth.MAX_CARBON * 1000f) : this.menu.isAlloyed()
            ? (int) Math.round(Config.BESSEMER_CONVERTER_ALLOY_CARBON_MAX.get() * 1000.0)
            : (int) Math.round(Config.BESSEMER_CONVERTER_STEEL_BAND_MAX.get() * 1000.0);
        final boolean canCarburize = this.menu.isFormed()
            && !blowing
            && !this.menu.isAlloying()
            && this.menu.getStatus() != BessemerConverterStatus.TAPPING
            && this.menu.getStatus() != BessemerConverterStatus.ALLOYING
            && this.menu.hasComposition()
            && this.menu.getTemperature() >= Config.BESSEMER_CONVERTER_SOLIDIFICATION_TEMPERATURE.get()
            && this.menu.getCarbonMilli() < carbonCapMilli
            && this.menu.getSlot(BessemerConverterBlockEntity.SLOT_CARBURIZER).hasItem();
        drawButton(guiGraphics, x + CARB_BTN_X, y + CARB_BTN_Y, CARB_BTN_W, CARB_BTN_H,
            Component.translatable("gui.vaporeora.bessemer_converter.recarburize"),
            canCarburize);

        drawAlloyPanel(guiGraphics, x, y);

        // Live Fe-C diagram.
        final int carbonMilli = this.menu.getCarbonMilli();
        final float carbon = carbonMilli / 1000f;
        final int temperature = this.menu.getTemperature();
        final boolean hasComposition = this.menu.hasComposition();
        final double solidification = Config.BESSEMER_CONVERTER_SOLIDIFICATION_TEMPERATURE.get();
        final double wroughtMin = Config.BESSEMER_CONVERTER_WROUGHT_BAND_MIN.get();
        final double wroughtMax = Config.BESSEMER_CONVERTER_WROUGHT_BAND_MAX.get();
        final double steelMin = Config.BESSEMER_CONVERTER_STEEL_BAND_MIN.get();
        final double steelMax = Config.BESSEMER_CONVERTER_STEEL_BAND_MAX.get();

        this.mainDiagram.render(guiGraphics, this.font, x + MAIN_X, y + MAIN_Y,
            carbon, temperature, hasComposition, this.trail, solidification,
            wroughtMin, wroughtMax, steelMin, steelMax, menu.isRegrowthSelected());
        CarbonRulerRenderer.render(guiGraphics, this.font, x + RULER_X, y + RULER_Y,
            RULER_W, RULER_H, carbonMilli / 1000.0, hasComposition,
            wroughtMin, wroughtMax, steelMin, steelMax);

        final Component phaseTitle = Component.translatable("gui.vaporeora.bessemer_converter.phase.title");
        guiGraphics.drawString(this.font, phaseTitle, x + 8, y + 17, 0xFFE8D8A8, false);
        if (hasComposition)
        {
            final PhaseRegion region = PhaseDiagram.regionAt(carbon, temperature);
            Component regionName = Component.translatable(region.nameKey());
            if (8 + this.font.width(phaseTitle) + 5 + this.font.width(regionName) > CHART_W - 4)
            {
                regionName = Component.translatable(region.shortKey());
            }
            guiGraphics.drawString(this.font, regionName,
                x + 8 + this.font.width(phaseTitle) + 5, y + 17, 0xFFC8B890, false);
        }
        guiGraphics.drawString(this.font, "C%", x + 8, y + 89, 0xFFB8A98A, false);
        guiGraphics.drawString(this.font,
            Component.translatable("gui.vaporeora.bessemer_converter.phase.ruler"),
            x + 6, y + 101, 0xFFB8A98A, false);
        guiGraphics.drawString(this.font, "C%", x + 8, y + 119, 0xFFB8A98A, false);
    }

    private void drawAlloyPanel(GuiGraphics guiGraphics, int x, int y)
    {
        final ConverterAlloyMode mode = this.menu.getAlloyMode();
        final boolean alloying = this.menu.isAlloying();
        final boolean alloyed = this.menu.isAlloyed();
        final boolean advanced = mode.isAdvanced();

        // Mode cycle button (the old panel title position).
        drawButton(guiGraphics, x + ALLOY_MODE_BTN_X, y + ALLOY_MODE_BTN_Y,
            ALLOY_MODE_BTN_W, ALLOY_MODE_BTN_H,
            Component.translatable(menu.isRegrowthSelected() ? "gui.vaporeora.regrowth.mode"
                : menu.isMasterModeSelected() ? "gui.vaporeora.master_alloy.mode" : mode.translationKey()), this.menu.canCycleAlloyMode());

        if (menu.isRegrowthSelected())
        {
            boolean ready = menu.getRegrowthStatus() == FragmentRegrowth.Status.READY;
            drawButton(guiGraphics, x + ALLOY_BTN_X, y + ALLOY_BTN_Y, ALLOY_BTN_W, ALLOY_BTN_H,
                Component.translatable("gui.vaporeora.regrowth.button"), ready);
            var lines = regrowthLines();
            for (int index = 0; index < lines.size(); index++)
            {
                drawFitted(guiGraphics, lines.get(index), x + ALLOY_BAR_X, y + 90 + index * 15,
                    ALLOY_BAR_W, index == 0 ? (ready ? 0xFFA4E0A0 : 0xFFD9A469) : 0xFFE0D5C6, false);
            }
            return;
        }

        final Component button = Component.translatable(alloying
            ? "gui.vaporeora.bessemer_converter.alloy.button.busy"
            : alloyed
                ? "gui.vaporeora.bessemer_converter.alloy.button.done"
                : "gui.vaporeora.bessemer_converter.alloy.button");
        drawButton(guiGraphics, x + ALLOY_BTN_X, y + ALLOY_BTN_Y,
            ALLOY_BTN_W, ALLOY_BTN_H, button, this.menu.canStartAlloying());

        if (menu.isMasterModeSelected())
        {
            var lines = masterRecipeLines();
            for (int index = 0; index < lines.size(); index++)
            {
                var line = lines.get(index);
                int color = index == lines.size() - 1
                    ? (menu.canStartAlloying() ? 0xFFA4E0A0 : 0xFFD9A469) : 0xFFE0D5C6;
                drawFitted(guiGraphics, line, x + ALLOY_BAR_X, y + ALLOY_ROW_STEEL + index * 14, ALLOY_BAR_W, color, false);
            }
            return;
        }
        final int steel = this.menu.getSteelPercent();
        final int primary = this.menu.getPrimaryPercent();
        final int secondary = this.menu.getSecondaryPercent();
        final int tertiary = this.menu.getTertiaryPercent();

        final int steelMin;
        final int steelMax;
        final int primaryMin;
        final int primaryMax;
        final int secondaryMin;
        final int secondaryMax;
        final int tertiaryMin;
        final int tertiaryMax;
        if (advanced)
        {
            steelMin = pct(Config.BESSEMER_CONVERTER_ALLOY_ADVANCED_STEEL_MIN.get());
            steelMax = pct(Config.BESSEMER_CONVERTER_ALLOY_ADVANCED_STEEL_MAX.get());
            primaryMin = pct(Config.BESSEMER_CONVERTER_ALLOY_ADVANCED_PRIMARY_MIN.get());
            primaryMax = pct(Config.BESSEMER_CONVERTER_ALLOY_ADVANCED_PRIMARY_MAX.get());
            secondaryMin = pct(Config.BESSEMER_CONVERTER_ALLOY_ADVANCED_SECONDARY_MIN.get());
            secondaryMax = pct(Config.BESSEMER_CONVERTER_ALLOY_ADVANCED_SECONDARY_MAX.get());
            tertiaryMin = pct(Config.BESSEMER_CONVERTER_ALLOY_ADVANCED_TERTIARY_MIN.get());
            tertiaryMax = pct(Config.BESSEMER_CONVERTER_ALLOY_ADVANCED_TERTIARY_MAX.get());
        }
        else
        {
            final double nickelMin = Config.BESSEMER_CONVERTER_ALLOY_NICKEL_MIN.get();
            final double nickelMax = Config.BESSEMER_CONVERTER_ALLOY_NICKEL_MAX.get();
            final double bronzeMin = Config.BESSEMER_CONVERTER_ALLOY_BRONZE_MIN.get();
            final double bronzeMax = Config.BESSEMER_CONVERTER_ALLOY_BRONZE_MAX.get();
            steelMin = 100 - pct(nickelMax) - pct(bronzeMax);
            steelMax = 100 - pct(nickelMin) - pct(bronzeMin);
            primaryMin = pct(nickelMin);
            primaryMax = pct(nickelMax);
            secondaryMin = pct(bronzeMin);
            secondaryMax = pct(bronzeMax);
            tertiaryMin = 0;
            tertiaryMax = 0;
        }
        final boolean steelOk = steel >= steelMin && steel <= steelMax;
        final boolean primaryOk = primary >= primaryMin && primary <= primaryMax;
        final boolean secondaryOk = secondary >= secondaryMin && secondary <= secondaryMax;
        final boolean tertiaryOk = !advanced || (tertiary >= tertiaryMin && tertiary <= tertiaryMax);
        final boolean ratioOk = steelOk && primaryOk && secondaryOk && tertiaryOk;

        drawAlloyRatio(guiGraphics, x, y + ALLOY_ROW_STEEL,
            "gui.vaporeora.bessemer_converter.alloy.steel", steel, steelOk);
        drawAlloyRatio(guiGraphics, x, y + ALLOY_ROW_PRIMARY,
            mode.ratioLabelKey("primary"), primary, primaryOk);
        drawAlloyRatio(guiGraphics, x, y + ALLOY_ROW_SECONDARY,
            mode.ratioLabelKey("secondary"), secondary, secondaryOk);
        if (advanced)
        {
            drawAlloyRatio(guiGraphics, x, y + ALLOY_ROW_TERTIARY,
                mode.ratioLabelKey("tertiary"), tertiary, tertiaryOk);
        }

        final int projected = this.menu.getProjectedCarbonMilli();
        final int carbonMin = (int) Math.round(Config.BESSEMER_CONVERTER_ALLOY_CARBON_MIN.get() * 1000.0);
        final int carbonMax = (int) Math.round(Config.BESSEMER_CONVERTER_ALLOY_CARBON_MAX.get() * 1000.0);
        final boolean band = projected >= carbonMin && projected <= carbonMax;
        final int currentCarbon = this.menu.getCarbonMilli();
        final int steelBandMin = (int) Math.round(
            Config.BESSEMER_CONVERTER_STEEL_BAND_MIN.get() * 1000.0);
        final int steelBandMax = (int) Math.round(
            Config.BESSEMER_CONVERTER_STEEL_BAND_MAX.get() * 1000.0);
        final boolean steelBand = currentCarbon >= steelBandMin && currentCarbon <= steelBandMax;

        guiGraphics.drawString(this.font,
            Component.translatable("gui.vaporeora.bessemer_converter.alloy.carbon", percent(projected)),
            x + 254, y + ALLOY_CARBON_Y, 0xFFE8C080, false);
        guiGraphics.drawString(this.font,
            Component.translatable("gui.vaporeora.bessemer_converter.alloy.target"),
            x + 254, y + ALLOY_TARGET_Y, 0xFFB8A98A, false);
        // The band text can be wider than the 44 px alloy column if a pack
        // changes the config, so draw it slightly scaled down.
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x + 254, y + ALLOY_TARGET_VALUE_Y, 0);
        guiGraphics.pose().scale(0.75f, 0.75f, 1f);
        guiGraphics.drawString(this.font,
            String.format(Locale.ROOT, "%.2f-%.2f",
                Config.BESSEMER_CONVERTER_ALLOY_CARBON_MIN.get(),
                Config.BESSEMER_CONVERTER_ALLOY_CARBON_MAX.get()),
            0, 0, 0xFFB8A98A, false);
        guiGraphics.pose().popPose();

        // The projected carbon is below the high-carbon band by design until
        // the alloy stir dilutes the bath. Point at the correct next step so
        // players do not try to chase 0.80% before alloying.
        if (!alloying && !alloyed && this.menu.hasComposition() && projected < carbonMin)
        {
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(x + 254, y + ALLOY_TARGET_VALUE_Y + 7, 0);
            guiGraphics.pose().scale(0.75f, 0.75f, 1f);
            guiGraphics.drawString(this.font,
                Component.translatable("gui.vaporeora.bessemer_converter.alloy.hint.recarb_after"),
                0, 0, 0xFFFFC060, false);
            guiGraphics.pose().popPose();
        }

        final Component status;
        final int color;
        if (alloying)
        {
            status = Component.translatable("gui.vaporeora.bessemer_converter.alloy.state.stirring");
            color = 0xFF80B0E0;
        }
        else if (!this.menu.hasComposition())
        {
            status = Component.translatable("gui.vaporeora.bessemer_converter.alloy.state.no_batch");
            color = 0xFF8A8078;
        }
        else if (alloyed)
        {
            status = Component.translatable(band
                ? "gui.vaporeora.bessemer_converter.alloy.state.tap"
                : projected < carbonMin
                    ? "gui.vaporeora.bessemer_converter.alloy.state.add_carbon"
                    : "gui.vaporeora.bessemer_converter.alloy.state.too_high");
            color = band ? 0xFF90D080 : 0xFFFFC060;
        }
        else if (!steelBand)
        {
            // The alloy button only unlocks once the bath is in the green
            // steel band; point at that before complaining about the alloy
            // ratio.
            status = Component.translatable(currentCarbon > steelBandMax
                ? "gui.vaporeora.bessemer_converter.alloy.state.too_high"
                : "gui.vaporeora.bessemer_converter.alloy.state.add_carbon");
            color = 0xFFFFC060;
        }
        else if (!ratioOk)
        {
            status = Component.translatable("gui.vaporeora.bessemer_converter.alloy.state.ratio");
            color = 0xFFD08050;
        }
        else if (this.menu.canStartAlloying())
        {
            status = Component.translatable("gui.vaporeora.bessemer_converter.alloy.state.ready");
            color = 0xFF90D080;
        }
        else
        {
            // Steel band and ratio are fine, but air / temperature / output /
            // capacity still blocks the stir; the button tooltip has the exact
            // reason.
            status = Component.translatable("gui.vaporeora.bessemer_converter.alloy.state.blocked");
            color = 0xFFFFC060;
        }
        drawFitted(guiGraphics, status, x + ALLOY_BAR_X, y + ALLOY_STATUS_Y, ALLOY_BAR_W, color, false);
    }

    private static int pct(double fraction)
    {
        return (int) Math.round(fraction * 100.0);
    }

    private void drawAlloyRatio(GuiGraphics guiGraphics, int x, int y,
                                String labelKey, int percent, boolean ok)
    {
        drawFitted(guiGraphics, Component.translatable(labelKey, percent),
            x + ALLOY_BAR_X, y, ALLOY_BAR_W, ok ? 0xFF90D080 : 0xFFD08050, false);
        final int barY = y + 8;
        guiGraphics.fill(x + ALLOY_BAR_X, y + barY,
            x + ALLOY_BAR_X + ALLOY_BAR_W, y + barY + ALLOY_BAR_H, 0xFF241F1B);
        final int fill = Math.max(0, Math.min(ALLOY_BAR_W, percent * ALLOY_BAR_W / 100));
        if (fill > 0)
        {
            guiGraphics.fill(x + ALLOY_BAR_X, y + barY,
                x + ALLOY_BAR_X + fill, y + barY + ALLOY_BAR_H,
                ok ? 0xFF70C878 : 0xFFD08050);
        }
    }

    private void drawChassis(GuiGraphics graphics, int x, int y)
    {
        graphics.fill(x + 2, y + 3, x + imageWidth + 2, y + imageHeight + 3, 0x80000000);
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF111418);
        graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF303337);
        graphics.fill(x + 5, y + 13, x + imageWidth - 5, y + 14, COPPER);
        drawPanel(graphics, x + 4, y + 15, 139, 115, 0xFF1C2227);
        drawPanel(graphics, x + 145, y + 15, 106, 115, 0xFF242629);
        drawPanel(graphics, x + 252, y + 15, 64, 201,
            menu.isRegrowthSelected() ? 0xFF20352E : menu.isMasterModeSelected() ? 0xFF202D39 : 0xFF262626);
        drawPanel(graphics, x + 5, y + 132, 36, 84, 0xFF262626);
        drawPanel(graphics, x + 43, y + 132, 166, 86, 0xFF242629);
        drawPanel(graphics, x + 211, y + 132, 40, 84, 0xFF262626);
        graphics.fill(x + 9, y + 178, x + 37, y + 179, 0xFF54504B);

        for (var slot : menu.slots)
        {
            int index = slot.index;
            int accent = index == BessemerConverterBlockEntity.SLOT_BLUEPRINT ? BLUEPRINT_BLUE
                : index < BessemerConverterMenu.MACHINE_SLOTS ? COPPER : 0xFF52575B;
            if (index == BessemerConverterBlockEntity.SLOT_ALLOY_TERTIARY
                && (menu.isRegrowthSelected() || !menu.getAlloyMode().hasTertiary() && !menu.isMasterModeSelected())) accent = 0xFF404448;
            int slotX = x + slot.x;
            int slotY = y + slot.y;
            drawPanel(graphics, slotX - 1, slotY - 1, 18, 18, 0xFF171B1F);
            graphics.fill(slotX, slotY + 16, slotX + 16, slotY + 17, accent);
        }
    }

    private static void drawPanel(GuiGraphics graphics, int x, int y, int width, int height, int color)
    {
        graphics.fill(x, y, x + width, y + height, 0xFF494D50);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, color);
    }

    private void drawFitted(GuiGraphics graphics, Component label, int x, int y, int width, int color, boolean centered)
    {
        int textWidth = font.width(label);
        float scale = Math.min(1f, width / (float) Math.max(1, textWidth));
        graphics.pose().pushPose();
        graphics.pose().translate(centered ? x + (width - textWidth * scale) / 2 : x, y + (1 - scale) * 4, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, label, 0, 0, color, false);
        graphics.pose().popPose();
    }

    private void drawSlotBadge(GuiGraphics guiGraphics, int slotX, int slotY, String label, int slotIndex)
    {
        if (this.menu.getSlot(slotIndex).hasItem())
        {
            return;
        }
        final int w = this.font.width(label);
        guiGraphics.drawString(this.font, label,
            slotX + (16 - w) / 2, slotY + 4, 0x80A89A82, false);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY)
    {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFE8D8A8, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFFB8A98A, false);

        drawFitted(guiGraphics, Component.translatable("gui.vaporeora.bessemer_converter.lining.title"),
            8, 136, 30, MUTED_TEXT, true);
        drawFitted(guiGraphics, Component.translatable("gui.vaporeora.master_alloy.blueprint_short"),
            8, 182, 30, BLUEPRINT_BLUE, true);

        // Bottom-right carburizer labels.
        final Component carbLabel = Component.translatable("gui.vaporeora.bessemer_converter.carburizer.title");
        drawFitted(guiGraphics, carbLabel, 216, 136, 36, MUTED_TEXT, true);

        final boolean hasComposition = this.menu.hasComposition();
        final String carbon = percent(this.menu.getCarbonMilli());
        final String phosphorus = percent(this.menu.getPhosphorusMilli());
        final String sulfur = percent(this.menu.getSulfurMilli());
        final int tx = DATA_X;

        drawFitted(guiGraphics,
            hasComposition
                ? Component.translatable("gui.vaporeora.bessemer_converter.carbon_only", carbon)
                : Component.translatable("gui.vaporeora.bessemer_converter.carbon_no_batch"),
            tx, DATA_Y, OUTPUT_TANK_X - DATA_X - 3, 0xFFE8A050, false);
        drawFitted(guiGraphics,
            Component.translatable("gui.vaporeora.bessemer_converter.temperature_air",
                this.menu.getTemperature(), airComponent(this.menu)),
            tx, DATA_Y + DATA_LINE, OUTPUT_TANK_X - DATA_X - 3, 0xFFFFD080, false);
        drawFitted(guiGraphics,
            hasComposition
                ? Component.translatable("gui.vaporeora.bessemer_converter.silicon_manganese_line",
                    format1(this.menu.getSiliconMilli() / 1000.0),
                    format1(this.menu.getManganeseMilli() / 1000.0))
                : Component.translatable("gui.vaporeora.bessemer_converter.silicon_manganese_no_batch"),
            tx, DATA_Y + DATA_LINE * 2, OUTPUT_TANK_X - DATA_X - 3, 0xFFB8D890, false);

        final DephosphorizerStatus dephosStatus = this.menu.getDephosphorizerStatus();
        final boolean showDephosReason = dephosStatus != DephosphorizerStatus.NONE
            && dephosStatus != DephosphorizerStatus.ACTIVE;
        drawFitted(guiGraphics,
            !hasComposition
                ? Component.translatable("gui.vaporeora.bessemer_converter.phosphorus_no_batch")
                : !showDephosReason
                    ? Component.translatable("gui.vaporeora.bessemer_converter.phosphorus_only", phosphorus)
                    : Component.translatable("gui.vaporeora.bessemer_converter.phosphorus_status",
                        phosphorus, Component.translatable(dephosStatus.translationKey())),
            tx, DATA_Y + DATA_LINE * 3, OUTPUT_TANK_X - DATA_X - 3, 0xFFC8A0D8, false);
        drawFitted(guiGraphics,
            hasComposition
                ? Component.translatable("gui.vaporeora.bessemer_converter.sulfur", sulfur)
                : Component.translatable("gui.vaporeora.bessemer_converter.sulfur_no_batch"),
            tx, DATA_Y + DATA_LINE * 4, OUTPUT_TANK_X - DATA_X - 3, 0xFFC8A0D8, false);

        final BessemerConverterStatus status = this.menu.getStatus();
        drawFitted(guiGraphics, Component.translatable(status.translationKey()),
            tx, DATA_Y + DATA_LINE * 5, OUTPUT_TANK_X - DATA_X - 3, statusColor(status), false);
    }

    @Override
    public void renderTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
    {
        final int lx = mouseX - this.leftPos;
        final int ly = mouseY - this.topPos;
        if (menu.isRegrowthSelected() && lx >= ALLOY_BAR_X - 1 && lx <= ALLOY_BAR_X + ALLOY_BAR_W
            && ly >= BessemerConverterMenu.ALLOY_PRIMARY_SLOT_Y - 1 && ly < 166)
        {
            for (int slot = BessemerConverterBlockEntity.SLOT_ALLOY_PRIMARY; slot <= BessemerConverterBlockEntity.SLOT_ALLOY_TERTIARY; slot++)
            {
                var alloySlot = menu.getSlot(slot);
                if (inSlot(lx, ly, alloySlot.x, alloySlot.y) && alloySlot.hasItem()) return;
                if (inSlot(lx, ly, alloySlot.x, alloySlot.y))
                {
                    guiGraphics.renderComponentTooltip(font, List.of(Component.translatable("gui.vaporeora.regrowth.slot." +
                        (slot - BessemerConverterBlockEntity.SLOT_ALLOY_PRIMARY))), mouseX, mouseY);
                    return;
                }
            }
            guiGraphics.renderComponentTooltip(font, regrowthLines(), mouseX, mouseY);
            return;
        }
        if (inSlot(lx, ly, BessemerConverterMenu.MASTER_SLOT_X, BessemerConverterMenu.BLUEPRINT_SLOT_Y)) {
            var lines = new java.util.ArrayList<Component>();
            lines.add(Component.translatable("gui.vaporeora.master_alloy.slot"));
            if (menu.masterIronMb() > 0) {
                lines.add(Component.translatable("gui.vaporeora.master_alloy.iron", menu.masterIronMb()));
                for (int index = 0; index < 3; index++) {
                    var ingredient = menu.masterIngredient(index);
                    lines.add(Component.literal((index + 1) + ". " + ingredient.getCount() + " × ").append(ingredient.getHoverName()));
                }
            }
            guiGraphics.renderComponentTooltip(font, lines, mouseX, mouseY);
            return;
        }
        if (menu.isMasterModeSelected() && lx >= ALLOY_BAR_X && lx < ALLOY_BAR_X + ALLOY_BAR_W
            && ly >= ALLOY_ROW_STEEL && ly < ALLOY_ROW_STEEL + 84) {
            guiGraphics.renderComponentTooltip(font, masterRecipeLines(), mouseX, mouseY);
            return;
        }

        // Empty top 5 slots.
        for (int i = 0; i < BessemerConverterMenu.ADDITIVE_SLOT_X.length; i++)
        {
            if (inSlot(lx, ly, BessemerConverterMenu.ADDITIVE_SLOT_X[i], BessemerConverterMenu.TOP_SLOT_Y)
                && !this.menu.getSlot(i).hasItem())
            {
                guiGraphics.renderComponentTooltip(this.font,
                    List.of(Component.translatable(TOP_SLOT_TOOLTIPS[i])), mouseX, mouseY);
                return;
            }
        }
        if (inSlot(lx, ly, BessemerConverterMenu.SLAG_SLOT_X, BessemerConverterMenu.TOP_SLOT_Y)
            && !this.menu.getSlot(BessemerConverterBlockEntity.SLOT_SLAG).hasItem())
        {
            guiGraphics.renderComponentTooltip(this.font,
                List.of(Component.translatable(TOP_SLOT_TOOLTIPS[4])), mouseX, mouseY);
            return;
        }
        if (inSlot(lx, ly, BessemerConverterMenu.LINING_SLOT_X, BessemerConverterMenu.LINING_SLOT_Y)
            && !this.menu.getSlot(BessemerConverterBlockEntity.SLOT_LINING).hasItem())
        {
            guiGraphics.renderComponentTooltip(this.font, liningTooltipLines(), mouseX, mouseY);
            return;
        }
        if (inSlot(lx, ly, BessemerConverterMenu.CARBURIZER_SLOT_X, BessemerConverterMenu.CARBURIZER_SLOT_Y)
            && !this.menu.getSlot(BessemerConverterBlockEntity.SLOT_CARBURIZER).hasItem())
        {
            guiGraphics.renderComponentTooltip(this.font,
                List.of(Component.translatable("gui.vaporeora.bessemer_converter.slot.carburizer")),
                mouseX, mouseY);
            return;
        }
        final ConverterAlloyMode alloyMode = this.menu.getAlloyMode();
        if (inSlot(lx, ly, BessemerConverterMenu.ALLOY_PRIMARY_SLOT_X,
            BessemerConverterMenu.ALLOY_PRIMARY_SLOT_Y)
            && !this.menu.getSlot(BessemerConverterBlockEntity.SLOT_ALLOY_PRIMARY).hasItem())
        {
            guiGraphics.renderComponentTooltip(this.font,
                List.of(menu.isMasterModeSelected() ? masterIngredientLine(0) : Component.translatable(alloyMode.slotKey("primary"))), mouseX, mouseY);
            return;
        }
        if (inSlot(lx, ly, BessemerConverterMenu.ALLOY_SECONDARY_SLOT_X,
            BessemerConverterMenu.ALLOY_SECONDARY_SLOT_Y)
            && !this.menu.getSlot(BessemerConverterBlockEntity.SLOT_ALLOY_SECONDARY).hasItem())
        {
            guiGraphics.renderComponentTooltip(this.font,
                List.of(menu.isMasterModeSelected() ? masterIngredientLine(1) : Component.translatable(alloyMode.slotKey("secondary"))), mouseX, mouseY);
            return;
        }
        if (inSlot(lx, ly, BessemerConverterMenu.ALLOY_TERTIARY_SLOT_X,
            BessemerConverterMenu.ALLOY_TERTIARY_SLOT_Y)
            && !this.menu.getSlot(BessemerConverterBlockEntity.SLOT_ALLOY_TERTIARY).hasItem())
        {
            guiGraphics.renderComponentTooltip(this.font, List.of(menu.isMasterModeSelected() ? masterIngredientLine(2) : Component.translatable(
                    alloyMode.hasTertiary()
                        ? alloyMode.slotKey("tertiary")
                        : "gui.vaporeora.bessemer_converter.alloy.slot.tertiary.unused")),
                mouseX, mouseY);
            return;
        }

        if (lx >= ALLOY_MODE_BTN_X && lx < ALLOY_MODE_BTN_X + ALLOY_MODE_BTN_W
            && ly >= ALLOY_MODE_BTN_Y && ly < ALLOY_MODE_BTN_Y + ALLOY_MODE_BTN_H)
        {
            guiGraphics.renderComponentTooltip(this.font, List.of(
                Component.translatable("gui.vaporeora.bessemer_converter.alloy.mode.tooltip"),
                Component.translatable("gui.vaporeora.bessemer_converter.alloy.mode.tooltip.locked")),
                mouseX, mouseY);
            return;
        }

        if (lx >= ALLOY_BTN_X && lx < ALLOY_BTN_X + ALLOY_BTN_W
            && ly >= ALLOY_BTN_Y && ly < ALLOY_BTN_Y + ALLOY_BTN_H)
        {
            final List<Component> lines = new ArrayList<>();
            final ConverterAlloyStatus alloyStatus = this.menu.getAlloyStatus();
            if (menu.isMasterModeSelected())
            {
                guiGraphics.renderComponentTooltip(font, masterRecipeLines(), mouseX, mouseY);
                return;
            }
            lines.add(Component.translatable("gui.vaporeora.bessemer_converter.alloy.tooltip.title"));
            lines.add(Component.translatable(alloyMode.tooltipRatioKey()));
            lines.add(Component.translatable("gui.vaporeora.bessemer_converter.alloy.tooltip.steel_band",
                format(Config.BESSEMER_CONVERTER_STEEL_BAND_MIN.get()),
                format(Config.BESSEMER_CONVERTER_STEEL_BAND_MAX.get())));
            lines.add(Component.translatable("gui.vaporeora.bessemer_converter.alloy.tooltip.time"));
            lines.add(Component.translatable(alloyMode.tooltipOutputKey()));
            if (alloyStatus != ConverterAlloyStatus.READY && alloyStatus != ConverterAlloyStatus.ALREADY_ALLOYED)
            {
                lines.add(alloyReasonLine(alloyStatus));
            }
            guiGraphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }

        if (lx >= 252 && lx <= 296 && ly >= ALLOY_CARBON_Y - 2 && ly <= ALLOY_CARBON_Y + 10)
        {
            guiGraphics.renderComponentTooltip(this.font, List.of(
                Component.translatable("gui.vaporeora.bessemer_converter.alloy.carbon.tooltip")),
                mouseX, mouseY);
            return;
        }

        if (lx >= 252 && lx <= 296 && ly >= 16 && ly <= 217
            && !inSlot(lx, ly, BessemerConverterMenu.ALLOY_PRIMARY_SLOT_X,
                BessemerConverterMenu.ALLOY_PRIMARY_SLOT_Y)
            && !inSlot(lx, ly, BessemerConverterMenu.ALLOY_SECONDARY_SLOT_X,
                BessemerConverterMenu.ALLOY_SECONDARY_SLOT_Y)
            && !inSlot(lx, ly, BessemerConverterMenu.ALLOY_TERTIARY_SLOT_X,
                BessemerConverterMenu.ALLOY_TERTIARY_SLOT_Y))
        {
            guiGraphics.renderComponentTooltip(this.font, List.of(
                Component.translatable(alloyMode.tooltipRatioKey()),
                Component.translatable(alloyMode.tooltipOutputKey())),
                mouseX, mouseY);
            return;
        }

        if (lx >= 6 && lx <= 41 && ly >= 167 && ly <= 217)
        {
            guiGraphics.renderComponentTooltip(this.font, liningTooltipLines(), mouseX, mouseY);
            return;
        }

        if (lx >= CARB_BTN_X && lx < CARB_BTN_X + CARB_BTN_W
            && ly >= CARB_BTN_Y && ly < CARB_BTN_Y + CARB_BTN_H)
        {
            guiGraphics.renderComponentTooltip(this.font, List.of(
                Component.translatable("gui.vaporeora.bessemer_converter.recarburize_tooltip")),
                mouseX, mouseY);
            return;
        }

        if (lx >= INPUT_TANK_X - 1 && lx <= INPUT_TANK_X + TANK_W + 1
            && ly >= TANK_Y - 1 && ly <= TANK_Y + TANK_H + 1)
        {
            guiGraphics.renderComponentTooltip(this.font, List.of(
                Component.translatable("gui.vaporeora.bessemer_converter.input_tooltip",
                    this.menu.getInputAmount(), this.menu.getTankCapacity())),
                mouseX, mouseY);
            return;
        }

        if (lx >= OUTPUT_TANK_X - 1 && lx <= OUTPUT_TANK_X + TANK_W + 1
            && ly >= TANK_Y - 1 && ly <= TANK_Y + TANK_H + 1)
        {
            final List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.vaporeora.bessemer_converter.output_tooltip",
                this.menu.getOutputAmount(), this.menu.getTankCapacity()));
            if (this.menu.getOutputAmount() > 0)
            {
                lines.add(Component.translatable(outputKey(this.menu.getOutputFluidId())));
            }
            guiGraphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }

        if (lx >= CHART_X && lx <= CHART_X + CHART_W
            && ly >= CHART_Y && ly <= CHART_Y + CHART_H)
        {
            final List<Component> lines = ly >= RULER_Y - 1 ? carbonRulerTooltipLines() : phaseTooltipLines();
            guiGraphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }

        if (lx >= DATA_X - 2 && lx <= DATA_X + 76 && ly >= DATA_Y - 2 && ly <= DATA_Y + DATA_LINE * 5 + 10)
        {
            final String phosphorus = percent(this.menu.getPhosphorusMilli());
            final String sulfur = percent(this.menu.getSulfurMilli());
            final int dephosphorizer = this.menu.getDephosphorizerPercent();
            final DephosphorizerStatus dephosStatus = this.menu.getDephosphorizerStatus();

            final List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.vaporeora.bessemer_converter.carbon_tooltip"));
            lines.add(Component.translatable("gui.vaporeora.bessemer_converter.yield_tooltip"));
            lines.add(Component.translatable("gui.vaporeora.bessemer_converter.phosphorus_tooltip",
                phosphorus, sulfur));
            if (this.menu.hasComposition())
            {
                lines.add(Component.translatable("gui.vaporeora.bessemer_converter.silicon_manganese",
                    percent(this.menu.getSiliconMilli()), percent(this.menu.getManganeseMilli())));
            }
            lines.add(Component.translatable("gui.vaporeora.bessemer_converter.port_tooltip"));
            lines.add(Component.translatable("gui.vaporeora.bessemer_converter.air_tooltip",
                airComponent(this.menu, true)));
            lines.add(Component.translatable("gui.vaporeora.bessemer_converter.temperature_tooltip",
                Math.round(Config.BESSEMER_CONVERTER_SOLIDIFICATION_TEMPERATURE.get())));
            if (dephosStatus == DephosphorizerStatus.ACTIVE)
            {
                lines.add(Component.translatable("gui.vaporeora.bessemer_converter.dephosphorizer_active_tooltip",
                    dephosphorizer));
            }
            else if (dephosStatus != DephosphorizerStatus.NONE)
            {
                lines.add(Component.translatable("gui.vaporeora.bessemer_converter.dephosphorizer_tooltip",
                    dephosphorizer, Component.translatable(dephosStatus.translationKey())));
            }
            guiGraphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }

        super.renderTooltips(guiGraphics, mouseX, mouseY, partialTick);
    }

    private List<Component> liningTooltipLines()
    {
        final ConverterLiningTier lining = ConverterLiningTier.byId(this.menu.getLiningTierId());
        final List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.vaporeora.bessemer_converter.slot.lining"));
        if (lining != ConverterLiningTier.NONE)
        {
            lines.add(Component.translatable("gui.vaporeora.bessemer_converter.lining.status",
                Component.translatable("gui.vaporeora.bessemer_converter.lining." + lining.translationSuffix()),
                this.menu.getLiningRemainingUses(), this.menu.getLiningMaxUses()));
        }
        return lines;
    }

    private static boolean inSlot(int lx, int ly, int slotX, int slotY)
    {
        return lx >= slotX - 1 && lx < slotX + 17 && ly >= slotY - 1 && ly < slotY + 17;
    }

    private List<Component> phaseTooltipLines()
    {
        final List<Component> lines = new ArrayList<>();

        if (!this.menu.hasComposition())
        {
            lines.add(Component.translatable("gui.vaporeora.bessemer_converter.phase.no_batch"));
            lines.add(Component.translatable("gui.vaporeora.bessemer_converter.phase.tooltip.legend"));
            return lines;
        }

        final double carbon = this.menu.getCarbonMilli() / 1000.0;
        final int temperature = this.menu.getTemperature();
        final PhaseRegion region = PhaseDiagram.regionAt(carbon, temperature);

        lines.add(Component.translatable("gui.vaporeora.bessemer_converter.phase.tooltip.current",
            Component.translatable(region.nameKey()), percent(this.menu.getCarbonMilli()), temperature));
        lines.add(Component.translatable("gui.vaporeora.bessemer_converter.phase.tooltip.liquidus",
            Math.round(PhaseDiagram.liquidusTemperature(carbon))));
        lines.add(Component.translatable("gui.vaporeora.bessemer_converter.phase.tooltip.solidus",
            Math.round(PhaseDiagram.solidusTemperature(carbon))));
        lines.add(Component.translatable("gui.vaporeora.bessemer_converter.phase.tooltip.solidification",
            Math.round(temperature - Config.BESSEMER_CONVERTER_SOLIDIFICATION_TEMPERATURE.get())));
        lines.add(Component.translatable("gui.vaporeora.bessemer_converter.phase.tooltip.legend"));
        return lines;
    }

    private List<Component> carbonRulerTooltipLines()
    {
        final Component current = this.menu.hasComposition()
            ? Component.translatable("gui.vaporeora.bessemer_converter.phase.ruler.current",
                String.format(Locale.ROOT, "%.3f", this.menu.getCarbonMilli() / 1000.0))
            : Component.translatable("gui.vaporeora.bessemer_converter.phase.no_batch");

        return List.of(current, Component.translatable("gui.vaporeora.bessemer_converter.phase.tooltip.bands",
            format(Config.BESSEMER_CONVERTER_WROUGHT_BAND_MIN.get()),
            format(Config.BESSEMER_CONVERTER_WROUGHT_BAND_MAX.get()),
            format(Config.BESSEMER_CONVERTER_STEEL_BAND_MIN.get()),
            format(Config.BESSEMER_CONVERTER_STEEL_BAND_MAX.get())));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button)
    {
        if (button == 0)
        {
            if (inRect(mouseX, mouseY, BLOW_X, BUTTON_Y, BUTTON_W, BUTTON_H))
            {
                sendButton(this.menu.isBlowing() ? 1 : 0);
                return true;
            }
            if (inRect(mouseX, mouseY, TAP_X, BUTTON_Y, BUTTON_W, BUTTON_H))
            {
                sendButton(2);
                return true;
            }
            if (inRect(mouseX, mouseY, CARB_BTN_X, CARB_BTN_Y, CARB_BTN_W, CARB_BTN_H))
            {
                sendButton(3);
                return true;
            }
            if (inRect(mouseX, mouseY, ALLOY_MODE_BTN_X, ALLOY_MODE_BTN_Y,
                ALLOY_MODE_BTN_W, ALLOY_MODE_BTN_H))
            {
                sendButton(5);
                return true;
            }
            if (inRect(mouseX, mouseY, ALLOY_BTN_X, ALLOY_BTN_Y, ALLOY_BTN_W, ALLOY_BTN_H))
            {
                sendButton(4);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void sendButton(int id)
    {
        if (this.minecraft != null && this.minecraft.gameMode != null)
        {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }
    }

    private boolean inRect(double mouseX, double mouseY, int rx, int ry, int rw, int rh)
    {
        return mouseX >= this.leftPos + rx
            && mouseX < this.leftPos + rx + rw
            && mouseY >= this.topPos + ry
            && mouseY < this.topPos + ry + rh;
    }

    private void drawButton(GuiGraphics guiGraphics, int x, int y, int width, int height,
                            Component label, boolean enabled)
    {
        final int base = enabled ? 0xFF3A332C : 0xFF2A2622;
        final int edge = enabled ? 0xFFC08040 : 0xFF5A5048;
        guiGraphics.fill(x, y, x + width, y + height, base);
        guiGraphics.fill(x, y, x + width, y + 1, edge);
        guiGraphics.fill(x, y, x + 1, y + height, edge);
        guiGraphics.fill(x + width - 1, y, x + width, y + height, 0xFF5A4020);
        guiGraphics.fill(x, y + height - 1, x + width, y + height, 0xFF5A4020);
        drawFitted(guiGraphics, label, x + 2, y + (height - 8) / 2, width - 4,
            enabled ? 0xFFE8D8A8 : 0xFF8A8078, true);
    }

    private static int outputColor(int id)
    {
        return switch (id)
        {
            case 1 -> 0xFFD8D8D8;
            case 2 -> 0xFFA8B8C8;
            case 3 -> 0xFFC06030;
            case 4 -> 0xFF9AA0B0;
            case 5 -> 0xFF606878;
            case 6 -> 0xFF7A9AC8;
            case 7 -> 0xFFB06060;
            case 8 -> 0xFF4A6A9A;
            case 9 -> 0xFF9A4A4A;
            case 10 -> 0xFF9B70C4;
            default -> 0xFF6A6258;
        };
    }

    private static String outputKey(int id)
    {
        return switch (id)
        {
            case 1 -> "gui.vaporeora.bessemer_converter.output.wrought";
            case 2 -> "gui.vaporeora.bessemer_converter.output.steel";
            case 3 -> "gui.vaporeora.bessemer_converter.output.cast";
            case 4 -> "gui.vaporeora.bessemer_converter.output.weak_steel";
            case 5 -> "gui.vaporeora.bessemer_converter.output.high_carbon_black_steel";
            case 6 -> "gui.vaporeora.bessemer_converter.output.weak_blue_steel";
            case 7 -> "gui.vaporeora.bessemer_converter.output.weak_red_steel";
            case 8 -> "gui.vaporeora.bessemer_converter.output.high_carbon_blue_steel";
            case 9 -> "gui.vaporeora.bessemer_converter.output.high_carbon_red_steel";
            case 10 -> "fluid.vaporeora.wootz_master_alloy";
            default -> "gui.vaporeora.bessemer_converter.output.none";
        };
    }

    private static String percent(int milli)
    {
        return format(Math.max(0, milli) / 1000.0);
    }

    private static String format(double value)
    {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String format1(double value)
    {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private Component masterIngredientLine(int index)
    {
        var ingredient = menu.masterIngredient(index);
        return Component.literal(ingredient.getCount() + " × ").append(ingredient.getHoverName());
    }

    private List<Component> masterRecipeLines()
    {
        var status = menu.getAlloyStatus();
        String min = format(Config.BESSEMER_CONVERTER_PIG_IRON_CARBON_MIN.get());
        String max = format(Config.BESSEMER_CONVERTER_PIG_IRON_CARBON_MAX.get());
        return List.of(Component.translatable("gui.vaporeora.master_alloy.iron", menu.masterIronMb()),
            masterIngredientLine(0), masterIngredientLine(1), masterIngredientLine(2),
            Component.translatable("gui.vaporeora.master_alloy.carbon", min, max),
            Component.translatable(status.translationKey(), status == ConverterAlloyStatus.CARBON_TOO_LOW ? min : max));
    }

    private List<Component> regrowthLines()
    {
        double carbon = Math.max(FragmentRegrowth.MIN_CARBON,
            Math.min(FragmentRegrowth.MAX_CARBON, menu.getCarbonMilli() / 1000.0));
        return List.of(Component.translatable("gui.vaporeora.regrowth.status." + menu.getRegrowthStatus().name().toLowerCase(Locale.ROOT)),
            Component.translatable("gui.vaporeora.regrowth.carbon"),
            Component.translatable("gui.vaporeora.regrowth.temperature", (int) Math.ceil(FragmentRegrowth.minimumTemperature(carbon)),
                (int) Math.floor(FragmentRegrowth.maximumTemperature(carbon))),
            Component.translatable("gui.vaporeora.regrowth.batch", menu.getRegrowthBatches(), menu.getRegrowthBatches() * FragmentRegrowth.OUTPUT_PER_BATCH));
    }

    private static Component alloyReasonLine(ConverterAlloyStatus status)
    {
        return switch (status)
        {
            case CARBON_TOO_HIGH -> Component.translatable(status.translationKey(),
                format(Config.BESSEMER_CONVERTER_STEEL_BAND_MAX.get()));
            case CARBON_TOO_LOW -> Component.translatable(status.translationKey(),
                format(Config.BESSEMER_CONVERTER_STEEL_BAND_MIN.get()));
            default -> Component.translatable(status.translationKey());
        };
    }

    private static Component airComponent(BessemerConverterMenu menu)
    {
        return airComponent(menu, false);
    }

    private static Component airComponent(BessemerConverterMenu menu, boolean exact)
    {
        return switch (menu.getAirSource())
        {
            case 1 -> Component.translatable("gui.vaporeora.bessemer_converter.air.hot_blast");
            case 2 -> exact
                ? Component.translatable("gui.vaporeora.bessemer_converter.air.bellows_exact",
                    menu.getAirTicks())
                : Component.translatable("gui.vaporeora.bessemer_converter.air.bellows");
            default -> Component.translatable("gui.vaporeora.bessemer_converter.air.none");
        };
    }

    private static int statusColor(BessemerConverterStatus status)
    {
        return switch (status)
        {
            case READY, BLOWING -> 0xFF90D080;
            case IDLE, OUTPUT_FULL -> 0xFFB8A98A;
            case TAPPING -> 0xFFFFC060;
            case ALLOYING -> 0xFF80B0E0;
            case ALLOYED -> 0xFF90C8E8;
            case FROZEN -> 0xFFD05050;
            default -> 0xFFD08050;
        };
    }
}
