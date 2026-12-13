package com.vaporeora.vaporeoramod.content.animal;

import com.vaporeora.vaporeoramod.content.trade.TradeQuality;
import com.vaporeora.vaporeoramod.content.trade.TradeQualityHelper;
import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarPreservation;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.component.food.FoodTrait;
import net.dries007.tfc.common.component.size.IItemSize;
import net.dries007.tfc.common.component.size.Size;
import net.dries007.tfc.common.component.size.Weight;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.List;

/**
 * A carried carcass. Contents live on the item stack, so picking it up,
 * carrying it, or putting it on a future butcher's block never loses loot.
 *
 * <p>Small fish have their own TFC size and weight. Other carcasses are
 * huge and very heavy.</p>
 */
public class CarcassItem extends BlockItem implements IItemSize
{
    public CarcassItem(Block block, Item.Properties properties)
    {
        super(block, properties);
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state)
    {
        final ResourceLocation species = getSpecies(context.getItemInHand());
        return species == null ? super.placeBlock(context, state)
            : CarcassBlock.placeWithFootprint(context.getLevel(), context.getClickedPos(), state, species);
    }

    public static ItemStack preview(@Nullable ResourceLocation species)
    {
        final ItemStack stack = new ItemStack(ModItems.CARCASS.get());
        setSpecies(stack, species);
        return stack;
    }

    @Override
    public Size getSize(ItemStack stack)
    {
        return isSmallFish(getSpecies(stack)) ? Size.SMALL : Size.HUGE;
    }

    @Override
    public Weight getWeight(ItemStack stack)
    {
        return isSmallFish(getSpecies(stack)) ? Weight.LIGHT : Weight.VERY_HEAVY;
    }

    public static boolean isSmallFish(@Nullable ResourceLocation species)
    {
        return species != null && BuiltInRegistries.ENTITY_TYPE.getOptional(species)
            .map(type -> type.is(TFCTags.Entities.SMALL_FISH)).orElse(false);
    }

    public static ItemStack createFromDrops(ResourceLocation species, List<ItemStack> drops)
    {
        final ItemStack carcass = createFromDrops(drops);
        if (!carcass.isEmpty())
        {
            setSpecies(carcass, species);
        }
        return carcass;
    }

    /**
     * Merge the death drops into a compact slot list and store them on a new
     * carcass item. Identical stacks are merged so a normal animal only uses a
     * handful of slots.
     */
    public static ItemStack createFromDrops(List<ItemStack> drops)
    {
        return createFromDrops(drops, 0);
    }

    public static ItemStack createFromDrops(List<ItemStack> drops, int blood)
    {
        return createFromDrops(drops, blood, true, TradeQuality.NONE);
    }

    static ItemStack createFromDrops(List<ItemStack> drops, int blood, boolean ageContents, TradeQuality quality)
    {
        final NonNullList<ItemStack> merged = NonNullList.withSize(CarcassBlockEntity.CONTENT_SLOTS, ItemStack.EMPTY);

        for (ItemStack drop : drops)
        {
            if (drop.isEmpty())
            {
                continue;
            }

            ItemStack remaining = drop.copy();
            TradeQualityHelper.apply(remaining, quality);
            for (int i = 0; i < merged.size() && !remaining.isEmpty(); i++)
            {
                final ItemStack existing = merged.get(i);
                if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, remaining))
                {
                    final int room = existing.getMaxStackSize() - existing.getCount();
                    if (room > 0)
                    {
                        final int moved = Math.min(room, remaining.getCount());
                        existing.grow(moved);
                        remaining.shrink(moved);
                    }
                }
            }

            if (remaining.isEmpty())
            {
                continue;
            }

            for (int i = 0; i < merged.size(); i++)
            {
                if (merged.get(i).isEmpty())
                {
                    merged.set(i, remaining);
                    remaining = ItemStack.EMPTY;
                    break;
                }
            }
            if (!remaining.isEmpty())
            {
                // Keep the source drops intact if an addon produces more than can be stored.
                return ItemStack.EMPTY;
            }
        }

        return createWithContents(ItemContainerContents.fromItems(merged), blood, ageContents);
    }

    public static ItemStack createWithContents(ItemContainerContents contents)
    {
        return createWithContents(contents, 0);
    }

    public static ItemStack createWithContents(ItemContainerContents contents, int blood)
    {
        return createWithContents(contents, blood, true);
    }

    static ItemStack createWithContents(ItemContainerContents contents, int blood, boolean ageContents)
    {
        final ItemStack stack = new ItemStack(ModItems.CARCASS.get());
        if (contents.getSlots() > 0)
        {
            stack.set(ModDataComponents.CARCASS_CONTENTS.get(), ageContents ? withAgingTrait(contents) : contents);
        }
        if (blood > 0)
        {
            stack.set(ModDataComponents.CARCASS_BLOOD.get(), blood);
        }
        return stack;
    }

    private static ItemContainerContents withAgingTrait(ItemContainerContents contents)
    {
        if (contents.getSlots() == 0)
        {
            return contents;
        }

        final NonNullList<ItemStack> list = NonNullList.withSize(
            Math.max(CarcassBlockEntity.CONTENT_SLOTS, contents.getSlots()), ItemStack.EMPTY);
        contents.copyInto(list);
        CarcassFreshness.applyAgingTrait(list);
        return ItemContainerContents.fromItems(list);
    }

    public static int getBlood(ItemStack carcass)
    {
        return carcass.getOrDefault(ModDataComponents.CARCASS_BLOOD.get(), 0);
    }

    @Nullable
    public static ResourceLocation getSpecies(ItemStack carcass)
    {
        return carcass.get(ModDataComponents.CARCASS_SPECIES.get());
    }

    public static void setSpecies(ItemStack carcass, @Nullable ResourceLocation species)
    {
        if (species != null)
        {
            carcass.set(ModDataComponents.CARCASS_SPECIES.get(), species);
        }
    }

    @Override
    public Component getName(ItemStack stack)
    {
        final ResourceLocation species = getSpecies(stack);
        return species == null ? super.getName(stack)
            : Component.translatable("item.vaporeora.carcass.species",
                Component.translatable(species.toLanguageKey("entity")));
    }

    public static void setBlood(ItemStack carcass, int blood)
    {
        if (blood <= 0)
        {
            carcass.remove(ModDataComponents.CARCASS_BLOOD.get());
        }
        else
        {
            carcass.set(ModDataComponents.CARCASS_BLOOD.get(), blood);
        }
    }

    /** Remove up to {@code amount} mB and return how much was actually removed. */
    public static int drainBlood(ItemStack carcass, int amount)
    {
        final int current = getBlood(carcass);
        final int drained = Math.min(current, Math.max(0, amount));
        if (drained > 0)
        {
            setBlood(carcass, current - drained);
        }
        return drained;
    }

    public static boolean isCarcass(ItemStack stack)
    {
        return stack.is(ModItems.CARCASS.get());
    }

    public static boolean isLootOnly(ItemStack stack)
    {
        return isLootOnly(getSpecies(stack));
    }

    static boolean isLootOnly(@Nullable ResourceLocation species)
    {
        return species != null && BuiltInRegistries.ENTITY_TYPE.getOptional(species)
            .map(CarcassItem::isLootOnly).orElse(false);
    }

    static boolean isLootOnly(EntityType<?> type)
    {
        return type.is(ModTags.Entities.LOOT_ONLY_CARCASS_ANIMALS) && !type.is(ModTags.Entities.CARCASS_ANIMALS);
    }

    /** 0 = fresh, 1 = fully rotten, derived from the TFC food inside. */
    public static float getFreshness(ItemStack carcass)
    {
        return isLootOnly(carcass) ? 0f : CarcassFreshness.decayOf(getContents(carcass));
    }

    public static boolean isRotten(ItemStack carcass)
    {
        return CarcassFreshness.isRotten(getFreshness(carcass));
    }

    /** Apply the hidden carcass aging trait to every food item inside. */
    public static boolean ensureAgingTrait(ItemStack carcass)
    {
        final ItemContainerContents contents = getContents(carcass);
        if (isLootOnly(carcass) || contents.getSlots() == 0)
        {
            return false;
        }

        final NonNullList<ItemStack> list = NonNullList.withSize(
            Math.max(CarcassBlockEntity.CONTENT_SLOTS, contents.getSlots()), ItemStack.EMPTY);
        contents.copyInto(list);

        if (CarcassFreshness.applyAgingTrait(list))
        {
            setContentsFromList(carcass, list);
            return true;
        }
        return false;
    }

    /**
     * Remove ice cellar storage traits from every item inside a carcass. These
     * traits are storage-only and must not travel with the carcass or be handed
     * to the player when the contents are taken out.
     */
    public static boolean sanitizeCellarTraits(ItemStack carcass)
    {
        return normalizeCellarTraits(carcass, null);
    }

    /**
     * Apply or clear an ice cellar container trait on everything inside a
     * carcass. A {@code null} trait clears storage traits.
     */
    public static boolean normalizeCellarTraits(ItemStack carcass, @Nullable Holder<FoodTrait> trait)
    {
        final ItemContainerContents contents = getContents(carcass);
        if (isLootOnly(carcass) || contents.getSlots() == 0)
        {
            return false;
        }

        final NonNullList<ItemStack> list = NonNullList.withSize(
            Math.max(CarcassBlockEntity.CONTENT_SLOTS, contents.getSlots()), ItemStack.EMPTY);
        contents.copyInto(list);

        boolean changed = false;
        for (ItemStack item : list)
        {
            if (!item.isEmpty())
            {
                changed |= IceCellarPreservation.normalizeStoredStack(item, trait);
            }
        }
        if (changed)
        {
            setContentsFromList(carcass, list);
        }
        return changed;
    }

    private static void setContentsFromList(ItemStack carcass, NonNullList<ItemStack> list)
    {
        final ItemContainerContents updated = ItemContainerContents.fromItems(list);
        if (updated.getSlots() == 0)
        {
            carcass.remove(ModDataComponents.CARCASS_CONTENTS.get());
        }
        else
        {
            carcass.set(ModDataComponents.CARCASS_CONTENTS.get(), updated);
        }
    }

    public static ItemContainerContents getContents(ItemStack carcass)
    {
        return carcass.getOrDefault(ModDataComponents.CARCASS_CONTENTS.get(), ItemContainerContents.EMPTY);
    }

    public static boolean isEmpty(ItemStack carcass)
    {
        return getContents(carcass).getSlots() == 0;
    }

    public static int getRemainingCount(ItemStack carcass)
    {
        int count = 0;
        for (ItemStack item : getContents(carcass).nonEmptyItems())
        {
            count += item.getCount();
        }
        return count;
    }

    public static ItemStack getNextItem(ItemStack carcass)
    {
        for (ItemStack item : getContents(carcass).nonEmptyItems())
        {
            return item.copyWithCount(1);
        }
        return ItemStack.EMPTY;
    }

    /**
     * Remove one item from the carcass stack's component and return it. The
     * stack is updated in place; the caller owns the stack in its slot/item
     * entity. Returns {@link ItemStack#EMPTY} if the carcass is already empty.
     */
    public static ItemStack extractOne(ItemStack carcass)
    {
        final ItemContainerContents contents = getContents(carcass);
        if (contents.getSlots() == 0)
        {
            return ItemStack.EMPTY;
        }

        final NonNullList<ItemStack> list = NonNullList.withSize(
            Math.max(CarcassBlockEntity.CONTENT_SLOTS, contents.getSlots()), ItemStack.EMPTY);
        contents.copyInto(list);

        for (int i = 0; i < list.size(); i++)
        {
            final ItemStack stack = list.get(i);
            if (!stack.isEmpty())
            {
                final ItemStack out = stack.copyWithCount(1);
                stack.shrink(1);
                if (stack.isEmpty())
                {
                    list.set(i, ItemStack.EMPTY);
                }

                final ItemContainerContents updated = ItemContainerContents.fromItems(list);
                if (updated.getSlots() == 0)
                {
                    carcass.remove(ModDataComponents.CARCASS_CONTENTS.get());
                }
                else
                {
                    carcass.set(ModDataComponents.CARCASS_CONTENTS.get(), updated);
                }
                return out;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    protected boolean updateCustomBlockEntityTag(BlockPos pos, Level level, @Nullable Player player, ItemStack stack, BlockState state)
    {
        boolean result = super.updateCustomBlockEntityTag(pos, level, player, stack, state);
        if (level.getBlockEntity(pos) instanceof CarcassBlockEntity carcass)
        {
            if (!level.isClientSide)
            {
                carcass.initializeFrom(stack);
            }
            result = true;
        }
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        super.appendHoverText(stack, context, tooltip, flag);

        final ItemContainerContents contents = stack.get(ModDataComponents.CARCASS_CONTENTS.get());
        if (contents == null || contents.getSlots() == 0)
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.carcass.empty").withStyle(ChatFormatting.GRAY));
        }
        else
        {
            int count = 0;
            for (ItemStack item : contents.nonEmptyItems())
            {
                count += item.getCount();
                if (item.is(ModItems.FISH_FAT.get()) || item.is(ModItems.FISH_MAW.get()))
                {
                    tooltip.add(item.getHoverName().copy().withStyle(ChatFormatting.AQUA));
                }
            }
            tooltip.add(Component.translatable("tooltip.vaporeora.carcass.contents", count)
                .withStyle(ChatFormatting.GRAY));

            final int blood = getBlood(stack);
            if (blood > 0)
            {
                tooltip.add(Component.translatable("tooltip.vaporeora.carcass.blood", blood)
                    .withStyle(ChatFormatting.RED));
                tooltip.add(Component.translatable("tooltip.vaporeora.carcass.blood_hint")
                    .withStyle(ChatFormatting.DARK_GRAY));
            }
        }

        final boolean lootOnly = isLootOnly(stack);
        if (!lootOnly)
        {
            appendFreshnessTooltip(stack, tooltip);
        }
        tooltip.add(Component.translatable(lootOnly
            ? "tooltip.vaporeora.carcass.peel" : "tooltip.vaporeora.carcass.knife")
            .withStyle(ChatFormatting.DARK_GRAY));
    }

    private static void appendFreshnessTooltip(ItemStack stack, List<Component> tooltip)
    {
        if (!CarcassFreshness.enabled())
        {
            return;
        }
        final float decay = getFreshness(stack);
        final CarcassFreshness.Stage stage = CarcassFreshness.stage(decay);
        final int percent = Math.round((1f - decay) * 100f);

        tooltip.add(Component.translatable("tooltip.vaporeora.carcass.freshness",
                percent, Component.translatable(CarcassFreshness.stageKey(stage)))
            .withStyle(CarcassFreshness.stageColor(stage)));

        if (stage == CarcassFreshness.Stage.ROTTEN)
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.carcass.rotten_hint")
                .withStyle(ChatFormatting.DARK_GRAY));
        }
        else
        {
            final long remaining = CarcassFreshness.remainingTicks(getContents(stack));
            if (remaining >= 0L)
            {
                tooltip.add(Component.translatable("tooltip.vaporeora.carcass.rot_in",
                        CarcassFreshness.formatRemaining(remaining))
                    .withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected)
    {
        if (level.isClientSide || entity.tickCount % 100 != 0)
        {
            return;
        }
        ensureAgingTrait(stack);
        sanitizeCellarTraits(stack);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity)
    {
        if (!entity.level().isClientSide && entity.tickCount % 100 == 0)
        {
            ensureAgingTrait(stack);
            sanitizeCellarTraits(stack);
        }
        return false;
    }
}
