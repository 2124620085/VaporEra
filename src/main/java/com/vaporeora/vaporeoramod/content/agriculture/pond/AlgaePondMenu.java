package com.vaporeora.vaporeoramod.content.agriculture.pond;

import com.vaporeora.vaporeoramod.registry.ModMenus;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

public final class AlgaePondMenu extends AbstractContainerMenu
{
    enum Field
    {
        WATER, SOURCES, CONDITION, MODE, PHASE, MAT, MUD, N, P, K, ORGANIC, TURBIDITY,
        POPULATION, AGE, REPLACE, FLAGS, MAT_LAYERS, MUD_LAYERS, GROWTH, INOCULUM, TREATMENT, TREATMENT_PROGRESS,
        FISH_SPECIES, FISH_FROM_ROE, FISH_COUNT, FISH_CAPACITY, FISH_FEED, FISH_RATION, FISH_GENERATION, FISH_PROGRESS, FISH_EGGS, WATER_TINT, AREA, DEPTH
    }
    enum Phase
    {
        IDLE, PAUSED, GROWING, BLOOM, CLOUDY, DEPLETED, STARVED_P, STARVED_K, RICH_P, RICH_K, REPLACING,
        FISH_READY, FISH_CROWDED, FISH_MUD_FULL, FISH_HUNGRY, FISH_NURSERY, FISH_GROWING
    }

    private final AlgaePondControllerBlockEntity pond;
    private final SimpleContainerData data = new SimpleContainerData(Field.values().length);
    private long lastRefresh;

    public AlgaePondMenu(int id, Inventory inventory)
    {
        this(id, inventory, null);
    }

    AlgaePondMenu(int id, Inventory inventory, AlgaePondControllerBlockEntity pond)
    {
        super(ModMenus.ALGAE_POND.get(), id);
        this.pond = pond;
        addDataSlots(data);
        if (pond != null)
        {
            pond.writeStatus(this);
            lastRefresh = inventory.player.level().getGameTime();
        }
    }

    @Override
    public void broadcastChanges()
    {
        if (pond != null && !pond.isRemoved())
        {
            final long now = pond.getLevel().getGameTime();
            if (now - lastRefresh >= 10)
            {
                pond.writeStatus(this);
                lastRefresh = now;
            }
        }
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player)
    {
        return pond == null || !pond.isRemoved() && player.level() == pond.getLevel()
            && player.distanceToSqr(pond.getBlockPos().getCenter()) <= 64;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        return ItemStack.EMPTY;
    }

    void set(Field field, int value)
    {
        data.set(field.ordinal(), value);
    }

    private int get(Field field)
    {
        return data.get(field.ordinal());
    }

    public Component water() { return label("water", PondScan.Water.values()[get(Field.WATER)]); }
    public Component condition() { return label("condition", PondScan.Condition.values()[get(Field.CONDITION)]); }
    public Component mode() { return label("mode", AlgaePondControllerBlockEntity.Mode.values()[get(Field.MODE)]); }
    public int area() { return get(Field.AREA); }
    public int depth() { return get(Field.DEPTH); }
    public int sources() { return get(Field.SOURCES); }
    public int mat() { return get(Field.MAT); }
    public int mud() { return get(Field.MUD); }
    public int nitrogen() { return get(Field.N); }
    public int phosphorus() { return get(Field.P); }
    public int potassium() { return get(Field.K); }
    public int organic() { return get(Field.ORGANIC); }
    public int turbidity() { return get(Field.TURBIDITY); }
    public int population() { return get(Field.POPULATION); }
    public int ageSeconds() { return get(Field.AGE); }
    public int replacementSeconds() { return get(Field.REPLACE); }
    public int waterTint()
    {
        final int tint = get(Field.WATER_TINT);
        if (tint == 0) return 0;
        final int stage = switch (tint >> 4)
        {
            case 1 -> PondWaterTint.PHOSPHORUS;
            case 2 -> PondWaterTint.POTASSIUM;
            default -> PondWaterTint.GREEN;
        };
        return PondWaterTint.shade(stage, tint & 15);
    }

    public boolean nursery() { return (get(Field.FLAGS) & 2) != 0; }
    public boolean readyWater() { return get(Field.CONDITION) == PondScan.Condition.READY.ordinal(); }
    public boolean needsAsh() { return (get(Field.FLAGS) & 1) != 0; }
    public int matLayers() { return get(Field.MAT_LAYERS); }
    public int mudLayers() { return get(Field.MUD_LAYERS); }
    public double growthRate() { return get(Field.GROWTH) / 100.0; }
    public double inoculum() { return get(Field.INOCULUM) / 1000.0; }
    public boolean hasCulture() { return get(Field.MODE) != AlgaePondControllerBlockEntity.Mode.IDLE.ordinal(); }
    public boolean showsMud() { return get(Field.MODE) == AlgaePondControllerBlockEntity.Mode.BASIC.ordinal(); }
    public boolean showsQuality() { return sources() > 0; }
    public boolean isReplacing() { return replacementSeconds() > 0; }
    public boolean isBasic() { return get(Field.MODE) == AlgaePondControllerBlockEntity.Mode.BASIC.ordinal(); }
    public boolean isFish() { return get(Field.MODE) == AlgaePondControllerBlockEntity.Mode.FISH.ordinal(); }
    public Component fishSpecies() { return PondFishSpecies.displayName(get(Field.FISH_SPECIES)); }
    public Component fishOrigin()
    {
        return Component.translatable("gui.vaporeora.algae_pond.fish_origin_" + (get(Field.FISH_FROM_ROE) == 0 ? "adult" : "roe"));
    }
    public int fishCount() { return get(Field.FISH_COUNT); }
    public int fishCapacity() { return get(Field.FISH_CAPACITY); }
    public int fishFeed() { return get(Field.FISH_FEED); }
    public int fishRation() { return get(Field.FISH_RATION); }
    public int fishGeneration() { return get(Field.FISH_GENERATION); }
    public int fishGenerations() { return PondFishStock.GENERATIONS; }
    public int fishProgress() { return get(Field.FISH_PROGRESS); }
    public int fishEggs() { return get(Field.FISH_EGGS); }

    public boolean showsTreatment()
    {
        return get(Field.TREATMENT) != PondTreatment.Stage.RAW.ordinal()
            || !hasCulture() && !isReplacing() && get(Field.WATER) == PondScan.Water.FRESH.ordinal()
            && get(Field.CONDITION) == PondScan.Condition.READY.ordinal();
    }

    public Component treatment()
    {
        return treatmentLabel(PondTreatment.Stage.values()[get(Field.TREATMENT)], get(Field.TREATMENT_PROGRESS));
    }

    static Component treatmentLabel(PondTreatment.Stage stage, int progress)
    {
        return Component.translatable("gui.vaporeora.algae_pond.treatment." + name(stage), progress);
    }

    public Component phase()
    {
        final Phase phase = Phase.values()[get(Field.PHASE)];
        return switch (phase)
        {
            case BLOOM, CLOUDY, DEPLETED, RICH_P, RICH_K -> label("phase", phase);
            case REPLACING -> Component.translatable("message.vaporeora.algae_pond.replacing", replacementSeconds());
            case FISH_READY -> Component.translatable("gui.vaporeora.algae_pond.phase.fish_ready", fishCount() - PondFishStock.PARENTS);
            case IDLE, PAUSED, GROWING, FISH_CROWDED, FISH_MUD_FULL, FISH_HUNGRY, FISH_NURSERY, FISH_GROWING ->
                Component.translatable("gui.vaporeora.algae_pond.phase." + name(phase));
            case STARVED_P, STARVED_K -> deficiency(phase == Phase.STARVED_P);
        };
    }

    static Component label(String category, Enum<?> value)
    {
        return Component.translatable("message.vaporeora.algae_pond." + category + "." + name(value));
    }

    private static Component deficiency(boolean phosphorus)
    {
        return Component.translatable("message.vaporeora.algae_pond.deficiency." + (phosphorus ? "phosphorus" : "potassium"));
    }

    private static String name(Enum<?> value)
    {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
