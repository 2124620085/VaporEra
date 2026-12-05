package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.registry.ModItems;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

record TradePromotion(UUID token, UUID player, ResourceLocation dimension, BlockPos shop, TradeTier target, BlockPos rendezvous)
{
    private static final String DATA = "TradePromotion";

    static TradeTier next(TradeTier tier)
    {
        return switch (tier)
        {
            case COPPER -> TradeTier.IRON;
            case IRON -> TradeTier.STEEL;
            default -> tier;
        };
    }

    UUID campKey()
    {
        return UUID.nameUUIDFromBytes(("vaporeora:promotion/" + token + "/" + player).getBytes(StandardCharsets.UTF_8));
    }

    ItemStack document(boolean permit)
    {
        final var stack = new ItemStack(permit ? ModItems.TRADE_LICENSE.get() : ModItems.TRADE_RECOMMENDATION.get());
        final var payload = new CompoundTag();
        payload.putUUID("Token", token);
        payload.putUUID("Player", player);
        payload.putString("Dimension", dimension.toString());
        payload.putLong("Shop", shop.asLong());
        payload.putString("Target", target.getSerializedName());
        payload.putLong("Rendezvous", rendezvous.asLong());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.put(DATA, payload));
        return stack;
    }

    @Nullable
    static TradePromotion read(ItemStack stack)
    {
        final var custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null) return null;
        final var payload = custom.copyTag().getCompound(DATA);
        if (!payload.hasUUID("Token") || !payload.hasUUID("Player") || !payload.contains("Shop")
            || !payload.contains("Rendezvous")) return null;
        final var dimension = ResourceLocation.tryParse(payload.getString("Dimension"));
        final String tier = payload.getString("Target");
        final var target = tier.equals("iron") ? TradeTier.IRON : tier.equals("steel") ? TradeTier.STEEL : null;
        if (dimension == null || target == null) return null;
        return new TradePromotion(payload.getUUID("Token"), payload.getUUID("Player"), dimension,
            BlockPos.of(payload.getLong("Shop")), target, BlockPos.of(payload.getLong("Rendezvous")));
    }

    boolean belongsTo(ServerPlayer holder)
    {
        return player.equals(holder.getUUID()) && dimension.equals(holder.serverLevel().dimension().location());
    }

    private boolean isActive(ServerPlayer holder)
    {
        if (!belongsTo(holder)) return false;
        final var level = holder.serverLevel();
        return !level.hasChunkAt(shop) || level.getBlockEntity(shop) instanceof TradePostBlockEntity post
            && post.acceptsPromotion(this, holder);
    }

    static boolean tryRedeem(ServerPlayer player, ItemStack book, UUID camp)
    {
        final var request = read(book);
        if (request == null || !request.isActive(player) || !request.campKey().equals(camp)) return false;
        book.shrink(1);
        player.getInventory().placeItemBackInInventory(request.document(true));
        player.displayClientMessage(Component.translatable("trade.vaporeora.promotion.received"), false);
        return true;
    }

    static void locateCamp(ServerPlayer player, long day, int hour)
    {
        if (!TradePostBlockEntity.isOpenHour(hour) || player.tickCount % 100 != 0) return;
        for (ItemStack stack : player.getInventory().items)
        {
            if (!stack.is(ModItems.TRADE_RECOMMENDATION.get())) continue;
            final var request = read(stack);
            if (request != null && request.isActive(player)
                && player.blockPosition().closerThan(request.rendezvous().atY(player.getBlockY()), 28)
                && request.buildCamp(player, request.rendezvous().atY(player.getBlockY()), day)) return;
        }
    }

    static void callCamp(ServerPlayer player, ItemStack book)
    {
        final var request = read(book);
        final var calendar = net.dries007.tfc.util.calendar.Calendars.get(player.serverLevel());
        final var pos = player.blockPosition();
        final String key;
        if (request == null || !request.isActive(player)) key = "invalid";
        else if (!TradePostBlockEntity.isOpenHour(calendar.getHourOfDay())) key = "closed";
        else if (pos.closerThan(request.shop().atY(pos.getY()), 128)) key = "too_close";
        else if (WildCampSavedData.get(player.serverLevel()).hasCamp(request.campKey())) key = "camp_active";
        else if (!request.buildCamp(player, pos, calendar.getTotalCalendarDays())) key = "no_ground";
        else return;
        player.displayClientMessage(Component.translatable("trade.vaporeora.promotion." + key), true);
    }

    private boolean buildCamp(ServerPlayer player, BlockPos marker, long day)
    {
        final var level = player.serverLevel();
        final UUID camp = campKey();
        if (WildCampSavedData.get(level).hasCamp(camp)) return false;
        final BlockPos site = WildCampSite.findPromotion(level, marker, player.getRandom());
        if (site == null || !WildCampSavedData.build(level, camp, site, day, true)) return false;
        player.sendSystemMessage(Component.translatable("trade.vaporeora.promotion.camp", site.getX(), site.getY(), site.getZ()));
        return true;
    }
}
