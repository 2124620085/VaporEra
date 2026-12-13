package com.vaporeora.vaporeoramod.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Entity.class)
public interface PondFishWaterAccessor
{
    @Accessor("wasTouchingWater")
    void vaporeora$setInWater(boolean inWater);
}
