package com.vaporeora.vaporeoramod.content.animal;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public final class CarcassGeometry
{
    private static final Map<String, float[]> BOUNDS = loadBounds();
    private static final double FLOOR_OFFSET = 0.01;

    private CarcassGeometry() {}

    public static boolean hasPose(ResourceLocation species)
    {
        return bounds(species) != null;
    }

    public static float scale(ResourceLocation species)
    {
        final float[] bounds = bounds(species);
        return bounds == null ? 1f / 16f : scale(species, bounds);
    }

    private static float scale(ResourceLocation species, float[] bounds)
    {
        return BuiltInRegistries.ENTITY_TYPE.get(species).getHeight() / bounds[6];
    }

    public static AABB footprint(ResourceLocation species, Direction facing)
    {
        final float[] bounds = bounds(species);
        if (bounds == null) return new AABB(0, 0, 0, 1, 0.375, 1);
        final float scale = scale(species, bounds);
        final double halfX = (bounds[3] - bounds[0]) * scale / 2;
        final double halfZ = (bounds[5] - bounds[2]) * scale / 2;
        final double width = facing.getAxis() == Direction.Axis.Z ? halfX : halfZ;
        final double length = facing.getAxis() == Direction.Axis.Z ? halfZ : halfX;
        return new AABB(0.5 - width, 0, 0.5 - length, 0.5 + width,
            (bounds[4] - bounds[1]) * scale + FLOOR_OFFSET, 0.5 + length);
    }

    static VoxelShape cellShape(AABB outline, BlockPos offset)
    {
        final AABB cell = new AABB(offset);
        if (!cell.intersects(outline)) return Shapes.empty();
        final AABB clipped = cell.intersect(outline).move(-offset.getX(), -offset.getY(), -offset.getZ());
        return Shapes.create(clipped);
    }

    private static float[] bounds(ResourceLocation species)
    {
        return species == null || !species.getNamespace().equals("tfc") ? null : BOUNDS.get(species.getPath());
    }

    private static Map<String, float[]> loadBounds()
    {
        try (var reader = new InputStreamReader(CarcassGeometry.class.getResourceAsStream("/carcass_pose_bounds.json"),
            StandardCharsets.UTF_8))
        {
            return new Gson().fromJson(reader, new TypeToken<Map<String, float[]>>() {}.getType());
        }
        catch (java.io.IOException e)
        {
            throw new IllegalStateException("Could not read carcass dimensions", e);
        }
    }
}
