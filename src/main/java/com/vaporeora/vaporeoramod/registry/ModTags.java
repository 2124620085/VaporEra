package com.vaporeora.vaporeoramod.registry;

import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;

public final class ModTags
{
    public static final class Blocks
    {
        /**
         * Blocks a smoke pipe renders a connection arm toward. Add future
         * scrubbers or treatment blocks here as well.
         */
        public static final TagKey<Block> SMOKE_CONNECTABLE = TagKey.create(
            Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "smoke_connectable")
        );

        /** Blocks a fertilizer pipe renders a connection arm toward. */
        public static final TagKey<Block> FERTILIZER_CONNECTABLE = TagKey.create(
            Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "fertilizer_connectable")
        );

        private Blocks() {}
    }

    public static final class Items
    {
        public static final TagKey<Item> COMPOST_ADDITIVE_FISH =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "compost_additives/fish"));
        public static final TagKey<Item> COMPOST_ADDITIVE_FEATHER =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "compost_additives/feather"));
        public static final TagKey<Item> COMPOST_ADDITIVE_MANURE =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "compost_additives/manure"));
        public static final TagKey<Item> COMPOST_ADDITIVE_ALGAE =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "compost_additives/algae"));
        public static final TagKey<Item> COMPOST_ADDITIVE_PHOSPHORUS_ALGAE =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "compost_additives/phosphorus_algae"));
        public static final TagKey<Item> COMPOST_ADDITIVE_POTASSIUM_ALGAE =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "compost_additives/potassium_algae"));
        public static final TagKey<Item> COMPOST_ADDITIVE_PHOSPHORUS_ALGAE_MAT =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "compost_additives/phosphorus_algae_mat"));
        public static final TagKey<Item> COMPOST_ADDITIVE_POTASSIUM_ALGAE_MAT =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "compost_additives/potassium_algae_mat"));
        public static final TagKey<Item> COMPOST_ADDITIVE_HARMFUL_ALGAE =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "compost_additives/harmful_algae"));
        public static final TagKey<Item> IGNITERS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "igniters")
        );

        public static final TagKey<Item> HAMMERS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "tools/hammer")
        );

        /** Offhand requirement for opening a can. */
        public static final TagKey<Item> KNIVES = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "tools/knife")
        );

        public static final TagKey<Item> KILN_BRIQUETTES = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "kiln_briquettes")
        );

        /** Reducing agents accepted by the smelting furnace. */
        public static final TagKey<Item> SMELTER_REDUCTANT = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "smelter_reductant")
        );

        /** Fluxes accepted by the smelting furnace. */
        public static final TagKey<Item> SMELTER_FLUX = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "smelter_flux")
        );

        /** Items the ore bag accepts: raw ores, ore pieces, small pieces and gems. */
        public static final TagKey<Item> ORE_BAG_CONTENTS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "ore_bag_contents")
        );

        /** Items the seed bag accepts. TFC seeds are in {@code #c:seeds}. */
        public static final TagKey<Item> SEED_BAG_CONTENTS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "seed_bag_contents")
        );

        /** Fallback tag for the woven backpack's single tool slot. */
        public static final TagKey<Item> BACKPACK_TOOLS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "backpack_tools")
        );

        /** Hides never duplicated by butchering bonuses; a carcass yields at most one. */
        public static final TagKey<Item> CARCASS_HIDES = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "carcass_hides")
        );

        /** Carbon sources held in the offhand while carburizing an iron/steel tool. */
        /** TFC nickel ingots, used by the converter's P5 black steel alloying step. */
        public static final TagKey<Item> NICKEL_INGOTS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "ingots/nickel")
        );

        /** TFC black bronze ingots, used by the converter's P5 black steel alloying step. */
        public static final TagKey<Item> BLACK_BRONZE_INGOTS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "ingots/black_bronze")
        );

        /** TFC black steel ingots, used as the primary addition for blue/red steel. */
        public static final TagKey<Item> BLACK_STEEL_INGOTS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "ingots/black_steel")
        );

        /** TFC bismuth bronze ingots, the blue-steel secondary addition. */
        public static final TagKey<Item> BISMUTH_BRONZE_INGOTS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "ingots/bismuth_bronze")
        );

        /** TFC sterling silver ingots, the blue-steel tertiary addition. */
        public static final TagKey<Item> STERLING_SILVER_INGOTS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "ingots/sterling_silver")
        );

        /** TFC brass ingots, the red-steel secondary addition. */
        public static final TagKey<Item> BRASS_INGOTS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "ingots/brass")
        );

        /** TFC rose gold ingots, the red-steel tertiary addition. */
        public static final TagKey<Item> ROSE_GOLD_INGOTS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "ingots/rose_gold")
        );

        public static final TagKey<Item> CARBURIZING_MATERIALS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "carburizing_materials")
        );

        /** Nitrogen-bearing items accepted by the niter pile: manure, compost, plant matter. */
        public static final TagKey<Item> NITER_NITROGEN = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "niter_nitrogen")
        );

        /** Ash accepted by the niter pile. */
        public static final TagKey<Item> NITER_ASH = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "niter_ash")
        );

        // ---- Canning (P0, 2026-11-13) ----

        /** Acid class overrides; missing entries fall back to the can category default. */
        public static final TagKey<Item> CAN_HIGH_ACID = item(vaporeora.MODID, "canning/high_acid");
        public static final TagKey<Item> CAN_NEUTRAL = item(vaporeora.MODID, "canning/neutral");
        public static final TagKey<Item> CAN_LOW_ACID = item(vaporeora.MODID, "canning/low_acid");

        // Conventional food category tags. TFC generates these under the "c" namespace.
        public static final TagKey<Item> FOODS_DAIRY = item("c", "foods/dairy");
        public static final TagKey<Item> FOODS_COOKED_MEAT = item("c", "foods/cooked_meat");
        public static final TagKey<Item> FOODS_COOKED_FISH = item("c", "foods/cooked_fish");
        public static final TagKey<Item> FOODS_MEAT = item("c", "foods/meat");
        public static final TagKey<Item> FOODS_FISH = item("c", "foods/fish");
        public static final TagKey<Item> FOODS_VEGETABLE = item("c", "foods/vegetable");
        public static final TagKey<Item> FOODS_BREAD = item("c", "foods/bread");
        public static final TagKey<Item> FOODS_FRUIT = item("c", "foods/fruit");
        public static final TagKey<Item> SHEEPSKIN_HIDES = item(vaporeora.MODID, "sheepskin_hides");
        public static final TagKey<Item> FOODS_RAW_MEAT = item("c", "foods/raw_meat");
        public static final TagKey<Item> FOODS_RAW_FISH = item("c", "foods/raw_fish");
        public static final TagKey<Item> FOODS_DOUGH = item("c", "foods/dough");
        public static final TagKey<Item> FOODS_SOUP = item("c", "foods/soup");
        public static final TagKey<Item> FOODS_SALAD = item("c", "foods/salad");
        public static final TagKey<Item> FOODS_SANDWICHES = item("c", "foods/sandwiches");

        public static final TagKey<Item> TFC_FOODS_JARS = item("tfc", "foods/jars");
        public static final TagKey<Item> TFC_FOODS_PRESERVES = item("tfc", "foods/preserves");
        public static final TagKey<Item> TFC_FOODS_SEALED_PRESERVES = item("tfc", "foods/sealed_preserves");
        public static final TagKey<Item> TFC_FOODS_SWEETENERS = item("tfc", "foods/sweeteners");

        private static TagKey<Item> item(String namespace, String path)
        {
            return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(namespace, path));
        }

        private Items() {}
    }

    public static final class Fluids
    {
        /** Fluids a powered tool or the oil filler accepts. v1 contains wood tar only. */
        public static final TagKey<Fluid> TOOL_FUEL = TagKey.create(
            Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "tool_fuel")
        );

        /** Fluids that count as liquid fertilizer for the fertigation system. */
        public static final TagKey<Fluid> LIQUID_FERTILIZER = TagKey.create(
            Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "liquid_fertilizer")
        );

        /** Fluids an empty can may be pre-filled with before sealing food. */
        public static final TagKey<Fluid> CAN_PACKING = TagKey.create(
            Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "can_packing")
        );

        /** Fresh water used for quenching: fastest cooling, cutting trait. */
        public static final TagKey<Fluid> QUENCHING_WATER = TagKey.create(
            Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "quenching_water")
        );

        /** Salt water / brine: slower than fresh water, still the cutting trait. */
        public static final TagKey<Fluid> QUENCHING_BRINE = TagKey.create(
            Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "quenching_brine")
        );

        /** Plant oils: slower cooling, skinning trait. */
        public static final TagKey<Fluid> QUENCHING_OIL = TagKey.create(
            Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "quenching_oil")
        );

        /** Animal fat / tallow: slowest cooling, skinning trait. */
        public static final TagKey<Fluid> QUENCHING_TALLOW = TagKey.create(
            Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "quenching_tallow")
        );

        private Fluids() {}
    }

    public static final class Entities
    {
        /**
         * Everything the tiered fishing net can catch. TFC's {@code #tfc:small_fish}
         * covers the 19 fish; the four shellfish critters are separate
         * {@code WaterAnimal} types and must be listed explicitly.
         */
        public static final TagKey<EntityType<?>> FISHING_NET_CATCHABLE = TagKey.create(
            Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "fishing_net_catchable")
        );

        /** Animals whose carcasses support ground and table butchering. */
        public static final TagKey<EntityType<?>> CARCASS_ANIMALS = TagKey.create(
            Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "carcass_animals")
        );

        /** Animals whose carcasses only store their resolved death drops. */
        public static final TagKey<EntityType<?>> LOOT_ONLY_CARCASS_ANIMALS = TagKey.create(
            Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "loot_only_carcass_animals")
        );

        private Entities() {}
    }

    private ModTags() {}
}
