package com.vaporeora.vaporeoramod.content.agriculture.pest;

import java.util.List;
import java.util.UUID;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModMobEffects;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.devices.SealableDeviceBlock;
import net.dries007.tfc.common.entities.TFCEntities;
import net.dries007.tfc.common.entities.prey.Pest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("vaporeora")
@PrefixGameTestTemplate(false)
public final class CompostRatRaidGameTests
{
    @GameTest(template = "compost_tower_test")
    public static void sealedStorageAndBait(GameTestHelper helper)
    {
        final BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, TFCBlocks.LARGE_VESSEL.get().defaultBlockState());
        final var level = helper.getLevel();
        final BlockPos absolute = helper.absolutePos(pos);
        final var inventory = level.getCapability(Capabilities.ItemHandler.BLOCK, absolute, null);
        helper.assertTrue(inventory != null && inventory.insertItem(0, new ItemStack(Items.APPLE, 3), false).isEmpty(),
            "The TFC vessel should accept food");
        helper.assertTrue(CompostRatRaid.takeFood(level, absolute, true).is(Items.APPLE), "An open vessel is a food store");
        level.setBlockAndUpdate(absolute, level.getBlockState(absolute).setValue(SealableDeviceBlock.SEALED, true));
        helper.assertTrue(CompostRatRaid.takeFood(level, absolute, false).isEmpty(), "A sealed vessel must protect food");
        level.setBlockAndUpdate(absolute, level.getBlockState(absolute).setValue(SealableDeviceBlock.SEALED, false));
        helper.assertTrue(inventory.getStackInSlot(0).getCount() == 3, "Sealing and testing must preserve the stack");

        final BlockPos bait = pos.north();
        helper.setBlock(bait, ModBlocks.RAT_BAIT_STATION.get());
        final var station = (RatBaitStationBlockEntity) helper.getBlockEntity(bait);
        station.insertBait(new ItemStack(ModItems.POISON_BAIT.get()));
        final Pest rat = helper.spawn(TFCEntities.RAT.get(), bait.above());
        rat.setNoAi(true);
        final UUID wave = CompostRatRaid.enqueue(level, absolute, 6, 200);
        CompostRatRaid.markRat(rat, wave);
        helper.succeedWhen(() -> {
            helper.assertTrue(rat.hasEffect(ModMobEffects.RAT_POISON), "The bait station must poison a raid rat");
            helper.assertTrue(inventory.getStackInSlot(0).getCount() == 3, "The baited rat must leave the vessel's food alone");
        });
    }

    @GameTest(template = "compost_tower_test", batch = "compost_rat_raid", timeoutTicks = 540)
    public static void raidDelayBlockedTargetTheftCapAndExpiry(GameTestHelper helper)
    {
        final BlockPos structureOrigin = helper.absolutePos(BlockPos.ZERO);
        // Keep the lane inside one chunk, even when GameTest places the structure on a chunk edge.
        final BlockPos origin = new BlockPos(7 - (structureOrigin.getX() & 15), 1, 7 - (structureOrigin.getZ() & 15));
        final BlockPos boxedChest = origin.east(2);
        final BlockPos openChest = origin.west(6);
        // A level lane for actual TFC navigation, with a food store completely enclosed by stone.
        for (int x = -7; x <= 7; x++)
        {
            for (int z = -6; z <= 6; z++)
            {
                helper.setBlock(origin.offset(x, -1, z), Blocks.STONE);
                for (int y = 1; y <= 4; y++)
                {
                    helper.setBlock(origin.offset(x, y - 1, z), Blocks.AIR);
                }
            }
        }
        final ChestBlockEntity blocked = stockChest(helper, boxedChest);
        final ChestBlockEntity open = stockChest(helper, openChest);
        helper.setBlock(boxedChest.north(), Blocks.STONE);
        helper.setBlock(boxedChest.south(), Blocks.STONE);
        helper.setBlock(boxedChest.east(), Blocks.STONE);
        helper.setBlock(boxedChest.west(), Blocks.STONE);
        helper.setBlock(boxedChest.above(), Blocks.STONE);

        final BlockPos absoluteOrigin = helper.absolutePos(origin);
        final UUID id = CompostRatRaid.enqueue(helper.getLevel(), absoluteOrigin, 2, 460);
        final CompoundTag scheduled = savedWave(helper, id);
        helper.assertTrue(!scheduled.getBoolean("spawned")
                && scheduled.getLong("spawn") == helper.getLevel().getGameTime() + 40,
            "The pending spawn and delay must survive serialization");
        helper.runAfterDelay(38, () -> helper.assertTrue(rats(helper, absoluteOrigin, id).isEmpty(),
            "The wave must wait for the full spawn delay"));
        helper.runAfterDelay(41, () -> {
            final List<Pest> rats = rats(helper, absoluteOrigin, id);
            helper.assertTrue(rats.size() >= 4 && rats.size() <= 6, "A wave needs four to six TFC pests");
            for (Pest pest : rats)
            {
                helper.assertTrue(pest.blockPosition().distSqr(absoluteOrigin) <= 225, "Spawned outside the tower radius");
                // Start all of them outside the enclosure so the nearer chest is initially obstructed.
                pest.moveTo(absoluteOrigin.getX() + 0.5, absoluteOrigin.getY(), absoluteOrigin.getZ() + 0.5, 0, 0);
                helper.assertTrue(!CompostRatRaid.canReachFood(helper.getLevel(), pest, helper.absolutePos(boxedChest)),
                    "A stone wall must block theft at close range");
            }
        });
        helper.runAfterDelay(350, () -> {
            helper.assertTrue(blocked.getItem(0).getCount() == 12, "The enclosed chest must keep its food");
            helper.assertTrue(open.getItem(0).getCount() == 10, "Rats must retarget and stop at the wave cap, remaining food "
                + open.getItem(0).getCount() + ", rats at " + rats(helper, absoluteOrigin, id).stream().map(Pest::blockPosition).toList());
            final CompoundTag wave = savedWave(helper, id);
            helper.assertTrue(wave.getBoolean("spawned") && wave.getInt("cap") == 2
                    && wave.getList("thieves", Tag.TAG_COMPOUND).size() == 2,
                "The two stolen items must be recorded against distinct rats and survive serialization");
        });
        helper.runAfterDelay(505, () -> {
            helper.assertTrue(rats(helper, absoluteOrigin, id).isEmpty(), "Expired raid rats must be removed");
            helper.assertTrue(open.getItem(0).getCount() == 10, "An expired wave must not take more food");
            helper.succeed();
        });
    }

    private static CompoundTag savedWave(GameTestHelper helper, UUID id)
    {
        final var level = helper.getLevel();
        final CompoundTag saved = CompostRatRaid.get(level).save(new CompoundTag(), level.registryAccess());
        final CompoundTag reloaded = new CompostRatRaid(saved).save(new CompoundTag(), level.registryAccess());
        for (Tag value : reloaded.getList("waves", Tag.TAG_COMPOUND))
        {
            final CompoundTag wave = (CompoundTag) value;
            if (wave.getUUID("id").equals(id))
            {
                return wave;
            }
        }
        throw new IllegalStateException("Missing raid in the reloaded save");
    }

    private static ChestBlockEntity stockChest(GameTestHelper helper, BlockPos pos)
    {
        helper.setBlock(pos, Blocks.CHEST);
        final ChestBlockEntity chest = (ChestBlockEntity) helper.getBlockEntity(pos);
        chest.setItem(0, new ItemStack(Items.APPLE, 12));
        return chest;
    }

    private static List<Pest> rats(GameTestHelper helper, BlockPos origin, UUID id)
    {
        return helper.getLevel().getEntitiesOfClass(Pest.class, new AABB(origin).inflate(80),
            pest -> CompostRatRaid.isRaidRat(pest) && CompostRatRaid.waveId(pest).equals(id));
    }
}
