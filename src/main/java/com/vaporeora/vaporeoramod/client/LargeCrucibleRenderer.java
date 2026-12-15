package com.vaporeora.vaporeoramod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.vaporeora.vaporeoramod.content.crucible.LargeCrucibleBlock;
import com.vaporeora.vaporeoramod.content.crucible.LargeCrucibleBlockEntity;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.util.Mth;
import net.dries007.tfc.client.RenderHelpers;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

@EventBusSubscriber(modid = vaporeora.MODID, value = Dist.CLIENT)
public final class LargeCrucibleRenderer implements BlockEntityRenderer<LargeCrucibleBlockEntity>
{
    private static final ModelResourceLocation ASSEMBLED = new ModelResourceLocation(
        ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/large_crucible_assembled"), "standalone");
    private static final ModelResourceLocation[] MOVING = new ModelResourceLocation[LargeCrucibleMotion.TRACKS.length];
    public LargeCrucibleRenderer(BlockEntityRendererProvider.Context context) {}

    @SubscribeEvent
    public static void registerModel(ModelEvent.RegisterAdditional event)
    {
        event.register(ASSEMBLED);
        for (int i = 0; i < MOVING.length; i++)
        {
            MOVING[i] = new ModelResourceLocation(ResourceLocation.fromNamespaceAndPath(
                vaporeora.MODID, "block/large_crucible_moving_" + i), "standalone");
            event.register(MOVING[i]);
        }
    }

    @Override
    public void render(LargeCrucibleBlockEntity crucible, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay)
    {
        final var state = crucible.getBlockState();
        if (!state.getValue(LargeCrucibleBlock.FORMED)) return;
        final var models = Minecraft.getInstance().getModelManager();
        final var model = models.getModel(ASSEMBLED);
        if (model == models.getMissingModel()) return;

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180f - state.getValue(LargeCrucibleBlock.FACING).toYRot()));
        pose.translate(0, 0, 1);
        pose.scale(3, 3, 3);
        final var consumer = buffers.getBuffer(RenderType.solid());
        renderModel(model, pose, consumer, light, overlay);
        final float cover = crucible.getLidProgress(partialTick);
        for (int i = 0; i < MOVING.length; i++)
        {
            final float[] track = LargeCrucibleMotion.TRACKS[i];
            final int last = (track.length - 2) / 3 - 1;
            final float frame = cover * last;
            final int start = Math.min((int) frame, last - 1);
            final float fraction = frame - start;
            final int k = 2 + start * 3;
            pose.pushPose();
            pose.translate(0, unit(Mth.lerp(fraction, track[k], track[k+3])),
                unit(Mth.lerp(fraction, track[k+1], track[k+4])));
            pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(fraction, track[k+2], track[k+5])));
            pose.translate(0, unit(-track[0]), unit(-track[1]));
            renderModel(models.getModel(MOVING[i]), pose, consumer, light, overlay);
            pose.popPose();
        }
        renderFluid(crucible, partialTick, pose, buffers);
        pose.popPose();
    }

    private static void renderModel(BakedModel model, PoseStack pose, VertexConsumer consumer, int light, int overlay)
    {
        for (var quad : model.getQuads(null, null, RandomSource.create(0L), ModelData.EMPTY, null))
        {
            final float shade = switch (quad.getDirection())
            {
                case UP -> 1.0f;
                case DOWN -> 0.55f;
                case NORTH, SOUTH -> 0.82f;
                case EAST, WEST -> 0.68f;
            };
            consumer.putBulkData(pose.last(), quad, shade, shade, shade, 1f, light, overlay);
        }
    }

    private static float unit(float value)
    {
        return value / 48f;
    }

    private static void renderFluid(LargeCrucibleBlockEntity crucible, float partialTick, PoseStack pose, MultiBufferSource buffers)
    {
        final FluidStack contents = crucible.getVisualFluid();
        if (!contents.isEmpty())
        {
            final float fill = Mth.clamp(contents.getAmount() / (float) LargeCrucibleBlockEntity.VISUAL_CAPACITY, 0, 1);
            fluidSurface(contents, pose, buffers, -13f, -13f, 26, 26, 37f + fill * 2.7f);
        }
        final FluidStack outflow = crucible.getVisualOutflow();
        if (outflow.isEmpty() || crucible.getLevel() == null) return;

        final var extensions = IClientFluidTypeExtensions.of(outflow.getFluid());
        final var flowing = extensions.getFlowingTexture(outflow);
        final var texture = flowing != null ? flowing : extensions.getStillTexture(outflow);
        if (texture == null) return;
        final TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
        final var vertices = buffers.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        final int color = extensions.getTintColor(outflow) | 0xff000000;
        final float time = ((crucible.getLevel().getGameTime() % 240) + partialTick) / 12f;
        final float radius = 0.83f + 0.09f * Mth.sin(time * Mth.TWO_PI);
        final float lipHeight = 24.95f;
        final float lipDepth = -32.8f;
        final float bend = 1.3f;
        final float bendY = lipHeight - bend;
        final float bendZ = lipDepth + bend;
        flowSection(pose.last(), vertices, sprite, color, time, radius, 0, 27.25f, -23.5f, lipHeight, bendZ);
        FlowRing previous = new FlowRing(lipHeight, bendZ, 1, 0);
        for (int step = 1; step <= 6; step++)
        {
            final float angle = step * Mth.HALF_PI / 6;
            final FlowRing next = step == 6 ? new FlowRing(bendY, lipDepth, 0, -1)
                : new FlowRing(bendY + bend * Mth.cos(angle), bendZ - bend * Mth.sin(angle), Mth.cos(angle), -Mth.sin(angle));
            flowStrip(pose.last(), vertices, sprite, color, time, radius, 5 + step, previous, next);
            previous = next;
        }
        flowSection(pose.last(), vertices, sprite, color, time, radius, 12, bendY, lipDepth, 8f, lipDepth);
    }

    private static void fluidSurface(FluidStack fluid, PoseStack pose, MultiBufferSource buffers,
        float x, float z, float width, float depth, float height)
    {
        pose.pushPose();
        pose.translate(unit(x), unit(height), unit(z));
        RenderHelpers.renderFluidFace(pose, fluid, buffers, 0, 0, unit(width), unit(depth), 0,
            OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static void flowSection(PoseStack.Pose pose, VertexConsumer vertices, TextureAtlasSprite sprite,
        int color, float time, float radius, int offset, float startY, float startZ, float endY, float endZ)
    {
        final float length = Mth.sqrt(Mth.square(endY - startY) + Mth.square(endZ - startZ));
        final float normalY = -(endZ - startZ) / length;
        final float normalZ = (endY - startY) / length;
        for (int slice = 0; slice < 6; slice++)
        {
            final float first = slice / 6f;
            final float next = (slice + 1) / 6f;
            flowStrip(pose, vertices, sprite, color, time, radius, offset + slice,
                new FlowRing(Mth.lerp(first, startY, endY), Mth.lerp(first, startZ, endZ), normalY, normalZ),
                new FlowRing(Mth.lerp(next, startY, endY), Mth.lerp(next, startZ, endZ), normalY, normalZ));
        }
    }

    private record FlowRing(float height, float depth, float normalY, float normalZ) {}

    private static void flowStrip(PoseStack.Pose pose, VertexConsumer vertices, TextureAtlasSprite sprite,
        int color, float time, float radius, int offset, FlowRing first, FlowRing next)
    {
        final float textureV = 0.75f - Mth.frac(time - offset / 6f) * 0.75f;
        for (int face = 0; face < 6; face++)
        {
            final float angle = face * Mth.TWO_PI / 6;
            final float nextAngle = (face + 1) * Mth.TWO_PI / 6;
            flowVertex(pose, vertices, sprite, color, radius, angle, first.normalY(), first.normalZ(), first.height(), first.depth(), face / 6f, textureV);
            flowVertex(pose, vertices, sprite, color, radius, nextAngle, first.normalY(), first.normalZ(), first.height(), first.depth(), (face + 1) / 6f, textureV);
            flowVertex(pose, vertices, sprite, color, radius, nextAngle, next.normalY(), next.normalZ(), next.height(), next.depth(), (face + 1) / 6f, textureV + 0.2f);
            flowVertex(pose, vertices, sprite, color, radius, angle, next.normalY(), next.normalZ(), next.height(), next.depth(), face / 6f, textureV + 0.2f);
        }
    }

    private static void flowVertex(PoseStack.Pose pose, VertexConsumer vertices, TextureAtlasSprite sprite, int color,
        float radius, float angle, float normalY, float normalZ, float y, float z, float u, float v)
    {
        final float radialX = Mth.cos(angle);
        final float radialY = Mth.sin(angle) * normalY;
        final float radialZ = Mth.sin(angle) * normalZ;
        vertices.addVertex(pose, unit(radialX * radius), unit(y + radialY * radius), unit(z + radialZ * radius))
            .setColor(color).setUv(sprite.getU(u), sprite.getV(v)).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, radialX, radialY, radialZ);
    }

    @Override
    public AABB getRenderBoundingBox(LargeCrucibleBlockEntity crucible)
    {
        final var pos = crucible.getBlockPos();
        return new AABB(pos.getX() - 3, pos.getY(), pos.getZ() - 3, pos.getX() + 4, pos.getY() + 5, pos.getZ() + 4);
    }
}
