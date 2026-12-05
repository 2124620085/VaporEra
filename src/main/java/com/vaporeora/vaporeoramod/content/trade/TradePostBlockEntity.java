package com.vaporeora.vaporeoramod.content.trade;

import java.util.Random;
import java.util.UUID;
import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModEntities;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class TradePostBlockEntity extends BlockEntity
{
    private long lastRollDay = Long.MIN_VALUE;
    private int missedDays;
    private boolean pendingArrival;
    private UUID merchantUuid;
    private long upgradeDay = Long.MIN_VALUE;
    private TradeTier beforeUpgrade;
    private TradePostBlock upgradeTarget;
    private UUID promotionToken;
    private boolean operational;

    public TradePostBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.TRADE_POST.get(), pos, state);
    }

    static void tick(Level level, BlockPos pos, BlockState state, TradePostBlockEntity shop)
    {
        if (level instanceof ServerLevel server && state.getBlock() instanceof TradePostBlock block
            && Math.floorMod(level.getGameTime() + pos.asLong(), 20) == 0)
        {
            final var calendar = Calendars.get(server);
            shop.updateSchedule(server, block.tier(), calendar.getTotalCalendarDays(), calendar.getHourOfDay());
        }
    }

    static boolean isOpenHour(int hour)
    {
        return hour >= 9 && hour < 21;
    }

    double arrivalChance()
    {
        return Math.min(Config.TRADE_SHOP_MAX_CHANCE.get(),
            Config.TRADE_SHOP_BASE_CHANCE.get() + missedDays * Config.TRADE_SHOP_CHANCE_STEP.get());
    }

    void updateSchedule(ServerLevel level, TradeTier tier, long day, int hour)
    {
        operational = missing(tier) == null;
        if (!operational) return;
        if (hour < 9 || day < lastRollDay) return;
        final TradeTier dailyTier = tierForDay(day, tier);
        if (lastRollDay != day)
        {
            if (pendingArrival) missDay();
            lastRollDay = day;
            merchantUuid = null;
            if (isOpenHour(hour))
            {
                final long seed = TradeViewBuilder.dailySeed(level.getSeed(), worldPosition.asLong(),
                    level.dimension().location(), day, dailyTier) ^ 0x67ED4B1973503E52L;
                pendingArrival = new Random(seed).nextDouble() < arrivalChance();
            }
            if (!pendingArrival) missDay();
            setChanged();
        }
        if (!pendingArrival) return;
        if (!isOpenHour(hour))
        {
            missDay();
            setChanged();
            return;
        }

        final var merchant = ModEntities.MERCHANT.get().create(level);
        if (merchant == null) return;
        final var stand = merchant.findStand(level, this);
        if (stand == null) return;
        final var approach = merchant.findOutsidePoint(level, worldPosition);
        merchant.bind(worldPosition, dailyTier, day, stand, approach);
        if (level.addFreshEntity(merchant))
        {
            merchantUuid = merchant.getUUID();
            missedDays = 0;
            pendingArrival = false;
            setChanged();
            merchant.startCaravan(level, stand);
        }
    }

    private void missDay()
    {
        pendingArrival = false;
        if (missedDays < Integer.MAX_VALUE) missedDays++;
    }

    boolean ownsMerchant(MerchantEntity merchant, long day)
    {
        return lastRollDay == day && merchant.getUUID().equals(merchantUuid);
    }

    private TradeTier tierForDay(long day, TradeTier current)
    {
        return beforeUpgrade != null && upgradeDay == day ? beforeUpgrade : current;
    }

    boolean upgrade(TradePostBlock target)
    {
        if (!(level instanceof ServerLevel server) || upgradeTarget != null
            || !(getBlockState().getBlock() instanceof TradePostBlock current)) return false;

        final long day = Calendars.get(server).getTotalCalendarDays();
        final BlockState replacement = target.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,
            getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING));
        upgradeTarget = target;
        try
        {
            if (!server.setBlockAndUpdate(worldPosition, replacement)) return false;
            if (upgradeDay != day)
            {
                beforeUpgrade = current.tier();
                upgradeDay = day;
            }
            promotionToken = null;
            setChanged();
            return true;
        }
        finally
        {
            upgradeTarget = null;
        }
    }

    private TradeShopLayout.Part missing(TradeTier tier)
    {
        return TradeShopLayout.missing(level, worldPosition,
            getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING), tier);
    }

    boolean isOperational()
    {
        return operational;
    }

    boolean readyForPromotion(ServerPlayer player, TradeTier dailyTier)
    {
        final var level = player.serverLevel();
        return getBlockState().getBlock() instanceof TradePostBlock current && current.tier() == dailyTier
            && TradePromotion.next(dailyTier) != dailyTier
            && TradePostLocations.get(level).canManage(worldPosition, player.getUUID())
            && missing(TradePromotion.next(dailyTier)) == null;
    }

    ItemStack issueRecommendation(ServerPlayer player, TradeTier dailyTier)
    {
        if (!readyForPromotion(player, dailyTier)) return ItemStack.EMPTY;
        if (promotionToken == null)
        {
            promotionToken = UUID.randomUUID();
            setChanged();
        }
        final var facing = getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        final var level = player.serverLevel();
        final var border = level.getWorldBorder();
        BlockPos rendezvous = worldPosition.relative(facing, 192);
        if (!border.isWithinBounds(rendezvous)) rendezvous = worldPosition.relative(facing.getOpposite(), 192);
        if (!border.isWithinBounds(rendezvous)) return ItemStack.EMPTY;
        return new TradePromotion(promotionToken, player.getUUID(), level.dimension().location(), worldPosition,
            TradePromotion.next(dailyTier), rendezvous).document(false);
    }

    boolean acceptsPromotion(TradePromotion permit, ServerPlayer player)
    {
        return getBlockState().getBlock() instanceof TradePostBlock block
            && block.tier() != permit.target() && TradePromotion.next(block.tier()) == permit.target()
            && promotionToken != null && promotionToken.equals(permit.token())
            && permit.belongsTo(player) && worldPosition.equals(permit.shop())
            && TradePostLocations.get(player.serverLevel()).canManage(worldPosition, player.getUUID());
    }

    void useLicense(ServerPlayer player, ItemStack stack)
    {
        final var permit = TradePromotion.read(stack);
        final TradeTier current = ((TradePostBlock) getBlockState().getBlock()).tier();
        final TradeTier next = TradePromotion.next(current);
        if (permit == null || !acceptsPromotion(permit, player))
        {
            player.displayClientMessage(Component.translatable("trade.vaporeora.promotion.invalid"), true);
            return;
        }
        if (missing(next) != null)
        {
            reportStructure(player);
            return;
        }
        final var target = next == TradeTier.IRON ? com.vaporeora.vaporeoramod.registry.ModBlocks.IRON_TRADE_POST.get()
            : com.vaporeora.vaporeoramod.registry.ModBlocks.STEEL_TRADE_POST.get();
        if (upgrade(target))
        {
            stack.shrink(1);
            player.displayClientMessage(Component.translatable("trade.vaporeora.post.upgraded", target.getName()), true);
        }
    }

    void reportStructure(ServerPlayer player)
    {
        final TradeTier tier = ((TradePostBlock) getBlockState().getBlock()).tier();
        final var currentMissing = missing(tier);
        final TradeTier next = TradePromotion.next(tier);
        final var part = currentMissing != null ? currentMissing : missing(next);
        if (part == null)
        {
            player.displayClientMessage(Component.translatable(next == tier
                ? "trade.vaporeora.shop.complete" : "trade.vaporeora.shop.promotion_ready"), true);
            return;
        }
        final var pos = part.at(worldPosition, getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING));
        player.displayClientMessage(Component.translatable("trade.vaporeora.shop.missing",
            Component.translatable(part.kind().key()), pos.getX(), pos.getY(), pos.getZ()), true);
    }

    boolean isUpgradingTo(Block replacement)
    {
        return upgradeTarget == replacement;
    }

    void onShopRemoved(ServerLevel server)
    {
        for (ServerPlayer player : server.players())
        {
            if (player.containerMenu instanceof TradeMenu menu && menu.isForShop(this)) player.closeContainer();
        }
        if (merchantUuid != null && server.getEntity(merchantUuid) instanceof MerchantEntity merchant)
            merchant.discard();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.putLong("LastRollDay", lastRollDay);
        tag.putInt("MissedDays", missedDays);
        tag.putBoolean("PendingArrival", pendingArrival);
        if (merchantUuid != null) tag.putUUID("Merchant", merchantUuid);
        if (promotionToken != null) tag.putUUID("PromotionToken", promotionToken);
        if (beforeUpgrade != null)
        {
            tag.putLong("UpgradeDay", upgradeDay);
            tag.putString("BeforeUpgrade", beforeUpgrade.getSerializedName());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        lastRollDay = tag.contains("LastRollDay") ? tag.getLong("LastRollDay") : Long.MIN_VALUE;
        missedDays = Math.max(0, tag.getInt("MissedDays"));
        pendingArrival = tag.getBoolean("PendingArrival");
        merchantUuid = tag.hasUUID("Merchant") ? tag.getUUID("Merchant") : null;
        promotionToken = tag.hasUUID("PromotionToken") ? tag.getUUID("PromotionToken") : null;
        beforeUpgrade = null;
        upgradeDay = tag.contains("UpgradeDay") ? tag.getLong("UpgradeDay") : Long.MIN_VALUE;
        for (TradeTier tier : TradeTier.values())
            if (tier.getSerializedName().equals(tag.getString("BeforeUpgrade"))) beforeUpgrade = tier;
    }

    void open(ServerPlayer player, MerchantEntity merchant)
    {
        if (!(level instanceof ServerLevel server) || !(getBlockState().getBlock() instanceof TradePostBlock block)) return;
        operational = missing(block.tier()) == null;
        if (!operational)
        {
            reportStructure(player);
            return;
        }
        final var values = TradeValueTable.current();
        final long day = Calendars.get(server).getTotalCalendarDays();
        final TradeTier dailyTier = merchant.tierForDay(day, tierForDay(day, block.tier()));
        var view = TradePostView.create(server, worldPosition, day, dailyTier, values, player);
        if (readyForPromotion(player, dailyTier))
            view = view.withOffer(new TradeCatalog.Offer(ModItems.TRADE_RECOMMENDATION.getId(), 1, 0, 1, true));
        final var dailyView = view;
        final var access = ContainerLevelAccess.create(server, worldPosition);
        player.openMenu(new SimpleMenuProvider(
            (id, inventory, viewer) -> new TradeMenu(id, inventory, dailyView, access, this, values, merchant),
            Component.translatable("block.vaporeora." + dailyTier.getSerializedName() + "_trade_post")), dailyView::write);
    }
}
