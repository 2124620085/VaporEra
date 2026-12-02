package com.vaporeora.vaporeoramod.content.food.canning;

import com.mojang.serialization.Codec;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import net.dries007.tfc.common.component.food.FoodTrait;
import net.dries007.tfc.common.component.food.FoodTraits;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.Nullable;

/**
 * The liquid pre-filled into an empty can before sealing. The liquid is
 * converted to this enum when the can is sealed, so the finished can stays
 * stackable and never carries a live fluid capability.
 *
 * <p>Only water and vinegar are enabled in the first pass. Brine, Firmalife
 * sugar water and TFC oils already have ids here so the second pass only has
 * to extend the fluid tag.</p>
 */
public enum PackingLiquid implements StringRepresentable
{
    NONE("none", 1.0f),
    WATER("water", 1.0f),
    VINEGAR("vinegar", 1.15f),
    BRINE("brine", 1.0f),
    SUGAR_WATER("sugar_water", 1.0f),
    OIL("oil", 1.10f);

    public static final Codec<PackingLiquid> CODEC = StringRepresentable.fromEnum(PackingLiquid::values);

    private final String id;
    private final float safeMultiplier;

    PackingLiquid(String id, float safeMultiplier)
    {
        this.id = id;
        this.safeMultiplier = safeMultiplier;
    }

    @Override
    public String getSerializedName()
    {
        return id;
    }

    /** Extra safe-window multiplier. The food traits still apply on top. */
    public float safeMultiplier()
    {
        return safeMultiplier;
    }

    /** A liquid that changes the acid classification, e.g. vinegar is high acid. */
    @Nullable
    public AcidClass acidOverride()
    {
        return this == VINEGAR ? AcidClass.HIGH : null;
    }

    /** Trait applied to the food by this liquid. Acid is handled by {@link #acidOverride()}. */
    @Nullable
    public Holder<FoodTrait> trait()
    {
        return switch (this)
        {
            case BRINE -> FoodTraits.SALTED;
            case SUGAR_WATER -> ModFoodTraits.SUGARED;
            default -> null;
        };
    }

    public Component displayName()
    {
        return Component.translatable("liquid.vaporeora." + id);
    }

    /** Maps a fluid id to a packing liquid, or null when the fluid is not allowed. */
    @Nullable
    public static PackingLiquid fromFluidId(ResourceLocation id)
    {
        final String namespace = id.getNamespace();
        final String path = id.getPath();
        if (namespace.equals("minecraft"))
        {
            return path.equals("water") || path.equals("flowing_water") ? WATER : null;
        }
        if (namespace.equals("tfc"))
        {
            return switch (path)
            {
                case "vinegar", "flowing_vinegar" -> VINEGAR;
                case "brine", "flowing_brine", "salt_water", "flowing_salt_water" -> BRINE;
                case "olive_oil", "flowing_olive_oil", "canola_oil", "flowing_canola_oil" -> OIL;
                default -> null;
            };
        }
        if (namespace.equals("firmalife") && (path.equals("sugar_water") || path.equals("flowing_sugar_water")))
        {
            return SUGAR_WATER;
        }
        return null;
    }

    public static PackingLiquid byOrdinal(int ordinal)
    {
        final PackingLiquid[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : NONE;
    }
}
