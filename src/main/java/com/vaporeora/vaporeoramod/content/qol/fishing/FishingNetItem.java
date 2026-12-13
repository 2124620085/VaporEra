package com.vaporeora.vaporeoramod.content.qol.fishing;

import com.vaporeora.vaporeoramod.content.agriculture.pond.AlgaePondControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import com.vaporeora.vaporeoramod.content.agriculture.pond.AlgaeMatBlock;
import java.util.Comparator;
import java.util.List;
import com.vaporeora.vaporeoramod.content.animal.CarcassEvents;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.TFCTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Tiered fishing net. Right-click a small TFC fish or a water block to catch
 * every small fish inside the tier's radius, up to the tier's limit.
 */
public class FishingNetItem extends Item
{
    private final FishingNetMaterial material;

    public FishingNetItem(FishingNetMaterial material, Properties properties)
    {
        super(properties.durability(material.durability()));
        this.material = material;
    }

    public FishingNetMaterial material()
    {
        return material;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)
    {
        final var stack = player.getItemInHand(hand);
        final var hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection() != Direction.UP
            || !level.getFluidState(hit.getBlockPos()).is(TFCTags.Fluids.ANY_INFINITE_WATER))
            return InteractionResultHolder.pass(stack);
        return new InteractionResultHolder<>(cast(level, player, hand, hit.getBlockPos(), true), stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        final Player player = context.getPlayer();
        final Level level = context.getLevel();
        final BlockPos pos = context.getClickedPos();
        if (player != null && level.getBlockState(pos).getBlock() instanceof AlgaeMatBlock)
            return cast(level, player, context.getHand(), pos.below(), true);
        if (player == null || !level.getFluidState(pos).is(TFCTags.Fluids.ANY_INFINITE_WATER)) return InteractionResult.PASS;
        // A submerged block can receive useOn before the fluid ray is evaluated.
        final var hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.UP
            && level.getFluidState(hit.getBlockPos()).is(TFCTags.Fluids.ANY_INFINITE_WATER))
            return cast(level, player, context.getHand(), hit.getBlockPos(), true);
        return cast(level, player, context.getHand(), pos, false);
    }

    private InteractionResult cast(Level level, Player player, InteractionHand hand, BlockPos pos, boolean surface)
    {
        final ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty() || player.getCooldowns().isOnCooldown(this)) return InteractionResult.FAIL;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (surface)
        {
            final int caught = AlgaePondControllerBlockEntity.castNet(server, pos, player, stack, catchLimit(stack));
            if (caught >= 0)
            {
                if (caught > 0)
                {
                    server.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5,
                        8, 0.25, 0.2, 0.25, 0.05);
                    finishCatch(server, player, stack, hand, caught);
                }
                return InteractionResult.SUCCESS;
            }
        }
        if (level.getBlockState(pos.above()).getBlock() instanceof AlgaeMatBlock) return InteractionResult.FAIL;
        if (catchFish(server, player, stack, Vec3.atCenterOf(pos), hand) == 0)
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.fishing_net.empty"), true);
        }
        return InteractionResult.SUCCESS;
    }

    private int catchLimit(ItemStack stack)
    {
        return Math.min(material.maxFish(), Math.max(0, stack.getMaxDamage() - stack.getDamageValue()));
    }

    /**
     * Catch up to the tier's limit of small fish inside a sphere. Drops are
     * resolved through TFC's entity loot table with the player as the killer,
     * so a fish in the carcass tag can be carried whole with its food inside.
     *
     * @return the number of fish caught
     */
    public int catchFish(ServerLevel level, Player player, ItemStack stack, Vec3 center, InteractionHand hand)
    {
        if (player.getCooldowns().isOnCooldown(this))
        {
            return 0;
        }

        final int limit = catchLimit(stack);
        if (limit <= 0)
        {
            return 0;
        }

        final AABB area = new AABB(center, center).inflate(material.range());
        final List<Entity> fish = level.getEntitiesOfClass(Entity.class, area, entity ->
            entity.getType().is(ModTags.Entities.FISHING_NET_CATCHABLE)
                && isInFishWater(entity)
                && player.hasLineOfSight(entity)
        );
        fish.sort(Comparator.comparingDouble(entity -> entity.position().distanceToSqr(center)));

        int caught = 0;
        for (Entity entity : fish)
        {
            if (caught >= limit)
            {
                break;
            }

            final LootTable table = level.getServer().reloadableRegistries()
                .getLootTable(entity.getType().getDefaultLootTable());
            final LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, entity)
                .withParameter(LootContextParams.ORIGIN, entity.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, player.damageSources().playerAttack(player))
                .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, player)
                .withOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER, player)
                .create(LootContextParamSets.ENTITY);

            final List<ItemStack> drops = table.getRandomItems(params);
            final ItemStack carcass = entity instanceof LivingEntity living
                ? CarcassEvents.packDrops(living, drops)
                : ItemStack.EMPTY;
            if (!carcass.isEmpty())
            {
                player.getInventory().placeItemBackInInventory(carcass);
            }
            else
            {
                for (ItemStack drop : drops)
                {
                    player.getInventory().placeItemBackInInventory(drop);
                }
            }

            level.sendParticles(
                ParticleTypes.SPLASH,
                entity.getX(), entity.getY() + 0.2, entity.getZ(),
                8, 0.25, 0.2, 0.25, 0.05
            );
            entity.discard();
            caught++;
        }

        if (caught > 0) finishCatch(level, player, stack, hand, caught);
        return caught;
    }

    private void finishCatch(ServerLevel level, Player player, ItemStack stack, InteractionHand hand, int caught)
    {
        stack.hurtAndBreak(caught, player, Player.getSlotForHand(hand));
        player.getCooldowns().addCooldown(this, material.cooldownTicks());
        level.playSound(null, player.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE,
            SoundSource.PLAYERS, 1.0f, 1.0f);
    }

    private static boolean isInFishWater(Entity entity)
    {
        return entity.isInWater()
            || entity.level().getFluidState(entity.blockPosition()).is(TFCTags.Fluids.ANY_INFINITE_WATER);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable("tooltip.vaporeora.fishing_net.range", material.range())
            .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.fishing_net.max", material.maxFish())
            .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.fishing_net.durability")
            .withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
