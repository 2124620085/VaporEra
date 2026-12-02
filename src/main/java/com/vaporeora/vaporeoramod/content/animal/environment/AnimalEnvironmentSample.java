package com.vaporeora.vaporeoramod.content.animal.environment;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.level.Level;

final class AnimalEnvironmentSample
{
    long gameTick = Long.MIN_VALUE;
    long calendarTick;
    ResourceKey<Level> dimension;
    long nextComfortScan;
    BlockPos comfortOrigin;
    AnimalShelter.Comfort comfort = AnimalShelter.Comfort.NONE;
    AnimalShelter.Cover cover;
    AnimalHeat.Exposure heatExposure;
    float tankCooling;
    float heatAir;
    boolean heatDominant;
    boolean petComfortScan;
    float humidity;
    float heatWave;
    BlockPos coolingTarget;
    long nextCoolingSearch;
    boolean seekingCooling;
    float stress;
    float wetness;
    float effectiveTemperature;
    int stage;
    long nextRestlessMove;
    long groupExpiry;
    BlockPos groupTarget;
    WalkTarget ownedTarget;
}
