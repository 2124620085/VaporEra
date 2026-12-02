package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseArea;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseManager;
import net.dries007.tfc.common.blocks.crop.PickableClimbingCropBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Climbing pickable crops (e.g. beans) have their own harvest method; apply
 * the same electric greenhouse yield multiplier as {@link PickableCropYieldMixin}.
 */
@Mixin(PickableClimbingCropBlock.class)
public abstract class PickableClimbingCropYieldMixin
{
    @ModifyVariable(method = "useItemOn", at = @At("STORE"), name = "yield")
    private float vaporeora$electricYield(
        float yield,
        ItemStack stack,
        BlockState state,
        Level level,
        BlockPos pos,
        Player player,
        InteractionHand hand,
        BlockHitResult hitResult
    )
    {
        final GreenhouseArea area = GreenhouseManager.get(level).areaAtNearby(pos);
        if (area == null || !area.effects().hasElectricBoost())
        {
            return yield;
        }
        return (float) (yield * area.effects().yieldMultiplier());
    }
}
