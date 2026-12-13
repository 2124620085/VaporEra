package com.vaporeora.vaporeoramod.content.agriculture.pond;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.animal.ButcherBlockEntity;
import com.vaporeora.vaporeoramod.content.animal.CarcassBlockEntity;
import com.vaporeora.vaporeoramod.content.animal.CarcassItem;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import com.vaporeora.vaporeoramod.registry.ModFluids;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.util.Metal;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.wood.Wood;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.component.size.Size;
import net.dries007.tfc.common.component.size.Weight;
import net.dries007.tfc.common.items.Food;
import net.dries007.tfc.common.items.Powder;
import net.dries007.tfc.common.items.TFCItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("vaporeora")
@PrefixGameTestTemplate(false)
public final class AlgaePondGameTests
{
    private static final BlockPos CONTROL = new BlockPos(4, 6, 1);

    @GameTest(template = "algae_pond_test")
    public static void adjustsFishLootByStockAndWater(GameTestHelper helper)
    {
        final var water = new PondWaterQuality();
        final var stock = new PondFishStock(PondFishSpecies.PACU, false);
        final var fatty = PondFishCarcass.Chances.forPond(stock, 10, water);
        final var maw = PondFishCarcass.Chances.forPond(new PondFishStock(PondFishSpecies.TILAPIA, false), 10, water);
        final var general = PondFishCarcass.Chances.forPond(new PondFishStock(PondFishSpecies.COD, false), 10, water);
        helper.assertTrue(fatty.fat() > fatty.maw() && maw.maw() > maw.fat() && general.maw() == general.fat(),
            "Each branch must use its own pair of loot chances");
        helper.assertTrue(PondFishCarcass.Chances.forPond(stock, 2, water).fat() < fatty.fat(), "Density reduces yield");
        water.turbidity = 51;
        final var dirty = PondFishCarcass.Chances.forPond(stock, 10, water);
        water.organic = 90;
        final var disease = PondFishCarcass.Chances.forPond(stock, 10, water);
        helper.assertTrue(disease.fat() < dirty.fat() && dirty.fat() < fatty.fat()
            && fatty.withFeeding(true).maw() < fatty.withFeeding(false).maw(), "Water and feed affect loot");
        final var random = helper.getLevel().random;
        stock.advance(100, 10, random);
        final var loaded = PondFishStock.load(stock.save());
        loaded.feed = 16;
        loaded.advance(loaded.species.generationTicks(), 10, random);
        final int affected = loaded.count - PondFishStock.PARENTS;
        loaded.pendingMud = 0;
        loaded.advance(loaded.species.generationTicks(), 10, random);
        helper.assertTrue(affected > 0 && PondFishStock.load(loaded.save()).underfedOffspring == affected,
            "Only the generation that went hungry should lose yield, even across reloads");
        loaded.nextBatch();
        helper.assertTrue(loaded.underfedOffspring == 0 && !loaded.hungry, "New batch clears hunger history");
        helper.succeed();
    }

    @GameTest(template = "algae_pond_test")
    public static void collectsOnlyOneLivePair(GameTestHelper helper)
    {
        final var controller = build(helper, 3, 3, Blocks.WATER.defaultBlockState());
        final var species = PondFishSpecies.BLUEGILL;
        final BlockPos center = helper.absolutePos(CONTROL.offset(0, -1, 2));
        final var outside = spawnFish(helper, species, center.above(2));
        final var first = spawnFish(helper, species, center);
        spawnFish(helper, PondFishSpecies.CRAPPIE, center);
        spawnFish(helper, PondFishSpecies.COD, center);
        spawnFish(helper, PondFishSpecies.COD, center);
        advance(helper, controller, 200);
        helper.assertTrue(controller.fishView() == null && first.isAlive(), "Reject mismatched, outside and saltwater fish");
        final var second = spawnFish(helper, species, center.east());
        final var third = spawnFish(helper, species, center.west());
        final var fourth = spawnFish(helper, species, center.below());
        advance(helper, controller, 400);
        helper.assertTrue(controller.fishView() != null && controller.fishView().species() == species
            && outside.isAlive() && java.util.stream.Stream.of(first, second, third, fourth).filter(f -> f.isAlive()).count() == 2,
            "Only two live fish should enter the virtual school");
        helper.succeed();
    }

    private static net.minecraft.world.entity.Entity spawnFish(GameTestHelper helper, PondFishSpecies species, BlockPos pos)
    {
        final var level = helper.getLevel();
        final var fish = BuiltInRegistries.ENTITY_TYPE.get(species.entityId()).create(level);
        fish.moveTo(Vec3.atCenterOf(pos));
        helper.assertTrue(level.addFreshEntity(fish), "Spawn test fish");
        return fish;
    }

    @GameTest(template = "algae_pond_test")
    public static void collectsPlacedRoeAcrossCells(GameTestHelper helper)
    {
        final var controller = build(helper, 3, 3, TFCBlocks.SALT_WATER.get().defaultBlockState());
        final var player = helper.makeMockPlayer(GameType.SURVIVAL);
        final var species = PondFishSpecies.COD;
        final var level = helper.getLevel();
        final BlockPos pos = helper.absolutePos(CONTROL.offset(0, -2, 2));
        final var single = spawnFish(helper, species, pos.above());
        final var stack = new ItemStack(species.roe(), 6);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(pos.below())));
        advance(helper, controller, 200);
        helper.assertTrue(single.isAlive() && level.getBlockState(pos).is(ModBlocks.POND_ROE.get()), "No mixed pair");
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(pos.east().below())));
        advance(helper, controller, 100);
        helper.assertTrue(level.getBlockState(pos).is(TFCBlocks.SALT_WATER.get()) && level.getBlockState(pos.east()).is(TFCBlocks.SALT_WATER.get())
            && scan(helper).sources() == 27 && controller.fishView() == null, "Restore saltwater during nursery");
        useTreatment(helper, player, new ItemStack(ModItems.FISH_FEED.get(), 2));
        advance(helper, controller, species.generationTicks() + 100);
        helper.assertTrue(controller.fishView() != null && single.isAlive(), "Show adults after nursery");
        helper.succeed();
    }

    @GameTest(template = "algae_pond_test")
    public static void stacksRoeAndReturnsUnhatchedPair(GameTestHelper helper)
    {
        final var controller = build(helper, 3, 3, Blocks.WATER.defaultBlockState());
        final var player = helper.makeMockPlayer(GameType.SURVIVAL);
        final var species = PondFishSpecies.BLUEGILL;
        final var pos = helper.absolutePos(CONTROL.offset(0, -2, 2));
        final var stack = new ItemStack(species.roe(), 5);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        for (int i = 0; i < 5; i++)
        {
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(i == 0 ? pos.below() : pos)));
        }
        helper.assertTrue(stack.getCount() == 1, "Four eggs maximum");
        advance(helper, controller, 400);
        helper.assertTrue(helper.getLevel().getBlockState(pos).getValue(PondRoeBlock.EGGS) == 2, "Leave extra eggs in place");
        controller.requestStop(player);
        controller.requestStop(player);
        helper.assertTrue(player.getInventory().countItem(species.roe()) == 3, "Return unhatched roe");
        helper.succeed();
    }

    @GameTest(template = "algae_pond_test")
    public static void createsFishCarcassesAndButchersContents(GameTestHelper helper)
    {
        helper.setBlock(CONTROL, ModBlocks.ALGAE_POND_CONTROLLER.get());
        final var level = helper.getLevel();
        final BlockPos pos = helper.absolutePos(CONTROL);
        final var player = helper.makeMockPlayer(GameType.CREATIVE);
        final var fishTypes = BuiltInRegistries.ENTITY_TYPE.getTag(TFCTags.Entities.SMALL_FISH).orElseThrow();
        for (final var type : fishTypes)
        {
            final ResourceLocation species = BuiltInRegistries.ENTITY_TYPE.getKey(type.value());
            final PondFishSpecies stock = PondFishSpecies.fromId(species.toString());
            helper.assertTrue(stock != null && PondFishSpecies.fromItem(new ItemStack(stock.roe())) == stock
                && PondFishSpecies.fromItem(new ItemStack(stock.meat())) == stock, "Fish and roe must resolve to " + species);
            final ItemStack carcass = PondFishCarcass.harvest(stock, new PondFishCarcass.Chances(0, 0), level.random);
            helper.assertTrue(type.is(ModTags.Entities.CARCASS_ANIMALS), "Fish must be in the wild carcass tag");
            helper.assertTrue(carcass.is(ModItems.CARCASS.get()) && species.equals(CarcassItem.getSpecies(carcass)),
                "Harvest must create the matching carcass for " + species);
            helper.assertTrue(ModItems.CARCASS.get().getSize(carcass) == Size.SMALL
                && ModItems.CARCASS.get().getWeight(carcass) == Weight.LIGHT, "Fish carcasses must be small and light");
            final ItemStack meat = CarcassItem.getNextItem(carcass);
            helper.assertTrue(meat.is(stock.meat()) && FoodCapability.has(meat) && !FoodCapability.isRotten(meat),
                "Carcass must contain fresh meat for " + species);
        }

        final ItemStack carcass = PondFishCarcass.harvest(PondFishSpecies.COD,
            new PondFishCarcass.Chances(1, 1), level.random);
        final BlockPos butcherPos = CONTROL.east();
        helper.setBlock(butcherPos, ModBlocks.BUTCHER_BLOCK.get());
        final var butcher = (ButcherBlockEntity) level.getBlockEntity(helper.absolutePos(butcherPos));
        butcher.setCarcass(carcass.copy());
        helper.assertTrue(butcher.butcher(10000).item().is(CarcassItem.getNextItem(carcass).getItem()),
            "Butcher table must extract fish meat");
        helper.assertTrue(butcher.butcher(10000).item().is(ModItems.FISH_FAT.get())
            && butcher.butcher(10000).item().is(ModItems.FISH_MAW.get()) && !butcher.hasCarcass(),
            "Butcher table must extract both byproducts and empty the carcass");

        final BlockPos ground = pos.west();
        level.setBlockAndUpdate(ground, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(ground.below(), Blocks.STONE.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, carcass.copy());
        helper.assertTrue(carcass.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(ground.below())))
            .consumesAction(), "Fish carcass must fit on the ground");
        final var placed = (CarcassBlockEntity) level.getBlockEntity(ground);
        helper.assertTrue(placed.butcher(10000, ItemStack.EMPTY).is(CarcassItem.getNextItem(carcass).getItem())
            && placed.butcher(10000, ItemStack.EMPTY).is(ModItems.FISH_FAT.get())
            && placed.butcher(10000, ItemStack.EMPTY).is(ModItems.FISH_MAW.get()),
            "Ground butchery must extract all three drops");

        for (int slot = 0; slot < 36; slot++)
        {
            player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        }
        player.setPos(Vec3.atBottomCenterOf(pos.north()));
        PondFishCarcass.give(player, PondFishCarcass.harvest(PondFishSpecies.COD, new PondFishCarcass.Chances(0, 0), level.random));
        final var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos.north()),
            item -> item.getItem().is(ModItems.CARCASS.get()));
        helper.assertTrue(dropped.size() == 1 && dropped.getFirst().position().equals(player.position()),
            "Full inventory must drop one fish carcass at the player's feet");
        helper.succeed();
    }

    @GameTest(template = "algae_pond_test")
    public static void stocksFeedsHarvestsAndChangesCulture(GameTestHelper helper)
    {
        final var controller = build(helper, 3, 3, Blocks.WATER.defaultBlockState());
        final var player = helper.makeMockPlayer(GameType.SURVIVAL);
        final var menu = new AlgaePondMenu(1, player.getInventory(), controller);
        final PondFishSpecies species = PondFishSpecies.BLUEGILL;
        final int generation = species.generationTicks();
        final int check = AlgaePondControllerBlockEntity.CHECK_INTERVAL;
        helper.assertTrue(useTreatment(helper, player, PondFishCarcass.freshFish(PondFishSpecies.COD, 2)).getCount() == 2,
            "Saltwater adult fish must be rejected by a freshwater pond");
        helper.assertTrue(useTreatment(helper, player, PondFishCarcass.freshFish(species, 1)).getCount() == 1,
            "Stocking requires a pair of the same item");
        final ItemStack rotten = FoodCapability.setRotten(PondFishCarcass.freshFish(species, 2));
        helper.assertTrue(useTreatment(helper, player, rotten).getCount() == 2, "Rotten fish cannot stock the pond");
        helper.assertTrue(useTreatment(helper, player, PondFishCarcass.freshFish(species, 2)).isEmpty(),
            "A pair of freshwater adults should start farming");

        advance(helper, controller, generation);
        controller.writeStatus(menu);
        helper.assertTrue(menu.isFish() && menu.fishCount() == 2 && menu.fishProgress() == 0,
            "Fish without feed must pause");
        helper.assertTrue(useTreatment(helper, player, new ItemStack(ModItems.FISH_FEED.get(), 16)).isEmpty(),
            "Feed must enter the reserve");
        advance(helper, controller, generation / 2);
        final var registries = helper.getLevel().registryAccess();
        controller.loadAdditional(controller.saveWithoutMetadata(registries), registries);
        controller.writeStatus(menu);
        helper.assertTrue(menu.fishProgress() > 0 && menu.fishGeneration() == 0 && menu.fishFeed() == 16,
            "Reload must preserve feed and partial generation progress");
        helper.setBlock(CONTROL.south(), Blocks.AIR);
        final int before = menu.fishProgress();
        advance(helper, controller, generation);
        controller.writeStatus(menu);
        helper.assertTrue(menu.fishProgress() == before, "Low water must pause the current generation");
        helper.setBlock(CONTROL.south(), Blocks.WATER);
        advance(helper, controller, generation * 3 + check);
        controller.writeStatus(menu);
        final int fish = menu.fishCount();
        final int eggs = menu.fishEggs();
        helper.assertTrue(menu.fishGeneration() == 3 && fish >= 5 && fish <= 6 && eggs >= 3 && eggs <= 6
            && menu.fishFeed() < 16 && menu.mudLayers() == 3, "Three generations should produce fish, roe and three mud layers");
        final BlockPos mud = scan(helper).sediment().getFirst();
        final ItemStack shovel = new ItemStack(Items.IRON_SHOVEL);
        helper.getLevel().getBlockState(mud).useItemOn(shovel, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit(mud));
        assertDrop(helper, mud, ModItems.FISH_FECES_MUD.get(), 1);
        final var level = helper.getLevel();
        final BlockPos surface = helper.absolutePos(CONTROL.south(2));
        helper.assertTrue(AlgaePondControllerBlockEntity.castNet(level, surface.below(), player, player.getMainHandItem(), 8) < 0
            && AlgaePondControllerBlockEntity.castNet(level, surface.east(3), player, player.getMainHandItem(), 8) < 0, "Only pond surface belongs to stock");
        player.moveTo(surface.getX() + 0.5, surface.getY() + 1, surface.getZ() + 0.5, 0, 90);
        final var wood = ModItems.WOODEN_FISHING_NET.get();
        final var net = new ItemStack(wood);
        player.setItemInHand(InteractionHand.MAIN_HAND, net);
        wood.use(level, player, InteractionHand.MAIN_HAND);
        wood.use(level, player, InteractionHand.MAIN_HAND);
        controller.writeStatus(menu);
        helper.assertTrue(net.getDamageValue() == 1 && menu.fishCount() == fish - 1 && menu.fishEggs() == eggs
            && controller.fishView().count() == fish - 1 && player.getInventory().countItem(species.roe()) == 0,
            "Wood net must take one fish and respect cooldown");
        controller.loadAdditional(controller.saveWithoutMetadata(registries), registries);
        final var steel = ModItems.METAL_FISHING_NETS.get(Metal.STEEL).get();
        final var worn = new ItemStack(steel);
        worn.setDamageValue(worn.getMaxDamage() - 1);
        player.setItemInHand(InteractionHand.OFF_HAND, worn);
        steel.use(level, player, InteractionHand.OFF_HAND);
        controller.writeStatus(menu);
        helper.assertTrue(worn.isEmpty() && menu.fishCount() == fish - 2 && menu.fishEggs() == eggs,
            "Last durability takes just one fish after reload");
        helper.assertTrue(castFullNet(helper, player) && !castFullNet(helper, player), "Harvest must succeed only once");
        controller.writeStatus(menu);
        helper.assertTrue(menu.fishCount() == 2 && menu.fishEggs() == 0 && menu.fishGeneration() == 0,
            "After harvest, breeding should restart with two parents");
        int carcasses = 0;
        int roe = 0;
        for (int i = 0; i < 36; i++)
        {
            final ItemStack reward = player.getInventory().getItem(i);
            if (reward.is(ModItems.CARCASS.get()))
            {
                helper.assertTrue(species.entityId().equals(CarcassItem.getSpecies(reward)), "Harvested species must match");
                carcasses += reward.getCount();
            }
            if (reward.is(species.roe())) roe += reward.getCount();
        }
        helper.assertTrue(carcasses == fish - 2 && roe == eggs, "The player must receive offspring only, and all roe");
        controller.requestStop(player);
        controller.requestStop(player);
        final ItemStack starter = new ItemStack(ModItems.ALGAE_STARTER.get());
        helper.assertTrue(!useTreatment(helper, player, starter).isEmpty(), "Fish water must be changed before algae");

        final PondScan full = scan(helper);
        for (BlockPos cell : BlockPos.betweenClosed(full.min(), full.max()))
        {
            if (!cell.equals(mud)) helper.getLevel().setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState());
        }
        controller.writeStatus(menu);
        helper.assertTrue(menu.sources() == 1, "Waterlogged manure must keep the pond from counting as drained");
        helper.getLevel().setBlockAndUpdate(mud, Blocks.AIR.defaultBlockState());
        controller.writeStatus(menu);
        for (BlockPos cell : BlockPos.betweenClosed(full.min(), full.max()))
        {
            helper.getLevel().setBlockAndUpdate(cell, Blocks.WATER.defaultBlockState());
        }
        helper.assertTrue(useTreatment(helper, player, starter).isEmpty(), "Cleanly drained and refilled freshwater must accept algae");
        helper.succeed();
    }

    @GameTest(template = "algae_pond_test")
    public static void raisesRoeThroughNurseryOnlyOnce(GameTestHelper helper)
    {
        final var controller = build(helper, 3, 3, TFCBlocks.SALT_WATER.get().defaultBlockState());
        final var player = helper.makeMockPlayer(GameType.SURVIVAL);
        final var menu = new AlgaePondMenu(1, player.getInventory(), controller);
        final PondFishSpecies species = PondFishSpecies.COD;
        final int generation = species.generationTicks();
        helper.assertTrue(useTreatment(helper, player, new ItemStack(species.roe(), 2)).isEmpty(),
            "Saltwater roe must stock a saltwater pond");
        useTreatment(helper, player, new ItemStack(ModItems.FISH_FEED.get(), 32));
        helper.assertTrue(controller.fishView() == null, "Roe must stay hidden during nursery");
        advance(helper, controller, generation + AlgaePondControllerBlockEntity.CHECK_INTERVAL);
        helper.assertTrue(controller.fishView() != null && controller.fishView().species() == species, "Mature fish must appear");
        controller.writeStatus(menu);
        helper.assertTrue(menu.fishFeed() == 30 && menu.fishCount() == 2 && menu.fishEggs() == 0
            && menu.mudLayers() == 0 && menu.fishGeneration() == 0 && !castFullNet(helper, player),
            "Nursery must consume feed and have no output");
        advance(helper, controller, generation * 3);
        helper.assertTrue(castFullNet(helper, player), "Three breeding generations after the nursery permit harvest");
        advance(helper, controller, generation);
        controller.writeStatus(menu);
        helper.assertTrue(menu.fishGeneration() == 1 && menu.fishEggs() > 0,
            "The next batch must start directly with adults");
        helper.succeed();
    }

    @GameTest(template = "algae_pond_test")
    public static void syncsVirtualFishAndClearsInvalidPonds(GameTestHelper helper)
    {
        final var controller = build(helper, 5, 3, Blocks.WATER.defaultBlockState());
        final var level = helper.getLevel();
        final var registries = level.registryAccess();
        final var mirror = new AlgaePondControllerBlockEntity(controller.getBlockPos(), controller.getBlockState());
        final var player = helper.makeMockPlayer(GameType.SURVIVAL);
        final var species = PondFishSpecies.BLUEGILL;
        useTreatment(helper, player, PondFishCarcass.freshFish(species, 2));
        mirror.handleUpdateTag(controller.getUpdateTag(registries), registries);
        final var view = mirror.fishView();
        helper.assertTrue(view != null && view.count() == 2 && view.species() == species
            && view.start().getY() == view.max().getY() && view.equals(controller.fishView()),
            "Clients must receive two parents in the top water layer");
        final var saved = controller.saveWithoutMetadata(registries);
        controller.loadAdditional(saved, registries);
        advance(helper, controller, 100);
        helper.assertTrue(view.equals(controller.fishView()), "Loaded ponds must rebuild the swimming area");
        helper.setBlock(CONTROL.south(), Blocks.AIR);
        advance(helper, controller, 100);
        helper.assertTrue(controller.fishView().start().getY() < view.start().getY(), "Avoid gaps in the surface");
        helper.setBlock(CONTROL.south(), Blocks.ICE);
        advance(helper, controller, 100);
        mirror.handleUpdateTag(controller.getUpdateTag(registries), registries);
        helper.assertTrue(mirror.fishView() == null, "Ice must clear old fish on the client");
        helper.setBlock(CONTROL.south(), Blocks.WATER);
        useTreatment(helper, player, new ItemStack(ModItems.FISH_FEED.get(), 16));
        advance(helper, controller, species.generationTicks() * 3 + 100);
        int visible = controller.fishView().count();
        helper.assertTrue(visible > 2, "Breeding must add visible fish");
        while (visible > 2)
        {
            helper.assertTrue(castFullNet(helper, player), "Mature fish must be catchable");
            visible = Math.max(2, visible - 8);
            helper.assertTrue(controller.fishView().count() == visible, "Each cast must update the visible school");
        }
        controller.requestStop(player);
        controller.requestStop(player);
        helper.assertTrue(!controller.getUpdateTag(registries).contains("PondFish"), "Stop must clear the school");
        helper.succeed();
    }

    @GameTest(template = "algae_pond_test")
    public static void stocksMatchingFishBucketsFromBothHands(GameTestHelper helper)
    {
        final var controller = build(helper, 3, 3, TFCBlocks.SALT_WATER.get().defaultBlockState());
        final var player = helper.makeMockPlayer(GameType.SURVIVAL);
        final var menu = new AlgaePondMenu(1, player.getInventory(), controller);
        final ItemStack cod = new ItemStack(TFCItems.COD_BUCKET.get());
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(TFCItems.PUFFERFISH_BUCKET.get()));
        helper.assertTrue(useTreatment(helper, player, cod).is(TFCItems.COD_BUCKET.get())
            && player.getOffhandItem().is(TFCItems.PUFFERFISH_BUCKET.get()),
            "Mismatched fish buckets must remain full");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(TFCItems.COD_BUCKET.get()));
        helper.assertTrue(useTreatment(helper, player, cod).is(Items.BUCKET) && player.getOffhandItem().is(Items.BUCKET),
            "A matching pair should return two empty buckets");
        controller.writeStatus(menu);
        helper.assertTrue(menu.isFish() && menu.fishCount() == 2 && menu.sources() == 27,
            "Bucket stocking must start an adult school and leave the water count intact");
        controller.requestStop(player);
        controller.requestStop(player);
        final ItemStack returned = player.getInventory().getItem(1);
        helper.assertTrue(returned.is(PondFishSpecies.COD.meat()) && returned.getCount() == 2
            && !FoodCapability.isRotten(returned), "Stopping must return two fresh parents as fish items");
        helper.succeed();
    }

    @GameTest(template = "algae_pond_test")
    public static void checksBoundariesAndSourceWater(GameTestHelper helper)
    {
        build(helper, 5, 5, Blocks.WATER.defaultBlockState());
        helper.assertTrue(scan(helper).condition() == PondScan.Condition.READY && scan(helper).sources() == 125,
            "A five-by-five pool must count 125 fresh sources, got " + summary(scan(helper)));
        final BlockPos cell = CONTROL.south();
        helper.setBlock(cell, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1));
        helper.assertTrue(scan(helper).sources() == 124, "Flowing water must not count");
        helper.setBlock(cell, TFCBlocks.SALT_WATER.get());
        helper.assertTrue(scan(helper).condition() == PondScan.Condition.MIXED, "Mixing water must invalidate the pool");
        helper.setBlock(cell, Blocks.ICE);
        helper.assertTrue(scan(helper).condition() == PondScan.Condition.FROZEN, "Ice must pause the pool");
        helper.setBlock(cell, Blocks.WATER);
        helper.setBlock(cell.above(2), Blocks.GLASS);
        helper.assertTrue(scan(helper).condition() == PondScan.Condition.ROOFED, "Even a solid transparent roof must pause the pool");
        helper.setBlock(cell.above(2), Blocks.AIR);
        helper.setBlock(CONTROL.south(6).below(2), Blocks.AIR);
        helper.assertTrue(scan(helper).condition() == PondScan.Condition.OPEN_WALL, "A broken wall must invalidate the pool");
        helper.succeed();
    }

    @GameTest(template = "algae_pond_test")
    public static void drawsAlgaeLiquorAndThinsPopulation(GameTestHelper helper)
    {
        final var controller = build(helper, 3, 3, Blocks.WATER.defaultBlockState());
        final var level = helper.getLevel();
        final var player = helper.makeMockPlayer(GameType.SURVIVAL);
        controller.seed(player, new ItemStack(ModItems.ALGAE_STARTER.get()), false);
        controller.debugSetPopulation(0.65);
        final var menu = new AlgaePondMenu(1, player.getInventory(), controller);
        for (int draw = 1; draw <= 3; draw++)
        {
            final ItemStack result = useTreatment(helper, player, new ItemStack(Items.BUCKET));
            helper.assertTrue(result.is(ModItems.ALGAE_LIQUOR_BUCKET.get()), "An empty bucket must collect algae liquor");
            useTreatment(helper, player, result);
            controller.writeStatus(menu);
            helper.assertTrue(menu.population() == (draw < 3 ? 65 : 52), "Only the first 3,000 mB must thin the pond");
            if (draw == 2)
            {
                controller.loadAdditional(controller.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            }
        }

        final var registries = level.registryAccess();
        final var legacy = controller.saveWithoutMetadata(registries);
        final var population = legacy.getCompound("AlgaePond").getCompound("Population");
        population.remove("LiquorCollected");
        population.putInt("LiquorDraws", 2);
        controller.loadAdditional(legacy, registries);
        controller.debugSetPopulation(0.65);

        final ItemStack emptyBarrel = new ItemStack(TFCBlocks.WOODS.get(Wood.OAK).get(Wood.BlockType.BARREL).asItem());
        final var handler = FluidUtil.getFluidHandler(emptyBarrel.copy())
            .orElseThrow(() -> new IllegalStateException("A TFC barrel must have a fluid handler"));
        final int capacity = handler.getTankCapacity(0);
        final int prefill = capacity - 500;
        helper.assertTrue(handler.fill(new FluidStack(ModFluids.ALGAE_LIQUOR_SOURCE.get(), prefill), FluidAction.EXECUTE) == prefill,
            "A TFC barrel must accept algae liquor");
        final ItemStack filled = useTreatment(helper, player, handler.getContainer());
        helper.assertTrue(fluidAmount(filled) == capacity,
            "A barrel with 500 mB of free space must collect only 500 mB");
        useTreatment(helper, player, filled);
        controller.writeStatus(menu);
        helper.assertTrue(menu.population() == 65, "The legacy 2,000 mB plus 500 mB must not thin the pond yet");

        final ItemStack singleDraw = useTreatment(helper, player, emptyBarrel);
        helper.assertTrue(fluidAmount(singleDraw) == 3_000,
            "An empty TFC barrel must collect 3,000 mB in one interaction");
        controller.writeStatus(menu);
        helper.assertTrue(menu.population() == 52, "A 3,000 mB draw must immediately thin the pond");
        final var afterDraw = controller.saveWithoutMetadata(registries).getCompound("AlgaePond").getCompound("Population");
        helper.assertTrue(afterDraw.getInt("LiquorCollected") == 2_500,
            "Only fluid transferred by successful draws must count, and surplus must carry over");

        final ItemStack woodenBucket = useTreatment(helper, player, new ItemStack(TFCItems.WOODEN_BUCKET.get()));
        helper.assertTrue(fluidAmount(woodenBucket) == 1_000,
            "A TFC wooden bucket must be able to collect algae liquor");

        helper.assertTrue(level.getRecipeManager().byKey(ResourceLocation.parse("vaporeora:pot/dried_algae_powder")).isPresent(),
            "The pot must load the dried algae powder recipe");
        helper.succeed();
    }

    private static int fluidAmount(ItemStack stack)
    {
        return FluidUtil.getFluidHandler(stack).map(handler -> handler.getFluidInTank(0).getAmount()).orElse(0);
    }

    @GameTest(template = "algae_pond_test")
    public static void pondAerationUsesFlowAndPreservesInterruptedProgress(GameTestHelper helper)
    {
        final int target = Config.ALGAE_POND_AERATION_TICKS.get();
        final var single = new PondTreatment();
        for (int i = 0; i < target - 1; i++) single.aerate(1);
        helper.assertTrue(single.stage == PondTreatment.Stage.AERATING, "Tier one must need the full aeration time");
        single.aerate(1);
        helper.assertTrue(single.stage == PondTreatment.Stage.AERATED, "Tier one must complete on the final tick");

        final var doubleFlow = new PondTreatment();
        for (int i = 0; i < (target + 1) / 2; i++) doubleFlow.aerate(2);
        helper.assertTrue(doubleFlow.stage == PondTreatment.Stage.AERATED, "Tier two must aerate twice as quickly");

        final var interrupted = new PondTreatment();
        for (int i = 0; i < target * 3 / 4; i++) interrupted.aerate(1);
        final int before = interrupted.save().getInt("Air");
        for (int i = 0; i < 1000; i++) interrupted.aerate(0);
        helper.assertTrue(interrupted.save().getInt("Air") == before, "The interruption grace period must preserve all aeration");
        final var restored = PondTreatment.load(interrupted.save());
        for (int i = 0; i < 4; i++) restored.aerate(0);
        helper.assertTrue(restored.save().getInt("Air") == before - 1, "The interruption timer must survive reload");
        for (int i = 0; i < 4 * target; i++) restored.aerate(0);
        helper.assertTrue(restored.save().getInt("Air") == target / 2, "Decay must stop at half of the aeration target");
        restored.aerate(2);
        helper.assertTrue(restored.save().getInt("Air") == target / 2 + 2, "Restored hot air must resume progress");
        helper.succeed();
    }

    @GameTest(template = "algae_pond_test")
    public static void pondTreatmentRemovesPhosphorus(GameTestHelper helper)
    {
        treatWater(helper, false);
    }

    @GameTest(template = "algae_pond_test", timeoutTicks = 160)
    public static void pondAeratesFromAnAdjacentStove(GameTestHelper helper)
    {
        final var controller = build(helper, 3, 3, Blocks.WATER.defaultBlockState());
        final var level = helper.getLevel();
        final var registries = level.registryAccess();
        final var saved = controller.saveWithoutMetadata(registries);
        final var pondData = saved.getCompound("AlgaePond");
        pondData.putString("LedgerWater", PondScan.Water.FRESH.name());
        final var treatment = new PondTreatment().save();
        treatment.putString("Stage", PondTreatment.Stage.AERATING.name());
        treatment.putInt("Air", Config.ALGAE_POND_AERATION_TICKS.get() - 2);
        pondData.put("Treatment", treatment);
        saved.put("AlgaePond", pondData);
        controller.loadAdditional(saved, registries);

        final BlockPos stovePos = CONTROL.north();
        helper.setBlock(stovePos, ModBlocks.HOT_BLAST_STOVE.get());
        final var stove = level.getBlockEntity(helper.absolutePos(stovePos));
        final var stoveData = stove.saveWithoutMetadata(registries);
        stoveData.putFloat("Temperature", 1500f);
        stove.loadWithComponents(stoveData, registries);
        helper.succeedWhen(() ->
        {
            final String stage = controller.saveWithoutMetadata(registries).getCompound("AlgaePond")
                .getCompound("Treatment").getString("Stage");
            helper.assertTrue(stage.equals(PondTreatment.Stage.AERATED.name()), "An adjacent hot stove must aerate the pond");
        });
    }

    @GameTest(template = "algae_pond_test")
    public static void pondTreatmentRemovesPotassium(GameTestHelper helper)
    {
        treatWater(helper, true);
    }

    private static void treatWater(GameTestHelper helper, boolean potassium)
    {
        final var controller = build(helper, 3, 3, Blocks.WATER.defaultBlockState());
        final var level = helper.getLevel();
        final var player = helper.makeMockPlayer(GameType.SURVIVAL);
        final var iron = new ItemStack(ModItems.IRON_ACETATE_SOLUTION_BUCKET.get());
        final var charcoal = new ItemStack(TFCItems.POWDERS.get(Powder.CHARCOAL).get(), 4);
        final var net = new ItemStack(ModItems.WOODEN_FISHING_NET.get());
        final var clay = new ItemStack(Items.CLAY_BALL, 4);
        final var gypsum = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tfc:ore/gypsum")), 2);
        final var lime = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tfc:bucket/limewater")));
        final var menu = new AlgaePondMenu(1, player.getInventory(), controller);
        helper.assertTrue(level.getRecipeManager().byKey(ResourceLocation.parse("vaporeora:barrel/iron_acetate_solution")).isPresent(),
            "The barrel must load the iron acetate recipe");
        helper.assertTrue(useTreatment(helper, player, iron).is(ModItems.IRON_ACETATE_SOLUTION_BUCKET.get()),
            "Iron acetate must be refused before aeration");

        final var saved = controller.saveWithoutMetadata(level.registryAccess());
        final var treatment = new PondTreatment();
        while (treatment.stage != PondTreatment.Stage.AERATED) treatment.aerate(2);
        saved.getCompound("AlgaePond").put("Treatment", treatment.save());
        controller.loadAdditional(saved, level.registryAccess());
        helper.assertTrue(useTreatment(helper, player, iron).is(Items.BUCKET), "Iron acetate must start flocculation");
        helper.assertTrue(useTreatment(helper, player, charcoal).getCount() == 4, "Out of order charcoal must not be consumed");
        helper.assertTrue(useTreatment(helper, player, new ItemStack(ModItems.ALGAE_STARTER.get())).getCount() == 1,
            "Seeding must wait for active treatment to finish");
        advance(helper, controller, 1100);
        final var beforePause = controller.saveWithoutMetadata(level.registryAccess());
        final BlockPos ice = CONTROL.south();
        helper.setBlock(ice, Blocks.ICE);
        advance(helper, controller, 3000);
        final var duringPause = controller.saveWithoutMetadata(level.registryAccess());
        helper.assertTrue(beforePause.getCompound("AlgaePond").getCompound("Treatment")
            .equals(duringPause.getCompound("AlgaePond").getCompound("Treatment")),
            "Frozen ponds must pause the reaction and retain the reagent");
        controller.loadAdditional(duringPause, level.registryAccess());
        helper.setBlock(ice, Blocks.WATER);
        advance(helper, controller, 1100);

        if (potassium)
        {
            helper.assertTrue(useTreatment(helper, player, gypsum).getCount() == 2, "Gypsum must wait for clay");
            helper.assertTrue(useTreatment(helper, player, clay).isEmpty(), "Clay must be consumed after flocculation");
            helper.assertTrue(useTreatment(helper, player, gypsum).getCount() == 2, "Gypsum must wait for adsorption");
            advance(helper, controller, 2000);
            helper.assertTrue(useTreatment(helper, player, gypsum).isEmpty(), "Gypsum must be consumed after adsorption");
            advance(helper, controller, 1000);
        }
        else
        {
            helper.assertTrue(useTreatment(helper, player, lime).is(Items.BUCKET), "Limewater must start the phosphate reaction");
            advance(helper, controller, 2000);
        }
        controller.writeStatus(menu);
        helper.assertTrue(potassium ? menu.potassium() == 0 && menu.phosphorus() == 10
                : menu.phosphorus() == 0 && menu.potassium() == 10,
            "Treatment should remove only the selected nutrient");
        helper.assertTrue(useTreatment(helper, player, net).getDamageValue() == 0, "The net must wait for charcoal");
        helper.assertTrue(useTreatment(helper, player, charcoal).isEmpty(), "Charcoal must be consumed after precipitation");
        advance(helper, controller, 1000);
        helper.assertTrue(useTreatment(helper, player, net).getDamageValue() == 1, "Skimming must spend one net durability");
        final var completed = controller.saveWithoutMetadata(level.registryAccess());
        controller.loadAdditional(completed, level.registryAccess());
        controller.writeStatus(menu);
        helper.assertTrue(menu.turbidity() == 0 && menu.treatment().equals(AlgaePondMenu.treatmentLabel(
            potassium ? PondTreatment.Stage.LOW_K_CLEAN : PondTreatment.Stage.LOW_P_CLEAN, 0)),
            "Completed clean-water treatment must survive saving");
        helper.assertTrue(useTreatment(helper, player, new ItemStack(ModItems.ALGAE_STARTER.get())).isEmpty(),
            "A finished pond must accept a starter");
        helper.succeed();
    }

    private static ItemStack useTreatment(GameTestHelper helper, Player player, ItemStack stack)
    {
        final BlockPos pos = helper.absolutePos(CONTROL);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ModBlocks.ALGAE_POND_CONTROLLER.get().useItemOn(stack, helper.getLevel().getBlockState(pos), helper.getLevel(), pos,
            player, InteractionHand.MAIN_HAND, hit(pos));
        return player.getMainHandItem();
    }

    @GameTest(template = "algae_pond_test")
    public static void logisticCurvePeaksAtDesignedStages(GameTestHelper helper)
    {
        final PondPopulation population = new PondPopulation();
        population.seed(0.05);
        population.grow(24_000, 1.1);
        helper.assertTrue(population.value > 0.05 && population.value < 0.25,
            "One day of logistic growth must stay in the early phase, got " + population.value);

        population.value = 0.5;
        helper.assertTrue(Math.abs(population.matFactor() - 1) < 1.0E-6, "Mat output must peak at K/2");
        helper.assertTrue(Math.abs(population.mudFactor() - 0.5) < 1.0E-6, "Sediment output must be half at K/2");

        population.value = 1;
        helper.assertTrue(Math.abs(population.matFactor()) < 1.0E-6, "Mat output must stop at K");
        helper.assertTrue(Math.abs(population.mudFactor() - 1) < 1.0E-6, "Sediment output must peak at K");
        helper.assertTrue(population.tintStep() == 8, "A full pond must use the strongest tint step");
        helper.succeed();
    }

    @GameTest(template = "algae_pond_test")
    public static void growsAndHarvestsSaltwaterAlgae(GameTestHelper helper)
    {
        final AlgaePondControllerBlockEntity controller = build(helper, 3, 3, TFCBlocks.SALT_WATER.get().defaultBlockState());
        final PondScan initial = scan(helper);
        helper.assertTrue(initial.water() == PondScan.Water.SALT && initial.sources() == 27, "Expected 27 saltwater sources");
        final var player = helper.makeMockPlayer(GameType.SURVIVAL);
        final var menu = new AlgaePondMenu(1, player.getInventory(), controller);
        helper.assertTrue(menu.slots.isEmpty() && menu.sources() == 27 && menu.nitrogen() == 30
            && menu.phosphorus() == 10 && menu.potassium() == 10 && !menu.hasCulture() && menu.population() == 0,
            "The read-only menu must show the pool's initial state");
        final ItemStack starter = new ItemStack(ModItems.ALGAE_STARTER.get());
        controller.seed(player, starter, false);
        helper.assertTrue(starter.isEmpty(), "Planting must use one starter, got " + summary(initial));
        controller.debugDisablePollution();
        controller.debugSetPopulation(0.5);
        advance(helper, controller, 100); // First ready check.
        advance(helper, controller, 3900);
        controller.writeStatus(menu);
        helper.assertTrue(menu.hasCulture() && menu.showsMud() && menu.mat() >= 90 && menu.mat() <= 100,
            "The status menu must report the mat timer near one layer, got " + menu.mat());
        helper.assertTrue(menu.mud() >= 5 && menu.mud() <= 25, "Sediment must grow slower than mats, got " + menu.mud());
        advance(helper, controller, 300);
        helper.assertTrue(matLayers(helper, scan(helper)) == 1 && mudLayers(helper, scan(helper)) == 0,
            "One mat layer must grow at peak rate, while sediment is still growing");

        advance(helper, controller, 20_000);
        final PondScan grown = scan(helper);
        helper.assertTrue(maxMatLayers(helper, grown) == 4,
            "Growth must stack up to four layers on one mat block before opening a new block");

        final BlockPos mat = grown.surface().stream()
            .filter(p -> helper.getLevel().getBlockState(p).is(ModBlocks.ALGAE_MAT.get())
                && helper.getLevel().getBlockState(p).getValue(AlgaeMatBlock.TYPE) == AlgaeMatBlock.Type.MARINE
                && helper.getLevel().getBlockState(p).getValue(AlgaeMatBlock.LAYERS) > 1)
            .findFirst().orElseThrow();
        final BlockState beforeHarvest = helper.getLevel().getBlockState(mat);
        ModBlocks.ALGAE_MAT.get().useWithoutItem(beforeHarvest, helper.getLevel(), mat, player, hit(mat));
        final BlockState afterHarvest = helper.getLevel().getBlockState(mat);
        helper.assertTrue(afterHarvest.is(ModBlocks.ALGAE_MAT.get())
                && afterHarvest.getValue(AlgaeMatBlock.LAYERS) == beforeHarvest.getValue(AlgaeMatBlock.LAYERS) - 1,
            "Harvesting must remove exactly one layer");
        assertDrop(helper, mat, ModItems.MARINE_ALGAE.get(), 1);

        advance(helper, controller, 40_000);
        final PondScan mud = scan(helper);
        helper.assertTrue(mudLayers(helper, mud) >= 2
            && levelHasLayeredMud(helper, mud), "Saltwater sediment must stack before opening a new deposit");
        final BlockPos deposit = mud.sediment().stream()
            .filter(p -> helper.getLevel().getBlockState(p).is(ModBlocks.POND_SEDIMENT.get()))
            .findFirst().orElseThrow();
        final BlockState depositBefore = helper.getLevel().getBlockState(deposit);
        final ItemStack shovel = new ItemStack(Items.STONE_SHOVEL);
        ModBlocks.POND_SEDIMENT.get().useItemOn(shovel, depositBefore, helper.getLevel(), deposit,
            player, InteractionHand.MAIN_HAND, hit(deposit));
        final BlockState depositAfter = helper.getLevel().getBlockState(deposit);
        final int layersBefore = depositBefore.getValue(PondSedimentBlock.LAYERS);
        helper.assertTrue(shovel.getDamageValue() == 1, "Shoveling must use durability");
        if (layersBefore > 1)
        {
            helper.assertTrue(depositAfter.is(ModBlocks.POND_SEDIMENT.get())
                    && depositAfter.getValue(PondSedimentBlock.LAYERS) == layersBefore - 1,
                "Shoveling must remove one sediment layer");
        }
        else
        {
            helper.assertTrue(scan(helper).water() == PondScan.Water.SALT
                    && !depositAfter.is(ModBlocks.POND_SEDIMENT.get()),
                "The last sediment layer must restore the saltwater source");
        }
        assertDrop(helper, deposit, ModItems.ALGAE_MUD.get(), 1);
        advance(helper, controller, 4000);
        helper.assertTrue(matLayers(helper, scan(helper)) > 0,
            "A harvested pond must keep growing without reseeding");
        helper.succeed();
    }

    @GameTest(template = "algae_pond_test")
    public static void refillsAndGrowsEdibleAlgae(GameTestHelper helper)
    {
        final AlgaePondControllerBlockEntity controller = build(helper, 3, 3, Blocks.WATER.defaultBlockState());
        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.setBlock(CONTROL.south(), Blocks.AIR);
        helper.assertTrue(scan(helper).condition() == PondScan.Condition.LOW_WATER, "26 sources must not form a pond, got " + summary(scan(helper)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        controller.refill(player, InteractionHand.MAIN_HAND, player.getMainHandItem());
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET) && scan(helper).sources() == 27,
            "The controller must add the missing source and return the empty bucket");

        final var seaweed = TFCItems.FOOD.get(Food.FRESH_SEAWEED).get();
        final ItemStack starter = new ItemStack(seaweed);
        final PondScan initial = scan(helper);
        controller.seed(player, starter, true);
        helper.assertTrue(starter.isEmpty(), "Fresh seaweed must seed the freshwater pond");
        advance(helper, controller, 100);
        advance(helper, controller, 8000);
        helper.assertTrue(matLayers(helper, initial) == 1, "An edible mat must appear before a full day has passed");
        final BlockPos mat = initial.surface().stream()
            .filter(p -> helper.getLevel().getBlockState(p).is(ModBlocks.ALGAE_MAT.get())).findFirst().orElseThrow();
        helper.assertTrue(helper.getLevel().getBlockState(mat).getValue(AlgaeMatBlock.TYPE) == AlgaeMatBlock.Type.EDIBLE,
            "Expected an edible mat");
        ModBlocks.ALGAE_MAT.get().useWithoutItem(helper.getLevel().getBlockState(mat), helper.getLevel(), mat, player, hit(mat));
        assertDrop(helper, mat, seaweed, 1);
        advance(helper, controller, AlgaePondControllerBlockEntity.RATE_PERIOD * 4);
        final int layers = matLayers(helper, initial);
        helper.assertTrue(layers >= 11 && layers <= 14,
            "Four days of edible growth must fill layers instead of one mat per block, got " + layers);
        final BlockPos harvest = initial.surface().stream()
            .filter(p -> helper.getLevel().getBlockState(p).is(ModBlocks.ALGAE_MAT.get())).findFirst().orElseThrow();
        ModBlocks.ALGAE_MAT.get().useWithoutItem(helper.getLevel().getBlockState(harvest), helper.getLevel(), harvest, player, hit(harvest));
        final int afterHarvest = matLayers(helper, initial);
        advance(helper, controller, 8000);
        helper.assertTrue(matLayers(helper, initial) == afterHarvest + 1,
            "A harvested edible pond must refill the freed layer without reseeding");
        helper.succeed();
    }

    @GameTest(template = "algae_pond_test")
    public static void starvesAndEnrichesPhosphorus(GameTestHelper helper)
    {
        enrich(helper, true);
    }

    @GameTest(template = "algae_pond_test")
    public static void starvesAndEnrichesPotassium(GameTestHelper helper)
    {
        enrich(helper, false);
    }

    private static void enrich(GameTestHelper helper, boolean phosphorus)
    {
        final var controller = build(helper, 3, 3, Blocks.WATER.defaultBlockState());
        final var level = helper.getLevel();
        final Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        controller.seed(player, new ItemStack(ModItems.ALGAE_STARTER.get()), false);
        controller.debugDisablePollution();
        controller.debugSetPopulation(0.5);
        final String nutrient = phosphorus ? "P" : "K";
        final var initialSave = controller.saveWithoutMetadata(level.registryAccess());
        final var initialQuality = initialSave.getCompound("AlgaePond").getCompound("Quality");
        initialQuality.putDouble(nutrient, 0);
        controller.loadAdditional(initialSave, level.registryAccess());
        final var menu = new AlgaePondMenu(1, player.getInventory(), controller);
        advance(helper, controller, 13_000);

        final var type = phosphorus ? AlgaeMatBlock.Type.STARVED_P : AlgaeMatBlock.Type.STARVED_K;
        final var starved = scan(helper).surface().stream().filter(pos ->
            level.getBlockState(pos).is(ModBlocks.ALGAE_MAT.get())
                && level.getBlockState(pos).getValue(AlgaeMatBlock.TYPE) == type).toList();
        helper.assertTrue(!starved.isEmpty() && matLayers(helper, scan(helper)) >= 2,
            "The matching starvation type must stack at least two layers before enrichment");
        final BlockPos harvested = starved.getFirst();
        ModBlocks.ALGAE_MAT.get().useWithoutItem(level.getBlockState(harvested), level, harvested, player, hit(harvested));
        final String component = phosphorus ? "phosphorus" : "potassium";
        helper.assertTrue(!level.getEntitiesOfClass(ItemEntity.class, new AABB(harvested).inflate(1),
            entity -> component.equals(entity.getItem().get(ModDataComponents.ALGAE_DEFICIENCY.get()))).isEmpty(),
            "Harvested starved algae must carry its deficiency component");

        if (phosphorus)
        {
            for (BlockPos cell : starved) level.removeBlock(cell, false);
            helper.assertTrue(matLayers(helper, scan(helper)) == 0, "The phosphorus pond starts with no standing mats");
        }
        final BlockState oldMat = level.getBlockState(harvested);
        final int beforeMats = matLayers(helper, scan(helper));
        final int beforeLayers = mudLayers(helper, scan(helper));
        controller.writeStatus(menu);
        final int beforePopulation = menu.population();

        final BlockPos pos = helper.absolutePos(CONTROL);
        final ItemStack bucket = new ItemStack((phosphorus ? ModItems.PHOSPHORUS_SOLUTION_BUCKET : ModItems.POTASSIUM_SOLUTION_BUCKET).get());
        player.setItemInHand(InteractionHand.MAIN_HAND, bucket);
        ModBlocks.ALGAE_POND_CONTROLLER.get().useItemOn(bucket, level.getBlockState(pos), level, pos, player,
            InteractionHand.MAIN_HAND, hit(pos));
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "Matching fertilizer must return an empty bucket");
        final var initialTint = PondWaterTint.load(controller.getUpdateTag(level.registryAccess()).getCompound("PondTint"));
        controller.writeStatus(menu);
        helper.assertTrue(menu.waterTint() == initialTint.rgb(), "Enriched preview must match pond water");
        helper.assertTrue(initialTint.stage() == (phosphorus ? PondWaterTint.PHOSPHORUS : PondWaterTint.POTASSIUM)
            && initialTint.contains(helper.absolutePos(CONTROL.south()))
            && initialTint.contains(helper.absolutePos(CONTROL.south().below(2)))
            && !initialTint.contains(helper.absolutePos(CONTROL))
            && !initialTint.contains(helper.absolutePos(CONTROL.south().above())),
            "The synced enrichment tint must cover only the pond interior");
        helper.assertTrue(matLayers(helper, scan(helper)) == beforeMats && mudLayers(helper, scan(helper)) == beforeLayers,
            "Fertilizer must change the virtual strain without creating any products immediately");

        final var saved = controller.saveWithoutMetadata(level.registryAccess());
        final var data = saved.getCompound("AlgaePond");
        final String strain = phosphorus ? "RICH_P" : "RICH_K";
        helper.assertTrue(data.getCompound("Population").getString("Strain").equals(strain),
            "The enriched strain must be written to the population save");
        if (!phosphorus)
        {
            data.getCompound("Population").remove("Strain");
            data.putString("Enriching", "POTASSIUM");
        }
        final double before = data.getCompound("Quality").getDouble(nutrient);
        controller.loadAdditional(saved, level.registryAccess());
        controller.writeStatus(menu);
        helper.assertTrue(menu.phase().equals(AlgaePondMenu.label("phase",
                phosphorus ? AlgaePondMenu.Phase.RICH_P : AlgaePondMenu.Phase.RICH_K)),
            "The menu must show the restored enriched strain, got " + menu.phase());
        advance(helper, controller, 24_000);
        final var grown = scan(helper);
        final var richMat = phosphorus ? AlgaeMatBlock.Type.RICH_P : AlgaeMatBlock.Type.RICH_K;
        final var richMud = phosphorus ? PondSedimentBlock.Type.RICH_P : PondSedimentBlock.Type.RICH_K;
        helper.assertTrue(grown.surface().stream().map(level::getBlockState).anyMatch(state ->
                state.is(ModBlocks.ALGAE_MAT.get()) && state.getValue(AlgaeMatBlock.TYPE) == richMat)
            && grown.sediment().stream().map(level::getBlockState).anyMatch(state ->
                state.getValue(PondSedimentBlock.TYPE) == richMud),
            "The virtual population must continuously produce enriched mats and mud");
        if (!phosphorus)
        {
            helper.assertTrue(level.getBlockState(harvested) == oldMat, "Standing starved mats must not be converted");
        }
        final BlockPos richHarvest = grown.surface().stream().filter(cell ->
        {
            final BlockState state = level.getBlockState(cell);
            return state.is(ModBlocks.ALGAE_MAT.get()) && state.getValue(AlgaeMatBlock.TYPE) == richMat;
        }).findFirst().orElseThrow();
        ModBlocks.ALGAE_MAT.get().useWithoutItem(level.getBlockState(richHarvest), level, richHarvest, player, hit(richHarvest));
        assertDrop(helper, richHarvest, phosphorus ? ModItems.PHOSPHORUS_ALGAE.get() : ModItems.POTASSIUM_ALGAE.get(), 1);
        final var after = controller.saveWithoutMetadata(level.registryAccess());
        final var afterQuality = after.getCompound("AlgaePond").getCompound("Quality");
        helper.assertTrue(afterQuality.getDouble(nutrient) < before, "The virtual population must consume its nutrient");
        controller.writeStatus(menu);
        helper.assertTrue(menu.population() > beforePopulation, "The population must keep growing while enriched");

        afterQuality.putDouble(nutrient, (phosphorus ? Config.ALGAE_POND_LOW_P : Config.ALGAE_POND_LOW_K).get() + 0.01);
        controller.loadAdditional(after, level.registryAccess());
        advance(helper, controller, 300);
        controller.writeStatus(menu);
        controller.refreshWaterTint(scan(helper));
        final var ordinaryTint = PondWaterTint.load(controller.getUpdateTag(level.registryAccess()).getCompound("PondTint"));
        helper.assertTrue(menu.waterTint() == ordinaryTint.rgb(), "Depleted enrichment must restore green preview");
        helper.assertTrue(ordinaryTint.stage() == PondWaterTint.GREEN && menu.hasCulture()
            && menu.phase().equals(AlgaePondMenu.label("deficiency",
                phosphorus ? PondWaterQuality.Deficiency.PHOSPHORUS : PondWaterQuality.Deficiency.POTASSIUM)),
            "Falling below the nutrient threshold must end enrichment even with enriched products still in the pond");
        helper.succeed();
    }

    @GameTest(template = "algae_pond_test")
    public static void bloomCollapsesThePopulationUntilAsh(GameTestHelper helper)
    {
        final var controller = build(helper, 3, 3, Blocks.WATER.defaultBlockState());
        final var player = helper.makeMockPlayer(GameType.SURVIVAL);
        controller.seed(player, new ItemStack(ModItems.ALGAE_STARTER.get()), false);
        final var level = helper.getLevel();
        final PondScan initial = scan(helper);
        final BlockPos mat = initial.surface().getFirst();
        final BlockPos mud = initial.bottom().getFirst();
        level.setBlockAndUpdate(mat, ModBlocks.ALGAE_MAT.get().defaultBlockState().setValue(AlgaeMatBlock.LAYERS, 2));
        level.setBlockAndUpdate(mud, ModBlocks.POND_SEDIMENT.get()
            .withWater(level.getFluidState(mud), PondSedimentBlock.Type.BASIC, 3));
        final var saved = controller.saveWithoutMetadata(level.registryAccess());
        final var data = saved.getCompound("AlgaePond");
        data.putInt("WaterTicks", 23900);
        data.getCompound("Quality").putDouble("Organic", 75);
        controller.loadAdditional(saved, level.registryAccess());
        controller.debugSetPopulation(1.0);
        final double chance = Config.ALGAE_POND_HARMFUL_CHANCE.get();
        try
        {
            Config.ALGAE_POND_HARMFUL_CHANCE.set(1.0);
            advance(helper, controller, 200);
        }
        finally
        {
            Config.ALGAE_POND_HARMFUL_CHANCE.set(chance);
        }
        final var snapshot = scan(helper);
        helper.assertTrue(matLayers(helper, snapshot) == 2 && mudLayers(helper, snapshot) == 3
            && level.getBlockState(mat).getValue(AlgaeMatBlock.TYPE) == AlgaeMatBlock.Type.HARMFUL
            && level.getBlockState(mud).getValue(PondSedimentBlock.TYPE) == PondSedimentBlock.Type.HARMFUL,
            "A bloom must convert standing products while preserving their layers");
        final var menu = new AlgaePondMenu(1, player.getInventory(), controller);
        helper.assertTrue(menu.needsAsh() && menu.population() == 0,
            "A bloom must collapse the virtual population and require wood ash");
        advance(helper, controller, 4000);
        helper.assertTrue(matLayers(helper, snapshot) == matLayers(helper, scan(helper)),
            "Normal production must pause after a bloom");

        for (BlockPos pos : snapshot.surface())
        {
            if (level.getBlockState(pos).is(ModBlocks.ALGAE_MAT.get())) level.removeBlock(pos, false);
        }
        for (BlockPos pos : snapshot.sediment())
        {
            if (level.getBlockState(pos).is(ModBlocks.POND_SEDIMENT.get()))
            {
                level.setBlockAndUpdate(pos, level.getFluidState(pos).createLegacyBlock());
            }
        }
        advance(helper, controller, 4000);
        controller.requestStop(player);
        controller.requestStop(player);
        controller.writeStatus(menu);
        helper.assertTrue(menu.needsAsh(), "Cleaning the harmful blocks must still require wood ash");

        final ItemStack ash = new ItemStack(TFCItems.POWDERS.get(Powder.WOOD_ASH).get());
        controller.applyWoodAsh(player, ash);
        controller.writeStatus(menu);
        helper.assertTrue(ash.isEmpty() && menu.replacementSeconds() > 0 && !menu.hasCulture(),
            "Wood ash must be consumed and start the replacement period");
        final PondScan fresh = scan(helper);
        for (BlockPos cell : BlockPos.betweenClosed(fresh.min(), fresh.max()))
        {
            level.setBlockAndUpdate(cell, TFCBlocks.SALT_WATER.get().defaultBlockState());
        }
        helper.assertTrue(scan(helper).water() == PondScan.Water.SALT, "The test must replace the pond water");
        controller.seed(player, new ItemStack(ModItems.ALGAE_STARTER.get()), false);
        controller.writeStatus(menu);
        helper.assertTrue(!menu.hasCulture() && menu.population() == 0,
            "Changing the water must not bypass the replacement period");

        advance(helper, controller, Config.ALGAE_POND_ASH_REPLACEMENT_TICKS.get());
        controller.writeStatus(menu);
        helper.assertTrue(menu.replacementSeconds() == 0, "The replacement period must expire");
        controller.seed(player, new ItemStack(ModItems.ALGAE_STARTER.get()), false);
        controller.writeStatus(menu);
        helper.assertTrue(menu.hasCulture() && menu.population() > 0,
            "Seeding must work again after the replacement period");
        helper.succeed();
    }

    @GameTest(template = "algae_pond_test")
    public static void netsNearbyAlgaeLayers(GameTestHelper helper)
    {
        final var controller = build(helper, 3, 3, Blocks.WATER.defaultBlockState());
        final var level = helper.getLevel();
        final var player = helper.makeMockPlayer(GameType.SURVIVAL);
        useTreatment(helper, player, new ItemStack(ModItems.ALGAE_STARTER.get()));
        final var center = helper.absolutePos(CONTROL.offset(0, 1, 2));
        final var mat = ModBlocks.ALGAE_MAT.get().defaultBlockState();
        level.setBlockAndUpdate(center, mat.setValue(AlgaeMatBlock.LAYERS, 3));
        level.setBlockAndUpdate(center.east(), mat.setValue(AlgaeMatBlock.TYPE, AlgaeMatBlock.Type.RICH_P));
        level.setBlockAndUpdate(center.west().south(), mat.setValue(AlgaeMatBlock.TYPE, AlgaeMatBlock.Type.RICH_K));
        final var outside = center.east(3);
        level.setBlockAndUpdate(outside.below(), Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(outside, mat);
        final var net = new ItemStack(ModItems.METAL_FISHING_NETS.get(Metal.COPPER).get());
        player.setItemInHand(InteractionHand.MAIN_HAND, net);
        final var menu = new AlgaePondMenu(1, player.getInventory(), controller);
        final int population = menu.population();
        net.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(center)));
        controller.writeStatus(menu);
        helper.assertTrue(menu.matLayers() == 3 && menu.population() == population && net.getDamageValue() == 2
            && level.getBlockState(center).getValue(AlgaeMatBlock.LAYERS) == 2 && level.isEmptyBlock(center.east())
            && player.getInventory().countItem(ModItems.PHOSPHORUS_ALGAE.get()) == 1, "Take one layer from each nearest cell");
        final var steel = new ItemStack(ModItems.METAL_FISHING_NETS.get(Metal.STEEL).get());
        player.setItemInHand(InteractionHand.MAIN_HAND, steel);
        player.moveTo(center.getX() + 1.5, center.getY(), center.getZ() + 0.5, 0, 90);
        steel.getItem().use(level, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(steel.getDamageValue() == 2 && level.getBlockState(outside).is(ModBlocks.ALGAE_MAT.get())
            && player.getInventory().countItem(ModItems.POTASSIUM_ALGAE.get()) == 1
            && player.getInventory().countItem(ModItems.FRESHWATER_ALGAE.get()) == 2, "Water cast stays inside the pond");
        helper.succeed();
    }

    private static boolean castFullNet(GameTestHelper helper, Player player)
    {
        return AlgaePondControllerBlockEntity.castNet(helper.getLevel(), helper.absolutePos(CONTROL.south(2)), player, player.getMainHandItem(), 8) > 0;
    }

    private static void advance(GameTestHelper helper, AlgaePondControllerBlockEntity controller, int ticks)
    {
        for (int elapsed = 0; elapsed < ticks; elapsed += AlgaePondControllerBlockEntity.CHECK_INTERVAL)
        {
            controller.advance(helper.getLevel(), scan(helper), AlgaePondControllerBlockEntity.CHECK_INTERVAL);
        }
    }

    private static int matLayers(GameTestHelper helper, PondScan pond)
    {
        int layers = 0;
        for (BlockPos pos : pond.surface())
        {
            final BlockState state = helper.getLevel().getBlockState(pos);
            if (state.is(ModBlocks.ALGAE_MAT.get())) layers += state.getValue(AlgaeMatBlock.LAYERS);
        }
        return layers;
    }

    private static int mudLayers(GameTestHelper helper, PondScan pond)
    {
        int layers = 0;
        for (BlockPos pos : pond.sediment())
        {
            final BlockState state = helper.getLevel().getBlockState(pos);
            if (state.is(ModBlocks.POND_SEDIMENT.get())) layers += state.getValue(PondSedimentBlock.LAYERS);
        }
        return layers;
    }

    private static boolean levelHasLayeredMud(GameTestHelper helper, PondScan pond)
    {
        return pond.sediment().stream().anyMatch(pos ->
            helper.getLevel().getBlockState(pos).getValue(PondSedimentBlock.LAYERS) > 1);
    }

    private static int maxMatLayers(GameTestHelper helper, PondScan pond)
    {
        int layers = 0;
        for (BlockPos pos : pond.surface())
        {
            final BlockState state = helper.getLevel().getBlockState(pos);
            if (state.is(ModBlocks.ALGAE_MAT.get())) layers = Math.max(layers, state.getValue(AlgaeMatBlock.LAYERS));
        }
        return layers;
    }

    private static AlgaePondControllerBlockEntity build(GameTestHelper helper, int width, int depth, BlockState water)
    {
        final int radius = width / 2;
        // TFC GameTest terrain may cover the fixture, which starts near the world floor.
        final var level = helper.getLevel();
        for (int z = 1; z <= width; z++)
        {
            for (int x = -radius; x <= radius; x++)
            {
                final BlockPos surface = helper.absolutePos(CONTROL.offset(x, 1, z));
                final int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, surface.getX(), surface.getZ());
                for (int y = top - 1; y >= surface.getY(); y--)
                {
                    final BlockPos pos = surface.atY(y);
                    if (!level.isEmptyBlock(pos)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        for (int z = 0; z <= width + 1; z++)
        {
            for (int x = -radius - 1; x <= radius + 1; x++)
            {
                final boolean wall = z == 0 || z == width + 1 || Math.abs(x) == radius + 1;
                helper.setBlock(CONTROL.offset(x, -depth, z), Blocks.STONE);
                for (int y = 0; y > -depth; y--)
                {
                    helper.setBlock(CONTROL.offset(x, y, z), wall ? (y == 0 ? ModBlocks.POND_RIM.get() : Blocks.STONE).defaultBlockState() : water);
                }
            }
        }
        helper.setBlock(CONTROL, ModBlocks.ALGAE_POND_CONTROLLER.get().defaultBlockState()
            .setValue(AlgaePondControllerBlock.FACING, Direction.SOUTH));
        return (AlgaePondControllerBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(CONTROL));
    }

    private static PondScan scan(GameTestHelper helper)
    {
        return PondScan.find(helper.getLevel(), helper.absolutePos(CONTROL), Direction.SOUTH);
    }

    private static void assertDrop(GameTestHelper helper, BlockPos pos, net.minecraft.world.item.Item item, int expected)
    {
        final int count = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1),
                entity -> entity.getItem().is(item))
            .stream().mapToInt(entity -> entity.getItem().getCount()).sum();
        helper.assertTrue(count == expected, "Expected " + expected + " harvested " + item + ", found " + count);
    }

    private static String summary(PondScan scan)
    {
        return scan.condition() + " / " + scan.water() + " / " + scan.sources();
    }

    private static BlockHitResult hit(BlockPos pos)
    {
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
    }
}
