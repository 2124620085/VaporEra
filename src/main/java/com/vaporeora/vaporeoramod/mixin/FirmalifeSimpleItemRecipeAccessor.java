package com.vaporeora.vaporeoramod.mixin;

import com.eerussianguy.firmalife.common.blockentities.SimpleItemRecipeBlockEntity;
import net.dries007.tfc.common.recipes.ItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Access to Firmalife's cached drying recipe for the 果脯 compatibility. */
@Mixin(SimpleItemRecipeBlockEntity.class)
public interface FirmalifeSimpleItemRecipeAccessor
{
    @Accessor("cachedRecipe")
    ItemRecipe vaporeora$getCachedRecipe();

    @Accessor("cachedRecipe")
    void vaporeora$setCachedRecipe(ItemRecipe recipe);
}
