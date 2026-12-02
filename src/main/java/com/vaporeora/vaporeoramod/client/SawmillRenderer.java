package com.vaporeora.vaporeoramod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.vaporeora.vaporeoramod.content.sawmill.SawmillBlock;
import com.vaporeora.vaporeoramod.content.sawmill.SawmillBlockEntity;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.client.RenderHelpers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

@EventBusSubscriber(modid = vaporeora.MODID, value = Dist.CLIENT)
public class SawmillRenderer implements BlockEntityRenderer<SawmillBlockEntity>
{
    private static final ModelResourceLocation ROTOR = ModelResourceLocation.standalone(
        ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/sawmill_blade_rotor"));

    public SawmillRenderer(BlockEntityRendererProvider.Context context) {}

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event)
    {
        event.register(ROTOR);
    }

    @Override
    public AABB getRenderBoundingBox(SawmillBlockEntity sawmill)
    {
        return new AABB(sawmill.getBlockPos()).expandTowards(0, 1, 0);
    }

    @Override
    public void render(SawmillBlockEntity sawmill, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay)
    {
        if (sawmill.getLevel() == null) return;

        int tableLight = LevelRenderer.getLightColor(sawmill.getLevel(), sawmill.getBlockPos().above());
        float progress = sawmill.visualProgress(partialTick);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180f - sawmill.getBlockState().getValue(SawmillBlock.FACING).toYRot()));
        pose.translate(-0.5, 0, -0.5);

        renderMaterial(sawmill, sawmill.visibleStack(SawmillBlockEntity.INPUT), 0.833 - progress * 0.708,
            pose, buffers, tableLight, overlay);
        renderMaterial(sawmill, sawmill.visibleStack(SawmillBlockEntity.OUTPUT), 0.167,
            pose, buffers, tableLight, overlay);

        if (!sawmill.visibleStack(SawmillBlockEntity.BLADE).isEmpty())
        {
            BakedModel rotor = Minecraft.getInstance().getModelManager().getModel(ROTOR);
            if (rotor != Minecraft.getInstance().getModelManager().getMissingModel())
            {
                pose.pushPose();
                pose.translate(0, 0.92, 0);
                VertexConsumer consumer = buffers.getBuffer(RenderType.cutout());
                for (var quad : rotor.getQuads(null, null, RandomSource.create(0L), ModelData.EMPTY, null))
                {
                    consumer.putBulkData(pose.last(), quad, 1f, 1f, 1f, 1f, tableLight, overlay);
                }
                pose.popPose();
            }
        }
        pose.popPose();
    }

    private static void renderMaterial(SawmillBlockEntity sawmill, ItemStack stack, double x,
                                       PoseStack pose, MultiBufferSource buffers, int light, int overlay)
    {
        if (stack.isEmpty()) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (stack.getItem() instanceof BlockItem blockItem)
        {
            BlockState state = blockItem.getBlock().defaultBlockState();
            if (state.hasProperty(BlockStateProperties.AXIS))
            {
                state = state.setValue(BlockStateProperties.AXIS, net.minecraft.core.Direction.Axis.X);
            }
            pose.pushPose();
            pose.translate(x, 1.3125, 0.5);
            pose.scale(0.24f, 0.24f, 0.24f);
            pose.translate(-0.5, -0.5, -0.5);
            minecraft.getBlockRenderer().renderSingleBlock(state, pose, buffers,
                light, overlay);
            pose.popPose();
            return;
        }

        BakedModel model = minecraft.getItemRenderer().getModel(stack, sawmill.getLevel(), null, 0);
        pose.pushPose();
        pose.translate(x, 1.197, 0.5);
        pose.scale(0.5f, 0.5f, 0.5f);
        pose.mulPose(Axis.XP.rotationDegrees(90f));
        pose.mulPose(Axis.ZP.rotationDegrees(45f));
        model.applyTransform(RenderHelpers.PLACED_ITEM_CONTEXT, pose, false);
        minecraft.getItemRenderer().render(stack, ItemDisplayContext.FIXED, false, pose, buffers, light, overlay, model);
        pose.popPose();
    }
}
