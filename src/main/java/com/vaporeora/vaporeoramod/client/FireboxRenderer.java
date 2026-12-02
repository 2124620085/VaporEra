package com.vaporeora.vaporeoramod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.FireboxBlock;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.FireboxBlockEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws the animated burning window inside the firebox door. The static block
 * model deliberately omits the fire cubes, so the window can flicker and glow
 * at runtime while the door frame/grate stays part of the normal block model.
 */
public class FireboxRenderer implements BlockEntityRenderer<FireboxBlockEntity>
{
    private static final ResourceLocation FIRE_TEXTURE =
        ResourceLocation.fromNamespaceAndPath("vaporeora", "block/firebox_fire");
    private static final int FRAMES = 8;
    private static final int FRAME_TICKS = 2;

    public FireboxRenderer(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public void render(FireboxBlockEntity firebox, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay)
    {
        final BlockState state = firebox.getBlockState();
        if (!state.getValue(FireboxBlock.LIT))
        {
            return;
        }

        final Direction facing = state.getValue(FireboxBlock.FACING);
        final float yaw = switch (facing)
        {
            case SOUTH -> 180.0f;
            case EAST -> 90.0f;
            case WEST -> 270.0f;
            default -> 0.0f;
        };

        final long gameTime = firebox.getLevel() == null ? 0L : firebox.getLevel().getGameTime();
        final float scale = 0.95f + 0.05f * Mth.sin((gameTime + partialTick) * 0.35f);
        final float centerX = 0.5f;
        final float centerY = 0.59375f;
        final float halfWidth = 0.25f * scale;
        final float halfHeight = 0.09375f * scale;
        final float z = 1.0f;

        // The texture is an 16x128 strip of 8 frames. We cycle V manually so
        // the animation works without relying on a standalone .mcmeta texture.
        final int frame = (int) Math.floorMod(gameTime / FRAME_TICKS, FRAMES);
        final float v0 = frame / (float) FRAMES;
        final float v1 = (frame + 1) / (float) FRAMES;

        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.translate(-0.5, 0.0, -0.5);

        final VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(FIRE_TEXTURE));
        final PoseStack.Pose pose = poseStack.last();

        vertex(consumer, pose, centerX - halfWidth, centerY - halfHeight, z, 0.0f, v1);
        vertex(consumer, pose, centerX + halfWidth, centerY - halfHeight, z, 1.0f, v1);
        vertex(consumer, pose, centerX + halfWidth, centerY + halfHeight, z, 1.0f, v0);
        vertex(consumer, pose, centerX - halfWidth, centerY + halfHeight, z, 0.0f, v0);

        poseStack.popPose();
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose,
                               float x, float y, float z, float u, float v)
    {
        consumer.addVertex(pose, x, y, z)
            .setColor(255, 255, 255, 255)
            .setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(0.0f, 0.0f, -1.0f);
    }
}
