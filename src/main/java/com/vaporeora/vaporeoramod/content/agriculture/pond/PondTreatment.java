package com.vaporeora.vaporeoramod.content.agriculture.pond;

import com.vaporeora.vaporeoramod.Config;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

final class PondTreatment
{
    enum Stage
    {
        RAW, AERATING, AERATED, FLOCCULATING, FLOCCULATED, LIME_REACTING, CLAY_ADSORBING, CLAY_READY,
        GYPSUM_SETTLING, IMPURE, CHARCOAL_ADSORBING, NET_READY, LOW_P_CLEAN, LOW_K_CLEAN
    }

    enum Input
    {
        IRON(Stage.AERATED, Stage.FLOCCULATING, 2000, 1),
        LIME(Stage.FLOCCULATED, Stage.LIME_REACTING, 2000, 1),
        CLAY(Stage.FLOCCULATED, Stage.CLAY_ADSORBING, 2000, 4),
        GYPSUM(Stage.CLAY_READY, Stage.GYPSUM_SETTLING, 1000, 2),
        CHARCOAL(Stage.IMPURE, Stage.CHARCOAL_ADSORBING, 1000, 4),
        NET(Stage.NET_READY, null, 0, 1);

        final Stage requiredStage;
        final Stage nextStage;
        final int ticks;
        final int count;

        Input(Stage requiredStage, Stage nextStage, int ticks, int count)
        {
            this.requiredStage = requiredStage;
            this.nextStage = nextStage;
            this.ticks = ticks;
            this.count = count;
        }
    }

    Stage stage = Stage.RAW;
    private int air;
    private int interrupted;
    private int remaining;
    private boolean potassium;
    private final FluidTank reagents = new FluidTank(4000);

    boolean acceptReagent(FluidStack reagent)
    {
        return reagents.fill(reagent, FluidAction.SIMULATE) == reagent.getAmount()
            && reagents.fill(reagent, FluidAction.EXECUTE) == reagent.getAmount();
    }

    boolean inProgress()
    {
        return stage != Stage.RAW && stage != Stage.LOW_P_CLEAN && stage != Stage.LOW_K_CLEAN;
    }

    boolean aerate(int flow)
    {
        final int target = Config.ALGAE_POND_AERATION_TICKS.get();
        if (flow > 0)
        {
            interrupted = 0;
            air += Math.min(flow, target);
            stage = air >= target ? Stage.AERATED : Stage.AERATING;
            air = Math.min(air, target);
            return true;
        }
        if (stage != Stage.AERATING || interrupted >= 1000 && air <= target / 2) return false;
        interrupted++;
        if (interrupted > 1000 && (interrupted - 1000) % 4 == 0) air--;
        return true;
    }

    void debugClean(boolean lowK, PondWaterQuality quality)
    {
        remaining = 0;
        potassium = lowK;
        apply(Input.NET, quality);
    }

    void apply(Input input, PondWaterQuality quality)
    {
        if (input == Input.NET)
        {
            quality.turbidity = 0;
            stage = potassium ? Stage.LOW_K_CLEAN : Stage.LOW_P_CLEAN;
        }
        else
        {
            if (input == Input.CLAY) potassium = true;
            stage = input.nextStage;
            remaining = input.ticks;
        }
    }

    boolean advance(int ticks, PondWaterQuality quality)
    {
        if (remaining == 0) return false;
        remaining = Math.max(0, remaining - ticks);
        if (remaining > 0) return true;
        reagents.setFluid(FluidStack.EMPTY);
        switch (stage)
        {
            case FLOCCULATING ->
            {
                quality.turbidity = PondWaterQuality.limit(quality.turbidity + 30);
                quality.organic = PondWaterQuality.limit(quality.organic - 20);
                stage = Stage.FLOCCULATED;
            }
            case LIME_REACTING ->
            {
                quality.phosphorus = 0;
                quality.turbidity = PondWaterQuality.limit(quality.turbidity + 30);
                stage = Stage.IMPURE;
            }
            case CLAY_ADSORBING ->
            {
                quality.potassium = 0;
                quality.turbidity = PondWaterQuality.limit(quality.turbidity + 30);
                stage = Stage.CLAY_READY;
            }
            case GYPSUM_SETTLING ->
            {
                quality.turbidity = PondWaterQuality.limit(quality.turbidity + 10);
                stage = Stage.IMPURE;
            }
            case CHARCOAL_ADSORBING ->
            {
                quality.turbidity = PondWaterQuality.limit(quality.turbidity - 40);
                stage = Stage.NET_READY;
            }
            default -> { }
        }
        return true;
    }

    int progress()
    {
        return stage == Stage.AERATING
            ? (int) (100L * air / Config.ALGAE_POND_AERATION_TICKS.get())
            : (remaining + 19) / 20;
    }

    CompoundTag save()
    {
        final CompoundTag tag = new CompoundTag();
        tag.putString("Stage", stage.name());
        tag.putInt("Air", air);
        tag.putInt("Interrupted", interrupted);
        tag.putInt("Remaining", remaining);
        tag.putBoolean("Potassium", potassium);
        if (!reagents.isEmpty())
        {
            tag.putString("Reagent", BuiltInRegistries.FLUID.getKey(reagents.getFluid().getFluid()).toString());
            tag.putInt("ReagentAmount", reagents.getFluidAmount());
        }
        return tag;
    }

    static PondTreatment load(CompoundTag tag)
    {
        final PondTreatment treatment = new PondTreatment();
        for (Stage candidate : Stage.values())
        {
            if (candidate.name().equals(tag.getString("Stage"))) treatment.stage = candidate;
        }
        treatment.air = Mth.clamp(tag.getInt("Air"), 0, Config.ALGAE_POND_AERATION_TICKS.get());
        treatment.interrupted = Math.max(0, tag.getInt("Interrupted"));
        treatment.remaining = Mth.clamp(tag.getInt("Remaining"), 0, 2000);
        treatment.potassium = tag.getBoolean("Potassium");
        final ResourceLocation reagent = ResourceLocation.tryParse(tag.getString("Reagent"));
        if (reagent != null && treatment.remaining > 0
            && (treatment.stage == Stage.FLOCCULATING || treatment.stage == Stage.LIME_REACTING))
        {
            treatment.reagents.setFluid(new FluidStack(BuiltInRegistries.FLUID.get(reagent),
                Mth.clamp(tag.getInt("ReagentAmount"), 0, treatment.reagents.getCapacity())));
        }
        return treatment;
    }
}
