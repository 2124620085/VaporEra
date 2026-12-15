package com.vaporeora.vaporeoramod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerBlock;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerPowerPort;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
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
public final class CompostShaftRenderer implements BlockEntityRenderer<CompostTowerPowerPort>
{
    private static final ModelResourceLocation SHAFT = new ModelResourceLocation(
        ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/compost_tower_shaft"), "standalone");

    public CompostShaftRenderer(BlockEntityRendererProvider.Context context) {}

    @SubscribeEvent
    public static void registerModel(ModelEvent.RegisterAdditional event)
    {
        event.register(SHAFT);
    }

    @Override
    public void render(CompostTowerPowerPort port, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay)
    {
        if (!port.hasShaftModel()) return;
        var models = Minecraft.getInstance().getModelManager();
        var model = models.getModel(SHAFT);
        if (model == models.getMissingModel()) return;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180f - port.getBlockState().getValue(CompostTowerBlock.FACING).toYRot()));
        pose.mulPose(Axis.YP.rotation(port.shaftAngle(partialTick)));
        var consumer = buffers.getBuffer(RenderType.solid());
        for (var quad : model.getQuads(null, null, RandomSource.create(0L), ModelData.EMPTY, null))
            consumer.putBulkData(pose.last(), quad, 1f, 1f, 1f, 1f, light, overlay);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(CompostTowerPowerPort port)
    {
        var pos = port.getBlockPos();
        return new AABB(pos).inflate(1, 0, 1).expandTowards(0, -4, 0);
    }
}
