package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.Config;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class CaravanGuard extends Wolf
{
    private int missingLeaderTicks;

    public CaravanGuard(EntityType<? extends CaravanGuard> type, Level level)
    {
        super(type, level);
        setPersistenceRequired();
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    public void aiStep()
    {
        super.aiStep();
        if (level() instanceof ServerLevel server && tickCount % 10 == 0)
            missingLeaderTicks = MerchantCaravan.updateMember(server, this, missingLeaderTicks);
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
