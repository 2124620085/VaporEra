package com.vaporeora.vaporeoramod.content;

import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerPartBlock;
import com.vaporeora.vaporeoramod.content.agriculture.pond.AlgaePondControllerBlockEntity;
import com.vaporeora.vaporeoramod.content.trade.TradeQualityHelper;
import com.vaporeora.vaporeoramod.vaporeora;
import java.util.List;
import net.dries007.tfc.common.entities.livestock.*;
import net.dries007.tfc.common.entities.livestock.camel.BactrianCamel;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = vaporeora.MODID)
public final class DebugToolItem extends Item
{
    public enum Action { FAMILIARITY, HARVEST, COMPOST_FAILURE, FISH_BATCH, ALGAE_GROWTH, POND_WATER }
    private final Action action;

    public DebugToolItem(Action action)
    {
        super(new Properties().stacksTo(1));
        this.action = action;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag)
    {
        lines.add(Component.translatable(getDescriptionId() + ".tip"));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void block(PlayerInteractEvent.RightClickBlock event)
    {
        if (!(event.getItemStack().getItem() instanceof DebugToolItem tool)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        var pos = event.getPos();
        var state = player.level().getBlockState(pos);
        if (state.getBlock() instanceof CompostTowerPartBlock) pos = CompostTowerPartBlock.owner(state, pos);
        var target = player.level().getBlockEntity(pos);
        boolean shift = player.isShiftKeyDown();
        String result = !player.isCreative() ? "仅创造模式可用" : switch (tool.action)
        {
            case COMPOST_FAILURE -> target instanceof CompostTowerBlockEntity tower ? tower.debugFailure(shift) : "请右键高温堆肥塔";
            case FISH_BATCH, ALGAE_GROWTH, POND_WATER -> target instanceof AlgaePondControllerBlockEntity pond
                ? pond.debugAction(tool.action, shift) : "请右键池塘控制器";
            default -> "请右键动物";
        };
        player.displayClientMessage(Component.literal(result), true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void animal(PlayerInteractEvent.EntityInteract event)
    {
        if (!(event.getItemStack().getItem() instanceof DebugToolItem tool)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        Player player = event.getEntity();
        if (!player.level().isClientSide) player.displayClientMessage(Component.literal(player.isCreative()
            ? tool.useAnimal(player, event.getTarget()) : "仅创造模式可用"), true);
    }

    private String useAnimal(Player player, Entity entity)
    {
        if (!(entity instanceof LivingEntity living) || !(entity instanceof TFCAnimalProperties animal)) return "请选择家畜或家禽";
        if (action == Action.FAMILIARITY)
        {
            float value = Mth.clamp(animal.getFamiliarity() + (player.isShiftKeyDown() ? -0.1F : 0.1F), 0F, 1F);
            animal.setFamiliarity(Math.round(value * 10000) / 10000F);
            return "好感度 " + Math.round(animal.getFamiliarity() * 100) + "%";
        }
        if (action != Action.HARVEST) return "请右键对应设施";
        ItemStack product;
        if (entity instanceof WoolyAnimal wool) product = wool.getWoolItem();
        else if (entity instanceof BactrianCamel camel) product = camel.getWoolItem();
        else if (entity instanceof DairyAnimal) product = new ItemStack(Items.MILK_BUCKET);
        else if (entity instanceof OviparousAnimal) product = new ItemStack(Items.EGG);
        else return "该动物没有可收割的奶、毛或蛋";
        TradeQualityHelper.apply(product, TradeQualityHelper.evaluate(living));
        String name = product.getHoverName().getString();
        player.getInventory().placeItemBackInInventory(product);
        return "已收割 " + name;
    }
}