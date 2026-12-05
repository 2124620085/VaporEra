package com.vaporeora.vaporeoramod.content.trade;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.vaporeora.vaporeoramod.Config;
import net.dries007.tfc.common.blockentities.AbstractFirepitBlockEntity;
import net.dries007.tfc.common.blockentities.FirepitBlockEntity;
import net.dries007.tfc.common.blockentities.LampBlockEntity;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.devices.FirepitBlock;
import net.dries007.tfc.common.blocks.devices.LampBlock;
import net.dries007.tfc.common.blocks.wood.Wood;
import net.dries007.tfc.common.fluids.SimpleFluid;
import net.dries007.tfc.common.fluids.TFCFluids;
import net.dries007.tfc.util.calendar.Calendars;
import net.dries007.tfc.util.data.Fuel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

public final class MerchantEntity extends WanderingTrader
{
    private static final int SHOP_RADIUS = 6;
    private static final int ARRIVAL_TICKS = 200;
    private static final int DEPARTURE_TICKS = 600;
    private static final int STARTING_FIREWOOD = 16;
    private static final int TARGET_QUEUED_LOGS = 2;
    private static final int STARTING_LAMP_OIL = 120;
    private static final int OIL_PER_LAMP = 20;
    private static final String LAMP_OIL_COUNT = "TradeLampOil";
    private static final String FIREWOOD_COUNT = "TradeFirewood";
    private static final String FIREWOOD_MARKER = "vaporeora:camp_firewood";
    private static final int[] STAND_HEIGHT_OFFSETS = {0, 1, -1};
    private BlockPos shopPos;
    private BlockPos campPos;
    private UUID campOwner;
    private boolean promotionCamp;
    private int firewood;
    private int lampOil = STARTING_LAMP_OIL;
    private TradeTier shopTier;
    private long spawnDay;
    private long arrivalDeadline;
    private long departureDeadline = -1;
    private BlockPos exitPoint;
    private boolean arrived;
    private BlockPos campStand;
    private BlockPos travelTarget;
    private final List<UUID> caravanMembers = new ArrayList<>(4);

    public MerchantEntity(EntityType<? extends MerchantEntity> type, Level level)
    {
        super(type, level);
        setPersistenceRequired();
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    void bind(BlockPos shop, TradeTier tier, long day, BlockPos stand, BlockPos approach)
    {
        shopPos = shop.immutable();
        shopTier = tier;
        spawnDay = day;
        arrivalDeadline = level().getGameTime() + ARRIVAL_TICKS;
        exitPoint = approach;
        arrived = approach == null;
        final BlockPos start = arrived ? stand : approach;
        absMoveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0, 0);
    }

    boolean bindWild(ServerLevel level, UUID owner, BlockPos camp, long day)
    {
        for (BlockPos stand : new BlockPos[] {camp, camp.east(), camp.south()})
        {
            if (!canStand(level, stand)) continue;
            campPos = camp.immutable();
            campOwner = owner;
            firewood = STARTING_FIREWOOD;
            spawnDay = day;
            campStand = stand.immutable();
            arrived = true;
            absMoveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 180, 0);
            return true;
        }
        return false;
    }

    BlockPos campPos()
    {
        return campPos;
    }

    void setPromotionCamp(boolean promotion)
    {
        promotionCamp = promotion;
        if (promotion) setCustomName(Component.translatable("trade.vaporeora.promotion.merchant"));
    }

    void startCaravan(ServerLevel server, BlockPos stand)
    {
        if (!caravanMembers.isEmpty()) return;
        travelTarget = arrived ? null : stand.immutable();
        caravanMembers.addAll(MerchantCaravan.spawn(server, this, stand));
    }

    void startWildCaravan(ServerLevel server)
    {
        final var approach = findOutsidePoint(server, campStand);
        if (approach != null)
        {
            final var start = Vec3.atBottomCenterOf(approach);
            absMoveTo(start.x, start.y, start.z, 0, 0);
            arrived = false;
            arrivalDeadline = server.getGameTime() + ARRIVAL_TICKS;
        }
        startCaravan(server, campStand);
    }

    BlockPos caravanDestination()
    {
        return travelTarget;
    }

    void tendCampFire(ServerLevel level)
    {
        if (campPos == null || !isAlive()) return;
        final BlockPos pos = campPos.north();
        if (pos.distToCenterSqr(getX(), getY(), getZ()) > 16 || !level.hasChunkAt(pos)
            || !(level.getBlockEntity(pos) instanceof FirepitBlockEntity fire)) return;
        final var state = fire.getBlockState();
        if (!state.is(TFCBlocks.FIREPIT.get())) return;

        final var inventory = fire.getInventory();
        final boolean lit = state.getValue(FirepitBlock.LIT);
        final int target = TARGET_QUEUED_LOGS + (lit ? 0 : 1);
        int queued = 0;
        boolean addedFuel = false;
        for (int slot = AbstractFirepitBlockEntity.SLOT_FUEL_CONSUME; slot <= AbstractFirepitBlockEntity.SLOT_FUEL_INPUT; slot++)
            queued += inventory.getStackInSlot(slot).getCount();
        for (int slot = AbstractFirepitBlockEntity.SLOT_FUEL_CONSUME;
            slot <= AbstractFirepitBlockEntity.SLOT_FUEL_INPUT && queued < target && firewood > 0; slot++)
        {
            if (!inventory.getStackInSlot(slot).isEmpty()) continue;
            final ItemStack log = new ItemStack(WildCampLayout.oak(Wood.BlockType.LOG).getBlock());
            if (Fuel.get(log) == null) break;
            final CompoundTag marker = new CompoundTag();
            marker.putBoolean(FIREWOOD_MARKER, true);
            log.set(DataComponents.CUSTOM_DATA, CustomData.of(marker));
            inventory.setStackInSlot(slot, log);
            firewood--;
            queued++;
            addedFuel = true;
        }
        if (addedFuel) fire.setAndUpdateSlots(AbstractFirepitBlockEntity.SLOT_FUEL_INPUT);
        if (!lit && queued > 0 && fire.light(state) && !fire.getBlockState().getValue(FirepitBlock.LIT))
            level.setBlockAndUpdate(pos, state.setValue(FirepitBlock.LIT, true));
    }

    static boolean isCampFirewood(ItemStack stack)
    {
        final var data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(FIREWOOD_MARKER);
    }

    boolean isWildTrading(long day)
    {
        return campPos != null && spawnDay == day && level() instanceof ServerLevel server
            && TradePostBlockEntity.isOpenHour(Calendars.get(server).getHourOfDay())
            && WildCampSavedData.get(server).ownsMerchant(campOwner, getUUID(), day);
    }

    void closeWild(ServerLevel level)
    {
        for (ServerPlayer player : level.players())
        {
            if (player.containerMenu instanceof TradeMenu menu && menu.isTradingWith(this)) player.closeContainer();
        }
        discard();
    }

    @Override
    public void onRemovedFromLevel()
    {
        super.onRemovedFromLevel();
        if (level() instanceof ServerLevel server && getRemovalReason() != null && getRemovalReason().shouldDestroy())
        {
            for (UUID member : caravanMembers)
                if (server.getEntity(member) instanceof CaravanGuard || server.getEntity(member) instanceof CaravanMule)
                    server.getEntity(member).discard();
        }
        if (campOwner != null && level() instanceof ServerLevel server
            && getRemovalReason() != null && getRemovalReason().shouldDestroy())
            WildCampSavedData.get(server).merchantRemoved(campOwner, getUUID());
    }

    @Override
    public void aiStep()
    {
        if (level() instanceof ServerLevel server && (arrived || hasOpenTrade(server)))
        {
            getNavigation().stop();
            setDeltaMovement(0, getDeltaMovement().y, 0);
        }
        super.aiStep();
        if (level() instanceof ServerLevel server && tickCount % 20 == 0)
        {
            if (campPos != null)
            {
                if (!isWildTrading(Calendars.get(server).getTotalCalendarDays())) closeWild(server);
                else
                {
                    if (!arrived && campStand != null && canStand(server, campStand))
                        approachStand(campStand, server.getGameTime());
                    tendCampFire(server);
                }
            }
            else if (shopPos != null) updateJourney(server);
        }
    }

    void updateJourney(ServerLevel server)
    {
        final var calendar = Calendars.get(server);
        updateJourney(server, calendar.getTotalCalendarDays(), calendar.getHourOfDay(), server.getGameTime());
    }

    void updateJourney(ServerLevel server, long day, int hour, long now)
    {
        final boolean shopLoaded = server.hasChunkAt(shopPos);
        final TradePostBlockEntity shop = shopLoaded && server.getBlockEntity(shopPos) instanceof TradePostBlockEntity post
            ? post : null;
        if (shopLoaded && (shop == null || (day == spawnDay && !shop.ownsMerchant(this, spawnDay))))
        {
            discard();
            return;
        }
        if (departureDeadline >= 0 || day != spawnDay || hour >= 21)
        {
            leave(server, now);
            return;
        }
        if (shop != null && shop.isOperational() && arrived && isAlive()
            && TradePostBlockEntity.isOpenHour(hour) && tickCount % 100 == 0) tendShopLamps(server, shop);
        if (shop == null || !shop.isOperational() || hasOpenTrade(server))
        {
            getNavigation().stop();
            return;
        }
        final BlockPos stand = findStand(server, shop);
        if (stand == null)
        {
            arrived = false;
            travelTarget = null;
            getNavigation().stop();
            return;
        }
        approachStand(stand, now);
    }

    void tendShopLamps(ServerLevel level, TradePostBlockEntity shop)
    {
        if (lampOil == 0 || !(shop.getBlockState().getBlock() instanceof TradePostBlock block)) return;
        final Direction front = shop.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        for (BlockPos pos : TradeShopLayout.interior(shop.getBlockPos(), front, block.tier()))
        {
            if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof LampBlockEntity lamp)) continue;
            final var tank = lamp.getSidedFluidInventory(null);
            if (tank == null || !tank.getFluidInTank(0).isEmpty()) continue;

            lamp.resetCounter();
            final var oil = new FluidStack(TFCFluids.SIMPLE_FLUIDS.get(SimpleFluid.TALLOW).source(),
                Math.min(lampOil, OIL_PER_LAMP));
            final int added = tank.fill(oil, FluidAction.EXECUTE);
            if (added == 0) continue;
            lampOil -= added;
            level.setBlockAndUpdate(pos, lamp.getBlockState().setValue(LampBlock.LIT, true));
            if (lampOil == 0) return;
        }
    }

    private void approachStand(BlockPos stand, long now)
    {
        final Vec3 target = Vec3.atBottomCenterOf(stand);
        final double distance = distanceToSqr(target);
        if (distance <= 0.64)
        {
            arrived = true;
            travelTarget = null;
            getNavigation().stop();
        }
        else if (now >= arrivalDeadline)
        {
            getNavigation().stop();
            teleportTo(target.x, target.y, target.z);
            arrived = true;
            travelTarget = null;
        }
        else
        {
            arrived = false;
            travelTarget = stand.immutable();
            getNavigation().moveTo(target.x, target.y, target.z, 0.75);
        }
    }

    private void leave(ServerLevel server, long now)
    {
        if (hasOpenTrade(server))
        {
            getNavigation().stop();
            return;
        }
        if (departureDeadline < 0)
        {
            arrived = false;
            departureDeadline = now + DEPARTURE_TICKS;
            if (exitPoint == null || !canStand(server, exitPoint))
                exitPoint = findOutsidePoint(server, shopPos);
        }
        if (now >= departureDeadline)
        {
            discard();
            return;
        }
        if (exitPoint != null && server.hasChunkAt(exitPoint))
        {
            travelTarget = exitPoint;
            getNavigation().moveTo(exitPoint.getX() + 0.5, exitPoint.getY(), exitPoint.getZ() + 0.5, 0.75);
        }
    }

    private boolean hasOpenTrade(ServerLevel server)
    {
        for (ServerPlayer player : server.players())
        {
            if (player.containerMenu instanceof TradeMenu menu && menu.isTradingWith(this) && menu.stillValid(player))
                return true;
        }
        return false;
    }

    TradeTier tierForDay(long day, TradeTier fallback)
    {
        return shopTier != null && spawnDay == day ? shopTier : fallback;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source)
    {
        return Config.TRADE_MERCHANT_INVULNERABLE.get() || super.isInvulnerableTo(source);
    }

    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source)
    {
        // Suppress loot, equipment drops and XP even when damage is enabled.
    }

    BlockPos findStand(ServerLevel server, TradePostBlockEntity shop)
    {
        final Direction facing = shop.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        final BlockPos front = shop.getBlockPos().relative(facing);
        for (int offset : STAND_HEIGHT_OFFSETS)
        {
            final BlockPos candidate = front.offset(0, offset, 0);
            if (canStand(server, candidate)) return candidate;
        }
        return null;
    }

    BlockPos findOutsidePoint(ServerLevel server, BlockPos shop)
    {
        for (int attempt = 0; attempt < 24; attempt++)
        {
            final int x = random.nextInt(65) - 32;
            final int z = random.nextInt(65) - 32;
            final int distance = x * x + z * z;
            if (distance < 16 * 16 || distance > 32 * 32) continue;
            final BlockPos column = shop.offset(x, 0, z);
            if (!server.isPositionEntityTicking(column)) continue;
            final BlockPos surface = server.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (Math.abs(surface.getY() - shop.getY()) <= 6 && canStand(server, surface)) return surface;
        }
        return null;
    }

    private boolean canStand(ServerLevel server, BlockPos pos)
    {
        if (!server.isInWorldBounds(pos.above()) || !server.isInWorldBounds(pos.below()) || !server.hasChunkAt(pos)
            || !server.getWorldBorder().isWithinBounds(pos)) return false;
        final BlockPos below = pos.below();
        if (!server.getBlockState(below).isFaceSturdy(server, below, Direction.UP)
            || !server.getFluidState(pos).isEmpty() || !server.getFluidState(pos.above()).isEmpty()) return false;
        final Vec3 target = Vec3.atBottomCenterOf(pos);
        return server.noCollision(this, getBoundingBox().move(target.subtract(position())));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag)
    {
        super.addAdditionalSaveData(tag);
        if (!caravanMembers.isEmpty())
        {
            final var entries = new ListTag();
            for (UUID member : caravanMembers)
            {
                final var entry = new CompoundTag();
                entry.putUUID("member", member);
                entries.add(entry);
            }
            tag.put("TradeCaravan", entries);
        }
        if (travelTarget != null) tag.putLong("TradeTravelTarget", travelTarget.asLong());
        if (campPos != null)
        {
            tag.putLong("TradeCamp", campPos.asLong());
            tag.putUUID("TradeCampOwner", campOwner);
            tag.putBoolean("TradePromotionCamp", promotionCamp);
            tag.putLong("TradeDay", spawnDay);
            if (campStand != null) tag.putLong("TradeCampStand", campStand.asLong());
            tag.putLong("TradeArrival", arrivalDeadline);
            tag.putBoolean("TradeArrived", arrived);
            tag.putInt(FIREWOOD_COUNT, firewood);
            return;
        }
        if (shopPos == null) return;
        tag.putLong("TradeShop", shopPos.asLong());
        tag.putInt(LAMP_OIL_COUNT, lampOil);
        tag.putString("TradeTier", shopTier.getSerializedName());
        tag.putLong("TradeDay", spawnDay);
        tag.putLong("TradeArrival", arrivalDeadline);
        tag.putLong("TradeDeparture", departureDeadline);
        tag.putBoolean("TradeArrived", arrived);
        if (exitPoint != null) tag.putLong("TradeExit", exitPoint.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag)
    {
        super.readAdditionalSaveData(tag);
        caravanMembers.clear();
        for (Tag entry : tag.getList("TradeCaravan", Tag.TAG_COMPOUND))
        {
            final var member = (CompoundTag) entry;
            if (member.hasUUID("member")) caravanMembers.add(member.getUUID("member"));
        }
        travelTarget = tag.contains("TradeTravelTarget") ? BlockPos.of(tag.getLong("TradeTravelTarget")) : null;
        if (tag.contains("TradeCamp") && tag.hasUUID("TradeCampOwner"))
        {
            campPos = BlockPos.of(tag.getLong("TradeCamp"));
            campOwner = tag.getUUID("TradeCampOwner");
            promotionCamp = tag.getBoolean("TradePromotionCamp");
            spawnDay = tag.getLong("TradeDay");
            firewood = tag.contains(FIREWOOD_COUNT) ? Math.clamp(tag.getInt(FIREWOOD_COUNT), 0, STARTING_FIREWOOD) : STARTING_FIREWOOD;
            campStand = tag.contains("TradeCampStand") ? BlockPos.of(tag.getLong("TradeCampStand")) : campPos;
            arrived = !tag.contains("TradeArrived") || tag.getBoolean("TradeArrived");
            arrivalDeadline = tag.getLong("TradeArrival");
            return;
        }
        if (!tag.contains("TradeShop")) return;
        shopPos = BlockPos.of(tag.getLong("TradeShop"));
        lampOil = tag.contains(LAMP_OIL_COUNT) ? Math.clamp(tag.getInt(LAMP_OIL_COUNT), 0, STARTING_LAMP_OIL) : STARTING_LAMP_OIL;
        shopTier = TradeTier.COPPER;
        for (TradeTier tier : TradeTier.values())
        {
            if (tier.getSerializedName().equals(tag.getString("TradeTier"))) shopTier = tier;
        }
        spawnDay = tag.getLong("TradeDay");
        arrivalDeadline = tag.getLong("TradeArrival");
        departureDeadline = tag.contains("TradeDeparture") ? tag.getLong("TradeDeparture") : -1;
        arrived = tag.getBoolean("TradeArrived");
        exitPoint = tag.contains("TradeExit") ? BlockPos.of(tag.getLong("TradeExit")) : null;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand)
    {
        if (hand != InteractionHand.MAIN_HAND || !isAlive() || player.isSpectator()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server && level() instanceof ServerLevel level)
        {
            if (campPos != null)
            {
                final long day = Calendars.get(level).getTotalCalendarDays();
                if (isWildTrading(day) && arrived)
                {
                    if (promotionCamp)
                    {
                        final var book = player.getItemInHand(hand);
                        if (!book.is(com.vaporeora.vaporeoramod.registry.ModItems.TRADE_RECOMMENDATION.get())
                            || !TradePromotion.tryRedeem(server, book, campOwner))
                            server.displayClientMessage(Component.translatable("trade.vaporeora.promotion.bring_book"), true);
                        return InteractionResult.CONSUME;
                    }
                    final var values = TradeValueTable.current();
                    final var view = TradePostView.create(level, campPos, day, TradeTier.WILD, values);
                    server.openMenu(new SimpleMenuProvider((id, inventory, viewer) ->
                        new TradeMenu(id, inventory, view, ContainerLevelAccess.NULL, null, values, this),
                        Component.translatable("trade.vaporeora.wild.title")), view::write);
                }
                else server.displayClientMessage(Component.translatable(isWildTrading(day)
                    ? "trade.vaporeora.merchant.arriving" : "trade.vaporeora.merchant.closed"), true);
                return InteractionResult.CONSUME;
            }
            if (shopPos != null)
            {
                final var calendar = Calendars.get(level);
                final boolean closed = departureDeadline >= 0 || spawnDay != calendar.getTotalCalendarDays()
                    || !TradePostBlockEntity.isOpenHour(calendar.getHourOfDay());
                if (closed || !arrived)
                {
                    server.displayClientMessage(Component.translatable("trade.vaporeora.merchant"
                        + (closed ? ".closed" : ".arriving")), true);
                    return InteractionResult.CONSUME;
                }
            }
            final var shop = findShop(level);
            if (shop == null)
                server.displayClientMessage(Component.translatable("trade.vaporeora.merchant.no_shop"), true);
            else
                shop.open(server, this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    TradePostBlockEntity findShop(ServerLevel level)
    {
        if (shopPos != null)
        {
            return level.hasChunkAt(shopPos) && level.getBlockEntity(shopPos) instanceof TradePostBlockEntity shop
                && shop.ownsMerchant(this, spawnDay) ? shop : null;
        }
        TradePostBlockEntity nearest = null;
        double bestDistance = SHOP_RADIUS * SHOP_RADIUS;
        for (BlockPos pos : BlockPos.withinManhattan(blockPosition(), SHOP_RADIUS, SHOP_RADIUS, SHOP_RADIUS))
        {
            final double distance = pos.distToCenterSqr(getX(), getY(), getZ());
            if (distance <= bestDistance && level.hasChunkAt(pos)
                && level.getBlockEntity(pos) instanceof TradePostBlockEntity shop)
            {
                bestDistance = distance;
                nearest = shop;
            }
        }
        return nearest;
    }
}
