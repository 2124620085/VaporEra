package com.vaporeora.vaporeoramod.content.animal;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * The mutually exclusive quench traits a knife can carry.
 *
 * <p>The fluid-to-trait mapping lives in {@link KnifeQuenchMedium}, so several
 * fluids can share a trait at different cooling speeds, and a future trait can
 * use its own fluid tag. Adding a trait needs a new enum constant here, a new
 * {@code KnifeQuenchMedium} entry, and the language keys; the butchering code
 * can then read {@link KnifeTraits#get(net.minecraft.world.item.ItemStack)}.</p>
 */
public enum KnifeTrait implements StringRepresentable
{
    NONE("none", ChatFormatting.GRAY),
    SKINNING("skinning", ChatFormatting.GREEN),
    CUTTING("cutting", ChatFormatting.RED);

    public static final Codec<KnifeTrait> CODEC = StringRepresentable.fromEnum(KnifeTrait::values);
    public static final StreamCodec<ByteBuf, KnifeTrait> STREAM_CODEC =
        ByteBufCodecs.STRING_UTF8.map(KnifeTrait::byName, KnifeTrait::getSerializedName);

    private final String id;
    private final ChatFormatting color;

    KnifeTrait(String id, ChatFormatting color)
    {
        this.id = id;
        this.color = color;
    }

    @Override
    public String getSerializedName()
    {
        return id;
    }

    public ChatFormatting color()
    {
        return color;
    }

    public boolean isQuenched()
    {
        return this != NONE;
    }

    public String tooltipKey()
    {
        return "tooltip.vaporeora.knife_trait." + id;
    }

    /** Short name used in action-bar feedback, without the "quenched:" prefix. */
    public String nameKey()
    {
        return "knife_trait.vaporeora." + id;
    }

    public String descriptionKey()
    {
        return "tooltip.vaporeora.knife_trait." + id + ".desc";
    }

    public static KnifeTrait byName(String name)
    {
        for (KnifeTrait trait : values())
        {
            if (trait.id.equals(name))
            {
                return trait;
            }
        }
        return NONE;
    }
}
