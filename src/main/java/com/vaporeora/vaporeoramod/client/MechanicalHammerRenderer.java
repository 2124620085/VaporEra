package com.vaporeora.vaporeoramod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vaporeora.vaporeoramod.content.hammer.MechanicalHammerBlockEntity;
import net.dries007.tfc.client.render.blockentity.TripHammerBlockEntityRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/**
 * Reuses TFC's trip hammer renderer for the moving hammer and rod. The machine
 * block itself uses TFC's static trip hammer model.
 */
public class MechanicalHammerRenderer implements BlockEntityRenderer<MechanicalHammerBlockEntity>
{
    private final TripHammerBlockEntityRenderer delegate = new TripHammerBlockEntityRenderer();

    public MechanicalHammerRenderer(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public void render(MechanicalHammerBlockEntity hammer, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int combinedLight, int combinedOverlay)
    {
        delegate.render(hammer, partialTick, poseStack, buffer, combinedLight, combinedOverlay);
    }
}
