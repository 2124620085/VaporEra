package com.vaporeora.vaporeoramod.content.qol.fishing;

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
import net.minecraft.world.entity.EquipmentSlot;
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
    public InteractionResult useOn(UseOnContext context)
    {
        final Player player = context.getPlayer();
        if (player == null)
        {
            return InteractionResult.PASS;
        }

        if (!context.getLevel().getFluidState(context.getClickedPos()).is(TFCTags.Fluids.ANY_INFINITE_WATER))
        {
            return InteractionResult.PASS;
        }

        if (context.getLevel().isClientSide())
        {
            return InteractionResult.SUCCESS;
        }

        final int caught = catchFish(
            (ServerLevel) context.getLevel(),
            player,
            context.getItemInHand(),
            Vec3.atCenterOf(context.getClickedPos()),
            context.getHand()
        );
        if (caught == 0)
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.fishing_net.empty"), true);
        }
        return InteractionResult.SUCCESS;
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

        final int durabilityLeft = stack.getMaxDamage() - stack.getDamageValue();
        final int limit = Math.min(material.maxFish(), Math.max(0, durabilityLeft));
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

        if (caught > 0)
        {
            stack.hurtAndBreak(caught, player,
                hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            player.getCooldowns().addCooldown(this, material.cooldownTicks());
            level.playSound(null, player.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE,
                SoundSource.PLAYERS, 1.0f, 1.0f);
        }
        return caught;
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
