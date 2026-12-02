package com.vaporeora.vaporeoramod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.food.tinning.TinningPotBlockEntity;
import net.dries007.tfc.client.RenderHelpers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Draws the molten tin surface inside the tinning pot, using the same TFC
 * fluid-face helper as the crucible. The surface is hidden while the metal is
 * solid (pot below tin's 232°C melting point).
 */
public class TinningPotRenderer implements BlockEntityRenderer<TinningPotBlockEntity>
{
    public TinningPotRenderer(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public void render(TinningPotBlockEntity pot, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int combinedLight, int combinedOverlay)
    {
        final FluidStack fluid = pot.getFluid();
        if (fluid.isEmpty() || pot.getTemperature() < Config.TINNING_POT_MELT_TEMPERATURE.get().floatValue())
        {
            return;
        }
        final float fill = (float) fluid.getAmount() / Math.max(1, pot.getCapacity());
        final float height = (1.75f + fill * 3.25f) / 16f;
        RenderHelpers.renderFluidFace(poseStack, fluid, buffer,
            4.5f / 16, 4.5f / 16, 11.5f / 16, 11.5f / 16, height,
            combinedOverlay, combinedLight);
    }
}
