package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.trade.TradeQualityHelper;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.items.TFCItems;
import net.dries007.tfc.common.recipes.RecipeHelpers;
import net.dries007.tfc.common.recipes.outputs.ExtraProductModifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Carry the sheepskin's quality onto the wool copy TFC gives to the player. */
@Mixin(ExtraProductModifier.class)
public abstract class SheepskinWoolQualityMixin
{
    @ModifyArg(method = "apply", at = @At(value = "INVOKE",
        target = "Lnet/neoforged/neoforge/items/ItemHandlerHelper;giveItemToPlayer(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)V"),
        index = 1, remap = false)
    private ItemStack vaporeora$inheritSheepskinQuality(ItemStack wool)
    {
        if (wool.is(TFCItems.WOOL.get()))
        {
            for (ItemStack input : RecipeHelpers.getCraftingInput())
            {
                if (input.is(ModTags.Items.SHEEPSKIN_HIDES))
                {
                    return TradeQualityHelper.inherit(input, wool);
                }
            }
        }
        return wool;
    }
}
