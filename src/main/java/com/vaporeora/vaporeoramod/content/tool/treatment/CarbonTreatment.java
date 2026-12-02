package com.vaporeora.vaporeoramod.content.tool.treatment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * Progress of the iron/steel carburizing line.
 *
 * <p>{@code CARBURIZED} means the anvil carburizing step is done and Unbreaking I
 * has been applied. A forging-temperature quench moves it to {@code HARDENED}.
 * Each 210-480 C quench after that adds one temper level and one Unbreaking
 * level. Once the enchantment reaches its cap the state becomes
 * {@code COMPLETE}, which no longer blocks the knife trait quench.</p>
 */
public record CarbonTreatment(Stage stage, int tempers)
{
    public enum Stage implements StringRepresentable
    {
        CARBURIZED("carburized"),
        HARDENED("hardened"),
        COMPLETE("complete");

        public static final Codec<Stage> CODEC = StringRepresentable.fromEnum(Stage::values);
        public static final StreamCodec<ByteBuf, Stage> STREAM_CODEC =
            ByteBufCodecs.STRING_UTF8.map(Stage::byName, Stage::getSerializedName);

        private final String id;

        Stage(String id)
        {
            this.id = id;
        }

        @Override
        public String getSerializedName()
        {
            return id;
        }

        public static Stage byName(String name)
        {
            for (Stage stage : values())
            {
                if (stage.id.equals(name))
                {
                    return stage;
                }
            }
            return CARBURIZED;
        }
    }

    public static final Codec<CarbonTreatment> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Stage.CODEC.fieldOf("stage").forGetter(CarbonTreatment::stage),
        Codec.INT.optionalFieldOf("tempers", 0).forGetter(CarbonTreatment::tempers)
    ).apply(instance, CarbonTreatment::new));

    public static final StreamCodec<ByteBuf, CarbonTreatment> STREAM_CODEC = StreamCodec.composite(
        Stage.STREAM_CODEC, CarbonTreatment::stage,
        ByteBufCodecs.VAR_INT, CarbonTreatment::tempers,
        CarbonTreatment::new);

    public CarbonTreatment withStage(Stage newStage)
    {
        return new CarbonTreatment(newStage, tempers);
    }

    public CarbonTreatment tempered()
    {
        return new CarbonTreatment(stage, tempers + 1);
    }

    public boolean active()
    {
        return stage != Stage.COMPLETE;
    }
}
