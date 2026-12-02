package com.vaporeora.vaporeoramod.content.food.canning;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.component.food.IFood;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/**
 * Everything stored on a filled can. The can item itself is not edible: it
 * only carries a mirrored TFC food component for the nutrition/trait tooltip.
 * Opening the can produces {@link #food} with the appropriate traits.
 *
 * <p>The safe window is NOT stored: storing an exact timestamp would make
 * otherwise identical cans fail to stack. Only the rounded {@link #cannedAt}
 * is stored; {@link #safeUntil()} derives the window from the frozen food's
 * remaining lifetime.</p>
 */
public record CanContents(
    ItemStack food,
    AcidClass acid,
    PackingLiquid liquid,
    boolean preDried,
    boolean sterilized,
    boolean vacuum,
    boolean sugared,
    boolean permanent,
    long cannedAt,
    Spoilage spoilage,
    CanMetal metal
)
{
    public static final Codec<CanContents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        ItemStack.OPTIONAL_CODEC.fieldOf("food").forGetter(CanContents::food),
        AcidClass.CODEC.fieldOf("acid").forGetter(CanContents::acid),
        PackingLiquid.CODEC.optionalFieldOf("liquid", PackingLiquid.NONE).forGetter(CanContents::liquid),
        Codec.BOOL.optionalFieldOf("pre_dried", false).forGetter(CanContents::preDried),
        Codec.BOOL.optionalFieldOf("sterilized", false).forGetter(CanContents::sterilized),
        Codec.BOOL.optionalFieldOf("vacuum", false).forGetter(CanContents::vacuum),
        Codec.BOOL.optionalFieldOf("sugared", false).forGetter(CanContents::sugared),
        Codec.BOOL.optionalFieldOf("permanent", false).forGetter(CanContents::permanent),
        Codec.LONG.fieldOf("canned_at").forGetter(CanContents::cannedAt),
        Spoilage.CODEC.optionalFieldOf("spoilage", Spoilage.NONE).forGetter(CanContents::spoilage),
        CanMetal.CODEC.optionalFieldOf("metal", CanMetal.TIN).forGetter(CanContents::metal)
    ).apply(instance, CanContents::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CanContents> STREAM_CODEC =
        StreamCodec.<RegistryFriendlyByteBuf, CanContents>of(
            (buf, value) ->
            {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, value.food);
                ByteBufCodecs.VAR_INT.encode(buf, value.acid.ordinal());
                ByteBufCodecs.VAR_INT.encode(buf, value.liquid.ordinal());
                ByteBufCodecs.BOOL.encode(buf, value.preDried);
                ByteBufCodecs.BOOL.encode(buf, value.sterilized);
                ByteBufCodecs.BOOL.encode(buf, value.vacuum);
                ByteBufCodecs.BOOL.encode(buf, value.sugared);
                ByteBufCodecs.BOOL.encode(buf, value.permanent);
                ByteBufCodecs.VAR_LONG.encode(buf, value.cannedAt);
                ByteBufCodecs.VAR_INT.encode(buf, value.spoilage.ordinal());
                ByteBufCodecs.VAR_INT.encode(buf, value.metal.ordinal());
            },
            buf -> new CanContents(
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                AcidClass.byOrdinal(ByteBufCodecs.VAR_INT.decode(buf)),
                PackingLiquid.byOrdinal(ByteBufCodecs.VAR_INT.decode(buf)),
                ByteBufCodecs.BOOL.decode(buf),
                ByteBufCodecs.BOOL.decode(buf),
                ByteBufCodecs.BOOL.decode(buf),
                ByteBufCodecs.BOOL.decode(buf),
                ByteBufCodecs.BOOL.decode(buf),
                ByteBufCodecs.VAR_LONG.decode(buf),
                Spoilage.byOrdinal(ByteBufCodecs.VAR_INT.decode(buf)),
                CanMetal.byOrdinal(ByteBufCodecs.VAR_INT.decode(buf))
            )
        );

    public boolean isEmpty()
    {
        return food.isEmpty();
    }

    /**
     * Derived from the frozen food's remaining lifetime at {@link #cannedAt}.
     * P2 will fold the sterilization / vacuum multipliers into this method.
     */
    public long safeUntil()
    {
        if (permanent)
        {
            return Long.MAX_VALUE;
        }
        final IFood foodData = FoodCapability.get(food);
        if (foodData == null)
        {
            return cannedAt;
        }
        final long remaining = Math.max(0L, foodData.getRottenDate() - cannedAt);
        // Sterilization / vacuum improve the un-perfect safe window before the
        // retort makes the can permanent.
        final double processMultiplier = sterilized
            ? 4.0d
            : (vacuum ? 2.0d : CanningHelper.SEALED_MULTIPLIER);
        return cannedAt + (long) (remaining * processMultiplier * liquid.safeMultiplier());
    }

    /**
     * @return the spoilage that should be shown at {@code now}. A can can be
     *         expired before its component has been materialized (for example,
     *         while it sits in a chest), so this is computed lazily.
     */
    public Spoilage spoilageAt(long now)
    {
        if (spoilage != Spoilage.NONE)
        {
            return spoilage;
        }
        if (!permanent && now > safeUntil())
        {
            return acid.botulismRisk() ? Spoilage.BOTULISM : Spoilage.BULGING;
        }
        return Spoilage.NONE;
    }

    public CanContents withSpoilage(Spoilage newSpoilage)
    {
        return new CanContents(food, acid, liquid, preDried, sterilized, vacuum, sugared, permanent,
            cannedAt, newSpoilage, metal);
    }

    /** Used by the retort in P2. */
    public CanContents withProcess(boolean newSterilized, boolean newVacuum, boolean newPermanent)
    {
        return new CanContents(food, acid, liquid, preDried, newSterilized, newVacuum, sugared, newPermanent,
            cannedAt, spoilage, metal);
    }

    public CanContents withFood(ItemStack newFood)
    {
        return new CanContents(newFood, acid, liquid, preDried, sterilized, vacuum, sugared, permanent,
            cannedAt, spoilage, metal);
    }

    public CanContents withPreDried(boolean newPreDried)
    {
        return new CanContents(food, acid, liquid, newPreDried, sterilized, vacuum, sugared, permanent,
            cannedAt, spoilage, metal);
    }

    /**
     * {@link ItemStack} does not override equals, so a record-generated equals
     * would compare the stored food by identity and prevent identical cans
     * from stacking. Compare the food by item + count + components instead.
     */
    @Override
    public boolean equals(Object obj)
    {
        if (this == obj)
        {
            return true;
        }
        if (!(obj instanceof CanContents that))
        {
            return false;
        }
        return food.getCount() == that.food.getCount()
            && ItemStack.isSameItemSameComponents(food, that.food)
            && acid == that.acid
            && liquid == that.liquid
            && preDried == that.preDried
            && sterilized == that.sterilized
            && vacuum == that.vacuum
            && sugared == that.sugared
            && permanent == that.permanent
            && cannedAt == that.cannedAt
            && spoilage == that.spoilage
            && metal == that.metal;
    }

    @Override
    public int hashCode()
    {
        int result = food.getItem().hashCode();
        result = 31 * result + food.getCount();
        result = 31 * result + Objects.hashCode(food.getComponents());
        result = 31 * result + acid.hashCode();
        result = 31 * result + liquid.hashCode();
        result = 31 * result + Boolean.hashCode(preDried);
        result = 31 * result + Boolean.hashCode(sterilized);
        result = 31 * result + Boolean.hashCode(vacuum);
        result = 31 * result + Boolean.hashCode(sugared);
        result = 31 * result + Boolean.hashCode(permanent);
        result = 31 * result + Long.hashCode(cannedAt);
        result = 31 * result + spoilage.hashCode();
        result = 31 * result + metal.hashCode();
        return result;
    }
}
