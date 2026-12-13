package com.vaporeora.vaporeoramod.content.agriculture.pond;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.common.items.Food;
import net.dries007.tfc.common.items.TFCItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MobBucketItem;

import javax.annotation.Nullable;
import java.util.Locale;

public enum PondFishSpecies implements net.minecraft.util.StringRepresentable
{
    BLUEGILL(Food.BLUEGILL), CRAPPIE(Food.CRAPPIE), LAKE_TROUT(Food.LAKE_TROUT),
    LARGEMOUTH_BASS(Food.LARGEMOUTH_BASS), RAINBOW_TROUT(Food.RAINBOW_TROUT),
    SALMON(Food.SALMON), SMALLMOUTH_BASS(Food.SMALLMOUTH_BASS),
    NORTHERN_PIKE(Food.NORTHERN_PIKE), BURBOT(Food.BURBOT), ARCTIC_CHAR(Food.ARCTIC_CHAR),
    MUKSUN(Food.MUKSUN), TILAPIA(Food.TILAPIA), SPOTTED_GUDGEON(Food.SPOTTED_GUDGEON),
    PEACOCK_BASS(Food.PEACOCK_BASS), PACU(Food.PACU), RED_PIRANHA(Food.RED_PIRANHA),
    COD(Food.COD, true), TROPICAL_FISH(Food.TROPICAL_FISH, true), PUFFERFISH(null, true);

    private static final PondFishSpecies[] SPECIES = values();
    private final ResourceLocation entityId = ResourceLocation.fromNamespaceAndPath("tfc", name().toLowerCase(Locale.ROOT));
    private final Food food;
    private final boolean saltwater;

    PondFishSpecies(Food food)
    {
        this(food, false);
    }

    PondFishSpecies(@Nullable Food food, boolean saltwater)
    {
        this.food = food;
        this.saltwater = saltwater;
    }

    @Override
    public String getSerializedName() { return entityId.getPath(); }

    public ResourceLocation entityId() { return entityId; }
    public Component displayName() { return Component.translatable(entityId.toLanguageKey("entity")); }
    public Item meat() { return food == null ? Items.PUFFERFISH : TFCItems.FOOD.get(food).get(); }
    Item roe() { return ModItems.FISH_ROE.get(this).get(); }
    PondScan.Water water() { return saltwater ? PondScan.Water.SALT : PondScan.Water.FRESH; }

    enum Branch { FATTY, MAW, GENERALIST }

    Branch branch()
    {
        return switch (this)
        {
            case RAINBOW_TROUT, ARCTIC_CHAR, MUKSUN, PACU -> Branch.FATTY;
            case LAKE_TROUT, SALMON, BURBOT, COD -> Branch.GENERALIST;
            default -> Branch.MAW;
        };
    }

    double sizeMultiplier()
    {
        return switch (this)
        {
            case BLUEGILL, CRAPPIE, SPOTTED_GUDGEON, RED_PIRANHA, TROPICAL_FISH, PUFFERFISH -> Config.ALGAE_POND_FISH_SMALL_MULTIPLIER.get();
            case NORTHERN_PIKE, LAKE_TROUT, COD, SALMON, BURBOT -> Config.ALGAE_POND_FISH_LARGE_MULTIPLIER.get();
            default -> 1.0;
        };
    }

    int generationTicks()
    {
        if (Config.ALGAE_POND_FISH_FAST_TEST.get()) return 600;
        final int base = Config.ALGAE_POND_FISH_GENERATION_TICKS.get();
        return branch() == Branch.GENERALIST
            ? (int) Math.round(base * Config.ALGAE_POND_FISH_GENERALIST_GENERATION_MULTIPLIER.get()) : base;
    }

    @Nullable
    static PondFishSpecies fromItem(ItemStack stack)
    {
        if (stack.isEmpty()) return null;
        if (stack.getItem() instanceof MobBucketItem)
        {
            final ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (!id.getNamespace().equals("tfc") || !id.getPath().startsWith("bucket/")) return null;
            return fromId(id.withPath(id.getPath().substring("bucket/".length())).toString());
        }
        for (PondFishSpecies species : SPECIES)
        {
            if (stack.is(species.meat()) || stack.is(species.roe())) return species;
        }
        return null;
    }

    @Nullable
    static PondFishSpecies fromId(String id)
    {
        for (PondFishSpecies species : SPECIES)
        {
            if (species.entityId.toString().equals(id)) return species;
        }
        return null;
    }

    static Component displayName(int index)
    {
        return index >= 0 && index < SPECIES.length ? SPECIES[index].displayName() : Component.empty();
    }
}
