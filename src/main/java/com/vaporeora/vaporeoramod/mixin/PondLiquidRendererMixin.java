package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.pond.PondWaterTint;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.util.Helpers;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LiquidBlockRenderer.class)
abstract class PondLiquidRendererMixin
{
    @Redirect(method = "tesselate", at = @At(value = "INVOKE", remap = false,
        target = "Lnet/neoforged/neoforge/client/extensions/common/IClientFluidTypeExtensions;getTintColor(Lnet/minecraft/world/level/material/FluidState;Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;)I"))
    private int vaporeora$tintPondWater(IClientFluidTypeExtensions renderer, FluidState fluid, BlockAndTintGetter region, BlockPos pos)
    {
        final int original = renderer.getTintColor(fluid, region, pos);
        final var level = region instanceof PondRenderChunkRegionAccessor accessor ? accessor.vaporeora$getLevel() : region;
        if (level instanceof PondWaterTint.ClientView view)
        {
            final int tint = view.pondTintAt(pos);
            if (tint != -1 && (Helpers.isFluid(fluid.getType(), TFCTags.Fluids.ANY_FRESH_WATER)
                || Helpers.isFluid(fluid.getType(), TFCTags.Fluids.SALT_WATER)))
            {
                return (original & 0xFF000000) | tint;
            }
        }
        return original;
    }
}
