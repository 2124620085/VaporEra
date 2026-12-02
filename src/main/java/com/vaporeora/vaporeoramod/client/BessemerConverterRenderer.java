package com.vaporeora.vaporeoramod.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.vaporeora.vaporeoramod.content.steelmaking.BessemerConverterBlock;
import com.vaporeora.vaporeoramod.content.steelmaking.BessemerConverterBlockEntity;

import net.dries007.tfc.client.RenderHelpers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.fluids.FluidStack;

import org.joml.Quaternionf;

/**
 * Draws the formed 3x3x3 converter: the static steel cage plus the pear vessel
 * that tilts around its trunnion. The vessel and cage are "additional" models
 * registered by {@link BessemerModelEvents}; the block models are hidden while
 * the machine is formed (see BessemerConverterBlock#FORMED).
 */
public class BessemerConverterRenderer implements BlockEntityRenderer<BessemerConverterBlockEntity>
{
    private static final ModelResourceLocation FRAME_MODEL = new ModelResourceLocation(
        ResourceLocation.fromNamespaceAndPath("vaporeora", "block/bessemer_frame"), "standalone");
    private static final ModelResourceLocation VESSEL_MODEL = new ModelResourceLocation(
        ResourceLocation.fromNamespaceAndPath("vaporeora", "block/bessemer_vessel"), "standalone");

    // The Java models store the 48x48x48 canvas at half scale because vanilla
    // block elements are limited to -16..32. The BER scales them back by 2.
    // The vessel pivot and the surface are drawn inside the scaled model pose,
    // so they use half-space coordinates; the stream/flame use full space.
    private static final float PIVOT_X = 12f / 16f;
    private static final float PIVOT_Y = 11f / 16f;
    private static final float PIVOT_Z = 12f / 16f;
    private static final Vec3 PIVOT_FULL = new Vec3(24f / 16f, 22f / 16f, 24f / 16f);
    private static final Vec3 LIP = new Vec3(14f / 16f, 46f / 16f, 24f / 16f);
    private static final Vec3 STREAM_TARGET = new Vec3(-8f / 16f, 15f / 16f, 24f / 16f);
    private static final float POUR_ANGLE = 55f;

    private static final ResourceLocation FIRE_SPRITE =
        ResourceLocation.withDefaultNamespace("block/fire_0");

    public BessemerConverterRenderer(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public void render(BessemerConverterBlockEntity converter, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight, int packedOverlay)
    {
        // The block state is the authoritative visual switch; fall back to it
        // while the client's visual tag is still arriving.
        final boolean formed = converter.isFormed()
            || converter.getBlockState().getValue(BessemerConverterBlock.FORMED);
        if (!formed || converter.getLevel() == null)
        {
            return;
        }

        final BakedModel frame = getModel(FRAME_MODEL);
        final BakedModel vessel = getModel(VESSEL_MODEL);
        if (frame == null || vessel == null)
        {
            return;
        }

        final Direction facing = converter.getBlockState().getValue(BessemerConverterBlock.FACING);
        final float tilt = tiltDegrees(converter, partialTick);
        final float tiltRadians = tilt * Mth.DEG_TO_RAD;
        final FluidStack fluid = converter.getVisualFluid();
        final int amount = converter.getVisualAmount();

        pose.pushPose();
        // The model is the 0..48 machine canvas at half scale; the controller
        // block's min corner is at model (16, 0, 0). The rotation is applied
        // before the scale, so its pivot must be the half-space controller
        // centre (0.75, 0.25), not the full-space (0.5, 0.5).
        pose.translate(-1.0, 0.0, 0.0);
        pose.scale(2.0f, 2.0f, 2.0f);
        rotateForFacing(pose, facing, 12f / 16f, 4f / 16f);

        renderQuads(frame, pose, buffer.getBuffer(RenderType.solid()), packedLight, packedOverlay);

        pose.pushPose();
        // Pivot in the already-scaled current space; the model quads are
        // scaled by 2 by the outer pose.
        pose.translate(PIVOT_X, PIVOT_Y, PIVOT_Z);
        pose.mulPose(new Quaternionf().rotateZ(tiltRadians));
        pose.translate(-PIVOT_X, -PIVOT_Y, -PIVOT_Z);
        renderQuads(vessel, pose, buffer.getBuffer(RenderType.solid()), packedLight, packedOverlay);

        if (!fluid.isEmpty() && amount > 0 && tilt < 15f)
        {
            renderMoltenSurface(pose, buffer, fluid, amount);
        }
        pose.popPose();
        pose.popPose();

        // The pour stream and flame are procedural, so draw them in the full
        // machine space instead of the half-scale model space. The rotation is
        // applied before the -1 translate, so its pivot is the full-space
        // controller centre (1.5, 0.5).
        pose.pushPose();
        pose.translate(-1.0, 0.0, 0.0);
        rotateForFacing(pose, facing, 24f / 16f, 8f / 16f);

        if (isPouring(converter) && tilt > 10f && !fluid.isEmpty() && amount > 0)
        {
            final long gameTime = converter.getLevel().getGameTime();
            final float elapsed = gameTime - converter.getVisualPhaseStart() + partialTick;
            final boolean returning = converter.getVisualPhase() == BessemerConverterBlockEntity.VISUAL_TAP_RETURN;
            final float envelope = returning
                ? Mth.clamp((tilt - 10f) / 20f, 0f, 1f)
                : Mth.clamp((elapsed - BessemerConverterBlockEntity.TAP_TRANSFER_TICK) / 5f, 0f, 1f);
            renderPourStream(pose, buffer, fluid, amount, tilt, (gameTime % 400L) + partialTick, envelope);
        }

        if ((converter.isBlowing() || converter.isAlloying())
            && !converter.getVisualFrozen() && tilt < 5f)
        {
            renderFlame(pose, buffer, converter.getLevel().getGameTime(), partialTick);
        }

        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(BessemerConverterBlockEntity converter)
    {
        final BlockPos pos = converter.getBlockPos();
        return new AABB(
            pos.getX() - 2.5, pos.getY() - 0.5, pos.getZ() - 2.0,
            pos.getX() + 3.5, pos.getY() + 4.5, pos.getZ() + 4.0
        );
    }

    private static BakedModel getModel(ModelResourceLocation location)
    {
        final Minecraft minecraft = Minecraft.getInstance();
        final BakedModel model = minecraft.getModelManager().getModel(location);
        return model == minecraft.getModelManager().getMissingModel() ? null : model;
    }

    private static void renderQuads(BakedModel model, PoseStack pose, VertexConsumer consumer,
                                    int packedLight, int packedOverlay)
    {
        final List<BakedQuad> quads = model.getQuads(null, null, RandomSource.create(), ModelData.EMPTY, null);
        for (BakedQuad quad : quads)
        {
            // The machine uses a uniform sky light inside the open cage; apply
            // our own face-direction shade so the steel does not look flat.
            final Direction direction = quad.getDirection();
            final float shade = direction == null ? 0.8f : faceShade(direction);
            consumer.putBulkData(pose.last(), quad, shade, shade, shade, 1f, packedLight, packedOverlay);
        }
    }

    private static float faceShade(Direction direction)
    {
        return switch (direction)
        {
            case UP -> 1.0f;
            case DOWN -> 0.55f;
            case NORTH, SOUTH -> 0.82f;
            case EAST, WEST -> 0.68f;
        };
    }

    /**
     * Rotates around the controller block centre. The half-scale model block
     * uses the half-space centre (0.75, 0.25); the full-space effects block
     * uses (1.5, 0.5), because both rotations happen before their translate.
     */
    private static void rotateForFacing(PoseStack pose, Direction facing, float pivotX, float pivotZ)
    {
        final float yaw = 180f - facing.toYRot();
        pose.translate(pivotX, 0.5, pivotZ);
        pose.mulPose(new Quaternionf().rotateY(yaw * Mth.DEG_TO_RAD));
        pose.translate(-pivotX, -0.5, -pivotZ);
    }

    /**
     * The stream only starts after the server transfers the batch into the
     * output tank; before that the vessel is still full of the input metal.
     */
    private static boolean isPouring(BessemerConverterBlockEntity converter)
    {
        if (converter.getLevel() == null)
        {
            return false;
        }
        final int phase = converter.getVisualPhase();
        if (phase == BessemerConverterBlockEntity.VISUAL_TAP_RETURN)
        {
            return true;
        }
        return phase == BessemerConverterBlockEntity.VISUAL_TAP_OUT
            && converter.getLevel().getGameTime() - converter.getVisualPhaseStart()
                >= BessemerConverterBlockEntity.TAP_TRANSFER_TICK;
    }

    private static float tiltDegrees(BessemerConverterBlockEntity converter, float partialTick)
    {
        final int phase = converter.getVisualPhase();
        if (phase == BessemerConverterBlockEntity.VISUAL_IDLE || converter.getLevel() == null)
        {
            return 0f;
        }

        final float total = phase == BessemerConverterBlockEntity.VISUAL_TAP_OUT
            ? BessemerConverterBlockEntity.TAP_OUT_TICKS
            : BessemerConverterBlockEntity.TAP_RETURN_TICKS;
        final float elapsed = converter.getLevel().getGameTime() - converter.getVisualPhaseStart() + partialTick;
        final float t = Mth.clamp(elapsed / total, 0f, 1f);
        final float eased = t * t * (3f - 2f * t);
        return (phase == BessemerConverterBlockEntity.VISUAL_TAP_OUT ? eased : 1f - eased) * POUR_ANGLE;
    }

    private static void renderMoltenSurface(PoseStack pose, MultiBufferSource buffer,
                                            FluidStack fluid, int amount)
    {
        final float fill = Mth.clamp(amount / 4000f, 0f, 1f);
        // Drawn inside the half-scale vessel model pose.
        final float y = (40.1f + fill * 4.2f) / 32f;
        pose.pushPose();
        pose.translate(20f / 32f, y, 20f / 32f);
        // The helper maps its 0..1 arguments onto the fluid sprite, so translate
        // to the surface corner first and draw a local 0.25 x 0.25 face.
        RenderHelpers.renderFluidFace(pose, fluid, buffer, 0f, 0f, 0.25f, 0.25f, 0f,
            OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static void renderPourStream(PoseStack pose, MultiBufferSource buffer,
                                         FluidStack fluid, int amount, float tilt, float time, float envelope)
    {
        if (envelope <= 0f)
        {
            return;
        }
        final Vec3 lip = rotateAroundPivot(LIP, PIVOT_FULL, tilt);
        final float fill = Mth.clamp(amount / 4000f, 0f, 1f);
        final float radius = (0.105f + 0.095f * Mth.sqrt(fill)) * envelope;

        final IClientFluidTypeExtensions extensions = IClientFluidTypeExtensions.of(fluid.getFluid());
        final ResourceLocation flowingTexture = extensions.getFlowingTexture(fluid);
        final TextureAtlasSprite sprite = Minecraft.getInstance().getModelManager()
            .getAtlas(InventoryMenu.BLOCK_ATLAS).getSprite(
                flowingTexture != null ? flowingTexture : extensions.getStillTexture(fluid));
        final int tint = extensions.getTintColor(fluid);
        final int red = (tint >> 16 & 255);
        final int green = (tint >> 8 & 255);
        final int blue = (tint & 255);

        final double outward = lip.x - STREAM_TARGET.x;
        final double exitDrop = outward * Mth.lerp(tilt / POUR_ANGLE, 0.16, 0.5);
        final Vec3 control = new Vec3(STREAM_TARGET.x, lip.y - exitDrop, STREAM_TARGET.z);
        renderStreamTube(pose, buffer, lip, control, STREAM_TARGET, radius, time, sprite, red, green, blue);
    }

    private static Vec3 quadratic(Vec3 start, Vec3 control, Vec3 end, float t)
    {
        final float inverse = 1f - t;
        return new Vec3(
            inverse * inverse * start.x + 2f * inverse * t * control.x + t * t * end.x,
            inverse * inverse * start.y + 2f * inverse * t * control.y + t * t * end.y,
            inverse * inverse * start.z + 2f * inverse * t * control.z + t * t * end.z
        );
    }

    private static Vec3 quadraticDerivative(Vec3 start, Vec3 control, Vec3 end, float t)
    {
        final float inverse = 1f - t;
        return new Vec3(
            2f * inverse * (control.x - start.x) + 2f * t * (end.x - control.x),
            2f * inverse * (control.y - start.y) + 2f * t * (end.y - control.y),
            2f * inverse * (control.z - start.z) + 2f * t * (end.z - control.z)
        );
    }

    private record StreamRing(Vec3 center, Vec3 normal, float radius, float light)
    {
        private StreamRing lerp(StreamRing next, float fraction)
        {
            return new StreamRing(center.lerp(next.center, fraction), normal.lerp(next.normal, fraction).normalize(),
                Mth.lerp(fraction, radius, next.radius), Mth.lerp(fraction, light, next.light));
        }
    }

    private static void renderStreamTube(PoseStack pose, MultiBufferSource buffer,
                                         Vec3 start, Vec3 control, Vec3 end, float radius, float time,
                                         TextureAtlasSprite sprite, int red, int green, int blue)
    {
        final int rings = 16;
        final Vec3 binormal = new Vec3(0.0, 0.0, 1.0);
        final VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        final PoseStack.Pose last = pose.last();
        final float scroll = time * (22f / 400f);
        float distance = 0f;
        StreamRing previous = null;
        for (int ring = 0; ring <= rings; ring++)
        {
            final float progress = ring / (float) rings;
            final Vec3 center = quadratic(start, control, end, progress);
            final Vec3 normal = binormal.cross(quadraticDerivative(start, control, end, progress)).normalize();
            final float startDistance = distance;
            if (previous != null)
            {
                distance += (float) previous.center.distanceTo(center);
            }
            final float textureV = distance * 1.25f - scroll;
            final float pulse = Mth.sin(textureV * Mth.TWO_PI);
            final float taper = 0.72f + 0.28f * (1f - progress) * (1f - progress);
            final StreamRing current = new StreamRing(center, normal,
                radius * taper * (1f + 0.045f * pulse), 0.92f + 0.08f * pulse);
            if (previous != null)
            {
                drawStreamSegment(consumer, last, sprite, previous, current,
                    startDistance * 1.25f - scroll, textureV, red, green, blue);
            }
            previous = current;
        }
    }

    private static void drawStreamSegment(VertexConsumer consumer, PoseStack.Pose pose, TextureAtlasSprite sprite,
                                          StreamRing start, StreamRing end, float startV, float endV,
                                          int red, int green, int blue)
    {
        final int firstTile = Mth.floor(startV);
        final int lastTile = Mth.ceil(endV) - 1;
        StreamRing from = start;
        for (int tile = firstTile; tile <= lastTile; tile++)
        {
            final StreamRing to = tile == lastTile ? end : start.lerp(end, (tile + 1f - startV) / (endV - startV));
            drawStreamStrip(consumer, pose, sprite, from, to,
                Math.max(startV - tile, 0f), Math.min(endV - tile, 1f), red, green, blue);
            from = to;
        }
    }

    private static void drawStreamStrip(VertexConsumer consumer, PoseStack.Pose pose, TextureAtlasSprite sprite,
                                        StreamRing start, StreamRing end, float startV, float endV,
                                        int red, int green, int blue)
    {
        final int sides = 8;
        final float fromV = sprite.getV(startV);
        final float toV = sprite.getV(endV);
        for (int side = 0; side < sides; side++)
        {
            final float fromU = side / (float) sides;
            final float toU = (side + 1) / (float) sides;
            final float angle = Mth.TWO_PI * fromU;
            final float nextAngle = Mth.TWO_PI * toU;
            final float firstU = sprite.getU(fromU);
            final float nextU = sprite.getU(toU);
            streamVertex(consumer, pose, start, angle, firstU, fromV, red, green, blue);
            streamVertex(consumer, pose, start, nextAngle, nextU, fromV, red, green, blue);
            streamVertex(consumer, pose, end, nextAngle, nextU, toV, red, green, blue);
            streamVertex(consumer, pose, end, angle, firstU, toV, red, green, blue);
        }
    }

    private static void streamVertex(VertexConsumer consumer, PoseStack.Pose pose, StreamRing ring,
                                     float angle, float u, float v, int red, int green, int blue)
    {
        final Vec3 normal = ring.normal.scale(Mth.cos(angle)).add(0.0, 0.0, Mth.sin(angle));
        final Vec3 point = ring.center.add(normal.scale(ring.radius));
        final float shade = ring.light * (0.87f + 0.13f * Mth.cos(angle - 0.8f));
        vertex(consumer, pose, (float) point.x, (float) point.y, (float) point.z,
            u, v, (float) normal.x, (float) normal.y, (float) normal.z,
            Math.round(red * shade), Math.round(green * shade), Math.round(blue * shade));
    }

    private static void renderFlame(PoseStack pose, MultiBufferSource buffer, long gameTime, float partialTick)
    {
        final TextureAtlasSprite sprite = Minecraft.getInstance().getModelManager()
            .getAtlas(InventoryMenu.BLOCK_ATLAS).getSprite(FIRE_SPRITE);
        final float flicker = 0.75f + 0.25f * Mth.sin((gameTime + partialTick) * 0.6f);
        final float height = (5f + 4f * flicker) / 16f;
        final float half = 0.22f;
        final float x = 24f / 16f;
        final float y = 47.2f / 16f;
        final float z = 24f / 16f;

        final VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        final float u0 = sprite.getU0();
        final float u1 = sprite.getU1();
        final float v0 = sprite.getV0();
        final float v1 = sprite.getV1();

        pose.pushPose();
        pose.translate(x, y, z);
        final PoseStack.Pose last = pose.last();
        // Two crossed billboards; the block-atlas fire sprite is animated.
        vertex(consumer, last, -half, 0f, 0f, u0, v1, 0f, 0f, 1f, 255, 255, 255);
        vertex(consumer, last, half, 0f, 0f, u1, v1, 0f, 0f, 1f, 255, 255, 255);
        vertex(consumer, last, half, height, 0f, u1, v0, 0f, 0f, 1f, 255, 255, 255);
        vertex(consumer, last, -half, height, 0f, u0, v0, 0f, 0f, 1f, 255, 255, 255);

        vertex(consumer, last, 0f, 0f, -half, u0, v1, 1f, 0f, 0f, 255, 255, 255);
        vertex(consumer, last, 0f, 0f, half, u1, v1, 1f, 0f, 0f, 255, 255, 255);
        vertex(consumer, last, 0f, height, half, u1, v0, 1f, 0f, 0f, 255, 255, 255);
        vertex(consumer, last, 0f, height, -half, u0, v0, 1f, 0f, 0f, 255, 255, 255);
        pose.popPose();
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose,
                               float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, int red, int green, int blue)
    {
        consumer.addVertex(pose, x, y, z)
            .setColor(red, green, blue, 255)
            .setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, nx, ny, nz);
    }

    private static Vec3 rotateAroundPivot(Vec3 point, Vec3 pivot, float degrees)
    {
        final double radians = Math.toRadians(degrees);
        final double cos = Math.cos(radians);
        final double sin = Math.sin(radians);
        final double dx = point.x - pivot.x;
        final double dy = point.y - pivot.y;
        return new Vec3(
            pivot.x + dx * cos - dy * sin,
            pivot.y + dx * sin + dy * cos,
            point.z
        );
    }

}
