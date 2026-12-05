package com.vaporeora.vaporeoramod.content.trade;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.stats.Stats;

public final class WootzCityMapItem extends Item
{
    private static final String USED_KEY = "vaporeora:used_wootz_city_map";
    private static final TagKey<Structure> TARGET = TagKey.create(Registries.STRUCTURE,
        ResourceLocation.fromNamespaceAndPath("vaporeora", "wootz_city_map_target"));

    public WootzCityMapItem(Properties properties) { super(properties); }

    static boolean hasUsed(Player player)
    {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(USED_KEY);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)
    {
        final var blank = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) return InteractionResultHolder.sidedSuccess(blank, true);
        final var target = level.dimension() == Level.OVERWORLD
            ? server.findNearestMapStructure(TARGET, player.blockPosition(), 100, false) : null;
        if (target == null)
        {
            player.displayClientMessage(Component.translatable("trade.vaporeora.post.map_missing"), true);
            return InteractionResultHolder.fail(blank);
        }
        final var map = MapItem.create(server, target.getX(), target.getZ(), (byte) 2, true, true);
        MapItem.renderBiomePreviewMap(server, map);
        net.minecraft.world.level.saveddata.maps.MapItemSavedData.addTargetDecoration(map, target, "+",
            MapDecorationTypes.RED_X);
        map.set(DataComponents.ITEM_NAME, getDescription());
        final var persistent = player.getPersistentData();
        final var data = persistent.getCompound(Player.PERSISTED_NBT_TAG);
        data.putBoolean(USED_KEY, true);
        persistent.put(Player.PERSISTED_NBT_TAG, data);
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.consume(ItemUtils.createFilledResult(blank, player, map, false));
    }
}
