package com.vaporeora.vaporeoramod.content.animal.environment;

import java.util.HashMap;
import java.util.Map;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

@EventBusSubscriber(modid = "vaporeora")
final class AnimalThermalProfiles extends SimpleJsonResourceReloadListener
{
    record Profile(boolean coldEnabled, boolean heatEnabled, float comfortMin, float comfortMax, float coldRange, float heatRange)
    {
        static final Codec<Profile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("cold_enabled", true).forGetter(Profile::coldEnabled),
            Codec.BOOL.optionalFieldOf("heat_enabled", true).forGetter(Profile::heatEnabled),
            Codec.floatRange(-100, 100).optionalFieldOf("comfort_min_c", 0f).forGetter(Profile::comfortMin),
            Codec.floatRange(-100, 100).optionalFieldOf("comfort_max_c", 28f).forGetter(Profile::comfortMax),
            Codec.floatRange(1, 100).optionalFieldOf("cold_range_c", 15f).forGetter(Profile::coldRange),
            Codec.floatRange(1, 100).optionalFieldOf("heat_range_c", 15f).forGetter(Profile::heatRange)
        ).apply(instance, Profile::new));
    }

    private static final Profile DEFAULT = new Profile(true, true, 0, 28, 15, 15);
    private static volatile Map<ResourceLocation, Profile> profiles = Map.of();

    private AnimalThermalProfiles()
    {
        super(new Gson(), "animal_environment");
    }

    static Profile get(Mob mob)
    {
        return profiles.getOrDefault(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()), DEFAULT);
    }

    @SubscribeEvent
    public static void register(AddReloadListenerEvent event)
    {
        event.addListener(new AnimalThermalProfiles());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager manager, ProfilerFiller profiler)
    {
        final Map<ResourceLocation, Profile> loaded = new HashMap<>();
        resources.forEach((id, json) -> Profile.CODEC.parse(JsonOps.INSTANCE, json)
            .resultOrPartial(error -> LogUtils.getLogger().error("Invalid animal environment profile {}: {}", id, error))
            .filter(profile -> profile.comfortMin() < profile.comfortMax())
            .ifPresent(profile -> loaded.put(id, profile)));
        profiles = Map.copyOf(loaded);
    }
}
