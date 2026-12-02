package com.vaporeora.vaporeoramod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.vaporeora.vaporeoramod.content.hammer.HammerAnvilBlockEntity;
import net.dries007.tfc.client.RenderHelpers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Renders the kiln briquette sitting flat on top of the hammer anvil.
 * The flat-item transform mirrors TFC's placed-item renderer.
 */
public class HammerAnvilRenderer implements BlockEntityRenderer<HammerAnvilBlockEntity>
{
    public HammerAnvilRenderer(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public void render(HammerAnvilBlockEntity blockEntity, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay)
    {
        final ItemStack stack = blockEntity.getStoredItem();
        if (stack.isEmpty() || blockEntity.getLevel() == null)
        {
            return;
        }

        final Minecraft mc = Minecraft.getInstance();
        final BakedModel model = mc.getItemRenderer().getModel(stack, blockEntity.getLevel(), null, 0);
        final boolean renderAsBlock = model.isGui3d();
        // The anvil is a full block, so the light at its own position is often dark.
        // Sample the light one block above, where the item actually sits.
        final int light = LevelRenderer.getLightColor(blockEntity.getLevel(), blockEntity.getBlockPos().above());

        poseStack.pushPose();

        if (renderAsBlock)
        {
            // Block-like item: sit it on the anvil top.
            poseStack.translate(0.5, 1.25, 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(45f));
        }
        else
        {
            // Flat item: translate to the center, scale down, then flip it flat.
            poseStack.translate(0.5, 1.03125, 0.5);
            poseStack.scale(0.5f, 0.5f, 0.5f);
            poseStack.mulPose(Axis.XP.rotationDegrees(90f));
            poseStack.mulPose(Axis.ZP.rotationDegrees(45f));
        }

        model.applyTransform(RenderHelpers.PLACED_ITEM_CONTEXT, poseStack, false);
        mc.getItemRenderer().render(
            stack,
            ItemDisplayContext.FIXED,
            false,
            poseStack,
            buffer,
            light,
            packedOverlay,
            model
        );

        poseStack.popPose();
    }
}
