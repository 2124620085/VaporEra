package com.vaporeora.vaporeoramod.client;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import com.vaporeora.vaporeoramod.content.animal.ButcherBlock;
import com.vaporeora.vaporeoramod.content.animal.ButcherBlockEntity;
import com.vaporeora.vaporeoramod.content.animal.CarcassBlock;
import com.vaporeora.vaporeoramod.content.animal.CarcassBlockEntity;
import com.vaporeora.vaporeoramod.content.animal.CarcassGeometry;
import com.vaporeora.vaporeoramod.content.animal.CarcassItem;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;
import org.slf4j.Logger;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public final class CarcassRenderer
{
    private static final String DIRECTORY = "carcass_poses";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new Gson();
    static final PoseLibrary POSES = new PoseLibrary();

    private CarcassRenderer() {}

    public static final class Ground implements BlockEntityRenderer<CarcassBlockEntity>
    {
        public Ground(BlockEntityRendererProvider.Context context) {}

        @Override
        public AABB getRenderBoundingBox(CarcassBlockEntity carcass)
        {
            return carcass.hasFullFootprint()
                ? CarcassGeometry.footprint(carcass.getSpecies(), carcass.getBlockState().getValue(CarcassBlock.FACING))
                    .move(carcass.getBlockPos())
                : new AABB(carcass.getBlockPos());
        }

        @Override
        public void render(CarcassBlockEntity carcass, float partialTick, PoseStack pose,
                           MultiBufferSource buffers, int light, int overlay)
        {
            final BlockState state = carcass.getBlockState();
            final boolean rotten = state.getValue(CarcassBlock.ROTTEN);
            final Direction facing = state.getValue(CarcassBlock.FACING);
            final float scale = carcass.hasFullFootprint() ? CarcassGeometry.scale(carcass.getSpecies()) : 0;
            if (!renderSpecies(carcass.getSpecies(), facing, rotten, 0.01f, 0.98f, scale, pose, buffers, light, overlay))
            {
                renderFallback(state, pose, buffers, light, overlay);
            }
        }
    }

    public static final class Table implements BlockEntityRenderer<ButcherBlockEntity>
    {
        public Table(BlockEntityRendererProvider.Context context) {}

        @Override
        public void render(ButcherBlockEntity butcher, float partialTick, PoseStack pose,
                           MultiBufferSource buffers, int light, int overlay)
        {
            if (!butcher.getBlockState().getValue(ButcherBlock.FILLED) || butcher.getLevel() == null)
            {
                return;
            }
            final int surfaceLight = LevelRenderer.getLightColor(butcher.getLevel(), butcher.getBlockPos().above());
            final boolean rotten = butcher.isDisplayedRotten();
            if (!renderSpecies(butcher.getDisplayedSpecies(), Direction.SOUTH, rotten,
                0.76f, 0.91f, 0, pose, buffers, surfaceLight, overlay))
            {
                final BlockState fallback = ModBlocks.CARCASS.get().defaultBlockState().setValue(CarcassBlock.ROTTEN, rotten);
                pose.pushPose();
                pose.translate(0.1, 0.75, 0.1);
                pose.scale(0.8f, 0.65f, 0.8f);
                renderFallback(fallback, pose, buffers, surfaceLight, overlay);
                pose.popPose();
            }
        }
    }

    public static final class Item extends BlockEntityWithoutLevelRenderer
    {
        public Item()
        {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay)
        {
            final boolean rotten = CarcassItem.isRotten(stack);
            pose.pushPose();
            pose.translate(0, 0.27f, 0);
            if (!renderSpecies(CarcassItem.getSpecies(stack), Direction.SOUTH, rotten, 0.01f,
                0.87f, 0, pose, buffers, light, overlay))
            {
                renderFallback(ModBlocks.CARCASS.get().defaultBlockState().setValue(CarcassBlock.ROTTEN, rotten),
                    pose, buffers, light, overlay);
            }
            pose.popPose();
        }
    }

    private static boolean renderSpecies(ResourceLocation species, Direction facing, boolean rotten,
                                         float floor, float footprint, float fixedScale, PoseStack pose,
                                         MultiBufferSource buffers, int light, int overlay)
    {
        final Mesh mesh = species == null ? null : POSES.meshes.get(species);
        if (mesh == null)
        {
            return false;
        }
        pose.pushPose();
        pose.translate(0.5, floor, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        final float scale = fixedScale > 0 ? fixedScale : mesh.scale(footprint);
        pose.scale(scale, scale, scale);
        pose.translate(-mesh.centerX(), -mesh.minY(), -mesh.centerZ());
        for (Layer layer : mesh.layers())
        {
            final VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(layer.texture()));
            final int tint = layer.tint();
            final int red = (tint >> 16) & 255;
            final int green = (tint >> 8) & 255;
            final int blue = tint & 255;
            for (int vertex = 0; vertex < layer.positions().length / 3; vertex++)
            {
                final int point = vertex * 3;
                final int uv = vertex * 2;
                final Vector3f normal = layer.normals()[vertex / 4];
                vertices.addVertex(pose.last(), layer.positions()[point], layer.positions()[point + 1], layer.positions()[point + 2])
                    .setColor(rotten ? red * 52 / 100 : red, rotten ? green * 65 / 100 : green,
                        rotten ? blue * 47 / 100 : blue, 255)
                    .setUv(layer.uvs()[uv], layer.uvs()[uv + 1])
                    .setOverlay(overlay)
                    .setLight(light)
                    .setNormal(pose.last(), normal.x, normal.y, normal.z);
            }
        }
        pose.popPose();
        return true;
    }

    private static void renderFallback(BlockState state, PoseStack pose, MultiBufferSource buffers, int light, int overlay)
    {
        final var renderer = Minecraft.getInstance().getBlockRenderer();
        renderer.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
            state, renderer.getBlockModel(state), 1, 1, 1, light, overlay);
    }

    private record ExportedLayer(String texture, int tint, float[] positions, float[] uvs) {}
    private record ExportedPose(ExportedLayer[] layers, float[] min, float[] max) {}
    private record Layer(ResourceLocation texture, int tint, float[] positions, float[] uvs, Vector3f[] normals) {}
    private record Mesh(Layer[] layers, float centerX, float minY, float centerZ, float horizontalSize, float height)
    {
        float scale(float footprint)
        {
            return Math.min(1f / 16f, Math.min(footprint / horizontalSize, 0.68f / height));
        }
    }

    static final class PoseLibrary extends SimplePreparableReloadListener<Map<ResourceLocation, Mesh>>
    {
        private Map<ResourceLocation, Mesh> meshes = Map.of();

        @Override
        protected Map<ResourceLocation, Mesh> prepare(ResourceManager manager, ProfilerFiller profiler)
        {
            final Map<ResourceLocation, Mesh> next = new HashMap<>();
            manager.listResources(DIRECTORY, id -> id.getNamespace().equals(vaporeora.MODID)
                && id.getPath().endsWith(".json")).forEach((id, resource) -> {
                    try (var reader = resource.openAsReader())
                    {
                        final String species = id.getPath().substring(DIRECTORY.length() + 1, id.getPath().length() - 5);
                        next.put(ResourceLocation.fromNamespaceAndPath("tfc", species), readMesh(manager, reader));
                    }
                    catch (IOException | RuntimeException e)
                    {
                        LOGGER.warn("Could not load carcass pose {}", id, e);
                    }
                });
            return Map.copyOf(next);
        }

        @Override
        protected void apply(Map<ResourceLocation, Mesh> next, ResourceManager manager, ProfilerFiller profiler)
        {
            meshes = next;
            LOGGER.debug("Loaded {} carcass poses", next.size());
        }

        private static Mesh readMesh(ResourceManager manager, java.io.Reader reader)
        {
            final ExportedPose model = GSON.fromJson(reader, ExportedPose.class);
            final Layer[] layers = new Layer[model.layers().length];
            for (int i = 0; i < layers.length; i++)
            {
                final ExportedLayer layer = model.layers()[i];
                final ResourceLocation texture = ResourceLocation.parse(layer.texture());
                final float[] positions = layer.positions();
                if (manager.getResource(texture).isEmpty() || positions.length == 0 || positions.length % 12 != 0
                    || layer.uvs().length != positions.length * 2 / 3)
                {
                    throw new IllegalArgumentException("Invalid geometry or missing texture " + texture);
                }

                final Vector3f[] normals = new Vector3f[positions.length / 12];
                for (int face = 0; face < normals.length; face++)
                {
                    final int p = face * 12;
                    final Vector3f first = new Vector3f(positions[p + 3] - positions[p],
                        positions[p + 4] - positions[p + 1], positions[p + 5] - positions[p + 2]);
                    final Vector3f second = new Vector3f(positions[p + 6] - positions[p],
                        positions[p + 7] - positions[p + 1], positions[p + 8] - positions[p + 2]);
                    first.cross(second);
                    normals[face] = first.lengthSquared() > 0.000001f ? first.normalize() : new Vector3f(0, 1, 0);
                }
                layers[i] = new Layer(texture, layer.tint(), positions, layer.uvs(), normals);
            }
            final float[] min = model.min();
            final float[] max = model.max();
            final float width = Math.max(max[0] - min[0], max[2] - min[2]);
            final float height = max[1] - min[1];
            if (layers.length == 0 || !Float.isFinite(width) || !Float.isFinite(height) || width <= 0 || height <= 0)
            {
                throw new IllegalArgumentException("Invalid carcass model bounds");
            }
            return new Mesh(layers, (min[0] + max[0]) / 2f, min[1], (min[2] + max[2]) / 2f, width, height);
        }
    }
}
