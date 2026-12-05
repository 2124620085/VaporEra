package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.Config;
import net.dries007.tfc.common.entities.livestock.horse.TFCMule;
import net.dries007.tfc.util.calendar.ICalendar;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class CaravanMule extends TFCMule
{
    private int missingLeaderTicks;

    public CaravanMule(EntityType<? extends CaravanMule> type, Level level)
    {
        super(type, level);
        setPersistenceRequired();
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    void ensureAdult()
    {
        if (isBaby())
        {
            final long ticksToAdulthood = (long) getDaysToAdulthood() * ICalendar.PLAYER_TICKS_IN_DEFAULT_DAY;
            setBirthTick(calendar().getTicks() - ticksToAdulthood - 1);
        }
    }

    @Override
    public void aiStep()
    {
        super.aiStep();
        if (level() instanceof ServerLevel server && tickCount % 10 == 0)
        {
            ensureAdult();
            missingLeaderTicks = MerchantCaravan.updateMember(server, this, missingLeaderTicks);
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) { return InteractionResult.CONSUME; }

    @Override
    public boolean canBeLeashed() { return false; }

    @Override
    public boolean isInvulnerableTo(DamageSource source)
    {
        return Config.TRADE_MERCHANT_INVULNERABLE.get() || super.isInvulnerableTo(source);
    }

    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {}
}
