package com.vaporeora.vaporeoramod.content.toxic;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.breath.BreathManager;
import com.vaporeora.vaporeoramod.content.breath.RespiratorItem;
import com.vaporeora.vaporeoramod.content.breath.TentManager;
import com.vaporeora.vaporeoramod.recipe.RoastingHazard;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

/**
 * Server-side toxin handling. Doses and chronic points now live in the player's
 * persistent data, so they survive logout, death and dimension changes.
 */
public final class ToxinExposureManager
{
    private static final int EXPOSURE_INTERVAL = 20;
    private static final int FUME_MARK_TICKS = 40;
    private static final Set<UUID> EXPOSED_THIS_SECOND = new HashSet<>();
    private static final Map<UUID, Long> FUME_UNTIL = new HashMap<>();

    private ToxinExposureManager()
    {
    }

    public static void addExposure(ServerPlayer player, RoastingHazard hazard, int amount)
    {
        if (hazard == RoastingHazard.NONE)
        {
            return;
        }

        EXPOSED_THIS_SECOND.add(player.getUUID());
        final ToxinData data = ToxinData.get(player);
        data.markExposure(player, hazard);
        if (amount > 0)
        {
            data.addAcute(hazard, amount);
        }
    }

    public static int getExposure(Player player, RoastingHazard hazard)
    {
        return ToxinData.get(player).getAcute(hazard);
    }

    public static void reset(Player player, RoastingHazard hazard)
    {
        ToxinData.get(player).setAcute(hazard, 0);
    }

    public static int getChronicPoints(Player player, RoastingHazard hazard)
    {
        return ToxinData.get(player).getChronic(hazard);
    }

    public static int getChronicStage(Player player, RoastingHazard hazard)
    {
        return ToxinData.get(player).getStage(hazard);
    }

    public static void markSymptoms(ServerPlayer player, RoastingHazard hazard, int durationTicks)
    {
        ToxinData.get(player).markSymptoms(player, hazard, durationTicks);
    }

    /**
     * Any active poisoning, whether acute symptoms/dose or a developed chronic
     * stage, slows healing. Used by the LivingHealEvent hook.
     */
    public static boolean hasAnyToxin(Player player)
    {
        final ToxinData data = ToxinData.get(player);
        for (RoastingHazard hazard : RoastingHazard.values())
        {
            if (hazard == RoastingHazard.NONE)
            {
                continue;
            }
            if (data.getAcute(hazard) > 0
                || data.getStage(hazard) > 0
                || data.isSymptomActive(player, hazard))
            {
                return true;
            }
        }
        return false;
    }

    public static void addChronicPoint(ServerPlayer player, RoastingHazard hazard)
    {
        final ToxinData data = ToxinData.get(player);
        final int before = data.getStage(hazard);
        if (data.tryAddChronicPoint(player, hazard))
        {
            final int after = data.getStage(hazard);
            if (after > before)
            {
                player.displayClientMessage(
                    Component.translatable("message.vaporeora.chronic.worsened." + hazard.getSerializedName()), true);
            }
        }
    }

    /**
     * One second of exposure from any fume source. Applies mask protection,
     * accumulates the dose and triggers the symptoms once the hazard-specific
     * delay is reached. Shared by the furnace's local cloud and a smoke vent.
     */
    public static void expose(ServerPlayer player, RoastingHazard hazard)
    {
        if (hazard == RoastingHazard.NONE)
        {
            return;
        }
        if (Config.OXYGEN_TENT_BLOCKS_SMOKE.get() && TentManager.isInsideSealedTent(player))
        {
            // A closed tent is airtight: no fume dose and no fume marker.
            return;
        }

        // Mark the fume cloud even when a full respirator filters all of it.
        // The breath system uses this to stop refilling the respirator while
        // the player is still standing in toxic smoke.
        FUME_UNTIL.put(player.getUUID(), player.level().getGameTime() + FUME_MARK_TICKS);

        final ItemStack mask = findMask(player);
        final double protection;
        if (mask.isEmpty())
        {
            protection = 0.0;
        }
        else if (mask.is(ModItems.RESPIRATOR.get()))
        {
            // The respirator only filters while it still has stored air. Once
            // the bladder is empty the player is breathing the smoke directly,
            // so poisoning can start even though the item is still equipped.
            protection = RespiratorItem.getAir(mask) > 0
                ? Config.RESPIRATOR_FUME_PROTECTION.get()
                : 0.0;
        }
        else
        {
            protection = Config.CLOTH_MASK_PROTECTION.get() * hazard.maskProtectionFactor();
        }
        if (protection >= 1.0)
        {
            // A full respirator filters the fume completely, so the player is
            // not considered exposed at all (no dose, no chronic pause).
            return;
        }
        if (BreathManager.isActiveFor(player) && BreathManager.getOxygen(player) > 0.0F)
        {
            // The player still has breath to hold (or is breathing from the
            // respirator). The smoke only starts poisoning once that buffer
            // is exhausted and the player is still standing in the cloud.
            return;
        }
        final int exposure = Math.max(0, (int) Math.round(EXPOSURE_INTERVAL * (1.0 - protection)));

        addExposure(player, hazard, exposure);

        final int delay = Math.max(20, (int) Math.round(
            Config.ROASTING_FURNACE_HAZARD_DELAY_TICKS.get() * hazard.exposureDelayMultiplier()));
        if (getExposure(player, hazard) >= delay)
        {
            ToxinSymptoms.applyAcute(player, hazard);
            reset(player, hazard);
            addChronicPoint(player, hazard);
        }
    }

    /**
     * Runs once per second: mask wear, acute dose decay in fresh air, slow
     * natural chronic recovery and the light chronic symptom pulses.
     */
    public static void tickPlayer(ServerPlayer player)
    {
        final boolean exposed = EXPOSED_THIS_SECOND.remove(player.getUUID());
        if (exposed)
        {
            damageMask(player);
        }

        final ToxinData data = ToxinData.get(player);
        if (!exposed)
        {
            data.decayAcute(Math.max(0, Config.ROASTING_FURNACE_HAZARD_DECAY_PER_SECOND.get()));
        }
        data.naturalHeal(player);
        ToxinSymptoms.applyChronic(player, data);
    }

    /**
     * Applies a medicine and sends its result message. Returns false when the
     * player had nothing for that medicine to treat, in which case the item is
     * not consumed.
     */
    public static boolean useMedicine(ServerPlayer player, MedicineType type)
    {
        if (type == MedicineType.ACTIVATED_CHARCOAL)
        {
            return useActivatedCharcoal(player, type);
        }

        final RoastingHazard hazard = type.target();
        final ToxinData data = ToxinData.get(player);
        final boolean acute = data.getAcute(hazard) > 0 || data.isSymptomActive(player, hazard);
        final boolean chronic = data.getChronic(hazard) > 0;

        if (!acute && !chronic)
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.medicine.no_target"), true);
            return false;
        }

        final MutableComponent message = Component.translatable(type.usedKey());
        boolean didSomething = false;
        if (acute)
        {
            if (type.curesAcute())
            {
                data.setAcute(hazard, 0);
                data.clearSymptoms(hazard);
                ToxinSymptoms.clearAcuteEffects(player, hazard);
                message.append(Component.translatable("message.vaporeora.medicine.acute_cured"));
            }
            else
            {
                data.multiplyAcute(hazard, 0.75);
                data.halveSymptoms(player, hazard);
                ToxinSymptoms.relieve(player, hazard);
                message.append(Component.translatable("message.vaporeora.medicine.relieved"));
            }
            didSomething = true;
        }

        if (chronic && type.usesCourse())
        {
            final ToxinData.CourseResult result = data.tryCourseDose(player, hazard);
            switch (result)
            {
                case OK ->
                {
                    didSomething = true;
                    final int remaining = data.getChronic(hazard);
                    message.append(remaining <= 0
                        ? Component.translatable("message.vaporeora.course.complete")
                        : Component.translatable("message.vaporeora.course.progress", remaining));
                }
                case PAUSED_EXPOSURE -> message.append(Component.translatable("message.vaporeora.course.paused"));
                case ALREADY_TODAY -> message.append(Component.translatable("message.vaporeora.course.already_today"));
                case NO_CHRONIC ->
                {
                }
            }
        }

        player.displayClientMessage(message, true);
        return didSomething;
    }

    private static boolean useActivatedCharcoal(ServerPlayer player, MedicineType type)
    {
        final ToxinData data = ToxinData.get(player);
        boolean hasAcute = false;
        for (RoastingHazard hazard : RoastingHazard.values())
        {
            if (hazard != RoastingHazard.NONE && data.getAcute(hazard) > 0)
            {
                hasAcute = true;
                break;
            }
        }
        if (!hasAcute)
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.medicine.no_target"), true);
            return false;
        }

        data.multiplyAllAcute(0.8);
        player.displayClientMessage(Component.translatable(type.usedKey()), true);
        return true;
    }

    /**
     * Returns the clean cloth mask or respirator in a non-cosmetic Curios
     * mask slot, or an empty stack. The respirator is the upgrade path: it
     * filters fume and also stores breathable air.
     */
    public static ItemStack findMask(Player player)
    {
        return CuriosApi.getCuriosInventory(player)
            .map(handler ->
            {
                for (SlotResult result : handler.findCurios(ModItems.CLOTH_MASK.get()))
                {
                    if (!result.slotContext().cosmetic())
                    {
                        return result.stack();
                    }
                }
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
     * Whether the player has a clean mask or respirator in a non-cosmetic
     * Curios slot.
     */
    public static boolean isWearingMask(Player player)
    {
        return !findMask(player).isEmpty();
    }

    private static void damageMask(ServerPlayer player)
    {
        final ICuriosItemHandler handler = CuriosApi.getCuriosInventory(player).orElse(null);
        if (handler == null)
        {
            return;
        }

        SlotResult equipped = null;
        for (SlotResult candidate : handler.findCurios(ModItems.CLOTH_MASK.get()))
        {
            if (!candidate.slotContext().cosmetic())
            {
                equipped = candidate;
                break;
            }
        }
        if (equipped == null)
        {
            return;
        }

        final ItemStack mask = equipped.stack();
        if (!mask.isDamageableItem())
        {
            return;
        }

        final int nextDamage = mask.getDamageValue() + 1;
        if (nextDamage < mask.getMaxDamage())
        {
            mask.setDamageValue(nextDamage);
            return;
        }

        // The mask is saturated: remove it from the Curios slot and turn it
        // into the dirty variant, which has to be washed in a barrel.
        final SlotContext slot = equipped.slotContext();
        handler.setEquippedCurio(slot.identifier(), slot.index(), ItemStack.EMPTY);
        final ItemStack dirty = new ItemStack(ModItems.DIRTY_CLOTH_MASK.get());
        if (!player.getInventory().add(dirty))
        {
            player.drop(dirty, false);
        }
        player.displayClientMessage(Component.translatable("message.vaporeora.cloth_mask.clogged"), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK,
            SoundSource.PLAYERS, 0.8F, 0.9F);
    }

    /**
     * Whether the player was in a toxic fume cloud within the last couple of
     * seconds. Used to stop respirator refills while the player is still
     * standing in smoke, even if the mask filters it completely.
     */
    public static boolean isInFume(Player player)
    {
        final Long until = FUME_UNTIL.get(player.getUUID());
        return until != null && player.level().getGameTime() < until;
    }

    public static void clear(UUID playerId)
    {
        EXPOSED_THIS_SECOND.remove(playerId);
        FUME_UNTIL.remove(playerId);
    }

    public static void clearAll()
    {
        EXPOSED_THIS_SECOND.clear();
        FUME_UNTIL.clear();
    }
}
