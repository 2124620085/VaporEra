package com.vaporeora.vaporeoramod.content.qol.fishing;

import java.util.List;
import net.dries007.tfc.util.Metal;

/**
 * Stats for one fishing-net material. Wood is a direct crafting item; metal
 * nets are assembled from an anvil-forged head plus a wooden rod.
 */
public record FishingNetMaterial(
    String id,
    Metal metal,
    int tier,
    double range,
    int maxFish,
    int durability,
    int cooldownTicks
)
{
    public static final FishingNetMaterial WOOD =
        new FishingNetMaterial("wooden_fishing_net", null, 0, 1.5, 1, 32, 30);

    /** The nine TFC metals that have a tool tier and an associated anvil tier. */
    public static final List<Metal> TOOL_METALS = List.of(
        Metal.COPPER,
        Metal.BISMUTH_BRONZE,
        Metal.BRONZE,
        Metal.BLACK_BRONZE,
        Metal.WROUGHT_IRON,
        Metal.STEEL,
        Metal.BLACK_STEEL,
        Metal.BLUE_STEEL,
        Metal.RED_STEEL
    );

    public static FishingNetMaterial of(Metal metal)
    {
        return switch (metal)
        {
            case COPPER -> new FishingNetMaterial("metal/fishing_net/copper", metal, metal.tier(), 2.5, 2, 60, 28);
            case BISMUTH_BRONZE -> new FishingNetMaterial("metal/fishing_net/bismuth_bronze", metal, metal.tier(), 2.75, 2, 120, 26);
            case BRONZE -> new FishingNetMaterial("metal/fishing_net/bronze", metal, metal.tier(), 3.0, 3, 130, 26);
            case BLACK_BRONZE -> new FishingNetMaterial("metal/fishing_net/black_bronze", metal, metal.tier(), 3.25, 3, 146, 24);
            case WROUGHT_IRON -> new FishingNetMaterial("metal/fishing_net/wrought_iron", metal, metal.tier(), 3.5, 4, 220, 24);
            case STEEL -> new FishingNetMaterial("metal/fishing_net/steel", metal, metal.tier(), 4.0, 5, 330, 22);
            case BLACK_STEEL -> new FishingNetMaterial("metal/fishing_net/black_steel", metal, metal.tier(), 4.5, 6, 420, 20);
            case BLUE_STEEL -> new FishingNetMaterial("metal/fishing_net/blue_steel", metal, metal.tier(), 5.0, 8, 650, 18);
            case RED_STEEL -> new FishingNetMaterial("metal/fishing_net/red_steel", metal, metal.tier(), 5.0, 8, 650, 18);
            default -> throw new IllegalArgumentException("Metal has no fishing-net tier: " + metal);
        };
    }

    public boolean isMetal()
    {
        return metal != null;
    }

    public String headId()
    {
        if (metal == null)
        {
            throw new IllegalStateException("Wooden fishing nets do not have a forged head");
        }
        return "metal/fishing_net_head/" + metal.getSerializedName();
    }
}
