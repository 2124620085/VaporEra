package com.vaporeora.vaporeoramod.registry;

import com.mojang.serialization.Codec;
import com.vaporeora.vaporeoramod.content.trade.PerishableGoods;
import com.vaporeora.vaporeoramod.content.trade.TradeQuality;
import com.vaporeora.vaporeoramod.content.animal.KnifeTrait;
import com.vaporeora.vaporeoramod.content.hammer.BloomProgress;
import com.vaporeora.vaporeoramod.content.tool.treatment.CarbonTreatment;
import com.vaporeora.vaporeoramod.content.tool.treatment.ClayCoating;
import com.vaporeora.vaporeoramod.content.qol.container.BackpackContents;
import com.vaporeora.vaporeoramod.content.qol.container.BagContents;
import com.vaporeora.vaporeoramod.content.food.canning.CanContents;
import com.vaporeora.vaporeoramod.content.qol.container.ThermosContents;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Data components for the QoL container items. All contents live on the item
 * stack itself, so a bag or thermos can be moved, dropped, or stored without
 * losing its inventory.
 */
public final class ModDataComponents
{
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, vaporeora.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> ALGAE_DEFICIENCY =
        DATA_COMPONENTS.registerComponentType("algae_deficiency", builder -> builder
            .persistent(Codec.STRING)
            .networkSynchronized(ByteBufCodecs.STRING_UTF8));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<TradeQuality>> QUALITY =
        DATA_COMPONENTS.registerComponentType("quality", builder -> builder
            .persistent(TradeQuality.CODEC)
            .networkSynchronized(ByteBufCodecs.fromCodec(TradeQuality.CODEC)));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PerishableGoods>> PERISHABLE_GOODS =
        DATA_COMPONENTS.registerComponentType("perishable_goods", builder -> builder
            .persistent(PerishableGoods.CODEC)
            .networkSynchronized(PerishableGoods.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BagContents>> BAG_CONTENTS =
        DATA_COMPONENTS.registerComponentType("bag_contents", builder -> builder
            .persistent(BagContents.CODEC)
            .networkSynchronized(BagContents.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> BAG_ACTIVE =
        DATA_COMPONENTS.registerComponentType("bag_active", builder -> builder
            .persistent(Codec.BOOL)
            .networkSynchronized(ByteBufCodecs.BOOL));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ThermosContents>> THERMOS_CONTENTS =
        DATA_COMPONENTS.registerComponentType("thermos_contents", builder -> builder
            .persistent(ThermosContents.CODEC)
            .networkSynchronized(ThermosContents.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BackpackContents>> BACKPACK_CONTENTS =
        DATA_COMPONENTS.registerComponentType("backpack_contents", builder -> builder
            .persistent(BackpackContents.CODEC)
            .networkSynchronized(BackpackContents.STREAM_CODEC));

    /** Stored tool fuel in "wood tar units". 1 mB of tar equals 1 unit in v1. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> POWERED_TOOL_FUEL =
        DATA_COMPONENTS.registerComponentType("powered_tool_fuel", builder -> builder
            .persistent(Codec.INT)
            .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** 0 = off, 1 = single block, 2 = 3x3 area (jackhammer only). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> POWERED_TOOL_MODE =
        DATA_COMPONENTS.registerComponentType("powered_tool_mode", builder -> builder
            .persistent(Codec.INT)
            .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Hammering rounds and per-round hit progress for kiln briquettes and blooms. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BloomProgress>> BLOOM_PROGRESS =
        DATA_COMPONENTS.registerComponentType("bloom_progress", builder -> builder
            .persistent(BloomProgress.CODEC)
            .networkSynchronized(BloomProgress.STREAM_CODEC));

    /** Filled can contents: food, acid class, process traits and safe window. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CanContents>> CAN_CONTENTS =
        DATA_COMPONENTS.registerComponentType("can_contents", builder -> builder
            .persistent(CanContents.CODEC)
            .networkSynchronized(CanContents.STREAM_CODEC));

    /**
     * Items stored inside a carried or placed animal carcass. Captured on death
     * and released one item at a time when the carcass is butchered.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> CARCASS_CONTENTS =
        DATA_COMPONENTS.registerComponentType("carcass_contents", builder -> builder
            .persistent(ItemContainerContents.CODEC)
            .networkSynchronized(ItemContainerContents.STREAM_CODEC));

    /** Remaining blood in a carcass, in mB. Capped at 1500 when the animal dies. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CARCASS_BLOOD =
        DATA_COMPONENTS.registerComponentType("carcass_blood", builder -> builder
            .persistent(Codec.INT)
            .networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> CARCASS_SPECIES =
        DATA_COMPONENTS.registerComponentType("carcass_species", builder -> builder
            .persistent(ResourceLocation.CODEC)
            .networkSynchronized(ResourceLocation.STREAM_CODEC));

    /**
     * The mutually exclusive quench trait on a knife: skinning, cutting, or
     * absent (none). Stored on the stack so it survives dropping, chests and
     * dimension changes.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<KnifeTrait>> KNIFE_TRAIT =
        DATA_COMPONENTS.registerComponentType("knife_trait", builder -> builder
            .persistent(KnifeTrait.CODEC)
            .networkSynchronized(KnifeTrait.STREAM_CODEC));

    /** Iron/steel carburizing and tempering progress. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CarbonTreatment>> CARBON_TREATMENT =
        DATA_COMPONENTS.registerComponentType("carbon_treatment", builder -> builder
            .persistent(CarbonTreatment.CODEC)
            .networkSynchronized(CarbonTreatment.STREAM_CODEC));

    /** Clay layer on a tool edge, and whether it has been quenched. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ClayCoating>> CLAY_COATING =
        DATA_COMPONENTS.registerComponentType("clay_coating", builder -> builder
            .persistent(ClayCoating.CODEC)
            .networkSynchronized(ClayCoating.STREAM_CODEC));

    /** Number of completed cold-forging steps on a copper-alloy tool. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> COLD_WORK_LEVEL =
        DATA_COMPONENTS.registerComponentType("cold_work_level", builder -> builder
            .persistent(Codec.INT)
            .networkSynchronized(ByteBufCodecs.VAR_INT));

    private ModDataComponents() {}
}
