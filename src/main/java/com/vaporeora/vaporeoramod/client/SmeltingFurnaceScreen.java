package com.vaporeora.vaporeoramod.client;

import com.vaporeora.vaporeoramod.content.smelting.SmeltingFurnaceMenu;
import com.vaporeora.vaporeoramod.content.smelting.SmeltingFurnaceStatus;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class SmeltingFurnaceScreen extends FurnaceScreen<SmeltingFurnaceMenu>
{
    public SmeltingFurnaceScreen(SmeltingFurnaceMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title, true);
    }

    @Override
    protected Readout readout()
    {
        var status = menu.getStatus();
        return new Readout(menu.getTemperature(), menu.getAirTier(), menu.getProgress(), menu.getRecipeTime(),
            status.translationKey(), status == SmeltingFurnaceStatus.RUNNING,
            status == SmeltingFurnaceStatus.IDLE, menu.isRecycling(), false);
    }
}
