package com.vaporeora.vaporeoramod.content.smelting;

import java.util.Map;
import javax.annotation.Nullable;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * Maps the metal names stored in smelter slag to TFC metal fluids.
 *
 * The slag item stores a plain name such as "iron" or "copper"; TFC metals
 * use fluid ids such as tfc:metal/cast_iron. Keeping the mapping in one place
 * lets both the furnace and JEI display the same result.
 */
public final class SlagMetals
{
    private static final Map<String, ResourceLocation> FLUIDS = Map.of(
        "copper", id("metal/copper"),
        "nickel", id("metal/nickel"),
        "tin", id("metal/tin"),
        "bismuth", id("metal/bismuth"),
        "zinc", id("metal/zinc"),
        "iron", id("metal/cast_iron"),
        "gold", id("metal/gold"),
        "silver", id("metal/silver")
    );

    private SlagMetals()
    {
    }

    private static ResourceLocation id(String path)
    {
        return ResourceLocation.fromNamespaceAndPath("tfc", path);
    }

    @Nullable
    public static ResourceLocation fluidId(String metal)
    {
        return FLUIDS.get(metal);
    }

    public static boolean isRecyclable(String metal)
    {
        return metal != null && FLUIDS.containsKey(metal);
    }

    @Nullable
    public static Fluid fluid(String metal)
    {
        final ResourceLocation id = fluidId(metal);
        if (id == null)
        {
            return null;
        }
        final Fluid fluid = BuiltInRegistries.FLUID.get(id);
        return fluid == Fluids.EMPTY ? null : fluid;
    }
}
