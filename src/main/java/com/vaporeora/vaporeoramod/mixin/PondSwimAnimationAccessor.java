package com.vaporeora.vaporeoramod.mixin;

import net.minecraft.world.entity.WalkAnimationState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WalkAnimationState.class)
public interface PondSwimAnimationAccessor
{
    @Accessor("position")
    void vaporeora$setSwimPosition(float position);
}
