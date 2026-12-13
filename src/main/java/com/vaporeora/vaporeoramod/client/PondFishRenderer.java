package com.vaporeora.vaporeoramod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vaporeora.vaporeoramod.mixin.PondFishWaterAccessor;
import com.vaporeora.vaporeoramod.mixin.PondSwimAnimationAccessor;
import com.vaporeora.vaporeoramod.content.agriculture.pond.AlgaePondControllerBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.pond.PondFishSpecies;
import com.vaporeora.vaporeoramod.content.agriculture.pond.PondFishView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.minecraft.world.phys.AABB;

import java.util.EnumMap;

@EventBusSubscriber(modid = "vaporeora", value = Dist.CLIENT)
public final class PondFishRenderer implements BlockEntityRenderer<AlgaePondControllerBlockEntity>
{
    // One render-only instance per species. Never add these to the world's entity list.
    private static final EnumMap<PondFishSpecies, LivingEntity> FISH = new EnumMap<>(PondFishSpecies.class);

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event)
    {
        if (event.getLevel().isClientSide()) FISH.values().removeIf(fish -> fish.level() == event.getLevel());
    }

    private static LivingEntity displayFish(Level level, PondFishSpecies species)
    {
        final var cached = FISH.get(species);
        if (cached != null && cached.level() == level) return cached;
        if (!(BuiltInRegistries.ENTITY_TYPE.get(species.entityId()).create(level) instanceof LivingEntity fish)) return null;
        ((PondFishWaterAccessor) fish).vaporeora$setInWater(true);
        FISH.put(species, fish);
        return fish;
    }

    public PondFishRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public AABB getRenderBoundingBox(AlgaePondControllerBlockEntity pond)
    {
        final AABB controller = new AABB(pond.getBlockPos());
        return pond.fishView() == null ? controller : controller.minmax(pond.fishView().bounds());
    }

    @Override
    public void render(AlgaePondControllerBlockEntity pond, float partialTick, PoseStack pose,
        MultiBufferSource buffers, int light, int overlay)
    {
        final PondFishView view = pond.fishView();
        final var level = pond.getLevel();
        if (view == null || level == null) return;
        final var fish = displayFish(level, view.species());
        if (fish == null) return;
        final var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(fish);
        final BlockPos origin = pond.getBlockPos();
        final double time = level.getGameTime() + (double) partialTick;
        final double centerX = (view.start().getX() + view.end().getX() + 1) * 0.5;
        final double centerZ = (view.start().getZ() + view.end().getZ() + 1) * 0.5;
        final double seed = Math.floorMod(origin.hashCode(), 6283) * 0.001;
        for (int i = 0; i < view.count(); i++)
        {
            final double phase = seed + i * 2.399963;
            final double angle = phase + time * (0.019 + 0.002 * (i % 4));
            final double radius = 0.71 + 0.23 * Math.sin(phase + time * 0.008);
            final double rx = (centerX - view.start().getX() - 0.46) * radius;
            final double rz = (centerZ - view.start().getZ() - 0.46) * radius;
            final double x = centerX + rx * Math.cos(angle);
            final double z = centerZ + rz * Math.sin(angle);
            final double y = view.start().getY() + 0.43 + 0.105 * Math.sin(phase + time * 0.043);
            final BlockPos cell = BlockPos.containing(x, y, z);
            if (!PondFishView.canSwim(level, cell, view.species())) continue;
            final float yaw = (float) Math.toDegrees(Math.atan2(rx * Math.sin(angle), rz * Math.cos(angle)));
            fish.moveTo(x, y, z, yaw, 0);
            fish.yBodyRotO = fish.yBodyRot = yaw;
            fish.yHeadRotO = fish.yHeadRot = yaw;
            fish.tickCount = (int) (level.getGameTime() % 1000000) + i * 13;
            // Shared display fish never tick. Supply both endpoints for partial-tick interpolation.
            final float swimSpeed = 0.65f + 0.06f * (i % 4);
            fish.walkAnimation.setSpeed(swimSpeed);
            fish.walkAnimation.update(swimSpeed, 1f);
            ((PondSwimAnimationAccessor) fish.walkAnimation).vaporeora$setSwimPosition(
                fish.tickCount * swimSpeed + (float) seed);
            pose.pushPose();
            pose.translate(x - origin.getX(), y - origin.getY() - 0.12, z - origin.getZ());
            pose.scale(0.7f, 0.7f, 0.7f);
            renderer.render(fish, yaw, partialTick, pose, buffers, LevelRenderer.getLightColor(level, cell));
            pose.popPose();
        }
    }
}
