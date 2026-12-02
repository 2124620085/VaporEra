package com.vaporeora.vaporeoramod.content.tool.treatment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * A clay layer on a tool edge.
 *
 * <p>The player coats the tool at an anvil, heats it to forging temperature and
 * quenches it. {@code quenched} then tells the anvil finish step that the edge
 * is ready for Sharpness (swords/knives) or Efficiency (other tools). The clay
 * type controls the enchantment level.</p>
 */
public record ClayCoating(ClayType type, boolean quenched)
{
    public enum ClayType implements StringRepresentable
    {
        CLAY("clay", 1),
        KAOLIN("kaolin", 2),
        FIRE_CLAY("fire_clay", 3);

        public static final Codec<ClayType> CODEC = StringRepresentable.fromEnum(ClayType::values);
        public static final StreamCodec<ByteBuf, ClayType> STREAM_CODEC =
            ByteBufCodecs.STRING_UTF8.map(ClayType::byName, ClayType::getSerializedName);

        private final String id;
        private final int level;

        ClayType(String id, int level)
        {
            this.id = id;
            this.level = level;
        }

        @Override
        public String getSerializedName()
        {
            return id;
        }

        public int level()
        {
            return level;
        }

        public String nameKey()
        {
            return "tooltip.vaporeora.tool.clay.type." + id;
        }

        public static ClayType byName(String name)
        {
            for (ClayType type : values())
            {
                if (type.id.equals(name))
                {
                    return type;
                }
            }
            return CLAY;
        }
    }

    public static final Codec<ClayCoating> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        ClayType.CODEC.fieldOf("type").forGetter(ClayCoating::type),
        Codec.BOOL.optionalFieldOf("quenched", false).forGetter(ClayCoating::quenched)
    ).apply(instance, ClayCoating::new));

    public static final StreamCodec<ByteBuf, ClayCoating> STREAM_CODEC = StreamCodec.composite(
        ClayType.STREAM_CODEC, ClayCoating::type,
        ByteBufCodecs.BOOL, ClayCoating::quenched,
        ClayCoating::new);

    public ClayCoating withQuenched()
    {
        return new ClayCoating(type, true);
    }
}
