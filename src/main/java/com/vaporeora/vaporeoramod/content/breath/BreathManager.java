package com.vaporeora.vaporeoramod.content.breath;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.toxic.ToxinExposureManager;
import com.vaporeora.vaporeoramod.registry.ModDamageTypes;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

/**
 * Server-side deep-air handling. The oxygen value is a personal buffer: depth
 * decides how fast it drains, ventilation and open sky refill it, and the
 * respirator is consumed before the lungs when the air is bad.
 */
public final class BreathManager
{
    private static final Map<UUID, Long> FRESH_AIR_UNTIL = new HashMap<>();
    /** Last allowed bite/sip while in low oxygen, for the slowdown cooldown. */
    private static final Map<UUID, Long> LAST_CONSUME = new HashMap<>();

    private BreathManager()
    {
    }

    /**
     * Called once per second from BreathEvents. Everything here is cheap: one
     * 5x5x5 air sample, a heightmap sky check and a Curios lookup.
     */
    public static void tick(ServerPlayer player)
    {
        if (!Config.OXYGEN_ENABLED.get() || !appliesTo(player))
        {
            return;
        }

        final AshCanAir.Effect ashEffect = AshCanAir.effectFor(player);
        final float max = Math.max(1.0F, Config.BREATH_MAX.get() * ashEffect.maxBreathMultiplier());
        final float recovery = Math.max(0.0F,
            Config.OXYGEN_RECOVERY_PER_SECOND.get().floatValue() * ashEffect.recoveryMultiplier());
        final BreathData data = BreathData.get(player);
        final boolean exempt = (player.isCreative() || player.isSpectator())
            && !Config.OXYGEN_AFFECTS_CREATIVE.get();

        if (exempt)
        {
            data.setOxygen(max);
            data.setGraceUntil(0L);
            data.setLastDamage(0L);
            data.setLastWarning(0);
            data.setLastEnvironment(BreathEnvironment.SAFE.ordinal());
            return;
        }

        float oxygen = Mth.clamp(data.getOxygen(max), 0.0F, max);
        final OxygenTentBlockEntity tent = TentManager.tentAt(player.serverLevel(), player.position());
        final boolean inTent = tent != null && tent.isSealed();
        final BreathEnvironment tentBand = inTent ? tent.getBand() : null;
        final boolean inFume = !inTent && ToxinExposureManager.isInFume(player);
        final boolean freshAir = inTent
            ? tentBand == BreathEnvironment.SAFE
            : (!inFume && isFreshAir(player));
        // y>=thinStart is the "normal" band: no depth drain and recovery is
        // allowed even when a roof or tree blocks the sky. Ventilation still
        // matters below that line and for respirator refills.
        final boolean normalAir = inTent
            ? tentBand == BreathEnvironment.SAFE
            : (!inFume && !player.isUnderWater()
                && (freshAir || player.getY() >= Config.OXYGEN_THIN_START_Y.get()));
        final float lowDrain = Config.OXYGEN_LOW_DRAIN_PER_SECOND.get().floatValue();
        final float anoxicDrain = Config.OXYGEN_ANOXIC_DRAIN_PER_SECOND.get().floatValue();

        float drain;
        if (inTent)
        {
            drain = tentBand == BreathEnvironment.SAFE ? 0.0F
                : tentBand == BreathEnvironment.LOW ? lowDrain : anoxicDrain;
        }
        else
        {
            float outsideDrain = normalAir ? 0.0F : baseDrainPerSecond(player.getY());
            if (player.isUnderWater())
            {
                // Match vanilla's 15-second air bar: the reserve drains at a
                // fixed fraction per second, independent of depth.
                final double seconds = Math.max(1.0, Config.OXYGEN_UNDERWATER_SECONDS.get());
                outsideDrain = (float) (max / seconds);
            }
            else if (outsideDrain > 0.0F && Config.OXYGEN_ENCLOSURE_ENABLED.get())
            {
                outsideDrain *= enclosureMultiplier(player);
            }
            if (inFume)
            {
                // Toxic smoke is an anoxic pocket even if the player is also
                // underwater or ventilated.
                outsideDrain = Math.max(outsideDrain, anoxicDrain);
            }
            drain = outsideDrain;
        }

        final ItemStack respirator = findRespirator(player);
        boolean respiratorSupplied = false;
        if (!freshAir && drain > 0.0F && !respirator.isEmpty())
        {
            final int air = RespiratorItem.getAir(respirator);
            if (air > 0)
            {
                // The respirator is a priority buffer: it absorbs the entire
                // drain until its own air runs out, then the breath meter
                // starts dropping. This also makes toxic smoke behave exactly
                // like an anoxic zone for the player.
                final int used = Math.min(air, Math.max(1, Math.round(drain)));
                RespiratorItem.setAir(respirator, air - used);
                drain = Math.max(0.0F, drain - used);
                respiratorSupplied = drain <= 0.0F;
            }
        }

        if (normalAir)
        {
            oxygen = Math.min(max, oxygen + recovery);
        }
        else if (drain > 0.0F)
        {
            oxygen = Math.max(0.0F, oxygen - drain);
        }
        else if (respiratorSupplied)
        {
            // The bladder is carrying the whole breath load, so the lungs can
            // recover even in an anoxic pocket or a smoke cloud. Without this
            // a player who entered with an empty breath meter would start
            // suffocating despite wearing a full respirator.
            oxygen = Math.min(max, oxygen + recovery);
        }

        // A respirator only refills while it is taken off and the player is
        // standing in fresh air. Worn respirators stay sealed and do not
        // recharge from the ambient air.
        refillUnequippedRespirators(player, freshAir);

        data.setOxygen(oxygen);

        if (oxygen > 0.0F)
        {
            // Recovering even a little air resets the suffocation grace, so the
            // next depletion always gives the player a fresh chance to retreat.
            data.setGraceUntil(0L);
            data.setLastDamage(0L);
        }

        applyEffects(player, oxygen, max);
        if (oxygen <= 0.0F)
        {
            applySuffocation(player, data);
        }

        final BreathEnvironment environment = inTent ? tentBand : environmentFor(player, freshAir);
        data.setLastEnvironment(environment.ordinal());

        // Torches react to the same band: accelerate in thin/low air and go
        // out immediately in anoxic air or toxic smoke.
        DeepAirTorches.tick(player, environment);
    }

    public static BreathEnvironment environmentFor(ServerPlayer player)
    {
        final OxygenTentBlockEntity tent = TentManager.tentAt(player.serverLevel(), player.position());
        if (tent != null && tent.isSealed())
        {
            return tent.getBand();
        }
        return environmentFor(player, isFreshAir(player));
    }

    private static BreathEnvironment environmentFor(ServerPlayer player, boolean freshAir)
    {
        if (ToxinExposureManager.isInFume(player))
        {
            return BreathEnvironment.ANOXIC;
        }
        if (freshAir)
        {
            return BreathEnvironment.SAFE;
        }
        final double y = player.getY();
        if (y >= Config.OXYGEN_THIN_START_Y.get())
        {
            return BreathEnvironment.SAFE;
        }
        if (y >= Config.OXYGEN_LOW_START_Y.get())
        {
            return BreathEnvironment.THIN;
        }
        if (y >= Config.OXYGEN_ANOXIC_START_Y.get())
        {
            return BreathEnvironment.LOW;
        }
        return BreathEnvironment.ANOXIC;
    }

    /**
     * Continuous drain curve. There are no sudden steps at the band
     * boundaries: the value glides from 0 at the thin-air line to the anoxic
     * rate at the bottom.
     */
    private static float baseDrainPerSecond(double y)
    {
        final float thinStart = Config.OXYGEN_THIN_START_Y.get().floatValue();
        final float lowStart = Config.OXYGEN_LOW_START_Y.get().floatValue();
        final float anoxicStart = Config.OXYGEN_ANOXIC_START_Y.get().floatValue();
        final float thinDrain = (float) (double) Config.OXYGEN_THIN_DRAIN_PER_SECOND.get();
        final float lowDrain = (float) (double) Config.OXYGEN_LOW_DRAIN_PER_SECOND.get();
        final float anoxicDrain = (float) (double) Config.OXYGEN_ANOXIC_DRAIN_PER_SECOND.get();

        if (y >= thinStart)
        {
            return 0.0F;
        }
        if (y >= lowStart)
        {
            return Mth.clampedMap((float) y, lowStart, thinStart, lowDrain, thinDrain);
        }
        if (y >= anoxicStart)
        {
            return Mth.clampedMap((float) y, anoxicStart, lowStart, anoxicDrain, lowDrain);
        }
        return anoxicDrain;
    }

    /**
     * Open caves breathe a little easier, tight dead ends are worse. The
     * modifier can never fully remove depth pressure; even a hollowed-out room
     * only shaves a quarter off the drain.
     */
    private static float enclosureMultiplier(ServerPlayer player)
    {
        final int radius = Math.max(0, Config.OXYGEN_ENCLOSURE_RADIUS.get());
        final BlockPos center = BlockPos.containing(player.getEyePosition());
        int air = 0;
        int total = 0;
        for (int dx = -radius; dx <= radius; dx++)
        {
            for (int dy = -radius; dy <= radius; dy++)
            {
                for (int dz = -radius; dz <= radius; dz++)
                {
                    total++;
                    if (player.level().getBlockState(center.offset(dx, dy, dz)).isAir())
                    {
                        air++;
                    }
                }
            }
        }
        if (total <= 0)
        {
            return 1.0F;
        }

        final double ratio = air / (double) total;
        final double open = Config.OXYGEN_ENCLOSURE_OPEN_RATIO.get();
        final double cramped = Config.OXYGEN_ENCLOSURE_CRAMPED_RATIO.get();
        final float openMultiplier = (float) (double) Config.OXYGEN_ENCLOSURE_OPEN_MULTIPLIER.get();
        final float crampedMultiplier = (float) (double) Config.OXYGEN_ENCLOSURE_CRAMPED_MULTIPLIER.get();

        if (ratio >= open)
        {
            return openMultiplier;
        }
        if (ratio <= cramped)
        {
            return crampedMultiplier;
        }
        final float t = (float) ((ratio - cramped) / Math.max(1.0E-6, open - cramped));
        return Mth.lerp(t, crampedMultiplier, openMultiplier);
    }

    public static boolean isFreshAir(ServerPlayer player)
    {
        if (player.isUnderWater())
        {
            return false;
        }
        if (ToxinExposureManager.isInFume(player))
        {
            return false;
        }
        if (Config.OXYGEN_OPEN_SKY_IS_SAFE.get()
            && player.level().canSeeSky(player.blockPosition()))
        {
            return true;
        }
        final Long until = FRESH_AIR_UNTIL.get(player.getUUID());
        return until != null && player.level().getGameTime() < until;
    }

    /**
     * Normal air for interactions such as the hand-fan pump: no toxic smoke,
     * not underwater, and either ventilated or above the thin-air line.
     */
    public static boolean isNormalAir(ServerPlayer player)
    {
        if (!isActiveFor(player))
        {
            return true;
        }
        final OxygenTentBlockEntity tent = TentManager.tentAt(player.serverLevel(), player.position());
        if (tent != null && tent.isSealed())
        {
            return tent.getBand() == BreathEnvironment.SAFE;
        }
        if (ToxinExposureManager.isInFume(player) || player.isUnderWater())
        {
            return false;
        }
        return isFreshAir(player) || player.getY() >= Config.OXYGEN_THIN_START_Y.get();
    }

    /**
     * Whether the player may start eating or drinking right now. Safe and thin
     * air are normal, low oxygen adds a cooldown between bites/sips, and
     * anoxic air blocks the action entirely.
     */
    public static boolean canConsume(ServerPlayer player)
    {
        if (!Config.OXYGEN_CONSUMPTION_ENABLED.get() || !isActiveFor(player))
        {
            return true;
        }
        if ((player.isCreative() || player.isSpectator()) && !Config.OXYGEN_AFFECTS_CREATIVE.get())
        {
            return true;
        }

        final BreathEnvironment environment = environmentFor(player);
        if (environment == BreathEnvironment.SAFE || environment == BreathEnvironment.THIN)
        {
            return true;
        }
        if (environment == BreathEnvironment.ANOXIC)
        {
            return false;
        }

        final long now = player.level().getGameTime();
        final long last = LAST_CONSUME.getOrDefault(player.getUUID(), Long.MIN_VALUE);
        final long cooldown = Math.max(0, Config.OXYGEN_CONSUMPTION_SLOW_COOLDOWN_TICKS.get());
        if (now - last < cooldown)
        {
            return false;
        }
        LAST_CONSUME.put(player.getUUID(), now);
        return true;
    }

    /**
     * A working ventilation vent calls this once per second. The short expiry
     * keeps the supply valid across tick ordering and stops shortly after the
     * vent is broken or its shaft is blocked.
     */
    public static void markFreshAir(ServerPlayer player, int ticks)
    {
        if (player.level().isClientSide())
        {
            return;
        }
        FRESH_AIR_UNTIL.put(player.getUUID(),
            player.level().getGameTime() + Math.max(20, ticks));
    }

    public static ItemStack findRespirator(Player player)
    {
        return CuriosApi.getCuriosInventory(player)
            .map(handler ->
            {
                for (SlotResult result : handler.findCurios(ModItems.RESPIRATOR.get()))
                {
                    if (!result.slotContext().cosmetic())
                    {
                        return result.stack();
                    }
                }
                return ItemStack.EMPTY;
            })
            .orElse(ItemStack.EMPTY);
    }

    /**
     * Refills respirators that are not currently worn. Only the player's main
     * inventory and offhand are scanned; a respirator inside a container does
     * not recharge until it is taken out into the inventory.
     */
    private static void refillUnequippedRespirators(ServerPlayer player, boolean freshAir)
    {
        if (!freshAir)
        {
            return;
        }
        final int amount = Math.max(1, (int) Math.round(Config.RESPIRATOR_REFILL_PER_SECOND.get()));
        refillRespiratorStacks(player.getInventory().items, amount);
        refillRespiratorStacks(player.getInventory().offhand, amount);
    }

    private static void refillRespiratorStacks(Iterable<ItemStack> stacks, int amount)
    {
        for (ItemStack stack : stacks)
        {
            if (!(stack.getItem() instanceof RespiratorItem))
            {
                continue;
            }
            final int air = RespiratorItem.getAir(stack);
            if (air < RespiratorItem.MAX_AIR)
            {
                RespiratorItem.setAir(stack, Math.min(RespiratorItem.MAX_AIR, air + amount));
            }
        }
    }

    private static void applyEffects(ServerPlayer player, float oxygen, float max)
    {
        if (max <= 0.0F)
        {
            return;
        }
        final float percent = oxygen / max;
        if (percent < (float) (double) Config.OXYGEN_FATIGUE_PERCENT.get())
        {
            addEffect(player, MobEffects.DIG_SLOWDOWN, 60, 0);
        }
        if (percent < (float) (double) Config.OXYGEN_WEAKNESS_PERCENT.get())
        {
            addEffect(player, MobEffects.DIG_SLOWDOWN, 60, 1);
            addEffect(player, MobEffects.WEAKNESS, 60, 0);
        }
        if (percent < (float) (double) Config.OXYGEN_CRITICAL_PERCENT.get())
        {
            addEffect(player, MobEffects.MOVEMENT_SLOWDOWN, 60, 0);
            if (player.tickCount % 80 == 0)
            {
                addEffect(player, MobEffects.CONFUSION, 40, 0);
                addEffect(player, MobEffects.BLINDNESS, 40, 0);
            }
        }
    }

    private static void applySuffocation(ServerPlayer player, BreathData data)
    {
        final long now = player.level().getGameTime();
        if (data.getGraceUntil() <= 0L)
        {
            data.setGraceUntil(now + Config.OXYGEN_SUFFOCATION_GRACE_TICKS.get());
        }

        addEffect(player, MobEffects.BLINDNESS, 60, 0);
        addEffect(player, MobEffects.MOVEMENT_SLOWDOWN, 60, 1);

        if (now < data.getGraceUntil())
        {
            return;
        }
        if (now - data.getLastDamage() < Config.OXYGEN_DAMAGE_INTERVAL_TICKS.get())
        {
            return;
        }

        data.setLastDamage(now);
        float amount = (float) (double) Config.OXYGEN_DAMAGE_AMOUNT.get();
        if (Config.OXYGEN_LEAVES_ONE_HEART.get())
        {
            amount = Math.min(amount, player.getHealth() - 1.0F);
        }
        if (amount > 0.0F)
        {
            player.hurt(player.damageSources().source(ModDamageTypes.HYPOXIA), amount);
        }
    }

    private static void addEffect(ServerPlayer player, Holder<MobEffect> effect, int duration, int amplifier)
    {
        player.addEffect(new MobEffectInstance(effect, duration, amplifier, false, false, true));
    }

    public static boolean appliesTo(ServerPlayer player)
    {
        final String dimension = player.level().dimension().location().toString();
        for (String allowed : Config.OXYGEN_DIMENSIONS.get())
        {
            if ("*".equals(allowed) || allowed.equals(dimension))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether the breath system is responsible for this player right now.
     * Other dimensions keep their original toxin-only behavior.
     */
    public static boolean isActiveFor(ServerPlayer player)
    {
        return Config.OXYGEN_ENABLED.get() && appliesTo(player);
    }

    public static float getOxygen(ServerPlayer player)
    {
        return BreathData.get(player).getOxygen(Config.BREATH_MAX.get());
    }

    public static void onLogin(ServerPlayer player)
    {
        final float max = Config.BREATH_MAX.get();
        final BreathData data = BreathData.get(player);
        if (data.getOxygen(max) <= 0.0F)
        {
            data.setOxygen(max);
        }
        data.setGraceUntil(player.level().getGameTime() + Config.OXYGEN_LOGIN_GRACE_TICKS.get());
        data.setLastDamage(0L);
        data.setLastWarning(0);
        data.setLastEnvironment(-1);
    }

    public static void onRespawn(ServerPlayer player)
    {
        final float max = Config.BREATH_MAX.get();
        BreathData.get(player).reset(max,
            player.level().getGameTime() + Config.OXYGEN_RESPAWN_GRACE_TICKS.get());
    }

    public static void onDimensionChanged(ServerPlayer player)
    {
        BreathData.get(player).setGraceUntil(
            player.level().getGameTime() + Config.OXYGEN_LOGIN_GRACE_TICKS.get());
        BreathData.get(player).setLastEnvironment(-1);
    }

    public static void clear(UUID playerId)
    {
        FRESH_AIR_UNTIL.remove(playerId);
        LAST_CONSUME.remove(playerId);
    }

    public static void clearAll()
    {
        FRESH_AIR_UNTIL.clear();
        LAST_CONSUME.clear();
    }
}
