package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.breath.BreathManager;
import net.dries007.tfc.common.player.IPlayerInfo;
import net.dries007.tfc.util.data.Drinkable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blocks drinking directly from a water block when the oxygen rules forbid it.
 * Jug/bottle drinking is handled by the RightClickItem event instead.
 */
@Mixin(Drinkable.class)
public abstract class DrinkableMixin
{
    @Inject(method = "doDrink", at = @At("HEAD"), cancellable = true)
    private static void vaporeora$restrictDrink(Level level, Player player, BlockState state, BlockPos pos,
        IPlayerInfo info, Drinkable drinkable, CallbackInfo ci)
    {
        if (player instanceof ServerPlayer serverPlayer && !BreathManager.canConsume(serverPlayer))
        {
            ci.cancel();
        }
    }
}
