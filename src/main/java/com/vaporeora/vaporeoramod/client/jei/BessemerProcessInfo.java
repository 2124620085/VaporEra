package com.vaporeora.vaporeoramod.client.jei;

import com.vaporeora.vaporeoramod.content.steelmaking.ConverterAlloyMode;
import net.dries007.tfc.util.Metal;

public record BessemerProcessInfo(Stage stage)
{
    public enum Stage
    {
        WROUGHT("wrought", Metal.WROUGHT_IRON, null),
        STEEL("steel", Metal.STEEL, null),
        CAST_IRON("cast_iron", Metal.CAST_IRON, null),
        BLACK_STEEL("black", Metal.WEAK_STEEL, ConverterAlloyMode.BLACK),
        BLUE_STEEL("blue", Metal.WEAK_BLUE_STEEL, ConverterAlloyMode.BLUE),
        RED_STEEL("red", Metal.WEAK_RED_STEEL, ConverterAlloyMode.RED);

        private final String id;
        private final Metal exampleOutput;
        private final ConverterAlloyMode alloyMode;

        Stage(String id, Metal exampleOutput, ConverterAlloyMode alloyMode)
        {
            this.id = id;
            this.exampleOutput = exampleOutput;
            this.alloyMode = alloyMode;
        }

        public String id()
        {
            return id;
        }

        public boolean isBlowing()
        {
            return this.alloyMode == null;
        }

        public Metal exampleOutput()
        {
            return exampleOutput;
        }

        public ConverterAlloyMode alloyMode()
        {
            return alloyMode;
        }
    }
}
