package com.vaporeora.vaporeoramod.content.animal.environment;

import com.vaporeora.vaporeoramod.Config;
import java.util.Map;
import java.util.WeakHashMap;
import net.dries007.tfc.common.entities.livestock.Age;
import net.dries007.tfc.common.entities.livestock.ProducingMammal;
import net.dries007.tfc.common.entities.livestock.TFCAnimalProperties;
import net.dries007.tfc.util.calendar.Calendars;
import net.dries007.tfc.util.calendar.ICalendar;
import net.dries007.tfc.util.climate.Climate;
import net.dries007.tfc.util.tracker.WeatherHelpers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = "vaporeora")
public final class AnimalEnvironmentEvents
{
    static final int INTERVAL = 20;
    static final float SLIGHT = 0.15f;
    static final float HUDDLE = 0.4f;
    static final float WET = 0.5f;
    private static final int DAY = ICalendar.CALENDAR_TICKS_IN_DAY;
    private static final String DATA = "vaporeora:animal_environment";
    private static final ResourceKey<DamageType> EXTREME_COLD = ResourceKey.create(Registries.DAMAGE_TYPE, id("vaporeora", "extreme_cold"));
    private static final ResourceKey<DamageType> EXTREME_HEAT = ResourceKey.create(Registries.DAMAGE_TYPE, id("vaporeora", "extreme_heat"));
    private static final TagKey<EntityType<?>> RESISTANT = TagKey.create(Registries.ENTITY_TYPE, id("vaporeora", "cold_resistant_animals"));
    private static final TagKey<EntityType<?>> PETS = TagKey.create(Registries.ENTITY_TYPE, id("tfc", "pets"));
    // Server-thread-only cache. Values must not retain the entity or its level.
    private static final Map<Mob, AnimalEnvironmentSample> SAMPLES = new WeakHashMap<>();

    private AnimalEnvironmentEvents() {}

    @SubscribeEvent
    public static void tick(EntityTickEvent.Post event)
    {
        if (!(event.getEntity() instanceof Mob mob) || !(mob instanceof TFCAnimalProperties animal)
            || !(mob.level() instanceof ServerLevel level) || !mob.isAlive()) return;

        final long now = level.getGameTime();
        if (Math.floorMod(now + mob.getId(), INTERVAL) != 0) return;
        final var profile = AnimalThermalProfiles.get(mob);
        final boolean coldEnabled = coldEnabled(mob);
        final boolean heatEnabled = heatEnabled(mob);
        if (!coldEnabled && !heatEnabled)
        {
            final var old = SAMPLES.remove(mob);
            if (old != null) AnimalEnvironmentBehavior.clear(mob, old);
            mob.getPersistentData().remove(DATA);
            return;
        }

        final var sample = SAMPLES.computeIfAbsent(mob, ignored -> new AnimalEnvironmentSample());
        final CompoundTag data = mob.getPersistentData();
        final CompoundTag state = data.getCompound(DATA);
        final ICalendar calendar = Calendars.get(level);
        final long calendarTick = calendar.getCalendarTicks();
        // A gap means the animal may have been unloaded or the server calendar was advanced.
        final boolean consecutive = sample.gameTick == now - INTERVAL && sample.dimension == level.dimension();
        final long delta = consecutive ? calendarTick - sample.calendarTick : 0;
        final long expected = calendar.getCalendarTickFromOffset(INTERVAL) - calendarTick;
        final long elapsed = delta > 0 && delta <= expected + 1 ? delta : 0;
        sample.gameTick = now;
        sample.calendarTick = calendarTick;
        sample.dimension = level.dimension();

        final BlockPos pos = mob.blockPosition();
        final boolean pet = mob.getType().is(PETS);
        final boolean greenhouse = Config.ANIMAL_ALLOW_GREENHOUSE.get();
        final float air = greenhouse ? Climate.getInstantTemperature(level, pos) : Climate.get(level).getInstantTemperature(level, pos);
        final var equipment = AnimalClimateEquipment.at(level, pos, AnimalClimateEquipment.nearby(level, pos, 0, 0));
        sample.cover = AnimalShelter.cover(level, mob, pet);
        final boolean wetOutdoors = !sample.cover.roof() && level.dimensionType().hasSkyLight();
        final Biome.Precipitation precipitation = wetOutdoors ? WeatherHelpers.getPrecipitationAt(level, pos,
            level.isRaining() ? level.getBiome(pos).value().getPrecipitationAt(pos) : Biome.Precipitation.NONE) : Biome.Precipitation.NONE;

        final float wet = state.getFloat("wetness");
        final float oldCold = state.getFloat("coldStress");
        final float oldHeat = state.getFloat("heatStress");
        final boolean sheared = isShearedSheep(mob);
        final float coldMin = profile.comfortMin() + (sheared ? 5 : 0);
        final float heatMax = profile.comfortMax() + (sheared ? 3 : 0);
        final long day = calendar.getTotalCalendarDays();
        sample.heatWave = heatEnabled && Config.ANIMAL_HEAT_WAVES.get()
            ? AnimalHeat.heatWave(level, day, Climate.get(level).getInstantTemperature(level, pos)) : 0;
        sample.heatAir = air + sample.heatWave;
        final boolean scanCold = coldEnabled && (air < coldMin + 6 || oldCold > SLIGHT);
        final boolean scanHeat = heatEnabled && (air + sample.heatWave > heatMax - 8 || oldHeat > SLIGHT);
        if (scanCold || scanHeat)
        {
            final boolean petSources = pet && scanCold && !scanHeat;
            if (!consecutive || sample.comfortOrigin == null || now >= sample.nextComfortScan
                || sample.comfortOrigin.distSqr(pos) >= 4 || sample.petComfortScan != petSources)
            {
                sample.comfort = AnimalShelter.comfort(level, mob, petSources);
                sample.petComfortScan = petSources;
                sample.comfortOrigin = pos;
                sample.nextComfortScan = now + 100;
            }
        }
        else
        {
            sample.comfort = AnimalShelter.Comfort.NONE;
            sample.comfortOrigin = null;
        }

        sample.heatExposure = heatEnabled ? AnimalHeat.exposure(level, mob, pos, equipment) : null;
        final boolean immersed = mob.isInWater() || sample.heatExposure != null && sample.heatExposure.water().immersed();
        sample.wetness = Mth.clamp(wet + (immersed ? 0.18f : precipitation == Biome.Precipitation.RAIN
            ? 0.035f : sample.cover.roof() || sample.comfort.warmth() > 0 ? -0.035f : -0.015f), 0, 1);
        sample.humidity = heatEnabled && Config.ANIMAL_HEAT_HUMIDITY.get()
            ? precipitation == Biome.Precipitation.RAIN ? 1 : Mth.clamp((Climate.getAverageRainfall(level, pos) - 100) / 400, 0, 1)
            : 0;
        float heatTarget = 0;
        float coldTarget = 0;
        float heatTemperature = air;
        float coldTemperature = air;
        sample.tankCooling = 0;
        if (heatEnabled)
        {
            heatTemperature = AnimalHeat.feltTemperature(level, pos, sample.heatExposure, air + sample.heatWave,
                sample.wetness, sample.humidity, sample.comfort.warmth());
            sample.tankCooling = -equipment.adjustment(heatTemperature);
            heatTemperature -= sample.tankCooling;
            heatTarget = Mth.clamp((heatTemperature - heatMax) / profile.heatRange(), 0, 1);
        }
        if (coldEnabled)
        {
            final BlockPos groundPos = BlockPos.containing(mob.getX(), mob.getY() - 0.01, mob.getZ());
            final var ground = level.getBlockState(groundPos);
            final float snowPenalty = (precipitation == Biome.Precipitation.SNOW ? 2 : 0)
                + (WeatherHelpers.isSnow(ground) || WeatherHelpers.isIce(ground) ? 2 : 0);
            final float warmth = Math.min(15, sample.cover.warmth() + sample.comfort.warmth());
            coldTemperature = air + warmth - sample.wetness * Config.ANIMAL_WET_PENALTY.get().floatValue() - snowPenalty;
            coldTemperature += equipment.adjustment(coldTemperature);
            final Age ageType = animal.getAgeType();
            final float age = ageType == Age.CHILD ? 1.5f : ageType == Age.OLD ? 1.25f : 1;
            coldTarget = Mth.clamp((coldMin - coldTemperature) / profile.coldRange() * age * (animal.isHungry() ? 1.15f : 1), 0, 1);
        }
        final Thermals cold = updateThermals(state, false, coldEnabled, oldCold, coldTarget, elapsed, Config.ANIMAL_EXTREME_DAYS.get());
        final Thermals heat = updateThermals(state, true, heatEnabled, oldHeat, heatTarget, elapsed, Config.ANIMAL_HEAT_EXTREME_DAYS.get());
        sample.heatDominant = heatEnabled && (!coldEnabled || heat.stress() > cold.stress()
            || cold.stress() <= SLIGHT && heat.stress() == cold.stress() && air >= heatMax - 5);
        final Thermals dominant = sample.heatDominant ? heat : cold;
        sample.stress = dominant.stress();
        sample.stage = dominant.stage();
        sample.effectiveTemperature = sample.heatDominant ? heatTemperature : coldTemperature;
        state.putFloat("wetness", sample.wetness);

        final long previousDay = state.contains("lastDay") ? state.getLong("lastDay") : day;
        state.putLong("lastDay", day);
        data.put(DATA, state);
        final boolean newDay = elapsed > 0 && day > previousDay;
        if (newDay && sample.stage > 0)
        {
            final float current = animal.getFamiliarity();
            final float floor = Config.ANIMAL_FAMILIARITY_FLOOR.get().floatValue();
            final float loss = sample.stress * 0.02f * (sample.stage == 3 ? 2 : sample.stage == 2 ? 1.5f : 1);
            if (current > floor)
            {
                // Keep TFC's separate last-fed/familiarity decay clock intact.
                mob.getEntityData().set(animal.animalData().familiarity(), Math.max(floor, current - loss));
            }
        }
        if (sample.stage == 3 && elapsed > 0 && (newDay || dominant.enteredExtreme()))
        {
            final boolean hot = sample.heatDominant;
            final String rollKey = hot ? "lastHeatDeathRollDay" : "lastDeathRollDay";
            final boolean newRoll = !state.contains(rollKey) || day > state.getLong(rollKey);
            if (newRoll) state.putLong(rollKey, day);
            if (newRoll && (hot ? Config.ANIMAL_HEAT_DEATH.get() : Config.ANIMAL_EXTREME_DEATH.get())
                && (!pet || Config.ANIMAL_PET_DEATH.get())
                && mob.getRandom().nextDouble() < (hot ? Config.ANIMAL_HEAT_DEATH_CHANCE.get() : Config.ANIMAL_DEATH_CHANCE.get()))
            {
                mob.hurt(level.damageSources().source(hot ? EXTREME_HEAT : EXTREME_COLD), 1000);
                if (!mob.isAlive()) return;
            }
        }
        AnimalEnvironmentBehavior.update(level, mob, sample, now);
    }

    private record Thermals(float stress, int stage, boolean enteredExtreme) {}

    private static Thermals updateThermals(CompoundTag state, boolean heat, boolean enabled, float before, float target, long elapsed, int extremeDays)
    {
        final String stressKey = heat ? "heatStress" : "coldStress";
        final String severeKey = heat ? "severeHeatTicks" : "severeTicks";
        final String extremeKey = heat ? "extremeHeatTicks" : "extremeTicks";
        if (!enabled)
        {
            state.remove(stressKey);
            state.remove(severeKey);
            state.remove(extremeKey);
            return new Thermals(0, 0, false);
        }
        float stress = Mth.lerp(target > before ? 0.055f : 0.10f, before, target);
        if (Math.abs(target - stress) < 0.001f) stress = target;
        final long severe = duration(state.getLong(severeKey), elapsed, before, stress, 0.5f, DAY);
        final long limit = (long) DAY * extremeDays;
        final long oldExtreme = state.getLong(extremeKey);
        final long extreme = duration(oldExtreme, elapsed, before, stress, 0.9f, limit);
        state.putFloat(stressKey, stress);
        state.putLong(severeKey, severe);
        state.putLong(extremeKey, extreme);
        return new Thermals(stress, extreme >= limit ? 3 : severe >= DAY ? 2 : stress > SLIGHT ? 1 : 0, oldExtreme < limit && extreme >= limit);
    }

    private static long duration(long progress, long elapsed, float before, float after, float threshold, long cap)
    {
        if (after < threshold) return 0;
        return Math.min(cap, progress + (before >= threshold ? elapsed : 0));
    }

    @SubscribeEvent
    public static void inspect(PlayerInteractEvent.EntityInteract event)
    {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()
            || !(event.getEntity() instanceof ServerPlayer player) || !(event.getTarget() instanceof Mob mob)
            || !Config.ANIMAL_ENVIRONMENT.get() || !(mob instanceof TFCAnimalProperties)) return;
        final var sample = SAMPLES.get(mob);
        if (mob.getType().is(RESISTANT) && !heatEnabled(mob))
        {
            player.displayClientMessage(Component.translatable("vaporeora.animal_environment.resistant"), true);
            return;
        }
        if (sample == null) return;
        if (sample.heatDominant)
        {
            final String stage = switch (sample.stage)
            {
                case 3 -> "extreme_heat";
                case 2 -> "severe_heat";
                case 1 -> "hot";
                default -> "comfortable";
            };
            final var exposure = sample.heatExposure;
            player.displayClientMessage(Component.translatable("vaporeora.animal_environment.heat_report",
                Component.translatable("vaporeora.animal_environment." + stage), Math.round(sample.effectiveTemperature),
                Math.round(exposure.shade() * 100), Component.translatable("vaporeora.animal_environment." + exposure.water().translation),
                Math.round(exposure.facility() + exposure.ventilation() + Math.max(0, sample.tankCooling)), Math.round(sample.humidity * 100), Math.round(sample.heatWave)), true);
            return;
        }
        final String state = switch (sample.stage)
        {
            case 3 -> "extreme";
            case 2 -> "severe";
            case 1 -> "cold";
            default -> "comfortable";
        };
        final String cover = sample.comfort.comfortable() ? "pet_comfort" : sample.cover.insulation() > 0 ? "insulated"
            : sample.cover.roof() ? "roof" : sample.cover.bedding() != null ? "bedding" : "exposed";
        player.displayClientMessage(Component.translatable("vaporeora.animal_environment.report",
            Component.translatable("vaporeora.animal_environment." + state), Math.round(sample.effectiveTemperature),
            Math.round(sample.wetness * 100), Component.translatable("vaporeora.animal_environment." + cover),
            Math.round(sample.cover.insulation() * 100)), true);
    }

    public static long productionDelay(Mob mob, long baseCooldown)
    {
        if (!(mob.level() instanceof ServerLevel) || baseCooldown <= 0 || !Config.ANIMAL_ENVIRONMENT.get()) return 0;
        final var sample = SAMPLES.get(mob);
        if (sample == null || sample.stress <= SLIGHT) return 0;
        if (sample.heatDominant ? !heatEnabled(mob) : !coldEnabled(mob)) return 0;
        final float factor = sample.stage >= 2 ? 1.5f : 1;
        return Math.round(baseCooldown * Math.min(1, sample.stress * factor * Config.ANIMAL_PRODUCT_MULTIPLIER.get()));
    }

    static AnimalEnvironmentSample sample(Mob mob)
    {
        return SAMPLES.get(mob);
    }

    static boolean coldEnabled(Mob mob)
    {
        return Config.ANIMAL_ENVIRONMENT.get() && !mob.getType().is(RESISTANT) && AnimalThermalProfiles.get(mob).coldEnabled();
    }

    private static boolean heatEnabled(Mob mob)
    {
        return Config.ANIMAL_ENVIRONMENT.get() && Config.ANIMAL_HEAT_ENABLED.get() && AnimalThermalProfiles.get(mob).heatEnabled();
    }

    public static boolean heatBlocksMating(Mob mob)
    {
        if (!(mob.level() instanceof ServerLevel) || !heatEnabled(mob) || !Config.ANIMAL_HEAT_BREEDING.get()) return false;
        final var sample = SAMPLES.get(mob);
        return sample != null && sample.heatDominant && sample.stage >= 2;
    }

    private static boolean isShearedSheep(Mob mob)
    {
        return mob.getType() == BuiltInRegistries.ENTITY_TYPE.get(id("tfc", "sheep"))
            && mob instanceof ProducingMammal woolly && woolly.getProducedTick() > 0 && woolly.getProductsCooldown() > 0;
    }

    private static ResourceLocation id(String namespace, String path)
    {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }
}
