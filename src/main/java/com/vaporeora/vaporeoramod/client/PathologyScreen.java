package com.vaporeora.vaporeoramod.client;

import com.vaporeora.vaporeoramod.content.breath.BreathEnvironment;
import com.vaporeora.vaporeoramod.recipe.RoastingHazard;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Read-only pathology page: acute toxins, chronic conditions and whether a
 * treatment dose is available today. Data comes from the server snapshot; this
 * screen never mutates player state.
 */
public class PathologyScreen extends Screen
{
    private static final int WIDTH = 300;
    private static final int HEIGHT = 200;

    private int left;
    private int top;

    public PathologyScreen()
    {
        super(Component.translatable("screen.vaporeora.pathology"));
    }

    @Override
    protected void init()
    {
        super.init();
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        addRenderableWidget(Button.builder(
            Component.translatable("screen.vaporeora.pathology.close"),
            button -> onClose()
        ).bounds(left + WIDTH / 2 - 40, top + HEIGHT - 28, 80, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);

        graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + HEIGHT + 1, 0xFF3A2A1C);
        graphics.fill(left, top, left + WIDTH, top + HEIGHT, 0xE01E1812);
        graphics.fill(left, top, left + WIDTH, top + 1, 0xFFB9864A);
        graphics.fill(left, top + HEIGHT - 1, left + WIDTH, top + HEIGHT, 0xFFB9864A);
        graphics.fill(left, top, left + 1, top + HEIGHT, 0xFFB9864A);
        graphics.fill(left + WIDTH - 1, top, left + WIDTH, top + HEIGHT, 0xFFB9864A);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        // Screen#render calls renderBackground (our panel) first, then widgets.
        // Text is drawn after so the panel and text stay crisp instead of
        // being blurred by a second background pass.
        super.render(graphics, mouseX, mouseY, partialTick);

        graphics.drawString(font, title, left + 8, top + 8, 0xFFE8D8A8, false);

        final BreathEnvironment environment = ClientBreathStatus.environment();
        if (ClientBreathStatus.maxOxygen() <= 0)
        {
            graphics.drawString(font, Component.translatable("screen.vaporeora.pathology.breath.unavailable"),
                left + 8, top + 20, 0xFF9A9488, false);
        }
        else
        {
            final int breathPercent = Math.round(ClientBreathStatus.percent() * 100.0F);
            final MutableComponent breath = Component.translatable("screen.vaporeora.pathology.breath",
                ClientBreathStatus.freshAir()
                    ? Component.translatable("screen.vaporeora.pathology.breath.fresh")
                    : environment.displayName(),
                breathPercent);
            if (ClientBreathStatus.hasRespirator())
            {
                final int respiratorPercent = Math.round(
                    100.0F * ClientBreathStatus.respiratorAir() / ClientBreathStatus.respiratorMax());
                breath.append(Component.translatable("screen.vaporeora.pathology.breath.respirator",
                    respiratorPercent));
            }
            graphics.drawString(font, breath, left + 8, top + 20,
                ClientBreathStatus.freshAir() ? 0xFF66CCFF : 0xFF000000 | environment.color(), false);
        }

        int y = top + 40;
        graphics.drawString(font, Component.translatable("screen.vaporeora.pathology.acute"), left + 8, y, 0xFFD08050, false);
        y += 14;

        boolean anyAcute = false;
        for (RoastingHazard hazard : RoastingHazard.values())
        {
            if (hazard == RoastingHazard.NONE)
            {
                continue;
            }
            final int acute = ClientToxinStatus.acute(hazard);
            final boolean active = ClientToxinStatus.active(hazard);
            if (!active && acute <= 0)
            {
                continue;
            }
            anyAcute = true;
            final MutableComponent line = Component.translatable("toxin.vaporeora." + hazard.getSerializedName()).copy();
            line.append(Component.literal("  "));
            line.append(Component.translatable(active
                ? "screen.vaporeora.pathology.state.active"
                : "screen.vaporeora.pathology.state.inhaling"));
            if (acute > 0)
            {
                line.append(Component.literal("  "));
                line.append(Component.translatable("screen.vaporeora.pathology.dose", acute));
            }
            graphics.drawString(font, line, left + 12, y, 0xFFD0C8B8, false);
            y += 11;
        }
        if (!anyAcute)
        {
            graphics.drawString(font, Component.translatable("screen.vaporeora.pathology.no_acute"),
                left + 12, y, 0xFF9A9488, false);
            y += 11;
        }

        y += 6;
        graphics.drawString(font, Component.translatable("screen.vaporeora.pathology.chronic"), left + 8, y, 0xFFD08050, false);
        y += 14;

        boolean anyChronic = false;
        for (RoastingHazard hazard : RoastingHazard.values())
        {
            if (!hazard.causesChronic())
            {
                continue;
            }
            final int points = ClientToxinStatus.chronic(hazard);
            if (points <= 0)
            {
                continue;
            }
            anyChronic = true;
            final int stage = ClientToxinStatus.stage(hazard);
            final MutableComponent line = Component.translatable(
                "condition.vaporeora.chronic." + hazard.getSerializedName()).copy();
            line.append(Component.literal("  "));
            if (stage > 0)
            {
                line.append(Component.translatable("screen.vaporeora.pathology.stage", roman(stage)));
            }
            else
            {
                line.append(Component.translatable("screen.vaporeora.pathology.latent"));
            }
            line.append(Component.literal("  "));
            line.append(Component.translatable("screen.vaporeora.pathology.points", points));
            graphics.drawString(font, line, left + 12, y, 0xFFD0C8B8, false);
            y += 11;

            final Component status;
            if (ClientToxinStatus.courseReady(hazard))
            {
                status = Component.translatable("screen.vaporeora.pathology.course.ready");
            }
            else if (ClientToxinStatus.coursePaused(hazard))
            {
                status = Component.translatable("screen.vaporeora.pathology.course.paused");
            }
            else
            {
                status = Component.translatable("screen.vaporeora.pathology.course.today");
            }
            graphics.drawString(font, status, left + 20, y, 0xFFB8A98A, false);
            y += 12;
        }
        if (!anyChronic)
        {
            graphics.drawString(font, Component.translatable("screen.vaporeora.pathology.no_chronic"),
                left + 12, y, 0xFF9A9488, false);
        }

        graphics.drawString(font, Component.translatable("screen.vaporeora.pathology.hint"),
            left + 8, top + HEIGHT - 42, 0xFFE08060, false);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers)
    {
        if (minecraft != null && minecraft.options.keyInventory.matches(keyCode, scanCode))
        {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private static String roman(int stage)
    {
        return switch (stage)
        {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> "0";
        };
    }
}
