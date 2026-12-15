package com.vaporeora.vaporeoramod.content.agriculture.pond;

import com.vaporeora.vaporeoramod.content.DebugToolItem.Action;
import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.agriculture.fertigation.LiquidFertilizerKind;
import com.vaporeora.vaporeoramod.content.agriculture.pond.PondWaterQuality.Deficiency;
import com.vaporeora.vaporeoramod.content.agriculture.pond.PondPopulation.Strain;
import com.vaporeora.vaporeoramod.content.agriculture.pond.AlgaePondMenu.Field;
import com.vaporeora.vaporeoramod.content.agriculture.pond.AlgaePondMenu.Phase;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModFluids;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.content.hotair.HotAirSource;
import com.vaporeora.vaporeoramod.content.qol.fishing.FishingNetItem;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.items.Powder;
import net.dries007.tfc.common.items.TFCItems;
import net.dries007.tfc.util.data.Fertilizer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class AlgaePondControllerBlockEntity extends BlockEntity
{
    static final int CHECK_INTERVAL = 100;
    static final int RATE_PERIOD = 24_000;
    private static final int OUTPUT_THRESHOLD = RATE_PERIOD * PondScan.MIN_WATER * 2;
    // Half-items per period for a 27-source pond at peak production.
    private static final int BASIC_MAT_RATE = 12;
    private static final int EDIBLE_MAT_RATE = 6;
    private static final int SEDIMENT_RATE = 3;
    private static final double STARVED_SCALE = 0.75;
    private static final double STARVED_MUD_SCALE = 1.0 / 3.0;
    private static final String POND_DATA = "AlgaePond";
    private static final ResourceLocation GYPSUM = ResourceLocation.fromNamespaceAndPath("tfc", "ore/gypsum");
    private static final ResourceLocation LIMEWATER = ResourceLocation.fromNamespaceAndPath("tfc", "limewater");
    private static final Direction[] AERATION_SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP};
    enum Mode { IDLE, BASIC, EDIBLE, FISH }
    private enum WaterUse { NONE, ALGAE, FISH }

    private Mode mode = Mode.IDLE;
    private WaterUse waterUse = WaterUse.NONE;
    private PondFishStock fish;
    private PondFishView fishView;
    private PondScan.Water seededWater = PondScan.Water.NONE;
    private final PondPopulation population = new PondPopulation();
    private int matProgress;
    private int sedimentProgress;
    private PondWaterQuality quality = new PondWaterQuality();
    private PondTreatment treatment = new PondTreatment();
    private boolean canAerate;
    private PondScan.Water ledgerWater = PondScan.Water.NONE;
    private int waterTicks;
    private int nutrientTicks;
    private PondWaterTint waterTint;
    private boolean previousCheckReady;
    private boolean pollutionDisabled;
    private UUID stopPlayer;
    private long stopDeadline;

    public AlgaePondControllerBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.ALGAE_POND_CONTROLLER.get(), pos, state);
    }

    private PondScan.Outline cachedOutline;

    private PondScan scan()
    {
        final var result = PondScan.find(level, worldPosition, getBlockState().getValue(AlgaePondControllerBlock.FACING), cachedOutline);
        cachedOutline = result.outline();
        return result;
    }

    private int debugFishTicks;

    public String debugAction(Action action, boolean shift)
    {
        if (!(level instanceof ServerLevel server)) return "";
        if (action == Action.FISH_BATCH && shift)
        {
            if (debugFishTicks == 0) return "没有待取消的倒计时";
            debugFishTicks = 0;
            return "已取消强制繁殖";
        }
        final PondScan pond = scan();
        if (pond.condition() != PondScan.Condition.READY) return "池塘尚未就绪";
        if (action == Action.FISH_BATCH)
        {
            if (fish == null || fish.species.water() != pond.water()) return "请先放养适合当前水域的鱼群";
            if (fish.ready()) return "本批已完成，请先收鱼";
            if (fish.count > fishCapacity(pond)) return "鱼塘容量不足";
            if (debugFishTicks > 0) return "已在倒计时中";
            debugFishTicks = 100;
            return "鱼群将在 5 秒后繁殖一代";
        }
        if (action == Action.POND_WATER)
        {
            if (pond.water() != PondScan.Water.FRESH || waterUse == WaterUse.FISH) return "请选择非养鱼的淡水池";
            reconcileWater(pond);
            quality.nitrogen = Math.max(20, quality.nitrogen);
            quality.phosphorus = shift ? Math.max(quality.phosphorus, Config.ALGAE_POND_LOW_P.get()) : 0;
            quality.potassium = shift ? 0 : Math.max(quality.potassium, Config.ALGAE_POND_LOW_K.get());
            treatment.debugClean(shift, quality);
            refreshWaterTint(pond);
            setChanged();
            return shift ? "已设为低钾水" : "已设为低磷水";
        }
        if (mode != Mode.BASIC || seededWater != pond.water()) return "请选择已接种的藻肥塘";
        var mat = matType(pond, quality.deficiency(pond.water()));
        var mud = sedimentType();
        var template = ModBlocks.ALGAE_MAT.get().defaultBlockState().setValue(AlgaeMatBlock.TYPE, mat).setValue(AlgaeMatBlock.LAYERS, 1);
        int mats = 0, sediments = 0;
        for (BlockPos pos : pond.surface())
        {
            BlockState state = server.getBlockState(pos);
            if (state.is(ModBlocks.ALGAE_MAT.get()) && state.getValue(AlgaeMatBlock.TYPE) == mat && state.getValue(AlgaeMatBlock.LAYERS) < 4)
            {
                if (server.setBlockAndUpdate(pos, state.cycle(AlgaeMatBlock.LAYERS))) mats++;
            }
            else if (server.isEmptyBlock(pos) && template.canSurvive(server, pos) && server.setBlockAndUpdate(pos, template)) mats++;
        }
        for (BlockPos pos : pond.sediment())
        {
            BlockState state = server.getBlockState(pos);
            if (canStackSediment(state, mud) && server.setBlockAndUpdate(pos, state.cycle(PondSedimentBlock.LAYERS))) sediments++;
        }
        for (BlockPos pos : pond.bottom())
        {
            BlockState state = server.getBlockState(pos);
            if (!(state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) || !state.getFluidState().isSource()) continue;
            BlockState next = ModBlocks.POND_SEDIMENT.get().withWater(state.getFluidState(), mud, 1);
            if (next != null && server.setBlockAndUpdate(pos, next)) sediments++;
        }
        return "新增藻萍 " + mats + " 格，藻泥 " + sediments + " 格";
    }

    void serverTick()
    {
        if (!(level instanceof ServerLevel server)) return;
        if (debugFishTicks > 0 && --debugFishTicks == 0 && fish != null && !fish.ready())
        {
            final PondScan pond = scan();
            if (pond.condition() == PondScan.Condition.READY && pond.water() == fish.species.water() && fish.count <= fishCapacity(pond))
            {
                fish.nursery = false;
                fish.ticks = 0;
                fish.breed(fishCapacity(pond), server.random);
                if (growSediment(server, pond, PondSedimentBlock.Type.FISH_FECES)) fish.pendingMud--;
                refreshFishView(pond);
                setChanged();
            }
            return;
        }
        if (Math.floorMod(server.getGameTime() + worldPosition.hashCode(), CHECK_INTERVAL) == 0)
        {
            final PondScan pond = scan();
            advance(server, pond, CHECK_INTERVAL);
            canAerate = canTreat(pond);
            refreshWaterTint(pond);
        }
        if (canAerate && (treatment.stage == PondTreatment.Stage.RAW || treatment.stage == PondTreatment.Stage.AERATING)
            && treatment.aerate(airFlow())) setChanged();
    }

    private int airFlow()
    {
        int flow = 0;
        for (Direction direction : AERATION_SIDES)
        {
            final BlockPos neighbor = worldPosition.relative(direction);
            if (level.hasChunkAt(neighbor) && level.getBlockEntity(neighbor) instanceof HotAirSource source)
            {
                flow = Math.max(flow, source.getAirFlow());
            }
        }
        return flow;
    }

    public PondFishView fishView()
    {
        return fishView;
    }

    private void refreshFishView(PondScan pond)
    {
        final PondFishView next = PondFishView.find(level, pond, fish);
        if (!Objects.equals(next, fishView))
        {
            fishView = next;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    void refreshWaterTint(PondScan pond)
    {
        final int stage = tintStage(pond);
        final int step = population.tintStep();
        final PondWaterTint next = stage == -1 || step <= 0 ? null
            : new PondWaterTint(pond.min(), pond.max(), PondWaterTint.shade(stage, step), stage, pond.cells());
        if (!Objects.equals(waterTint, next))
        {
            waterTint = next;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private int tintStage(PondScan pond)
    {
        if (pond.condition() != PondScan.Condition.READY || mode != Mode.BASIC) return -1;
        if (population.replacementTicks > 0 || population.value <= 0) return -1;
        return switch (population.strain)
        {
            case NORMAL -> PondWaterTint.GREEN;
            case RICH_P -> PondWaterTint.PHOSPHORUS;
            case RICH_K -> PondWaterTint.POTASSIUM;
        };
    }

    void advance(ServerLevel server, PondScan pond, int ticks)
    {
        reconcileWater(pond);
        if (fish != null && (pond.condition() != PondScan.Condition.READY || !previousCheckReady)) refreshFishView(pond);
        final int replacementBefore = population.replacementTicks;
        population.advanceReplacement(ticks);
        if (replacementBefore != population.replacementTicks) setChanged();
        if (pond.condition() != PondScan.Condition.READY)
        {
            previousCheckReady = false;
            return;
        }

        // Count only between two working checks. Unloaded time is never credited.
        final int elapsed = previousCheckReady ? ticks : 0;
        previousCheckReady = true;
        if (elapsed == 0) return;
        if (fish != null)
        {
            if (debugFishTicks == 0) advanceFish(server, pond, elapsed);
            refreshFishView(pond);
            return;
        }
        if (mode == Mode.IDLE && waterUse != WaterUse.ALGAE && !population.needsAsh
            && population.replacementTicks == 0 && !treatment.inProgress() && pond.sediment().isEmpty() && !hasSurfaceMats(pond))
        {
            final PondFishStock pair = PondStocking.collectPair(server, pond);
            if (pair != null)
            {
                startFish(pond, pair);
                return;
            }
        }
        if (canTreat(pond) && treatment.advance(elapsed, quality)) setChanged();

        if (mode == Mode.BASIC)
        {
            waterTicks += elapsed;
            if (waterTicks >= RATE_PERIOD)
            {
                waterTicks -= RATE_PERIOD;
                final long covered = pond.surface().stream().filter(pos -> server.getBlockState(pos)
                    .is(ModBlocks.ALGAE_MAT.get())).count();
                quality.settle(covered * 2 > pond.surface().size());
                setChanged();
                if (!pollutionDisabled && !population.needsAsh && population.value > 0
                    && server.random.nextDouble() < quality.bloomChance(population.pressure()))
                {
                    population.collapse();
                    treatment = new PondTreatment();
                    startBloom(server, pond);
                    setChanged();
                }
            }
        }
        if (mode == Mode.IDLE) return;
        if (mode == Mode.BASIC && population.needsAsh) return;
        if (quality.isLow(enrichedNutrient()))
        {
            population.strain = Strain.NORMAL;
            setChanged();
        }

        final Deficiency deficiency = quality.deficiency(pond.water());
        if (mode == Mode.BASIC && !quality.canGrow(deficiency)) return;

        final int work = elapsed * pond.sources();
        if (mode == Mode.EDIBLE)
        {
            matProgress += work * EDIBLE_MAT_RATE;
            if (matProgress >= OUTPUT_THRESHOLD)
            {
                matProgress = growMat(server, pond, AlgaeMatBlock.Type.EDIBLE)
                    ? matProgress - OUTPUT_THRESHOLD : OUTPUT_THRESHOLD;
            }
        }
        else
        {
            population.grow(elapsed, Config.ALGAE_POND_GROWTH_RATE.get());
            final Deficiency enriched = enrichedNutrient();
            final boolean starved = enriched == Deficiency.NONE && deficiency != Deficiency.NONE;
            final double starve = starved ? STARVED_SCALE : 1.0;
            final long matWork = Math.round(work * BASIC_MAT_RATE * starve * population.matFactor());
            final double mudScale = starved ? STARVED_MUD_SCALE : 1.0;
            final long mudWork = Math.round(work * SEDIMENT_RATE * mudScale * population.mudFactor());
            matProgress += (int) Math.min(Integer.MAX_VALUE - matProgress, matWork);
            if (matProgress >= OUTPUT_THRESHOLD)
            {
                matProgress = growMat(server, pond, matType(pond, deficiency))
                    ? matProgress - OUTPUT_THRESHOLD : OUTPUT_THRESHOLD;
            }
            sedimentProgress += (int) Math.min(Integer.MAX_VALUE - sedimentProgress, mudWork);
            if (sedimentProgress >= OUTPUT_THRESHOLD)
            {
                sedimentProgress = growSediment(server, pond, sedimentType())
                    ? sedimentProgress - OUTPUT_THRESHOLD : OUTPUT_THRESHOLD;
            }
            nutrientTicks += elapsed;
            if (nutrientTicks >= RATE_PERIOD)
            {
                nutrientTicks -= RATE_PERIOD;
                quality.consume(enriched, population.pressure());
            }
            if (enriched != Deficiency.NONE)
            {
                quality.absorb(enriched, Config.ALGAE_POND_ENRICH_UPTAKE.get() * population.pressure() * elapsed / RATE_PERIOD);
                if (quality.isLow(enriched)) population.strain = Strain.NORMAL;
            }
        }
        setChanged();
    }

    private void reconcileWater(PondScan pond)
    {
        if (pond.volume() == 0 || pond.condition() == PondScan.Condition.FROZEN || pond.water() == PondScan.Water.MIXED) return;
        if (pond.sources() == 0)
        {
            if (mode == Mode.IDLE && ledgerWater != PondScan.Water.NONE && pond.sediment().isEmpty()
                && pond.refill().stream().allMatch(pos -> level.getFluidState(pos).isEmpty())
                && !hasSurfaceMats(pond))
            {
                ledgerWater = PondScan.Water.NONE;
                waterUse = WaterUse.NONE;
                quality = new PondWaterQuality();
                treatment = new PondTreatment();
                canAerate = false;
                setChanged();
            }
            return;
        }
        if (ledgerWater == pond.water()) return;
        if (fish != null) return;
        if (ledgerWater != PondScan.Water.NONE)
        {
            clearCulture();
            quality = new PondWaterQuality();
            treatment = new PondTreatment();
            waterTicks = 0;
            nutrientTicks = 0;
        }
        ledgerWater = pond.water();
        setChanged();
    }

    private void clearCulture()
    {
        mode = Mode.IDLE;
        debugFishTicks = 0;
        fish = null;
        seededWater = PondScan.Water.NONE;
        population.clearGrowth();
        matProgress = 0;
        sedimentProgress = 0;
        waterTicks = 0;
        nutrientTicks = 0;
        previousCheckReady = false;
        stopPlayer = null;
        setChanged();
    }

    void seed(Player player, ItemStack stack, boolean edible)
    {
        final PondScan pond = scan();
        reconcileWater(pond);
        if (pond.condition() != PondScan.Condition.READY)
        {
            tellCondition(player, pond);
            return;
        }
        if (waterUse == WaterUse.FISH)
        {
            tell(player, "fish_change_water");
            return;
        }
        if (population.replacementTicks > 0)
        {
            tellReplacement(player);
            return;
        }
        if (population.needsAsh)
        {
            tell(player, "needs_ash");
            return;
        }
        if (treatment.inProgress())
        {
            tell(player, "treatment_busy");
            return;
        }
        if (mode != Mode.IDLE || pond.surface().stream().anyMatch(pos -> level.getBlockState(pos).is(ModBlocks.ALGAE_MAT.get())))
        {
            tell(player, "harvest_first");
            return;
        }
        if (edible && FoodCapability.isRotten(stack))
        {
            tell(player, "rotten");
            return;
        }
        mode = edible ? Mode.EDIBLE : Mode.BASIC;
        waterUse = WaterUse.ALGAE;
        canAerate = false;
        seededWater = pond.water();
        if (edible) population.stop();
        else population.seed(Config.ALGAE_POND_INOCULUM.get());
        matProgress = 0;
        sedimentProgress = 0;
        waterTicks = 0;
        nutrientTicks = 0;
        previousCheckReady = false;
        if (!player.isCreative()) stack.shrink(1);
        setChanged();
        refreshWaterTint(pond);
        tell(player, "seeded");
    }

    private boolean hasSurfaceMats(PondScan pond)
    {
        for (BlockPos top : pond.outline().inside())
        {
            if (level.getBlockState(top.above()).is(ModBlocks.ALGAE_MAT.get())) return true;
        }
        return false;
    }

    void stockFish(Player player, InteractionHand hand, ItemStack stack, PondFishSpecies species)
    {
        final PondScan pond = scan();
        reconcileWater(pond);
        if (pond.condition() != PondScan.Condition.READY) { tellCondition(player, pond); return; }
        if (mode == Mode.FISH) { tell(player, "fish_already_stocked"); return; }
        if (waterUse == WaterUse.ALGAE || mode != Mode.IDLE || population.needsAsh
            || population.replacementTicks > 0 || hasSurfaceMats(pond) || !pond.sediment().isEmpty())
        {
            tell(player, "fish_change_water");
            return;
        }
        if (treatment.inProgress()) { tell(player, "treatment_busy"); return; }
        if (pond.water() != species.water()) { tell(player, "fish_wrong_water"); return; }
        final boolean bucket = stack.getItem() instanceof MobBucketItem;
        final InteractionHand otherHand = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        if (bucket ? !player.getItemInHand(otherHand).is(stack.getItem()) : stack.getCount() < PondFishStock.PARENTS)
        {
            tell(player, "fish_need_pair");
            return;
        }
        final boolean fromRoe = stack.is(species.roe());
        if (!fromRoe && !bucket && FoodCapability.isRotten(stack)) { tell(player, "rotten"); return; }

        startFish(pond, new PondFishStock(species, fromRoe));
        if (!player.isCreative())
        {
            if (bucket)
            {
                player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                player.setItemInHand(otherHand, new ItemStack(Items.BUCKET));
            }
            else
            {
                stack.shrink(PondFishStock.PARENTS);
            }
        }
        tell(player, "fish_stocked");
    }

    private void startFish(PondScan pond, PondFishStock stock)
    {
        fish = stock;
        mode = Mode.FISH;
        waterUse = WaterUse.FISH;
        seededWater = pond.water();
        treatment = new PondTreatment();
        canAerate = false;
        previousCheckReady = false;
        setChanged();
        refreshFishView(pond);
    }

    void feedFish(Player player, ItemStack stack)
    {
        if (fish == null) { tell(player, "fish_none"); return; }
        final int accepted = Math.min(stack.getCount(), PondFishStock.FEED_CAPACITY - fish.feed);
        if (accepted == 0) { tell(player, "fish_feed_full"); return; }
        fish.feed += accepted;
        if (!player.isCreative()) stack.shrink(accepted);
        setChanged();
        player.displayClientMessage(Component.translatable("message.vaporeora.algae_pond.fish_fed", fish.feed), true);
    }

    private static int fishCapacity(PondScan pond)
    {
        return pond.sources() / Config.ALGAE_POND_FISH_PER_WATER.get();
    }

    private void advanceFish(ServerLevel server, PondScan pond, int elapsed)
    {
        if (pond.water() != fish.species.water()) return;
        if (fish.pendingMud > 0)
        {
            if (!growSediment(server, pond, PondSedimentBlock.Type.FISH_FECES)) return;
            fish.pendingMud--;
            setChanged();
        }
        if (!fish.advance(elapsed, fishCapacity(pond), server.random)) return;
        if (fish.pendingMud > 0)
        {
            quality.organic = PondWaterQuality.limit(quality.organic + 5);
            if (growSediment(server, pond, PondSedimentBlock.Type.FISH_FECES)) fish.pendingMud--;
        }
        setChanged();
    }

    /** A negative result leaves the cast to the ordinary wild-fish handler. */
    public static int castNet(ServerLevel level, BlockPos surface, Player player, ItemStack net, int limit)
    {
        if (limit <= 0 || !level.mayInteract(player, surface)) return 0;
        final BlockPos above = surface.above();
        final var outline = PondScan.trace(level, surface);
        if (outline.condition() == PondScan.Condition.MULTIPLE)
        {
            tell(player, "net_ambiguous");
            return 0;
        }
        if (outline.controller() == null || !(level.getBlockEntity(outline.controller()) instanceof AlgaePondControllerBlockEntity owner)
            || owner.mode == Mode.IDLE) return -1;
        owner.cachedOutline = outline;
        final PondScan selected = owner.scan();
        if (!level.mayInteract(player, owner.worldPosition)) return 0;
        if (selected.condition() != PondScan.Condition.READY)
        {
            tellCondition(player, selected);
            return 0;
        }
        if (!selected.surface().contains(above)) return 0;
        if (owner.fish == null)
        {
            return harvestMats(level, selected, above, player, net, limit);
        }
        if (selected.water() != owner.fish.species.water())
        {
            tell(player, "fish_wrong_water");
            return 0;
        }
        if (!owner.fish.ready())
        {
            tell(player, "net_immature");
            return 0;
        }
        return owner.harvestFish(player, selected, limit);
    }

    private static int harvestMats(ServerLevel level, PondScan pond, BlockPos center, Player player, ItemStack net, int limit)
    {
        if (!(net.getItem() instanceof FishingNetItem tool)) return 0;
        final double radius = tool.material().range();
        final var candidates = pond.surface().stream()
            .filter(pos -> pos.distSqr(center) <= radius * radius && level.mayInteract(player, pos))
            .sorted(java.util.Comparator.comparingDouble(center::distSqr)).toList();
        int harvested = 0;
        for (BlockPos pos : candidates)
        {
            final BlockState state = level.getBlockState(pos);
            if (!state.is(ModBlocks.ALGAE_MAT.get()) || !state.canSurvive(level, pos)) continue;
            final var drops = Block.getDrops(state, level, pos, null, player, net);
            if (!AlgaeMatBlock.removeLayer(level, pos, state)) continue;
            if (!player.isCreative())
            {
                for (ItemStack drop : drops) PondFishCarcass.give(player, drop);
            }
            if (++harvested == limit) break;
        }
        if (harvested == 0) tell(player, "net_no_mats");
        else player.displayClientMessage(Component.translatable("message.vaporeora.algae_pond.net_mats", harvested), true);
        return harvested;
    }

    private int harvestFish(Player player, PondScan pond, int limit)
    {
        final int caught = Math.min(limit, fish.count - PondFishStock.PARENTS);
        final PondFishSpecies species = fish.species;
        if (fish.harvestChances == null)
        {
            fish.harvestChances = PondFishCarcass.Chances.forPond(fish, fishCapacity(pond), quality);
        }
        final var chances = fish.harvestChances;
        final int underfed = Math.min(caught, fish.underfedOffspring);
        fish.underfedOffspring -= underfed;
        fish.count -= caught;
        final int remaining = fish.count - PondFishStock.PARENTS;
        final int eggs = remaining == 0 ? fish.eggs : 0;
        if (remaining == 0) fish.nextBatch();
        setChanged();
        refreshFishView(pond);
        for (int i = 0; i < caught; i++)
        {
            final var loot = chances.withFeeding(i < underfed);
            PondFishCarcass.give(player, PondFishCarcass.harvest(species, loot, player.level().random));
        }
        if (eggs > 0) PondFishCarcass.give(player, new ItemStack(species.roe(), eggs));
        player.displayClientMessage(remaining == 0
            ? Component.translatable("message.vaporeora.algae_pond.fish_harvested", caught, eggs)
            : Component.translatable("message.vaporeora.algae_pond.net_remaining", caught, remaining), true);
        return caught;
    }

    boolean collectAlgaeLiquor(Player player, InteractionHand hand, ItemStack stack)
    {
        final var container = FluidUtil.getFluidHandler(stack.copyWithCount(1)).orElse(null);
        if (container == null) return false;
        final FluidStack liquor = new FluidStack(ModFluids.ALGAE_LIQUOR_SOURCE.get(), PondPopulation.LIQUOR_PER_THINNING);
        int accepted = container.fill(liquor.copy(), FluidAction.SIMULATE);
        if (accepted == 0)
        {
            // Some containers only accept a whole bucket at a time.
            liquor.setAmount(1_000);
            accepted = container.fill(liquor.copy(), FluidAction.SIMULATE);
        }
        if (accepted <= 0) return false;
        final PondScan pond = scan();
        reconcileWater(pond);
        if (pond.condition() != PondScan.Condition.READY || mode != Mode.BASIC || !population.active()) return false;
        liquor.setAmount(accepted);
        final int collected = container.fill(liquor, FluidAction.EXECUTE);
        if (collected <= 0) return false;
        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, container.getContainer(), false));
        final boolean thinned = population.drawLiquor(collected);
        setChanged();
        refreshWaterTint(pond);
        player.displayClientMessage(Component.translatable(
            thinned ? "message.vaporeora.algae_pond.liquor_thinned" : "message.vaporeora.algae_pond.liquor_collected",
            collected, population.liquorCollected(), PondPopulation.LIQUOR_PER_THINNING), true);
        return true;
    }

    void refill(Player player, InteractionHand hand, ItemStack stack)
    {
        final PondScan pond = scan();
        reconcileWater(pond);
        final var contained = FluidUtil.getFluidContained(stack);
        final PondTreatment.Input treatmentFluid = contained.map(fluid ->
        {
            if (fluid.getFluid().isSame(ModFluids.IRON_ACETATE_SOLUTION_SOURCE.get())) return PondTreatment.Input.IRON;
            if (LIMEWATER.equals(BuiltInRegistries.FLUID.getKey(fluid.getFluid()))) return PondTreatment.Input.LIME;
            return null;
        }).orElse(null);
        if (treatmentFluid != null)
        {
            final FluidStack reagent = contained.orElseThrow();
            if (reagent.getAmount() == 1000) treat(player, hand, stack, treatmentFluid, pond, reagent);
            else tell(player, "treatment_amount");
            return;
        }
        final var profile = contained.filter(fluid -> fluid.getAmount() == 1000)
            .map(fluid -> LiquidFertilizerKind.forFluid(fluid.getFluid())).orElse(null);
        if (profile != null)
        {
            if (fertilize(player, pond, profile.nitrogen(), profile.phosphorus(), profile.potassium(), false))
            {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET), false));
            }
            return;
        }
        final PondScan.Water type = contained.map(fluid ->
            PondScan.water(fluid.getFluid().defaultFluidState())).orElse(PondScan.Water.NONE);
        if (type == PondScan.Water.NONE)
        {
            tell(player, "water_bucket");
            return;
        }
        if (pond.condition() == PondScan.Condition.FROZEN || pond.volume() == 0)
        {
            tellCondition(player, pond);
            return;
        }
        if (pond.water() != PondScan.Water.NONE && pond.water() != type)
        {
            tell(player, "wrong_water");
            return;
        }

        final BucketItem bucket = (BucketItem) stack.getItem();
        for (int i = pond.refill().size() - 1; i >= 0; i--)
        {
            final BlockPos cell = pond.refill().get(i);
            if (bucket.emptyContents(player, level, cell, null, stack))
            {
                bucket.checkExtraContent(player, level, stack, cell);
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET), false));
                tell(player, "refilled");
                return;
            }
        }
        tell(player, "full");
    }

    void fertilize(Player player, ItemStack stack, Fertilizer fertilizer)
    {
        final PondScan pond = scan();
        reconcileWater(pond);
        if (fertilize(player, pond, fertilizer.nitrogen(), fertilizer.phosphorus(), fertilizer.potassium(), true)
            && !player.isCreative()) stack.shrink(1);
    }

    static PondTreatment.Input treatmentItem(ItemStack stack)
    {
        if (stack.is(Items.CLAY_BALL)) return PondTreatment.Input.CLAY;
        if (stack.is(TFCItems.POWDERS.get(Powder.CHARCOAL).get())) return PondTreatment.Input.CHARCOAL;
        if (stack.getItem() instanceof FishingNetItem) return PondTreatment.Input.NET;
        if (GYPSUM.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) return PondTreatment.Input.GYPSUM;
        return null;
    }

    void treat(Player player, InteractionHand hand, ItemStack stack, PondTreatment.Input input)
    {
        final PondScan pond = scan();
        reconcileWater(pond);
        treat(player, hand, stack, input, pond, FluidStack.EMPTY);
    }

    private boolean canTreat(PondScan pond)
    {
        return pond.condition() == PondScan.Condition.READY && pond.water() == PondScan.Water.FRESH
            && waterUse != WaterUse.FISH && population.replacementTicks == 0 && !hasAlgae(pond);
    }

    private void treat(Player player, InteractionHand hand, ItemStack stack, PondTreatment.Input input, PondScan pond,
        FluidStack reagent)
    {
        if (!canTreat(pond))
        {
            if (pond.condition() != PondScan.Condition.READY) tellCondition(player, pond);
            else tell(player, "treatment_requires_empty_fresh");
            return;
        }
        if (treatment.stage != input.requiredStage)
        {
            tell(player, "treatment_order");
            return;
        }
        if (stack.getCount() < input.count && !player.isCreative())
        {
            tell(player, "treatment_amount");
            return;
        }
        if (!reagent.isEmpty())
        {
            if (!treatment.acceptReagent(reagent)) return;
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET), false));
        }
        else if (!player.isCreative())
        {
            if (input == PondTreatment.Input.NET) stack.hurtAndBreak(1, player, Player.getSlotForHand(hand));
            else stack.shrink(input.count);
        }
        treatment.apply(input, quality);
        setChanged();
        player.displayClientMessage(AlgaePondMenu.treatmentLabel(treatment.stage, treatment.progress()), true);
    }

    private boolean fertilize(Player player, PondScan pond, float n, float p, float k, boolean solid)
    {
        if (pond.condition() != PondScan.Condition.READY)
        {
            tellCondition(player, pond);
            return false;
        }
        if (mode == Mode.EDIBLE)
        {
            tell(player, "edible_no_fertilizer");
            return false;
        }
        if (mode == Mode.FISH) { tell(player, "fish_no_fertilizer"); return false; }
        if (population.needsAsh)
        {
            tell(player, "needs_ash");
            return false;
        }
        if (treatment.inProgress())
        {
            tell(player, "treatment_busy");
            return false;
        }
        final double beforeP = quality.phosphorus;
        final double beforeK = quality.potassium;
        final boolean lowP = quality.isLow(Deficiency.PHOSPHORUS);
        final boolean lowK = quality.isLow(Deficiency.POTASSIUM);
        final double oldTurbidity = quality.turbidity;
        if (!quality.add(PondWaterQuality.limit(100.0 * n), PondWaterQuality.limit(100.0 * p),
            PondWaterQuality.limit(100.0 * k), solid)) return false;
        if (quality.turbidity > 50 && quality.turbidity > oldTurbidity) treatment = new PondTreatment();
        if (mode == Mode.BASIC && population.active() && population.strain == Strain.NORMAL
            && pond.water() == PondScan.Water.FRESH)
        {
            final boolean restoredP = lowP && !quality.isLow(Deficiency.PHOSPHORUS);
            final boolean restoredK = lowK && !quality.isLow(Deficiency.POTASSIUM);
            if (restoredP && (!restoredK || beforeP <= beforeK)) population.strain = Strain.RICH_P;
            else if (restoredK) population.strain = Strain.RICH_K;
        }
        setChanged();
        refreshWaterTint(pond);
        tell(player, "fertilized");
        return true;
    }

    private Deficiency enrichedNutrient()
    {
        return switch (population.strain)
        {
            case NORMAL -> Deficiency.NONE;
            case RICH_P -> Deficiency.PHOSPHORUS;
            case RICH_K -> Deficiency.POTASSIUM;
        };
    }

    /** Wood ash kills the population and clears every standing mat and deposit. */
    void applyWoodAsh(Player player, ItemStack stack)
    {
        if (waterUse == WaterUse.FISH) { tell(player, "fish_change_water"); return; }
        final PondScan pond = scan();
        reconcileWater(pond);
        if (pond.condition() != PondScan.Condition.READY)
        {
            tellCondition(player, pond);
            return;
        }
        if (population.replacementTicks > 0)
        {
            tellReplacement(player);
            return;
        }
        if (!hasAlgae(pond))
        {
            tell(player, "no_algae");
            return;
        }

        clearAlgaeBlocks(player, stack, pond);
        clearCulture();
        population.clearByAsh(Config.ALGAE_POND_ASH_REPLACEMENT_TICKS.get());
        if (!player.isCreative()) stack.shrink(1);
        refreshWaterTint(pond);
        setChanged();
        tellReplacement(player);
    }

    private boolean hasAlgae(PondScan pond)
    {
        if (mode != Mode.IDLE || population.needsAsh || population.value > 0) return true;
        return pond.surface().stream().anyMatch(pos -> level.getBlockState(pos).is(ModBlocks.ALGAE_MAT.get()))
            || pond.sediment().stream().anyMatch(pos -> level.getBlockState(pos).is(ModBlocks.POND_SEDIMENT.get()));
    }

    private void clearAlgaeBlocks(Player player, ItemStack tool, PondScan pond)
    {
        for (BlockPos pos : pond.surface())
        {
            final BlockState state = level.getBlockState(pos);
            if (!state.is(ModBlocks.ALGAE_MAT.get())) continue;
            final int layers = state.getValue(AlgaeMatBlock.LAYERS);
            for (int i = 0; i < layers; i++)
            {
                Block.dropResources(state, level, pos, null, player, tool);
            }
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        for (BlockPos pos : pond.sediment())
        {
            final BlockState state = level.getBlockState(pos);
            if (!state.is(ModBlocks.POND_SEDIMENT.get())) continue;
            final int layers = state.getValue(PondSedimentBlock.LAYERS);
            for (int i = 0; i < layers; i++)
            {
                Block.dropResources(state, level, pos, null, player, tool);
            }
            level.setBlockAndUpdate(pos, state.getFluidState().createLegacyBlock());
        }
    }

    void requestStop(Player player)
    {
        if (population.needsAsh)
        {
            tell(player, "needs_ash");
            return;
        }
        if (mode == Mode.IDLE)
        {
            tell(player, "mode.idle");
            return;
        }
        final long now = level.getGameTime();
        if (player.getUUID().equals(stopPlayer) && now <= stopDeadline)
        {
            final PondFishStock stoppedFish = fish;
            clearCulture();
            if (stoppedFish != null)
            {
                refreshFishView(scan());
                PondFishCarcass.give(player, stoppedFish.nursery
                    ? new ItemStack(stoppedFish.species.roe(), PondFishStock.PARENTS)
                    : PondFishCarcass.freshFish(stoppedFish.species, PondFishStock.PARENTS));
                PondFishCarcass.give(player, new ItemStack(ModItems.FISH_FEED.get(), stoppedFish.feed));
            }
            tell(player, "stopped");
            return;
        }
        stopPlayer = player.getUUID();
        stopDeadline = now + 100;
        tell(player, "confirm_stop");
    }

    /** Test hook: place the virtual population at a known stage. */
    void debugSetPopulation(double value)
    {
        population.value = Mth.clamp(value, 0, 1);
        population.needsAsh = false;
        population.replacementTicks = 0;
        setChanged();
    }

    /** Test hook: stop the daily bloom roll so production tests stay deterministic. */
    void debugDisablePollution()
    {
        pollutionDisabled = true;
    }

    void writeStatus(AlgaePondMenu menu)
    {
        final PondScan pond = scan();
        reconcileWater(pond);
        menu.set(Field.WATER, pond.water().ordinal());
        menu.set(Field.SOURCES, pond.sources());
        menu.set(Field.CONDITION, pond.condition().ordinal());
        menu.set(Field.MODE, mode.ordinal());
        menu.set(Field.PHASE, phase(pond).ordinal());
        menu.set(Field.MAT, percent(matProgress));
        menu.set(Field.MUD, percent(sedimentProgress));
        menu.set(Field.N, (int) Math.round(quality.nitrogen));
        menu.set(Field.P, (int) Math.round(quality.phosphorus));
        menu.set(Field.K, (int) Math.round(quality.potassium));
        menu.set(Field.ORGANIC, (int) Math.round(quality.organic));
        menu.set(Field.TURBIDITY, (int) Math.round(quality.turbidity));
        menu.set(Field.POPULATION, (int) Math.round(population.value * 100));
        menu.set(Field.AGE, population.ageTicks / 20);
        menu.set(Field.REPLACE, (population.replacementTicks + 19) / 20);
        // Send the palette and exact density step together in one menu slot.
        final int stage = tintStage(pond);
        final int palette = switch (stage)
        {
            case PondWaterTint.PHOSPHORUS -> 1;
            case PondWaterTint.POTASSIUM -> 2;
            default -> 0;
        };
        menu.set(Field.WATER_TINT, stage == -1 ? 0 : (palette << 4) | population.tintStep());
        menu.set(Field.FLAGS, (population.needsAsh ? 1 : 0) | (fish != null && fish.nursery ? 2 : 0));
        menu.set(Field.AREA, pond.outline().inside().size());
        menu.set(Field.DEPTH, pond.depth());
        menu.set(Field.FISH_CAPACITY, fishCapacity(pond));
        menu.set(Field.MAT_LAYERS, countLayers(pond, true));
        menu.set(Field.MUD_LAYERS, countLayers(pond, false));
        menu.set(Field.GROWTH, (int) Math.round(Config.ALGAE_POND_GROWTH_RATE.get() * 100));
        menu.set(Field.INOCULUM, (int) Math.round(Config.ALGAE_POND_INOCULUM.get() * 1000));
        menu.set(Field.TREATMENT, treatment.stage.ordinal());
        menu.set(Field.TREATMENT_PROGRESS, treatment.progress());
        if (fish != null)
        {
            menu.set(Field.FISH_SPECIES, fish.species.ordinal());
            menu.set(Field.FISH_FROM_ROE, fish.fromRoe ? 1 : 0);
            menu.set(Field.FISH_COUNT, fish.count);
            menu.set(Field.FISH_FEED, fish.feed);
            menu.set(Field.FISH_RATION, fish.feedPerGeneration());
            menu.set(Field.FISH_GENERATION, fish.generation);
            menu.set(Field.FISH_PROGRESS, fish.progress());
            menu.set(Field.FISH_EGGS, fish.eggs);
        }
    }

    private int countLayers(PondScan pond, boolean mats)
    {
        int layers = 0;
        if (mats)
        {
            for (BlockPos pos : pond.surface())
            {
                final BlockState state = level.getBlockState(pos);
                if (state.is(ModBlocks.ALGAE_MAT.get())) layers += state.getValue(AlgaeMatBlock.LAYERS);
            }
        }
        else
        {
            for (BlockPos pos : pond.sediment())
            {
                final BlockState state = level.getBlockState(pos);
                if (state.is(ModBlocks.POND_SEDIMENT.get())) layers += state.getValue(PondSedimentBlock.LAYERS);
            }
        }
        return layers;
    }

    private Phase phase(PondScan pond)
    {
        if (fish != null)
        {
            if (fish.ready()) return Phase.FISH_READY;
            if (pond.condition() != PondScan.Condition.READY || pond.water() != fish.species.water()) return Phase.PAUSED;
            if (fish.count > fishCapacity(pond)) return Phase.FISH_CROWDED;
            if (fish.pendingMud > 0) return Phase.FISH_MUD_FULL;
            if (fish.feed < fish.feedPerGeneration()) return Phase.FISH_HUNGRY;
            return fish.nursery ? Phase.FISH_NURSERY : Phase.FISH_GROWING;
        }
        if (population.replacementTicks > 0) return Phase.REPLACING;
        if (mode == Mode.IDLE) return Phase.IDLE;
        if (pond.condition() != PondScan.Condition.READY) return Phase.PAUSED;
        if (mode == Mode.EDIBLE) return Phase.GROWING;
        if (population.needsAsh) return Phase.BLOOM;
        if (quality.turbidity > 50) return Phase.CLOUDY;
        final Deficiency deficiency = quality.deficiency(pond.water());
        if (!quality.canGrow(deficiency)) return Phase.DEPLETED;
        if (population.strain == Strain.RICH_P) return Phase.RICH_P;
        if (population.strain == Strain.RICH_K) return Phase.RICH_K;
        return switch (deficiency)
        {
            case PHOSPHORUS -> Phase.STARVED_P;
            case POTASSIUM -> Phase.STARVED_K;
            case NONE -> Phase.GROWING;
        };
    }

    private static void tellCondition(Player player, PondScan pond)
    {
        player.displayClientMessage(AlgaePondMenu.label("condition", pond.condition()), true);
    }

    private static int percent(int progress)
    {
        return progress * 100 / OUTPUT_THRESHOLD;
    }

    private static void tell(Player player, String key)
    {
        player.displayClientMessage(Component.translatable("message.vaporeora.algae_pond." + key), true);
    }

    private void tellReplacement(Player player)
    {
        player.displayClientMessage(Component.translatable("message.vaporeora.algae_pond.replacing",
            (population.replacementTicks + 19) / 20), true);
    }

    private AlgaeMatBlock.Type matType(PondScan pond, Deficiency deficiency)
    {
        if (population.strain == Strain.RICH_P) return AlgaeMatBlock.Type.RICH_P;
        if (population.strain == Strain.RICH_K) return AlgaeMatBlock.Type.RICH_K;
        if (deficiency != Deficiency.NONE) return starvedType(deficiency);
        return pond.water() == PondScan.Water.FRESH ? AlgaeMatBlock.Type.FRESH : AlgaeMatBlock.Type.MARINE;
    }

    private PondSedimentBlock.Type sedimentType()
    {
        return switch (population.strain)
        {
            case NORMAL -> PondSedimentBlock.Type.BASIC;
            case RICH_P -> PondSedimentBlock.Type.RICH_P;
            case RICH_K -> PondSedimentBlock.Type.RICH_K;
        };
    }

    private boolean growMat(ServerLevel level, PondScan pond, AlgaeMatBlock.Type type)
    {
        final BlockState template = ModBlocks.ALGAE_MAT.get().defaultBlockState()
            .setValue(AlgaeMatBlock.TYPE, type).setValue(AlgaeMatBlock.LAYERS, 1);
        final List<BlockPos> layered = new ArrayList<>();
        final List<BlockPos> open = new ArrayList<>();
        for (BlockPos pos : pond.surface())
        {
            final BlockState state = level.getBlockState(pos);
            if (state.is(ModBlocks.ALGAE_MAT.get()) && state.getValue(AlgaeMatBlock.TYPE) == type)
            {
                if (state.getValue(AlgaeMatBlock.LAYERS) < 4) layered.add(pos);
            }
            else if (level.isEmptyBlock(pos) && template.canSurvive(level, pos))
            {
                open.add(pos);
            }
        }

        final BlockPos pos;
        final BlockState next;
        if (!layered.isEmpty())
        {
            pos = layered.get(level.random.nextInt(layered.size()));
            final BlockState current = level.getBlockState(pos);
            next = current.setValue(AlgaeMatBlock.LAYERS, current.getValue(AlgaeMatBlock.LAYERS) + 1);
        }
        else if (!open.isEmpty())
        {
            pos = open.get(level.random.nextInt(open.size()));
            next = template;
        }
        else
        {
            return false;
        }

        if (!level.setBlockAndUpdate(pos, next)) return false;
        level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5,
            5, 0.28, 0.05, 0.28, 0.02);
        return true;
    }

    private boolean growSediment(ServerLevel level, PondScan pond, PondSedimentBlock.Type type)
    {
        final List<BlockPos> layered = pond.sediment().stream()
            .filter(pos -> canStackSediment(level.getBlockState(pos), type)).toList();
        if (!layered.isEmpty())
        {
            final BlockPos pos = layered.get(level.random.nextInt(layered.size()));
            final BlockState state = level.getBlockState(pos);
            return level.setBlockAndUpdate(pos, state.setValue(PondSedimentBlock.LAYERS,
                state.getValue(PondSedimentBlock.LAYERS) + 1));
        }

        final List<BlockPos> open = new ArrayList<>();
        for (BlockPos pos : pond.bottom())
        {
            final BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock && state.getFluidState().isSource()) open.add(pos);
        }
        if (open.isEmpty()) return false;
        final BlockPos pos = open.get(level.random.nextInt(open.size()));
        final BlockState sediment = ModBlocks.POND_SEDIMENT.get().withWater(level.getFluidState(pos), type, 1);
        return sediment != null && level.setBlockAndUpdate(pos, sediment);
    }

    private static boolean canStackSediment(BlockState state, PondSedimentBlock.Type type)
    {
        return state.is(ModBlocks.POND_SEDIMENT.get()) && state.getValue(PondSedimentBlock.TYPE) == type
            && state.getValue(PondSedimentBlock.LAYERS) < 4;
    }

    private static AlgaeMatBlock.Type starvedType(Deficiency deficiency)
    {
        return deficiency == Deficiency.PHOSPHORUS ? AlgaeMatBlock.Type.STARVED_P : AlgaeMatBlock.Type.STARVED_K;
    }

    private void startBloom(ServerLevel server, PondScan pond)
    {
        boolean matConverted = false;
        for (BlockPos pos : pond.surface())
        {
            final BlockState state = server.getBlockState(pos);
            if (state.is(ModBlocks.ALGAE_MAT.get()) && state.getValue(AlgaeMatBlock.TYPE) != AlgaeMatBlock.Type.EDIBLE)
            {
                matConverted |= server.setBlockAndUpdate(pos, state.setValue(AlgaeMatBlock.TYPE, AlgaeMatBlock.Type.HARMFUL));
            }
        }
        if (!matConverted) growMat(server, pond, AlgaeMatBlock.Type.HARMFUL);
        boolean sedimentConverted = false;
        for (BlockPos pos : pond.sediment())
        {
            final BlockState state = server.getBlockState(pos);
            if (!state.is(ModBlocks.POND_SEDIMENT.get())) continue;
            sedimentConverted |= server.setBlockAndUpdate(pos, state.setValue(PondSedimentBlock.TYPE, PondSedimentBlock.Type.HARMFUL));
        }
        if (!sedimentConverted) growSediment(server, pond, PondSedimentBlock.Type.HARMFUL);
    }

    private void readCulture(CompoundTag tag)
    {
        fishView = null;
        population.stop();
        mode = switch (tag.getString("Mode"))
        {
            case "BASIC" -> Mode.BASIC;
            case "EDIBLE" -> Mode.EDIBLE;
            case "FISH" -> Mode.FISH;
            default -> Mode.IDLE;
        };
        seededWater = switch (tag.getString("Water"))
        {
            case "FRESH" -> PondScan.Water.FRESH;
            case "SALT" -> PondScan.Water.SALT;
            default -> PondScan.Water.NONE;
        };
        if (seededWater == PondScan.Water.NONE) mode = Mode.IDLE;
        fish = mode == Mode.FISH ? PondFishStock.load(tag.getCompound("Fish")) : null;
        if (mode == Mode.FISH && fish == null) mode = Mode.IDLE;
        waterUse = switch (tag.getString("WaterUse"))
        {
            case "FISH" -> WaterUse.FISH;
            case "ALGAE" -> WaterUse.ALGAE;
            default -> mode == Mode.BASIC || mode == Mode.EDIBLE ? WaterUse.ALGAE : WaterUse.NONE;
        };
        ledgerWater = switch (tag.getString("LedgerWater"))
        {
            case "FRESH" -> PondScan.Water.FRESH;
            case "SALT" -> PondScan.Water.SALT;
            default -> seededWater;
        };
        quality = PondWaterQuality.load(tag.getCompound("Quality"));
        treatment = PondTreatment.load(tag.getCompound("Treatment"));
        canAerate = false;
        waterTicks = Mth.clamp(tag.getInt("WaterTicks"), 0, RATE_PERIOD - 1);
        nutrientTicks = Mth.clamp(tag.getInt("NutrientTicks"), 0, RATE_PERIOD - 1);
        if (tag.contains("Population"))
        {
            population.load(tag.getCompound("Population"));
        }
        else if (mode == Mode.BASIC)
        {
            // Legacy saves predate the virtual population; keep the pond running.
            if (tag.getBoolean("Bloom")) population.collapse();
            else population.seed(0.35);
        }
        if (mode != Mode.BASIC || seededWater != PondScan.Water.FRESH)
        {
            population.strain = Strain.NORMAL;
        }
        else if (population.active() && !tag.getCompound("Population").contains("Strain"))
        {
            // The previous system had already added the fertilizer to the water ledger.
            population.strain = switch (tag.getString("Enriching"))
            {
                case "PHOSPHORUS" -> Strain.RICH_P;
                case "POTASSIUM" -> Strain.RICH_K;
                default -> Strain.NORMAL;
            };
        }
        if (quality.isLow(enrichedNutrient())) population.strain = Strain.NORMAL;
        // Convert the old batch percentage into progress toward the next block.
        final int legacyProgress = Mth.clamp(tag.getInt("Growth"), 0, RATE_PERIOD - 1) * (PondScan.MIN_WATER * 2);
        matProgress = mode == Mode.BASIC || mode == Mode.EDIBLE ? readProgress(tag, "MatProgress", legacyProgress) : 0;
        sedimentProgress = mode == Mode.BASIC ? readProgress(tag, "SedimentProgress", legacyProgress) : 0;
        previousCheckReady = false;
    }

    private static int readProgress(CompoundTag tag, String key, int fallback)
    {
        return tag.contains(key) ? Mth.clamp(tag.getInt(key), 0, OUTPUT_THRESHOLD) : fallback;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries)
    {
        final CompoundTag tag = new CompoundTag();
        if (waterTint != null) tag.put("PondTint", waterTint.save());
        if (fishView != null) tag.put("PondFish", fishView.save());
        // Empty update tags can be omitted by the packet codec. Send an explicit clear.
        if (tag.isEmpty()) tag.putBoolean("ClearVisuals", true);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket()
    {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries)
    {
        fishView = tag.contains("PondFish") ? PondFishView.load(tag.getCompound("PondFish"), worldPosition) : null;
        final PondWaterTint incoming = tag.contains("PondTint") ? PondWaterTint.load(tag.getCompound("PondTint")) : null;
        final PondWaterTint next = incoming != null && incoming.fitsController(worldPosition) ? incoming : null;
        if (level instanceof PondWaterTint.ClientView view && !Objects.equals(waterTint, next))
        {
            view.updatePondTint(worldPosition, waterTint, next);
        }
        waterTint = next;
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries)
    {
        handleUpdateTag(packet.getTag(), registries);
    }

    @Override
    public void setRemoved()
    {
        if (waterTint != null && level instanceof PondWaterTint.ClientView view)
        {
            view.updatePondTint(worldPosition, waterTint, null);
            waterTint = null;
        }
        super.setRemoved();
    }

    private CompoundTag writeCulture()
    {
        final CompoundTag data = new CompoundTag();
        data.putString("LedgerWater", ledgerWater.name());
        data.putString("WaterUse", waterUse.name());
        if (fish != null) data.put("Fish", fish.save());
        data.put("Quality", quality.save());
        if (treatment.stage != PondTreatment.Stage.RAW) data.put("Treatment", treatment.save());
        data.put("Population", population.save());
        data.putInt("WaterTicks", waterTicks);
        data.putInt("NutrientTicks", nutrientTicks);
        if (mode != Mode.IDLE)
        {
            data.putString("Mode", mode.name());
            data.putString("Water", seededWater.name());
            data.putInt("MatProgress", matProgress);
            if (mode == Mode.BASIC) data.putInt("SedimentProgress", sedimentProgress);
        }
        return data;
    }

    private boolean needsSave()
    {
        return mode != Mode.IDLE || ledgerWater != PondScan.Water.NONE || waterUse != WaterUse.NONE
            || population.replacementTicks > 0 || population.needsAsh || treatment.stage != PondTreatment.Stage.RAW;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        readCulture(tag.getCompound(POND_DATA));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        if (needsSave()) tag.put(POND_DATA, writeCulture());
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input)
    {
        super.applyImplicitComponents(input);
        final CustomData data = input.get(DataComponents.CUSTOM_DATA);
        if (data != null) readCulture(data.copyTag().getCompound(POND_DATA));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components)
    {
        super.collectImplicitComponents(components);
        if (needsSave())
        {
            final CompoundTag data = new CompoundTag();
            data.put(POND_DATA, writeCulture());
            components.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag)
    {
        super.removeComponentsFromTag(tag);
        tag.remove(POND_DATA);
    }
}
