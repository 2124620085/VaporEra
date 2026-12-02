package com.vaporeora.vaporeoramod.content.animal;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.tool.treatment.ToolTreatmentHelper;
import com.vaporeora.vaporeoramod.registry.ModTags;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.component.heat.Heat;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.common.component.heat.HeatDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Quenches a hot metal knife that is thrown into water or oil.
 *
 * <p>Water cools quickly and gives {@link KnifeTrait#CUTTING}; oil cools slowly
 * and gives {@link KnifeTrait#SKINNING}. The knife must reach the forging
 * temperature of its own metal, so a steel knife needs a charcoal forge while a
 * copper knife can be quenched from a firepit. Quenching again replaces the
 * previous trait.</p>
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class KnifeQuenchEvents
{
    /**
     * Item entities can be numerous. A knife only needs to be checked a few
     * times per second, not every tick.
     */
    private static final int CHECK_INTERVAL = 5;

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event)
    {
        if (!(event.getEntity() instanceof ItemEntity itemEntity))
        {
            return;
        }

        final Level level = itemEntity.level();
        if (itemEntity.isRemoved() || level.isClientSide || itemEntity.tickCount % CHECK_INTERVAL != 0)
        {
            return;
        }

        final ItemStack stack = itemEntity.getItem();
        if (stack.isEmpty() || !stack.is(ModTags.Items.KNIVES) || !HeatCapability.has(stack))
        {
            return;
        }

        // A knife with an active clay/carburizing treatment must use the barrel
        // hold so the treatment state is advanced instead of a skinning/cutting
        // trait being applied.
        if (ToolTreatmentHelper.hasActiveTreatment(stack))
        {
            return;
        }

        final HeatDefinition definition = HeatCapability.getDefinition(stack);
        if (definition == null)
        {
            return;
        }

        final float required = Config.KNIFE_QUENCH_REQUIRES_FORGING_TEMPERATURE.get()
            ? definition.forgingTemperature()
            : Heat.HOT.getMin();
        if (HeatCapability.getTemperature(stack) < required)
        {
            return;
        }

        final FluidState fluid = fluidAt(level, itemEntity);
        if (fluid.isEmpty())
        {
            return;
        }

        final KnifeQuenchMedium medium = KnifeQuenchMedium.fromFluid(fluid);
        if (medium == null)
        {
            return;
        }
        final KnifeTrait trait = medium.trait();

        final KnifeTrait current = KnifeTraits.get(stack);
        if (current == trait || (current != KnifeTrait.NONE && !Config.KNIFE_QUENCH_ALLOW_REQUENCH.get()))
        {
            // Already quenched this way, or re-quenching is disabled. Cool the
            // knife down so it does not keep passing the heat check.
            coolKnife(itemEntity, stack);
            return;
        }

        KnifeTraits.set(stack, trait);
        coolKnife(itemEntity, stack);

        level.playSound(null, itemEntity.blockPosition(), SoundEvents.FIRE_EXTINGUISH,
            SoundSource.BLOCKS, 1.0f, trait == KnifeTrait.CUTTING ? 0.7f : 0.5f);

        if (itemEntity.getOwner() instanceof Player player)
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.knife_quench.success",
                Component.translatable(trait.nameKey()).withStyle(trait.color())), true);
        }

        final ParticleOptions particle = medium.particle();
        if (particle != null && level instanceof ServerLevel serverLevel)
        {
            serverLevel.sendParticles(particle,
                itemEntity.getX(), itemEntity.getY() + 0.2, itemEntity.getZ(),
                12, 0.25, 0.2, 0.25, 0.02);
        }
    }

    private static void coolKnife(ItemEntity itemEntity, ItemStack stack)
    {
        HeatCapability.setTemperature(stack, 0);
        // Push a copy back to the entity so the changed components are marked
        // dirty and synchronised to clients that can see the item entity.
        itemEntity.setItem(stack.copy());
    }

    /**
     * Looks for a fluid at the item's position. Water pushes items to the
     * surface, while other fluids let them sink, so several nearby block
     * positions are checked instead of only {@link ItemEntity#blockPosition()}.
     */
    private static FluidState fluidAt(Level level, ItemEntity entity)
    {
        final double x = entity.getX();
        final double y = entity.getY();
        final double z = entity.getZ();

        final BlockPos[] candidates = new BlockPos[]{
            BlockPos.containing(x, y + 0.1, z),
            BlockPos.containing(entity.getBoundingBox().getCenter()),
            entity.blockPosition(),
            BlockPos.containing(entity.getBoundingBox().getCenter()).above()
        };

        for (BlockPos pos : candidates)
        {
            final FluidState state = level.getFluidState(pos);
            if (!state.isEmpty())
            {
                return state;
            }
        }
        return level.getFluidState(BlockPos.containing(x, y + 0.1, z));
    }

    private KnifeQuenchEvents() {}
}
