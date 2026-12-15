package com.vaporeora.vaporeoramod.client;

import com.vaporeora.vaporeoramod.content.converting.ConvertingFurnaceMenu;
import com.vaporeora.vaporeoramod.content.converting.ConvertingFurnaceStatus;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class ConvertingFurnaceScreen extends FurnaceScreen<ConvertingFurnaceMenu>
{
    public ConvertingFurnaceScreen(ConvertingFurnaceMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title, false);
    }

    @Override
    protected Readout readout()
    {
        var status = menu.getStatus();
        return new Readout(menu.getTemperature(), menu.getAirTier(), menu.getProgress(), menu.getRecipeTime(),
            status.translationKey(), status == ConvertingFurnaceStatus.RUNNING,
            status == ConvertingFurnaceStatus.IDLE, false, menu.isChamberFull());
    }
}
